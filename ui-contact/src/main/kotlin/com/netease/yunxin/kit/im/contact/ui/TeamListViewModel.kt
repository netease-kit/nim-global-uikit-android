/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.netease.yunxin.kit.im.contact.data.ContactException
import com.netease.yunxin.kit.im.contact.data.TeamListDataSource
import com.netease.yunxin.kit.im.contact.model.TeamItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/*My group page status*/
sealed interface TeamListState {
    data object Loading : TeamListState

    data class Content(val teams: List<TeamItem>) : TeamListState

    data object Empty : TeamListState

    data class Error(val code: Int, val message: String?) : TeamListState
}

/**
 * My group page ViewModel.
 *
 * ## About real-time refresh
 *
 * The old project `TeamListViewModel` registered `V2NIMTeamListener` to listen for group creation/dissolution/joining/exiting.
 * **No registration in this round**: Enter the page and pull once + exit and re-enter, it will pull again.
 * The probability of "I joined/exited the group while stopping on this page" is very low.
 *
 * When the group setting module (P6) is launched, the queue list and the group setting page need to share status,
 * Then unify TeamStore in chatcore to avoid registering a monitor in two places.
 */
class TeamListViewModel(
    private val dataSource: TeamListDataSource = TeamListDataSource(),
) : ViewModel() {

    private val _state = MutableStateFlow<TeamListState>(TeamListState.Loading)
    val state: StateFlow<TeamListState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            dataSource.loadJoinedTeams().fold(
                onSuccess = { teams ->
                    _state.value = if (teams.isEmpty()) {
                        TeamListState.Empty
                    } else {
                        TeamListState.Content(teams)
                    }
                },
                onFailure = { e ->
                    val code = (e as? ContactException)?.code ?: -1
                    _state.value = TeamListState.Error(code, e.message)
                },
            )
        }
    }
}
