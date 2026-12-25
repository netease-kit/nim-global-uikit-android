/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.conversation.V2NIMConversationService
import com.netease.yunxin.kit.chatcore.log.NIMLog
import java.util.Collections
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlinx.coroutines.withTimeoutOrNull
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.message.V2NIMMessage
import com.netease.nimlib.sdk.v2.message.V2NIMMessageService
import com.netease.nimlib.sdk.v2.message.V2NIMTeamMessageReadReceipt

/**
 * The group read count for a message.
 *
 * ## Why not use SDK’s `V2NIMTeamMessageReadReceipt`
 *
 * Architectural convention: **SDK types do not flow out of the data layer** (see `MessageActionsService` class annotation).
 * The UI layer only needs "how many people read it and how many people didn't read it" and does not need all the fields of the receipt.
 *
 * @param messageClientId message id (match key, not serverId)
 * @param readCount Number of people who have read
 * @param unReadCount Number of unread people
 */
data class TeamReadCount(
    val messageClientId: String,
    val readCount: Int,
    val unReadCount: Int,
)

/**
 * Read details of a message (who read it and who didn’t).
 *
 * Two tabs for the read details page.The accountId list is given by the SDK,
 * The nickname avatar is completed by the caller (UI layer) with `SenderResolver` ——
 * The data layer does not check user information to prevent chatcore from relying on the address book.
 */
data class TeamReadDetail(
    val readCount: Int,
    val unReadCount: Int,
    val readAccountIds: List<String>,
    val unreadAccountIds: List<String>,
)

/**
 * Read receipt query.
 *
 * ## Why it was separated from `MessageService`
 *
 * These two classes solve **different problems**:
 *
 * | | What to care | Data source |
 * | --- | --- | --- |
 * | `MessageService` | Message sending and receiving, withdrawing, deleting, and marking | Message level API |
 * | `ReadReceiptService` | "Where did the other party read?" | **Session Level** API |
 *
 * The read status is essentially hung on the session (`getConversationReadTime`), not on the message.
 * Mixed in `MessageService`, on the one hand the file will continue to expand (already 500 lines),
 * On the other hand, the "N people have read" details of the group chat will also fall here in the future - that is, one message for each message
 * The receipt table and the session-level read are completely different data shapes.
 *
 * ## Single chat vs group chat
 *
 * - **Individual chat**: SDK only gives "the timestamp read by the other party".The decision rule is
 *   `message.createTime <= readTime` → Read.
 * - **Group Chat**: `getTeamMessageReceipts(message list)`, each message has "N people have read it".
 *   See [loadTeamReadCounts] / [sendTeamReceipts] / [loadTeamReadDetail].
 */
class ReadReceiptService {

    private val conversationService: V2NIMConversationService
        get() = NIMClient.getService(V2NIMConversationService::class.java)

    private val messageService: V2NIMMessageService
        get() = NIMClient.getService(V2NIMMessageService::class.java)

    // Compose visible callbacks, historical loading, and page recovery will trigger receipt sending concurrently.
    // Serializes the service's deduplication and sending process; this is not a confirmed condition for the SDK to return 190002.
    private val teamReceiptMutex = Mutex()

    // Process-level deduplication: Every time ReadReceiptService is created by ChatViewModel, the instance-level collection will be added to the page
    // Rebuilding and clearing will cause reported messages to be reported again after exiting and re-entering the same session.Use companion object sharing instead,
    // Keep the existing SDK `readReceiptSent` judgment as the first step to remove duplicates, and use this as the second step to check.
    private val submittedTeamReceiptIds: MutableSet<String>
        get() = sharedSubmittedTeamReceiptIds

    // Duplicate single chat receipts: old project `ChatP2PViewModel.sendReceipt` uses local receiptTime records
    // "Which message has been reported?" Only messages with a larger createTime are reported once.
    private val p2pReceiptMutex = Mutex()
    private var p2pReceiptTime: Long = 0L

