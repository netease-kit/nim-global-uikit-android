package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.message.V2NIMMessage
import com.netease.nimlib.sdk.v2.message.V2NIMMessageQuickComment
import com.netease.nimlib.sdk.v2.message.V2NIMMessageService
import com.netease.yunxin.kit.chatcore.log.NIMLog
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.message.V2NIMMessageRefer

/**
 * Sending and receiving of message expression responses (QuickComment, namely Reaction).
 *
 * ## Explain what it is in one sentence
 *
 * The user long presses the message and clicks one from the emoticon row, and "emoticon + quantity" will appear below the message.
 * The SDK calls this **QuickComment** (quick comment), and the v4 list is called "expression reply".
 *
 * ## Protocol Identity
 *
 * The SDK interface uses long index, but the index only carries the stable wireId in the new protocol directory;
     * Full Unicode sequence parsed by `UnicodeEmojiCatalog`, not by panel position, old picture number
     * or single code point derivation.Protocol alignment iOS Overseas legacy: write numeric index 1...112,
     * serverExtension is an empty string.
 *
 * ## Why do you need to recheck the message for each operation?
 *
 * The first parameter of `addQuickComment` is the `V2NIMMessage` object,
 * According to the architectural convention, our [NIMessage] does not hold SDK objects**——
 * If each message carries a `V2NIMMessage` for this operation,
 * Hundreds of messages in the list will hold SDK objects for a long time, and the memory and life cycle are uncontrollable.
 *
 * So go [MessageService.queryMessageByClientId]:
 * What is read is the local database of the SDK, **no network request** is made, and the cost is a local query.
 *
 * ⚠️ **ClientId must be used, serverId cannot be used**: `getMessageListByIds` of SDK
 * Only client ID is recognized.I have stepped on this pit twice (once with [query] and once with [add]).
 * They are all "cannot be found → silently return false → the interface is unresponsive".
 * Long-pressing the menu is a low-frequency operation, and the price is acceptable, in exchange for zero compromise in the architecture.
 *
 * Withdraw, delete, and mark are all in the same mode, and this message path should be shared in the future.
 */
class ReactionService {

    private val messageService: V2NIMMessageService
        get() = NIMClient.getService(V2NIMMessageService::class.java)

    private val messages = MessageService()

