package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.im.chat.ui.bubble.formatDuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Test of Speech Bubble Width Formula。
 *
 * ## algorithm（2026-12-07 User redefinition）
 *
 * User's original words：
 * > 「The only anchor point of the design draft 7 seconds = 278 Locked，approx. 8 Reach the upper limit in seconds。
 * >  The design draft is just to give you a display UI，Not business logic。
 * >  Now set a minimum width that can display the time button wave according to the element we want to display.，
 * >  Then calculate the length of different durations in proportion to the maximum and minimum width.。」
 *
 * ```
 * t = clamp(seconds / 60, 0, 1)      // 60 seconds = Recording limit，as full scale
 * width = MIN + (MAX - MIN) × t
 * ```
 *
 * - `MIN = 118dp`：Can fit it「play button 32 + 4 root waveform 24 + duration 22 + Two places gap 16 + inner distance 24」
 * - `MAX = bubbleMaxWidth()`：Same upper limit as text bubble，Does not overflow the screen
 *
 * ## Why is it necessary to test
 *
 * Width is the only dimension calculated from data。The formula is wrong and the performance is「All voices are equally wide」
 * or「Long voice overflows the screen」，I can’t tell from the screenshot whether it’s the formula or the data that’s wrong.。
 */
class AudioWidthTest {

    /** Common screen（402dp）The maximum width of the lower text bubble ≈ 329*/
    private val wideMax = 330f

    /** Native narrow screen（361dp）down ≈ 290.6*/
    private val narrowMax = 290.6f

    /** minimum value，with ChatMetrics Be consistent*/
    private val min = ChatMetrics.Media.AUDIO_MIN_WIDTH.value

    private fun width(durationMs: Long, maxWidth: Float = wideMax): Float =
        ChatMetrics.Media.audioWidth(durationMs, maxWidth.dp()).value

    private fun Float.dp() = androidx.compose.ui.unit.Dp(this)

    // ─────────────────────────────────────────────
    // both ends
    // ─────────────────────────────────────────────

    @Test
    fun `最短语音取最小宽`() {
        // 1 seconds（even 0）must be the minimum width——
        // No matter how narrow it is, it won’t fit「play button + waveform + duration」
        assertEquals(min, width(0), 0.01f)
        assertEquals(min, width(500), 0.01f)
        assertEquals(min, width(1_000), 0.01f)
    }

    @Test
    fun `满刻度语音取最大宽`() {
        // 60 Seconds is the upper limit of recording，should map exactly to the maximum width
        val expected = wideMax * ChatMetrics.Media.AUDIO_MAX_WIDTH_RATIO
        assertEquals(expected, width(60_000), 0.5f)
    }

    @Test
    fun `超过满刻度仍封顶`() {
        // Theoretically it cannot be recorded 60 more than seconds，But it cannot overflow when the data is abnormal.
        val capped = width(60_000)
        assertEquals(capped, width(120_000), 0.01f)
        assertEquals(capped, width(600_000), 0.01f)
    }

    // ─────────────────────────────────────────────
    // scale mapping（The core of this change）
    // ─────────────────────────────────────────────

    /**
     * **Key use cases**：Intermediate values must be placed proportionally，Rather than capping it early。
     *
     * The old implementation started with「7 seconds = 278」Inverse solution slope，8 Reach the upper limit in seconds，20 seconds and 60 seconds wide。
     * Under the new algorithm 30 The second should be exactly at the midpoint。
     */
    @Test
    fun `30秒落在最小与最大之间`() {
        val max = wideMax * ChatMetrics.Media.AUDIO_MAX_WIDTH_RATIO
        val mid = width(30_000)
        // Normalization is (seconds-1)/(60-1)：30 seconds → 29/59 ≈ 0.4915，near midpoint
        val t = (30f - 1f) / (60f - 1f)
        val expected = min + (max - min) * t
        assertEquals("30 秒应按 (秒-1)/(60-1) 的比例落位", expected, mid, 0.6f)
        assertTrue("必须明显大于最小宽", mid > min + 10f)
        assertTrue("必须明显小于最大宽", mid < max - 10f)
    }

