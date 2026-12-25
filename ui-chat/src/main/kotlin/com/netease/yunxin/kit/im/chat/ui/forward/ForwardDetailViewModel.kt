/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.forward

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.netease.yunxin.kit.chatcore.i18n.LocaleController
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.chatcore.message.MessageGrouper
import com.netease.yunxin.kit.chatcore.message.MessageTimeFormatter
import com.netease.yunxin.kit.im.chat.ui.common.NIMMessageTimeDisplay
import com.netease.yunxin.kit.chatcore.message.MultiForwardService
import com.netease.yunxin.kit.chatcore.message.NIMessage
import com.netease.yunxin.kit.chatcore.sdk.NIMUserService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Merge forwarding details page ViewModel。
 *
 * Align old projects `ChatForwardMsgViewModel.downloadFile`：
 * - Download chat history file（Local cache takes precedence）
 * - md5 Verify（`attachment.md5` vs File md5）
 * - Deserialization + Sort by time
 *
 * Differences from old projects（New engineering design）：Message rendering reuse `MessageList(forwardDetail=true)`。
 *
 * @param url Chat history file address（Accessories url）
 * @param md5 Accessories md5
 * @param sessionId source session id
 * @param sessionName Source session name（Details page title）
 * @param messageClientId Source information clientId（Cache file name）
 */
class ForwardDetailViewModel(
    application: Application,
    private val url: String,
    private val md5: String,
    private val sessionId: String,
    private val sessionName: String,
    private val messageClientId: String,
) : AndroidViewModel(application) {

    private val service = MultiForwardService()

    private val _state = MutableStateFlow<ForwardDetailState>(ForwardDetailState.Loading())
    val state: StateFlow<ForwardDetailState> = _state.asStateFlow()

    private val _messages = MutableStateFlow<List<NIMessage>>(emptyList())

    /** Details page message list（for opening pictures/video/File、Use nested merge forwarding）*/
    val messages: StateFlow<List<NIMessage>> = _messages.asStateFlow()

    init {
        load()
    }

    /** Manually retry（error page button）*/
    fun retry() {
        if (_state.value is ForwardDetailState.Loading) return
        _state.value = ForwardDetailState.Loading()
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val selfId = NIMUserService.currentAccountId().orEmpty()
            val detail = service.loadDetail(
                url = url,
                md5 = md5,
                messageClientId = messageClientId,
                sessionId = sessionId,
                sessionName = sessionName,
                selfAccountId = selfId,
                onProgress = { progress ->
                    _state.value = ForwardDetailState.Loading(progress)
                },
            )
            if (detail == null) {
                NIMLog.w(TAG, "load failed sessionId=$sessionId")
                _state.value = ForwardDetailState.Error
                return@launch
            }
            _messages.value = detail.messages
            val items = MessageGrouper.group(
                messages = detail.messages,
                now = System.currentTimeMillis(),
                locale = LocaleController.currentLocale(),
                patterns = timePatterns(),
                forwardDetail = true,
            )
            _state.value = ForwardDetailState.Loaded(items)
        }
    }

    private fun timePatterns(): MessageTimeFormatter.Patterns =
        NIMMessageTimeDisplay.patterns(getApplication())

    private companion object {
        const val TAG = "ForwardDetailViewModel"
    }
}
