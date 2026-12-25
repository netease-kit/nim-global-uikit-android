/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

/**
 * The messaging model (domain layer) used by the chat page.
 *
 * ## Why transfer another layer from `V2NIMMessage` of SDK
 *
 * `V2NIMMessage` is a Java interface with many fields, unclear nullability, and type insecurity:
 *
 * ```java
 * if (message.getMessageType() == V2NIMMessageType.V2NIM_MESSAGE_TYPE_IMAGE) {
 *     V2NIMMessageImageAttachment att = (V2NIMMessageImageAttachment) message.getAttachment();
 *     // To force transfer, to judge empty, and fields scattered
 * }
 * ```
 *
 * After switching to this class, the UI layer only needs `when (message.content)`,
 * **No runtime crashes like "forgot to handle a type" are possible** (sealed classes + compile-time exhaustive checking).
 *
 * ## Design principles
 *
 * 1. **Immutable**: all `val`.Compose relies on reference equality to determine whether to reorganize, and mutable objects will invalidate it.
 * 2. **`Content` Sealing**: When adding a new type, the compiler will force it to be processed at both mapping and rendering.
 * 3. **No UI type**: There is no `Color`, `Modifier`, `ImageVector` - that belongs to the UI layer.
 * 4. **Excluding original SDK objects**: The UI layer cannot get `V2NIMMessage`, preventing "smooth transfer".
 *
 * ## A pitfall that must be known: [key] cannot use clientId directly
 *
 * After successful sending, the SDK will give a **new** message (with serverId).
 * If the list uses clientId as the key, the same message will be in "Sending → Sent Successfully"
 * It will become two different keys → the list will flash and the scroll position will jump.
 *
 * The reverse doesn't work either: temporary messages have no serverId (all are empty strings).
 * Using serverId as key will make all temporary messages have the same key → `LazyColumn` will crash directly.
 *
 * So the rule for [key] is: **If there is a serverId, use serverId, otherwise the clientId will be returned**.
 *
 * @property key The unique key of the list, see the rules above
 * @property messageClientId client id, used for resending, positioning, and updating status
 * @property messageServerId server id, **empty string means it has not been sent yet** (temporary message)
 * @property conversationId belongs to the conversation
 * @property conversationType Single chat/group chat, determines whether to display the sender’s nickname
 * @property senderId sender account
 * @property senderName The display name of the sender (group chat nickname > user nickname > account),
 *   Single chats are not displayed but are still retained. You need to use the forwarding details page.
 * @property senderAvatar The sender's avatar address, an empty string means none
 * @property createTime Creation time (milliseconds).Note that temporary messages are in **local time**,
 *   After the server returns, it will be overwritten by the real time.
 * @property isSelf Did you send it yourself?
 * @property status Send status
 * @property progress attachment upload progress 0..100; text type constant 100
 * @property content message content, determines which bubble to render
 */
