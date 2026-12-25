/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.v2.conversation.enums.V2NIMConversationType
import com.netease.nimlib.sdk.v2.message.V2NIMMessage
import com.netease.nimlib.sdk.v2.message.attachment.V2NIMMessageAudioAttachment
import com.netease.nimlib.sdk.v2.message.attachment.V2NIMMessageCallAttachment
import com.netease.nimlib.sdk.v2.message.attachment.V2NIMMessageFileAttachment
import com.netease.nimlib.sdk.v2.message.attachment.V2NIMMessageImageAttachment
import com.netease.nimlib.sdk.v2.message.attachment.V2NIMMessageLocationAttachment
import com.netease.nimlib.sdk.v2.message.attachment.V2NIMMessageVideoAttachment
import com.netease.nimlib.sdk.v2.message.enums.V2NIMMessageAttachmentUploadState
import com.netease.nimlib.sdk.v2.message.enums.V2NIMMessageSendingState
import com.netease.nimlib.sdk.v2.message.enums.V2NIMMessageType
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.nimlib.sdk.v2.message.attachment.V2NIMMessageNotificationAttachment

/**
 * Mapping of `V2NIMMessage` → [NIMessage].
 *
 * ## Design Constraints
 *
 * 1. **Pure function**, does not touch the network, does not touch the database, does not read the global status → can be directly tested individually
 * 2. **Never throw exception**: Any field parsing fails and degrades to [Content.Unsupported],
 *    Rather than letting the entire message list collapse
 * 3. **Session type and sender name are passed in by the caller**: Both of these must be checked in the cache/group member table.
 *    You shouldn't check the mapping function yourself (that's `MessageService`'s business)
 *
 * ## Why does the sender’s name need to be passed externally?
 *
 * To display the "group nickname" in a group chat, you need to check the group member list; in a single chat, you need to check the friends' notes.
 * If you check it internally in Mapper, it becomes a function with side effects and cannot be tested alone.
 *
 * So the convention: the caller (`MessageService`/`MessageStore`) is ready
 * [SenderInfo], Mapper is only responsible for transportation.
 */
object MessageMapper {

    private const val TAG = "MessageMapper"

    /**
     * The sender displays the message.
     *
     * @param accountId account
     * @param displayName display name (group nickname > user nickname > account)
     * @param avatar avatar address, empty string means none
     */
    data class SenderInfo(
        val accountId: String,
        val displayName: String,
        val avatar: String,
    )

    /**
     * Convert SDK messages into domain models.
     *
     * @param raw SDK raw message
     * @param selfAccountId current login account, used to determine [NIMessage.isSelf]
     * @param conversationType conversation type.The SDK's SUPER_TEAM is also classified as [ConversationType.TEAM]
     * @param sender sender display information.When null is passed, it degenerates into "account as name, no avatar"
     */
    fun map(
        raw: V2NIMMessage,
        selfAccountId: String,
        conversationType: ConversationType,
        sender: SenderInfo? = null,
    ): NIMessage {
        val clientId = raw.messageClientId.orEmpty()
        val serverId = raw.messageServerId.orEmpty()
        val senderId = raw.senderId.orEmpty()

        return NIMessage(
            key = buildKey(serverId, clientId),
            messageClientId = clientId,
            messageServerId = serverId,
            conversationId = raw.conversationId.orEmpty(),
            conversationType = conversationType,
            senderId = senderId,
            senderName = sender?.displayName?.takeIf { it.isNotBlank() } ?: senderId,
            senderAvatar = sender?.avatar.orEmpty(),
            createTime = raw.createTime,
            isSelf = senderId == selfAccountId,
            status = mapStatus(raw),
            progress = mapProgress(raw),
            content = mapContent(raw, sender),
            readReceiptEnabled = raw.messageConfig?.isReadReceiptEnabled == true,
            replyToId = mapReplyTargetId(raw),
        )
    }

