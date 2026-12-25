package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.im.chat.ui.list.countText
import com.netease.yunxin.kit.im.chat.ui.list.shouldShowCount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Expression reply**Number display rules**。
 *
 * User 2026-12-11：
 * > 「reply emoticon，The rule for displaying numbers is that the quantity is greater than1Only need to show」
 *
 * 1 Numbers are not displayed for human time（Just leave the expression）——Cleaner interface，Also and Telegram / Feishu agrees。
 */
class ReactionCountDisplayTest {

    @Test
    fun `1 人不显示数字`() {
        assertFalse(shouldShowCount(1))
    }

    @Test
    fun `2 人开始显示`() {
        assertTrue(shouldShowCount(2))
    }

    @Test
    fun `0 人不显示（理论上不会出现）`() {
        assertFalse(shouldShowCount(0))
    }

    @Test
    fun `负数也不显示`() {
        assertFalse(shouldShowCount(-1))
    }

    @Test
    fun `大于上限显示 99+`() {
        assertEquals("99+", countText(100))
        assertEquals("99+", countText(1000))
    }

    @Test
    fun `上限内原样输出`() {
        assertEquals("2", countText(2))
        assertEquals("99", countText(99))
    }
}
