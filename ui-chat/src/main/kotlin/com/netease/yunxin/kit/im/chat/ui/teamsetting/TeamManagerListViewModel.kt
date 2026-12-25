/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teamsetting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamMemberRole
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeamMember
import com.netease.yunxin.kit.chatcore.team.NIMTeamMemberCache
import com.netease.yunxin.kit.im.chat.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** One row for the group admin list (group owner + admin).*/
data class TeamManagerRow(
    val accountId: String,
    val displayName: String,
    val avatarUrl: String,
    val role: V2NIMTeamMemberRole,
) {
    val isOwner: Boolean get() = role == V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_OWNER
}

/** "Add Administrator" bottom selector state.*/
data class TeamManagerPicker(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val candidates: List<TeamManagerRow> = emptyList(),
    val selected: Set<String> = emptySet(),
    val submitting: Boolean = false,
) {
    val canSubmit: Boolean get() = !loading && !failed && !submitting && selected.isNotEmpty()
}

sealed interface TeamManagerListState {
    data object Loading : TeamManagerListState
    data class Error(val message: String?) : TeamManagerListState

    data class Content(
        val rows: List<TeamManagerRow>,
        /** Whether the current account is the group owner: the administrator list can only be viewed by the group owner; additions and deletions are only available to the group owner (old project viewEditManager).*/
        val canManage: Boolean,
        /** null = close the selector.*/
        val picker: TeamManagerPicker? = null,
    ) : TeamManagerListState
}

/**
 * Group administrator list ViewModel.
 *
 * Old project `BaseTeamManagerListActivity`:
 * - The list includes "group owner + administrator" (this user confirmation must include the group owner);
 * - The group owner can add the entrance and remove the administrator;
 * - Add selector's filter list = existing administrator + current account;
 * - Add/remove are all `updateTeamMemberRole`.
 */
