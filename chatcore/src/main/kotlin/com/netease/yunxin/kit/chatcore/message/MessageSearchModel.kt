package com.netease.yunxin.kit.chatcore.message

enum class MessageSearchType {
    TEXT,
    FILE,
    MEDIA,
}

data class MessageSearchQuery(
    val conversationId: String,
    val type: MessageSearchType,
    val keyword: String = "",
    val pageToken: String? = null,
    val limit: Int = 50,
)

data class MessageSearchPage(
    val messages: List<NIMessage>,
    val nextPageToken: String?,
) {
    val hasMore: Boolean get() = !nextPageToken.isNullOrBlank()
}
