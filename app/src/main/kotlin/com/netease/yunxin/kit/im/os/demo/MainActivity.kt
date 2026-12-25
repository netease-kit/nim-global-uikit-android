/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.netease.yunxin.kit.chatcore.NIMKit
import com.netease.yunxin.kit.chatcore.i18n.LocaleController
import com.netease.yunxin.kit.chatcore.sdk.LoginState
import com.netease.yunxin.kit.chatcore.sdk.NIMLoginService
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.Skins
import com.netease.yunxin.kit.im.os.demo.auth.DemoCredentialStore
import com.netease.yunxin.kit.im.os.demo.route.AppNavHost
import com.netease.yunxin.kit.im.os.demo.ui.AuthRoot
import com.netease.yunxin.kit.im.contact.verify.ContactVerificationReadStore
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

/**
 * Overseas version (Compose) demo entrance.
 *
 * Top-level assembly: `NIMTheme(skin = ...)` wraps the entire navigation tree.
 *
 * Model: **Dark is also a skin**——[NIMKit.skin] is already the "currently effective skin"
 * (Maybe one of Default / WarmSand / Dark), there is no need to pass darkMode here.
 *
 * ## Why must we inherit AppCompatActivity instead of ComponentActivity
 *
 * `LocaleController` uses `AppCompatDelegate.setApplicationLocales()` to do runtime language switching.
 * This method **only takes effect** for AppCompatActivity - it relies on AppCompat's delegation to change the configuration when the configuration changes.
 * Automatically `recreate()` Activity to enable new languages.
 *
 * Previously inherited from `ComponentActivity`, `setApplicationLocales` would fail silently:
 * The language preference is saved, but the interface does not refresh, showing "no response when switching languages".
 */
class MainActivity : AppCompatActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermissionIfNeeded()
        ContactVerificationReadStore.initialize(applicationContext)
        val credentialStore = DemoCredentialStore(this)

        // The language status is resynchronized every time Activity is created (including automatic reconstruction after language switching).
        //
        // It was also called once in Application.onCreate, but the AppCompat delegate might not be ready yet at that time.
        // `getApplicationLocales()` may return null - the performance is "the settings page display follows the system,
        // But the interface is actually the language selected last time." Add it here in Activity to ensure that the display is consistent with the effect.
        LocaleController.initialize(this)

        // Enable transparent system bars before the first frame is drawn to avoid errors when entering a page with a top background.
        // The status bar first displays the Window default white color, and then switches to the page background.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )

        setContent {
            val skin by NIMKit.instance.skin.collectAsState()
            val isDark = Skins.isDark(skin)

            // The status bar/navigation bar icon color follows the skin light and shade.
            // If you don't do this step, the status bar will still have dark icons under dark skin and will be completely invisible.
            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                )
            }

            NIMTheme(skin = skin) {
                // Root background: Avoid exposing the white background of the system during navigation transition (or when the page is not full).
                // This flash of white is very obvious under dark skin.
                val loginState by NIMLoginService.state.collectAsState()
                Box(modifier = Modifier.fillMaxSize().background(NIMTheme.colors.surface)) {
                    if (loginState is LoginState.LoggedIn) {
                        val account = (loginState as LoginState.LoggedIn).account
                        key(account) {
                            AccountSessionScope(account = account) {
                                AppNavHost(onLogout = {
                                    // Account-level status is cleaned up uniformly by chatcore's login life cycle; Demo only cleans up its own credentials.
                                    credentialStore.clear()
                                    NIMLoginService.logout()
                                })
                            }
                        }
                    } else {
                        AuthRoot(onLoggedIn = {})
                    }
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

/**
 * Provide a separate ViewModelStore for a login life cycle.
 *
 * Activity's ViewModelStore will be retained across Composition and cannot bear account boundaries.
 * Destroy this owner when the account leaves and ensure that all business ViewModels receive onCleared;
 * Create a new store when re-entering with a new account.
 */
@Composable
private fun AccountSessionScope(
    account: String,
    content: @Composable () -> Unit,
) {
    val application = LocalContext.current.applicationContext as Application
    val owner = remember(account) { AccountSessionViewModelStoreOwner(application) }
    DisposableEffect(owner) {
        onDispose { owner.clear() }
    }
    CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
        content()
    }
}

private class AccountSessionViewModelStoreOwner(
    application: Application,
) : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
    override val viewModelStore: ViewModelStore = ViewModelStore()
    override val defaultViewModelProviderFactory: ViewModelProvider.Factory =
        AndroidViewModelFactory.getInstance(application)

    fun clear() {
        viewModelStore.clear()
    }
}
