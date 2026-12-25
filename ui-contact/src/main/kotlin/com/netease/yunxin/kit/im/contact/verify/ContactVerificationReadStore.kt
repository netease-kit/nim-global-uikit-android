package com.netease.yunxin.kit.im.contact.verify

import android.content.Context
import com.netease.yunxin.kit.chatcore.sdk.NIMUserService

/**
 * Verify that the message read time is persisted, and the rules are aligned with the old project TeamVerifyViewModel.
 * Group verification unread = INIT status and timestamp > current account read time.
 */
object ContactVerificationReadStore {
    private const val PREFS_NAME = "nim_contact_verification_read"
    private const val TEAM_READ_TIME_PREFIX = "team_read_time_"

    @Volatile
    private var appContext: Context? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    fun teamReadTime(): Long {
        val account = NIMUserService.currentAccountId().orEmpty()
        if (account.isBlank()) return 0L
        return appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.getLong(TEAM_READ_TIME_PREFIX + account, 0L)
            ?: 0L
    }

    fun markTeamsRead(now: Long = System.currentTimeMillis()) {
        val account = NIMUserService.currentAccountId().orEmpty()
        if (account.isBlank()) return
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putLong(TEAM_READ_TIME_PREFIX + account, now)
            ?.apply()
    }
}
