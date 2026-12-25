/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.chatcore.util.formatDurationClock
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Time format of video playback page。
 *
 * ## Why should this be tested?
 *
 * Play page `0:07 / 1:23` This kind of text changes very quickly（every 200ms once），
 * Once the format is wrong（For example `0:7` Less zero padding、or `1:60` carry error），
 * Users will see it immediately but it will be difficult for developers to detect it by scanning it with the naked eye.。
 *
 * especially **60 second carry**：put 60 Seconds are displayed as `0:60` instead of `1:00`
 * This format is the most classic bug。
 */
class PlaybackTimeTest {

    @Test
    fun `零秒显示 0 冒号 00`() {
        assertEquals("0:00", formatDurationClock(0L))
    }

    @Test
    fun `个位秒数补零`() {
        // 7 seconds must be 0:07 instead of 0:7
        assertEquals("0:07", formatDurationClock(7_000L))
    }

    @Test
    fun `两位数秒数不补零`() {
        assertEquals("0:59", formatDurationClock(59_000L))
    }

    @Test
    fun `60 秒进位成 1 分 0 秒`() {
        // The most classic mistake：displayed as 0:60
        assertEquals("1:00", formatDurationClock(60_000L))
    }

    @Test
    fun `超过一分钟`() {
        assertEquals("1:23", formatDurationClock(83_000L))
    }

    @Test
    fun `超过十分钟仍正确`() {
        assertEquals("12:05", formatDurationClock(725_000L))
    }

    @Test
    fun `毫秒部分被截断而不是四舍五入`() {
        // 7.9 seconds should be displayed 0:07（broadcast to 7.9 The progress is still poor in seconds 0.1 Arrive in seconds 8）
        assertEquals("0:07", formatDurationClock(7_900L))
    }

    @Test
    fun `负数不崩且显示 0 秒`() {
        // MediaPlayer May return under abnormal conditions -1 location
        assertEquals("0:00", formatDurationClock(-1L))
    }
}
