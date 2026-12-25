/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo

/**
 * Demo account configuration.
 *
 * Fill in ACCOUNT and TOKEN to enable automatic login when the demo starts.
 * Keep these values empty when you want to log in manually from the welcome page.
 * Do not use this approach for production applications; obtain user tokens from
 * a secure server-side service instead of committing them to the client.
 */
internal object DemoAccount {

    /** Yunxin AppKey used by both IM and RTC services. */
    const val APP_KEY = ""

    /** Optional Yunxin account ID for automatic login. */
    const val ACCOUNT = ""

    /** Optional login token corresponding to [ACCOUNT]. */
    const val TOKEN = ""

    val hasAutoLoginCredentials: Boolean
        get() = ACCOUNT.isNotBlank() && TOKEN.isNotBlank()
}
