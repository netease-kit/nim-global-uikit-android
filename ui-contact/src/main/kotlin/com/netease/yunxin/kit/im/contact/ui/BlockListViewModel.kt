/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.netease.yunxin.kit.im.contact.data.BlockListDataSource
import com.netease.yunxin.kit.im.contact.data.ContactException
import com.netease.yunxin.kit.im.contact.model.BlockItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/*Blacklist page status*/
sealed interface BlockListState {
    data object Loading : BlockListState

    data class Content(val items: List<BlockItem>) : BlockListState

    data object Empty : BlockListState

    data class Error(val code: Int, val message: String?) : BlockListState
}

/**
 * Blacklist page ViewModel.
 *
 * ## Why re-list the list after unblocking it?
 *
 * Blacklists usually only have a few dozen entries. It seems faster to delete that item locally, but it will conflict with the SDK status.
 * Risk of forking (for example, the SDK was not deleted successfully). Select "Repull after success" here.
 * The cost is small and the condition is certain.
 */
class BlockListViewModel(
    private val dataSource: BlockListDataSource = BlockListDataSource(),
) : ViewModel() {

    private val _state = MutableStateFlow<BlockListState>(BlockListState.Loading)
    val state: StateFlow<BlockListState> = _state.asStateFlow()

    /*One-time prompt for unblocking (displayed to the user when failed)*/
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            dataSource.loadBlocked().fold(
                onSuccess = { items ->
                    _state.value = if (items.isEmpty()) {
                        BlockListState.Empty
                    } else {
                        BlockListState.Content(items)
                    }
                },
                onFailure = { e ->
                    val code = (e as? ContactException)?.code ?: -1
                    _state.value = BlockListState.Error(code, e.message)
                },
            )
        }
    }

    /**
 * Unblock.
     *
 * Repulse the list after success; leave it as is and throw a prompt if it fails.
 * **No optimistic updates** - avoid "it is gone on the interface but still in the blacklist".
     */
    fun unblock(accountId: String) {
        viewModelScope.launch {
            dataSource.unblock(accountId)
                .onSuccess { load() }
                .onFailure { e ->
                    val code = (e as? ContactException)?.code ?: -1
                    _message.value = "unblock failed: $code"
                }
        }
    }

    /*Add to the blacklist in batches; execute in account order, and re-read the SDK blacklist after all is completed.*/
    fun block(accountIds: List<String>) {
        if (accountIds.isEmpty()) return
        viewModelScope.launch {
            var failed = 0
            accountIds.forEach { accountId ->
                if (dataSource.block(accountId).isFailure) failed++
            }
            load()
            if (failed > 0) _message.value = "block failed: $failed"
        }
    }

    /*The prompt has been displayed. Clear it to avoid repeated bombing.*/
    fun clearMessage() {
        _message.value = null
    }
}
