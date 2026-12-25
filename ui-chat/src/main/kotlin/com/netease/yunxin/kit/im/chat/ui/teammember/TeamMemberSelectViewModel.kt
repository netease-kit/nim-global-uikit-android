/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teammember

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.friend.V2NIMFriend
import com.netease.nimlib.sdk.v2.friend.V2NIMFriendService
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamMemberRole
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeamMember
import com.netease.nimlib.sdk.v2.user.V2NIMUser
import com.netease.nimlib.sdk.v2.user.V2NIMUserService
import com.netease.yunxin.kit.chatcore.team.NIMTeamMemberCache
import com.netease.yunxin.kit.chatcore.team.NIMTeamMemberComparator
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

data class TeamMemberSelectRow(
    val accountId: String,
    val displayName: String,
    val avatarUrl: String,
    val role: V2NIMTeamMemberRole?,
    val joinTime: Long,
    val excluded: Boolean,
    val selected: Boolean,
)

data class TeamMemberSelectSection(
    val initial: Char,
    val rows: List<TeamMemberSelectRow>,
)

sealed interface TeamMemberSelectState {
    data object Loading : TeamMemberSelectState
    data class Error(val message: String?) : TeamMemberSelectState

    data class Content(
        val sections: List<TeamMemberSelectSection>,
        val selected: List<TeamMemberSelectRow>,
        val query: String,
        val totalMembers: Int,
        val loadingAll: Boolean,
    ) : TeamMemberSelectState {
        val showEmpty: Boolean get() = sections.all { it.rows.isEmpty() }
        val canConfirm: Boolean get() = selected.isNotEmpty()
    }
}

