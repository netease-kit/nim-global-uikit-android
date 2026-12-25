/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.netease.yunxin.kit.chatcore.sdk.LoginState
import com.netease.yunxin.kit.chatcore.sdk.NIMLoginService
import com.netease.yunxin.kit.im.os.demo.DemoAccount
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch

/*Demo account + Token login status page adaptation layer.*/
class DemoAuthViewModel(application: Application) : AndroidViewModel(application) {
    private val credentialStore = DemoCredentialStore(application)
    private var pendingCredentials: DemoCredentialStore.Credentials? = null

    val loginState: StateFlow<LoginState> = NIMLoginService.state

    init {
        viewModelScope.launch {
            loginState.filterIsInstance<LoginState.LoggedIn>().collect {
                pendingCredentials?.let { credentials ->
                    credentialStore.save(credentials.account, credentials.token)
                    pendingCredentials = null
                }
            }
        }
        val credentials = credentialStore.read()
        if (loginState.value is LoginState.Logout) {
            when {
                DemoAccount.hasAutoLoginCredentials -> {
                    // Application.onCreate normally starts this login. Keep this fallback for
                    // activity/process timing variations and direct ViewModel construction.
                    pendingCredentials = DemoCredentialStore.Credentials(
                        DemoAccount.ACCOUNT.trim(),
                        DemoAccount.TOKEN.trim(),
                    )
                    NIMLoginService.login(DemoAccount.ACCOUNT.trim(), DemoAccount.TOKEN.trim())
                }
                credentials != null -> {
                    pendingCredentials = credentials
                    NIMLoginService.login(credentials.account, credentials.token)
                }
            }
        }
    }

    fun login(account: String, token: String) {
        val normalizedAccount = account.trim()
        val normalizedToken = token.trim()
        if (normalizedAccount.isBlank() || normalizedToken.isBlank()) {
            return
        }
        pendingCredentials = DemoCredentialStore.Credentials(normalizedAccount, normalizedToken)
        NIMLoginService.login(normalizedAccount, normalizedToken)
    }

    fun logout() {
        pendingCredentials = null
        credentialStore.clear()
        NIMLoginService.logout()
    }

    /*When the logout fails, only retry the SDK logout without re-logging in or forging the Logout status.*/
    fun retryLogout() {
        NIMLoginService.logout()
    }
}
