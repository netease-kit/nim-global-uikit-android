/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.sdk

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.auth.V2NIMLoginDetailListener
import com.netease.nimlib.sdk.v2.auth.V2NIMLoginService
import com.netease.nimlib.sdk.v2.auth.enums.V2NIMConnectStatus
import com.netease.nimlib.sdk.v2.auth.enums.V2NIMDataSyncState
import com.netease.nimlib.sdk.v2.auth.enums.V2NIMDataSyncType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Global network connection status.
 *
 * ## Why put it in chatcore
 *
 * Network disconnection prompts are not limited to the home page: failure to send the chat page or failure to refresh the address book must determine whether the network is currently disconnected.
 * Registering one copy of `V2NIMLoginDetailListener` for each module will result in repeated callbacks and unsynchronized status.
 * Register here once and expose a [StateFlow] upwards, whoever needs to subscribe.
 *
 * ## Why use StateFlow instead of events
 *
 * "Whether you are currently online" is a **status**, not a one-time event.You should know immediately when a new page comes in
 * current state instead of waiting for the next state change.StateFlow naturally carries the current value.
 *
 * ## Criterion
 *
 * Only `CONNECTED` is considered online.`CONNECTING` / `WAITING` also displays a network disconnection prompt——
 * In these two states, the request cannot be sent out, which is no different to the user than being disconnected from the Internet.
 */
object NIMConnectionState {

    private val _isConnected = MutableStateFlow(true)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    /** Monitor whether it has been registered to avoid repeated registration */
    @Volatile
    private var registered = false

    private val loginService: V2NIMLoginService
        get() = NIMClient.getService(V2NIMLoginService::class.java)

    /**
     * Start monitoring the connection status.
     *
     * Idempotent.Just call it once after successful login (in the login process of NIMKit).
     */
    fun startObserving() {
        if (registered) return
        registered = true

        // Initialize with the current status first to avoid being offline but showing online before registration.
        runCatching {
            _isConnected.value = loginService.connectStatus == V2NIMConnectStatus.V2NIM_CONNECT_STATUS_CONNECTED
        }

        loginService.addLoginDetailListener(object : V2NIMLoginDetailListener {
            override fun onConnectStatus(status: V2NIMConnectStatus?) {
                _isConnected.value = status == V2NIMConnectStatus.V2NIM_CONNECT_STATUS_CONNECTED
            }

            override fun onDisconnected(error: V2NIMError?) {
                _isConnected.value = false
            }

            override fun onConnectFailed(error: V2NIMError?) {
                _isConnected.value = false
            }

            override fun onDataSync(
                type: V2NIMDataSyncType?,
                state: V2NIMDataSyncState?,
                error: V2NIMError?,
            ) {
                // Data synchronization status does not change the judgment of "online or not"
            }
        })
    }

    /** Reset when logging out to avoid remaining disconnected before logging in next time */
    fun reset() {
        _isConnected.value = true
    }
}
