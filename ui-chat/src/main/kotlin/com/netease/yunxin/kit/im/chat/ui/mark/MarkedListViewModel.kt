/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.mark

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.netease.yunxin.kit.chatcore.audio.AudioPlayer
import com.netease.yunxin.kit.chatcore.message.ConversationType
import com.netease.yunxin.kit.chatcore.message.ConversationTypeResolver
import com.netease.yunxin.kit.chatcore.message.MessageEvent
import com.netease.yunxin.kit.chatcore.message.MessageEventBridge
import com.netease.yunxin.kit.chatcore.message.MarkedKind
import com.netease.yunxin.kit.chatcore.message.MarkedMessageService
import com.netease.yunxin.kit.chatcore.message.SenderResolver
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Mark message list page.
 *
 * ## Four-layer alignment old project `ChatPinViewModel`
 *
 * | Layer | Old Project | This Category |
 * | --- | --- | --- |
 * | ① Data acquisition | `getPinnedMessageList()` | `MarkedMessageService.loadMarkedMessages()` |
 * | ② Data refresh | Pull directly from `Activity.initData()`, no cache | [load] Each real request |
 * | ③ Event response | `onMessagePinNotification` / `onMessageDeletedNotifications` / `onMessageRevokeNotifications` / `loginListener` | [observeEvents] |
 * | ④ UI refresh | `LiveData.setValue` | `StateFlow` driver reorganization |
 *
 * ## ⚠️ Why "re-pull every time it comes in" does not need to be cached
 *
 * User 2026-12-11:
 * > "The Mark page will be re-pulled every time it is entered. Do not use cache to make the data changed and you will not be able to see it."
 * > Do not use caching for all such pages related to messages in the future. "
 *
 * Reason: Mark status will change on **other terminal** (another device unmarks),
 * It will also change elsewhere in **this terminal** (long press on the chat page to cancel the mark).
 * As long as the cache is hit once, the user will see "it is still there after cancellation" and "the one just marked does not appear".
 *
 * So this class ** does not hold cross-instance cache**, `init` initiates a real request every time.
 *
 * ## Event monitoring does not require paired remove
 *
 * `MessageEventBridge.events` is the global `SharedFlow`,
 * `collect` follows `viewModelScope` and is automatically canceled.
 * Different from the old project `addMessageListener` / `removeMessageListener` in form but equivalent in semantics.
 */
