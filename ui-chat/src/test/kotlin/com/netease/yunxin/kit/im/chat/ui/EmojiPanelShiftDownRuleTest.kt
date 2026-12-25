package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.im.chat.ui.menu.accumulateEmojiShiftDown
import com.netease.yunxin.kit.im.chat.ui.menu.emojiPanelShiftDown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 「The expansion of the emoticon panel results in insufficient space above it. → Move down as a whole，No rebound when folded」rule test。
 *
 * User 2026-12-17 set rules：
 *
 * > 「When clicking More in the emoticon box to expand the list，Calculate whether the area above is sufficient，
 * >  If it’s not enough, move the whole thing down to ensure there’s enough space for the expression list above.，If you retract it later, just keep the position unchanged.」
 *
 * formula：`panelTop = Bottom edge of emoticon bar − Panel height`；`panelTop < 0` time gap = `-panelTop`，
 * whole floating layer（Emoticon bar / news / Operation panel）Move gap value down。
 */
class EmojiPanelShiftDownRuleTest {

    // 360×800 Small screen simulation（px），High press on the panel 180dp take 180
    private val panelH = 180

    @Test
    fun `上方空间足够时不下移`() {
        // Bottom edge of emoticon bar 300 → panel top = 300 − 180 = 120 ≥ 0，Can let it go
        assertEquals(0, emojiPanelShiftDown(barBottomPx = 300, panelHeightPx = panelH, expanded = true))
    }

    @Test
    fun `上方空间不足时下移缺口值`() {
        // Bottom edge of emoticon bar 100 → panel top = 100 − 180 = −80 → notch 80
        assertEquals(80, emojiPanelShiftDown(barBottomPx = 100, panelHeightPx = panelH, expanded = true))
    }

    @Test
    fun `面板收起时不下移`() {
        assertEquals(0, emojiPanelShiftDown(barBottomPx = 100, panelHeightPx = panelH, expanded = false))
    }

    @Test
    fun `表情条底边未知时不计算`() {
        assertEquals(0, emojiPanelShiftDown(barBottomPx = 0, panelHeightPx = panelH, expanded = true))
    }

    @Test
    fun `展开后下移量累计且只增不减`() {
        // Gap when unfolded 80 → cumulative 80
        val afterExpand = accumulateEmojiShiftDown(
            accumulatedPx = 0,
            barBottomPx = 100,
            panelHeightPx = panelH,
            expanded = true,
        )
        assertEquals(80, afterExpand)

        // After retracting（expanded=false）must be maintained 80，Can't rebound
        val afterCollapse = accumulateEmojiShiftDown(
            accumulatedPx = 80,
            barBottomPx = 100,
            panelHeightPx = panelH,
            expanded = false,
        )
        assertEquals("收起后保持位置不变", 80, afterCollapse)

        // Expand again with a larger gap → Take the larger value and accumulate it
        val afterSecondExpand = accumulateEmojiShiftDown(
            accumulatedPx = 80,
            barBottomPx = 40,
            panelHeightPx = panelH,
            expanded = true,
        )
        assertEquals(140, afterSecondExpand)
    }

    @Test
    fun `累计量不会因为后续缺口变小而减少`() {
        val result = accumulateEmojiShiftDown(
            accumulatedPx = 120,
            barBottomPx = 300, // notch 0
            panelHeightPx = panelH,
            expanded = true,
        )
        assertEquals(120, result)
    }

    @Test
    fun `下移后保证面板完整落在屏幕内`() {
        val barBottom = 100
        val gap = emojiPanelShiftDown(barBottom, panelH, expanded = true)
        val panelTopAfterShift = barBottom - panelH + gap
        assertTrue("面板顶应 ≥ 0，实际 $panelTopAfterShift", panelTopAfterShift >= 0)
        assertEquals("下移量正好补齐缺口", 0, panelTopAfterShift)
    }
}
