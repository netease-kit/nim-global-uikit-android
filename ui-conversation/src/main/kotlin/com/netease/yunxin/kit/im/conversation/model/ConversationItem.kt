/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.model

import com.netease.nimlib.sdk.v2.conversation.enums.V2NIMConversationType
import com.netease.nimlib.sdk.v2.utils.V2NIMConversationIdUtil

/**
 * A summary of the most recent message in the conversation.
 *
 * ## Why use sealed instead of String
 *
 * The v4 manifest requires support for 11 message types (text/picture/voice/video/file/call/notification/prompt/custom/recall/no content).
 * If you use `String` and `when` together, the compiler will not prompt you when adding a new type.
 *
 * After using sealed interface, `when` in rendering must be exhausted. If one is missing, it will not be compiled.
 *
 * ## Separation of copywriting and data
 *
 * Only **data** (duration, file name, whether it is a video, etc.) are included here, without copywriting.
 * The copywriting is combined with `stringResource` in the rendering layer so that it can follow the five languages ​​​​and RTL.
 */
sealed interface ConversationPreview {

    /*Plain text message. During group chat, [senderName] is not empty and is rendered as "Zhang San: Hello"*/
    data class Text(val content: String, val senderName: String? = null) : ConversationPreview

    /** */
    data class Image(val senderName: String? = null) : ConversationPreview

    /*Speech, [durationSec] is seconds*/
    data class Voice(val durationSec: Int, val senderName: String? = null) : ConversationPreview

    /*Video, [durationSec] is seconds*/
    data class Video(val durationSec: Int, val senderName: String? = null) : ConversationPreview

    /*File, [fileName] may be empty (the other party did not include a name when uploading)*/
    data class File(val fileName: String?, val senderName: String? = null) : ConversationPreview

    /*Map/location message, [title]/[address] may be empty*/
    data class Location(
        val title: String?,
        val address: String?,
        val senderName: String? = null,
    ) : ConversationPreview

    /*Audio and video calls, [missed] means not answered*/
    data class Call(
        val isVideo: Boolean,
        val missed: Boolean,
        val senderName: String? = null,
    ) : ConversationPreview

    /*System notification (such as "Group announcement has been updated")*/
    data class Notification(val content: String) : ConversationPreview

    /*Prompt messages (such as "You have joined the group chat")*/
    data class Tip(val content: String) : ConversationPreview

    /*Custom message, [content] is the parsed description text*/
    data class Custom(val content: String, val senderName: String? = null) : ConversationPreview

    /*Withdraw, [who] is the nickname of the withdrawer (may be empty during single chat)*/
    data class Revoked(val who: String?) : ConversationPreview

    /*No content (new session, messages cleared, etc.)*/
    data object Empty : ConversationPreview
}

/**
 * Session list item (UI model).
 *
 * ## Why not let the UI directly use the V2NIMConversation of the SDK?
 *
 * 1. The SDK model has a large number of fields that are not required by the UI (groupIds/extension/timestamp, etc.)
 * 2. SDK’s `lastMessage` is a reference to the original message, and converting it into [ConversationPreview] requires more than a dozen lines of logic.
 * Should not be scattered in every Composable
 * 3. The UI model can pre-calculate **pure display derived values** such as "avatar color block" and "unread copy (99+)"
 *
 * ## Conversion
 *
 * Converted by `ConversationMapper` from `V2NIMConversation`.
 *
 * @param conversationId conversation id (used when clicking to enter chat)
 * @param title session name (P2P nickname/remarks, group name)
 * @param avatarUrl avatar URL, empty string means none
 * @param avatarText avatar placeholder text (used when there is no URL)
 * @param avatarColor avatar placeholder color
 * @param preview Summary of the latest message
 * @param timestamp Last message time (milliseconds), used to format "15:30 / yesterday / Wednesday / 12/01"
 * @param unreadCount unread
 * @param muted do not disturb
 * @param pinned pinned
 * @param hasUnreadMention Whether there is someone @ me in the unread message (including @ everyone)
 */
data class ConversationItem(
    val conversationId: String,
    val title: String,
    val avatarUrl: String,
    val avatarText: String,
    val avatarColor: Long,
    val preview: ConversationPreview,
    val timestamp: Long,
    val unreadCount: Int,
    val muted: Boolean,
    val pinned: Boolean,
    val hasUnreadMention: Boolean = false,
) {
    /**
 * Unread corner mark copy.
     *
 * **Do not display numbers** during Do Not Disturb (v4 requires "icon + unread dot"),
 * So an empty string is returned here, and the rendering layer draws small dots.
     */
    val unreadText: String
        get() = when {
            muted -> ""
            unreadCount <= 0 -> ""
            unreadCount >= 100 -> "99+"
            else -> unreadCount.toString()
        }

    /*Whether to display the unread corner mark*/
    val showUnreadBadge: Boolean get() = !muted && unreadCount > 0

    /*Whether to display small dots during Do Not Disturb mode*/
    val showMutedDot: Boolean get() = muted && unreadCount > 0

    /**
 * Whether to chat alone.
     *
 * Only single chats have the concept of "online", group chats do not display online points.
     *
 * Use SDK's `conversationType` to judge, do not manually `split("|")`:
 * The session id is `{senderId}|{type}|{targetId}`. It is easy to get the wrong segment by hand.
 * (C1211-03 therefore regards the `1` in the middle as accountId).
     */
    val isP2P: Boolean
        get() = runCatching {
            V2NIMConversationIdUtil.conversationType(conversationId) ==
                V2NIMConversationType.V2NIM_CONVERSATION_TYPE_P2P
        }.getOrDefault(false)

    /**
 * Session peer account. Group chat returns an empty string.
     *
 * Click it to subscribe when you are online.
     */
    val peerAccountId: String
        get() = if (!isP2P) {
            ""
        } else {
            runCatching { V2NIMConversationIdUtil.conversationTargetId(conversationId) }
                .getOrNull()
                .orEmpty()
        }
}
