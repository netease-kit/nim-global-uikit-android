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

/** Loads the real friend list once and applies selection/search locally. */
class NIMFriendPickerViewModel(
    private val config: NIMFriendPickerConfig,
    private val dataSource: ContactDataSource = ContactDataSource(),
) : ViewModel() {
    private val _state = MutableStateFlow<NIMFriendPickerState>(NIMFriendPickerState.Loading)
    val state: StateFlow<NIMFriendPickerState> = _state.asStateFlow()

    private var friends: List<ContactItem> = emptyList()
    private var query = ""
    private var loadJob: Job? = null
    var lastConfirmed: List<ContactItem> = emptyList()
        private set

    init {
        dataSource.observeChanges()
        viewModelScope.launch {
            dataSource.events.collect {
                load()
            }
        }
        load()
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.value = NIMFriendPickerState.Loading
            dataSource.loadFriends()
                .onSuccess {
                    friends = it
                    publish(emptyList())
                }
                .onFailure { _state.value = NIMFriendPickerState.Error(it.message) }
        }
    }

    override fun onCleared() {
        loadJob?.cancel()
        dataSource.release()
        super.onCleared()
    }

    fun onQueryChange(value: String) {
        query = value.trim()
        val content = _state.value as? NIMFriendPickerState.Content ?: return
        publish(content.selected)
    }

    fun toggle(item: ContactItem) {
        val content = _state.value as? NIMFriendPickerState.Content ?: return
        val selected = content.selected
        if (item.accountId in config.excludedAccountIds) return
        if (item.accountId in selected.map { it.accountId }) {
            publish(selected.filterNot { it.accountId == item.accountId })
        } else if (selected.size < config.maxSelectCount) {
            publish(selected + item)
        }
    }

    fun remove(accountId: String) {
        val content = _state.value as? NIMFriendPickerState.Content ?: return
        publish(content.selected.filterNot { it.accountId == accountId })
    }

    private fun publish(selected: List<ContactItem>) {
        val pickerConfig = MemberPickerConfig(
            maxSelectCount = config.maxSelectCount,
            excludedAccountIds = config.excludedAccountIds,
        )
        _state.value = NIMFriendPickerState.Content(
            sections = MemberPickerRules.buildSections(friends, query, selected, pickerConfig),
            selected = selected,
            query = query,
            totalFriends = friends.size,
        )
    }
}
