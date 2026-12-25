/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teamsetting

import com.netease.yunxin.kit.im.chat.R

/** @Everyone permissions: all members, or only group owners and administrators.*/
enum class AtAllMode {
    ALL,
    OWNER_AND_MANAGER,
}

/**
 * Immutable state model for group settings homepage.
 *
 * Design draft: `group-settings.html` main page `214:5364` (402×1354).
 * Business fact source: old project `teamkit-ui/.../BaseTeamSettingActivity.java`.
 */
sealed interface TeamSettingState {
    data object Loading : TeamSettingState

    data class Error(val code: Int, val message: String?) : TeamSettingState

    data class Content(
        /** Group information (group name/avatar/introduction/number of people/type)*/
        val team: TeamSummary,
        /** My role in this group determines the items visible to the group owner*/
        val selfRole: MemberRole,
        /** My nickname in the group*/
        val myNickname: String,
        /**
         * List of members (up to [TeamSettingMetrics.MEMBER_PREVIEW_LIMIT], excluding self).
         *
         * Starting from 2026-12-09, it will be changed to adaptive grid display, and there will no longer be an "ellipsis/more" entry.
         * So the hasMore tag is no longer needed.
         */
        val members: List<MemberSummary>,
    ) : TeamSettingState
}

/** Group information summary (minimum set required for UI display)*/
data class TeamSummary(
    val teamId: String,
    val name: String,
    val avatarUrl: String,
    val intro: String,
    val memberCount: Int,
    /**
     * Whether to discuss the group.
     *
     * Old project `TeamUtils.isTeamGroup`: `serverExtension` contains `im_ui_kit_group`
     * or teamType is INVALID. ⚠️ The teamType of the V2 advanced group is also NORMAL.
     * SDK teamType cannot be used to determine "whether it is an advanced group".
     */
    val isDiscussionGroup: Boolean,
    /** Invitation permissions: true=everyone, false=group owners and administrators*/
    val inviteAll: Boolean,
    /** Permission to edit group information: true=everyone, false=group owners and administrators*/
    val updateInfoAll: Boolean,
    /** Whether the application to join the group requires review: true = review required, false = free to join the group.*/
    val joinNeedsApproval: Boolean,
    /** @Everyone permissions: controlled by group extension yxAllowAt.*/
    val atAllMode: AtAllMode,
    /** Whether the invitee needs to agree*/
    val inviteeConsent: Boolean,
    /** Whether group banning has been enabled: chatBannedMode != UNBAN (including BANNED_NORMAL / BANNED_ALL)*/
    val chatBanned: Boolean,
)

/** Member summary (avatar + nickname)*/
data class MemberSummary(
    val accountId: String,
    val displayName: String,
    /**
     * Avatar URL.
     *
     * ⚠️ Group member object (`V2NIMTeamMember`) **without avatar**, must be used separately
     * `V2NIMUserService.getUserList` checks user information and gets `avatar`.
     * This field did not exist here before, and the UI layer wrote an empty string, causing the avatar to always display only the first letter color block.
     */
    val avatarUrl: String = "",
)

/** Group role (aligned with the semantics of SDK V2NIMTeamMemberRole)*/
enum class MemberRole {
    NORMAL, OWNER, MANAGER;

    val isOwnerOrManager: Boolean get() = this == OWNER || this == MANAGER
}

/** One-time operation results on the home page (Toast / Rollback)*/
sealed interface TeamSettingEffect {
    /**
     * Operation failure prompt. Copywriting puts resources, and ViewModel does not hold Context.
     *
     * @param resId failed copywriting resource; the version with errorCode spells the error code
     * @param withCode whether to splice error code
     */
    data class Message(val resId: Int, val code: Int, val withCode: Boolean) : TeamSettingEffect
    data object Dismiss : TeamSettingEffect

    /** After successfully leaving the group, close the group settings and leave the current chat, returning to the conversation list.*/
    data object LeaveTeam : TeamSettingEffect
}

/**
 * Editable group information field in the "More" pop-up layer of the header bar.
 *
 * The two items correspond to the `Group Name` / `Group Description` of the design draft g-info `.fmenu`.
 * Copywriting resources are integrated here, and neither UI nor ViewModel need to maintain a mapping respectively.
 */
enum class TeamInfoField(
    /** Bottom pop-up window title*/
    val titleRes: Int,
    /** Input box placeholder*/
    val placeholderRes: Int,
    /** Prompt after successful update*/
    val successRes: Int,
    /**
     * Whether to allow empty values to be saved.
     *
     * Only **group nickname** is allowed: clear = return to user nickname, which is a legal operation.
     * Clearing the group name and group profile is meaningless (the SDK will reject it or display it blank), so it is prohibited.
     */
    val allowEmpty: Boolean = false,
    /**
     * Maximum word count.
     *
     * ✅ `android:maxLength` from old project layout:
     * - Team name `team_update_name_activity.xml:80` → 30
     * - Group introduction `team_update_introduce_activity.xml:74` → 100
     * - Group nickname `team_update_nickname_activity.xml:77` → 30
     */
    val maxLength: Int,
) {
    /** Group name*/
    NAME(
        titleRes = R.string.team_setting_edit_name,
        placeholderRes = R.string.team_setting_edit_name_hint,
        successRes = R.string.team_setting_edit_name_success,
        maxLength = 30,
    ),

    /** Group introduction*/
    INTRO(
        titleRes = R.string.team_setting_edit_intro,
        placeholderRes = R.string.team_setting_edit_intro_hint,
        successRes = R.string.team_setting_edit_intro_success,
        maxLength = 100,
    ),

    /**
     * My nickname in this group.
     *
     * Share the same pop-up window with NAME / INTRO, but **save through different interfaces**
     * (`updateTeamMemberNick` changes members, not group information),
     * And the result is written back to `state.myNickname` instead of `state.team`.
     */
    MY_NICK(
        titleRes = R.string.team_setting_edit_my_nick,
        placeholderRes = R.string.team_setting_edit_my_nick_hint,
        successRes = R.string.team_setting_edit_my_nick_success,
        allowEmpty = true,
        maxLength = 30,
    ),
}