    /**
     * Long speech is required**Discriminative**——This is the direct reason for replacing the old algorithm。
     *
     * old algorithm 10s / 30s / 60s All the same width。
     */
    @Test
    fun `长语音之间仍有宽度差异`() {
        val at10 = width(10_000)
        val at30 = width(30_000)
        val at60 = width(60_000)
        assertTrue("10s($at10) 应窄于 30s($at30)", at10 < at30 - 1f)
        assertTrue("30s($at30) 应窄于 60s($at60)", at30 < at60 - 1f)
    }

    @Test
    fun `宽度随时长单调不减`() {
        var previous = 0f
        for (seconds in 0..70) {
            val current = width(seconds * 1000L)
            assert(current >= previous) { "第 $seconds 秒宽度 $current 小于上一档 $previous" }
            previous = current
        }
    }

    @Test
    fun `亚秒四舍五入到最近秒`() {
        // 4.4 seconds → 4 seconds；4.6 seconds → 5 seconds
        assertEquals(width(4_000), width(4_400), 0.01f)
        assertEquals(width(5_000), width(4_600), 0.01f)
    }

    // ─────────────────────────────────────────────
    // The upper limit follows the screen width
    // ─────────────────────────────────────────────

    /**
     * The cap really works（not hardcoded）。
     *
     * Different upper limits for the same duration → Different results。
     */
    @Test
    fun `上限跟随传入值`() {
        val wide = width(60_000, maxWidth = 400f)
        val narrow = width(60_000, maxWidth = 200f)
        assertTrue("宽上限($wide) 应大于窄上限($narrow)", wide > narrow + 1f)
    }

    /**
     * The full-scale speech on a narrow screen must not exceed `bubbleMaxWidth()`。
     *
     * This is 2026-12-07 The one that was repaired bug：Old implementation hardcoded 327dp，
     * on this machine 361dp Wider than maximum text bubble on screen（290.6）Still wide 36dp。
     */
    @Test
    fun `窄屏不溢出文本气泡最大宽`() {
        for (seconds in 0..600) {
            val w = width(seconds * 1000L, maxWidth = narrowMax)
            assert(w <= narrowMax + 0.01f) { "$seconds s 宽度 $w 超过上限 $narrowMax" }
            assert(w >= min - 0.01f) { "$seconds s 宽度 $w 小于下限 $min" }
        }
    }

    /** Extremely narrow screen（The upper limit is less than the minimum value）degenerates to the minimum width when，Cannot calculate negative numbers*/
    @Test
    fun `上限小于最小值时退化为最小宽`() {
        assertEquals(min, width(60_000, maxWidth = 50f), 0.01f)
    }
}

/**
 * Duration formatted test。
 *
 * Design draft screen 16/17 The speech bubble says `0:07` This kind of `m:ss` Format。
 * （The old project is `12s`，Different from this project——Design drafts are given priority。）
 */
class AudioDurationFormatTest {

    @Test
    fun formatsAsMinuteColonSecond() {
        assertEquals("0:07", formatDuration(7_000))
        assertEquals("0:59", formatDuration(59_000))
        assertEquals("1:00", formatDuration(60_000))
        assertEquals("1:23", formatDuration(83_000))
    }

    @Test
    fun secondsArePaddedToTwoDigits() {
        // key：5 seconds must be 0:05，Can't be 0:5
        assertEquals("0:05", formatDuration(5_000))
        assertEquals("1:05", formatDuration(65_000))
    }

    /**
     * Rounding，And it is consistent with the width algorithm caliber。
     *
     * For width algorithm `(ms + 500) / 1000`，Display must also be rounded；
     * Otherwise it will appear「show 0:04、Width press 5 Count in seconds」self-contradiction。
     */
    @Test
    fun roundsToNearestSecond() {
        assertEquals("4.4 秒 → 0:04", "0:04", formatDuration(4_400))
        assertEquals("4.6 秒 → 0:05", "0:05", formatDuration(4_600))
    }

    /**
     * Take the minimum value 1 seconds，Don't show `0:00`。
     *
     * old project `updateTime`：`if (seconds <= 0) seconds = 1`。
     */
    @Test
    fun zeroAndNegativeClampToOneSecond() {
        assertEquals("1 秒", "0:01", formatDuration(0))
        assertEquals("负值", "0:01", formatDuration(-1_000))
        assertEquals("100 毫秒", "0:01", formatDuration(100))
    }

    @Test
    fun longAudioUsesHourFormat() {
        assertEquals("1:00:00", formatDuration(3_600_000))
        assertEquals("2:03:04", formatDuration(7_384_000))
    }
}
