/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.V2NIMProgressCallback
import com.netease.nimlib.sdk.v2.message.V2NIMMessage
import com.netease.nimlib.sdk.v2.message.V2NIMMessageService
import com.netease.nimlib.sdk.v2.message.result.V2NIMMessageListResult
import com.netease.nimlib.sdk.v2.message.enums.V2NIMMessageQueryDirection
import com.netease.nimlib.sdk.v2.message.option.V2NIMMessageListOption
import com.netease.nimlib.sdk.v2.message.params.V2NIMMessageRevokeParams
import com.netease.nimlib.sdk.v2.message.result.V2NIMSendMessageResult
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.nimlib.sdk.v2.message.V2NIMMessageCreator
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import com.netease.nimlib.sdk.v2.conversation.enums.V2NIMConversationType
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.message.V2NIMMessageRefer

/**
 * SDK call encapsulation of messages.
 *
 * ## Only encapsulate calls that are "stateful/requiring multiple callbacks/requiring normalization errors"
 *
 * The established strategy of the project is "transparent SDK calls are not encapsulated, and the UI is directly adjusted."What is encapsulated here does not meet this condition:
 *
 * | Method | Why encapsulation |
 * | --- | --- |
 * | [loadHistory] | To handle anchor / paging / direction |
 * | [send] | Progress callback to be hung |
 * | [revoke] / [delete] / [MessageActionsService.mark] | Error code to be normalized |
 *
 * Single queries such as read receipts and translations are **not encapsulated** and are directly adjusted by the UI layer.
 *
 * ## ⚠️ Each method has a timeout
 *
 * `suspendCancellableCoroutine` As long as one callback branch is not triggered,
 * The coroutine hangs forever - no error is reported, no crash occurs, and the log cannot be seen.
 *
 * This pitfall was encountered by the previous module: `getTeamInfo` When the wrong type is passed, neither callback is triggered.
 * The performance is "no response after clicking", and I checked it for a long time.So **always** add `withTimeoutOrNull` here.
 */
class MessageService {

    private val service: V2NIMMessageService
        get() = NIMClient.getService(V2NIMMessageService::class.java)

