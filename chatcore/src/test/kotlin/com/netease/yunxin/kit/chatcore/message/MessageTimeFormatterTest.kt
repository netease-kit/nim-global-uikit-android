/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Locale

/**
 * [MessageTimeFormatter] three-level format test.
 *
 * Logically align the old project `TimeFormatLocalUtils.formatMillisecond`:
 * **New Year's Eve/Day-Span/Today**, there are only these three levels.
 *
 * Special coverage [yesterdayIsNotSpecial]: The old project **does not** have the "yesterday" file,
 * Yesterday's messages will fall into the "span-day" format (with date) instead of displaying "yesterday".
 * If someone "optimizes" to yesterday in the future, this test will fail - this is intentional.
 */
class MessageTimeFormatterTest {

    private val patterns = MessageTimeFormatter.Patterns(
        formatYear = "yyyy-MM-dd HH:mm",
        formatOtherDay = "MM-dd HH:mm",
    )

    private fun at(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
    ): Long = Calendar.getInstance().apply {
        set(year, month, day, hour, minute, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /** Baseline "now": 2026-12-04 18:00 */
    private val now = at(2026, Calendar.DECEMBER, 4, 18, 0)

    @Test
    fun todayShowsOnlyTime() {
        val ts = at(2026, Calendar.DECEMBER, 4, 10, 37)
        assertEquals(
            "10:37",
            MessageTimeFormatter.format(ts, now, Locale.SIMPLIFIED_CHINESE, patterns),
        )
    }

    @Test
    fun otherDayShowsMonthDayAndTime() {
        val ts = at(2026, Calendar.NOVEMBER, 20, 9, 5)
        assertEquals(
            "11-20 09:05",
            MessageTimeFormatter.format(ts, now, Locale.SIMPLIFIED_CHINESE, patterns),
        )
    }

    @Test
    fun otherYearShowsFullDate() {
        val ts = at(2025, Calendar.MARCH, 8, 14, 30)
        assertEquals(
            "2025-03-08 14:30",
            MessageTimeFormatter.format(ts, now, Locale.SIMPLIFIED_CHINESE, patterns),
        )
    }

    /**
     * **"Yesterday" is not an independent level** - Yesterday's news is in a "span-day" format.
     *
     * The original text of the old project is only `timeYear != nowYear` / `timeMonth != nowMonth || timeDay != nowDay` / else
     * Three branches, no yesterday.
     */
    @Test
    fun yesterdayIsNotSpecial() {
        val ts = at(2026, Calendar.DECEMBER, 3, 20, 0)
        assertEquals(
            "12-03 20:00",
            MessageTimeFormatter.format(ts, now, Locale.SIMPLIFIED_CHINESE, patterns),
        )
    }

    /**
     * Cross-months but the same day number (such as the 4th of the previous month vs the 4th of this month) must be regarded as "cross-days".
     *
     * This is an easy place to miss: if you only judge `day` but not `month`,
     * "The 4th of last month" will be regarded as "the 4th of today" and displayed as `10:37`, which is seriously misleading.
     */
    @Test
    fun sameDayOfMonthButDifferentMonthIsOtherDay() {
        val ts = at(2026, Calendar.NOVEMBER, 4, 10, 0)
        assertEquals(
            "11-04 10:00",
            MessageTimeFormatter.format(ts, now, Locale.SIMPLIFIED_CHINESE, patterns),
        )
    }

    /** When timestamp is 0, use "now" (align the ternary judgment of the old project) */
    @Test
    fun zeroTimestampFallsBackToNow() {
        assertEquals(
            "18:00",
            MessageTimeFormatter.format(0L, now, Locale.SIMPLIFIED_CHINESE, patterns),
        )
    }

    /** English locale should output English format (month abbreviation) */
    @Test
    fun englishLocaleUsesEnglishPattern() {
        val enPatterns = MessageTimeFormatter.Patterns(
            formatYear = "MM/dd/yy HH:mm",
            formatOtherDay = "MMM/dd HH:mm",
        )
        val ts = at(2026, Calendar.NOVEMBER, 20, 9, 5)
        val result = MessageTimeFormatter.format(ts, now, Locale.ENGLISH, enPatterns)
        assertEquals("Nov/20 09:05", result)
    }
}
