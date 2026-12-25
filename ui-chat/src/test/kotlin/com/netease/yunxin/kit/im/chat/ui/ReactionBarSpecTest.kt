package com.netease.yunxin.kit.im.chat.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * in message list**Expression reply display bar**（ReactionBar）Specifications。
 *
 * ## Source of specifications for this round（2026-12-10）
 *
 * Design draft Ardot `753225557995443` node `341:5315` → `341:5393;341:3456` "Emoji"。
 *
 * | item | value | Source |
 * |---|---|---|
 * | expression | 18 | RECTANGLE `w/h = 18` |
 * | chip padding | 4（four sides） | `padding {l:4,r:4,t:4,b:4}` |
 * | icon↔numbers | 4 | Row `gap = 4` |
 * | chip spacing | 4 | Emoji container `gap = 4` |
 * | rounded corners | full circle | `cornerRadius = 20` ≥ high/2 |
 * | background color | `#EFF1F4` | fills |
 * | Stroke | `#FFFFFF` 1dp | strokes |
 * | move up | 12 | Emoji container `y = -12` |
 *
 * ## product decisions（non-design draft）
 *
 * - **I clicked → stroke turns blue**（Design draft 12 a chip Identical styles，No such state）
 * - **100 and above display 99+**
 * - **Line wrap all flattened**，No folding or adding「+N」
 * - **The first position fixed is「Quickly add emoticons」entrance**
 *
 * ## Why does this test change with specifications?
 *
 * 2026-12-09 The old caliber is「16dp icon + move up 1/3 height」；The new manuscript is changed to
 * 「18dp + move up 12」。Specification variation testing must be synchronized，Otherwise the test becomes
 * 「lock old value」hindrance rather than protection。
 */
class ReactionBarSpecTest {

    private val m = ChatMetrics.ReactionBar

    // ══ Size（Design draft 341:5412）══════════════════════════════

    @Test
    fun `快捷表情入口图标保持 18dp`() {
        assertEquals(
            "快捷表情入口尺寸保持 18dp",
            18f,
            m.EMOJI_SIZE.value,
            0.01f,
        )
        assertEquals("消息气泡下方只缩小表情本体为14dp", 14f, m.BUBBLE_EMOJI_SIZE.value, 0.01f)
    }

    @Test
    fun `chip 内容内距 2dp 四边`() {
        // User 2026-12-11：「The top, bottom, left and right spacing between the icon and text and the background is set to2dp」
        // This is**visual spacing**（icon → inner edge of border），No padding the original value of。
        assertEquals("内容内距 2dp", 2f, m.CONTENT_PADDING.value, 0.01f)
    }

    @Test
    fun `内容 padding 必须含边框留白 否则内容会盖住边框`() {
        // ⚠️ regression test（User 2026-12-11：「Background size and borders are not adjusted，Overlay emoticon appears」）
        //
        // border（white 1dp + blue 1.5dp）Draw on the inside of the container。padding only give 2dp time，
        // The icon will push up against the border or even cover it。
        //
        // This test is**Production indicators** CONTENT_PADDING_WITH_BORDER，
        // Someone changed it back to naked CONTENT_PADDING will fail。
        assertEquals(
            "padding = 2 + 白框 1 + 蓝框 1 = 4",
            4f,
            m.CONTENT_PADDING_WITH_BORDER.value,
            0.01f,
        )
    }

    @Test
    fun `chip 最小高度必须把边框留白算进来`() {
        // The height of the outer frame is still 18dp chip icon calculation；The icon in the bubble shrinks without changing the outer frame。
        assertEquals(
            "chip 最小高度 26（含边框留白）",
            26f,
            m.CHIP_MIN_HEIGHT.value,
            0.01f,
        )
    }

    @Test
    fun `图标到边框内沿的视觉间距应为 2dp`() {
        // padding(4) - border(1 + 1) = 2dp ← This is what users want「2dp」
        val borderTotal = m.ITEM_STROKE_WIDTH.value + m.SELF_STROKE.value
        assertEquals(
            "视觉间距 2dp",
            2f,
            m.CONTENT_PADDING_WITH_BORDER.value - borderTotal,
            0.01f,
        )
    }

    @Test
    fun `chip 最小高度必须大于内容高 否则内容溢出`() {
        // The most direct overflow judgment：The minimum height of the container must be higher than the bare content to allow for border space
        val bareContent = m.EMOJI_SIZE.value + m.CONTENT_PADDING.value * 2
        assertTrue(
            "chip 最小高 ${m.CHIP_MIN_HEIGHT.value} 必须 > 裸内容高 $bareContent",
            m.CHIP_MIN_HEIGHT.value > bareContent,
        )
    }

    @Test
    fun `单个表情 chip 最小宽度等于高度 保持圆形`() {
        assertEquals(m.CHIP_MIN_HEIGHT.value, m.CHIP_MIN_WIDTH.value, 0.01f)
    }

    @Test
    fun `我点过的蓝色内描边与默认白色外描边同宽`() {
        assertEquals(1f, m.SELF_STROKE.value, 0.01f)
        assertEquals(1f, m.ITEM_STROKE_WIDTH.value, 0.01f)
    }

    @Test
    fun `chip 间距 4dp`() {
        assertEquals("设计稿 Emoji 容器 gap = 4", 4f, m.ITEM_GAP.value, 0.01f)
    }

    @Test
    fun `图标与数字间距 4dp`() {
        assertEquals("设计稿 chip 内部 Row gap = 4", 4f, m.COUNT_GAP.value, 0.01f)
    }

    @Test
    fun `圆角 50 percent 即全圆`() {
        assertEquals(
            "设计稿 cornerRadius 20 大于等于高的一半，等价于全圆",
            50,
            m.ITEM_PERCENT_CORNER,
        )
    }

    // ══ location（Design draft Emoji container y = -12）══════════════════

    @Test
    fun `整体上移 12dp`() {
        assertEquals(
            "设计稿 Emoji 容器 y = -12",
            12f,
            m.LIFT.value,
            0.01f,
        )
    }

    @Test
    fun `上移量小于 chip 高度`() {
        val chipH = m.CONTENT_PADDING.value * 2 + m.EMOJI_SIZE.value
        assertTrue(
            "上移 12 应小于 chip 高 $chipH，否则整块跑到气泡里",
            m.LIFT.value < chipH,
        )
    }

    @Test
    fun `上移后仍有约一半露在气泡外`() {
        val chipH = m.CONTENT_PADDING.value * 2 + m.EMOJI_SIZE.value
        val outside = chipH - m.LIFT.value
        assertTrue(
            "露在气泡外的部分应大于 0，实际 $outside",
            outside > 0f,
        )
    }

    // ══ counting format（User 2026-12-10：100 and above display 99+）═════

    @Test
    fun `计数上限 99`() {
        assertEquals("用户要求 100 及以上显示 99+", 99, m.COUNT_MAX)
    }

    // ══ Copywriting specifications（User 2026-12-09 decision making，unchanged）══════════════

    @Test
    fun `计数字号 11sp`() {
        assertEquals("老工程 countTextSizeSp = 11", 11, m.COUNT_FONT_SIZE)
    }
}
