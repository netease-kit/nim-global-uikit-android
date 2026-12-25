/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Bind "session unread takeover" to the front and back life cycle of the page.
 *
 * ## What to do
 *
 * - `ON_START` → [ChatViewModel.onPageResumed]: Take over the current session + clear unread
 * - `ON_STOP` → [ChatViewModel.onPageStopped]: Release takeover
 *
 * ## Why is this binding necessary?
 *
 * `setCurrentConversation` is a **process-level** status, marking "the user is in this session",
 * During the period, the SDK does not accumulate unread. If it is not released, the message received after the user presses the Home button will not have a red dot.
 *
 * ## Why use ON_START / ON_STOP instead of ON_RESUME / ON_PAUSE
 *
 * `ON_PAUSE` will be triggered when a dialog box pops up, the notification bar is pulled down, or the split screen is out of focus.
 * Using it will "release the takeover after temporarily losing focus", and the user will have to take over again when switching back.
 * Messages arriving during this period are recorded as unread - in fact, the user has been looking at this page.
 *
 * `ON_STOP` means that the page is no longer visible. This is "the user has really left."
 *
 * ##Why a separate file
 *
 * `ChatScreen.kt` is close to the 800-line limit (code_guard `FileTooLong`),
 * This logic has nothing to do with interface drawing. It will be clearer to extract both things.
 *
 * @param vm chat page ViewModel
 */
@Composable
internal fun BindChatUnreadLifecycle(vm: ChatViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, vm) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> vm.onPageResumed()
                Lifecycle.Event.ON_STOP -> vm.onPageStopped()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            // It must also be released when the page is destroyed, covering the situation where "Composable is destroyed before the VM"
            vm.onPageStopped()
        }
    }
}