    /**
     * Respond to a message with an emoticon.
     *
     * ## What happens if you add it repeatedly?
     *
     * The SDK is idempotent when adding "the same operator + the same index" repeatedly (no error will be reported,
     * Two records will not be generated).So I won’t judge myself here——
     * An additional layer of local judgment may be inconsistent with the actual status of the SDK.
     *
     * ## What is the third parameter (⚠️ easy to remember)
     *
     * The SDK signature is `addQuickComment(message, index, **serverExtension**, pushConfig, ...)`,
     * The third bit is **server-side extension field**, not `operatorId`.
     *
 * The operator is automatically filled in by the SDK according to the current login status and is not transmitted at the interface layer.
 * The extension field only writes the protocol mark `ue1` and does not carry the original Unicode text or JSON.
     *
     * @return true means the SDK has accepted it; false means the message does not exist or the call failed
     */
    suspend fun add(
        conversationId: String,
        clientId: String,
        index: Long,
    ): Boolean {
        // ⚠️ Must pass **clientId**: `getMessageListByIds` only recognizes client ID.
        // In the previous version, I collected the serverId here to check, but couldn’t find any → add always takes the false branch.
        // → There is no response when the user clicks on the emoticon, and no error is reported (silent failure).
        // Same rule as the similar fix in [query].
        val message = findMessage(conversationId, clientId) ?: return false
        return withTimeoutOrNull(OP_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                messageService.addQuickComment(
                    message,
                    index,
                    // Alignment iOS Overseas legacy QuickComment protocol: empty marker.
                    UnicodeEmojiCatalog.SERVER_EXTENSION,
                    // pushConfig = null: Use SDK default push configuration
                    null,
                    object : V2NIMSuccessCallback<Void> {
                        override fun onSuccess(data: Void?) {
                            if (cont.isActive) cont.resume(true)
                        }
                    },
                    object : V2NIMFailureCallback {
                        override fun onFailure(error: V2NIMError?) {
                            NIMLog.e(TAG, "addQuickComment failed: ${error?.desc}")
                            if (cont.isActive) cont.resume(false)
                        }
                    },
                )
            }
        } ?: false
    }

    /**
     * Cancel the emoticon response you added to a message.
     *
     * Note: **You can only cancel your own**.Canceling someone else's response is rejected by the SDK,
     * There is no local prediction here - prediction requires knowing "who the current user is".
     * Once this judgment is written incorrectly, the user will see "No response after clicking, but no error reported."
     *
     * @return true means the SDK has accepted it; false means the message does not exist or the call failed
     */
    suspend fun remove(
        conversationId: String,
        serverId: String,
        index: Long,
    ): Boolean {
        // removeQuickComment only needs Refer, and V2NIMMessage itself implements Refer.
        // So here you can still pass the complete message object in (no type conversion is done)
        val message = findMessage(conversationId, serverId) ?: return false
        return withTimeoutOrNull(OP_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                messageService.removeQuickComment(
                    message,
                    index,
                    UnicodeEmojiCatalog.SERVER_EXTENSION,
                    object : V2NIMSuccessCallback<Void> {
                        override fun onSuccess(data: Void?) {
                            if (cont.isActive) cont.resume(true)
                        }
                    },
                    object : V2NIMFailureCallback {
                        override fun onFailure(error: V2NIMError?) {
                            NIMLog.e(TAG, "removeQuickComment failed: ${error?.desc}")
                            if (cont.isActive) cont.resume(false)
                        }
                    },
                )
            }
        } ?: false
    }

    /**
     * Batch query all emoticon responses on a batch of messages.
     *
     * ## Why batch?
     *
     * There are 30 messages on one screen. If you check them one by one, it means 30 calls.
     * [V2NIMMessageService.getQuickCommentList] provided by the SDK supports multiple transmissions at one time.
     * Internal batch query is much faster than loop.
     *
     * ## Return structure
     *
     * `Map<serverId, List<V2NIMMessageQuickComment>>`, key is **server message id**.
     * Unresponsive messages will not appear in the map (instead of giving an empty list),
     * The caller can use `map[serverId].orEmpty()`.
     *
     * If the query fails, an empty map is returned - the emoticon line is not displayed on the interface.
     * Better than popping up error messages: users shouldn’t be interrupted because a background query failed.
     */
    /**
     * Get the emoticon of a message from the map returned by the SDK.
     *
     * ## ⚠️ Must be triple matched (aligned with old project `ChatBaseViewModel.findQuickComments`)
     *
     * The key of the map returned by the SDK **may be clientId or serverId in different versions/implementations**
     * (Old project comment original words: "The keys of the Map returned by the SDK may use messages in different implementation versions.
     * Client ID or Server ID").
     *
     * Triple match for old projects:
     * ```java
     * result.get(clientId)
     *   ?? result.get(serverId)
     *   ?? Traverse all values and compare with clientId/serverId of comment.messageRefer
     * ```
     *
     * **The new project only built `map[serverId]` before** → Once the SDK uses clientId as the key,
     * You will never get the expression.This is the direct reason why "all the emoticons disappear after restarting the APP".
     */
    private fun findComments(
        result: Map<String, List<V2NIMMessageQuickComment>>?,
        clientId: String,
        serverId: String,
    ): List<V2NIMMessageQuickComment> {
        if (result == null) return emptyList()
        // Pure key matching (can be tested individually): clientId first, then serverId
        ReactionKeyMatch.byKeys(result, clientId, serverId)?.let { return it }
        // Get to the bottom of things: scan all values and use comment.messageRefer to check
        for (values in result.values) {
            values.forEach { c ->
                val refer = c.messageRefer ?: return@forEach
                val sameClient = refer.messageClientId == clientId
                val sameServer = serverId.isNotBlank() && refer.messageServerId == serverId
                if (sameClient || sameServer) return values
            }
        }
        return emptyList()
    }

    /**
     * A **result-tagged** version of the batch query.
     *
     * ## Why do you need to know "success or failure"?
     *
     * [query] also returns an empty map when it fails, which is indistinguishable from "no one has clicked on this batch of messages".
     *
     * The caller will get into trouble when he wants to maintain the "loaded" cache:
     * - If the unconditional mark is loaded → the failed batch will never be rechecked and the expression will be permanently missing
     * - If you only mark when there are results → "Messages without expressions" will never be marked and will be rechecked every time you refresh
     *
     * Therefore, "Is this query successful?" must be handed over separately.
     *
     * @return The map in `Success` only contains messages with expressions (SDK behavior);
     *   `Failure` means that the check was not successful this time and the caller cannot mark it as loaded.
     */
    data class QueryStatusResult(
        val success: Boolean,
        /** ClientIds with complete snapshots can be confirmed in the SDK return; an empty list is also considered a complete snapshot. */
        val completeClientIds: Set<String>,
        val commentsByClientId: Map<String, List<V2NIMMessageQuickComment>>,
    )

    suspend fun queryWithStatus(
        conversationId: String,
        clientIds: List<String>,
    ): QueryStatusResult {
        if (clientIds.isEmpty()) return QueryStatusResult(true, emptySet(), emptyMap())

        // The input parameter is clientId (`getMessageListByIds` only recognizes client ID);
        // The query uses the message object, so you need to replace the clientId with the message first.
        //
        // ⚠️ Messages with empty serverId ** must also be sent ** - getQuickCommentList of SDK
        // Search by message object, as long as the message itself is valid.
        // Previously filtered with `takeIf { serverId.isNotBlank() }`,
        // After restarting, messages whose serverId has not been completed by the local library will be discarded in batches.
        val msgPairs = clientIds.mapNotNull { clientId ->
            messages.queryMessageByClientId(conversationId, clientId)?.let { clientId to it }
        }
        // Not a single message can be retrieved → This is not considered a "query success", otherwise the caller will mark it as
        // It has been loaded and will never be checked again in the future (this is one of the reasons why "all expressions are lost after restarting").
        if (msgPairs.isEmpty()) return QueryStatusResult(false, emptySet(), emptyMap())

        var ok = false
        val raw = withTimeoutOrNull(QUERY_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                messageService.getQuickCommentList(
                    msgPairs.map { it.second },
                    object : V2NIMSuccessCallback<Map<String, List<V2NIMMessageQuickComment>>> {
                        override fun onSuccess(data: Map<String, List<V2NIMMessageQuickComment>>?) {
                            ok = true
                            if (cont.isActive) cont.resume(data ?: emptyMap())
                        }
                    },
                    object : V2NIMFailureCallback {
                        override fun onFailure(error: V2NIMError?) {
                            NIMLog.e(TAG, "getQuickCommentList failed: ${error?.desc}")
                            if (cont.isActive) cont.resume(emptyMap())
                        }
                    },
                )
            }
        } ?: emptyMap()

        // ══ Normalize to clientId index ══
        //
        // The key returned by the SDK may be clientId or serverId (see findComments description).
        // Here it is uniformly converted into clientId → the caller `map[clientId]` must get the right one.
        //
        // The contract for SDK success callback is: a message that does not appear in the map means that there is no quick comment.
        // Therefore, an empty list must be kept when responding successfully, otherwise messages without any expressions will never be able to enter.
        // READY_COMPLETE, the user will not be able to add the first emoticon from the "no emoticon" state.
        val normalized = HashMap<String, List<V2NIMMessageQuickComment>>(msgPairs.size)
        msgPairs.forEach { (clientId, msg) ->
            normalized[clientId] = findComments(raw, clientId, msg.messageServerId.orEmpty())
        }
        val complete = if (ok) msgPairs.map { it.first }.toSet() else emptySet()
        return QueryStatusResult(ok, complete, normalized)
    }

    /**
     * Query emoticons in batches.
     *
     * @return **Result indexed by clientId** (no matter what is used as key internally in the SDK,
     *   Everything here is normalized to clientId, the caller does not need to care about serverId mapping)
     */
    suspend fun query(
        conversationId: String,
        clientIds: List<String>,
    ): Map<String, List<V2NIMMessageQuickComment>> =
        queryWithStatus(conversationId, clientIds).commentsByClientId

    /**
     * Query emoticons by **clientId**, and the returned results also use clientId as the key.
     *
     * ## Why is this needed (instead of using [query] directly)
     *
     * The key returned by [query] is **serverId** (this is what the SDK gives),
     * The caller must maintain the mapping of clientId ↔ serverId to obtain the result.
     *
     * But in the **notification compensation** scenario, the message may not be in the local store at all (this is the reason for compensation),
     * Can't get its serverId.At this time, it must be used internally by this method
     * `queryMessageByClientId` gets the message and solves the serverId by itself.
     * Then map the result back to clientId and hand it over.
     *
     * In this way, the caller only needs to know the clientId and does not need to care about the serverId layer.
     */
    suspend fun queryByClientId(
        conversationId: String,
        clientId: String,
        refer: V2NIMMessageRefer? = null,
    ): List<V2NIMMessageQuickComment> {
        if (clientId.isBlank()) return emptyList()

        // ══ The first step: get the message object first ══
        //
        // Align the **two-level rollback** of the old project `ChatRepo.queryRevokedMessage`:
        //   1. Check locally by clientId (hit in most cases)
        //   2. Unable to find → Press Refer to search (can overwrite messages that are not currently available in the local library)
        val message = messages.queryMessageByClientId(conversationId, clientId)
            ?: refer?.let { messages.queryMessageByRefer(it) }
            ?: return emptyList()
        // Continue even if the serverId is empty: getQuickCommentList searches by message object.
        // serverId is only one of the key candidates for the result map (see findComments).
        // It turns out that here `if (serverId.isBlank()) return emptyList()` will
        // After restarting, the message that the serverId has not been synchronized will be skipped entirely.

        // ══ Step 2: Use the message object to check emoticons (the results have been normalized into clientId index) ══
        val map = query(conversationId, listOf(clientId))
        return map[clientId].orEmpty()
    }

    /** Get the message object by **clientId**; if not available, return null (the message may have been deleted) */
    private fun findMessage(conversationId: String, clientId: String): V2NIMMessage? =
        messages.queryMessageByClientId(conversationId, clientId)

    private companion object {
        const val TAG = "ReactionService"
        const val LIB_TAG = "chatcore"

        /**
         * A single operation times out.
         *
         * Although the "Add/Delete" response to the emoticon sends a network request, the user is waiting for an icon to appear after clicking it.
         * If the timeout is too long, the interface will appear to be stuck.3 seconds is a compromise of "slow enough to complete the network without making people think it is unresponsive."
         */
        const val OP_TIMEOUT_MS = 3_000L

        /** Batch query timed out.It is more relaxed than a single operation because dozens of items may be checked at a time. */
        const val QUERY_TIMEOUT_MS = 5_000L
    }
}
