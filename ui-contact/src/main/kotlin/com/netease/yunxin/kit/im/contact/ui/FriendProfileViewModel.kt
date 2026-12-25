/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.netease.yunxin.kit.im.contact.data.ContactException
import com.netease.yunxin.kit.im.contact.data.FriendProfileDataSource
import com.netease.yunxin.kit.im.contact.model.FriendProfile
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.netease.yunxin.kit.chatcore.conversation.OnlineStatusService

/** friend profile pagestate */
sealed interface FriendProfileState {
    data object Loading : FriendProfileState

    data class Content(val profile: FriendProfile) : FriendProfileState

    data class Error(val code: Int, val message: String?) : FriendProfileState
}

/**
 * friend profile page ViewModel。
 *
 * ## two loading paths
 *
 * 1. **Local cache** (fast): Render immediately after entering the page, no white screen flashing
 * 2. **Cloud refresh** (slow, silent): overwrite after coming back, retain local data if failed
 *
 * This is how the v4 manifest "Refresh data in the cloud when entering" is implemented: Refresh is an **enhancement**,
 * It is not a blocking condition - users can still view information even when the network is not good.
 */
class FriendProfileViewModel(
    private val accountId: String,
    private val dataSource: FriendProfileDataSource = FriendProfileDataSource(),
) : ViewModel() {

    /**
 * Online account collection (global). UI subscribes to it to render the green dot.
     *
 * Use the same data source as `UserCardViewModel`: online status is naturally a global variable.
 * If two data pages are cached each, "A page is online and B page is offline" will appear.
     */
    val onlineAccounts: StateFlow<Set<String>> get() = OnlineStatusService.onlineAccounts

    private val _state = MutableStateFlow<FriendProfileState>(FriendProfileState.Loading)
    val state: StateFlow<FriendProfileState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        // Entering the page will subscribe to this person's online status (if subscribed, the data layer will be deduplicated internally).
        // Align old project `ChatP2PViewModel.subscribeOnlineStatus`.
        OnlineStatusService.subscribe(listOf(accountId))
    }

    /*Block/unblock request in progress (anti-repeated clicks + button loading)*/
    private val _blocking = MutableStateFlow(false)
    val blocking: StateFlow<Boolean> = _blocking.asStateFlow()

    /*One-time prompt (displayed to the user when the blacklist fails)*/
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        load()
    }

    /*Load + cloud refresh*/
    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val result = dataSource.loadProfile(accountId)

            result.fold(
                onSuccess = { profile -> _state.value = FriendProfileState.Content(profile) },
                onFailure = { e ->
                    val code = (e as? ContactException)?.code ?: -1
                    _state.value = FriendProfileState.Error(code, e.message)
                    return@launch
                },
            )

            // Cloud refresh: silently retain local data on failure
            dataSource.refreshFromCloud(accountId).onSuccess { fresh ->
                _state.value = FriendProfileState.Content(fresh)
            }
        }
    }

    /**
 * Block the current account.
     *
 * ## After success, why only change isBlocked instead of repulsing the entire page?
     *
 * Blocking only affects a Boolean state. Re-pulling the entire page will cause the avatar and name to flash.
 * And it will send two more network requests (data + friend list), which is unnecessary.
     *
 * Here, use `copy(isBlocked = true)` to update accurately, and then rely on the [blocking] control button to load.
     *
     * ## failure
     *
 * The status is not changed and the error code is thrown to the UI prompt. **No optimistic updates**:
 * If it is grayed out and then rolled back, the user will see the button flash twice, which is more confusing than a direct failure.
     */
    fun block() {
        if (blocking.value) return
        viewModelScope.launch {
            _blocking.value = true
            dataSource.block(accountId)
                .onSuccess {
                    val current = _state.value as? FriendProfileState.Content
                    if (current != null) {
                        _state.value = FriendProfileState.Content(
                            current.profile.copy(isBlocked = true),
                        )
                    }
                }
                .onFailure { e ->
                    val code = (e as? ContactException)?.code ?: -1
                    _message.value = "block failed: $code"
                }
            _blocking.value = false
        }
    }

    /*Unblock (click to trigger when blocked)*/
    fun unblock() {
        if (blocking.value) return
        viewModelScope.launch {
            _blocking.value = true
            dataSource.unblock(accountId)
                .onSuccess {
                    val current = _state.value as? FriendProfileState.Content
                    if (current != null) {
                        _state.value = FriendProfileState.Content(
                            current.profile.copy(isBlocked = false),
                        )
                    }
                }
                .onFailure { e ->
                    val code = (e as? ContactException)?.code ?: -1
                    _message.value = "unblock failed: $code"
                }
            _blocking.value = false
        }
    }

    /**
 * Recheck the blocked status (called when the page returns to the foreground).
     *
 * ## Why is it needed?
     *
 * The blocked status may be changed elsewhere: when the user goes to the blacklist page to unblock the block, and then returns to the profile page,
 * The ViewModel of this page is retained because of the navigation layer `SaveableStateProvider`.
 * `load()` will not be re-loaded, so the button still stays at "Blocked" - which is inconsistent with the real state.
     *
 * ## Why only check isBlocked without repulsing the whole page?
     *
 * Information such as nickname/avatar does not change frequently, and reloading the entire page will cause the content to flash.
 * The blocked status is **strongly relevant across pages** (the user has just changed it elsewhere) and must be calibrated every time you come back.
 * And it's just a boolean query (`checkBlock`), which is extremely cheap.
     */
    fun refreshBlockState() {
        viewModelScope.launch {
            val current = _state.value as? FriendProfileState.Content ?: return@launch
            val blocked = dataSource.isBlocked(accountId)
            // New values ​​will not be sent if the status has not changed to avoid meaningless reorganization.
            if (blocked != current.profile.isBlocked) {
                _state.value = FriendProfileState.Content(
                    current.profile.copy(isBlocked = blocked),
                )
            }
        }
    }

    /*The prompt has been displayed, clear it to avoid duplication.*/
    fun clearMessage() {
        _message.value = null
    }
}
