/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teamsetting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamAgreeMode
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamInviteMode
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamJoinMode
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamMemberRole
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamUpdateInfoMode
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.chatcore.team.NIMTeamMemberCache
import com.netease.yunxin.kit.chatcore.team.NIMTeamCreationService
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * Group settings homepage ViewModel.
 *
 * ## Business fact source
 * Old project `TeamSettingViewModel.java` + `BaseTeamSettingActivity.java`:
 * - Enter the page and send group information, members, pinned/do not disturb status
 * - Rollback if switch fails (old project sw.toggle())
 * - Three roles of group owner/administrator/ordinary member control visibility
 * - Disband/leave the group will be executed after the second confirmation, and the event will be closed successfully.
 */
class TeamSettingViewModel(
    private val teamId: String,
    private val dataSource: TeamSettingDataSource,
) : ViewModel() {

    private val _state = MutableStateFlow<TeamSettingState>(TeamSettingState.Loading)
    val state: StateFlow<TeamSettingState> = _state.asStateFlow()

    private val _effect = Channel<TeamSettingEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    /**
     * The number of members displayed horizontally. User 2026-12-09 requested to display 10 items, if more than 10 items are displayed, they will be displayed at the end.
     * "More" ellipsis enters the group member list (only 5 are drawn in the design draft, overridden by user decision-making).
     */
    private val memberPreviewLimit = TeamSettingMetrics.MEMBER_PREVIEW_LIMIT
    private var loadJob: Job? = null
    private var avatarUpdateJob: Job? = null

    init {
        NIMTeamMemberCache.acquire(teamId)
        viewModelScope.launch {
            NIMTeamMemberCache.changes.collect { change ->
                if (change.teamId == teamId &&
                    (change.addedAccountIds.isNotEmpty() ||
                        change.removedAccountIds.isNotEmpty() ||
                        change.updatedAccountIds.isNotEmpty())
                ) {
                    // The member event first updates the shared cache, and then reloads the group information, number of people, and preview members.
                    load()
                }
            }
        }
        load()
    }

    override fun onCleared() {
        NIMTeamMemberCache.release(teamId)
        super.onCleared()
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            // The group data and the personal character must be concurrent; both are independent data on the first screen, and serialization will amplify the SDK delay.
            val (teamResult, selfResult) = coroutineScope {
                val team = async { dataSource.loadTeam(teamId) }
                val self = async { dataSource.loadSelfMember(teamId) }
                team.await() to self.await()
            }

            if (teamResult.isFailure) {
                _state.value = TeamSettingState.Error(
                    code = (teamResult.exceptionOrNull() as? TeamSettingException)?.code ?: -1,
                    message = teamResult.exceptionOrNull()?.message,
                )
                return@launch
            }
            val team = teamResult.getOrThrow()
            NIMTeamMemberCache.applyTeamInfo(team)
            if (!team.isValidTeam) {
                _state.value = TeamSettingState.Error(
                    code = -1,
                    message = "team is no longer valid",
                )
                _effect.send(TeamSettingEffect.Dismiss)
                return@launch
            }
            // Use the real group type returned by the SDK to drive all subsequent queries: if the advanced group (SUPER) passes NORMAL, no members will be found.
            val teamType = team.teamType

            val selfRole = when (selfResult.getOrNull()?.memberRole) {
                V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_OWNER -> MemberRole.OWNER
                V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER -> MemberRole.MANAGER
                else -> MemberRole.NORMAL
            }
            val myNickname = selfResult.getOrNull()?.teamNick.orEmpty()

            // The group chat page and the group member page share the NIMTeamMemberCache; the group settings page must also be switched to the same
            // Authoritative source to avoid "pulling a copy of the settings page + caching a copy of the group chat" causing the two sets of member statuses to be returned.
            // When entering for the first time, the first page of the cache is repulsed. After that, members are added/removed and the cache monitors incremental updates.
            val memberPageResult = NIMTeamMemberCache.loadNextPage(teamId, teamType)
            if (memberPageResult.isFailure) {
                _state.value = TeamSettingState.Error(
                    code = -1,
                    message = memberPageResult.exceptionOrNull()?.message,
                )
                return@launch
            }
            // 2026-12-09 User request: Only display a fixed quantity, and no longer make a judgment on "whether there are more".
            // Deduplication by account here is boundary protection: SDK paging or event reentry cannot allow the same member to be rendered twice.
            val rawMembers = NIMTeamMemberCache.allMembers(teamId)
                .asSequence()
                // The Members preview of the group settings displays the group members themselves, including the group owner and current account;
                // No "remove yourself" business filtering is done here, the total number of members remains the same as the visible members.
                .distinctBy { it.accountId }
                .take(memberPreviewLimit)
                .toList()

            // Group member objects do not have avatars, and user information must be checked again.
            // The default teamNick may be equal to accountId, and this placeholder value cannot be allowed to cover the real nickname.
            val accountIds = rawMembers.mapNotNull { it.accountId }
            val users = dataSource.loadUsers(accountIds)
            val friends = dataSource.loadFriends(accountIds)
            val members = rawMembers.map { member ->
                val accountId = member.accountId.orEmpty()
                val user = users[accountId]
                val friend = friends[accountId]
                val teamNick = member.teamNick?.takeIf {
                    it.isNotBlank() && !it.equals(accountId, ignoreCase = true)
                }
                val alias = friend?.alias?.takeIf { it.isNotBlank() }
                val profileName = friend?.userProfile?.name?.takeIf { it.isNotBlank() }
                    ?: user?.name?.takeIf { it.isNotBlank() }
                val avatar = friend?.userProfile?.avatar?.takeIf { it.isNotBlank() }
                    ?: user?.avatar.orEmpty()
                MemberSummary(
                    accountId = accountId,
                    displayName = alias ?: teamNick ?: profileName ?: nameFromAccount(accountId),
                    avatarUrl = avatar,
                )
            }

            _state.value = TeamSettingState.Content(
                team = TeamSummary(
                    teamId = team.teamId.orEmpty(),
                    name = team.name.orEmpty().ifBlank { team.teamId.orEmpty() },
                    avatarUrl = team.avatar.orEmpty(),
                    intro = team.intro.orEmpty(),
                    memberCount = team.memberCount,
                    isDiscussionGroup = isDiscussionTeam(team.teamType, team.serverExtension),
                    inviteAll = team.inviteMode == V2NIMTeamInviteMode.V2NIM_TEAM_INVITE_MODE_ALL,
                    updateInfoAll = team.updateInfoMode ==
                        V2NIMTeamUpdateInfoMode.V2NIM_TEAM_UPDATE_INFO_MODE_ALL,
                    joinNeedsApproval = team.joinMode != V2NIMTeamJoinMode.V2NIM_TEAM_JOIN_MODE_FREE,
                    atAllMode = resolveAtAllMode(team.serverExtension),
                    inviteeConsent = team.agreeMode == V2NIMTeamAgreeMode.V2NIM_TEAM_AGREE_MODE_AUTH,
                    chatBanned = isChatBanned(team.chatBannedMode),
                ),
                selfRole = selfRole,
                myNickname = myNickname,
                members = members,
            )
        }
    }

    /** Switch group ban (only called by advanced group owners). Rollback on failure.*/
    fun toggleChatBanned() {
        val content = currentContent() ?: return
        if (!canToggleGroupMute(content)) return
        val next = !content.team.chatBanned
        updateContent { it.copy(team = it.team.copy(chatBanned = next)) }
        viewModelScope.launch {
            dataSource.setChatBanned(teamId, next).fold(
                // guard:allow Optimistic update has been written to the state before the call, no additional action is required for success; the failed branch is responsible for rollback
                onSuccess = { },
                onFailure = { error ->
                    updateContent { it.copy(team = it.team.copy(chatBanned = !next)) }
                    sendError(error)
                },
            )
        }
    }

    /** Switch invitation permissions (everyone/group owner and administrator). Rollback on failure.*/
    fun setInviteAll(all: Boolean) {
        val content = currentContent() ?: return
        if (!content.selfRole.isOwnerOrManager || content.team.isDiscussionGroup) return
        val old = content.team.inviteAll
        updateContent { it.copy(team = it.team.copy(inviteAll = all)) }
        viewModelScope.launch {
            dataSource.setInviteMode(teamId, all).fold(
                // guard:allow Optimistic update has been written to the state before the call, no additional action is required for success; the failed branch is responsible for rollback
                onSuccess = { },
                onFailure = { error ->
                    updateContent { it.copy(team = it.team.copy(inviteAll = old)) }
                    sendError(error)
                },
            )
        }
    }

    /** Toggle the switch that requires review when applying to join the group. Rollback on failure.*/
    fun setJoinNeedsApproval(needsApproval: Boolean) {
        val content = currentContent() ?: return
        if (!content.selfRole.isOwnerOrManager || content.team.isDiscussionGroup) return
        val old = content.team.joinNeedsApproval
        updateContent { it.copy(team = it.team.copy(joinNeedsApproval = needsApproval)) }
        viewModelScope.launch {
            dataSource.setJoinMode(teamId, needsApproval).fold(
                // guard:allow Optimistic update has been written to the state before the call, no additional action is required for success; the failed branch is responsible for rollback
                onSuccess = { },
                onFailure = { error ->
                    updateContent { it.copy(team = it.team.copy(joinNeedsApproval = old)) }
                    sendError(error)
                },
            )
        }
    }

    /** Switch group information editing permissions. Rollback on failure.*/
    fun setUpdateInfoAll(all: Boolean) {
        val content = currentContent() ?: return
        if (!content.selfRole.isOwnerOrManager || content.team.isDiscussionGroup) return
        val old = content.team.updateInfoAll
        updateContent { it.copy(team = it.team.copy(updateInfoAll = all)) }
        viewModelScope.launch {
            dataSource.setUpdateInfoMode(teamId, all).fold(
                // guard:allow Optimistic update has been written to the state before the call, no additional action is required for success; the failed branch is responsible for rollback
                onSuccess = { },
                onFailure = { error ->
                    updateContent { it.copy(team = it.team.copy(updateInfoAll = old)) }
                    sendError(error)
                },
            )
        }
    }

    /** Toggle "Whether invitees need to agree". Rollback on failure.*/
    fun setInviteeConsent(consent: Boolean) {
        val content = currentContent() ?: return
        if (!content.selfRole.isOwnerOrManager || content.team.isDiscussionGroup) return
        val old = content.team.inviteeConsent
        updateContent { it.copy(team = it.team.copy(inviteeConsent = consent)) }
        viewModelScope.launch {
            dataSource.setAgreeMode(teamId, consent).fold(
                // guard:allow Optimistic update has been written to the state before the call, no additional action is required for success; the failed branch is responsible for rollback
                onSuccess = { },
                onFailure = { error ->
                    updateContent { it.copy(team = it.team.copy(inviteeConsent = old)) }
                    sendError(error)
                },
            )
        }
    }

    /** Disband the group (group owner). Close the page after success.*/
    fun dismissTeam() {
        val content = currentContent() ?: return
        if (content.selfRole != MemberRole.OWNER || content.team.isDiscussionGroup) return
        viewModelScope.launch {
            dataSource.dismissTeam(teamId).fold(
                onSuccess = {
                    NIMTeamMemberCache.clear()
                    _effect.send(TeamSettingEffect.Dismiss)
                },
                onFailure = { error -> sendError(error) },
            )
        }
    }

    /** Withdraw from the group (the group owner transfers/disbands the branch, and the administrator/ordinary members leave the group directly). Close the page after success.*/
    fun leaveTeam() {
        if (currentContent() == null) return
        viewModelScope.launch {
            dataSource.leaveTeam(teamId, isOwner = currentContent()?.selfRole == MemberRole.OWNER).fold(
                onSuccess = {
                    NIMTeamMemberCache.clear()
                    _effect.send(TeamSettingEffect.LeaveTeam)
                },
                onFailure = { error -> sendError(error) },
            )
        }
    }

    private fun currentContent(): TeamSettingState.Content? =
        _state.value as? TeamSettingState.Content

    private fun canToggleGroupMute(content: TeamSettingState.Content): Boolean =
        canToggleGroupMute(content.team.isDiscussionGroup, content.selfRole)

    private fun updateContent(transform: (TeamSettingState.Content) -> TeamSettingState.Content) {
        val content = currentContent() ?: return
        _state.value = transform(content)
    }

    /**
     * Change group name/change group profile.
     *
     * After success, only the corresponding fields of the local state will be updated, and the entire page will not be reloaded - the entire page load will be reset.
     * In the optimistic state of other switches, the item the user is operating may flash once.
     * If the Toast event fails, the interface will keep its original value (no need to roll back because it was not changed in advance).
     *
     * @param field The field to be changed (NAME / INTRO)
     * @param value new value (trimmed, not empty, guaranteed by pop-up window)
     */
    fun updateTeamField(field: TeamInfoField, value: String) {
        viewModelScope.launch {
            val result = when (field) {
                TeamInfoField.NAME -> dataSource.setTeamName(teamId, value)
                TeamInfoField.INTRO -> dataSource.setTeamIntro(teamId, value)
                TeamInfoField.MY_NICK -> dataSource.setMyTeamNick(teamId, value)
            }
            result
                .onSuccess {
                    updateContent { content ->
                        when (field) {
                            TeamInfoField.NAME ->
                                content.copy(team = content.team.copy(name = value))

                            TeamInfoField.INTRO ->
                                content.copy(team = content.team.copy(intro = value))

                            // The nickname is not on team, what is changed is the field of Content itself.
                            TeamInfoField.MY_NICK ->
                                content.copy(myNickname = value)
                        }
                    }
                    _effect.send(
                        TeamSettingEffect.Message(
                            resId = field.successRes,
                            code = 0,
                            withCode = false,
                        ),
                    )
                }
                .onFailure { sendError(it) }
        }
    }

    /**
     * Modify group avatar.
     *
     * First upload the selected local picture (photo album/photograph/default avatar transfer file) as NOS URL,
     * Then call the group information avatar update; **The page avatar will be updated only after the interface is successful**, if it fails, the old avatar will be retained.
     */
    fun updateTeamAvatar(avatarPath: String) {
        if (avatarPath.isBlank() || avatarUpdateJob?.isActive == true) return
        val content = currentContent() ?: return
        if (!canUpdateTeamInfo(content.selfRole, content.team.isDiscussionGroup, content.team.updateInfoAll)) return
        avatarUpdateJob = viewModelScope.launch {
            val url = NIMTeamCreationService().uploadAvatar(avatarPath)
                .getOrElse { error ->
                    sendError(error)
                    return@launch
                }
            dataSource.setTeamAvatar(teamId, url)
                .onSuccess {
                    updateContent { current ->
                        current.copy(team = current.team.copy(avatarUrl = url))
                    }
                }
                .onFailure { sendError(it) }
        }
    }

    /** Operation failed: A structured event was sent, and the copy was converted by the Screen layer using resources.*/
    private suspend fun sendError(error: Throwable) {
        val code = (error as? TeamSettingException)?.code ?: -1
        _effect.send(
            TeamSettingEffect.Message(
                resId = R.string.team_setting_operation_failed,
                code = code,
                withCode = code > 0,
            ),
        )
    }

    /** If there is no nickname, use the first 2 digits of the account number as the display name, consistent with the style of the initials in the design draft.*/
    private fun nameFromAccount(account: String): String =
        if (account.length >= 2) account.take(2).uppercase() else account.uppercase()
}

fun teamSettingViewModelFactory(
    teamId: String,
    dataSource: TeamSettingDataSource = TeamSettingDataSource(),
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
        return TeamSettingViewModel(teamId, dataSource) as T
    }
}
