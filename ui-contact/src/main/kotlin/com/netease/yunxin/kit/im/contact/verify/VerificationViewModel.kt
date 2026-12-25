package com.netease.yunxin.kit.im.contact.verify

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.netease.nimlib.sdk.v2.friend.enums.V2NIMFriendAddApplicationStatus
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamJoinActionStatus
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamJoinActionType
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class VerificationViewModel(
    private val dataSource: VerificationDataSource = VerificationDataSource(),
) : ViewModel() {
    private val _friend = MutableStateFlow(VerificationUiState())
    val friend: StateFlow<VerificationUiState> = _friend.asStateFlow()
    private val _team = MutableStateFlow(VerificationUiState())
    val team: StateFlow<VerificationUiState> = _team.asStateFlow()
    private var friendOffset = 0L
    private var teamOffset = 0L
    private var friendJob: Job? = null
    private var teamJob: Job? = null

    init {
        dataSource.observe()
        viewModelScope.launch {
            dataSource.events.collect {
                loadFriends(reset = true, force = true)
                loadTeams(reset = true, force = true)
            }
        }
        loadFriends(reset = true)
        loadTeams(reset = true)
    }

    fun loadFriends(reset: Boolean, force: Boolean = false) {
        if (friendJob?.isActive == true && !force) return
        friendJob?.cancel()
        if (!reset && !_friend.value.hasMore) return
        friendJob = viewModelScope.launch {
            _friend.value = _friend.value.copy(loading = reset, loadingMore = !reset, error = null)
            val offset = if (reset) 0L else friendOffset
            dataSource.loadFriends(offset, PAGE_SIZE).fold(
                onSuccess = { page ->
                    friendOffset = page.offset
                    val grouped = page.items.groupBy { VerificationGrouping.friendKey(it) }
                    val mapped = grouped.values.map { applications ->
                        val representative = VerificationGrouping.representativeFriend(applications)
                        val account = representative.applicantAccountId.orEmpty()
                        val user = dataSource.resolveUser(account)
                        FriendVerificationItem(
                            application = representative,
                            applications = applications,
                            displayName = user?.name?.takeIf { it.isNotBlank() } ?: account,
                            avatarUrl = user?.avatar.orEmpty(),
                            unreadCount = applications.count {
                                it.status == V2NIMFriendAddApplicationStatus.V2NIM_FRIEND_ADD_APPLICATION_STATUS_INIT && !it.isRead
                            },
                            status = representative.status,
                        )
                    }.sortedByDescending { it.timestamp }
                    val rows = if (reset) mapped else mergeFriendRows(_friend.value.items, mapped)
                    _friend.value = _friend.value.copy(
                        loading = false,
                        loadingMore = false,
                        items = rows,
                        hasMore = !page.finished,
                        error = null,
                    )
                },
                onFailure = { error ->
                    _friend.value = _friend.value.copy(
                        loading = false,
                        loadingMore = false,
                        error = error.message,
                    )
                },
            )
        }
    }

    fun loadTeams(reset: Boolean, force: Boolean = false) {
        if (teamJob?.isActive == true && !force) return
        teamJob?.cancel()
        if (!reset && !_team.value.hasMore) return
        teamJob = viewModelScope.launch {
            _team.value = _team.value.copy(loading = reset, loadingMore = !reset, error = null)
            val offset = if (reset) 0L else teamOffset
            dataSource.loadTeams(offset, PAGE_SIZE).fold(
                onSuccess = { page ->
                    teamOffset = page.offset
                    val grouped = page.items.groupBy { VerificationGrouping.teamKey(it) }
                    val mapped = grouped.values.map { actions ->
                        val representative = VerificationGrouping.representativeTeam(actions)
                        val team = dataSource.resolveTeam(representative.teamId.orEmpty(), representative.teamType ?: V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL)
                        val operator = dataSource.resolveUser(representative.operatorAccountId.orEmpty())
                        val readTime = ContactVerificationReadStore.teamReadTime()
                        TeamVerificationItem(
                            action = representative,
                            actions = actions,
                            teamName = team?.name?.takeIf { it.isNotBlank() } ?: representative.teamId.orEmpty(),
                            teamAvatarUrl = team?.avatar.orEmpty(),
                            operatorName = operator?.name?.takeIf { it.isNotBlank() } ?: representative.operatorAccountId.orEmpty(),
                            operatorAvatarUrl = operator?.avatar.orEmpty(),
                            unreadCount = actions.count {
                                it.actionStatus == V2NIMTeamJoinActionStatus.V2NIM_TEAM_JOIN_ACTION_STATUS_INIT &&
                                    it.timestamp > readTime
                            },
                            status = representative.actionStatus ?: V2NIMTeamJoinActionStatus.V2NIM_TEAM_JOIN_ACTION_STATUS_INIT,
                            actionType = representative.actionType ?: V2NIMTeamJoinActionType.V2NIM_TEAM_JOIN_ACTION_TYPE_APPLICATION,
                        )
                    }.sortedByDescending { it.timestamp }
                    val rows = if (reset) mapped else mergeTeamRows(_team.value.items, mapped)
                    _team.value = _team.value.copy(
                        loading = false,
                        loadingMore = false,
                        items = rows,
                        hasMore = !page.finished,
                        error = null,
                    )
                },
                onFailure = { error ->
                    _team.value = _team.value.copy(
                        loading = false,
                        loadingMore = false,
                        error = error.message,
                    )
                },
            )
        }
    }

    fun accept(item: VerificationItem, onChanged: () -> Unit = {}) = mutate(item, true, onChanged)
    fun reject(item: VerificationItem, onChanged: () -> Unit = {}) = mutate(item, false, onChanged)

    private fun mutate(item: VerificationItem, accept: Boolean, onChanged: () -> Unit) {
        if (!item.canOperate) return
        updateSubmitting(item.id, true)
        viewModelScope.launch {
            val result = when (item) {
                is FriendVerificationItem -> if (accept) dataSource.acceptFriend(item.application) else dataSource.rejectFriend(item.application)
                is TeamVerificationItem -> if (accept) dataSource.acceptTeam(item.action) else dataSource.rejectTeam(item.action)
            }
            updateSubmitting(item.id, false)
            if (result.isSuccess) {
                when (item) {
                    is FriendVerificationItem -> updateFriendStatus(item.id, if (accept) V2NIMFriendAddApplicationStatus.V2NIM_FRIEND_ADD_APPLICATION_STATUS_AGREED else V2NIMFriendAddApplicationStatus.V2NIM_FRIEND_ADD_APPLICATION_STATUS_REJECTED)
                    is TeamVerificationItem -> updateTeamStatus(item.id, if (accept) V2NIMTeamJoinActionStatus.V2NIM_TEAM_JOIN_ACTION_STATUS_AGREED else V2NIMTeamJoinActionStatus.V2NIM_TEAM_JOIN_ACTION_STATUS_REJECTED)
                }
                onChanged()
            }
        }
    }

    private fun updateSubmitting(id: String, submitting: Boolean) {
        updateState(_friend) { state -> state.copy(submittingIds = if (submitting) state.submittingIds + id else state.submittingIds - id) }
        updateState(_team) { state -> state.copy(submittingIds = if (submitting) state.submittingIds + id else state.submittingIds - id) }
    }

    private fun updateFriendStatus(id: String, status: V2NIMFriendAddApplicationStatus) {
        updateState(_friend) { state ->
            state.copy(
                items = state.items.map { item ->
                    if (item is FriendVerificationItem && item.id == id) {
                        item.copy(status = status, unreadCount = 0)
                    } else {
                        item
                    }
                },
            )
        }
    }

    private fun updateTeamStatus(id: String, status: V2NIMTeamJoinActionStatus) {
        updateState(_team) { state ->
            state.copy(
                items = state.items.map { item ->
                    if (item is TeamVerificationItem && item.id == id) {
                        item.copy(status = status, unreadCount = 0)
                    } else {
                        item
                    }
                },
            )
        }
    }

    fun clearFriends(onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            if (dataSource.clearFriends().isSuccess) {
                _friend.value = VerificationUiState()
                onSuccess()
            }
        }
    }

    fun clearTeams(onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            if (dataSource.clearTeams().isSuccess) {
                _team.value = VerificationUiState()
                onSuccess()
            }
        }
    }

    fun markFriendRead(onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            if (dataSource.markFriendsRead().isSuccess) {
                _friend.value = _friend.value.copy(
                    items = _friend.value.items.map { it.copyUnreadCount(0) },
                )
                loadFriends(reset = true, force = true)
                onSuccess()
            }
        }
    }

    fun markTeamRead(onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            if (dataSource.markTeamsRead().isSuccess) {
                ContactVerificationReadStore.markTeamsRead()
                _team.value = _team.value.copy(
                    items = _team.value.items.map { it.copyUnreadCount(0) },
                )
                loadTeams(reset = true, force = true)
                onSuccess()
            }
        }
    }

    private fun VerificationItem.copyUnreadCount(count: Int): VerificationItem = when (this) {
        is FriendVerificationItem -> copy(unreadCount = count)
        is TeamVerificationItem -> copy(unreadCount = count)
    }

    private fun mergeFriendRows(
        existing: List<VerificationItem>,
        incoming: List<FriendVerificationItem>,
    ): List<VerificationItem> {
        val incomingByKey = incoming.associateBy { VerificationGrouping.friendKey(it.application) }
        val merged = existing.map { old ->
            if (old !is FriendVerificationItem) return@map old
            incomingByKey[VerificationGrouping.friendKey(old.application)] ?: old
        }.toMutableList()
        val existingKeys = existing.filterIsInstance<FriendVerificationItem>()
            .map { VerificationGrouping.friendKey(it.application) }.toSet()
        merged += incoming.filterNot { VerificationGrouping.friendKey(it.application) in existingKeys }
        return merged.sortedByDescending { it.timestamp }
    }

    private fun mergeTeamRows(
        existing: List<VerificationItem>,
        incoming: List<TeamVerificationItem>,
    ): List<VerificationItem> {
        val incomingByKey = incoming.associateBy { VerificationGrouping.teamKey(it.action) }
        val merged = existing.map { old ->
            if (old !is TeamVerificationItem) return@map old
            incomingByKey[VerificationGrouping.teamKey(old.action)] ?: old
        }.toMutableList()
        val existingKeys = existing.filterIsInstance<TeamVerificationItem>()
            .map { VerificationGrouping.teamKey(it.action) }.toSet()
        merged += incoming.filterNot { VerificationGrouping.teamKey(it.action) in existingKeys }
        return merged.sortedByDescending { it.timestamp }
    }

    private fun updateState(flow: MutableStateFlow<VerificationUiState>, transform: (VerificationUiState) -> VerificationUiState) {
        flow.value = transform(flow.value)
    }

    override fun onCleared() {
        dataSource.release()
        super.onCleared()
    }

    companion object {
        const val PAGE_SIZE = 100
        fun factory(dataSource: VerificationDataSource = VerificationDataSource()): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T = VerificationViewModel(dataSource) as T
        }
    }
}
