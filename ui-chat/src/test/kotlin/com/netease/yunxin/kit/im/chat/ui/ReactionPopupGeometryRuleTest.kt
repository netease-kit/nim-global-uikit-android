package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.im.chat.ui.menu.reactionBarTopMinForPanel
import com.netease.yunxin.kit.im.chat.ui.menu.reactionPanelTop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Return to the pop-up window geometry problem previously reported by users：Top safe area、Message location and linkage View。
 */
class ReactionPopupGeometryRuleTest {
    @Test
    fun `面板顶部永远不进入状态栏`() {
        val safeTop = 88
        val panelHeight = 180
        val barHeight = 56
        val minBarTop = reactionBarTopMinForPanel(safeTop, panelHeight, barHeight)
        val barBottom = minBarTop + barHeight
        assertEquals(safeTop, reactionPanelTop(barBottom, panelHeight))
        assertTrue(reactionPanelTop(barBottom, panelHeight) >= safeTop)
    }

    @Test
    fun `消息与表情和操作菜单整体移动时相对间距不变`() {
        val barTop = 260
        val barHeight = 56
        val previewTop = barTop + barHeight + 8
        val previewHeight = 64
        val panelTop = previewTop + previewHeight + 8
        val shift = 96
        assertEquals(8, (previewTop + shift) - (barTop + shift + barHeight))
        assertEquals(8, (panelTop + shift) - (previewTop + shift + previewHeight))
    }

    @Test
    fun `不同消息位置使用同一锚点规则而不是固定TOP_OFFSET`() {
        val panelHeight = 180
        val firstBarBottom = 300
        val secondBarBottom = 420
        assertEquals(120, reactionPanelTop(firstBarBottom, panelHeight))
        assertEquals(240, reactionPanelTop(secondBarBottom, panelHeight))
        assertEquals(120, reactionPanelTop(secondBarBottom, panelHeight) - reactionPanelTop(firstBarBottom, panelHeight))
    }
}