    /**
     * Pull historical messages and return "Are there more" at the same time?
     *
     * @param conversationId conversation
     * @param anchorClientId **clientId** of the anchor message.
     *   Empty string = pull the latest; otherwise pull the previous message ("load more")
     *
     *   ⚠️ Must be clientId not serverId:
     *   The documentation for `V2NIMMessageService.getMessageListByIds` clearly states
     *   "@param messageClientIds The message **client ID** list to be queried",
     *   And **only check the local database**.Passing serverId will return empty → the anchor point cannot be obtained →
     *   The entire link failed silently to load more links (tested on 2026-12-07).
     * @param limit number of items per page.First time 30, v4 manifest requirements
     * @return Returns null on failure or timeout (the UI will display "Loading failed" instead of "No more" accordingly)
     */
    suspend fun loadHistory(
        conversationId: String,
        anchorClientId: String = "",
        limit: Int = DEFAULT_LIMIT,
    ): HistoryPage? {
        val builder = V2NIMMessageListOption.V2NIMMessageListOptionBuilder
            .builder(conversationId)
            .withDirection(V2NIMMessageQueryDirection.V2NIM_QUERY_DIRECTION_DESC)
            .withLimit(limit)

        // When there is an anchor point, pull forward from the anchor point; the SDK's DESC direction + anchor means "earlier than this one"
        if (anchorClientId.isNotBlank()) {
            val anchor = queryMessageByClientId(conversationId, anchorClientId)
            if (anchor == null) {
                NIMLog.w(TAG, "loadHistory: anchor not found by clientId=$anchorClientId")
                return null
            }
            builder.withAnchorMessage(anchor)
        }

        val option = builder.build()

        return withTimeoutOrNull(QUERY_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                // ⚠️ Must use `getMessageListEx` instead of `getMessageList`.
                //
                // The latter only returns `List<V2NIMMessage>` and cannot get "Are there any more"——
                // Before, I could only rely on `raw.size >= PAGE_SIZE` to guess:
                //   - When there are exactly 30 items left, it is judged as "there are more", and you pull again to get an empty list;
                //   - When a part of the local area is filtered out, the size becomes smaller and is judged as "no more".
                //     So **Historical messages can never be loaded** (Problem 1 reported by users in actual testing).
                //
                // `getMessageListEx` returns `V2NIMMessageListResult`,
                // Among them, `hasMore()` is the authoritative judgment given by the server.
                service.getMessageListEx(
                    option,
                    object : V2NIMSuccessCallback<V2NIMMessageListResult> {
                        override fun onSuccess(data: V2NIMMessageListResult?) {
                            if (!cont.isActive) return
                            val page = HistoryPage(
                                messages = data?.messages.orEmpty(),
                                hasMore = data?.hasMore() ?: false,
                            )
                            cont.resume(page)
                        }
                    },
                    object : V2NIMFailureCallback {
                        override fun onFailure(error: V2NIMError?) {
                            NIMLog.e(TAG, "loadHistory failed: ${error?.desc}")
                            if (cont.isActive) cont.resume(null)
                        }
                    },
                )
            }
        }
    }

    /**
     * A page of historical news.
     *
     * @param messages message list (time **descending**, that is, latest first - the original order of the SDK)
     * @param hasMore Whether there are earlier messages on the server
     */
    data class HistoryPage(
        val messages: List<V2NIMMessage>,
        val hasMore: Boolean,
    )

    /**
     * Send message.
     *
     * @param message Constructed message to be sent (created with `V2NIMMessageCreator`)
     * @param conversationId target conversation
     * @param onProgress Attachment upload progress 0..100; plain text will not be called back
     * @return successfully sent message (**with serverId**); returns null on failure or timeout
     */
    suspend fun send(
        message: V2NIMMessage,
        conversationId: String,
        onProgress: (Int) -> Unit = {},
        mention: MentionPayload? = null,
        /** Whether to enable read receipts.Normal sending defaults to true (aligned with the old project showRead); the forwarding link transparently transmits the old project showRead. */
        readReceiptEnabled: Boolean = true,
    ): V2NIMMessage? = withTimeoutOrNull(SEND_TIMEOUT_MS) {
        // @The data must be written into the message (serverExtension) and parameters (targetConfig) before sending, both are indispensable
        mention?.let { MentionAttachment.attachMentionToMessage(message, it) }

        suspendCancellableCoroutine { cont ->
            service.sendMessage(
                message,
                conversationId,
                SendParamsFactory.build(mention, readReceiptEnabled),
                object : V2NIMSuccessCallback<V2NIMSendMessageResult> {
                    override fun onSuccess(
                        data: V2NIMSendMessageResult?,
                    ) {
                        if (cont.isActive) cont.resume(data?.message)
                    }
                },
                object : V2NIMFailureCallback {
                    override fun onFailure(error: V2NIMError?) {
                        NIMLog.e(TAG, "send failed: ${error?.desc}")
                        if (cont.isActive) cont.resume(null)
                    }
                },
                object : V2NIMProgressCallback {
                    override fun onProgress(progress: Int) {
                        // The progress callback may be in the main thread or in the sub-thread, just throw it directly.
                        // The caller (ViewModel) is responsible for updating the status by cutting threads
                        if (cont.isActive) runCatching { onProgress(progress) }
                    }
                },
            )
        }
    }

    /**
     * Construct a **local temporary message** (not yet sent).
     *
     * ## Why create temporary messages first?
     *
     * The time between when the user click is sent and when the server returns (maybe hundreds of milliseconds to a few seconds),
     * This message must first appear in the list, otherwise the user will think that it has not been clicked and click repeatedly.
     *
     * Characteristics of temporary messages:
     * - `messageServerId` is empty
     * - `status = SENDING`
     * - `createTime` uses **local time** (it will be overwritten by the real time after the server returns)
     *
     * @param text text content
     * @param conversationId target conversation
     * @param selfAccountId current account, used to construct `senderId`
     * @param senderName own display name (for local echo)
     */
    fun createLocalText(
        text: String,
        conversationId: String,
        selfAccountId: String,
        senderName: String,
        senderAvatar: String,
    ): Pair<NIMessage, V2NIMMessage> {
        // ⚠️ clientId **must come from createTextMessage()** of SDK and cannot be generated by yourself.
        //
        // Reason: V2NIMMessage.messageClientId of SDK is read-only (no setter),
        // The clientId of the message has been determined when creatingTextMessage.
        // If the local temporary message uses another ID, the two cannot be matched after being sent successfully.
        // There will be two duplicates of "temporary message + server message" in the list.
        //
        // So here we create a message first, and then read out its clientId to create a temporary message.
        val sdkMessage = V2NIMMessageCreator.createTextMessage(text)
        return buildLocal(
            clientId = sdkMessage.messageClientId.orEmpty(),
            conversationId = conversationId,
            selfAccountId = selfAccountId,
            senderName = senderName,
            senderAvatar = senderAvatar,
            content = Content.Text(text),
        ) to sdkMessage
    }

    /**
     * Create a **local temporary picture message** (not sent yet).
     *
     * The same idea as [createLocalText]: let the message appear on the screen first, and then actually send it.
     *
     * ## Why should we also store the local path in Content?
     *
     * Only after the image message is actually uploaded, the SDK will have a usable remote URL.but before the upload is complete
     * (Maybe several seconds), the interface needs to display something first.So `Content.Image.path` stores the local path,
     * The UI layer reads the path first and can output the image immediately without waiting for the network.
     *
     * @param path absolute path of local image (must exist and be readable)
     * @param width original image width (pixels); if 0 is passed, the SDK will measure it by itself
     * @param height original image height (pixels); if 0 is passed, the SDK will measure it by itself
     */
    fun createLocalImage(
        path: String,
        width: Int,
        height: Int,
        conversationId: String,
        selfAccountId: String,
        senderName: String,
        senderAvatar: String,
    ): Pair<NIMessage, V2NIMMessage> {
        // Please see the official documentation for the parameter order: imagePath, name, sceneName, width, height
        // Pass null for sceneName to use the default storage scene (old project MessageParamBuildUtils also passes null)
        val sdkMessage = V2NIMMessageCreator.createImageMessage(
            path,
            path.substringAfterLast('/'),
            null,
            width,
            height,
        )
        val clientId = sdkMessage.messageClientId.orEmpty()

        return buildLocal(
            clientId = clientId,
            conversationId = conversationId,
            selfAccountId = selfAccountId,
            senderName = senderName,
            senderAvatar = senderAvatar,
            content = Content.Image(
                url = "",
                path = path,
                width = width,
                height = height,
            ),
        ) to sdkMessage
    }

    /**
     * Create a **local temporary voice message** (not sent yet).
     *
     * ## `duration` The unit is milliseconds (corrected on 2026-12-07)
     *
     * ⚠️ There was a transmission of seconds, causing all voices to be displayed for 1 second.Empirical evidence: The old project in the database `dur` is
     * `60000`/`11154` (milliseconds). After passing seconds in this item, it is `5`/`39` (seconds). Both units are mixed in the same field.
     * Milliseconds are now unified across all links.
     *
     * @param path local audio absolute path (must exist)
     * @param durationMs duration (milliseconds)
     */
    fun createLocalAudio(
        path: String,
        durationMs: Long,
        conversationId: String,
        selfAccountId: String,
        senderName: String,
        senderAvatar: String,
    ): Pair<NIMessage, V2NIMMessage> {
        val sdkMessage = V2NIMMessageCreator.createAudioMessage(
            path,
            path.substringAfterLast('/'),
            // If sceneName is passed null, the default storage scene will be used, consistent with the picture message.
            null,
            // Pass milliseconds, consistent with the old engineering data unit (see the method annotation for evidence)
            durationMs.coerceAtLeast(MILLIS_PER_SECOND).toInt(),
        )

        return buildLocal(
            clientId = sdkMessage.messageClientId.orEmpty(),
            conversationId = conversationId,
            selfAccountId = selfAccountId,
            senderName = senderName,
            senderAvatar = senderAvatar,
            content = Content.Audio(
                url = "",
                path = path,
                durationMs = durationMs,
            ),
        ) to sdkMessage
    }

    /**
     * Create a **local temporary file message** (not sent yet).
     *
     * ## Why is the file name passed separately?
     *
     * What `path.substringAfterLast('/')` gets may already be the renamed cache file name.
     * (such as `xxx_cache_20261205.pdf`), and what the user sees should be the **original file name**.
     * The old project `sendFileMessage(path, fileName, ...)` is also transferred separately.
     *
     * @param path absolute path of local file
     * @param fileName file name for display (including extension)
     * @param size file size (bytes)
     */
    fun createLocalFile(
        path: String,
        fileName: String,
        size: Long,
        conversationId: String,
        selfAccountId: String,
        senderName: String,
        senderAvatar: String,
    ): Pair<NIMessage, V2NIMMessage> {
        val sdkMessage = V2NIMMessageCreator.createFileMessage(
            path,
            fileName,
            // sceneName passes null to store the default scene, which is consistent with the picture/voice
            null,
        )

        return buildLocal(
            clientId = sdkMessage.messageClientId.orEmpty(),
            conversationId = conversationId,
            selfAccountId = selfAccountId,
            senderName = senderName,
            senderAvatar = senderAvatar,
            content = Content.File(
                url = "",
                path = path,
                name = fileName,
                size = size,
            ),
        ) to sdkMessage
    }

    /**
     * Create a **local temporary video message** (not sent yet).
     *
     * ## The duration unit is milliseconds (corrected by real machine verification on 2026-12-24)
     *
     * `createVideoMessage(path, name, sceneName, duration, width, height)`
     * `duration` is passed in in milliseconds like audio; `att.duration` read back by the SDK is also in milliseconds.
     * Previously, the millisecond ceil was converted into seconds and then transmitted. After the 6.8-second video was sent, it was displayed as 0:00 (only 7 left in the SDK).
     *
     * @param durationMs duration (milliseconds)
     * @param width video width (pixels)
     * @param height video height (pixels)
     */
    fun createLocalVideo(
        path: String,
        durationMs: Long,
        width: Int,
        height: Int,
        conversationId: String,
        selfAccountId: String,
        senderName: String,
        senderAvatar: String,
    ): Pair<NIMessage, V2NIMMessage> {
        val sdkMessage = V2NIMMessageCreator.createVideoMessage(
            path,
            path.substringAfterLast('/'),
            null,
            durationMs.toInt(),
            width,
            height,
        )

        return buildLocal(
            clientId = sdkMessage.messageClientId.orEmpty(),
            conversationId = conversationId,
            selfAccountId = selfAccountId,
            senderName = senderName,
            senderAvatar = senderAvatar,
            content = Content.Video(
                url = "",
                path = path,
                width = width,
                height = height,
                durationMs = durationMs,
            ),
        ) to sdkMessage
    }

    /**
     * Really send the temporary message created by [createLocalText] / [createLocalImage].
     *
     * @return Successfully sent server message (with serverId); returns null on failure or timeout.
     *   **The caller must replace the temporary message with the return value of `messageClientId`**——
     *   The SDK will retain the clientId we passed in, which is a prerequisite for correspondence.
     */
    suspend fun sendLocal(
        local: NIMessage,
        sdkMessage: V2NIMMessage,
        onProgress: (Int) -> Unit = {},
        mention: MentionPayload? = null,
    ): NIMessage? {
        val sent = send(sdkMessage, local.conversationId, onProgress, mention) ?: return null
        return mapSent(sent, local)
    }

    /**
     * Actually send the reply message (a temporary message with a quote).
     *
     * The difference between ## and [sendLocal]
     *
     * The only difference is that `replyMessage` is sent instead of `sendMessage` - the SDK will
     * Write `threadReply` into the message, and the server will establish the message string relationship accordingly.
     *
     * ## Why is the quoted message not posted if it cannot be found?
     *
     * The product only supports Thread replies.The SDK cannot be constructed when the original message cannot be found.
     * `replyMessage` relationship, therefore abort this sending to avoid sending the reply explicitly initiated by the user.
     * Silence is downgraded to a normal message.
     *
     * @param local local temporary message (must have [NIMessage.quoted])
     * @return Send a successful message; return null on failure or timeout
     */
    suspend fun sendLocalReply(
        local: NIMessage,
        sdkMessage: V2NIMMessage,
        onProgress: (Int) -> Unit = {},
        mention: MentionPayload? = null,
    ): NIMessage? {
        val replyToClientId = local.replyToId
        val origin = if (replyToClientId.isNotBlank()) {
            queryByClientId(local.conversationId, replyToClientId)
        } else {
            null
        }

        val originMessage = origin ?: run {
            NIMLog.w(TAG, "reply origin missing, abort Thread reply: $replyToClientId")
            return null
        }
        // The Thread relationship is only established through SDK replyMessage, and the compatibility serverExtension is not written.
        val sent = reply(
            sdkMessage,
            originMessage,
            local.conversationId,
            onProgress,
            mention,
        ) ?: return null

        return mapSent(sent, local)
    }

    /**
     * Unified mapping after successful sending.
     *
     * The reference information directly follows the one in the local temporary message: **No re-checking**.
     * Reason: The local copy is checked when the user clicks "Reply", and the time it takes to send will not change the original message content;
     * Checking it again not only requires one more SQLite read, but it may also suddenly change because the original message has just been withdrawn by others.
     * "Message deleted" - The reference block of the message just sent suddenly changed, which looks like a bug.
     */
    private fun mapSent(sent: V2NIMMessage, local: NIMessage): NIMessage {
        val mapped = MessageMapper.map(
            raw = sent,
            selfAccountId = local.senderId,
            conversationType = local.conversationType,
            sender = MessageMapper.SenderInfo(
                accountId = local.senderId,
                displayName = local.senderName,
                avatar = local.senderAvatar,
            ),
        )
        // ⚠️ The replyToId must be retained at the same time (2026-12-07 fixed "The reply I sent does not display the reference")
        //
        // Just copying `quoted` is not enough: the `threadReply` of the SDK is often empty when it is first issued.
        // (The thread relationship is established asynchronously by the server), `replyToId` will become an empty string; and
        // The first line of `ChatViewModel.attachQuotes()` is judged by replyToId. If it is empty, it will be skipped as a whole.
        // Discard `quoted` together.The local replyToId is determined before sending and is more reliable.
        return mapped.copy(
            replyToId = local.replyToId.ifBlank { mapped.replyToId },
            quoted = local.quoted,
        )
    }

    /**
     * Assemble a local temporary message.
     *
     * ## Why take it out?
     *
     * The fields for text, pictures, future voice/files, and temporary messages are almost exactly the same.
     * Only [content] is different.The consequences of copying and pasting are: changing the "status initial value" or
     * During "session type inference", if a certain type of message is missed, a certain type will appear on the interface.
     * The message status is wrong, or it goes to the wrong session - this kind of bug is extremely difficult to find.
     */
    private fun buildLocal(
        clientId: String,
        conversationId: String,
        selfAccountId: String,
        senderName: String,
        senderAvatar: String,
        content: Content,
    ): NIMessage = NIMessage(
        key = MessageMapper.buildKey("", clientId),
        messageClientId = clientId,
        messageServerId = "",
        conversationId = conversationId,
        conversationType = MessageMapper.mapConversationType(
            // Inferred from conversationId: The format of demo is `xxx|type|yyy`
            if (conversationId.split("|").getOrNull(1) == "2") {
                V2NIMConversationType
                    .V2NIM_CONVERSATION_TYPE_TEAM
            } else {
                V2NIMConversationType
                    .V2NIM_CONVERSATION_TYPE_P2P
            },
        ),
        senderId = selfAccountId,
        senderName = senderName,
        senderAvatar = senderAvatar,
        createTime = System.currentTimeMillis(),
        isSelf = true,
        status = MessageStatus.SENDING,
        progress = 0,
        content = content,
        // Read receipts are enabled by default for normal sending (see SendParamsFactory), which is consistent with the sending parameters;
        // After the server message is successfully sent, the real value will be remapped by MessageMapper.
        readReceiptEnabled = true,
    )

    /**
     * Withdraw the message.
     *
     * @return true = Withdrawal successful.Returns false on failure (UI prompts "Withdrawal failed")
     */
    suspend fun revoke(clientId: String, conversationId: String): RevokeResult =
        withTimeoutOrDefault(REVOKE_TIMEOUT_MS, RevokeResult.FAILED) { cont ->
            // clientId: `getMessageListByIds` only recognizes client ID (see queryMessageByClientId description)
            val message = queryMessageByClientId(conversationId, clientId)
            if (message == null) {
                NIMLog.w(TAG, "revoke: message not found by clientId=$clientId")
                cont.resume(RevokeResult.FAILED)
                return@withTimeoutOrDefault
            }
            // The timeout is handled by `withTimeoutOrDefault`, which only handles success/failure.
            service.revokeMessage(
                message,
                // Use default recall parameters: without custom postscript,
                // Copywriting is generated from the UI layer by pressing "Withdraw by yourself/Withdraw by the other party"
                V2NIMMessageRevokeParams.V2NIMMessageRevokeParamsBuilder.builder().build(),
                object : V2NIMSuccessCallback<Void> {
                    override fun onSuccess(data: Void?) {
                        if (cont.isActive) cont.resume(RevokeResult.SUCCESS)
                    }
                },
                object : V2NIMFailureCallback {
                    override fun onFailure(error: V2NIMError?) {
                        NIMLog.e(TAG, "revoke failed: code=${error?.code} desc=${error?.desc}")
                        if (cont.isActive) {
                            // The old project `RES_REVOKE_TIMEOUT = 107314` alone prompts "The withdrawal time has expired".
                            // The rest will all be "withdrawal failed".
                            cont.resume(
                                if (error?.code == ERR_REVOKE_TIMEOUT) {
                                    RevokeResult.TIMEOUT
                                } else {
                                    RevokeResult.FAILED
                                },
                            )
                        }
                    }
                },
            )
        }

    /**
     * Delete message.
     *
     * @param deleteFromServer Whether to delete from the server at the same time (multi-end synchronization).
     *   Pass false for single chat "Delete local"; pass true for "Delete completely"
     */
    suspend fun delete(
        clientId: String,
        conversationId: String,
        deleteFromServer: Boolean = false,
    ): Boolean = withTimeoutOrDefault(DELETE_TIMEOUT_MS, false) { cont ->
        // The SDK requires a V2NIMMessage object, and NIMessage does not hold it,
        // So here you press **clientId** to retrieve it from the local library (check synchronously, no network).
        // If the message cannot be retrieved, the message has been deleted - treat it as a success to prevent users from seeing "Deletion failed"
        // But the message could never be found.
        val message = queryMessageByClientId(conversationId, clientId)
        if (message == null) {
            cont.resume(true)
            return@withTimeoutOrDefault
        }
        service.deleteMessage(
            message,
            conversationId,
            deleteFromServer,
            object : V2NIMSuccessCallback<Void> {
                override fun onSuccess(data: Void?) {
                    if (cont.isActive) cont.resume(true)
                }
            },
            object : V2NIMFailureCallback {
                override fun onFailure(error: V2NIMError?) {
                    NIMLog.e(TAG, "delete failed: ${error?.desc}")
                    if (cont.isActive) cont.resume(false)
                }
            },
        )
    }

    /**
     * Reply to a message.
     *
     * ## Why not "change the extension fields after sending"
     *
     * The reply of NIM v2 goes **Thread**: SDK writes `threadReply` into the message when sending.
     * The server establishes a message string relationship accordingly.Adding fields after sending cannot change the relationship, nor can the other party get it.
     *
     * The old project `ChatBaseViewModel.replyMessage()` took this path
     * （`ChatRepo.replyMessage` → `V2MessageProvider.replyMessage`），
     * Therefore, the reply messages sent by both parties can recognize each other.
     *
     * @param message Constructed message to be sent (`V2NIMMessageCreator.createTextMessage(...)`)
     * @param replyTo The message being replied to (**must be the original SDK object** and cannot be replaced by clientId)
     * @param conversationId target conversation
     * @param onProgress Attachment upload progress 0..100
     * @return Successfully sent message (with serverId and threadReply); returns null on failure or timeout
     */
    suspend fun reply(
        message: V2NIMMessage,
        replyTo: V2NIMMessage,
        conversationId: String,
        onProgress: (Int) -> Unit = {},
        mention: MentionPayload? = null,
    ): V2NIMMessage? = withTimeoutOrNull(SEND_TIMEOUT_MS) {
        mention?.let { MentionAttachment.attachMentionToMessage(message, it) }

        suspendCancellableCoroutine { cont ->
            service.replyMessage(
                message,
                replyTo,
                SendParamsFactory.build(mention),
                object : V2NIMSuccessCallback<V2NIMSendMessageResult> {
                    override fun onSuccess(data: V2NIMSendMessageResult?) {
                        if (cont.isActive) cont.resume(data?.message)
                    }
                },
                object : V2NIMFailureCallback {
                    override fun onFailure(error: V2NIMError?) {
                        NIMLog.e(TAG, "reply failed: ${error?.desc}")
                        if (cont.isActive) cont.resume(null)
                    }
                },
                object : V2NIMProgressCallback {
                    override fun onProgress(progress: Int) {
                        if (cont.isActive) runCatching { onProgress(progress) }
                    }
                },
            )
        }
    }

    /**
     * Check back the referenced original message by clientId.
     *
     * ## Why not read the `threadReply` object directly?
     *
     * `threadReply` is just a reference to (`V2NIMMessageRefer`),
     * There is only senderId / clientId / time, **no body**.
     * To display "Lucas Reed: Hello, I am..." in the quote block, you must get the original message text and the sender's nickname.
     *
     * Old projects also need to be reviewed: `MessageHelper.getReplyMessageInfo()` →
     * `ChatRepo.getMessageListByRefers()`。
     *
     * Here we use **synchronous version** `getMessageListByIds(ids, conversationId)`:
     * Check the local library first, there is no network overhead.If not found (the message has expired and been cleared), null is returned.
     * The UI displays "Message deleted" - consistent with the downgrade of the old project `getReplyContent`.
     *
     * @param conversationId conversation, SDK needs it to locate local shards
     * @param clientId clientId of the referenced message
     */
    fun queryByClientId(conversationId: String, clientId: String): V2NIMMessage? = runCatching {
        if (clientId.isBlank()) return@runCatching null
        service.getMessageListByIds(listOf(clientId), conversationId).data?.firstOrNull()
    }.getOrNull()

    /** Read the SDK raw message of the current session, used for calls such as read receipts that must preserve the SDK configuration. */
    fun queryMessagesByClientIds(
        conversationId: String,
        clientIds: List<String>,
    ): List<V2NIMMessage> = runCatching {
        if (conversationId.isBlank() || clientIds.isEmpty()) return@runCatching emptyList()
        service.getMessageListByIds(clientIds.distinct(), conversationId).data.orEmpty()
    }.getOrDefault(emptyList())

    /**
     * Check a message by serverId.
     *
     * Purpose: Anchor point when "loading more"; SDK original object is required when recalling/deleting/reverting.
     * Some interfaces of the SDK only accept `V2NIMMessage`, not id, and [NIMessage] does not hold it.
     * So check it back here.
     *
     * Here we use **synchronous version** `getMessageListByIds(ids, conversationId)`:
     * The local database is checked, there is no network overhead, and it will not hang due to lost callbacks.
     */
    fun queryMessageByClientId(
        conversationId: String,
        clientId: String,
    ): V2NIMMessage? = runCatching {
        service.getMessageListByIds(listOf(clientId), conversationId).data?.firstOrNull()
    }.getOrNull()

    /** Press [V2NIMMessageRefer] to check the message (second level fallback).The old project `ChatRepo.queryRevokedMessage` has the same structure. */
    suspend fun queryMessageByRefer(refer: V2NIMMessageRefer): V2NIMMessage? =
        withTimeoutOrDefault(QUERY_TIMEOUT_MS, null) { cont ->
            val resume: (V2NIMMessage?) -> Unit = { if (cont.isActive) cont.resume(it) }
            service.getMessageListByRefers(
                listOf(refer),
                { list -> resume(list?.firstOrNull()) },
                {
                    e ->
                    NIMLog.e(TAG, "getMessageListByRefers failed: ${e?.desc}")
                    resume(null)
                },
            )
        }

    /**
     * Unified "timeout + default value" template.
     *
     * It was extracted to avoid writing every method `withTimeoutOrNull { suspendCancellableCoroutine { } }`,
     * Also to force every call to have a timeout - this is a hard rule of the project.
     */
    private suspend fun <T> withTimeoutOrDefault(
        timeoutMs: Long,
        default: T,
        block: (kotlinx.coroutines.CancellableContinuation<T>) -> Unit,
    ): T = withTimeoutOrNull(timeoutMs) {
        suspendCancellableCoroutine { cont -> block(cont) }
    } ?: default

    private companion object {
        const val TAG = "MessageService"
        const val LIB_TAG = "chatcore"

        /** Number of items per page, v4 list: "First 30 items" */
        const val DEFAULT_LIMIT = 30

        /**
         * Query timed out.It takes longer than transmission, but shorter than user patience.
         *
         * Take 8 seconds: It may take 3~5 seconds to pull 30 messages with attachments for the first time under a weak network.
         */
        const val QUERY_TIMEOUT_MS = 8_000L

        /** Send timeout.Attachment upload may take longer, take 60 seconds */
        const val SEND_TIMEOUT_MS = 60_000L

        const val REVOKE_TIMEOUT_MS = 8_000L

        /** Recall timeout error code (align to old project `RES_REVOKE_TIMEOUT = 107314`) */
        const val ERR_REVOKE_TIMEOUT = 107314

        const val DELETE_TIMEOUT_MS = 8_000L
        const val MARK_TIMEOUT_MS = 8_000L

        /**
         * Translation timed out.
         *
         * Longer than 8s for deletion/withdrawal: translation needs to adjust third-party NLP service, cold start for the first time
         * Occasionally it may take 10s+.Give 15s because "slow but successful" is better than "fast but fail"——
         * If the translation fails, users will think that the function is broken.
         */
        const val TRANSLATE_TIMEOUT_MS = 15_000L

        const val MILLIS_PER_SECOND = 1_000L
    }
}
