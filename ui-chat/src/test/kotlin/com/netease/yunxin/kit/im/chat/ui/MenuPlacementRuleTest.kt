package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.im.chat.ui.menu.MenuPlacementMode
import com.netease.yunxin.kit.im.chat.ui.menu.layoutVertically
import com.netease.yunxin.kit.im.chat.ui.menu.secondaryPanelTop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * long press menu**popup location rules**（2026-12-09 design）。
 *
 * ## Why do we need a dedicated set of tests?
 *
 * The pop-up position of the menu is 4 situation，But**Only one is often seen**（message on screen）。
 * The remaining three（Message top / Stick to the bottom / super high）Appears only at specific scroll positions，
 * It is basically untouchable during hand testing.——Wait until users complain「Menu blocks messages」「Can’t order from menu」
 * Just discovered，The price is too high。
 *
 * So put 4 Each mode asserts：Enter anchor point → Expectation pattern → Desired coordinates。
 *
 * ## Screen and size conventions（px）
 *
 * ```
 * screen height 800          ← Simulation 360×800 small screen，Comparing design drafts 874 More stringent
 * margin 12
 * Emoticon line 56          ← Design draft 56
 * single line message 36
 * First level panel 272       ← 12×2 + 5×48 + 4×2（Design draft screen 15）
 * secondary panel 222       ← 12×2 + 4×48 + 3×2（Design draft screen 19）
 * gap 12            ← Standard gap between three pieces
 * Minimum gap 4
 * ```
 *
 * ## three kinds「Enough or not」The formula of
 *
 * ```
 * need top = Emoticon line + gap           = 56 + 12 = 68
 * Need below = gap + Operation column            = 12 + 272 = 284
 * Available above = anchorTop − margin
 * Available below = screen height − margin − (anchorTop + News high)
 * ```
 */
class MenuPlacementRuleTest {

    private val screenH = 800
    private val margin = 12
    private val barH = 56
    private val previewH = 36
    private val panelH = 272
    private val gap = 12
    private val minGap = 4
    private val minPreviewVisible = 8

    private fun layout(anchorTop: Int?, preview: Int = previewH, panel: Int = panelH) =
        layoutVertically(
            anchorTop = anchorTop,
            screenHeight = screenH,
            marginPx = margin,
            barHeight = barH,
            previewHeight = preview,
            panelHeight = panel,
            gapPx = gap,
            minGapPx = minGap,
            minPreviewVisiblePx = minPreviewVisible,
        )

    // ══ mode 1 · in situ ═══════════════════════════════════════

    @Test
    fun `消息在屏幕中部 —— 原位不动`() {
        // Available above 300−12=288 ≥ 68 ✔  Available below 800−12−336=452 ≥ 284 ✔
        val v = layout(300)

        assertEquals("应命中原位", MenuPlacementMode.InPlace, v.mode)
        assertEquals("消息必须停在锚点原位", 300, v.previewTop)
        assertEquals("表情行 = 300 − 12 − 56", 232, v.barTop)
        assertEquals("操作列 = 300 + 36 + 12", 348, v.panelTop)
    }

    @Test
    fun `原位模式下 三块互不重叠`() {
        val v = layout(300)
        assertTrue(
            "表情行底 (${v.barTop + barH}) 必须 ≤ 消息顶 (${v.previewTop})",
            v.barTop + barH <= v.previewTop,
        )
        assertTrue(
            "消息底 (${v.previewTop + previewH}) 必须 ≤ 操作列顶 (${v.panelTop})",
            v.previewTop + previewH <= v.panelTop,
        )
    }

    // ══ mode 2 · close downward（message at top）══════════════════════════

    @Test
    fun `消息贴屏幕顶部 —— 整体下移补上方`() {
        // anchorTop=30：Available above 18 < 68 → missing 50
        val v = layout(30)

        assertEquals("应命中下移", MenuPlacementMode.ShiftDown, v.mode)
        assertEquals("下移缺口 = 68−18 = 50", 80, v.previewTop)
        assertEquals("表情行贴到边距", margin, v.barTop)
    }

    @Test
    fun `下移后 表情行不能出屏`() {
        for (top in listOf(0, 5, 20, 40, 67)) {
            val v = layout(top)
            assertTrue(
                "anchorTop=$top 时表情行顶 ${v.barTop} 不得小于边距 $margin",
                v.barTop >= margin,
            )
        }
    }

    // ══ mode 3 · Close upward（message at bottom）══════════════════════════

    @Test
    fun `消息贴输入栏 —— 整体上移补下方`() {
        // anchorTop=700：Available below 800−12−736=52 < 284 → missing 232
        val v = layout(700)

        assertEquals("应命中上移", MenuPlacementMode.ShiftUp, v.mode)
        assertEquals("上移缺口 = 284−52 = 232", 700 - 232, v.previewTop)
        assertEquals("操作列底贴到边距", screenH - margin, v.panelTop + panelH)
    }

    @Test
    fun `底部消息是最高频场景 必须保证操作列完整可见`() {
        // IM The one that the user presses and longs here is usually the one that has just been received./Just sent message，They are attached to the input fields。
        // This is the most common problem、Also the most commonly seen situation。
        for (top in listOf(600, 660, 700, 740)) {
            val v = layout(top)
            assertTrue(
                "anchorTop=$top 时操作列底 ${v.panelTop + panelH} 不得超出 ${screenH - margin}",
                v.panelTop + panelH <= screenH - margin,
            )
        }
    }

    // ══ mode 4 · Compression（super high news / small screen）═══════════════════════

