/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Formatting of chat message time.
 *
 * ## Logical source (**not self-made**)
 *
 * Completely copy the old project `corekit-im2/.../TimeFormatLocalUtils.formatMillisecond()`:
 *
 * ```java
 * if (timeYear != nowYear)                      → time_format_y_m_d_h_m
 * else if (timeMonth != nowMonth || timeDay != nowDay) → time_format_m_d_h_m
 * else                                          → "HH:mm"
 * ```
 *
 * There are only three levels: **New Year's Eve/Day-Span/Today**.
 *
 * ⚠️ The old project **does not have the "yesterday" category** - yesterday's news will fall into the "cross-day" category.
 * Displayed as `12month03day 10:37`.Don't be smart and add "yesterday", otherwise it will not match the old project.
 *
 * ## Why does the format string need to be passed from outside?
 *
 * The old project is taken from `R.string.time_format_*` so that the format can change according to the language:
 *
 * | Language | New Year's Eve | Days' Eve |
 * |---|---|---|
 * | Chinese | `yyyearMMmonthddday HH:mm` | `MMmonthddday HH:mm` |
 * | English | `MM dd yy HH:mm` | `MMM dd HH:mm` |
 * | French / Japanese / Arabic | Required according to local customs |
 *
 * But `:chatcore` is a purely logical module and should not hold Android resources.
 * So this is a **pure Kotlin function**, and the format string is taken from the resource by the caller (UI layer) and passed in.
 * The advantage is that it can be tested directly - no need to afford the Android environment.
 *
 * ## Why locale must be passed explicitly
 *
 * The old project passed `AppLanguageConfig.getAppLanguage()`, which is the language selected by the user in the app.
 * Not a system language.If `Locale.getDefault()` is used here, the user switches the App to English,
 * However, when the system is in Chinese, the time will be rendered in Chinese format and will not match other text on the interface.
 */
object MessageTimeFormatter {

    /** Only show time on the same day */
    private const val TODAY_PATTERN = "HH:mm"

    /**
     * Formatted three-level judgment basis.
     *
     * @param formatYear Format string used for New Year’s Eve (such as `yyyearMMmonthddday HH:mm`)
     * @param formatOtherDay Format string used when crossing days (such as `MMmonthddday HH:mm`)
     */
    data class Patterns(
        val formatYear: String,
        val formatOtherDay: String,
        /** The format used when crossing the new year; when it is null, it degenerates into [formatOtherDay] */
        val todayPattern: String = TODAY_PATTERN,
    )

    /**
     * Format the timestamp as it appears in the chat list.
     *
     * @param timestamp message creation time (milliseconds).When passing 0, use the current time
     *   (Align the old project: `createTime == 0 ? System.currentTimeMillis() : createTime`)
     * @param now The current time, **explicitly passed in instead of internally**-this way the single test can fix the time,
     *   It also avoids adjusting `currentTimeMillis` once for dozens of messages in the list, causing boundary jitter.
     * @param locale **The language selected by the user**, not the system language
     * @param patterns format strings in three situations
     */
    fun format(
        timestamp: Long,
        now: Long,
        locale: Locale,
        patterns: Patterns,
    ): String {
        val ts = if (timestamp == 0L) now else timestamp

        val nowCal = Calendar.getInstance().apply { timeInMillis = now }
        val tsCal = Calendar.getInstance().apply { timeInMillis = ts }

        val pattern = when {
            // 1. New Year’s Eve
            tsCal.get(Calendar.YEAR) != nowCal.get(Calendar.YEAR) ->
                patterns.formatYear

            // 2. Crossing days (different months or different days, both must be judged——
            //    Only judging day will make "the same day last month" be regarded as today)
            tsCal.get(Calendar.MONTH) != nowCal.get(Calendar.MONTH) ||
                tsCal.get(Calendar.DATE) != nowCal.get(Calendar.DATE) ->
                patterns.formatOtherDay

            // 3. Today
            else -> patterns.todayPattern
        }

        return SimpleDateFormat(pattern, locale).format(Date(ts))
    }
}
