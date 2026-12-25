/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teammember

import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamMemberRole
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType

/**
 * A row for the group members list.
 *
 * ## Why are both "display name" and "matching field" considered good?
 *
 * The list should display the name + possible search subtitles, and the name itself has four levels of protection
 * (Old project `TeamMemberWithUserInfo.getName()`):
 * Friend notes → Group nickname → User nickname → accountId.
 *
 * These fields will be recalculated during each frame reorganization, which will produce a large number of temporary objects and string comparisons.
 * So it’s a one-time calculation here, and the UI only does pure rendering.
 */
data class TeamMemberRow(
    val accountId: String,
    /** List main title: Remarks → Group Nickname → Nickname → Account*/
    val displayName: String,
    /** Avatar URL, empty string means none ([com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar] will degenerate into a color block)*/
    val avatarUrl: String,
    /** Role. Used to display the "Group Owner/Administrator" label and sorting.*/
    val role: V2NIMTeamMemberRole?,
    /** Add time for sorting*/
    val joinTime: Long,
    /** Whether the current account has permission to remove the member by long pressing. Permissions are calculated by ViewModel according to old project role rules.*/
    val canRemove: Boolean = false,
    /** Search hit information; null if there is no search*/
    val hit: SearchHit? = null,
) {
    /** Whether to display role labels: only group owners and administrators are displayed.*/
    val showRoleTag: Boolean
        get() = role == V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_OWNER ||
            role == V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER

    /** Whether you are the group owner (used to select copywriters)*/
    val isOwner: Boolean
        get() = role == V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_OWNER
}

/**
 * Search the hit field.
 *
 * Sequentially align old projects `BaseTeamMemberListAdapter.findSearchResult()`:
 * Remarks → Group Nickname → Nickname → Account, **Stop when hit** (a member only remembers the first field hit).
 *
 * For the corresponding subtitle copy, see `team_member_sub_*` five-language resources.
 */
enum class SearchHitType {
    /** Friends’ notes*/
    ALIAS,

    /** Group nickname*/
    TEAM_NICK,

    /** User nickname*/
    USER_NAME,

    /** account*/
    ACCOUNT,
}

/**
 * Details of a search hit.
 *
 * @param type Which field is hit
 * @param matchedText The original field value of the hit (for subtitle display)
 * @param range hit position, used for name/subtitle highlighting
 */
data class SearchHit(
    val type: SearchHitType,
    val matchedText: String,
    val start: Int,
    val end: Int,
)

/**
 * Group member list page status.
 *
 * Use sealed classes instead of "a bunch of Boolean": `loading` / `content` / `empty` / `error`
 * Naturally mutually exclusive, there will be no contradictory state of "both loading and empty".
 */
sealed interface TeamMemberEffect {
    data class OperationFailed(val code: Int) : TeamMemberEffect
}

sealed interface TeamMemberListState {

    /** The first screen is loading (members have not received any data yet)*/
    data object Loading : TeamMemberListState

    /** First screen failed*/
    data class Error(val message: String?) : TeamMemberListState

    /**
     * There is data (or it is empty after checking).
     *
     * @param rows The members currently to be displayed (sorted, filtered by search terms)
     * @param totalCount The total number of members in the group (not affected by search filtering)
     * @param query current search term, empty string means not searched
     * @param loadingAll Whether full loading is being done for search.
     *   User decision 2026-12-09 "Plan B": **Do not block input** during loading,
     *   A thin prompt will be displayed above the input box, and the results will be automatically refreshed after all amounts are received.
     */
    data class Content(
        val rows: List<TeamMemberRow>,
        val totalCount: Int,
        val query: String = "",
        val loadingAll: Boolean = false,
        val loadingNextPage: Boolean = false,
        /** The business parameters required for inviting members to the current group come from the real group information and complete member set.*/
        val inviteInfo: TeamInviteInfo? = null,
    ) : TeamMemberListState {
        val canAddMember: Boolean get() = inviteInfo?.canInvite == true

        /** Search status and no matching: Display "No results yet"*/
        val showEmpty: Boolean get() = rows.isEmpty() && query.isNotEmpty()
    }
}

/** Parameters required by the group invitation selector; members who are already in the group are still displayed, but are grayed out and unselectable by the selector.*/
data class TeamInviteInfo(
    val teamId: String,
    val teamType: V2NIMTeamType,
    val excludedAccountIds: Set<String>,
    val maxSelectCount: Int,
    val canInvite: Boolean,
) {
    val isFull: Boolean get() = maxSelectCount <= 0
}