class MarkedListViewModel(
    private val conversationId: String,
    private val markedService: MarkedMessageService = MarkedMessageService(),
) : ViewModel() {

    private val _state = MutableStateFlow<MarkedUiState>(MarkedUiState.Loading)
    val state: StateFlow<MarkedUiState> = _state.asStateFlow()

    /** Mark page voice player; uses the same set of single playback and repeated click stop semantics as the chat page.*/
    private val audioPlayer = AudioPlayer.shared
    val playingAudioKey: StateFlow<String?> = audioPlayer.playingId
    val audioProgressMs: StateFlow<Long> = audioPlayer.playbackProgressMs

    /** Loading tasks in progress. When a new one comes in, cancel the previous one to prevent the old results from overwriting the new results.*/
    private var loadJob: Job? = null

    /** Delayed tasks for event merging*/
    private var refreshJob: Job? = null

    init {
        load()
        observeEvents()
    }

    /**
     * Reload.
     *
     * Every time it is a **real request** (`getPinnedMessageList` goes to the server), and the cache is not read.
     *
     * ## Loading is only displayed for the first time
     *
     * If it is purely silent when repulsing after receiving the event, the user will not see any feedback;
     * But if Loading flashes every time, the user will see the list become empty and then change back just after marking, which looks more like an error.
     * Compromise: **Display for the first time** (currently in Loading state), then keep the old content until new data arrives.
     */
    fun unmark(messageClientId: String) {
        viewModelScope.launch {
            if (markedService.unmark(messageClientId, conversationId)) {
                load()
            }
        }
    }

    /** Play/stop the voice in the marked list; the local path is given priority, the remote url is second, and the same clientId is clicked again to stop.*/
    fun playAudio(item: MarkedItem) {
        if (item.kind != MarkedKind.AUDIO) return
        val source = item.mediaSourcePath.takeIf { it.isNotBlank() } ?: item.mediaSourceUrl
        audioPlayer.play(id = item.messageClientId, pathOrUrl = source)
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val messages = markedService.loadMarkedMessages(conversationId)

            if (messages.isEmpty()) {
                _state.value = MarkedUiState.Empty
                return@launch
            }

            // If the session type cannot be obtained, it will be processed as a single chat: `teamIdOf` will return an empty string and skip the group nickname query.
            // It is better to check the group nickname less often than not to display the avatar nickname just because the type is unknown.
            val conversationType = ConversationTypeResolver.resolve(conversationId)
                ?: ConversationType.P2P
            val teamId = SenderResolver.teamIdOf(conversationId, conversationType)
            val senders = SenderResolver.resolve(
                messages.map { it.senderId.orEmpty() },
                teamId,
            )

            val items = messages.map { raw ->
                val summary = markedService.summarize(raw)
                val sender = senders[raw.senderId.orEmpty()]
                val isMedia =
                    summary.kind == MarkedKind.IMAGE || summary.kind == MarkedKind.VIDEO

                MarkedItem(
                    messageClientId = raw.messageClientId.orEmpty(),
                    senderId = raw.senderId.orEmpty(),
                    senderName = sender?.displayName?.takeIf { it.isNotBlank() }
                        ?: raw.senderId.orEmpty(),
                    senderAvatar = sender?.avatar.orEmpty(),
                    createTime = raw.createTime,
                    kind = summary.kind,
                    summaryText = summary.text,
                    summaryAddress = summary.address,
                    summarySeconds = summary.seconds,
                    audioDurationMs = summary.durationMs,
                    // The address of the image/video is placed in summary.text (the data layer only has this one string slot).
                    // Here, only the media type is transparently transmitted to prevent other types from accidentally loading the copy as an address.
                    mediaUrl = if (isMedia) summary.text else "",
                    mediaWidth = summary.width,
                    mediaHeight = summary.height,
                    fileSize = summary.size,
                    mediaSourceUrl = summary.url,
                    mediaSourcePath = summary.path,
                )
            }

            _state.value = if (items.isEmpty()) MarkedUiState.Empty else MarkedUiState.Content(items)
        }
    }

    /**
     * Monitor the message events of this session and refresh the list in real time.
     *
     * ## Which categories to monitor (aligned with old projects, covering v4#125 "four categories of monitoring")
     *
     * | Event | Old Project Processing | This Category |
     * | --- | --- | --- |
     * | mark/unmark | `onMessagePinNotification` | redraw |
     * | The message was deleted | `onMessageDeletedNotifications` → Remove the item | Repulse |
     * | The message was revoked | `onMessageRevokeNotifications` → Remove the item | Repulse |
     * | Clear history | `onClearHistoryNotifications` (**Old project empty implementation**) | Re-pull |
     * | Disconnect and reconnect | `loginListener.onLoginStatus == LOGINED` | Events are triggered synchronously by the SDK without additional monitoring |
     *
     * ## Why unified "re-pull" instead of local addition and deletion
     *
     * Old projects are added and deleted locally. This is changed to re-pull because:
     * - The event only states "the message of this conversation has changed", **it does not say what the Mark list has become**.
     *   For example, "message deleted" - the deleted message may be an ordinary message that has never been marked.
     *   At this time, the Mark list should not change at all; it may also be a certain Mark message that needs to be removed at this time.
     *   There is no way to judge locally, re-pulling is the most accurate.
     * - The user explicitly requires no caching, and re-pull will naturally satisfy it.
     * - The Mark list is short (the server has an upper limit on the number), and the re-pull cost is acceptable.
     *
     * `onMessageRevokeNotifications` is handled separately: revocation is not deletion,
     * However, you need to ask the server again as to how the withdrawn message will be displayed in the Mark list (replacement or disappearance).
     */
    private fun observeEvents() {
        viewModelScope.launch {
            MessageEventBridge.events.collect { event ->
                val affectsThisPage = when (event) {
                    is MessageEvent.MarkChanged -> event.conversationId == conversationId
                    is MessageEvent.Deleted -> event.conversationId == conversationId
                    is MessageEvent.Revoked -> event.conversationId == conversationId
                    is MessageEvent.HistoryCleared -> event.conversationId == conversationId
                    else -> false
                }
                if (affectsThisPage) scheduleRefresh()
            }
        }
    }

    /**
     * Combine multiple events within a short period of time into one refresh.
     *
     * One operation may trigger multiple events in succession (such as "Mark A + Cancel B"),
     * Each immediate re-pull will send N requests in succession. Merge with 100ms delay:
     * The user does not perceive the delay, but the number of requests drops from N to 1.
     */
    private fun scheduleRefresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            delay(REFRESH_DEBOUNCE_MS)
            load()
        }
    }

    private companion object {
        /**
         * Event merge window.
         *
         * 100ms: shorter than the human operation interval (even dots require 150ms+),
         * And longer than the interval between consecutive SDK callbacks (the same batch of events is usually within the same frame).
         */
        const val REFRESH_DEBOUNCE_MS = 100L
    }
}
