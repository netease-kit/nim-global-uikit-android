/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teammember

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.friend.V2NIMFriendService
import com.netease.nimlib.sdk.v2.friend.V2NIMFriend
import com.netease.nimlib.sdk.v2.team.V2NIMTeamService
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamInviteMode
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamMemberRole
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeam
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeamMember
import com.netease.nimlib.sdk.v2.user.V2NIMUser
import com.netease.nimlib.sdk.v2.user.V2NIMUserService
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.chatcore.team.NIMTeamMemberCache
import com.netease.yunxin.kit.chatcore.team.NIMTeamMemberComparator
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * ViewModel of the group member list page.
 *
 * ## Data source
 *
 * The member list itself comes from [NIMTeamMemberCache] (shared with the group chat page, user decision 2026-12-09),
 * Nickname/avatar/remarks belong to "user information" and are not in the cache. Additional checks are required:
 * - User information: `V2NIMUserService.getUserList` (batch, get one page of accounts at a time)
 * - Friend notes: `V2NIMFriendService.getFriendList` (full amount, usually dozens of friends)
 *
 * ## Loading strategy (user 2026-12-09 decision)
 *
 * - **Lazy loading**: When entering the page, only pull the 1st page (150 items), scroll to the bottom and pull the next page;
 * - **Full amount when searching**: "Full amount is loaded when clicking the search box, otherwise it cannot be retrieved"——
 *   Adopt plan B: trigger full loading but **not block input**, and automatically refresh the results after loading.
 *
 * ## Life cycle
 *
 * `acquire` in `init`, `release` in `onCleared`. Reference counting guarantee
 * "Group chat page + member page" will not affect each other when they are opened at the same time.
 */