    @Test
    fun `超长消息 —— 表情行贴顶 操作列贴底`() {
        // news 600 high（Available zones are only 776），Can't fit physically
        val v = layout(200, preview = 600)

        assertEquals("应命中压缩", MenuPlacementMode.Compressed, v.mode)
        assertEquals("表情行贴顶边距", margin, v.barTop)
        assertEquals(
            "操作列贴底边距",
            screenH - margin,
            v.panelTop + panelH,
        )
    }

    @Test
    fun `压缩模式 可点区域优先于消息原位`() {
        // Sacrificing order when there is not enough space：Emoticon line > message block。
        // It is acceptable if the news is cut（Users can scroll to see），
        // Emoticon line/The operation column is cut and the function is missing.。
        val v = layout(200, preview = 600)

        assertTrue("表情行必须完整可见", v.barTop >= margin)
        assertTrue(
            "操作列必须完整可见",
            v.panelTop + panelH <= screenH - margin,
        )
        // User 2026-12-17：The upper and lower spacing must be consistent → Super high message symmetric overflow，
        // No more requests「The message is sandwiched between the emoticon row and the action column」。
        val gapAbove = v.previewTop - (v.barTop + barH)
        val gapBelow = v.panelTop - (v.previewTop + 600)
        assertEquals("压缩模式下上下间距一致", gapAbove, gapBelow)
    }

    // ══ No anchor point ══════════════════════════════════════════════

    @Test
    fun `不知道消息位置时 —— 整体居中`() {
        val v = layout(null)
        assertEquals("无锚点视为压缩模式", MenuPlacementMode.Compressed, v.mode)

        // When there is no anchor point, the ideal total height can be installed → The three pieces are centered as a whole
        val total = barH + gap + previewH + gap + panelH
        val expectedTop = (screenH - total) / 2
        assertEquals("整体居中", expectedTop, v.barTop)

        // When centered, none of the three blocks should appear on the screen.
        assertTrue("表情行在屏内", v.barTop >= margin)
        assertTrue(
            "操作列在屏内",
            v.panelTop + panelH <= screenH - margin,
        )
    }

    // ══ Emoticon row hidden ══════════════════════════════════════════

    @Test
    fun `表情行隐藏时 上方不需要留空间`() {
        // When expanding the full expression panel emojiBar pass null，Measured 0 high
        val v = layoutVertically(
            anchorTop = margin,      // snug to the top，But no space is needed above
            screenHeight = screenH,
            marginPx = margin,
            barHeight = 0,
            previewHeight = previewH,
            panelHeight = panelH,
            gapPx = gap,
            minGapPx = minGap,
            minPreviewVisiblePx = minPreviewVisible,
        )
        assertEquals("无表情行时应能原位（上方需求为 0）", MenuPlacementMode.InPlace, v.mode)
        assertEquals("消息停在锚点", margin, v.previewTop)
    }

    // ══ secondary panel：Align top 2 item ═════════════════════════════

    @Test
    fun `二级顶部对齐一级第 2 项 —— 设计稿屏19`() {
        // screen 19 Actual measurement：Level 1 160×272 @ t=0，Level 2 150×222 @ t=50
        // first level item2 Top = 12(inner distance) + 48(Xiang Gao) + 2(spacing) = 62
        // Secondary panel top = 62 − 12(self distance) = 50
        val actual = secondaryPanelTop(
            primaryPanelTop = 0,
            itemHeight = 48,
            itemGap = 2,
            secondaryHeight = 222,
            screenHeight = 874,
            marginPx = 12,
        )
        assertEquals("设计稿实测 t=50", 50, actual)

        // Second level first top（+12 inner distance）should be equal to the first level 2 Top of item
        assertEquals(
            "二级首项顶 = 一级第2项顶",
            12 + 48 + 2,
            actual + 12,
        )
    }

    @Test
    fun `二级 6 项时不向上长 不压消息`() {
        // ⚠️ This is the core of anti-regression。
        //
        // old「Align bottom edge」Implemented in Level 2 6 item（high 322 > Level 1 272）calculated in time
        // top = 272 − 322 = −50，grow upward 50dp Press the message area。
        // User screenshots confirmed this phenomenon。
        val primaryTop = 400
        val secondaryH6 = 12 * 2 + 6 * 48 + 5 * 2   // 322
        val actual = secondaryPanelTop(
            primaryPanelTop = primaryTop,
            itemHeight = 48,
            itemGap = 2,
            secondaryHeight = secondaryH6,
            screenHeight = 1200,
            marginPx = 12,
        )

        assertEquals(
            "二级顶部 = 一级顶部 + 50（第2项偏移），与项数无关",
            primaryTop + 50,
            actual,
        )
        assertTrue(
            "二级顶 ($actual) 不得高于一级顶 ($primaryTop)——否则压到消息区",
            actual >= primaryTop,
        )
    }

    @Test
    fun `二级顶部位置与二级高度无关`() {
        // Definition of top alignment：How to change the number of secondary terms，Its starting position does not move。
        val top = 300
        val heights = listOf(222, 272, 322, 400)
        val results = heights.map { h ->
            secondaryPanelTop(
                primaryPanelTop = top,
                itemHeight = 48,
                itemGap = 2,
                secondaryHeight = h,
                screenHeight = 1600,
                marginPx = 12,
            )
        }
        assertTrue(
            "不同高度算出的 top 应完全相同，实际 $results",
            results.all { it == results.first() },
        )
        assertEquals("应等于一级顶 + 50", top + 50, results.first())
    }

    @Test
    fun `二级超高时 顶边不得超出下边界`() {
        // The lower limit is required ≤ upper limit，Otherwise coerceIn Throw IllegalArgumentException
        val actual = secondaryPanelTop(
            primaryPanelTop = 100,
            itemHeight = 48,
            itemGap = 2,
            secondaryHeight = 900,
            screenHeight = 800,
            marginPx = 12,
        )
        assertEquals("超高时退化为贴顶边距", 12, actual)
    }
}
