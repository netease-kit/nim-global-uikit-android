/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Search a group/user's ViewModel by id.
 *
 * ## Search trigger (user 2026-12-09 decision)
 *
 * **Only check when the user presses the "Search" key on the keyboard** ([search]), input changes only update the input box text
 * ([onInputChange]), no request is sent.
 *
 * Reason: This is an accurate query by id - searching while typing will cause a request to be sent for each half id.
 * It is wasteful and can easily cause the final result to be overwritten by previous requests.
 *
 * ## State machine
 *
 * ```
 * Idle ──Search──> Searching ──Hit──> Found
 *                    │────Missed──> Empty
 *                    └────Failed────> Failed
 * ```
 *
 * When the input box is cleared, it returns to Idle (not Empty) - the user has not searched yet and should not see "Not Found".
 */
class IdSearchViewModel(
    private val kind: IdSearchKind,
    private val dataSource: IdSearchDataSource = IdSearchDataSource(),
) : ViewModel() {

    private val _state = MutableStateFlow<IdSearchState>(IdSearchState.Idle)
    val state: StateFlow<IdSearchState> = _state.asStateFlow()

    /** Input box text. Separate from [state]: clearing the input should not have side effects other than immediately resetting the state machine. */
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private var searchJob: Job? = null
    private var addFriendJob: Job? = null

    /** Input changes: only remember the text, do not check. */
    fun onInputChange(text: String) {
        _query.value = text
        if (text.isBlank()) {
            // Clear → Return to the initial state, don’t let users stare at “Not Found”
            searchJob?.cancel()
            _state.value = IdSearchState.Idle
        }
    }

    /**
     * The user pressed the "Search" key on the keyboard.
     *
     * Empty input is not checked (to avoid meaningless requests + "not found" misleading).
     */
    fun search() {
        val keyword = _query.value.trim()
        if (!IdSearchRules.shouldSearch(keyword)) {
            _state.value = IdSearchState.Idle
            return
        }

        // Connect-dot search key: Cancel the last time to prevent old results from overwriting new results.
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _state.value = IdSearchState.Searching
            val result = when (kind) {
                IdSearchKind.GROUP -> dataSource.findGroup(keyword)
                IdSearchKind.USER -> dataSource.findUser(keyword)
            }
            _state.value = IdSearchRules.stateOf(result)
        }
    }

    /**
     * Add Friend button on the right side of the user search result row: directly send a friend request, and the result will be called back to the UI as a Toast through [onDone].
     *
     * Only available on the user search page; repeated clicks are ignored while the request is in progress to avoid sending multiple applications in a row.
     */
    fun addFriend(accountId: String, onDone: (Boolean) -> Unit) {
        if (kind != IdSearchKind.USER || addFriendJob?.isActive == true) return
        addFriendJob = viewModelScope.launch {
            onDone(dataSource.addFriend(accountId))
        }
    }
}
