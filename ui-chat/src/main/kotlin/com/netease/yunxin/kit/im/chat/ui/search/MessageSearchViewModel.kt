package com.netease.yunxin.kit.im.chat.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.netease.yunxin.kit.chatcore.message.MessageSearchQuery
import com.netease.yunxin.kit.chatcore.message.MessageSearchService
import com.netease.yunxin.kit.chatcore.message.MessageSearchType
import com.netease.yunxin.kit.chatcore.message.NIMessage
import com.netease.yunxin.kit.chatcore.message.MessageEvent
import com.netease.yunxin.kit.chatcore.message.MessageEventBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MessageSearchViewModel(
    private val conversationId: String,
    initialType: MessageSearchType,
    private val service: MessageSearchService = MessageSearchService(),
) : ViewModel() {
    private val _state = MutableStateFlow(MessageSearchState(selectedType = initialType))
    val state: StateFlow<MessageSearchState> = _state.asStateFlow()
    private val generations = MessageSearchType.entries.associateWith { 0L }.toMutableMap()

    init {
        if (initialType != MessageSearchType.TEXT) {
            search(initialType, reset = true, allowBlankQuery = true)
        }
        viewModelScope.launch {
            MessageEventBridge.events.collect { event ->
                when (event) {
                    is MessageEvent.Revoked -> removeMessages(event.conversationId, listOf(event.clientId))
                    is MessageEvent.Deleted -> removeMessages(event.conversationId, event.clientIds)
                    else -> Unit
                }
            }
        }
    }

    fun selectType(type: MessageSearchType) {
        _state.update { it.copy(selectedType = type) }
        // A tab is valid only for the current keyword. Search lazily on first switch,
        // or again when the user changed the keyword after the previous search.
        val query = _state.value.query.trim()
        val tab = _state.value.tab(type)
        val shouldLoadDefault = type != MessageSearchType.TEXT && tab.searchedQuery == null
        val shouldRefreshForQuery = query.isNotBlank() && tab.searchedQuery != query
        if (shouldLoadDefault || shouldRefreshForQuery) {
            search(
                type = type,
                reset = true,
                query = query,
                allowBlankQuery = type != MessageSearchType.TEXT,
            )
        }
    }

    fun submit(keyword: String) {
        val normalized = keyword.trim()
        _state.update { it.copy(query = keyword) }
        // One explicit search refreshes all three tabs so switching tabs never shows
        // results belonging to a different keyword.
        MessageSearchType.entries.forEach { type ->
            search(
                type = type,
                reset = true,
                query = normalized,
                // When empty keywords are submitted: the text Tab displays empty placeholders, and files and media return to the default list.
                allowBlankQuery = normalized.isBlank() && type != MessageSearchType.TEXT,
            )
        }
    }

    /**
     * Clear search box: clear keywords and three-tab results.
     *
     * Take the empty keyword path of [submit]: Text is reset to an empty placeholder, and File/Media re-pulls the default list.
     */
    fun clearQuery() {
        submit("")
    }

    fun loadMore() {
        val type = _state.value.selectedType
        val tab = _state.value.tab(type)
        if (tab.status == MessageSearchStatus.LOADING || tab.nextPageToken.isNullOrBlank()) return
        search(type, reset = false, query = _state.value.query.trim())
    }

    fun retry() = search(
        type = _state.value.selectedType,
        reset = true,
        query = _state.value.query.trim(),
        allowBlankQuery = _state.value.selectedType != MessageSearchType.TEXT,
    )

    private fun search(
        type: MessageSearchType,
        reset: Boolean,
        query: String = _state.value.query.trim(),
        allowBlankQuery: Boolean = false,
    ) {
        if (query.isBlank() && !allowBlankQuery) {
            // When clearing keywords, you must also advance the generation and invalidate old keyword requests that are still in progress.
            // Otherwise, the newly cleared Tab will be overwritten again after the old results are returned.
            if (reset) generations[type] = (generations[type] ?: 0L) + 1
            updateTab(type) { MessageSearchTabState() }
            return
        }
        val generation = if (reset) {
            val next = (generations[type] ?: 0L) + 1
            generations[type] = next
            next
        } else generations[type] ?: 0L
        val token = if (reset) null else _state.value.tab(type).nextPageToken
        updateTab(type) { old -> old.copy(status = MessageSearchStatus.LOADING, error = if (reset) "" else old.error, nextPageToken = if (reset) null else old.nextPageToken) }
        viewModelScope.launch {
            val result = service.search(MessageSearchQuery(conversationId, type, query, token))
            if (generations[type] != generation) return@launch
            result.fold(
                onSuccess = { page ->
                    val old = if (reset) emptyList() else _state.value.tab(type).items
                    val items = old + page.messages
                    updateTab(type) {
                        MessageSearchTabState(
                            items = items,
                            nextPageToken = page.nextPageToken,
                            status = if (items.isEmpty()) MessageSearchStatus.EMPTY else MessageSearchStatus.CONTENT,
                            searchedQuery = query,
                        )
                    }
                },
                onFailure = { error -> updateTab(type) { it.copy(status = MessageSearchStatus.ERROR, error = error.message.orEmpty()) } },
            )
        }
    }

    private fun removeMessages(conversationId: String, clientIds: List<String>) {
        if (conversationId != this.conversationId || clientIds.isEmpty()) return
        val ids = clientIds.toSet()
        MessageSearchType.entries.forEach { type ->
            updateTab(type) { tab ->
                val remaining = tab.items.filterNot { it.messageClientId in ids }
                if (remaining.size == tab.items.size) tab
                else tab.copy(
                    items = remaining,
                    status = if (remaining.isEmpty()) MessageSearchStatus.EMPTY else MessageSearchStatus.CONTENT,
                )
            }
        }
    }

    private fun updateTab(type: MessageSearchType, transform: (MessageSearchTabState) -> MessageSearchTabState) {
        _state.update { state ->
            when (type) {
                MessageSearchType.TEXT -> state.copy(text = transform(state.text))
                MessageSearchType.FILE -> state.copy(file = transform(state.file))
                MessageSearchType.MEDIA -> state.copy(media = transform(state.media))
            }
        }
    }
}