class TeamMemberSelectViewModel(
    private val teamId: String,
    excludedAccountIds: Set<String>,
) : ViewModel() {

    private var excludedAccountIds: Set<String> = excludedAccountIds.toSet()

    companion object {
        const val DISABLED_ALPHA = 0.42f
    }

    private val _state = MutableStateFlow<TeamMemberSelectState>(TeamMemberSelectState.Loading)
    val state: StateFlow<TeamMemberSelectState> = _state.asStateFlow()

    private val userService: V2NIMUserService
        get() = NIMClient.getService(V2NIMUserService::class.java)
    private val friendService: V2NIMFriendService
        get() = NIMClient.getService(V2NIMFriendService::class.java)

    private var rawMembers: List<V2NIMTeamMember> = emptyList()
    private var users: Map<String, V2NIMUser> = emptyMap()
    private var friends: Map<String, V2NIMFriend> = emptyMap()
    private var selectedAccountIds: List<String> = emptyList()
    private var query: String = ""
    private var loadJob: Job? = null
    private var loadAllJob: Job? = null

    init {
        NIMTeamMemberCache.acquire(teamId)
        viewModelScope.launch {
            NIMTeamMemberCache.changes.collect { change ->
                if (change.teamId == teamId &&
                    (change.addedAccountIds.isNotEmpty() ||
                        change.removedAccountIds.isNotEmpty() ||
                        change.updatedAccountIds.isNotEmpty())
                ) {
                    reloadFromCache(showLoading = false)
                }
            }
        }
        load()
    }

    fun load() {
        loadJob?.cancel()
        loadAllJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.value = TeamMemberSelectState.Loading
            ensureFriends()
            val firstPage = NIMTeamMemberCache.loadNextPage(teamId)
            if (firstPage.isFailure) {
                _state.value = TeamMemberSelectState.Error(firstPage.exceptionOrNull()?.message)
                return@launch
            }
            rawMembers = NIMTeamMemberCache.allMembers(teamId)
            ensureUsers(rawMembers)
            publish(loadingAll = !NIMTeamMemberCache.allLoaded.value)
            if (!NIMTeamMemberCache.allLoaded.value) {
                loadAllAsync()
            }
        }
    }

    fun onQueryChange(value: String) {
        query = value.trim()
        publish(loadingAll = (state.value as? TeamMemberSelectState.Content)?.loadingAll ?: false)
    }

    fun toggle(row: TeamMemberSelectRow) {
        if (row.excluded) return
        val current = _state.value as? TeamMemberSelectState.Content ?: return
        val selectedIds = current.selected.map { it.accountId }.toMutableList()
        if (row.accountId in selectedIds) {
            selectedIds.remove(row.accountId)
        } else {
            selectedIds += row.accountId
        }
        selectedAccountIds = selectedIds
        publish(loadingAll = current.loadingAll)
    }

    /** Allows external parties to actively rebind the exclusion list after the member role changes to avoid the selection page from reusing the old collection.*/
    fun updateExcludedAccounts(excluded: Set<String>) {
        if (excluded == excludedAccountIds) return
        val current = state.value as? TeamMemberSelectState.Content
        excludedAccountIds = excluded.toSet()
        if (current != null) {
            selectedAccountIds = selectedAccountIds.filterNot { it in excludedAccountIds }
            publish(loadingAll = current.loadingAll)
        }
    }

    private fun loadAllAsync() {
        if (NIMTeamMemberCache.allLoaded.value) return
        loadAllJob?.cancel()
        loadAllJob = viewModelScope.launch {
            val content = _state.value as? TeamMemberSelectState.Content
            if (content != null) {
                _state.value = content.copy(loadingAll = true)
            }
            val result = NIMTeamMemberCache.loadAll(teamId)
            if (result.isFailure) {
                val latest = _state.value as? TeamMemberSelectState.Content
                if (latest != null) {
                    _state.value = latest.copy(loadingAll = false)
                }
                return@launch
            }
            reloadFromCache(showLoading = false)
        }
    }

    private suspend fun reloadFromCache(showLoading: Boolean) {
        val current = _state.value as? TeamMemberSelectState.Content
        if (showLoading || current == null) {
            _state.value = TeamMemberSelectState.Loading
        }
        rawMembers = NIMTeamMemberCache.allMembers(teamId)
        ensureUsers(rawMembers)
        publish(loadingAll = !NIMTeamMemberCache.allLoaded.value)
    }

    private fun publish(loadingAll: Boolean) {
        val selectedIds = selectedAccountIds.toSet()
        val matched = rawMembers
            .sortedWith(NIMTeamMemberComparator)
            .mapNotNull { member ->
                val accountId = member.accountId ?: return@mapNotNull null
                val user = users[accountId]
                val friend = friends[accountId]
                val matches = query.isEmpty() || TeamMemberSearch.match(
                    query = query,
                    alias = friend?.alias,
                    teamNick = member.teamNick,
                    userName = user?.name,
                    accountId = accountId,
                ) != null
                if (!matches) return@mapNotNull null
                TeamMemberSelectRow(
                    accountId = accountId,
                    displayName = displayNameOf(member, user, friend),
                    avatarUrl = user?.avatar.orEmpty(),
                    role = member.memberRole,
                    joinTime = member.joinTime,
                    excluded = accountId in excludedAccountIds,
                    selected = accountId in selectedIds,
                )
            }
        val buckets = matched.groupBy { initialOf(it.accountId, it.displayName) }
        val grouped = (('A'..'Z').toList() + '#').mapNotNull { initial ->
            buckets[initial]?.let { rows ->
                TeamMemberSelectSection(initial, rows.sortedWith(compareBy { it.displayName.lowercase() }))
            }
        }
        _state.value = TeamMemberSelectState.Content(
            sections = grouped,
            selected = matched.filter { it.selected },
            query = query,
            totalMembers = rawMembers.size,
            loadingAll = loadingAll,
        )
    }

    private fun initialOf(accountId: String, displayName: String): Char {
        val source = displayName.trim().ifEmpty { accountId }
        if (source.isEmpty()) return '#'
        val first = source.first()
        if (first in 'a'..'z') return first.uppercaseChar()
        if (first in 'A'..'Z') return first
        if (isChinese(first)) {
            val pinyin = com.github.promeg.pinyinhelper.Pinyin.toPinyin(first)
            val head = pinyin.firstOrNull()?.uppercaseChar()
            if (head != null && head in 'A'..'Z') return head
        }
        return '#'
    }

    private fun isChinese(c: Char): Boolean =
        c.code in 0x4E00..0x9FFF || c.code in 0x3400..0x4DBF

    private fun displayNameOf(
        member: V2NIMTeamMember,
        user: V2NIMUser?,
        friend: V2NIMFriend?,
    ): String = friend?.alias?.takeIf { it.isNotBlank() }
        ?: member.teamNick?.takeIf {
            it.isNotBlank() && !it.equals(member.accountId, ignoreCase = true)
        }
        ?: friend?.userProfile?.name?.takeIf { it.isNotBlank() }
        ?: user?.name?.takeIf { it.isNotBlank() }
        ?: member.accountId.orEmpty()

    private suspend fun ensureUsers(members: List<V2NIMTeamMember>) {
        val missing = members.mapNotNull { it.accountId }.filter { it.isNotEmpty() && it !in users }
        if (missing.isEmpty()) return
        fetchUsers(missing).let { if (it.isNotEmpty()) users = users + it }
    }

    private suspend fun fetchUsers(accountIds: List<String>): Map<String, V2NIMUser> =
        suspendCancellableCoroutine { cont ->
            userService.getUserList(
                accountIds,
                object : V2NIMSuccessCallback<List<V2NIMUser>> {
                    override fun onSuccess(data: List<V2NIMUser>?) {
                        if (cont.isActive) cont.resume(
                            data.orEmpty()
                                .filter { !it.accountId.isNullOrBlank() }
                                .associateBy { it.accountId },
                            null,
                        )
                    }
                },
                object : V2NIMFailureCallback {
                    override fun onFailure(error: V2NIMError?) {
                        if (cont.isActive) cont.resume(emptyMap(), null)
                    }
                },
            )
        }

    private suspend fun ensureFriends() {
        if (friends.isNotEmpty()) return
        friends = fetchFriends()
    }

    private suspend fun fetchFriends(): Map<String, V2NIMFriend> =
        suspendCancellableCoroutine { cont ->
            friendService.getFriendList(
                object : V2NIMSuccessCallback<List<V2NIMFriend>> {
                    override fun onSuccess(data: List<V2NIMFriend>?) {
                        if (cont.isActive) cont.resume(
                            data.orEmpty()
                                .filter { !it.accountId.isNullOrBlank() }
                                .associateBy { it.accountId },
                            null,
                        )
                    }
                },
                object : V2NIMFailureCallback {
                    override fun onFailure(error: V2NIMError?) {
                        if (cont.isActive) cont.resume(emptyMap(), null)
                    }
                },
            )
        }

    override fun onCleared() {
        NIMTeamMemberCache.release(teamId)
        super.onCleared()
    }
}