    /**
     * Query single chat P2P read receipts (aligned with the old project `ChatP2PViewModel.getP2PMessageReadReceipts`).
     *
     * Before 2026-12-22, `getConversationReadTime` (session-level read time) was adjusted here.
     * The single chat receipt of the SDK is returned by `getP2PMessageReceipt`
     * `V2NIMP2PMessageReadReceipt.timestamp`.The semantics of the two are different:
     * The former is the read water level of the conversation, and the latter is the receipt time of the other party's message; the read display of single chat must be based on the latter.
     *
     * In implementation, priority is given to getting the P2P receipt; if it cannot be obtained (failure/timeout), it will fall back to `getConversationReadTime`.
     * Avoid network jitters causing all messages to suddenly become unread.
     *
     * @return The millisecond timestamp that the other party has read; if it has not been read, the query fails or times out, it returns 0
     */
    suspend fun loadPeerReadTime(conversationId: String): Long {
        val p2p = loadP2PReceiptTimestamp(conversationId)
        if (p2p > 0L) return p2p
        return loadConversationReadTime(conversationId)
    }

    /** Query single chat P2P receipt timestamp; returns 0 on failure. */
    suspend fun loadP2PReceiptTimestamp(conversationId: String): Long =
        withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                messageService.getP2PMessageReceipt(
                    conversationId,
                    object : V2NIMSuccessCallback<com.netease.nimlib.sdk.v2.message.V2NIMP2PMessageReadReceipt> {
                        override fun onSuccess(data: com.netease.nimlib.sdk.v2.message.V2NIMP2PMessageReadReceipt?) {
                            if (cont.isActive) {
                                cont.resume(
                                    if (data?.conversationId == conversationId) {
                                        data.timestamp
                                    } else {
                                        0L
                                    },
                                )
                            }
                        }
                    },
                    object : V2NIMFailureCallback {
                        override fun onFailure(error: V2NIMError?) {
                            NIMLog.w(TAG, "getP2PMessageReceipt failed: ${error?.desc}")
                            if (cont.isActive) cont.resume(0L)
                        }
                    },
                )
            }
        } ?: 0L

    /** Session-level read time, used as a backup when P2P receipt query fails. */
    suspend fun loadConversationReadTime(conversationId: String): Long =
        withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                conversationService.getConversationReadTime(
                    conversationId,
                    object : V2NIMSuccessCallback<Long> {
                        override fun onSuccess(data: Long?) {
                            if (cont.isActive) cont.resume(data ?: 0L)
                        }
                    },
                    object : V2NIMFailureCallback {
                        override fun onFailure(error: V2NIMError?) {
                            NIMLog.w(TAG, "getConversationReadTime failed: ${error?.desc}")
                            // Query failure is treated as "unknown": returning 0 will cause all messages to be displayed as unread.
                            // But it’s better than reporting an error—users shouldn’t see pop-ups because a query failed.
                            if (cont.isActive) cont.resume(0L)
                        }
                    },
                )
            }
        } ?: 0L

    /**
     * Send single chat read receipt (aligned with old project `ChatP2PViewModel.sendReceipt`).
     *
     * Old engineering rules:
     * ```java
     * if (message != null && showRead && message.getCreateTime() > receiptTime) {
     *   receiptTime = message.getCreateTime();
     *   ChatRepo.markP2PMessageRead(message, null);
     * }
     * ```
     * That is: only messages whose createTime is greater than the locally recorded receiptTime can be reported; and only the latest one is reported at a time.
     *
     * The same deduplication semantics are retained here: when called continuously, if the message createTime is not greater than the local receiptTime,
     * It is considered to have been reported and returns true directly without calling the SDK.
     *
     * @param rawMessage The original SDK message to be reported (any type of message is acceptable)
     * @return Whether the report has been successful or has been reported before
     */
    suspend fun sendP2PReceipt(rawMessage: V2NIMMessage): Boolean {
        val createTime = rawMessage.createTime
        return p2pReceiptMutex.withLock {
            if (createTime <= p2pReceiptTime) return@withLock true
            val sent = withTimeoutOrNull(TIMEOUT_MS) {
                suspendCancellableCoroutine { cont ->
                    messageService.sendP2PMessageReceipt(
                        rawMessage,
                        object : V2NIMSuccessCallback<Void> {
                            override fun onSuccess(data: Void?) {
                                if (cont.isActive) cont.resume(true)
                            }
                        },
                        object : V2NIMFailureCallback {
                            override fun onFailure(error: V2NIMError?) {
                                NIMLog.w(
                                    TAG,
                                    "sendP2PMessageReceipt failed: code=${error?.code} desc=${error?.desc} " +
                                        "clientId=${rawMessage.messageClientId}",
                                )
                                if (cont.isActive) cont.resume(false)
                            }
                        },
                    )
                }
            } ?: false
            if (sent) p2pReceiptTime = maxOf(p2pReceiptTime, createTime)
            sent
        }
    }

    /**
     * Batch calibrate the read status of single chat messages and align with old projects
     * `V2MessageProvider.isPeerRead(message)` of `ChatBaseMessageViewHolder`.
     *
     * The judgment of the upper layer `createTime <= peerReadTime` is only an approximation of the timestamp; the SDK
     * `isPeerRead(message)` is the authoritative judgment (internally it is also compared based on the read receipt time, but it is determined by the SDK
     * Boundary and local library queries are handled).Here, check the SDK messages based on clientId and perform batch calibration.
     * Return clientId → Whether it has been read.Messages that cannot be found are not returned, and the upper layer still uses the timestamp for judgment.
     *
     * @param conversationId conversation id
     * @param clientIds clientId of the message sent by yourself
     */
    suspend fun loadPeerReadStates(
        conversationId: String,
        clientIds: List<String>,
    ): Map<String, Boolean> {
        if (conversationId.isBlank() || clientIds.isEmpty()) return emptyMap()
        val queried = queryMessages(clientIds.distinct(), conversationId)
        if (queried.isEmpty()) return emptyMap()
        return queried.associate { msg ->
            msg.messageClientId.orEmpty() to messageService.isPeerRead(msg)
        }
    }

    /**
     * Determine whether a message has been read by the other party.
     *
     * ## Why extract a pure function?
     *
     * The decision rule is only one line, but the boundary is easily written incorrectly:
     * - Use `<` instead of `<=`: messages at exactly the same millisecond will be considered unread
     * - `readTime == 0` (unknown) must be judged as unread, not `createTime > 0`
     *   Just misjudged
     *
     * Pure functions can be tested directly without needing an SDK.
     *
     * @param messageCreateTime message creation time (milliseconds)
     * @param peerReadTime peer read time (milliseconds); 0 means unknown
     */
    fun isRead(messageCreateTime: Long, peerReadTime: Long): Boolean =
        peerReadTime > 0 && messageCreateTime <= peerReadTime

    // ────────────────────────────────────────────────────────────
    // Group chat read (2026-12-14)
    // ────────────────────────────────────────────────────────────

    /**
     * Query the number of people who have read group messages in batches.
     *
     * ## Why the input parameter is clientId instead of `NIMessage`
     *
     * [NIMessage] does not hold SDK objects (architectural convention).Here, check the SDK messages by clientId.
     * The approach is consistent with `MessageActionsService.queryMessage`——
     * The conversion action remains inside the data layer, and the SDK type does not flow out.
     *
     * ## Only check messages sent by yourself
     *
     * Align old project `ChatRepo.fillMessageReceipts` (line 1183)
     * `msgList.filter { it.message.isSelf }`：
     * Other people's messages do not exist. "How many people have I read?"
     * If the caller's incoming message contains other people's messages, it will be silently filtered.
     *
     * ## 50 items per batch is a hard limit
     *
     * SDK `getTeamMessageReceipts` has a single upper limit of 50, and returns 191001 if exceeded.
     * The old project `ChatRepo.kt:1185` is subcontracted with `maxCount = 50` cycle, the same model is used here.
     *
     * @param conversationId conversation id
     * @param clientIds clientId of the message to be checked (can include other people’s, it will be filtered)
     * @return clientId → count.The message that the query failed is not returned (the caller treats it as "unknown")
     */
    suspend fun loadTeamReadCounts(
        conversationId: String,
        clientIds: List<String>,
    ): Map<String, TeamReadCount> {
        if (conversationId.isBlank() || clientIds.isEmpty()) return emptyMap()

        // Check back SDK messages (by the way, filter out the ones that cannot be found: they may have just been deleted)
        val queried = queryMessages(clientIds.distinct(), conversationId)
        val messages = queried.filter { it.isSelf }
        NIMLog.d(
            TAG,
            "loadTeamReadCounts: in=${clientIds.size} queried=${queried.size} self=${messages.size}",
        )
        if (messages.isEmpty()) return emptyMap()

        val result = LinkedHashMap<String, TeamReadCount>()
        // 50 items per batch
        messages.chunked(BATCH_SIZE).forEach { batch ->
            val receipts = fetchReceipts(batch)
            NIMLog.d(
                TAG,
                "batch=${batch.size} receipts=${receipts.size} " +
                    "keys=${receipts.joinToString(",") { it.messageClientId.orEmpty().take(8) }}",
            )
            receipts.forEach { receipt ->
                val clientId = receipt.messageClientId.orEmpty()
                if (clientId.isNotEmpty()) {
                    result[clientId] = TeamReadCount(
                        messageClientId = clientId,
                        readCount = receipt.readCount,
                        unReadCount = receipt.unreadCount,
                    )
                }
            }
        }
        // Print whether the "local existing key" and the "key returned by the server" match -
        // If they don’t match, applyReadCounts will all fail, and not a single corner mark will appear in the UI.
        NIMLog.d(
            TAG,
            "loadTeamReadCounts done: localKeys=${messages.take(3).joinToString(",") { it.messageClientId.orEmpty().take(8) }} " +
                "resultKeys=${result.keys.take(3).joinToString(",") { it.take(8) }}",
        )
        return result
    }

    /**
     * Send read receipts for group messages.
     *
     * ## Why must I send it?
     *
     * I have read the message sent by others, and I need to tell the server "I read it".
     * Only then can the other party see "Read +1" next to their bubble.
     * If you don't send it, **the other party's corner mark will always be 0** - this function is equivalent to not being implemented.
     *
     * ## When not to post
     *
     * Align the old project `ChatTeamViewModel.sendReceipt` (lines 234–246) with three conditions:
     * 1. `messageConfig.isReadReceiptEnabled()` - Read receipts are enabled for this message
     * 2. `showRead` - Read display is enabled for the current session
     * 3. `!messageStatus.readReceiptSent` —— **Not posted yet**
     *
     * Article 3 is the most critical: repeated reorganization and scrolling of the same list will trigger this path multiple times.
     * If it is not judged as "sent", the same message will be reported repeatedly, and the server count will explode.
     *
     * @param conversationId conversation id
     * @param clientIds clientId of the message to be reported
     * @return Whether sent successfully.The failure is just not reported, and pop-ups should not disturb users.
     */
    suspend fun sendTeamReceipts(
        conversationId: String,
        clientIds: List<String>,
    ): Boolean {
        if (conversationId.isBlank() || clientIds.isEmpty()) return false
        // This overload only serves as a history/dirty path.Real-time visible messages must go through the following raw SDK message reloading,
        // Because when the old project sends the receipt, it passes in the original message object in the list and does not check again by clientId.
        val queried = queryMessages(clientIds.distinct(), conversationId)
        return sendTeamReceipts(queried, source = "clientId-query")
    }

    /**
     * Press the old project `ChatTeamViewModel.sendReceipt` to directly send the original SDK message.
     *
     * "Visible message" cannot be downgraded to NIMessage first and then checked back: `getMessageListByIds` is a local query.
     * Historical/cross-end messages may not be found, which means that the call chain exists but the SDK does not receive the to-be-sent list at all.
     */
    suspend fun sendTeamReceipts(messages: List<V2NIMMessage>): Boolean {
        return sendTeamReceipts(messages, source = "raw-message")
    }

    private suspend fun sendTeamReceipts(
        sourceMessages: List<V2NIMMessage>,
        source: String,
    ): Boolean {
        if (sourceMessages.isEmpty()) return false

        // Strictly align old projects ChatTeamViewModel.sendReceipt: only submit the currently visible ones each time
        // A V2NIMMessage.Retaining the single call granularity of the old project does not mean that the SDK prohibits batch sending in the same session.
        // SDK 10.11.1 will return 190002 before parameter checking when enableTeamMsgAck=false;
        // This master switch is turned on by NIMSDKInitializer and cannot be solved by modifying the list length.
        // messageConfig must be explicitly turned on and messageStatus must not have been sent yet.
        val candidates = sourceMessages.filter { msg ->
            msg.messageConfig?.isReadReceiptEnabled == true &&
                msg.messageStatus?.readReceiptSent != true
        }
        // First enter the mutually exclusive area and make the only deduplication judgment in it: when the first one is called twice concurrently and is still waiting for the SDK callback,
        // In the second article, if you only judge outside the lock, you will see the old submittedTeamReceiptIds and then print/send again.
        return teamReceiptMutex.withLock {
            val message = candidates.firstOrNull {
                it.messageClientId.orEmpty() !in submittedTeamReceiptIds
            } ?: return@withLock true
            // Mark it as submitted before calling the SDK: the SDK callback is asynchronous, and waiting for the callback to come back before writing will result in
            // The same message is submitted repeatedly by concurrent paths before the callback arrives.
            message.messageClientId?.let { submittedTeamReceiptIds += it }
            NIMLog.d(
                TAG,
                "sendTeamReceipts source=$source requested=${sourceMessages.size} pending=1",
            )
            val sent = withTimeoutOrNull(TIMEOUT_MS) {
                suspendCancellableCoroutine { cont ->
                    messageService.sendTeamMessageReceipts(
                        listOf(message),
                        object : V2NIMSuccessCallback<Void> {
                            override fun onSuccess(data: Void?) {
                                if (cont.isActive) cont.resume(true)
                            }
                        },
                        object : V2NIMFailureCallback {
                            override fun onFailure(error: V2NIMError?) {
                                NIMLog.w(
                                    TAG,
                                    "sendTeamMessageReceipts failed: " +
                                        "code=${error?.code} desc=${error?.desc} " +
                                        "count=1 conversation=" +
                                        message.conversationId,
                                )
                                if (cont.isActive) cont.resume(false)
                            }
                        },
                    )
                }
            } ?: false
            if (!sent) {
                // Retry is allowed if the sending fails; the deduplication mark will be retained only if it succeeds.
                message.messageClientId?.let { submittedTeamReceiptIds -= it }
            }
            sent
        }
    }

    /**
     * Query the read details of a single message (who has read it and who has not read it).
     *
     * Used for read details page.Align old project `ChatRepo.getTeamMessageReceiptDetail` (line 1642).
     *
     * ⚠️ `memberAccountIds` passing an empty set means **search all** (SDK semantics), do not understand it as "check 0".
     *
     * @return details; the message does not exist or the query fails and returns null
     */
    suspend fun loadTeamReadDetail(
        conversationId: String,
        clientId: String,
    ): TeamReadDetail? {
        if (conversationId.isBlank() || clientId.isBlank()) return null

        val message = queryMessages(listOf(clientId), conversationId).firstOrNull() ?: return null

        val detail = withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine<com.netease.nimlib.sdk.v2.message.V2NIMTeamMessageReadReceiptDetail?> { cont ->
                messageService.getTeamMessageReceiptDetail(
                    message,
                    emptySet(), // Empty = check all
                    object : V2NIMSuccessCallback<com.netease.nimlib.sdk.v2.message.V2NIMTeamMessageReadReceiptDetail> {
                        override fun onSuccess(data: com.netease.nimlib.sdk.v2.message.V2NIMTeamMessageReadReceiptDetail?) {
                            if (cont.isActive) cont.resume(data)
                        }
                    },
                    object : V2NIMFailureCallback {
                        override fun onFailure(error: V2NIMError?) {
                            NIMLog.w(TAG, "getTeamMessageReceiptDetail failed: ${error?.desc}")
                            if (cont.isActive) cont.resume(null)
                        }
                    },
                )
            }
        } ?: return null

        // The receipt count is on the `readReceipt` sub-object, and the account list is tiled on detail.
        //
        // ⚠️ **`readReceipt.readCount` must be used, `readAccountList.size` cannot be used**:
        // The account list may be filtered by `memberAccountIds` (SDK note: "Also acts on
        // Read and unread account list and number of people"), but the count is the real total number on the server side.
        // What is passed here is an empty set (check all), and the two should be equal; but once it is supported in the future
        // When filtering queries by members, using size will quietly cause miscalculations.
        // Align `getReadReceipt().getReadCount()` of old project `ChatReaderBaseActivity.java:140`.
        val receipt = detail.readReceipt ?: return null
        return TeamReadDetail(
            readCount = receipt.readCount,
            unReadCount = receipt.unreadCount,
            readAccountIds = detail.readAccountList.orEmpty(),
            unreadAccountIds = detail.unreadAccountList.orEmpty(),
        )
    }

    /** Check back SDK messages by clientId.Those that cannot be found (deleted) are discarded directly. */
    private suspend fun queryMessages(
        clientIds: List<String>,
        conversationId: String,
    ): List<V2NIMMessage> = runCatching {
        messageService.getMessageListByIds(clientIds, conversationId).data.orEmpty()
    }.onFailure {
        NIMLog.e(TAG, "queryMessages failed: ${it.message}")
    }.getOrDefault(emptyList())

    /** Check the receipt of a batch of messages (the caller guarantees ≤ [BATCH_SIZE]).Returns an empty list on failure. */
    private suspend fun fetchReceipts(
        batch: List<V2NIMMessage>,
    ): List<V2NIMTeamMessageReadReceipt> = withTimeoutOrNull(TIMEOUT_MS) {
        suspendCancellableCoroutine { cont ->
            messageService.getTeamMessageReceipts(
                batch,
                object : V2NIMSuccessCallback<List<V2NIMTeamMessageReadReceipt>> {
                    override fun onSuccess(data: List<V2NIMTeamMessageReadReceipt>?) {
                        if (cont.isActive) cont.resume(data.orEmpty())
                    }
                },
                object : V2NIMFailureCallback {
                    override fun onFailure(error: V2NIMError?) {
                        NIMLog.w(TAG, "getTeamMessageReceipts failed: ${error?.desc}")
                        if (cont.isActive) cont.resume(emptyList())
                    }
                },
            )
        }
    }.orEmpty()

    private companion object {
        const val TAG = "ReadReceiptService"
        const val LIB_TAG = "chatcore"
        val sharedSubmittedTeamReceiptIds: MutableSet<String> =
            Collections.synchronizedSet(mutableSetOf())

        /** Read query timed out.Read the local library, normally in milliseconds */
        const val TIMEOUT_MS = 5_000L

        /**
         * The upper limit for a single query of group receipts.
         *
         * SDK `getTeamMessageReceipts` returns 191001 for more than 50 items,
         * Not a performance recommendation but a **hard limit**.Align old project `ChatRepo.kt:1185`.
         */
        const val BATCH_SIZE = 50
    }

    /**
     * Batch logic (extracted to enable single testing).
     *
     * ## Why do we need a separate function?
     *
     * `BATCH_SIZE` is the **hard limit** of the SDK (returns 191001 if exceeded),
     * But the boundary of "how many batches of 51 will be divided into" can only be known by running through it.
     * After extracting it into a pure function, you can directly assert it without needing an SDK.
     *
     * Boundary: 50 → 1 batch; 51 → 2 batches (50+1); 100 → 2 batches; 101 → 3 batches.
     */
    internal fun splitBatches(size: Int): Int {
        if (size <= 0) return 0
        return (size + BATCH_SIZE - 1) / BATCH_SIZE
    }
}