data class NIMessage(
    val key: String,
    val messageClientId: String,
    val messageServerId: String,
    val conversationId: String,
    val conversationType: ConversationType,
    val senderId: String,
    val senderName: String,
    val senderAvatar: String,
    val createTime: Long,
    val isSelf: Boolean,
    val status: MessageStatus,
    val progress: Int,
    val content: Content,
    /** Whether to be marked to the top of the session (used by P4-4, default false) */
    val isMarked: Boolean = false,
    /**
     * Display name of the tagged person.
     *
     * From `V2NIMMessagePin.operatorId`, same as the sender name `SenderResolver`
     * Rule parsing (group nickname > user nickname > account); empty if not marked or parsed.
     */
    val markOperatorName: String = "",
    /**
     * The number of people who have read group messages (only group chats and only messages sent by yourself are meaningful).
     *
     * ## Why -1 instead of 0 means "unknown"
     *
     * 0 is a **legal value**: a group message has just been sent, and indeed no one has read it.
     * If 0 is used as "not checked", the UI will not be able to distinguish between "really no one has read it" and "not checked yet".
     * "Not checked" will be mistakenly displayed as "0 people have read".
     *
     * -1 means "this message has not yet checked the read status", and the UI does not display the corner mark.
     * Write the real number (possibly 0) after the query returns.
     *
     * Single chat is always -1 (single chat read is determined by the `loadPeerReadTime` timestamp and does not need to be counted).
     */
    val readCount: Int = -1,
    /**
     * Number of unread group messages.The semantics are the same as [readCount], -1 means unknown.
     *
     * `readCount + unReadCount` = The total number of people in the group except yourself (service port diameter),
     * Use it to calculate progress: `readCount / (readCount + unReadCount)`.
     */
    val unReadCount: Int = -1,
    /**
     * Whether read receipts are enabled for this message (SDK `messageConfig.isReadReceiptEnabled()` mapping).
     *
     * The old project `ChatBaseMessageViewHolder` (lines 903-908) is not displayed when the message receipt is not enabled.
     * Group chat read progress/single chat read status; 2026-12-23 After completion, messages without receipts will not be displayed
     * The subscript has been read.Default false, must be explicitly mapped by Mapper from SDK messages.
     */
    val readReceiptEnabled: Boolean = false,
    /** Reference the target message id of the reply. An empty string means it is not a reply (for P4-4) */
    val replyToId: String = "",
    /**
     * The quoted original message (used for rendering quoted blocks).
     *
     * ## Why should it coexist with [replyToId]?
     *
     * [replyToId] is present when it is sent out (threadReply of SDK), which is a fact.
     * [quoted] is the display data obtained through **post-inspection** and may not be found (the message has expired).
     *
     * The advantage of separating the two is that when the original text cannot be found, the reference block can still display "Message has been deleted".
     * It will not be assumed that the message has not been replied just because a query fails.
     *
     * null means "not a reply to the message", or "it is a reply but the reply has not been completed".
     */
    val quoted: QuotedMessage? = null,
    /**
     * Has it been withdrawn?
     *
     * ## ⚠️ Must be an independent field and cannot be inferred by `revokedTip.isEmpty()`
     *
     * Real bug discovered on 2026-12-10:
     * ```
     * SDK's onMessageRevokeNotifications → tip = "" (empty string)
     * isRevoked = "".isNotEmpty() = false
     * → For messages withdrawn by others, the interface does not show that they have been withdrawn at all, and the original content is still displayed.
     * ```
     *
     * Current agreement:
     * - **Withdraw successfully** → `isRevoked = true`, tip is generated by UI by language
     * - **Received withdrawal notification from others** → `isRevoked = true`, tip is generated by UI by language
     *
     * tip will no longer participate in the judgment of "whether to withdraw" and will only carry optional additional information.
     * (For example, the withdrawer's nickname), the empty string is legal.
     */
    val revoked: Boolean = false,
    /**
     * Nickname of the withdrawer (optional).
     *
     * It is needed to display "Zhang San withdrew a message" in the group chat; leave it blank for individual chats.
     * **Decoupled from [revoked]**: Being empty here does not mean it has not been withdrawn.
     */
    val revokedTip: String = "",
    /**
     * The moment when the withdrawal occurred (`SystemClock.elapsedRealtime()`, milliseconds).
     *
     * ## Why use elapsedRealtime instead of system time?
     *
     * The old project `MessageHelper.revokeMsgIsEdit` uses `SystemClock.elapsedRealtime()`:
     * ```java
     * SystemClock.elapsedRealtime() - data.revokeMsgTime < gapTime
     * ```
     * It is the "number of milliseconds since booting up" and is not affected by the user changing the system time.
     *
     * ## Known defects (same as old projects, no repairs required)
     *
     * `elapsedRealtime` is reset to zero after the device is restarted, so the difference will become a negative number after the App is restarted.
     * Or huge value, the judgment is unreliable.The same goes for old projects.
     *
     * But the impact is very small: "Re-edit" is an immediate operation after withdrawal, and users will not restart it again.
     * If you really want to fix it, you need to change it to `System.currentTimeMillis()` + persistence.
     * That would deviate from the old project and require user decision-making.
     *
     * 0 means "not logged" (not recalled, or the recalled event comes from old data).
     */
    val revokedAtMs: Long = 0L,
    /**
     * Translation text.An empty string means not translated.
     *
     * ## Why put it on the message instead of a separate map?
     *
     * Translation is "a display attribute of this message", which is most natural when tied to the message and reorganized:
     * `store.markTranslation()` updates an item, and the item in the list changes itself.
     * If it is changed to `Map<clientId, String>`, each item in the list must be checked once.
     * Any translation will cause the entire map reference to change → the entire list will be reorganized.
     *
     * ## Why not store it in the local extension field of the SDK?
     *
     * The old project writes the translation into `localExtension`.This is not done here for the following reasons:
     * 1. Translation is in **temporary display state**, and users may switch languages and re-translate.
     *    Writing to the persistence layer will leave expired translations
     * 2. Writing a local extension requires triggering the SDK’s message update callback, which brings a meaningless
     *    "The message has changed" event flow can easily cause the list to flicker
     *
     * The price is that the translation is lost after exiting the page.Acceptable - old users can re-enter and click again.
     * But mistranslation caching is really troublesome.
     */
    val translation: String = "",

    /**
     * accountId → display name in group notification.
     *
     * ## Why is this field needed?
     *
     * `Content.Notification.targetIds` / `.operatorId` contains the **original accountId**:
     * - Mapper is a pure function and cannot query the group member table
     * - To become famous, you need to go back to the source SDK (read SQLite) in `Dispatchers.IO`, and it cannot be done in Composable.
     *
     * Therefore, `ChatViewModel` parses it in the background and writes it here, and the UI layer only performs a map lookup table once.
     *
     * ## Why put it in NIMessage instead of Content.Notification
     *
     * The name is an attribute of "who said it/about whom" and is at the same level as the message subject;
     * Moreover, `Content` is `data class`. Changing it will affect the equality judgment of all `when` branches.
     *
     * Accounts that cannot be found will not appear here - the UI layer returns the account itself.
     */
    val notificationNames: Map<String, String> = emptyMap(),
) {
    /**
     * Has it been withdrawn?After withdrawing, the bubble content is no longer rendered and only the prompt is displayed.
     *
     * Returns [revoked] directly, **no longer inferring** from tip - see the description of [revoked].
     */
    val isRevoked: Boolean get() = revoked
}

