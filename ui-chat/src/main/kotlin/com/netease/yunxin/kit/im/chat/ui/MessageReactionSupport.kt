package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.message.MessageStatus
import com.netease.yunxin.kit.chatcore.message.NIMessage

/**
 * **Operation strategy** for message emoticon response (Reaction).
 *
 * ## Why is this class needed (2026-12-10 Alignment with old projects)
 *
 * The old project `MessageReactionSupport` has a complete set of judgments:
 * ```java
 * canOperate(bean):
 *   ✗ isSupportedType(bean) → type is not in the whitelist
 *   ✗ bean.isRevoked() → revoked
 *   ✗ bean.hasErrorCode() → failed to send
 *   ✗ sendingState != SUCCEEDED → not sent successfully
 * ```
 *
 * Before the new project, there was only one ** messageServerId.isBlank()` judgment, which was missing:
 * - Type whitelist → You can also add emoticons to system prompts such as `Tip` / `Notification`
 * - Withdrawn → You can still add emoticons after withdrawing
 * - Failed to send → Failed messages can also be clicked
 *
 * ## Why should these judgments be concentrated in one object?
 *
 * `toggleReaction` (click) and `refreshReactions` (pull)** use the same set of conditions**,
 * Old projects also share `canOperate` / `canQuery`. Writing in two separate places will inevitably go astray.
 * (After changing one place and forgetting another, the strange phenomenon of "the list can be displayed but the click cannot be moved" immediately occurs).
 *
 * ## The whitelist comes from old projects and is tailored according to the capabilities of new projects.
 *
 * | Old project `ChatMessageType` | New project `Content` | Reserved |
 * |---|---|---|
 * | `TEXT_MESSAGE_VIEW_TYPE` | `Content.Text` | ✅ |
 * | `IMAGE_MESSAGE_VIEW_TYPE` | `Content.Image` | ✅ |
 * | `VIDEO_MESSAGE_VIEW_TYPE` | `Content.Video` | ✅ |
 * | `FILE_MESSAGE_VIEW_TYPE` | `Content.File` | ✅ |
 * | `AUDIO_MESSAGE_VIEW_TYPE` | `Content.Audio` | ✅ |
 * | `LOCATION_MESSAGE_VIEW_TYPE` | None (new projects do not do geographical location) | — |
 * | `CALL_MESSAGE_VIEW_TYPE` | `Content.Call` | ✅ |
 * | `RICH_TEXT_ATTACHMENT` | None (new projects do not do rich text) | — |
 * | `MULTI_FORWARD_ATTACHMENT` | None (new projects will not be merged and forwarded) | — |
 *
 * Those that are not in the list (`Sticker` / `Tip` / `Notification` / `Unsupported`) are inoperable.
 */
internal object MessageReactionSupport {

    /**
     * Can you **add/delete** emoticons in response to this message?
     *
     * Corresponds to the old project `MessageReactionSupport.canOperate`.
     */
    fun canOperate(message: NIMessage?): Boolean {
        if (message == null) return false
        // ① Type whitelist
        if (!isSupportedType(message.content)) return false
        // ② The withdrawn message has no response content
        if (message.revoked) return false
        // ③ Only successfully sent messages will have the server id available for reference.
        if (message.status != MessageStatus.SUCCESS) return false
        // ④ If there is no serverId, it means that the server is not connected (it may also be in this state during failed retransmission)
        if (message.messageServerId.isBlank()) return false
        return true
    }

    /**
     * Can this message be **queried** with an emoticon response?
     *
     * Corresponds to the old project `MessageReactionSupport.canQuery`.
     *
     * There is only one more clientId than [canOperate], which is not empty - query needs to use clientId to get the message object
     * (`getMessageListByIds` only recognizes client IDs).
     */
    fun canQuery(message: NIMessage?): Boolean {
        if (message == null) return false
        if (!canOperate(message)) return false
        return message.messageClientId.isNotBlank()
    }

    /**
     * Whether the message type is in the emoticon response whitelist.
     *
     * Use `when` instead of `is` to judge, the advantage is when adding `Content` subtype
     * The compiler will prompt "not covered here" and will not quietly change to "not supported by default".
     */
    private fun isSupportedType(content: Content): Boolean = when (content) {
        is Content.Text,
        is Content.Image,
        is Content.Video,
        is Content.File,
        is Content.Audio,
        is Content.Call,
        is Content.Location,
        -> true

        // System prompts, notifications, unsupported messages: no semantics to respond to
        is Content.Tip,
        is Content.Notification,
        is Content.Unsupported,
        is Content.Sticker,
        // Merge and forward: The old project MULTI_FORWARD_ATTACHMENT is not in the emoticon whitelist
        //(The original comment of MessageReactionSupport is this conclusion, and the user confirmed and maintained it on 2026-12-15)
        is Content.ForwardedHistory,
        -> false
    }
}
