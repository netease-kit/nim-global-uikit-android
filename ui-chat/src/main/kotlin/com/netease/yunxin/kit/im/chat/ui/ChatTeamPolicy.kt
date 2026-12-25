/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamChatBannedMode
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamMemberRole

/**
 * Enter banning rules for group chats.
 *
 * Align old project `ChatUtils.isMute(currentMember, teamInfo)`:
 * - Group owners/admins are not subject to group ban control;
 * - Ordinary members disable input when `chatBannedMode != UNBAN`;
 * - Do not mute when the current member or group information is unknown (old projects also return false).
 */
internal fun isTeamChatMuted(
    chatBannedMode: V2NIMTeamChatBannedMode?,
    selfRole: V2NIMTeamMemberRole?,
): Boolean {
    if (chatBannedMode == null || selfRole == null) return false
    if (selfRole == V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_OWNER ||
        selfRole == V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER
    ) {
        return false
    }
    return chatBannedMode != V2NIMTeamChatBannedMode.V2NIM_TEAM_CHAT_BANNED_MODE_UNBAN
}
