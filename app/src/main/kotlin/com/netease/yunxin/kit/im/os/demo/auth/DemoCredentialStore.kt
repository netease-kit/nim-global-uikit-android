/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.auth

import android.content.Context

/*Demo account credentials are stored locally. Only used for the account + token login process of the sample project.*/
class DemoCredentialStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    fun read(): Credentials? {
        val account = preferences.getString(KEY_ACCOUNT, null)?.trim().orEmpty()
        val token = preferences.getString(KEY_TOKEN, null)?.trim().orEmpty()
        return if (account.isBlank() || token.isBlank()) null else Credentials(account, token)
    }

    fun save(account: String, token: String) {
        preferences.edit()
            .putString(KEY_ACCOUNT, account.trim())
            .putString(KEY_TOKEN, token.trim())
            .apply()
    }

    fun clear() {
        preferences.edit()
            .remove(KEY_ACCOUNT)
            .remove(KEY_TOKEN)
            .apply()
    }

    data class Credentials(val account: String, val token: String)

    private companion object {
        const val PREFERENCES_NAME = "nim_demo_auth"
        const val KEY_ACCOUNT = "account"
        const val KEY_TOKEN = "token"
    }
}