class TeamManagerListViewModel(
    private val teamId: String,
    private val dataSource: TeamSettingDataSource = TeamSettingDataSource(),
) : ViewModel() {

    private val _state = MutableStateFlow<TeamManagerListState>(TeamManagerListState.Loading)
    val state: StateFlow<TeamManagerListState> = _state.asStateFlow()

    private val _effect = Channel<TeamSettingEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    /** Prevent repeated submissions (addition/removal) at the same time.*/
    private var mutating = false
    private var loadJob: Job? = null
    private var candidateCache: Map<String, TeamManagerRow> = emptyMap()

    init {
        NIMTeamMemberCache.acquire(teamId)
        viewModelScope.launch {
            NIMTeamMemberCache.changes.collect { change ->
                if (change.teamId == teamId &&
                    (change.addedAccountIds.isNotEmpty() ||
                        change.removedAccountIds.isNotEmpty() ||
                        change.updatedAccountIds.isNotEmpty())
                ) {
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
            _state.value = TeamManagerListState.Loading
            dataSource.loadManagers(teamId).fold(
                onSuccess = { managers ->
                    val rows = rowsOf(managers)
                    _state.value = TeamManagerListState.Content(
                        rows = rows,
                        canManage = rows.any {
                            it.isOwner && it.accountId == TeamSettingDataSource.currentAccount()
                        },
                    )
                },
                onFailure = { error ->
                    _state.value = TeamManagerListState.Error(error.message)
                },
            )
        }
    }

    /** Open the add admin bottom selector and load optional regular members.*/
    fun openPicker() {
        val content = _state.value as? TeamManagerListState.Content ?: return
        if (!content.canManage || content.picker != null) return
        _state.value = content.copy(picker = TeamManagerPicker(loading = true))
        viewModelScope.launch {
            val result = dataSource.loadAdminCandidates(teamId)
            val latest = _state.value as? TeamManagerListState.Content ?: return@launch
            val picker = latest.picker ?: return@launch
            _state.value = if (result.isSuccess) {
                val candidates = rowsOf(result.getOrThrow())
                candidateCache = candidates.associateBy { it.accountId }
                latest.copy(
                    picker = picker.copy(
                        loading = false,
                        failed = false,
                        candidates = candidates,
                    ),
                )
            } else {
                latest.copy(picker = picker.copy(loading = false, failed = true))
            }
        }
    }

    fun closePicker() {
        val content = _state.value as? TeamManagerListState.Content ?: return
        if (content.picker?.submitting == true) return
        _state.value = content.copy(picker = null)
    }

    fun toggleCandidate(accountId: String) {
        val content = _state.value as? TeamManagerListState.Content ?: return
        val picker = content.picker ?: return
        if (picker.loading || picker.submitting) return
        val next = if (accountId in picker.selected) {
            picker.selected - accountId
        } else {
            picker.selected + accountId
        }
        _state.value = content.copy(picker = picker.copy(selected = next))
    }

    /** Compatible with the old confirmation entrance; in the new version, use the group member selection page and then go to [addSelectedMembers].*/
    fun confirmAdd() {
        val content = _state.value as? TeamManagerListState.Content ?: return
        val picker = content.picker ?: return
        if (!picker.canSubmit || mutating) return
        val accounts = picker.selected.toList()
        mutateAdd(accounts, closePicker = true)
    }

    /** Add administrators after returning to the new group member selection page, and only partially update the current list.*/
    fun addSelectedMembers(accountIds: List<String>) {
        if (accountIds.isEmpty() || mutating) return
        val content = _state.value as? TeamManagerListState.Content ?: return
        if (!content.canManage) return
        val unique = accountIds.filter { id ->
            content.rows.none { it.accountId == id } &&
                id != TeamSettingDataSource.currentAccount()
        }
        if (unique.isEmpty()) return
        mutateAdd(unique, closePicker = false)
    }

    private fun mutateAdd(accounts: List<String>, closePicker: Boolean) {
        val content = _state.value as? TeamManagerListState.Content ?: return
        mutating = true
        if (content.picker != null) {
            _state.value = content.copy(picker = content.picker.copy(submitting = true))
        }
        viewModelScope.launch {
            val members = dataSource.loadMemberByAccountIds(teamId, accounts).getOrNull().orEmpty()
            val users = dataSource.loadUsers(accounts)
            val friends = dataSource.loadFriends(accounts)
            val profiles = accounts.associateWith { accountId ->
                val user = users[accountId]
                val friend = friends[accountId]
                TeamManagerRow(
                    accountId = accountId,
                    displayName = friend?.alias?.takeIf { it.isNotBlank() }
                        ?: user?.name?.takeIf { it.isNotBlank() }
                        ?: accountId,
                    avatarUrl = friend?.userProfile?.avatar?.takeIf { it.isNotBlank() }
                        ?: user?.avatar.orEmpty(),
                    role = V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER,
                )
            }
            val result = dataSource.updateManagers(teamId, accounts, manager = true)
            mutating = false
            result.fold(
                onSuccess = {
                    val latest = _state.value as? TeamManagerListState.Content ?: return@fold
                    val additions = if (members.isNotEmpty()) {
                        members.mapNotNull { member ->
                            val accountId = member.accountId ?: return@mapNotNull null
                            profiles[accountId] ?: TeamManagerRow(
                                accountId = accountId,
                                displayName = member.teamNick?.takeIf {
                                    it.isNotBlank() && !it.equals(accountId, ignoreCase = true)
                                } ?: accountId,
                                avatarUrl = "",
                                role = V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER,
                            )
                        }
                    } else {
                        accounts.mapNotNull { accountId ->
                            profiles[accountId]?.copy(
                                role = V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER,
                            )
                        }
                    }
                    val next = (latest.rows + additions)
                        .distinctBy { it.accountId }
                        .sortedWith(compareBy<TeamManagerRow> { roleWeight(it.role) })
                    _state.value = latest.copy(
                        rows = next,
                        picker = if (closePicker) null else latest.picker,
                    )
                },
                onFailure = { error ->
                    if (closePicker) {
                        val latest = _state.value as? TeamManagerListState.Content
                        val latestPicker = latest?.picker
                        if (latest != null && latestPicker != null) {
                            _state.value = latest.copy(picker = latestPicker.copy(submitting = false))
                        }
                    }
                    sendError(error)
                },
            )
        }
    }

    /** Remove admin. The group owner row cannot be removed (there is no remove call for owner outside the list).*/
    fun removeManager(accountId: String) {
        if (mutating) return
        val content = _state.value as? TeamManagerListState.Content ?: return
        val target = content.rows.firstOrNull { it.accountId == accountId } ?: return
        if (target.isOwner) return
        mutating = true
        viewModelScope.launch {
            val result = dataSource.updateManagers(teamId, listOf(accountId), manager = false)
            mutating = false
            result.fold(
                onSuccess = {
                    val latest = _state.value as? TeamManagerListState.Content ?: return@fold
                    _state.value = latest.copy(rows = latest.rows.filterNot { it.accountId == accountId })
                },
                onFailure = { error -> sendError(error) },
            )
        }
    }

    private fun roleWeight(role: V2NIMTeamMemberRole): Int = when (role) {
        V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_OWNER -> 0
        V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER -> 1
        else -> 2
    }

    private suspend fun rowsOf(members: List<V2NIMTeamMember>): List<TeamManagerRow> {
        val accountIds = members.mapNotNull { it.accountId }
        val cachedMembers = NIMTeamMemberCache.membersOf(teamId, accountIds)
        val membersWithCache = members.map { member ->
            val accountId = member.accountId
            if (accountId != null) cachedMembers[accountId] ?: member else member
        }
        val users = dataSource.loadUsers(accountIds)
        val friends = dataSource.loadFriends(accountIds)
        return membersWithCache.mapNotNull { member ->
            val accountId = member.accountId ?: return@mapNotNull null
            val user = users[accountId]
            val friend = friends[accountId]
            TeamManagerRow(
                accountId = accountId,
                displayName = friend?.alias?.takeIf { it.isNotBlank() }
                    ?: member.teamNick?.takeIf {
                        it.isNotBlank() && !it.equals(accountId, ignoreCase = true)
                    }
                    ?: friend?.userProfile?.name?.takeIf { it.isNotBlank() }
                    ?: user?.name?.takeIf { it.isNotBlank() }
                    ?: accountId,
                avatarUrl = friend?.userProfile?.avatar?.takeIf { it.isNotBlank() }
                    ?: user?.avatar.orEmpty(),
                role = member.memberRole,
            )
        }.sortedWith(compareBy<TeamManagerRow> { roleWeight(it.role) })
    }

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
}

fun teamManagerListViewModelFactory(
    teamId: String,
    dataSource: TeamSettingDataSource = TeamSettingDataSource(),
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        TeamManagerListViewModel(teamId, dataSource) as T
}
