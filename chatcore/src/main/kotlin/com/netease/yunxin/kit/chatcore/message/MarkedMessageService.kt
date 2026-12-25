/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.message.V2NIMMessage
import com.netease.nimlib.sdk.v2.message.V2NIMMessagePin
import com.netease.nimlib.sdk.v2.message.V2NIMMessageRefer
import com.netease.nimlib.sdk.v2.message.V2NIMMessageService
import com.netease.nimlib.sdk.v2.message.attachment.V2NIMMessageFileAttachment
import com.netease.nimlib.sdk.v2.message.attachment.V2NIMMessageAudioAttachment
import com.netease.nimlib.sdk.v2.message.attachment.V2NIMMessageImageAttachment
import com.netease.nimlib.sdk.v2.message.attachment.V2NIMMessageLocationAttachment
import com.netease.nimlib.sdk.v2.message.attachment.V2NIMMessageVideoAttachment
import com.netease.nimlib.sdk.v2.message.enums.V2NIMMessageType
import com.netease.yunxin.kit.chatcore.log.NIMLog
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * SDK call for Mark message list.
 *
 * ## Reason for separation from [MessageService]
 *
 * [MessageService] manages "single message operations" (send/withdraw/delete/mark one).
 * Here is the "Mark list for the entire session" - the query path is completely different:
 * First `getPinnedMessageList` takes the Mark record, and then press refer to batch fill in the message content.
 * Mixing in that class would make it even longer (on the order of 800 lines).
 *
 * ## ⚠️ Why it is necessary to check in two steps
 *
 * `getPinnedMessageList` returns [V2NIMMessagePin],
 * It only has [V2NIMMessageRefer] (the message reference) and no message body.
 * If you want to display "what is written in this marked message", you must press refer again to view the complete message.
 * （`getMessageListByRefers`）。
 *
 * The consequences of only checking the first step: there are only avatars and time on the card, and the text is blank.
 */
class MarkedMessageService {

    private val service: V2NIMMessageService
        get() = NIMClient.getService(V2NIMMessageService::class.java)

    /**
     * Pull all Mark messages of the session.
     *
     * @param conversationId conversation id
     * @return according to Mark time **reverse order** (the latest mark is first); if it fails or there is no data, an empty list will be returned
     *
     * Reasons for returning an empty list instead of Result.failure:
     * "No Mark message" and "Query failed" are both empty on the UI.
     * The caller does not need to create a separate interface for failure.Failure will be logged.
     */
    suspend fun loadMarkedMessages(conversationId: String): List<V2NIMMessage> {
        if (conversationId.isBlank()) return emptyList()

        val marks = fetchMarks(conversationId)
        if (marks.isEmpty()) return emptyList()

        // Step 2: Press refer to get complete messages in batches.
        //
        // Transmit all referrers at once: SDK internal subcontracting on demand,
        // And the Mark list itself will not be very long (the server has an upper limit on the number).
        val refers = marks.mapNotNull { it.messageRefer }
        if (refers.isEmpty()) return emptyList()

        val messages = fetchMessagesByRefers(refers)

        // Sort by Mark time in reverse order, not by message creation time:
        // The user just marked a **very old** message, it should appear at the top,
        // Otherwise, when the user clicks on the Mark page, they will think that "the item marked just now is not effective."
        val markTimeByClientId = marks.associate { mark ->
            mark.messageRefer?.messageClientId.orEmpty() to mark.createTime
        }
        return messages.sortedByDescending { msg ->
            markTimeByClientId[msg.messageClientId] ?: 0L
        }
    }

