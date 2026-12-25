/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.common

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.inputmethod.InputMethodManager

/**
 * Hide the soft keyboard.
 *
 * ## Why does it have to be so long-winded?
 *
 * The most intuitive way to write it is:
 * ```kotlin
 * val token = (context as? Activity)?.window?.decorView?.windowToken
 * imm?.hideSoftInputFromWindow(token, 0)
 * ```
 * **This is wrong, and it is a silent error**.
 *
 * What `LocalContext.current` gets in Compose is rarely Activity**.
 * The common form is `ContextThemeWrapper(ContextImpl(Activity))` - the theme is wrapped in one layer,
 * `as? Activity` returns null directly, so `token = null`,
 * `hideSoftInputFromWindow(null, 0)` does not throw exceptions, does not log, and does nothing.
 *
 * The performance is "no response after clicking". "Click the emoticon to close the keyboard" and "Slide the list to close the keyboard" on the chat page
 * In the past, this line of work had been ineffective for a long time, and no one could figure out what the problem was.
 *
 * ## Correct approach
 *
 * 1. Unpack layer by layer along `baseContext` to find Activity ([findActivity])
 * 2. Use `decorView.windowToken`, **not** `currentFocus.windowToken`
 *    —— `currentFocus` may be null (for example, the focus is in the pop-up window), and it still cannot be closed at that time.
 *
 * @param context any context. Return silently when Activity cannot be solved
 *   (Recovering the keyboard is the icing on the cake, failure should not affect the main process)
 */
fun hideSoftKeyboard(context: Context) {
    val activity = context.findActivity() ?: return
    val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE)
        as? InputMethodManager ?: return
    imm.hideSoftInputFromWindow(activity.window?.decorView?.windowToken, 0)
}

/**
 * Unpack [Activity] from [Context] layer by layer.
 *
 * Typical call chain: `LocalContext.current` → `ContextThemeWrapper` →
 * `ContextImpl` → `Activity`. `ContextImpl` is not `ContextWrapper`,
 * So the recursion will naturally terminate here.
 */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