    /**
     * Take out "Which message is this reply to?"
     *
     * ## Why is it `threadReply` instead of a reply field?
     *
     * There is no such field as `replyMessageRefer` on NIM v2's `V2NIMMessage`.
     * The reply is implemented by reusing the **Thread (message string)** capability:
     *
     * - `threadRoot` = root of the entire message string (first message)
     * - `threadReply` = This message is a direct reply to
     *
     * The old project `ChatMessageBean.initReplyMessage()` uses the same field.
     * So the historical messages on both sides can be communicated with each other - this is the reason for choosing it instead of creating a self-made extension field.
     *
     * ## Why only get clientId
     *
     * The domain layer does not hold SDK objects (see [NIMessage] Design Principle 4).
     * It is cleaner to use the clientId to check the original text in the local library than to stuff the entire Refer into the model.
     */
    private fun mapReplyTargetId(raw: V2NIMMessage): String {
        // Main path: SDK native Thread
        raw.threadReply?.messageClientId
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }

        // The product only supports SDK native Thread replies; it does not read the serverExtension cover.
        return ""
    }

    /**
     * List unique key.
     *
     * **If there is a serverId, use serverId, otherwise use clientId.**
     *
     * Why can't you use a single field:
     * - Only use clientId → After successful sending, the SDK may give a new object and the key changes → The list flashes
     * - Only use serverId → temporary message serverId is an empty string, multiple keys are the same → LazyColumn crashes
     */
    fun buildKey(serverId: String, clientId: String): String =
        if (serverId.isNotBlank()) "s:$serverId" else "c:$clientId"

    /**
     * SDK SessionType → RealmType.`SUPER_TEAM` is also a group and cannot be missed.
     *
     * ## The value of `V2NIMConversationType` (bytecode level confirmation, not speculative)
     *
     * | Enumeration | `getValue()` | Description |
     * | --- | --- | --- |
     * | `V2NIM_CONVERSATION_TYPE_UNKNOWN` | **0** | Unknown |
     * | `V2NIM_CONVERSATION_TYPE_P2P` | **1** | Single chat |
     * | `V2NIM_CONVERSATION_TYPE_TEAM` | **2** | Discussion Group |
     * | `V2NIM_CONVERSATION_TYPE_SUPER_TEAM` | **3** | Advanced Group |
     *
     * This set of numbers is the same as the middle section of `conversationId` (`{account}|{type}|{targetId}`)
     * It's the same set of semantics - because the middle part of the id is `type.getValue()`.
     * In the previous comments of P3, P2P=1 / TEAM=2 / SUPER=3 is correct.
     * What went wrong was just "guessing it", not "the meaning of these numbers".
     *
     * ⚠️ `UNKNOWN(0)` must fall into P2P: grouping it into a group chat will invalidate the entire read judgment.
     * Single chat is the most common scenario, and the visible cost of misjudgment is the smallest.
     */
    fun mapConversationType(type: V2NIMConversationType?): ConversationType =
        when (type) {
            V2NIMConversationType.V2NIM_CONVERSATION_TYPE_TEAM,
            V2NIMConversationType.V2NIM_CONVERSATION_TYPE_SUPER_TEAM,
            -> ConversationType.TEAM

            else -> ConversationType.P2P
        }

    /**
     * Send status.
     *
     * `UNKNOWN` is classified as SENDING: it means "not yet in a state",
     * If the compilation fails, a red exclamation mark will be displayed by mistake.
     */
    private fun mapStatus(raw: V2NIMMessage): MessageStatus =
        when (raw.sendingState) {
            V2NIMMessageSendingState.V2NIM_MESSAGE_SENDING_STATE_SUCCEEDED ->
                MessageStatus.SUCCESS

            V2NIMMessageSendingState.V2NIM_MESSAGE_SENDING_STATE_FAILED ->
                MessageStatus.FAILED

            // `UNKNOWN` is not "Sending": `V2NIMMessageConverter.messageDeserialization`
            // The deserialized message does not have the sending status in the SDK session (sendingState is always UNKNOWN).
            // Previously, UNKNOWN was also classified as SENDING, which caused each message to be clicked on the merge and forward details page.
            // "Sending" rendering - the file bubble shows 100% progress, and the icon changes to progress instead of extension.
            // "Sending" only recognizes SENDING explicitly given by the SDK.
            V2NIMMessageSendingState.V2NIM_MESSAGE_SENDING_STATE_SENDING ->
                MessageStatus.SENDING

            else -> MessageStatus.SUCCESS
        }

    /**
     * Attachment upload progress.
     *
     * The SDK does not expose the getter of "upload percentage". Here it is calculated based on the status:
     * Successful ones are all 100, and the rest are treated as 0.
     *
     * The real progress is passed by `V2NIMProgressCallback` during sending
     * `MessageStore.updateStatus` is written in without using this function.
     */
    private fun mapProgress(raw: V2NIMMessage): Int =
        when (raw.attachmentUploadState) {
            V2NIMMessageAttachmentUploadState.V2NIM_MESSAGE_ATTACHMENT_UPLOAD_STATE_SUCCEEDED ->
                100

            else -> 0
        }

    /** Content mapping.Any exception will degrade to [Content.Unsupported] and will never be thrown */
    @Suppress("TooGenericExceptionCaught") // Mapping fault tolerance is the responsibility of this function
    private fun mapContent(raw: V2NIMMessage, sender: SenderInfo? = null): Content {
        return try {
            when (raw.messageType) {
                V2NIMMessageType.V2NIM_MESSAGE_TYPE_TEXT ->
                    Content.Text(
                        text = raw.text.orEmpty(),
                        // @ interval comes from serverExtension.yxAitMsg (aligned with old projects
                        // `MessageHelper.getAitBlockFromMsg`), not a text regular
                        mentions = MentionData.parse(raw.serverExtension),
                    )

                V2NIMMessageType.V2NIM_MESSAGE_TYPE_IMAGE ->
                    mapImage(raw)

                V2NIMMessageType.V2NIM_MESSAGE_TYPE_AUDIO ->
                    mapAudio(raw)

                V2NIMMessageType.V2NIM_MESSAGE_TYPE_VIDEO ->
                    mapVideo(raw)

                V2NIMMessageType.V2NIM_MESSAGE_TYPE_FILE ->
                    mapFile(raw)

                V2NIMMessageType.V2NIM_MESSAGE_TYPE_LOCATION ->
                    mapLocation(raw)

                V2NIMMessageType.V2NIM_MESSAGE_TYPE_TIPS ->
                    Content.Tip(raw.text.orEmpty())

                V2NIMMessageType.V2NIM_MESSAGE_TYPE_NOTIFICATION ->
                    mapNotification(raw, sender)

                V2NIMMessageType.V2NIM_MESSAGE_TYPE_CALL ->
                    mapCall(raw)

                V2NIMMessageType.V2NIM_MESSAGE_TYPE_CUSTOM ->
                    mapCustom(raw)

                else ->
                    Content.Unsupported(raw.messageType?.name.orEmpty())
            }
        } catch (e: Exception) {
            Content.Unsupported("${raw.messageType?.name.orEmpty()}(${e.javaClass.simpleName})")
        }
    }

    @Suppress("TooGenericExceptionCaught") // Mapping fault tolerance is the responsibility of this function
    private fun mapImage(raw: V2NIMMessage): Content = try {
        val att = raw.attachment
        if (att !is V2NIMMessageImageAttachment) {
            Content.Unsupported("IMAGE(no attachment)")
        } else {
            Content.Image(
                url = att.url.orEmpty(),
                path = att.path.orEmpty(),
                width = att.width,
                height = att.height,
                size = att.size,
            )
        }
    } catch (e: Exception) {
        Content.Unsupported("IMAGE(${e.javaClass.simpleName})")
    }

    @Suppress("TooGenericExceptionCaught")
    private fun mapAudio(raw: V2NIMMessage): Content = try {
        val att = raw.attachment
        if (att !is V2NIMMessageAudioAttachment) {
            Content.Unsupported("AUDIO(no attachment)")
        } else {
            Content.Audio(
                url = att.url.orEmpty(),
                path = att.path.orEmpty(),
                // ⚠️ The duration of the SDK is **originally milliseconds**, no longer ×1000.
                //
                // 2026-12-07 Real machine verification: a certain voice att.duration = 6849,
                // The old code calculates it as 6849000ms, and the interface displays "114:09" (= 6849 seconds).
                // After removing ×1000, it shows 0:07, which is consistent with the design draft.
                //
                // The old project `ChatAudioMessageViewHolder` is also `getDuration() / 1000`
                // Get the number of seconds, also prove that the unit is milliseconds.
                durationMs = att.duration.toLong(),
            )
        }
    } catch (e: Exception) {
        Content.Unsupported("AUDIO(${e.javaClass.simpleName})")
    }

    @Suppress("TooGenericExceptionCaught")
    private fun mapVideo(raw: V2NIMMessage): Content = try {
        val att = raw.attachment
        if (att !is V2NIMMessageVideoAttachment) {
            Content.Unsupported("VIDEO(no attachment)")
        } else {
            Content.Video(
                url = att.url.orEmpty(),
                path = att.path.orEmpty(),
                width = att.width,
                height = att.height,
                // Same as audio: SDK gives milliseconds.Old project `ChatVideoMessageViewHolder`
                // It is also the second of `getDuration() / 1000`, see the description of mapAudio.
                durationMs = att.duration.toLong(),
            )
        }
    } catch (e: Exception) {
        Content.Unsupported("VIDEO(${e.javaClass.simpleName})")
    }

    /**
     * Map message.
     *
     * Align old project `ChatLocationMessageViewHolder.bindData`:
     * - The title is `message.text` (sending side `locationMsg.setText(locationBean.getTitle())`)
     * - Get the attachment from the address `address`
     * - The attachment is empty/the type does not match → downgrade `Unsupported("LOCATION(...)")`, cannot crash
     */
    @Suppress("TooGenericExceptionCaught")
    private fun mapLocation(raw: V2NIMMessage): Content = try {
        val att = raw.attachment
        if (att !is V2NIMMessageLocationAttachment) {
            Content.Unsupported("LOCATION(no attachment)")
        } else {
            Content.Location(
                title = raw.text.orEmpty(),
                address = att.address.orEmpty(),
                latitude = att.latitude,
                longitude = att.longitude,
            )
        }
    } catch (e: Exception) {
        Content.Unsupported("LOCATION(${e.javaClass.simpleName})")
    }

    @Suppress("TooGenericExceptionCaught")
    private fun mapFile(raw: V2NIMMessage): Content = try {
        val att = raw.attachment
        if (att !is V2NIMMessageFileAttachment) {
            Content.Unsupported("FILE(no attachment)")
        } else {
            Content.File(
                url = att.url.orEmpty(),
                path = att.path.orEmpty(),
                name = att.name.orEmpty(),
                size = att.size,
            )
        }
    } catch (e: Exception) {
        Content.Unsupported("FILE(${e.javaClass.simpleName})")
    }

    /**
     * CDR message.
     *
     * ## ⚠️ There are two formats of real phone bills, both of which must be compatible.
     *
     * 1. **SDK CALL type**: `attachment is V2NIMMessageCallAttachment`,
     *    `durations` is a strongly typed list
     * 2. **Custom message + raw JSON** (**This is mainly used online**):
     *    `attachment.raw` = `{"type":1,"status":1,"durations":[...]}`
     *
     * Before the new project, only ① was judged, and ② was never true → all fell into
     * `Content.Unsupported("CALL(no attachment)")` → The interface displays "Not Supported".
     * This is the root cause of "call message cannot be displayed".
     *
     * The old project `ChatCallMessageViewHolder.loadData` uses ②:
     * ```java
     * String attachmentRaw = message.getAttachment().getRaw();
     * attachment = new NERTCCallAttachment(clientId, attachmentRaw);
     * ```
     */
    /**
     * Group notification message.
     *
     * ## Why can't you just use `raw.text`
     *
     * `V2NIM_MESSAGE_TYPE_NOTIFICATION` of `text` **usually empty**,
     * The real content is in `V2NIMMessageNotificationAttachment`:
     * Notification type, the person being operated on, and which group information has been changed.
     *
     * If not parsed, `Content.Notification.text` is an empty string →
     * The entire line on the interface is blank (the user will think the message is lost).
     *
     * ## Why only the fields are moved here, but the copy is not spelled out?
     *
     * The spelling text should read `strings.xml` (multi-language), and the Mapper should read `chatcore`
     * And must be a pure function (see class annotation for constraints).So:
     * - here: SDK attachment → [TeamNotificationText.Type] + raw fact
     * - UI layer: `TeamNotificationText.build(...)` + Resources → Final copywriting
     *
     * ## Why is targetIds brought out as it is?
     *
     * The member display name needs to be checked in the group member table (this has side effects), but Mapper does not check it.
     * Here, the accountId is first passed out and replaced by the nickname from the UI layer.
     *
     * @param sender sender information; the operator of the notification is the message sender
     */
    @Suppress("TooGenericExceptionCaught")
    private fun mapNotification(raw: V2NIMMessage, sender: SenderInfo?): Content = try {
        val att = raw.attachment
        if (att !is V2NIMMessageNotificationAttachment) {
            // Return text when there is no attachment (older versions may only have text)
            Content.Notification(raw.text.orEmpty())
        } else {
            Content.Notification(
                text = raw.text.orEmpty(),
                type = NotificationMapper.mapType(att.type),
                // ⚠️ You must put **accountId** here, not the display name.
                //
                // What was written before was `sender?.displayName ?: senderId`:
                // - Historical message path: sender has been parsed into a nickname → "Zhang San" is inserted
                // - New message path: sender is null → the accountId is inserted
                // The same field contains two semantics. If ViewModel uses it as an id to search, it cannot be found.
                // Now only the accountId is fixed, and the display name is uniformly checked by the UI layer `notificationNames`.
                operatorId = raw.senderId.orEmpty(),
                // The operated person is also accountId, and the UI layer is changed to a nickname.
                targetIds = att.targetIds.orEmpty(),
                updated = NotificationMapper.mapUpdated(att),
                chatBanned = att.isChatBanned,
                // SUPER_TEAM (senior group) and TEAM (discussion group) are two types of sessions in the SDK.
                // Only the wording of "join group chat" is different in the copy, which is judged by the type of conversation.
                isAdvancedTeam = raw.conversationId?.contains(SUPER_TEAM_ID_SEGMENT) == true,
            )
        }
    } catch (e: Exception) {
        NIMLog.e(TAG, "mapNotification error: " + e.message)
        // When parsing fails, at least display text instead of "not supported".
        Content.Notification(raw.text.orEmpty())
    }

    /**
     * CDR message (`messageType = V2NIM_MESSAGE_TYPE_CALL`).
     *
     * ## Main path: Directly read SDK strongly typed getter
     *
     * `V2NIMMessageCallAttachment` has parsed raw:
     * ```java
     * int getType(); // 1 audio / 2 video
     * int getStatus(); // 1 completed / 2 canceled / 3 rejected / 4 timed out / 5 busy
     * List<V2NIMMessageCallDuration> getDurations(); // {accountId, duration(seconds)}
     * ```
     *
     * ## ⚠️ Previously read only durations
     *
     * Missing `type` / `status` → `Content.Call.kind` / `.status` Hengwei UNKNOWN
     * → There is no icon in the UI and the status copy cannot be matched → Only the `[Call]` text sent by the server is left on the interface.
     * **This is the root cause of user feedback "still only one [Call] is displayed".**
     *
     * ## Bottom line: raw JSON
     *
     * In a few versions/access parties, attachment is not a strong type and returns to raw for parsing.
     */
    private fun mapCall(raw: V2NIMMessage): Content = try {
        val att = raw.attachment
        val info = if (att is V2NIMMessageCallAttachment) {
            // Read three fields (type/status/durations), none of them can be missing
            val durations = att.durations?.mapNotNull { d ->
                d.getAccountId()?.let { it to d.duration }
            }
            CallRecord.fromAttachment(
                type = att.type,
                status = att.status,
                durations = durations,
            )
        } else {
            CallRecord.parse(att?.raw)
        }

        if (info == null) {
            NIMLog.w(TAG, "call msg parse failed: attachType=" + att?.javaClass?.simpleName)
            Content.Unsupported("CALL(no attachment)")
        } else {
            NIMLog.i(
                TAG,
                "call msg: kind=" + info.kind + ", status=" + info.status +
                    ", duration=" + info.durationMs,
            )
            Content.Call(
                text = raw.text.orEmpty(),
                durationMs = info.durationMs,
                kind = info.kind,
                status = info.status,
            )
        }
    } catch (e: Exception) {
        NIMLog.e(TAG, "mapCall error: " + e.message)
        Content.Unsupported("CALL(${e.javaClass.simpleName})")
    }

    /**
     * Custom message.
     *
     * ## Known subtypes
     *
     * `subType = 1001` → Texture (the text is the image address), align with old projects
     * `ChatMessageType.CUSTOM_STICKER`。
     *
     * ## ⚠️ Unknown subtype: **Render as text**, not "not supported"
     *
     * The bottom branch of the old project `ChatMessageViewHolderFactory` reads:
     *
     * ```java
     * } else {
     *   //default as text message
     *   viewHolder = new ChatTextMessageViewHolder(viewHolderBinding, viewType);
     * }
     * ```
     *
     * In other words, any unfamiliar custom message will be rendered as text.
     *
     * This rule has been verified on a real machine: there is a custom message of `subType=0` in the demo session.
     * The `text` field has content (such as "[Chat record] related phone calls").
     * If mapped to `Unsupported`, the user will see "The current version is not supported"——
     * There is obviously text but it is shown that it is not supported. This is an obvious lack of restoration.
     *
     * Therefore: **text is rendered as text if it is not empty, and it returns to Unsupported** only if text is also empty.
     */
    private fun mapCustom(raw: V2NIMMessage): Content {
        // Try the call order first: the online call order is **custom message + raw JSON**.
        val attachRaw = raw.attachment?.raw
        val call = CallRecord.parse(attachRaw)
        if (call != null) {
            NIMLog.i(
                TAG,
                "call record parsed: kind=" + call.kind + ", status=" + call.status +
                    ", duration=" + call.durationMs,
            )
            return Content.Call(
                text = raw.text.orEmpty(),
                durationMs = call.durationMs,
                kind = call.kind,
                status = call.status,
            )
        }
        // Try merging and forwarding again (chat record, type=101): the title and summary are in raw and are sent with the message.
        val history = ForwardedHistoryRecord.parse(attachRaw)
        if (history != null) {
            NIMLog.i(
                TAG,
                "forwarded history parsed: sessionId=" + history.sessionId +
                    ", sessionName=" + history.sessionName +
                    ", abstracts=" + history.abstracts.size +
                    ", urlLen=" + history.url.length +
                    ", urlHasBackslash=" + history.url.contains('\\') +
                    ", md5=" + history.md5 +
                    ", text=" + raw.text.orEmpty(),
            )
            return Content.ForwardedHistory(
                sessionId = history.sessionId,
                sessionName = history.sessionName,
                url = history.url,
                md5 = history.md5,
                depth = history.depth,
                abstracts = history.abstracts,
            )
        }

        // ⚠️ Diagnosis log: When the call note is not recognized, type raw / text / subType.
        // You must read this line when troubleshooting "call message is displayed as [Call]".
        NIMLog.w(
            TAG,
            "custom msg not call: subType=" + raw.subType +
                ", text=" + raw.text +
                ", attachType=" + raw.attachment?.javaClass?.simpleName +
                ", raw=" + attachRaw,
        )
        return resolveCustom(subType = raw.subType, text = raw.text.orEmpty())
    }

    /**
     * Determination of custom messages (**split into pure functions to facilitate single testing**).
     *
     * See the description of [mapCustom]: Render as text when unknown subtypes have text.
     *
     * @param subType Custom message subtype
     * @param text text; some custom messages put the content here
     */
    internal fun resolveCustom(subType: Int, text: String): Content = when {
        // Picture: The text is the image address
        subType == CUSTOM_STICKER ->
            if (text.isBlank()) Content.Unsupported("STICKER(empty url)") else Content.Sticker(text)

        // Unknown subtype but **with text** → render as text (aligned to the bottom of the old project)
        text.isNotBlank() -> Content.Text(text)

        // It doesn’t even have the main text → It really means it is not supported
        else -> Content.Unsupported("CUSTOM($subType)")
    }

    /** Customize the subtype of "texture" in the message and align it with the old project `ChatMessageType.CUSTOM_STICKER` */
    const val CUSTOM_STICKER = 1001

    /**
     * `conversationId` represents the segment of the advanced group.
     *
     * Format: `{accountId}|{type}|{targetId}`, see type value
     * `MessageMapper.mapConversationType` (2 = discussion group, 3 = advanced group).
     */
    private const val SUPER_TEAM_ID_SEGMENT = "|3|"
}
