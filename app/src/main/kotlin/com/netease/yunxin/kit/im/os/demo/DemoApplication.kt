/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo

import android.app.Application
import com.netease.yunxin.kit.chatcore.NIMKit
import com.netease.yunxin.kit.chatcore.i18n.LocaleController
import com.netease.yunxin.kit.chatcore.sdk.LoginState
import com.netease.yunxin.kit.chatcore.sdk.NIMLoginService
import com.netease.yunxin.kit.chatcore.sdk.NIMSDKInitializer
import com.netease.yunxin.kit.chatcore.sdk.NIMUserService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import com.netease.yunxin.nertc.ui.CallKitUI
import com.netease.yunxin.nertc.ui.CallKitUIOptions
import com.netease.lava.nertc.sdk.NERtcOption
import com.netease.yunxin.kit.call.p2p.model.NECallInitRtcMode
import com.netease.yunxin.kit.chatcore.log.NIMLog

/**
 * Demo Application: Complete three things in order.
 *
 * 1. Restore appearance state (skin/dark) and language - must be before UI reads StateFlow
 * 2. Initialize NIM SDK
 * 3. Register for login monitoring and synchronize the real login status of the SDK. Login is handed over to the authentication page.
 */
class DemoApplication : Application() {

    /**
 * Initialize the calling component.
     *
 * ## Parameter source
     *
 * Align all the old projects `MainActivity.configCallKit()`:
 * - `rtcAppKey`: the same AppKey as IM (Yunxin RTC and IM share the application)
 * - `timeOutMillisecond`: 30s, the same value for old projects
 * - `resumeBGInvitation(true)`: When an incoming call is received in the background, the called page will be automatically evoked when the foreground is restored.
 * - `initRtcMode(GLOBAL)`: Initialize RTC globally, the first frame is faster
     *
 * ## Failure handling
     *
 * Initialization failure does not affect the main IM process (only calls are unavailable), so it is wrapped with `runCatching`.
 * Log instead of crash.
     */
    private fun initCallKit() {
        runCatching {
            val options = CallKitUIOptions.Builder()
                .rtcAppKey(DemoAccount.APP_KEY)
                .timeOutMillisecond(30 * 1000L)
                .resumeBGInvitation(true)
                .rtcSdkOption(NERtcOption())
                .initRtcMode(NECallInitRtcMode.GLOBAL)
                .build()
            CallKitUI.init(this, options)
        }.onFailure {
            NIMLog.e(TAG, "initCallKit failed: ${it.message}")
        }
    }

    override fun onCreate() {
        super.onCreate()

        // 1) Appearance and language: restore the state first to avoid flickering in the first frame
        NIMKit.instance.initialize(this)
        LocaleController.initialize(this)

        // 2) NIM SDK initialization
        NIMSDKInitializer.initialize(this, DemoAccount.APP_KEY)

        // 2.5) Call component initialization (must be earlier than any call entry)
        //
        // Align the old project `imkit-sample/MainActivity:579 configCallKit()`:
        // ```java
        // CallKitUIOptions options = new CallKitUIOptions.Builder()
        //     .rtcAppKey(DataUtils.readAppKey(this))
        //     .timeOutMillisecond(30 * 1000L)
        //     .notificationConfigFetcher(...)
        //     .resumeBGInvitation(true)
        //     .rtcSdkOption(new NERtcOption())
        //     .initRtcMode(NECallInitRtcMode.GLOBAL)
        //     .build();
        // CallKitUI.init(getApplicationContext(), options);
        // ```
        //
        // ## Why here instead of on the page?
        //
        // The call entrance in the page directly calls CallKitUI.startSingleCall, and internally checksAndThrow
        // It is required that CallKitUI has been init; if it is initialized in the page shell, the first click to call will fail.
        //
        // ## Two differences from the old project
        //
        // 1. The old project is placed in `onPostResume` (for fear that the "call page immediately after initialization" will be canceled by the system),
        // Put Application here earlier; if the incoming call page is eaten in the future, move it to the first Activity.
        // 2. The old project uses the default construction of `NERtcOption()`, which remains consistent here.
        initCallKit()

        // 3) Synchronize the real SDK login state before deciding whether a login is needed.
        NIMLoginService.observeLoginState()
        val alreadyLoggedIn = NIMLoginService.syncCurrentState()
        if (!alreadyLoggedIn && DemoAccount.hasAutoLoginCredentials) {
            NIMLoginService.login(DemoAccount.ACCOUNT, DemoAccount.TOKEN)
        }

        // 4) After successfully logging in, pull your own information for display on the information card on the settings page.
        //
        // You can't just do it in the login callback: the SDK may already be in the login state (automatic login) during cold start.
        // There will be no "just logged in successfully" callback. So it is also pulled once when the login status changes to LoggedIn.
        applicationScope.launch {
            NIMLoginService.state
                .filterIsInstance<LoginState.LoggedIn>()
                .distinctUntilChanged()
                .collect {
                    NIMUserService.refreshCurrentUser()
                }
        }
    }

    /*Application-level coroutine scope: follows the process life cycle and does not require manual cancellation*/
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private companion object {
        const val TAG = "DemoApp"
    }
}
