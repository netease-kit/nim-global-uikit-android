package com.netease.yunxin.kit.im.chat.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.netease.yunxin.kit.chatcore.message.MessageSearchType

class MessageSearchViewModelFactory(
    private val conversationId: String,
    private val initialType: MessageSearchType,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        MessageSearchViewModel(conversationId, initialType) as T
}
