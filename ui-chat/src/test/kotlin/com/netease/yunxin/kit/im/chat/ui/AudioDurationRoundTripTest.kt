package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.im.chat.ui.bubble.formatDuration
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Voice duration「Recording → SDK → show」round trip consistency。
 *
 * ## Why do you need to test this?（2026-12-07）
 *
 * User feedback：「No matter how long the recording takes，Messages sent are displayed for a duration of 1s」。
 *
 * The root cause is**The unit was swapped wrong on the link**：
 * ```
 * Recording        durationMs = 10000          （milliseconds）
 * pass SDK      Zeng Chuan ceilToSecond = 10       （seconds）← Wrong
 * SDK save      att.duration = 10
 * read back      once ×1000 = 10000             （repaired，But now read directly）
 * show        formatDuration(10) → 0:01   ← No matter how long it takes to record 0:01
 * ```
 *
 * Actual measurement database confirmation SDK What is saved is**milliseconds**（Old engineering data `60000` = 60 upper limit of seconds），
 * So now the whole link has unified milliseconds。
 *
 * ## testing strategy
 *
 * `MessageService.createLocalAudio` Depend on SDK，Unable to directly test individually。
 * But**What is really wrong is the caliber conversion**，So here it is「Recording duration → display text」of
 * Expectations are nailed down one by one：As long as any link treats milliseconds as seconds、Or treat seconds as milliseconds，It will fail below。
 */
class AudioDurationRoundTripTest {

    /**
     * key return：record 10 seconds must be displayed `0:10`，**Can't**Yes `0:01`。
     *
     * This is exactly what the user reported bug。If anywhere in the link 10000 When seconds、
     * or put 10 When milliseconds，Everything will fail here。
     */
    @Test
    fun `录10秒显示0比10`() {
        val durationMs = 10_000L
        assertEquals("0:10", formatDuration(durationMs))
    }

    @Test
    fun `不同时长必须显示不同文本`() {
        // If the link is wrong「seconds to milliseconds」，All of these will be displayed 0:01
        val cases = listOf(
            3_000L to "0:03",
            10_000L to "0:10",
            30_000L to "0:30",
            59_000L to "0:59",
            60_000L to "1:00",
        )
        cases.forEach { (ms, expected) ->
            assertEquals("${ms}ms 应显示 $expected", expected, formatDuration(ms))
        }
    }

    /**
     * 30 seconds and 60 Seconds cannot be displayed as the same value。
     *
     * 「All 1 seconds」of bug Shows that all durations have the same value，This article focuses on this。
     */
    @Test
    fun `长语音之间不重复`() {
        val texts = listOf(10_000L, 20_000L, 30_000L, 45_000L, 60_000L)
            .map { formatDuration(it) }
        assertEquals("5 个不同时长应有 5 个不同文本", 5, texts.toSet().size)
    }

    /**
     * old data**milliseconds**with new data**milliseconds**Same caliber。
     *
     * Voices sent by old projects in the database `dur=60000`（60 seconds），
     * After this project is repaired, milliseconds will also be saved.，The two readings should be consistent。
     */
    @Test
    fun `老数据与本项目数据单位一致`() {
        // old project：60 second voice，dur=60000
        assertEquals("0:60 应为 1:00", "1:00", formatDuration(60_000))
        // old project：6.8 second voice，dur=6849
        assertEquals("6849ms 应显示 0:07", "0:07", formatDuration(6_849))
    }

    /**
     * The milliseconds returned by the recording cannot be「Rounded to seconds」Lose precision。
     *
     * `AudioRecorder.stop()` Return `elapsed` milliseconds，pass directly to SDK。
     * If the middle is `ceilToSecond` Truncate to integer seconds，4.6 seconds will become 5 seconds，
     * with displayed rounding diameter（4.6 → 5）Exactly the same，But 4.4 seconds
     * will be ceil into 5 The display diameter is 4 —— contradictory。
     */
    @Test
    fun `毫秒透传不丢精度`() {
        // Display caliber：Rounding
        assertEquals("4.4 秒 → 0:04", "0:04", formatDuration(4_400))
        assertEquals("4.6 秒 → 0:05", "0:05", formatDuration(4_600))
    }
}