/** Session type.Only two types are used: `UNKNOWN` is treated as a single chat */
enum class ConversationType {
    P2P,
    TEAM,
}

/** Send status */
enum class MessageStatus {
    /** Sending (temporary message, or attachment uploading) */
    SENDING,

    /** Sent successfully (with serverId) */
    SUCCESS,

    /** Failed to send, can be resent */
    FAILED,
}

/**
 * Message content.
 *
 * ## Add the correct posture for a new message type (only three changes)
 *
 * 1. Add a subclass here
 * 2. `MessageMapper` Riga `when` branch
 * 3. Add a Composable to `ui-chat/bubble/` and hang it in `when` of `MessageRow`
 *
 * The compiler will force you to do steps 2 and 3 (`when` will report an error if it is not exhausted), so it will not be missed.
 *
 * ⚠️ Any new type must have a corresponding backend: [Unsupported] will be returned when parsing fails.
 * You can't throw an exception, and you can't make the entire line disappear - the user will think the message is lost.
 */
sealed interface Content {

    /**
     * Plain text.
     *
     * The highlighting of links/emails is processed with `AnnotatedString` at the UI layer and is not split here;
     * But [mentions] **must be brought here** - it comes from `serverExtension.yxAitMsg`
     * Structural offsets that the UI layer cannot infer from plain text (see `MentionData`).
     *
     * @param text original text
     * @param mentions @ range; an empty list means this message does not have @.The default value ensures that existing calls are not broken
     */
    data class Text(
        val text: String,
        val mentions: List<MentionData.Span> = emptyList(),
    ) : Content

    /**
     * pictures.
     *
     * @param url server address, may be an empty string (it has just been sent and has not been uploaded yet)
     * @param path local file path, use it first for pictures you send (it can be opened in seconds)
     * @param width original image width (pixels), 0 means unknown
     * @param height original image height (pixels), 0 means unknown
     * @param size file size (bytes)
     */
    data class Image(
        val url: String,
        val path: String,
        val width: Int,
        val height: Int,
        val size: Long = 0L,
    ) : Content {
        /** Aspect ratio, returns 0 when unknown; the UI layer relies on it as a placeholder to avoid jumping when loading is completed. */
        val ratio: Float get() = if (width > 0 && height > 0) width.toFloat() / height else 0f
    }

    /**
     * Voice.
     *
     * @param durationMs Duration (milliseconds).The SDK gives **seconds**, which are unified into milliseconds.
     *   Because the UI layer needs to do width interpolation with higher precision in milliseconds
     */
    data class Audio(
        val url: String,
        val path: String,
        val durationMs: Long,
    ) : Content

    /** video */
    data class Video(
        val url: String,
        val path: String,
        val width: Int,
        val height: Int,
        val durationMs: Long,
    ) : Content

    /**
     * document.
     *
     * @param name file name (including extension)
     * @param size file size (bytes), the UI layer is responsible for formatting into KB/MB
     */
    data class File(
        val url: String,
        val path: String,
        val name: String,
        val size: Long,
    ) : Content

    /** Stickers (emoticons), only the image address, no size ratio required (fixed container) */
    data class Sticker(val url: String) : Content

    /** Prompt message (joining the group, leaving the group, etc.), gray text in the center, no bubbles and no avatar */
    data class Tip(val text: String) : Content

