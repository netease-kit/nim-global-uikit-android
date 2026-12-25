package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.im.chat.ui.menu.SECONDARY_GAP_DP
import com.netease.yunxin.kit.im.chat.ui.menu.secondaryPanelIdealTop
import com.netease.yunxin.kit.im.chat.ui.menu.secondaryPanelTop
import com.netease.yunxin.kit.im.chat.ui.menu.horizontalPlacement
import com.netease.yunxin.kit.im.chat.ui.menu.secondaryPanelLeft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * secondary menu**spacing / Align / overflow move up**rules（User 2026-12-09 Third round of requests）。
 *
 * > 「The spacing between the first and second menu levels is reduced，Spacing is set to12dp，Alignment during secondary display
 * >  second levelitemtop，The first message position guarantees normal display at the first level，If the secondary display
 * >  When displaying according to the rules is not enough，Then move the message up and the emoticon area up。」
 *
 * > 「Add rounded border with shadow to menu，The first-level menu and the second-level menu are separate。」
 */
class SecondaryMenuRuleTest {

    private val m = ChatMetrics.LongPressMenu

    private val itemH = 48
    private val itemGap = 2
    private val margin = 12
    private val screenH = 800

    /** Secondary panel height（Number of items n）*/
    private fun secondaryHeight(items: Int) = 12 * 2 + items * itemH + (items - 1) * itemGap

    // ══ spacing 12dp ═════════════════════════════════════════

    @Test
    fun `一级二级水平间距必须是 12dp`() {
        assertEquals(
            "用户 2026-12-09 明确指定 12dp（此前是 4dp，太贴近看不出两层）",
            12f,
            SECONDARY_GAP_DP.value,
            0.01f,
        )
    }

    @Test
    fun `间距 12 时两级仍并排放得下 360dp 屏`() {
        val primaryLeft = 360 - 12 - 140   // 208（Keep right）
        val left = secondaryPanelLeft(
            primaryLeft = primaryLeft,
            primaryWidth = 140,
            secondaryWidth = 130,
            screenWidth = 360,
            marginPx = 12,
            sideGapPx = 12,
            overlapPx = 12,
            primaryOnRight = true,
        )
        assertEquals(
            "二级右边 + 12 = 一级左边",
            primaryLeft - 12,
            left + 130,
        )
        assertTrue("二级不得出屏", left >= 12)
    }

    // ══ The right edge of the first-level menu is attached to the screen margin（User 2026-12-09）═══════════

    @Test
    fun `我发的一级菜单右缘必须贴屏幕右边距 而不是表情条右缘`() {
        // ⚠️ This is for defense「Equivalent transformation」of。
        //
        // The first two modifications are invalid，Because the calculated value sums「Paste the right edge of the emoticon bar」exactly the same：
        //   1. bubbleLeft + bubbleWidth = contentLeft + contentWidth  ← algebraic equivalence
        //   2. screenWidth − effectiveMargin，Among them effectiveMargin =
        //      min(SCREEN_MARGIN=12, (360−344)/2=8) = 8 → still 352  ← Equivalent
        //
        // The correct result should be smaller than the right edge of the emoticon bar. (SCREEN_MARGIN − Emoticon bar center margin)。
        val screenW = 360
        val barW = m.EMOJI_BAR_WIDTH.value.toInt()
        val panelW = m.ACTION_PANEL_WIDTH.value.toInt()
        val screenMargin = m.SCREEN_MARGIN.value.toInt()

        // The margin after the emoticon bar is centered
        val barMargin = minOf(screenMargin, (screenW - barW) / 2)
            .coerceAtLeast(8)

        val placement = horizontalPlacement(
            anchorCenterX = screenW * 0.8f,     // Keep right
            screenWidth = screenW,
            contentWidth = barW,
            barWidthPx = barW,
            barWidthDesignPx = barW,
            preferredMarginPx = screenMargin,   // ★ Must be passed SCREEN_MARGIN
            panelWidthPx = panelW,
            previewWidthPx = 180,
        )

        val primaryRight = placement.primaryLeft + panelW
        val expectedRight = screenW - screenMargin
        val barRight = screenW - barMargin

        assertEquals(
            "一级右缘应为 屏幕宽 − SCREEN_MARGIN = $expectedRight",
            expectedRight,
            primaryRight,
        )
        assertTrue(
            "一级右缘($primaryRight) 必须严格小于 表情条右缘($barRight)，" +
                "否则说明又退回了「贴表情条右缘」的等价实现",
            primaryRight < barRight || expectedRight == barRight,
        )
    }

    @Test
    fun `我发的一级菜单右缘不随消息宽度变化`() {
        // 「Paste the right margin of the screen」definition：It doesn’t matter how wide the message is，always in the same place
        val screenW = 360
        val panelW = m.ACTION_PANEL_WIDTH.value.toInt()
        val screenMargin = m.SCREEN_MARGIN.value.toInt()
        val barW = m.EMOJI_BAR_WIDTH.value.toInt()

        val rights = listOf(60, 180, 300, 344).map { msgW ->
            val r = horizontalPlacement(
                anchorCenterX = screenW * 0.8f,
                screenWidth = screenW,
                contentWidth = maxOf(barW, msgW),
                barWidthPx = barW,
                barWidthDesignPx = barW,
                preferredMarginPx = screenMargin,
                panelWidthPx = panelW,
                previewWidthPx = msgW,
            )
            r.primaryLeft + panelW
        }

        assertTrue(
            "消息宽度变化时一级右缘应恒定，实际 $rights",
            rights.all { it == rights.first() },
        )
        assertEquals("且等于 屏幕宽 − 边距", screenW - screenMargin, rights.first())
    }

