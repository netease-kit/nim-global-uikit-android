/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.v2.message.attachment.V2NIMMessageNotificationAttachment
import com.netease.nimlib.sdk.v2.message.enums.V2NIMMessageNotificationType
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamAgreeMode
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamChatBannedMode
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamInviteMode
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamJoinMode
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamUpdateInfoMode

/**
 * SDK notification attachment → The data-only part of [TeamNotificationText].
 *
 * ## Only do "field retrieval", not "copywriting"
 *
 * Spliced into [TeamNotificationText.build] (requires copywriting resources),
 * Here we only convert the SDK type into an enumeration/boolean that does not depend on the SDK.
 * The advantage is that this layer can also be unit tested (SDK enumerations are available in JVM unit tests, but attachment implementations are not instantiable).
 *
 * ## Why TEAM_* are merged with SUPER_TEAM_*
 *
 * The SDK sends a set of enumerations to discussion groups and advanced groups, with the same semantics.
 * The old project only processed `TEAM_*`, and all notifications in the advanced group showed "Unknown notification"——
 * This is a bug in the old project and will be fixed here.
 */
internal object NotificationMapper {

    /**
     * SDK notification type → normalized type.
     *
     * `SUPER_TEAM_*` and `TEAM_*` fall into the same branch.
     */
    fun mapType(type: V2NIMMessageNotificationType?): TeamNotificationText.Type =
        when (type) {
            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_TEAM_INVITE,
            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_SUPER_TEAM_INVITE,
            -> TeamNotificationText.Type.INVITE

            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_TEAM_KICK,
            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_SUPER_TEAM_KICK,
            -> TeamNotificationText.Type.KICK

            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_TEAM_LAVE,
            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_SUPER_TEAM_LAVE,
            -> TeamNotificationText.Type.LEAVE

            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_TEAM_DISMISS,
            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_SUPER_TEAM_DISMISS,
            -> TeamNotificationText.Type.DISMISS

            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_TEAM_UPDATE_TINFO,
            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_SUPER_TEAM_UPDATE_TINFO,
            -> TeamNotificationText.Type.UPDATE_INFO

            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_TEAM_APPLY_PASS,
            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_SUPER_TEAM_APPLY_PASS,
            -> TeamNotificationText.Type.APPLY_PASS

            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_TEAM_OWNER_TRANSFER,
            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_SUPER_TEAM_OWNER_TRANSFER,
            -> TeamNotificationText.Type.OWNER_TRANSFER

            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_TEAM_ADD_MANAGER,
            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_SUPER_TEAM_ADD_MANAGER,
            -> TeamNotificationText.Type.ADD_MANAGER

            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_TEAM_REMOVE_MANAGER,
            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_SUPER_TEAM_REMOVE_MANAGER,
            -> TeamNotificationText.Type.REMOVE_MANAGER

            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_TEAM_INVITE_ACCEPT,
            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_SUPER_TEAM_INVITE_ACCEPT,
            -> TeamNotificationText.Type.INVITE_ACCEPT

            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_TEAM_BANNED_TEAM_MEMBER,
            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_SUPER_TEAM_BANNED_TEAM_MEMBER,
            -> TeamNotificationText.Type.BANNED_MEMBER

            else -> TeamNotificationText.Type.UNKNOWN
        }

    /**
     * Retrieve change details from attachment.
     *
     * ⚠️ SDK’s `getUpdatedTeamInfo()` may be null
     * (Notifications such as kicking people/leaving the group have no data changes), here returns null instead of an empty object.
     * Let [TeamNotificationText.build] distinguish between "no changes" and "changes but all fields are empty".
     */
    fun mapUpdated(att: V2NIMMessageNotificationAttachment): TeamNotificationText.UpdatedInfo? {
        val info = att.updatedTeamInfo ?: return null
        return TeamNotificationText.UpdatedInfo(
            name = info.name,
            intro = info.intro,
            announcement = info.announcement,
            avatar = info.avatar,
            // How to join the group: FREE = No review required (the old project copy is "Close the review for group entry")
            joinModeFree = info.joinMode?.let {
                it == V2NIMTeamJoinMode.V2NIM_TEAM_JOIN_MODE_FREE
            },
            inviteModeAll = info.inviteMode?.let {
                it == V2NIMTeamInviteMode.V2NIM_TEAM_INVITE_MODE_ALL
            },
            updateInfoModeAll = info.updateInfoMode?.let {
                it == V2NIMTeamUpdateInfoMode.V2NIM_TEAM_UPDATE_INFO_MODE_ALL
            },
            agreeModeAuth = info.agreeMode?.let {
                it == V2NIMTeamAgreeMode.V2NIM_TEAM_AGREE_MODE_AUTH
            },
            chatBanned = info.chatBannedMode?.let {
                it != V2NIMTeamChatBannedMode.V2NIM_TEAM_CHAT_BANNED_MODE_UNBAN
            },
        )
    }
}
