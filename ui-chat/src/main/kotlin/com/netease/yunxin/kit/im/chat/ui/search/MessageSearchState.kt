package com.netease.yunxin.kit.im.chat.ui.search

import com.netease.yunxin.kit.chatcore.message.MessageSearchType
import com.netease.yunxin.kit.chatcore.message.NIMessage

enum class MessageSearchStatus { IDLE, LOADING, CONTENT, EMPTY, ERROR }

data class MessageSearchTabState(
    val items: List<NIMessage> = emptyList(),
    val nextPageToken: String? = null,
    val status: MessageSearchStatus = MessageSearchStatus.IDLE,
    val error: String = "",
    /** The keyword represented by this result set; null means it has never been searched. */
    val searchedQuery: String? = null,
)

data class MessageSearchState(
    val query: String = "",
    val selectedType: MessageSearchType,
    val text: MessageSearchTabState = MessageSearchTabState(),
    val file: MessageSearchTabState = MessageSearchTabState(),
    val media: MessageSearchTabState = MessageSearchTabState(),
) {
    fun tab(type: MessageSearchType): MessageSearchTabState = when (type) {
        MessageSearchType.TEXT -> text
        MessageSearchType.FILE -> file
        MessageSearchType.MEDIA -> media
    }
}
