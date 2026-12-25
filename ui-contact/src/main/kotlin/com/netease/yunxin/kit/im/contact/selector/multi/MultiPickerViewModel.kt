/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector.multi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.netease.yunxin.kit.im.contact.data.ContactEvent
import com.netease.yunxin.kit.im.contact.selector.ConversationTargetResolver

/**
 * ViewModel for multi-tab selector.
 *
 * ## Three Tabs lazy loading
 *
 * Only when you switch to a certain Tab will its data be pulled. Reason: "Session" and "Group" among the three data sources
 * You have to check the library. Full pre-pull will slow down the first frame of opening the elastic layer, and most users will only use one of the tabs.
 *
 * ## Cross-Tab sharing selected
 *
 * `selected` is the **single source of truth** from which all three Tab rows derive their selected state.
 * The old project `ContactSelectorViewModel` is also a single `selectedList`.
 *
 * ## Search terms follow Tab
 *
 * In the old project `onTabSelected`, `setSearchType(...)` will be searched again in the new data source using the same keyword.
 * Keep it consistent here: `query` is shared, and the original word is used to filter the new list when switching tabs.
 */
class MultiPickerViewModel(
    private val config: MultiPickerConfig = MultiPickerConfig(),
    private val dataSource: MultiPickerDataSource = MultiPickerDataSource(),
    /** Reading and writing of recently forwarded; null means not to display the "recently forwarded" area (if the Context cannot be obtained) */
    private val recentForwardStore: RecentForwardStore? = null,
    /** Change the session id into a name and avatar; when null, only the id will be displayed for recent forwarding */
    private val resolver: ConversationTargetResolver? = null,
) : ViewModel() {

    private val _state = MutableStateFlow<MultiPickerState>(MultiPickerState.Loading)
    val state: StateFlow<MultiPickerState> = _state.asStateFlow()

    /**
     * Recently forwarded.
     *
     * Stored separately from the data of the three Tabs: it is not affected by Tab switching and does not participate in query filtering
     * (Recent forwarding in the old project is an independent bar and is not hidden during search).
     */
    private val _recentForwards = MutableStateFlow<List<MultiPickerItem>>(emptyList())
    val recentForwards: StateFlow<List<MultiPickerItem>> = _recentForwards.asStateFlow()

    /** Three tabs of raw data (unfiltered). null means it has not been loaded yet */
    private val items = mutableMapOf<MultiPickerTab, List<MultiPickerItem>>()

    /** Loading Tab to avoid repeated requests */
    private val loadingTabs = mutableSetOf<MultiPickerTab>()

    private var selected: List<MultiPickerItem> = emptyList()
    private var currentTab: MultiPickerTab = MultiPickerTab.CONVERSATION
    private var query: String = ""

    init {
        dataSource.observeChanges()
        viewModelScope.launch {
            dataSource.events.collect {
                if (it is ContactEvent.Changed) {
                    items.remove(MultiPickerTab.FRIEND)
                    items.remove(MultiPickerTab.GROUP)
                    if (currentTab == MultiPickerTab.FRIEND || currentTab == MultiPickerTab.GROUP) {
                        loadTab(currentTab)
                    } else {
                        publish()
                    }
                }
            }
        }
        loadRecentForwards()
        switchTab(MultiPickerTab.CONVERSATION)
    }

    /**
     * Load recent retweets.
     *
     * After reading local records in the old project `SettingRepo.getRecentForward`,
     * Search friends/groups by type to make up names and avatars. The three-level degradation of [resolver] is reused here.
     */
    private fun loadRecentForwards() {
        val store = recentForwardStore ?: return
        viewModelScope.launch {
            val entries = runCatching { store.load() }.getOrDefault(emptyList())
            if (entries.isEmpty()) return@launch
            val ids = entries.mapNotNull { it.conversationId }
            if (ids.isEmpty()) return@launch
            val targets = resolver?.resolve(ids).orEmpty()
            _recentForwards.value = ids.mapIndexed { index, id ->
                val target = targets.getOrNull(index)
                MultiPickerItem(
                    // Recent retweet from conversation, `id` with conversationId
                    id = id,
                    conversationId = id,
                    displayName = target?.displayName ?: id,
                    avatarUrl = target?.avatarUrl.orEmpty(),
                )
            }
        }
    }

    /** Switch tab. Those that have already been loaded are cached directly without repeated requests. */
    fun switchTab(tab: MultiPickerTab) {
        if (currentTab == tab && items[tab] != null) return
        currentTab = tab
        if (items[tab] != null) {
            publish()
            return
        }
        loadTab(tab)
    }

    /** Search term changes. Three tabs are shared. Use the same keyword to filter when switching tabs. */
    fun onQueryChange(text: String) {
        query = text.trim()
        publish()
    }

    /**
     * Click on a row.
     *
     * @return Whether it is rejected (full/excluded), the caller can prompt
     */
    fun toggle(item: MultiPickerItem): Boolean {
        val result = MultiPickerRules.toggle(
            current = selected,
            picked = item,
            config = config,
        )
        if (!result.rejected) {
            selected = result.selected
            publish()
        }
        return result.rejected
    }

    /** Removed from selected items. */
    fun remove(conversationId: String) {
        selected = selected.filterNot { it.conversationId == conversationId }
        publish()
    }

    /**Currently selected quantity. Allows the UI to determine "whether it is full" without having to parse the entire state. */
    fun selectedCount(): Int = selected.size

    /** Return results: conversationId list (in order of selection). */
    fun selectedConversationIds(): List<String> = MultiPickerRules.toConversationIds(selected)

    /**
     * Resets all temporary selection states each time the popup is reopened.
     *
     * Three tabs of data can be reloaded to prevent the last list from still displaying expired data;
     * The selected, search terms and current Tab must be returned to their initial values ​​and cannot be carried into the next forwarding.
     */
    fun resetForNewEntry() {
        selected = emptyList()
        currentTab = MultiPickerTab.CONVERSATION
        query = ""
        items.clear()
        loadingTabs.clear()
        loadRecentForwards()
        loadTab(MultiPickerTab.CONVERSATION)
        publish()
    }

    // ──────────────────────── Internal ────────────────────────

    private fun loadTab(tab: MultiPickerTab) {
        if (tab in loadingTabs) return
        loadingTabs += tab
        publish()

        viewModelScope.launch {
            val result = when (tab) {
                MultiPickerTab.CONVERSATION -> dataSource.loadConversations()
                MultiPickerTab.FRIEND -> dataSource.loadFriends()
                MultiPickerTab.GROUP -> dataSource.loadGroups()
            }
            loadingTabs -= tab
            result
                .onSuccess { list ->
                    items[tab] = list
                    publish()
                }
                .onFailure {
                    // Failure cannot be written to an ordinary empty list, otherwise the next switchback will be regarded as successfully loaded and will not be retried.
                    // Leave null as an "unsuccessfully loaded" flag so that other tabs can still be used.
                    items.remove(tab)
                    publish()
                }
        }
    }

    override fun onCleared() {
        dataSource.release()
        super.onCleared()
    }

    private fun publish() {
        val source = items[currentTab]
        if (source == null) {
            _state.value = MultiPickerState.Content(
                currentTab = currentTab,
                rows = emptyList(),
                selected = selected,
                query = query,
                loadingTabs = loadingTabs.toSet(),
            )
            return
        }
        _state.value = MultiPickerState.Content(
            currentTab = currentTab,
            rows = MultiPickerRules.buildRows(
                items = source,
                selected = selected,
                query = query,
                config = config,
            ),
            selected = selected,
            query = query,
            loadingTabs = loadingTabs.toSet(),
        )
    }
}