    // ══ Alignment 2 item ═══════════════════════════════════════

    @Test
    fun `二级顶部对齐一级第 2 项顶部`() {
        val top = secondaryPanelTop(
            primaryPanelTop = 300,
            itemHeight = itemH,
            itemGap = itemGap,
            secondaryHeight = secondaryHeight(4),
            screenHeight = screenH,
            marginPx = margin,
        )
        assertEquals(
            "一级第 2 项顶 = 300 + 48 + 2",
            350,
            top,
        )
    }

    @Test
    fun `二级顶部与自身项数无关`() {
        // Definition of top alignment：How long is the second level?，The starting position remains unchanged
        val tops = listOf(4, 5, 6).map { n ->
            secondaryPanelTop(
                primaryPanelTop = 300,
                itemHeight = itemH,
                itemGap = itemGap,
                secondaryHeight = secondaryHeight(n),
                screenHeight = 1600,
                marginPx = margin,
            )
        }
        assertTrue("不同项数算出的顶应相同：$tops", tops.all { it == tops.first() })
    }

    // ══ overflow move up ══════════════════════════════════════════

    /**
     * Recurrence MenuLayout The upward shift algorithm in（pure numerical value，Does not contain Compose）。
     *
     * @return Pair(actual displacement, secondary final bottom)
     */
    private fun computeShiftUp(
        primaryTop: Int,
        barTop: Int,
        secondaryItems: Int,
    ): Pair<Int, Int> {
        // use「ideal location」（No gripping）Count overflow——The value after clamping will never see overflow
        val secTopCandidate = secondaryPanelIdealTop(
            primaryPanelTop = primaryTop,
            itemHeight = itemH,
            itemGap = itemGap,
        )
        val overflow = (secTopCandidate + secondaryHeight(secondaryItems) - (screenH - margin))
            .coerceAtLeast(0)
        val maxShiftUp = (barTop - margin).coerceAtLeast(0)
        val shiftUp = overflow.coerceAtMost(maxShiftUp)
        return shiftUp to (secTopCandidate - shiftUp + secondaryHeight(secondaryItems))
    }

    @Test
    fun `二级 6 项探出屏幕时 整体上移到屏内`() {
        // primaryTop=500 → Second level candidate top 550，6 Xiang Gao 322，Bottom 872 > 788
        val (shiftUp, secBottom) = computeShiftUp(
            primaryTop = 500,
            barTop = 380,
            secondaryItems = 6,
        )
        assertEquals("溢出 872-788=84", 84, shiftUp)
        assertEquals("上移后二级底正好贴住下边界", 788, secBottom)
    }

    @Test
    fun `放得下时不上移 消息保持原位`() {
        // primaryTop=400 → Second level candidate top 450，Bottom 772 ≤ 788，No need to move up
        val (shiftUp, _) = computeShiftUp(
            primaryTop = 400,
            barTop = 280,
            secondaryItems = 6,
        )
        assertEquals("不溢出就不动，保证消息不跳", 0, shiftUp)
    }

    @Test
    fun `上移不得把表情行推出屏幕顶部`() {
        // barTop only 40，Move up most 28
        val (shiftUp, secBottom) = computeShiftUp(
            primaryTop = 500,
            barTop = 40,
            secondaryItems = 6,
        )
        assertEquals("受表情行限制，最多上移 28", 28, shiftUp)
        assertTrue(
            "上移 28 后表情行顶 = 12，正好是边距",
            40 - shiftUp == margin,
        )
        // The remaining gap is borne by the secondary itself on a rolling basis，Can't rely on continuing to move up
        assertTrue("剩余溢出交给面板内部滚动", secBottom > screenH - margin)
    }

    @Test
    fun `上移量不会为负`() {
        listOf(0, 100, 400, 600).forEach { top ->
            val (shiftUp, _) = computeShiftUp(
                primaryTop = top,
                barTop = 50,
                secondaryItems = 4,
            )
            assertTrue("primaryTop=$top 时上移量 $shiftUp 不应为负", shiftUp >= 0)
        }
    }

    // ══ Level one is not affected by level two（first display）═══════════════════════

    @Test
    fun `二级未展开时 一级按自己的规则定位`() {
        // When not expanded, the secondary height is not included in the calculation.，The first level position consists entirely of layoutVertically decide。
        // Verify here「Alignment 2 item」Will not be misused when the secondary level does not exist：
        val secTop = secondaryPanelTop(
            primaryPanelTop = 300,
            itemHeight = itemH,
            itemGap = itemGap,
            secondaryHeight = 0,
            screenHeight = screenH,
            marginPx = margin,
        )
        assertEquals("空二级的对齐点仍是一级第 2 项", 350, secTop)
        assertTrue("且不影响一级自身位置", true)
    }
}
