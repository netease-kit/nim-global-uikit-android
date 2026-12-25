/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import com.netease.yunxin.kit.chatcore.sdk.LoginState
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.os.demo.R
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.os.demo.ui.component.NIMIcon24

@Composable
fun AccountLoginScreen(
    loginState: LoginState,
    onBack: () -> Unit,
    onLogin: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NIMTheme.colors
    var account by rememberSaveable { mutableStateOf("") }
    var token by rememberSaveable { mutableStateOf("") }
    val isLogging = loginState is LoginState.Logging || loginState is LoginState.LoggingOut
    val canSubmit = account.isNotBlank() && token.isNotBlank() && !isLogging

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        IconButton(onClick = onBack, enabled = !isLogging) {
            NIMIcon24(
                imageVector = NIMTheme.icons.back.resolve(),
                contentDescription = stringResource(R.string.action_back),
                tint = colors.onSurface,
            )
        }
        Text(
            text = stringResource(R.string.account_login_title),
            style = NIMTheme.typography.titleLarge,
            color = colors.onSurface,
        )
        Text(
            text = stringResource(R.string.account_login_description),
            style = NIMTheme.typography.body,
            color = colors.onSurfaceVariant,
        )
        OutlinedTextField(
            value = account,
            onValueChange = { account = it },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLogging,
            label = { Text(stringResource(R.string.account_login_account_hint)) },
            singleLine = true,
        )
        OutlinedTextField(
            value = token,
            onValueChange = { token = it },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLogging,
            label = { Text(stringResource(R.string.account_login_token_hint)) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
        )
        if (loginState is LoginState.Failed || loginState is LoginState.LogoutFailed) {
            Text(
                text = stringResource(R.string.login_failed),
                style = NIMTheme.typography.caption,
                color = colors.primaryVariant,
            )
        }
        Button(
            onClick = { onLogin(account, token) },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            enabled = canSubmit,
        ) {
            if (isLogging) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = colors.onPrimary,
                    strokeWidth = 2.dp,
                )
            } else {
                Text(text = stringResource(R.string.account_login_button))
            }
        }
    }
}
