/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teamsetting

import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamChatBannedMode
import com.netease.yunxin.kit.chatcore.message.AitAtAllPolicy

/**
 * Tag written to serverExtension when discussion group is created.
 *
 * The value comes from the old project `IMKitConstant.TEAM_GROUP_TAG = "im_ui_kit_group"`;
 * The new project does not depend on the old corekit-im2 module, so the same-valued constants are retained.
 */
internal const val TEAM_GROUP_EXTENSION_TAG = "im_ui_kit_group"

/**
 * Whether to discuss the group (old project `TeamUtils.isTeamGroup`).
 *
 * The old project is judged as: serverExtension contains `im_ui_kit_group` **or**
 * teamType is `V2NIM_TEAM_TYPE_INVALID` (V1 compatible discussion group).
 * ⚠️ The teamType of discussion groups and advanced groups in V2 SDK may be NORMAL, you cannot just look at teamType.
 */
internal fun isDiscussionTeam(teamType: V2NIMTeamType?, serverExtension: String?): Boolean =
    teamType == V2NIMTeamType.V2NIM_TEAM_TYPE_INVALID ||
        serverExtension?.contains(TEAM_GROUP_EXTENSION_TAG) == true

/**
 * The group sets the visibility policy for each section of the homepage.
 *
 * Old project `BaseTeamSettingActivity.refreshUI`:
 * - The discussion group (isTeamGroup) only uses `initForNormal`, and there is no group information/members/nickname/group ban/group management entrance;
 * - Advanced group walking `initForAdvanced`, divided by group owner/administrator/ordinary members.
 *
 * This user confirmation (2026-12-17): The discussion group retains group information (hero) and Members,
 * Still hide My Setting / Permission; leave and More in the upper right corner remain.
 */
internal data class TeamSettingSections(
    val showHero: Boolean,
    val showMembers: Boolean,
    val showMySetting: Boolean,
    val showPermission: Boolean,
    /** true = the group owner sees "Disband group chat"; false = only "Exit group chat" is displayed.*/
    val canDisband: Boolean,
)

internal fun teamSettingSections(
    isDiscussionGroup: Boolean,
    role: MemberRole,
): TeamSettingSections = if (isDiscussionGroup) {
    TeamSettingSections(
        showHero = true,
        showMembers = true,
        showMySetting = false,
        showPermission = false,
        canDisband = false,
    )
} else {
    TeamSettingSections(
        showHero = true,
        showMembers = true,
        showMySetting = true,
        showPermission = role.isOwnerOrManager,
        canDisband = role == MemberRole.OWNER,
    )
}

/**
 * Group bans are only displayed in advanced groups and are only visible to the group owner.
 *
 * Old project: `teamMuteGroup.setVisibility(VISIBLE)` in `initForOwner`;
 * `initForManager` and `initForAllUser` are both GONE.
 */
internal fun canToggleGroupMute(isDiscussionGroup: Boolean, role: MemberRole): Boolean =
    !isDiscussionGroup && role == MemberRole.OWNER

/**
 * Whether the group muting switch is checked.
 *
 * Used by old project `BaseTeamSettingActivity.initForAdvanced`
 * `chatBannedMode != UNBAN` judgment; cannot only recognize BANNED_NORMAL - OpenAPI can also set
 * BANNED_ALL (ban all members) should also be shown as enabled.
 */
internal fun isChatBanned(mode: V2NIMTeamChatBannedMode?): Boolean =
    mode != null && mode != V2NIMTeamChatBannedMode.V2NIM_TEAM_CHAT_BANNED_MODE_UNBAN

/**
 * Whether the Administrator line in the Permission area (to enter the group administrator list) is visible.
 *
 * Old project `BaseTeamManagerActivity`: Only the group owner sets `viewEditManager` to VISIBLE.
 * The group management entrance itself is only open to group owners/administrators, so just limit the owner here.
 */
internal fun canOpenAdministratorList(role: MemberRole): Boolean = role == MemberRole.OWNER

/**
 * Whether you have the right to update group information/group avatar.
 *
 * Align old project `TeamUtils.hasUpdateTeamInfoPermission`:
 * Group information is allowed to be edited by everyone, or if you are the group owner/administrator, or the discussion group (old project teamType INVALID).
 */
internal fun canUpdateTeamInfo(
    role: MemberRole,
    isDiscussionGroup: Boolean,
    updateInfoAll: Boolean,
): Boolean = updateInfoAll || role.isOwnerOrManager || isDiscussionGroup

/** Parse the @Everyone permission in the serverExtension of the group; if it is missing or abnormal, the old project defaults to ALL.*/
internal fun resolveAtAllMode(extension: String?): AtAllMode {
    if (extension.isNullOrBlank()) return AtAllMode.ALL
    val marker = "\"${AitAtAllPolicy.KEY_ALLOW_AT_ALL}\":\"manager\""
    return if (extension.replace(" ", "").contains(marker)) {
        AtAllMode.OWNER_AND_MANAGER
    } else {
        AtAllMode.ALL
    }
}
