/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.netease.yunxin.kit.im.contact.data.ContactDataSource
import com.netease.yunxin.kit.im.contact.model.ContactItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel for the people picker.
 *
 * ## The only source of truth
 *
 * The selected collection [MemberPickerState.Content.selected] is the **only** source of state,
 * The check mark of the line is derived from it (counted in [MemberPickerRules.buildSections]).
 *
 * The old project has dual sources: the `RadioButton.isChecked()` and `selectedFriends` collections of list items
 * They are maintained separately. When the limit is exceeded and rolled back, the two places must be manually synchronized.
 * (`BaseContactSelectorActivity.java:101-102`), it is easy to "check it but the collection remains unchanged".
 *
 * ## Selected order
 *
 * Use `List` instead of `Set`: the top bar and selected list should be displayed in the order selected by the user,
 * Alphabetical order will prevent users from finding "the person I just clicked on."
 *
 * @param config selection rules
 * @param dataSource friend data source (default real implementation, single test can be injected)
 */
class MemberPickerViewModel(
    private val config: MemberPickerConfig,
    private val dataSource: ContactDataSource = ContactDataSource(),
) : ViewModel() {

    private val _state = MutableStateFlow<MemberPickerState>(MemberPickerState.Loading)
    val state: StateFlow<MemberPickerState> = _state.asStateFlow()

    /** Full amount of friends (loaded once, search is filtered locally) */
    private var friends: List<ContactItem> = emptyList()

    private var currentQuery: String = ""
    private var loadJob: Job? = null

    init {
        dataSource.observeChanges()
        viewModelScope.launch {
            dataSource.events.collect {
                load()
            }
        }
        load()
    }

    /** Clear the last selection and search every time you reopen the selector, and reload the initial state. */
    fun resetForNewEntry() {
        currentQuery = ""
        load()
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.value = MemberPickerState.Loading
            val result = dataSource.loadFriends()
            result
                .onSuccess { list ->
                    friends = list
                    publish(selected = emptyList())
                }
                .onFailure {
                    _state.value = MemberPickerState.Error(it.message)
                }
        }
    }

    override fun onCleared() {
        loadJob?.cancel()
        dataSource.release()
        super.onCleared()
    }

    /**
     * Search term changes.
     *
     * Local filtering, no request to the server - the friend list is already in [friends].
     */
    fun onQueryChange(query: String) {
        currentQuery = query.trim()
        val content = _state.value as? MemberPickerState.Content ?: return
        publish(selected = content.selected)
    }

    /**
     * Click on a row.
     *
     * @return Whether it was rejected (full/disabled). The caller can prompt accordingly.
     */
    fun toggle(item: ContactItem): Boolean {
        val content = _state.value as? MemberPickerState.Content ?: return false
        val reason = MemberPickerRules.disabledReasonOf(
            accountId = item.accountId,
            selectedCount = content.selected.size,
            config = config,
        )
        val result = MemberPickerRules.toggle(
            current = content.selected,
            picked = item,
            config = config,
            pickerEnabled = reason == null,
        )
        publish(selected = result.selected)
        return result.rejected
    }

    /**
     * Remove from "Selected List".
     *
     * The difference with [toggle]: the row here must be selected, so there is no need to disable/limit it.
     */
    fun remove(accountId: String) {
        val content = _state.value as? MemberPickerState.Content ?: return
        publish(selected = content.selected.filterNot { it.accountId == accountId })
    }

    /** Currently selected (for "Complete" postback). */
    fun selected(): List<ContactItem> =
        (_state.value as? MemberPickerState.Content)?.selected.orEmpty()

    private fun publish(selected: List<ContactItem>) {
        val sections = MemberPickerRules.buildSections(
            friends = friends,
            query = currentQuery,
            selected = selected,
            config = config,
        )
        _state.value = MemberPickerState.Content(
            sections = sections,
            selected = selected,
            query = currentQuery,
            totalFriends = friends.size,
        )
    }
}