    /**
     * Only get "which messages are in Mark status", not the message body.
     *
     * ## Why does the chat page not use [loadMarkedMessages]?
     *
     * [loadMarkedMessages] will do two steps: check the Mark list → **Press refer to check the complete messages in batches**.
     * All the chat page needs is "which clientId should be marked".
     * The text of the message is already in the list, and checking it again is a waste of a network round trip.
     *
     * So here is just the first step.
     *
     * ## Use clientId instead of serverId as key
     *
     * Align old project `ChatRepo`:
     * - `fillMessageWithPin` (line 1202) uses `it?.messageRefer?.messageClientId` to build a map
     * - `getPinnedMessageList` (line 1348) matches `messageRefer?.messageClientId == it.messageClientId`
     *
     * The local message does not have serverId but only clientId before it is sent successfully.
     * Using serverId as key will miss messages that are marked as soon as they are sent.
     *
     * @return messageClientId collection in Mark state; returns empty collection on failure
     */
    suspend fun unmark(messageClientId: String, conversationId: String): Boolean {
        if (messageClientId.isBlank() || conversationId.isBlank()) return false
        val refer = fetchMarks(conversationId)
            .firstOrNull { it.messageRefer?.messageClientId == messageClientId }
            ?.messageRefer
            ?: return false
        val message = fetchMessagesByRefers(listOf(refer)).firstOrNull() ?: return false
        return withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                service.unpinMessage(
                    message,
                    conversationId,
                    V2NIMSuccessCallback { if (cont.isActive) cont.resume(true) },
                    V2NIMFailureCallback { error ->
                        NIMLog.w(TAG, "unmark failed: ${error?.desc}")
                        if (cont.isActive) cont.resume(false)
                    },
                )
            }
        } ?: false
    }

    suspend fun loadMarkedClientIds(conversationId: String): Set<String> {
        return loadMarkedClientOperators(conversationId).keys
    }

    /**
     * Pull the "Message clientId → Mark operator account" of the Mark message.
     *
     * The Mark prompt line on the chat page shows the **marked person**, not the original message sender;
     * `V2NIMMessagePin.operatorId` only exists in pin records, and the message body does not have this field.
     * No additional checking of the message body is required, and only one list request of [fetchMarks] is reused.
     */
    suspend fun loadMarkedClientOperators(conversationId: String): Map<String, String> {
        if (conversationId.isBlank()) return emptyMap()
        return fetchMarks(conversationId)
            .mapNotNull { pin ->
                val clientId = pin.messageRefer?.messageClientId.orEmpty()
                if (clientId.isBlank()) null else clientId to pin.operatorId.orEmpty()
            }
            .toMap()
    }

    private suspend fun fetchMarks(conversationId: String): List<V2NIMMessagePin> {
        val result = withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                service.getPinnedMessageList(
                    conversationId,
                    V2NIMSuccessCallback { data -> cont.resume(data.orEmpty()) },
                    V2NIMFailureCallback { error: V2NIMError? ->
                        NIMLog.w(TAG, "getPinnedMessageList failed: ${error?.code} ${error?.desc}")
                        cont.resume(emptyList())
                    },
                )
            }
        }
        if (result == null) NIMLog.w(TAG, "getPinnedMessageList timeout: $conversationId")
        return result.orEmpty()
    }

    private suspend fun fetchMessagesByRefers(refers: List<V2NIMMessageRefer>): List<V2NIMMessage> {
        val result = withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                service.getMessageListByRefers(
                    refers,
                    V2NIMSuccessCallback { data -> cont.resume(data.orEmpty()) },
                    V2NIMFailureCallback { error: V2NIMError? ->
                        NIMLog.w(TAG, "getMessageListByRefers failed: ${error?.code} ${error?.desc}")
                        cont.resume(emptyList())
                    },
                )
            }
        }
        if (result == null) NIMLog.w(TAG, "getMessageListByRefers timeout, size=${refers.size}")
        return result.orEmpty()
    }

    /**
     * Compress a message into a line of text called "card text".
     *
     * ## Why do it here instead of in the UI layer
     *
     * The value logic of each type is "field name of SDK attachment", which belongs to data layer knowledge.
     * The UI layer can get the finished text like `[Image]` / `[Voice] 6"` and display it directly.
     * No need to know where `V2NIMMessageAudioAttachment.duration` is.
     *
     * ## Differences from chat page bubbles
     *
     * Mark cards are **text-only cards**: no thumbnails for pictures, no player for voices.
     * The main text in the design draft is just a paragraph of text, and all types are reduced to a summary.
     */
    fun summarize(message: V2NIMMessage): MarkedSummary {
        val type = message.messageType
        val text = message.text.orEmpty().trim()

        return when (type) {
            V2NIMMessageType.V2NIM_MESSAGE_TYPE_TEXT ->
                MarkedSummary(kind = MarkedKind.TEXT, text = text)

            V2NIMMessageType.V2NIM_MESSAGE_TYPE_IMAGE -> {
                // Thumbnails should use: address + original width and height (calculate the ratio to avoid jumping when loading is completed)
                val attachment = message.attachment as? V2NIMMessageImageAttachment
                MarkedSummary(
                    kind = MarkedKind.IMAGE,
                    text = attachment?.url.orEmpty(),
                    width = attachment?.width ?: 0,
                    height = attachment?.height ?: 0,
                )
            }

            V2NIMMessageType.V2NIM_MESSAGE_TYPE_AUDIO -> {
                val attachment = message.attachment as? V2NIMMessageAudioAttachment
                MarkedSummary(
                    kind = MarkedKind.AUDIO,
                    text = attachment?.url.orEmpty(),
                    seconds = ((attachment?.duration ?: 0).toLong() / 1000L).toInt(),
                    durationMs = (attachment?.duration ?: 0).toLong(),
                    path = attachment?.path.orEmpty(),
                )
            }

            V2NIMMessageType.V2NIM_MESSAGE_TYPE_VIDEO -> {
                val attachment = message.attachment as? V2NIMMessageVideoAttachment
                MarkedSummary(
                    kind = MarkedKind.VIDEO,
                    // Video thumbnails use `url` first; it is the video address,
                    // Glide can get the first frame from it (`loadScaled` uses asBitmap + video frame decoding)
                    text = attachment?.url.orEmpty(),
                    seconds = attachment?.duration ?: 0,
                    width = attachment?.width ?: 0,
                    height = attachment?.height ?: 0,
                )
            }

            V2NIMMessageType.V2NIM_MESSAGE_TYPE_FILE -> {
                val attachment = message.attachment as? V2NIMMessageFileAttachment
                MarkedSummary(
                    kind = MarkedKind.FILE,
                    text = attachment?.name.orEmpty(),
                    size = attachment?.size ?: 0L,
                    url = attachment?.url.orEmpty(),
                    path = attachment?.path.orEmpty(),
                )
            }

            V2NIMMessageType.V2NIM_MESSAGE_TYPE_LOCATION -> {
                // Align old project: title = message.text, address = attachment.address;
                // The Mark card displays the title, with the address spelled at the back (consistent with the chat page bubble).
                val address = (message.attachment as? V2NIMMessageLocationAttachment)?.address.orEmpty()
                MarkedSummary(kind = MarkedKind.LOCATION, text = text, address = address)
            }

            // Tip / Notification / Custom message: SDK comes with text and displays it directly.
            // Empty ones are marked as "not supported" (text such as call notes and emoticons are usually empty).
            V2NIMMessageType.V2NIM_MESSAGE_TYPE_TIPS,
            V2NIMMessageType.V2NIM_MESSAGE_TYPE_NOTIFICATION,
            V2NIMMessageType.V2NIM_MESSAGE_TYPE_CUSTOM,
            ->
                if (text.isBlank()) {
                    MarkedSummary(kind = MarkedKind.UNSUPPORTED)
                } else {
                    MarkedSummary(kind = MarkedKind.TEXT, text = text)
                }

            else -> MarkedSummary(kind = MarkedKind.UNSUPPORTED)
        }
    }

    private companion object {
        const val TAG = "MarkedMsg"

        /**
         * timeout.
         *
         * `getPinnedMessageList` will **go online** (not purely local query),
         * It may take several seconds under a weak network.So give 10s, wider than native operation.
         */
        const val TIMEOUT_MS = 10_000L
    }
}

