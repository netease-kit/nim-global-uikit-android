/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.sdk

import android.content.Context
import com.netease.nimlib.sdk.NIMAppServiceRegion
import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.SDKOptions
import com.netease.nimlib.sdk.util.NIMUtil
import com.netease.yunxin.kit.chatcore.log.NIMLog

/**
 * NIM SDK initialization.
 *
 * Only do "initialization" - according to the S-D1 decision, the transparent transmission class call of the SDK is not encapsulated.
 * The upper-layer business can directly call V2NIM SDK.This class only handles initialization, which must be concentrated once.
 *
 * Usage (Application.onCreate):
 * ```kotlin
 * NIMSDKInitializer.initialize(this, "your_app_key")
 * ```
 */
object NIMSDKInitializer {

    private const val TAG = "NIMSDKInitializer"
    private const val LIB_TAG = "chatcore"

    @Volatile
    private var initialized = false

    /** Has initialization been completed? */
    val isInitialized: Boolean get() = initialized

    /**
     * Initialize NIM SDK (V2 interface).
     *
     * @param context any Context, applicationContext is used internally
     * @param appKey Yunxin AppKey
     * @param storageRootPath SDK data storage root directory; when null, the default path is used
     */
    fun initialize(
        context: Context,
        appKey: String,
        storageRootPath: String? = null,
    ) {
        if (initialized) {
            NIMLog.w(TAG, "SDK already initialized, skip")
            return
        }

        val appContext = context.applicationContext

        val options = SDKOptions().apply {
            this.appKey = appKey
            this.appServiceRegion = NIMAppServiceRegion.NIMAppServiceRegionSG

            // Align old projects NimSDKOptionConfig: The group receipt switch is turned off by default.
            // Simply turning on message-level readReceiptEnabled is not enough; sending a receipt when the main switch is turned off returns 190002.
            this.enableTeamMsgAck = true

            // Session read multi-end synchronization (old project `NimSDKOptionConfig.sessionReadAck = true`).
            // When not enabled, `getConversationReadTime` directly returns 191001 misuse.
            // The unread @ scan cannot get the unread boundary, and the "Someone @ me" prompt in the conversation list will never be displayed.
            this.sessionReadAck = true

            // ⚠️ Turn off "Cloud Session" and use local session instead.
            //
            // Cloud session (enableV2CloudConversation = true, SDK default value) requires server activation
            // Corresponding capabilities, calling V2NIMConversationService will directly report an error when it is not activated.
            // The performance is that the session list cannot pull data.
            //
            // After closing, you must use `V2NIMLocalConversationService` (matching
            // `V2NIMLocalConversationListener` / `V2NIMLocalConversationResult`），
            // The two cannot be mixed - mixed use will result in an empty list or a parameter error.
            this.enableV2CloudConversation = false

            // Non-main processes do not initialize the business capabilities of the SDK to avoid repeated initialization of multiple processes.
            if (!NIMUtil.isMainProcess(appContext)) {
                this.disableAwake = true
            }
            storageRootPath?.let { this.sdkStorageRootPath = it }
        }

        // V2 initialization interface: SDK initialization and multi-process processing are completed internally
        NIMClient.initV2(appContext, options)
        initialized = true
    }
}
