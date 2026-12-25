/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.sdk

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.auth.V2NIMLoginListener
import com.netease.nimlib.sdk.v2.auth.V2NIMLoginService
import com.netease.nimlib.sdk.v2.auth.enums.V2NIMLoginClientChange
import com.netease.nimlib.sdk.v2.auth.enums.V2NIMLoginStatus
import com.netease.nimlib.sdk.v2.auth.model.V2NIMKickedOfflineDetail
import com.netease.nimlib.sdk.v2.auth.model.V2NIMLoginClient
import com.netease.nimlib.sdk.v2.auth.option.V2NIMLoginOption
import com.netease.yunxin.kit.chatcore.conversation.ConversationReadService
import com.netease.yunxin.kit.chatcore.conversation.OnlineStatusService
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.chatcore.message.MessageEventBridge
import com.netease.yunxin.kit.chatcore.team.NIMTeamMemberCache
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Login status.
 */
sealed interface LoginState {
    /** Not logged in */
    data object Logout : LoginState

    /** Logging in */
    data object Logging : LoginState

    /** Logged in */
    data class LoggedIn(val account: String) : LoginState

    /** Logging out: Logout has been initiated and is waiting for SDK confirmation. */
    data object LoggingOut : LoginState

    /** Login failed; SDK is still not logged in, you can try logging in again */
    data class Failed(val code: Int, val message: String) : LoginState

    /** Logout failed; the unconfirmed status of the SDK cannot be regarded as not logged in */
    data class LogoutFailed(val code: Int, val message: String) : LoginState
}

/**
 * Log in with NIM account.
 *
 * Decision based on S-D1: Login this **one-time process** only does Flow bridging (convert SDK callbacks to [state]),
 * No parameter forwarding and encapsulation is performed.When the business side needs other login capabilities, `V2NIMLoginService` can be directly adjusted.
 *
 * ## Usage
 *
 * ```kotlin
 * NIMLoginService.login(account = "xxx", token = "yyy")
 * val state by NIMLoginService.state.collectAsState()
 * ```
 */
object NIMLoginService {

    private const val TAG = "NIMLoginService"
    private const val LIB_TAG = "chatcore"

    private val service: V2NIMLoginService
        get() = NIMClient.getService(V2NIMLoginService::class.java)

    private val _state = MutableStateFlow<LoginState>(LoginState.Logout)

    /** Current login status, UI can collect directly */
    val state: StateFlow<LoginState> = _state.asStateFlow()

    @Volatile
    private var listenerRegistered = false

    @Volatile
    private var observedAccount: String? = null

    /**
     * Register login status monitoring.Multiple call safety (internal deduplication).
     *
     * Should be called after SDK initialization.
     */
    fun observeLoginState() {
        if (listenerRegistered) return
        listenerRegistered = true

        service.addLoginListener(object : V2NIMLoginListener {
            override fun onLoginStatus(status: V2NIMLoginStatus?) {
                val account = NIMClient.getCurrentAccount().orEmpty()
                when (status) {
                    V2NIMLoginStatus.V2NIM_LOGIN_STATUS_LOGINED -> {
                        if (observedAccount != null && observedAccount != account) {
                            invalidateAccountScopedState()
                        }
                        observedAccount = account
                        enterLoggedInLifecycle()
                        _state.value = LoginState.LoggedIn(account)
                    }
                    V2NIMLoginStatus.V2NIM_LOGIN_STATUS_LOGINING -> {
                        _state.value = LoginState.Logging
                    }
                    else -> {
                        observedAccount = null
                        invalidateAccountScopedState()
                        NIMConnectionState.reset()
                        _state.value = LoginState.Logout
                    }
                }
            }

            override fun onLoginFailed(error: V2NIMError?) {
                NIMLog.e(TAG, "onLoginFailed: ${error?.code} ${error?.desc}")
                _state.value = LoginState.Failed(
                    code = error?.code ?: -1,
                    message = error?.desc ?: "unknown",
                )
            }

            override fun onKickedOffline(detail: V2NIMKickedOfflineDetail?) {
                NIMLog.w(TAG, "onKickedOffline")
                observedAccount = null
                invalidateAccountScopedState()
                NIMConnectionState.reset()
                _state.value = LoginState.Logout
            }

            /** There is no need to handle multi-terminal login changes at this stage. */
            override fun onLoginClientChanged(
                change: V2NIMLoginClientChange?,
                clients: MutableList<V2NIMLoginClient>?,
            ) {
            }
        })
    }