/**
 * Mark The summary to be displayed on the card.
 *
 * ## Why give "type + parameter" instead of "finished copy"
 *
 * Copywriting must use resources (five languages), and chatcore **is not allowed to rely on `R`**
 * (Architecture rule: `chatcore` does not depend on `Context` / `R`).
 * Therefore, the data layer is only responsible for determining "which category it is, how long it is, and what the file name is."
 * The specific display of `[Voice] 6"` or `[Voice] 6"` depends on the UI layer to check the resources.
 *
 * @param kind type, the UI layer selects copywriting accordingly
 * @param text The text that needs to be displayed as it is (Text / File name / Tip original text)
 * @param seconds Voice and video duration (seconds)
 */
data class MarkedSummary(
    val kind: MarkedKind,
    val text: String = "",
    val seconds: Int = 0,
    /** Original duration of speech (milliseconds).Uses the same unit as chat page NIMessage.Audio.durationMs. */
    val durationMs: Long = 0L,
    /** Image/video original width (pixels).0 means unknown, the UI uses a fixed placeholder */
    val width: Int = 0,
    /** Image/video original height (pixels) */
    val height: Int = 0,
    /** Address (only LOCATION has a value) */
    val address: String = "",
    /** File size (bytes, file message usage) */
    val size: Long = 0L,
    /** File/voice remote address */
    val url: String = "",
    /** File/Voice local path */
    val path: String = "",
)

/** Mark The type of card.The UI layer determines which copy to display. */
enum class MarkedKind {
    /** Plain text or SDK text that can be displayed directly */
    TEXT,
    IMAGE,
    AUDIO,
    VIDEO,
    FILE,
    LOCATION,

    /** Types that cannot be displayed (call records, unknown custom messages, etc.) */
    UNSUPPORTED,
}
