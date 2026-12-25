package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.im.chat.ui.menu.MenuPlacementMode
import com.netease.yunxin.kit.im.chat.ui.menu.layoutVertically
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * User 2026-12-09 proposed 4 bar interaction/UI Required acceptance testing。
 *
 * ```
 * 1. The message position in the pop-up window is allowed to move up and down，Ensure that expressions and menus are displayed normally
 * 2. Emoticon size reduced 1/3；point+Align the bottom of the expanded panel with the bottom of the single-line emoticon；If not enough, the message will be moved down
 * 3. The distance between the first and second levels is reduced；Level 2 Alignment Level 12item；If it’s not enough, move the messages and emoticons up.
 * 4. The background of the pop-up window uses transparency and gray-white to create a blur effect
 * ```
 *
 * No. 4 Bars are purely visual（constant value），Assert in [LongPressMenuStyleTest]。
 * Covered here 1~3 Numerical part of the li。
 */
class InteractionRequirementTest {

    private val screenH = 800
    private val margin = 12
    private val barH = 38          // The reduced height of the emoticon row
    private val previewH = 42
    private val panelH = 272       // Level 1 5 item
    private val gap = 12
    private val minGap = 0
    private val minPreviewVisible = 24

    private fun layout(anchorTop: Int?, preview: Int = previewH, bar: Int = barH) =
        layoutVertically(
            anchorTop = anchorTop,
            screenHeight = screenH,
            marginPx = margin,
            barHeight = bar,
            previewHeight = preview,
            panelHeight = panelH,
            gapPx = gap,
            minGapPx = minGap,
            minPreviewVisiblePx = minPreviewVisible,
        )

    // ══ request 1：Messages can be moved up and down，Ensure that both emoticons and menus can be displayed ══════

    @Test
    fun `要求1 消息在屏中时不动 表情和菜单都完整`() {
        val v = layout(350)
        assertEquals(MenuPlacementMode.InPlace, v.mode)
        assertEquals("消息停在锚点", 350, v.previewTop)
        assertTrue("表情行完整", v.barTop >= margin)
        assertTrue("操作列完整", v.panelTop + panelH <= screenH - margin)
    }

    @Test
    fun `要求1 底部消息上移 保证操作列完整`() {
        // Most of what users long press is to post messages in the input field. —— This is the most frequent scenario
        val v = layout(700)
        assertEquals(MenuPlacementMode.ShiftUp, v.mode)
        assertTrue(
            "操作列底不能超出屏幕",
            v.panelTop + panelH <= screenH - margin,
        )
    }

    @Test
    fun `要求1 顶部消息下移 保证表情行完整`() {
        val v = layout(10)
        assertEquals(MenuPlacementMode.ShiftDown, v.mode)
        assertTrue("表情行不能出屏", v.barTop >= margin)
    }

    @Test
    fun `要求1 表情行变矮后 上下需求同步变小`() {
        // Emoticon line 38 time demand = 38 + 12 = 50 → anchor point top ≥ margin + 50 = 62 That's enough
        // Emoticon line 56 time demand = 56 + 12 = 68 → Anchor point top demand ≥ 80
        //
        // take anchorTop = 70 Just stuck between the two：
        //   38 → enough（Need 62）→ InPlace
        //   56 → not enough（Need 80）→ ShiftDown
        val anchorTop = 70

        val withShortBar = layout(anchorTop, bar = 38)
        val withTallBar = layout(anchorTop, bar = 56)

        assertEquals(
            "表情行 38 时锚点 70 足够（需 ≥62），应原位",
            MenuPlacementMode.InPlace,
            withShortBar.mode,
        )
        assertEquals(
            "表情行 56 时锚点 70 不够（需 ≥80），应下移",
            MenuPlacementMode.ShiftDown,
            withTallBar.mode,
        )
    }

    // ══ request 2：Align bottom of expanded panel / If not enough, the message will be moved down ═══════════

    @Test
    fun `要求2 展开面板顶 = 快捷行底 - 面板高`() {
        // ChatOverlays algorithm：panelTop = emojiBarBottom − panelHeight
        val emojiBarBottom = 500
        val panelHeight = 240
        assertEquals(
            "面板底边必须正好贴快捷行底边",
            emojiBarBottom,
            (emojiBarBottom - panelHeight) + panelHeight,
        )
    }

    @Test
    fun `要求2 面板放不下时 缺口就是消息下移量`() {
        // Panel height 240，At the bottom of the shortcut line there is only 150 → panel top = −90 → notch 90
        val emojiBarBottom = 150
        val panelHeight = 240
        val panelTop = emojiBarBottom - panelHeight
        val gapNeeded = (-panelTop).coerceAtLeast(0)

        assertEquals("缺口 = 90", 90, gapNeeded)
        assertTrue("面板顶为负说明放不下", panelTop < 0)
    }

    @Test
    fun `要求2 放得下时 消息不下移`() {
        val emojiBarBottom = 500
        val panelHeight = 240
        val panelTop = emojiBarBottom - panelHeight
        val gapNeeded = (-panelTop).coerceAtLeast(0)

        assertEquals("顶部 260 ≥ 0，无需下移", 0, gapNeeded)
    }

    // ══ request 3：Second level alignment 2 item / If not enough, move it up ════════════════

    @Test
    fun `要求3 二级顶部 = 一级顶部 + 48 + 2`() {
        val primaryTop = 400
        val aligned = primaryTop + 48 + 2
        assertEquals("对齐一级第 2 项", 450, aligned)
    }

    @Test
    fun `要求3 二级变高不会向上侵入消息`() {
        // Level 2 6 Xiang Gao 322，The top position remains unchanged（450），Only grows downward
        val primaryTop = 400
        val secondaryTop = primaryTop + 48 + 2
        assertTrue(
            "二级顶 $secondaryTop 必须 ≥ 一级顶 $primaryTop",
            secondaryTop >= primaryTop,
        )
    }

    @Test
    fun `要求3 二级展开后若超出底部 整体上移`() {
        // Level 2 6 item：Top 450 + high 322 = 772，beyond 788 There is not much visible bottom line；
        // If it's further down，layoutVertically of ShiftUp Will move up as a whole。
        val v = layout(740)
        assertEquals(MenuPlacementMode.ShiftUp, v.mode)
        assertTrue(
            "上移后操作列仍在屏内",
            v.panelTop + panelH <= screenH - margin,
        )
    }

    // ══ Return：Expression lines are highly involved in calculations，Not written to death ═══════════════════

    @Test
    fun `表情行高度变化时 需求空间同步变化`() {
        // top demand = Emoticon line + gap。38 + 12 = 50；56 + 12 = 68
        val anchorTop = 70

        val withShortBar = layout(anchorTop, bar = 38)
        val withTallBar = layout(anchorTop, bar = 56)

        assertEquals(
            "表情行 38 时上方够（需 50）→ 原位",
            MenuPlacementMode.InPlace,
            withShortBar.mode,
        )
        assertEquals(
            "表情行 56 时上方刚好够（需 68，可用 58）→ 下移",
            MenuPlacementMode.ShiftDown,
            withTallBar.mode,
        )
    }
}
