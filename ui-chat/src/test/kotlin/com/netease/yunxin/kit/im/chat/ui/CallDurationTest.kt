package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.im.chat.ui.list.formatCallDuration
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Call duration formatting。
 *
 * old project `ChatUtils.formatCallTime`：Insufficient 1 hours `mm:ss`，Otherwise `h:mm:ss`。
 * This copy will be displayed directly in the bubble，If the format is wrong, users can see it at a glance.。
 */
class CallDurationTest {

    @Test
    fun `不足一分钟`() {
        assertEquals("00:05", formatCallDuration(5_000L))
    }

    @Test
    fun `分秒`() {
        assertEquals("01:23", formatCallDuration(83_000L))
    }

    @Test
    fun `刚满一分钟`() {
        assertEquals("01:00", formatCallDuration(60_000L))
    }

    @Test
    fun `跨小时`() {
        assertEquals("1:02:03", formatCallDuration(3_723_000L))
    }

    @Test
    fun `零时长`() {
        assertEquals("00:00", formatCallDuration(0L))
    }

    @Test
    fun `负值不崩`() {
        assertEquals("00:00", formatCallDuration(-1000L))
    }

    @Test
    fun `毫秒被截断不进位`() {
        assertEquals("00:01", formatCallDuration(1_999L))
    }
}