    /**
     * Login.
     *
     * Note: The callback of V2NIMLoginService is `V2NIMSuccessCallback<Void?>`/
     * `V2NIMFailureCallback`, here the results are directly reflected to [state], and the monitoring is unified.
     *
     * @param account account id
     * @param token login token
     * @param option login option, newly created by default
     */
    fun login(
        account: String,
        token: String,
        option: V2NIMLoginOption = V2NIMLoginOption(),
    ) {
        // Business constraints: Only one login life cycle is allowed at a time.You must log out of your current account first.
        // Then initiate the login of the next account; do not implicitly switch or clear the old account here.
        val currentState = _state.value
        if (currentState !is LoginState.Logout && currentState !is LoginState.Failed) {
            NIMLog.w(TAG, "ignore login while current login lifecycle is not closed: $currentState")
            return
        }
        _state.value = LoginState.Logging

        service.login(
            account,
            token,
            option,
            {
                observedAccount = account
                enterLoggedInLifecycle()
                _state.value = LoginState.LoggedIn(account)
            },
            { error ->
                NIMLog.e(TAG, "login failed, code=${error?.code}, desc=${error?.desc}")
                _state.value = LoginState.Failed(
                    code = error?.code ?: -1,
                    message = error?.desc ?: "unknown",
                )
            },
        )
    }

    /**
     * Log out and broadcast component layer account life cycle cleanup.
     *
     * UI components cannot rely on the Demo host to clean up account status; all account-level caches are in chatcore
     * The login boundaries are uniformly invalid, and the host is only responsible for triggering login/logout.
     */
    fun logout() {
        // Once you log out, you will enter the transition state, and the page can no longer regard the old account as an operational account.
        // In the end, whether Logout still depends on the SDK logout callback.
        _state.value = LoginState.LoggingOut
        observedAccount = null
        invalidateAccountScopedState()
        NIMConnectionState.reset()
        service.logout(
            {
                _state.value = LoginState.Logout
                NIMConnectionState.reset()
            },
            { error ->
                NIMLog.e(TAG, "logout failed, code=${error?.code}, desc=${error?.desc}")
                _state.value = LoginState.LogoutFailed(
                    code = error?.code ?: -1,
                    message = error?.desc ?: "unknown",
                )
            },
        )
    }

    /** Idempotent initialization entry shared by successful login and cold start recovery. */
    private fun enterLoggedInLifecycle() {
        NIMConnectionState.startObserving()
        MessageEventBridge.register()
    }

    /** When the account boundary changes, the component layer account data will be immediately invalidated. */
    private fun invalidateAccountScopedState() {
        ConversationReadService().clearCurrentConversation()
        NIMUserService.clear()
        OnlineStatusService.reset()
        NIMTeamMemberCache.clear()
        MessageEventBridge.invalidate()
    }

    /** Are you currently logged in? */
    fun isLoggedIn(): Boolean = _state.value is LoginState.LoggedIn

    /**
     * Synchronize the **real login state** of the SDK to [state].
     *
     * ## Why is it needed?
     *
     * The SDK has its own persistent login state: it may already be `LOGINED` during a cold start
     * (The credentials for the last login are still local).If the App is brainless every time `login()`:
     *
     * - One more unnecessary network round trip
     * - Duplicate login records may be generated on the server side
     * - Trigger multi-terminal kicking under extreme circumstances
     *
     * Therefore, this method should be called first when the Application starts:
     * - Return true (logged in) → use it directly, do not log in again
     * - Return false → Go to `login()` again
     *
     * @return Whether you are currently logged in
     */
    fun syncCurrentState(): Boolean {
        val status = runCatching { service.loginStatus }.getOrNull()
        val account = NIMClient.getCurrentAccount().orEmpty()
        val loggedIn = status == V2NIMLoginStatus.V2NIM_LOGIN_STATUS_LOGINED

        if (loggedIn && observedAccount != null && observedAccount != account) {
            invalidateAccountScopedState()
        } else if (!loggedIn) {
            observedAccount = null
            invalidateAccountScopedState()
        }
        observedAccount = account.takeIf { loggedIn }
        if (loggedIn) {
            enterLoggedInLifecycle()
        }
        _state.value = when {
            loggedIn -> LoginState.LoggedIn(account)
            status == V2NIMLoginStatus.V2NIM_LOGIN_STATUS_LOGINING -> LoginState.Logging
            else -> LoginState.Logout
        }

        return loggedIn
    }
}
