/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.netease.yunxin.kit.chatcore.sdk.LoginState
import com.netease.yunxin.kit.im.os.demo.auth.DemoAuthViewModel
import com.netease.yunxin.kit.im.os.demo.ui.screen.AccountLoginScreen
import com.netease.yunxin.kit.im.os.demo.ui.screen.WelcomeScreen

private enum class AuthPage { Welcome, AccountLogin }

@Composable
fun AuthRoot(
    onLoggedIn: () -> Unit,
    authViewModel: DemoAuthViewModel = viewModel(),
) {
    val loginState by authViewModel.loginState.collectAsStateWithLifecycle()
    var page by remember { mutableStateOf(AuthPage.Welcome) }

    LaunchedEffect(loginState) {
        if (loginState is LoginState.LoggedIn) {
            onLoggedIn()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (page) {
            AuthPage.Welcome -> WelcomeScreen(
                loginState = loginState,
                onAccountLogin = {
                    if (loginState is LoginState.LogoutFailed) {
                        authViewModel.retryLogout()
                    } else {
                        page = AuthPage.AccountLogin
                    }
                },
            )
            AuthPage.AccountLogin -> {
                BackHandler(
                    enabled = loginState !is LoginState.Logging &&
                        loginState !is LoginState.LoggingOut,
                ) {
                    page = AuthPage.Welcome
                }
                AccountLoginScreen(
                    loginState = loginState,
                    onBack = { page = AuthPage.Welcome },
                    onLogin = authViewModel::login,
                )
            }
        }
    }
}