    /**
     * Group notification messages (member changes, group name modifications, etc.), **style is the same as [Tip]**.
     *
     * ## Why bring so many fields instead of just text?
     *
     * Notification `message.text` **usually empty**, the real information is in
     * `V2NIMMessageNotificationAttachment` inside.Copywriting should be used at the UI layer
     * `TeamNotificationText.build(...)` is now being assembled (requires copywriting resources and cannot be obtained from the data layer).
     *
     * So here are all the "facts needed to spell out the copy":
     *
     * @param text The text given by the server; usually empty, if not empty, it will be displayed first
     * @param type notification type (invite/kick/leave group/change name...)
     * @param operatorId operator accountId
     * @param targetIds list of accountIds of the operated persons
     * @param updated Group information change details
     * @param chatBanned Is the ban notification "banned" or "unbanned"?
     * @param isAdvancedTeam Advanced group (determines part of the wording)
     */
    data class Notification(
        val text: String,
        val type: TeamNotificationText.Type = TeamNotificationText.Type.UNKNOWN,
        /**
         * Operator **accountId** (not display name).
         *
         * ⚠️ The field name used to be `operatorName`, but it was actually accountId——
         * This causes ViewModel to treat it as "already a name" and directly pass it through, and the interface will always display the id.
         * Now the name is uniformly called `operatorId`, which was changed to a nickname from the UI layer through `notificationNames`.
         */
        val operatorId: String = "",
        /** List of **accountId** of the person being operated on (same as above, not the display name) */
        val targetIds: List<String> = emptyList(),
        val updated: TeamNotificationText.UpdatedInfo? = null,
        val chatBanned: Boolean = false,
        val isAdvancedTeam: Boolean = false,
    ) : Content

    /**
     * Audio and video call records (call notes).
     *
     * ## Field source
     *
     * The real bill is a customized message, and the raw JSON format is as follows:
     * `{"type":1,"status":1,"durations":[{"accid":"a","duration":30}]}`
     *
     * - [kind] ← `type` (1 audio / 2 video)
     * - [status] ← `status` (1 completed / 2 canceled / 3 rejected / 4 timed out / 5 busy)
     * - [durationMs] ← Maximum value in `durations` (seconds × 1000)
     *
     * ## Why UI needs kind and status
     *
     * The old project `ChatCallMessageViewHolder` displays different copywriting according to status:
     * - Completed → `Duration: 00:30` (duration)
     * - Cancel / Reject / Timeout / Busy → One fixed sentence for each
     *
     * Just giving [text] is not enough: `raw.text` of the call bill is usually empty,
     * Copywriting must be generated by UI by kind + status.
     *
     * @param text text; the call note is usually empty, and the UI will generate it automatically according to kind/status
     * @param durationMs call duration (milliseconds)
     * @param kind audio / video
     * @param status call result
     */
    data class Call(
        val text: String,
        val durationMs: Long,
        val kind: CallRecord.Kind = CallRecord.Kind.UNKNOWN,
        val status: CallRecord.Status = CallRecord.Status.UNKNOWN,
    ) : Content

    /**
     * Merge forwarded (chat history) messages.
     *
     * ## Data source (old project `MultiForwardAttachment`, CUSTOM type=101)
     *
     * The online form is a custom message, and attachment.raw JSON carries all display data:
     * `sessionId / sessionName（→title） / url / md5 / depth / abstracts`
     *(The default limit for the summary sending side is 3).
     *
     * Bubble display **no network required**: the title and summary are delivered with the message and rendered directly.
     * `url/md5/depth` is left for the follow-up "Click to see the chat record details" (not done at this stage).
     */
    data class ForwardedHistory(
        val sessionId: String,
        val sessionName: String,
        val url: String,
        val md5: String,
        val depth: Int,
        val abstracts: List<Abstract>,
    ) : Content {

        /** Single summary: fallback accId if nickname is missing (old project fact) */
        data class Abstract(
            val senderNick: String,
            val content: String,
            val senderId: String,
        )
    }

    /**
     * Map/location message (`V2NIM_MESSAGE_TYPE_LOCATION`).
     *
     * Align old project `ChatLocationMessageViewHolder`:
     * - Title = `message.text` (written with `setText(title)` when sending)
     * - address = `attachment.address`
     * - Latitude and longitude are used for the map cover image
     *
     * New projects are only for display and do not support sending (the input panel/more panel does not provide location entry).
     *
     * @param title Location title (SDK `message.text`)
     * @param address detailed address (`V2NIMMessageLocationAttachment.address`)
     * @param latitude latitude
     * @param longitude longitude
     */
    data class Location(
        val title: String,
        val address: String,
        val latitude: Double,
        val longitude: Double,
    ) : Content

    /**
     * Unknown type.
     *
     * Use this when receiving an unknown type (such as a custom message that is only available in new versions).
     * The UI layer displays the message "The current version does not support this message".
     *
     * **Must have**: It cannot collapse or the entire row disappears.
     *
     * @param rawType original type name, convenient for troubleshooting (only used in logs, not displayed to users)
     */
    data class Unsupported(val rawType: String) : Content
}

/**
 * This content is not a picture.
 *
 * Extract the extension function separately instead of writing it as `content is Content.Image`,
 * This is because of the subsequent "picture + text" mixed cards or picture groups.
 * All may need to be included here - the judgment logic is concentrated in one place.
 * A certain `when` branch will not be missed when making changes.
 */
fun Content.isImage(): Boolean = this is Content.Image
