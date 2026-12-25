/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.ui

import com.netease.yunxin.kit.im.contact.data.TeamSearchHit
import com.netease.yunxin.kit.im.contact.data.TeamListDataSource
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.netease.yunxin.kit.im.contact.data.ContactSearchDataSource
import com.netease.yunxin.kit.im.contact.data.SearchHistoryStore
import com.netease.yunxin.kit.im.contact.data.SearchResult
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * globalsearchstate。
 *
 * Use sealed instead of the three fields "isSearching + isEmpty + history":
 * These three interface forms are **mutually exclusive**. Use sealed to prevent illegal combinations from type.
 */
sealed interface SearchUiState {
    /*Keywords are empty: display recent searches (or prompt "No search records yet")*/
    data class Idle(val history: List<String> = emptyList()) : SearchUiState

    /*Searching (brief transition when first typing)*/
    data object Searching : SearchUiState

    /*There are results*/
    data class Results(val result: SearchResult) : SearchUiState

    /** */
    data object Empty : SearchUiState
}

/**
 * globalsearch ViewModel。
 *
 * ## Input anti-shake
 *
 * Searching every time you type a word will cause the results to jump frequently (especially the input method association will be triggered continuously).
 * Here we do 250ms anti-shake: the user stops to actually filter.
 *
 * The local filtering itself is fast (milliseconds), but the reorganization of the result list is not cheap,
 * Anti-shake is mainly to reduce meaningless list refresh.
 */
@OptIn(FlowPreview::class)
class ContactSearchViewModel(app: Application) : AndroidViewModel(app) {

    companion object {
        const val DEBOUNCE_MS = 250L

        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ContactSearchViewModel(application) as T
                }
            }
    }

    private val dataSource = ContactSearchDataSource()
    private val historyStore = SearchHistoryStore(app)

    /*Used to check the validity of the group (only filter the search data source, do not touch the network)*/
    private val teamDataSource = TeamListDataSource()

    /*Input box content (two-way binding)*/
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _state = MutableStateFlow<SearchUiState>(SearchUiState.Idle())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    init {
        // After entering the page, read out the history first, and the user can immediately see the "recent searches"; the input and results only belong to this page.
        _state.value = SearchUiState.Idle(historyStore.load())

        // Pre-load all friends/groups, so the results can be obtained from the first word
        viewModelScope.launch { dataSource.preload() }
        viewModelScope.launch {
            dataSource.events.collectLatest {
                dataSource.invalidateFriends()
                dataSource.invalidateTeams()
                if (_query.value.isNotBlank()) runSearch(_query.value)
            }
        }

        // Anti-shake search
        viewModelScope.launch {
            _query
                .debounce(DEBOUNCE_MS)
                .distinctUntilChanged()
                .collect { keyword -> runSearch(keyword) }
        }
    }

    override fun onCleared() {
        dataSource.release()
        super.onCleared()
    }

    /** */
    fun onQueryChange(value: String) {
        _query.value = value
        // When clearing the input, you must return to Idle **immediately** and cannot wait for anti-shake.
        // Otherwise, after the user deletes all the text, the old results will stay for 250ms.
        if (value.isBlank()) {
            _state.value = SearchUiState.Idle(historyStore.load())
        }
    }

    /**
 * Submit a search (Search key on your keyboard, or click on a history entry).
     *
 * Only **commits** are written to history. Every frame during the input process is not counted as "searched"——
 * Otherwise, history will be full of semi-finished products such as "a", "ab" and "abc".
     */
    fun submit(keyword: String = _query.value) {
        val k = keyword.trim()
        if (k.isEmpty()) return

        _query.value = k
        historyStore.record(k)
        viewModelScope.launch { runSearch(k) }
    }

    /*Click history: backfill the input box and search directly*/
    fun onHistoryClick(keyword: String) {
        submit(keyword)
    }

    /*Delete a single history*/
    fun removeHistory(keyword: String) {
        historyStore.remove(keyword)
        refreshHistory()
    }

    /** */
    fun clearHistory() {
        historyStore.clear()
        refreshHistory()
    }

    private fun refreshHistory() {
        val current = _state.value
        // Only update history in Idle state: changing history during search should not erase the results
        if (current is SearchUiState.Idle) {
            _state.value = SearchUiState.Idle(historyStore.load())
        }
    }

    private suspend fun runSearch(keyword: String) {
        val k = keyword.trim()
        if (k.isEmpty()) {
            _state.value = SearchUiState.Idle(historyStore.load())
            return
        }

        _state.value = SearchUiState.Searching
        val result = dataSource.search(k)
        _state.value = if (result.isEmpty) {
            SearchUiState.Empty
        } else {
            SearchUiState.Results(result)
        }
    }

    /**
 * The group has expired (the verification failed when clicking on the group in the search results).
     *
 * Use a one-time event instead of stuffing [state]:
 * The pop-up window "flashes and disappears", and being mixed into the list state will cause it to be triggered repeatedly during reorganization.
     */
    private val _invalidTeam = MutableStateFlow<TeamSearchHit?>(null)
    val invalidTeam: StateFlow<TeamSearchHit?> = _invalidTeam.asStateFlow()

    /*Verifying the group (preventing connecting points)*/
    private val _verifyingTeam = MutableStateFlow(false)
    val verifyingTeam: StateFlow<Boolean> = _verifyingTeam.asStateFlow()

    /**
 * Click on the group in the search results: first check whether the group is still valid, and then decide whether to jump or prompt.
     *
 * Align old project `BaseSearchActivity`:
 * The local search results may be expired cache (I was removed from the group/the group has been disbanded),
 * Jumping directly will lead to a session that cannot be opened.
     *
 * @param hit The group that was clicked
 * @param onOpen Jump action after verification passes
     */
    fun onTeamClick(hit: TeamSearchHit, onOpen: () -> Unit) {
        if (_verifyingTeam.value) return
        _verifyingTeam.value = true
        viewModelScope.launch {
            val valid = teamDataSource.isTeamValid(hit.item.teamId)
            _verifyingTeam.value = false
            if (valid) {
                onOpen()
            } else {
                _invalidTeam.value = hit
            }
        }
    }

    /*After the user confirms the "Group has expired" prompt, remove this item from the results.*/
    fun dismissInvalidTeam() {
        val invalid = _invalidTeam.value ?: return
        _invalidTeam.value = null

        val current = _state.value as? SearchUiState.Results ?: return
        val remaining = current.result.teams.filterNot { it.item.teamId == invalid.item.teamId }
        _state.value = if (remaining.isEmpty() && current.result.friends.isEmpty()) {
            SearchUiState.Empty
        } else {
            SearchUiState.Results(current.result.copy(teams = remaining))
        }
    }

}