class TeamMemberListViewModel(
    private val teamId: String,
) : ViewModel() {

    private val _state = MutableStateFlow<TeamMemberListState>(TeamMemberListState.Loading)
    val state: StateFlow<TeamMemberListState> = _state.asStateFlow()

    private val _effect = Channel<TeamMemberEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private val userService: V2NIMUserService
        get() = NIMClient.getService(V2NIMUserService::class.java)

    private val friendService: V2NIMFriendService
        get() = NIMClient.getService(V2NIMFriendService::class.java)

    private val teamService: V2NIMTeamService
        get() = NIMClient.getService(V2NIMTeamService::class.java)

    /** Original member (from cache, sorted by [NIMTeamMemberComparator])*/
    private var rawMembers: List<V2NIMTeamMember> = emptyList()

    /** accountId -> user information*/
    private var users: Map<String, V2NIMUser> = emptyMap()

    /** accountId -> friend (note source)*/
    private var friends: Map<String, V2NIMFriend> = emptyMap()

    /** Accounts that have already pulled user information to avoid repeated requests*/
    private val loadedUserAccounts = mutableSetOf<String>()


    private var currentQuery: String = ""
    private var loadingJob: Job? = null
    private var searchJob: Job? = null
    private var teamType: V2NIMTeamType = V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL

    init {
        // Shared cache with group chat page: +1 reference count
        NIMTeamMemberCache.acquire(teamId)
        viewModelScope.launch {
            NIMTeamMemberCache.changes.collect { change ->
                if (change.teamId == teamId &&
                    (change.addedAccountIds.isNotEmpty() ||
                        change.removedAccountIds.isNotEmpty() ||
                        change.updatedAccountIds.isNotEmpty())
                ) {
                    // SDK events first update the cache and then re-aggregate user profiles, permissions, and search results.
                    refresh()
                }
            }
        }
        refresh()
    }

    /** First screen / retry / reload after cache changes.*/
    fun refresh() {
        loadingJob?.cancel()
        loadingJob = viewModelScope.launch {
            _state.value = TeamMemberListState.Loading

            // Remarks only need to be taken once (the friend list does not change with paging)
            ensureFriends()

            // Obtain the real group information first: invitation permissions and remaining capacity must be calculated according to the group rules of the old project, and the upper limit of occupancy cannot be used.
            // When a new group is first created, the local SDK library may not be available yet. If it cannot be found locally, continue to use the cloud.
            val team = fetchTeam() ?: fetchTeamFromCloud()
            if (team == null) {
                _state.value = TeamMemberListState.Error(null)
                return@launch
            }
            latestTeam = team
            teamType = team.teamType ?: V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL

            val pageResult = NIMTeamMemberCache.loadNextPage(teamId)
            if (pageResult.isFailure) {
                NIMLog.w(TAG, "loadNextPage failed: ${pageResult.exceptionOrNull()?.message}")
                _state.value = TeamMemberListState.Error(null)
                return@launch
            }

            rawMembers = NIMTeamMemberCache.allMembers(teamId)
            ensureUsers(rawMembers)
            publish()
        }
    }

    /**
     * Scroll all the way to the next page.
     *
     * Idempotent: Return directly when loading/all loaded.
     */
    fun loadNextPageIfNeeded() {
        val content = _state.value as? TeamMemberListState.Content ?: return
        if (content.loadingNextPage || NIMTeamMemberCache.allLoaded.value) return
        // There is no pagination in the search mode: the search requires the full amount, use loadAllForSearch
        if (currentQuery.isNotEmpty()) return

        loadingJob = viewModelScope.launch {
            val before = rawMembers.size
            _state.value = content.copy(loadingNextPage = true)
            val result = NIMTeamMemberCache.loadNextPage(teamId)
            if (result.isFailure) {
                NIMLog.w(TAG, "next page failed: ${result.exceptionOrNull()?.message}")
                publish()
                return@launch
            }
            rawMembers = NIMTeamMemberCache.allMembers(teamId)
            ensureUsers(rawMembers)
            NIMLog.d(TAG, "next page: $before -> ${rawMembers.size}")
            publish()
        }
    }

    /**
     * The search box is clicked/entered to change.
     *
     * ## User decision-making (2026-12-09, Option B)
     *
     * "When you click the search box to start searching, you need to load it in full, otherwise it will not be retrieved" +
     * "Does not block input, automatically refreshes results after loading."
     *
     * So do two things here:
     * 1. Immediately use **existing data** to filter the results (the user will see feedback immediately);
     * 2. Full loading in the background, and re-filtering after completion (result completion).
     */
    fun onQueryChange(query: String) {
        currentQuery = query.trim()

        if (currentQuery.isEmpty()) {
            searchJob?.cancel()
            publish()
            return
        }

        // Use existing data to produce results first (zero latency)
        publish()

        // Already fully loaded, just waiting for it
        if ((_state.value as? TeamMemberListState.Content)?.loadingAll == true) return
        if (NIMTeamMemberCache.allLoaded.value) return

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val content = _state.value as? TeamMemberListState.Content
            if (content != null) {
                _state.value = content.copy(loadingAll = true)
            }
            val result = NIMTeamMemberCache.loadAll(teamId)
            if (result.isFailure) {
                NIMLog.w(TAG, "loadAll failed: ${result.exceptionOrNull()?.message}")
            }
            rawMembers = NIMTeamMemberCache.allMembers(teamId)
            ensureUsers(rawMembers)
            publish()
        }
    }

    /** The search box gets focus (it needs to be preloaded even if it has not been typed yet, the user may type immediately).*/
    fun onSearchFocused() {
        if (NIMTeamMemberCache.allLoaded.value) return
        if ((_state.value as? TeamMemberListState.Content)?.loadingAll == true) return

        searchJob = viewModelScope.launch {
            val content = _state.value as? TeamMemberListState.Content ?: return@launch
            _state.value = content.copy(loadingAll = true)
            NIMTeamMemberCache.loadAll(teamId)
            rawMembers = NIMTeamMemberCache.allMembers(teamId)
            ensureUsers(rawMembers)
            publish()
        }
    }

    override fun onCleared() {
        // Shared cache with group chat page: reference count -1, reset to zero to truly clean up
        NIMTeamMemberCache.release(teamId)
        super.onCleared()
    }

    // ──────────────────────── Internal ────────────────────────

    private suspend fun fetchTeam(): V2NIMTeam? =
        suspendCancellableCoroutine { cont ->
            teamService.getTeamInfo(
                teamId,
                teamType,
                V2NIMSuccessCallback { team -> if (cont.isActive) cont.resume(team, null) },
                V2NIMFailureCallback {
                    if (teamType == V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL && cont.isActive) {
                        teamType = V2NIMTeamType.V2NIM_TEAM_TYPE_SUPER
                        teamService.getTeamInfo(
                            teamId,
                            teamType,
                            V2NIMSuccessCallback { team -> if (cont.isActive) cont.resume(team, null) },
                            V2NIMFailureCallback { if (cont.isActive) cont.resume(null, null) },
                        )
                    } else if (cont.isActive) {
                        cont.resume(null, null)
                    }
                },
            )
        }

    private suspend fun fetchTeamFromCloud(): V2NIMTeam? {
        val candidates = listOf(
            V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL,
            V2NIMTeamType.V2NIM_TEAM_TYPE_SUPER,
            V2NIMTeamType.V2NIM_TEAM_TYPE_INVALID,
        )
        for (type in candidates) {
            val team = suspendCancellableCoroutine { cont ->
                teamService.getTeamInfoFromCloud(
                    teamId,
                    type,
                    V2NIMSuccessCallback { value -> if (cont.isActive) cont.resume(value, null) },
                    V2NIMFailureCallback { if (cont.isActive) cont.resume(null, null) },
                )
            }
            if (team != null) {
                teamType = type
                return team
            }
        }
        return null
    }

    private fun publish() {
        val query = currentQuery
        val hasData = rawMembers.isNotEmpty()

        val rows = rawMembers.mapNotNull { member ->
            val accountId = member.accountId ?: return@mapNotNull null
            val user = users[accountId]
            val friend = friends[accountId]

            val hit = if (query.isEmpty()) {
                null
            } else {
                TeamMemberSearch.match(
                    query = query,
                    alias = friend?.alias,
                    teamNick = member.teamNick,
                    userName = user?.name,
                    accountId = accountId,
                ) ?: return@mapNotNull null // If there is no hit, filter it out directly.
            }

            TeamMemberRow(
                accountId = accountId,
                displayName = displayNameOf(member, user, friend),
                avatarUrl = avatarOf(user),
                role = member.memberRole,
                joinTime = member.joinTime,
                canRemove = canRemoveMember(member),
                hit = hit,
            )
        }

        val allLoaded = NIMTeamMemberCache.allLoaded.value
        _state.value = when {
            // There is no data on the first screen and the cache says it has been loaded → The group really has no members (this page usually excludes itself)
            !hasData && allLoaded -> TeamMemberListState.Content(
                rows = emptyList(),
                totalCount = 0,
                query = query,
                inviteInfo = buildInviteInfo(),
            )

            !hasData -> TeamMemberListState.Loading

            else -> TeamMemberListState.Content(
                rows = rows,
                totalCount = rawMembers.size,
                query = query,
                inviteInfo = buildInviteInfo(),
            )
        }
    }

    /** Display name: Remarks → Group Nickname → Nickname → Account (old project `getName()`).*/
    private fun displayNameOf(
        member: V2NIMTeamMember,
        user: V2NIMUser?,
        friend: V2NIMFriend?,
    ): String {
        friend?.alias?.takeIf { it.isNotBlank() }?.let { return it }
        member.teamNick?.takeIf { it.isNotBlank() }?.let { return it }
        user?.name?.takeIf { it.isNotBlank() }?.let { return it }
        return member.accountId.orEmpty()
    }

    /**
     * Avatar URL.
     *
     * ⚠️ Only taken from **user profile**: `V2NIMFriend` only accountId /alias/serverExtension/
     * customerExtension four fields, **no avatar** (SDK sources jar verified).
     * It was a wrong assumption to use "friend avatars" to tell the truth.
     */
    private fun avatarOf(user: V2NIMUser?): String =
        user?.avatar?.takeIf { it.isNotBlank() } ?: ""

    /** Complete user information in batches. Only request accounts that have not been taken yet to avoid duplication.*/
    private fun buildInviteInfo(): TeamInviteInfo {
        val team = latestTeam ?: return TeamInviteInfo(teamId, teamType, emptySet(), 0, false)
        val accountIds = rawMembers.mapNotNull { it.accountId }.toSet()
        val self = rawMembers.firstOrNull { it.accountId == NIMClient.getCurrentAccount() }
        val canInviteByRole =
            team.inviteMode == V2NIMTeamInviteMode.V2NIM_TEAM_INVITE_MODE_ALL ||
                self?.memberRole == V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_OWNER ||
                self?.memberRole == V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER
        val remaining = (team.memberLimit - team.memberCount).coerceAtLeast(0)
        return TeamInviteInfo(
            teamId = teamId,
            teamType = teamType,
            excludedAccountIds = accountIds,
            maxSelectCount = remaining,
            canInvite = canInviteByRole && remaining > 0,
        )
    }

    private var latestTeam: V2NIMTeam? = null

    /**
     * Aligned with old project BaseTeamMemberListActivity.updateItemTag + adapter.needShowRemoveTag.
     * Discussion group/no role/group owner targets cannot be removed; OWNER in ordinary groups can remove NORMAL/MANAGER,
     * MANAGER removes NORMAL/MANAGER, NORMAL only removes NORMAL.
     */
    private fun canRemoveMember(member: V2NIMTeamMember): Boolean {
        val team = latestTeam ?: return false
        if (team.teamType == V2NIMTeamType.V2NIM_TEAM_TYPE_INVALID) return false
        if (member.memberRole == V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_OWNER) return false
        val selfRole = rawMembers
            .firstOrNull { it.accountId == NIMClient.getCurrentAccount() }
            ?.memberRole ?: return false
        return when (selfRole) {
            V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_OWNER,
            V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER ->
                member.memberRole == V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL ||
                    member.memberRole == V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER
            V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL ->
                member.memberRole == V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL
            else -> false
        }
    }

    /** Press removeTeamMembers -> kickMember in the old project to return SDK errors for UI prompts.*/
    fun removeMember(accountId: String, onResult: (Result<Unit>) -> Unit) {
        val member = rawMembers.firstOrNull { it.accountId == accountId } ?: return
        if (!canRemoveMember(member)) {
            val error = TeamMemberOperationException(-1, "member removal is not allowed")
            viewModelScope.launch { _effect.send(TeamMemberEffect.OperationFailed(error.code)) }
            onResult(Result.failure(error))
            return
        }
        viewModelScope.launch {
            teamService.kickMember(
                teamId,
                teamType,
                listOf(accountId),
                V2NIMSuccessCallback { onResult(Result.success(Unit)) },
                V2NIMFailureCallback { error ->
                    val failure = TeamMemberOperationException(error?.code ?: -1, error?.desc)
                    viewModelScope.launch {
                        _effect.send(TeamMemberEffect.OperationFailed(failure.code))
                    }
                    onResult(Result.failure(failure))
                },
            )
        }
    }

    private suspend fun ensureUsers(members: List<V2NIMTeamMember>) {
        val missing = members
            .mapNotNull { it.accountId }
            .filter { it.isNotEmpty() && it !in loadedUserAccounts }
        if (missing.isEmpty()) return

        val fetched = fetchUsers(missing)
        if (fetched.isNotEmpty()) {
            users = users + fetched
            loadedUserAccounts += fetched.keys
        }
    }

    private suspend fun fetchUsers(accountIds: List<String>): Map<String, V2NIMUser> =
        suspendCancellableCoroutine { cont ->
            userService.getUserList(
                accountIds,
                object : V2NIMSuccessCallback<List<V2NIMUser>> {
                    override fun onSuccess(data: List<V2NIMUser>?) {
                        if (cont.isActive) {
                            cont.resume(
                                data.orEmpty()
                                    .filter { !it.accountId.isNullOrBlank() }
                                    .associateBy { it.accountId },
                                null,
                            )
                        }
                    }
                },
                object : V2NIMFailureCallback {
                    override fun onFailure(error: V2NIMError?) {
                        // Unavailability of data does not affect the list: the display is reduced to group nickname/account
                        NIMLog.w(TAG, "getUserList failed: ${error?.code} ${error?.desc}")
                        if (cont.isActive) cont.resume(emptyMap(), null)
                    }
                },
            )
        }

    /** Friends list (note source). Only take it once.*/
    private suspend fun ensureFriends() {
        if (friends.isNotEmpty()) return
        friends = fetchFriends()
    }

    private suspend fun fetchFriends(): Map<String, V2NIMFriend> =
        suspendCancellableCoroutine { cont ->
            friendService.getFriendList(
                object : V2NIMSuccessCallback<List<V2NIMFriend>> {
                    override fun onSuccess(data: List<V2NIMFriend>?) {
                        if (cont.isActive) {
                            cont.resume(
                                data.orEmpty()
                                    .filter { !it.accountId.isNullOrBlank() }
                                    .associateBy { it.accountId },
                                null,
                            )
                        }
                    }
                },
                object : V2NIMFailureCallback {
                    override fun onFailure(error: V2NIMError?) {
                        NIMLog.w(TAG, "getFriendList failed: ${error?.code} ${error?.desc}")
                        if (cont.isActive) cont.resume(emptyMap(), null)
                    }
                },
            )
        }

    private companion object {
        const val TAG = "TeamMemberListVM"
    }
}

class TeamMemberOperationException(
    val code: Int,
    message: String?,
) : IllegalStateException(message)
