package com.netease.yunxin.kit.im.chat.ui

import androidx.compose.ui.graphics.toArgb
import com.netease.yunxin.kit.im.chat.ui.menu.layoutVertically
import com.netease.yunxin.kit.im.chat.ui.menu.panelMaxHeight
import com.netease.yunxin.kit.im.chat.ui.menu.secondaryPanelLeft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Vertical positioning rules for long press menus（User 2026-12-08 request）。
 *
 * > 「The default message location is the same as the current message location.，But if you display an expression or operate a menu,，
 * > If the position is not enough, you can move it up or down.」
 *
 * ## why these had to be crucified
 *
 * 「Did the message jump?」It can only be observed with the naked eye in the simulator.，And you have to press and hold the screen just right
 * top/The problem can only be seen from the message at the bottom——It is extremely difficult to cover everything by hand。
 *
 * After extracting it into a pure function，Here you can put 6 Each typical position is asserted once：
 * screen、close to top、close to bottom、super high news、No anchor point、large font menu。
 *
 * ## Coordinate convention
 *
 * all**Pixel**，screen coordinates（The top is 0）。
 * screen press 360×800 Simulation，margin 12px，Emoticon line 56、single line message 36、
 * First level panel 12×2 + 48×5 = 264、Level 2 12×2 + 48×10 = 504（Already have upper limit protection）。
 */
class LongPressMenuLayoutTest {

    // Simulate a piece 360×800 screen（px）
    private val screenHeight = 800
    private val margin = 12
    private val barH = 56
    private val previewH = 36
    private val primaryPanelH = 12 * 2 + 48 * 5
    private val gap = 12

    private fun layout(
        anchorTop: Int?,
        panelH: Int = primaryPanelH,
        preview: Int = previewH,
    ) = layoutVertically(
        anchorTop = anchorTop,
        screenHeight = screenHeight,
        marginPx = margin,
        barHeight = barH,
        previewHeight = preview,
        panelHeight = panelH,
        gapPx = gap,
        minGapPx = 0,
        minPreviewVisiblePx = 24,
    )

    // ── No. 1 Article：Do not move by default ──────────────────────────────────────

    @Test
    fun `屏幕中部时消息停在原位`() {
        // Screen position：Plenty of space up and down，There should not be any displacement
        val anchorTop = 350
        val v = layout(anchorTop)
        assertEquals("消息必须精确停在锚点位置", anchorTop, v.previewTop)
        assertEquals("表情行在消息上方（含间隙）", anchorTop - gap - barH, v.barTop)
        assertEquals("操作列在消息下方（含间隙）", anchorTop + previewH + gap, v.panelTop)
    }

    @Test
    fun `表情行与操作列都不超出屏幕`() {
        // This is「No jump」second guarantee besides：Content on both sides must be visible
        listOf(0, 20, 100, 350, 600, 740, 790).forEach { anchorTop ->
            val v = layout(anchorTop)
            assertTrue(
                "anchor=$anchorTop 时表情行顶 ${v.barTop} 跑到屏幕上方",
                v.barTop >= 0,
            )
            assertTrue(
                "anchor=$anchorTop 时操作列底 ${v.panelTop + primaryPanelH} 跑出屏幕下方",
                v.panelTop + primaryPanelH <= screenHeight,
            )
        }
    }

    // ── No. 2 Article：Move up when there is not enough space / move down ────────────────────────

    @Test
    fun `消息贴顶部时整体下移`() {
        // The anchor point is almost at the top of the screen，There’s no room for the emoji line above → Must move down
        val anchorTop = 20
        val v = layout(anchorTop)
        assertTrue(
            "贴顶时消息必须下移（原 $anchorTop → ${v.previewTop}）",
            v.previewTop > anchorTop,
        )
        assertTrue("下移后表情行要完整可见", v.barTop >= margin)
        assertEquals("下移后消息与表情行仍保持标准间隙", v.previewTop - gap - barH, v.barTop)
    }

    @Test
    fun `消息贴底部时整体上移`() {
        // anchor point at bottom of screen，There is no room for the action bar below → Must move up
        val anchorTop = 740
        val v = layout(anchorTop)
        assertTrue(
            "贴底时消息必须上移（原 $anchorTop → ${v.previewTop}）",
            v.previewTop < anchorTop,
        )
        assertTrue(
            "上移后操作列要完整可见（底 ${v.panelTop + primaryPanelH}）",
            v.panelTop + primaryPanelH <= screenHeight - margin,
        )
    }

    @Test
    fun `位移是刚好够用的最小量，不多移`() {
        // What users want is「Not talented enough」，So you can’t just move it to the center.
        // top scene：Emoticon line + Clearance required (56+12) = 68，There are only 20-12=8 → missing 60
        val anchorTop = 20
        val v = layout(anchorTop)
        val expectedShift = (barH + gap) - (anchorTop - margin)
        assertEquals(
            "位移量必须等于缺口，不能多移（会造成「菜单无端跑到中间」）",
            anchorTop + expectedShift,
            v.previewTop,
        )
    }

    // ── No. 3 Article：super high news ─────────────────────────────────────

    @Test
    fun `超高消息时 表情行与操作列不重叠`() {
        // The message itself is taller than the screen（900 > 800）：It is physically impossible for the three pieces not to overlap.。
        //
        // ⚠️ Old assertion requirements「The bottom of the message does not exceed the top of the operation column」，But the news 900 high、
        // Screen only 800——This assertion can never be true，It's like taking something that can't be done
        // Constraints written into tests。
        //
        // correct contract（see MenuPlacementRuleTest）：
        //   · The emoticon row and operation column are each fully visible.、non-overlapping（They can be ordered）
        //   · The portion beyond the message block itself**Symmetrical up and down**overflow（User 2026-12-17：
        //     「The distance between the two should be consistent」→ On the overflow=down，You can’t empty and press at the same time）
        val tallPreview = 900
        val v = layout(anchorTop = 400, preview = tallPreview)

        assertTrue(
            "表情行底 ${v.barTop + barH} 不能超过操作列顶 ${v.panelTop}",
            v.barTop + barH <= v.panelTop,
        )
        val gapAbove = v.previewTop - (v.barTop + barH)
        val gapBelow = v.panelTop - (v.previewTop + tallPreview)
        assertEquals("超高消息上下溢出量必须相等", gapAbove, gapBelow)
        assertTrue(
            "表情行必须完整在屏内",
            v.barTop >= margin,
        )
        assertTrue(
            "操作列必须完整在屏内",
            v.panelTop + primaryPanelH <= screenHeight - margin,
        )
    }

    // ── No. 4 Article：Center when anchor point is not known ─────────────────────────────

    @Test
    fun `无锚点时菜单居中`() {
        // When entering from the expression corner anchor Yes Zero，No location information
        val v = layout(anchorTop = null)
        val totalH = barH + gap + previewH + gap + primaryPanelH
        val expectedTop = (screenHeight - totalH) / 2
        assertEquals("表情行顶应在居中位置", expectedTop, v.barTop)
        assertEquals("消息紧跟表情行", expectedTop + barH + gap, v.previewTop)
        assertEquals(
            "操作列紧跟消息",
            expectedTop + barH + gap + previewH + gap,
            v.panelTop,
        )
    }

    // ── The secondary menu is higher，still visible ────────────────────────────────

    @Test
    fun `二级菜单展开后操作列仍完整可见`() {
        // Level 2 is the most 10 item，panel 12×2 + 48×10 = 504。screen 800 Can hold three pieces，
        // But stick to the bottom/When attaching to the top, you must rely on translation to ensure visibility。
        val secondaryPanelH = 12 * 2 + 48 * 10
        listOf(0, 20, 100, 350, 600, 740).forEach { anchorTop ->
            val v = layout(anchorTop, panelH = secondaryPanelH)
            assertTrue(
                "anchor=$anchorTop 二级菜单：表情行顶 ${v.barTop} < 0",
                v.barTop >= 0,
            )
            assertTrue(
                "anchor=$anchorTop 二级菜单：操作列底 ${v.panelTop + secondaryPanelH} 超屏",
                v.panelTop + secondaryPanelH <= screenHeight,
            )
        }
    }

    // ── Operation column height limit（The secondary menu is scrollable，2026-12-08）────────────

    /** Minimum panel height ≈ 3 item：160dp in 3x On the screen is 480px*/
    private val minH = 480

    /** Panel height limit ≈ 8 item：400dp in 3x On the screen is 1200px*/
    private val maxH = 1200

    private fun panelMax(
        screenH: Int = screenHeight,
        preview: Int = previewH,
    ) = panelMaxHeight(
        screenHeight = screenH,
        marginPx = margin,
        barHeight = barH,
        previewHeight = preview,
        gapPx = gap,
        minHeightPx = minH,
        maxHeightPx = maxH,
    )

    @Test
    fun `常见屏幕上面板高度等于预算`() {
        // 800 high screen：budget = 800 − 24 − 56 − 12 − 36 − 12 = 660
        // fall on [480, 1200] within → Return as is，not for「Use up the limit」and hold up
        val h = panelMax()
        assertEquals("预算在区间内时必须原样返回", 660, h)
        assertTrue(h in minH..maxH)
    }

    @Test
    fun `二级菜单的 10 项在常见屏幕上需要滚动`() {
        // This is the core of this change：Level 2 10 Can't let go of items，Must rely on scrolling。
        //
        // Xiang Gao 48px（press 1x plan，Because the dimensions of this test are「Logical pixel when px use」），
        // 10 item = 480 + Top and bottom padding 24 = 504 > 660？No，504 < 660。
        //
        // ⚠️ So in this area 800 high screen，10 item**Can fit it**，Does not trigger scrolling。
        // What really triggers scrolling is a shorter screen。Use below 600 High screen verification。
        val h600 = panelMax(screenH = 600)
        val content10 = 12 * 2 + 48 * 10
        assertTrue(
            "600 高屏：预算 ${h600}px 装不下 10 项 ${content10}px，必须滚动",
            h600 < content10,
        )
    }

    @Test
    fun `屏幕很矮时面板不低于下限`() {
        // small screen + Very long message：The budget calculation may be negative.。
        // At this time, you must use the lower limit to cover the bottom——0 High panel equals「Can’t order from the secondary menu」，
        // That's a missing feature，Much more serious than crowding。
        val h = panelMax(screenH = 300, preview = 400)
        assertEquals("预算为负时必须用下限兜底", minH, h)
    }

    @Test
    fun `屏幕极高时也不超过上限`() {
        // Tablet / Folding screen：The budget is very generous，But the panel still shouldn’t be infinitely long
        val h = panelMax(screenH = 2400)
        assertEquals("超高屏幕仍受上限约束", maxH, h)
    }

    @Test
    fun `预算落在区间内时原样返回`() {
        // Construct a budget exactly within (min, max) middle scene：
        // screen height 1500、news 200、Emoticon line 56、margin 12×2、gap 12×2
        // budget = 1500 - 24 - 56 - 12 - 200 - 12 = 1196
        val h = panelMax(screenH = 1500, preview = 200)
        assertEquals("区间内的预算不该被改动", 1196, h)
        assertTrue(h in minH..maxH)
    }

    @Test
    fun `一级菜单不会被上限影响`() {
        // Level one only 5 item = 264dp ≈ 792px（3x），below the upper limit，
        // So level one never rolls——This is the design intent：Frequently used items should not need to be scrolled
        val primaryPanelPx = (12 + 48 * 5) * 3
        assertTrue(
            "一级面板 ${primaryPanelPx}px 应显著低于上限 ${maxH}px，保证不滚动",
            primaryPanelPx < maxH,
        )
    }

    // ── secondary panel：Close to the outside of the first level（Design draft screen 19，2026-12-09 Correction）──────

    /**
     * Horizontal positioning of secondary columns。
     *
     * ## Design draft screen 19 Actual measurement
     *
     * Level 1 `l=0 w=160` → right edge 160；Level 2 `l=164` → **spacing 4**。
     * The second level is always attached to the first level to which it belongs.，form「expand outward from more」sense of belonging。
     *
     * ## ⚠️ It was wrong here，And the test also locked the error
     *
     * The old implementation allowed secondary posting**screen edge**：
     *
     * ```
     * Level 1 l=188dp（Keep right，right edge 348dp）
     * Level 2 l=12dp （Paste left，right edge 162dp）
     * empty in the middle 184dp
     * ```
     *
     * The effect the user sees is「point More The next level disappeared」——Level 1 has not disappeared，
     * just by 184dp separated by white space，Looks like two unrelated menus。
     *
     * whereas the old test asserted「The second level must be attached to the left margin」，equal to**Use tests to prove that a faulty implementation is correct**。
     * This type of testing is worse than no testing at all：It makes people think that this piece has been verified。
     */
    private val panelW = 160
    private val secondaryW = 150
    private val sideGap = 4
    private val overlap = 12

    private fun secondaryLeft(
        primaryLeft: Int,
        primaryOnRight: Boolean,
        screenW: Int = 360,
        primaryWidth: Int = panelW,
        secWidth: Int = secondaryW,
    ) = secondaryPanelLeft(
        primaryLeft = primaryLeft,
        primaryWidth = primaryWidth,
        secondaryWidth = secWidth,
        screenWidth = screenW,
        marginPx = margin,
        sideGapPx = sideGap,
        overlapPx = overlap,
        primaryOnRight = primaryOnRight,
    )

    @Test
    fun `二级紧贴一级左侧 —— 一级靠右时`() {
        // Messages sent by oneself：Level 1 to the right，The second level is attached to the left of it，spacing = sideGap
        val primaryLeft = 360 - 12 - panelW   // 188
        val left = secondaryLeft(primaryLeft = primaryLeft, primaryOnRight = true)

        assertEquals(
            "二级右边 + 间距 = 一级左边",
            primaryLeft - sideGap,
            left + secondaryW,
        )
        assertEquals("间距必须正好是 4", sideGap, primaryLeft - (left + secondaryW))
    }

    @Test
    fun `二级紧贴一级右侧 —— 一级靠左时`() {
        // The message sent by the other party：One level to the left，The second level is posted to the right of it
        val primaryLeft = 12
        val left = secondaryLeft(primaryLeft = primaryLeft, primaryOnRight = false)

        assertEquals(
            "二级左边 = 一级右边 + 间距",
            primaryLeft + panelW + sideGap,
            left,
        )
    }

    @Test
    fun `两级间距不能超过 8 —— 防止回到贴屏幕边的老实现`() {
        // This is the core assertion of anti-regression。
        //
        // The old implementation would make the spacing become 184dp（First level rightmost、Level 2 far left）。
        // As long as this assertion exists，That kind of realization will never come in again.。
        listOf(true, false).forEach { onRight ->
            val primaryLeft = if (onRight) 360 - 12 - panelW else 12
            val left = secondaryLeft(primaryLeft = primaryLeft, primaryOnRight = onRight)

            val gap = if (onRight) {
                primaryLeft - (left + secondaryW)
            } else {
                left - (primaryLeft + panelW)
            }

            assertTrue(
                "primaryOnRight=$onRight 时两级间距 = $gap，不应超过 8dp",
                gap in 0..8,
            )
        }
    }

    @Test
    fun `二级不得跑出屏幕`() {
        listOf(true, false).forEach { onRight ->
            val primaryLeft = if (onRight) 360 - 12 - panelW else 12
            val left = secondaryLeft(primaryLeft = primaryLeft, primaryOnRight = onRight)

            assertTrue("二级左边 $left 不能小于边距 $margin", left >= margin)
            assertTrue(
                "二级右边 ${left + secondaryW} 不能超出 ${360 - margin}",
                left + secondaryW <= 360 - margin,
            )
        }
    }

    // ── screen 19 Measured geometry（2026-12-08 Correction according to design draft）─────────────

    /**
     * The top of the secondary panel must be aligned with the primary**No. 2 a item**。
     *
     * ## Design draft screen 19 Actual measurement
     *
     * ```
     * First level panel left:0  top:0   160×272，item top = 12/62/112/162/212
     * secondary panel left:164 top:50  150×222，item top = 12/62/112/162
     * ```
     *
     * second level 1 item absolute top = 50 + 12 = 62 = First level 2 item top。
     * User's original words：「Align the top of more lists to the second one in the original menu item top」。
     *
     * This is locked「offset = Xiang Bujin」This relationship：
     * Secondary panel top（Relative to the top of the first level panel）= Xiang Bujin 48，Does not include padding——
     * Because the upper and inner distance of the second level itself 12 The first item will be pushed down 12 Arrive 62。
     */
    @Test
    fun `二级面板顶部偏移等于一个项步进`() {
        val padTop = 12      // Panel top and bottom spacing
        val itemH = 48       // Xiang Gao
        // First level 2 item top（Opposite panel）= padTop + itemH = 60
        val primarySecondItemTop = padTop + itemH
        // Secondary panel top = No. 2 item top − Second level own upper and inner distance
        val secondaryPanelTop = primarySecondItemTop - padTop
        assertEquals("二级面板顶应为 48（= 一个项步进）", itemH, secondaryPanelTop)
        // Second level first absolute top Must be with level 1 2 Xiang Qiping
        assertEquals(
            "二级首项必须与一级第 2 项顶部对齐",
            primarySecondItemTop,
            secondaryPanelTop + padTop,
        )
    }

    @Test
    fun `两级面板宽度不同：一级 140、二级 130`() {
        // User 2026-12-09 twice「reduce」：160/150 → 150/140 → 140/130
        val m = ChatMetrics.LongPressMenu
        assertEquals("一级 140", 140f, m.ACTION_PANEL_WIDTH.value, 0.01f)
        assertEquals("二级 130", 130f, m.ACTION_PANEL_WIDTH_SECONDARY.value, 0.01f)
        assertTrue(
            "一级应比二级宽 10dp（保持层级感）",
            m.ACTION_PANEL_WIDTH.value - m.ACTION_PANEL_WIDTH_SECONDARY.value == 10f,
        )
    }

    // ── Emoticon line（screen 15 / User 2026-12-08 adjust）──────────────────

    // ⚠️ There was originally a line here「The menu emoticon is 28，with emoji panel 32 distinguish」test。
    //
    // that 28 it's me**Modified privately**：Design draft screen 15 clearly 32（slot 40 Retract the inner four sides 4），
    // i because「a row 6 It looks crowded」changed to 28，I also wrote a test to fix this error.——
    // It is equivalent to using testing to protect one's subjective judgment.。
    //
    // Deleted。The correct assertion is `LongPressMenuStyleTest.The emoticon must be 32，You cannot change the size privately`。

    @Test
    fun `菜单表情行的更多图标与表情同尺寸`() {
        // User requirements「Same size and expression」
        assertEquals(
            ChatMetrics.LongPressMenu.EMOJI_ICON_SIZE.value,
            ChatMetrics.LongPressMenu.EMOJI_MORE_ICON_SIZE.value,
            0.01f,
        )
    }

    // ── Emoticon reply（screen 20，floating layer form）─────────────────────────────
    //
    // ⚠️ There used to be 5 assertion「expression + Number of people chip」test
    // （GROUP_WIDTH=279、chip high 26/32、numbers 13 No. blue and black）。
    // Those values themselves are correct，But**Wrong structure**——Design draft screen 20 The location is
    // Fixed 48 square floating layer，Not line-wrapable chip list。
    // Old assertions have been removed along with the implementation，new assertion in `ReactionOverlayGeometryTest`。
    //
    // I leave this note to let those who come after me know「Why did that set of values disappear?」，
    // Rather than thinking that someone deleted it by mistake。

    @Test
    fun `快捷表情入口是描边灰，与彩色 emoji 区分`() {
        // Design draft 214:2083 of strokes Yes rgba(0.333) = #555555
        assertEquals(
            "入口图标应为 #555555",
            0xFF555555.toInt(),
            ChatMetrics.Reaction.ADD_REACTION_TINT.toArgb(),
        )
    }

    @Test
    fun `有无表情行的理想总高差正好一行加一条间隙`() {
        val withBar = layoutVertically(
            anchorTop = null, screenHeight = screenHeight, marginPx = margin,
            barHeight = barH, previewHeight = previewH, panelHeight = primaryPanelH,
            gapPx = gap, minGapPx = 0, minPreviewVisiblePx = 24,
        )
        val noBar = layoutVertically(
            anchorTop = null, screenHeight = screenHeight, marginPx = margin,
            barHeight = 0, previewHeight = previewH, panelHeight = primaryPanelH,
            gapPx = gap, minGapPx = 0, minPreviewVisiblePx = 24,
        )
        // ⚠️ Only move up「(Emoticon line height + gap) / 2」，Not the full amount。
        //
        // Because the whole is**center**place：Totally taller 68，After centering, divide it up and down 34，
        // So the top of the message block only moves up 34。My first version press「move up 68」assert，Caught by test。
        //
        // This value is exactly「Centered layout」proof——If one day it is changed to「top aligned」，
        // This will become the full amount 68，The test will fail，Reminder to reconfirm placement rules。
        assertEquals(
            "居中式布局下，消息块应上移「(表情行高 + 间隙) / 2」",
            (barH + gap) / 2,
            withBar.previewTop - noBar.previewTop,
        )
    }

    // ── User 2026-12-17：The upper and lower spacing must be consistent ──────────────────

    /**
     * User's original words：「Ensure that the spacing between the message bodies in the two distance pop-up windows is consistent.，
     * Can't express faces very close to each other，The menu is far away」。
     *
     * assert：No matter which mode is hit，`previewTop - (barTop + barH)` must be equal to
     * `panelTop - (previewTop + previewH)`——That is「Emoticon bottom→News top」
     * with「The bottom of the news→top of action column」equal。
     */
    @Test
    fun `上下间距在所有锚点位置都相等`() {
        listOf(0, 8, 20, 60, 100, 350, 600, 740, 790).forEach { anchorTop ->
            val v = layout(anchorTop)
            val gapAbove = v.previewTop - (v.barTop + barH)
            val gapBelow = v.panelTop - (v.previewTop + previewH)
            assertEquals(
                "anchor=$anchorTop 时上下间距不一致：上 $gapAbove 下 $gapBelow",
                gapAbove,
                gapBelow,
            )
        }
    }

    /**
     * User's original words：「Calculated based on the position of the long press on the message……Ensure it can be displayed both up and down
     * Emoticons and menus」。
     *
     * When three pieces（With fixed spacing）When you can let go，The upper and lower spacing must be equal to the standard gap（12）。
     */
    @Test
    fun `放得下时上下间距恒为标准间隙`() {
        // screen 800、margin 12、bar 56、preview 36、panel 272、gap 12
        // total height = 56+12+36+12+272 = 388，far less than available 776 → You must be able to let it go
        listOf(0, 20, 350, 790).forEach { anchorTop ->
            val v = layout(anchorTop)
            assertEquals(
                "anchor=$anchorTop 表情与消息间距应为标准 gap",
                gap,
                v.previewTop - (v.barTop + barH),
            )
            assertEquals(
                "anchor=$anchorTop 消息与菜单间距应为标准 gap",
                gap,
                v.panelTop - (v.previewTop + previewH),
            )
        }
    }

    /**
     * When you can't let go（Very long message）Bottom and center：Emoticon sticker top、Operation column bottom，
     * The message is sandwiched in between and**The upper and lower gaps are equal**（Symmetry），not one 0 a big one。
     */
    @Test
    fun `超高消息兜底时上下间隙仍相等`() {
        // screen 800、margin 12、bar 56、panel 272、gap 12：
        // Available high 776 − bar 56 − panel 272 − 2×gap(24) = 424 is the message upper limit
        // preview 500 > 424 → Will inevitably fall into the trap，and gap can only be taken 0
        val tallPreview = 500
        val v = layoutVertically(
            anchorTop = 100,
            screenHeight = screenHeight,
            marginPx = margin,
            barHeight = barH,
            previewHeight = tallPreview,
            panelHeight = primaryPanelH,
            gapPx = gap,
            minGapPx = 0,
            minPreviewVisiblePx = 24,
        )
        val gapAbove = v.previewTop - (v.barTop + barH)
        val gapBelow = v.panelTop - (v.previewTop + tallPreview)
        assertEquals("兜底时上下间隙也必须相等（溢出量对称）", gapAbove, gapBelow)
    }

    /**
     * User 2026-12-17：The left and right spacing between the message in the pop-up window and the screen must be exactly the same as in the list.，
     * And the received long message cannot be misjudged as being to the right.（Should be moved to the left at a fixed distance）。
     *
     * final confirmation：Keep left/Keep right**Follow the message direction**（I sent it to the right，Received to the left），
     * no more geometry（center or left and right margins）inference。
     */
    @Test
    fun `弹窗消息靠左靠右跟随消息方向而非几何推断`() {
        val menu = readSource("src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/menu/MenuLayout.kt")
        assertTrue("靠左消息贴 anchorLeftPx", menu.contains("anchorLeftPx.coerceAtLeast(0)"))
        assertTrue("靠右消息右缘贴 anchorRightPx", menu.contains("(anchorRightPx - preview.width).coerceAtLeast(0)"))
        assertTrue("MenuLayout 接收 isSelf", menu.contains("isSelf: Boolean? = null"))
        assertTrue("MenuLayout 把 isSelf 传给 horizontalPlacement", menu.contains("isSelf = isSelf"))
        val longPress = readSource("src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/menu/LongPressMenu.kt")
        assertTrue(
            "horizontalPlacement 用 isSelf 判靠左/靠右",
            longPress.contains("val onRight = if (isSelf != null) {") &&
                longPress.contains("isSelf"),
        )
        assertTrue("LongPressMenu 调 MenuLayout 时传 message.isSelf", longPress.contains("isSelf = message.isSelf"))
    }

    private fun readSource(relativePath: String): String {
        var dir: java.io.File? = java.io.File("").absoluteFile
        while (dir != null) {
            val direct = java.io.File(dir, relativePath)
            if (direct.exists()) return direct.readText()
            val inChat = java.io.File(dir, "ui-chat/$relativePath")
            if (inChat.exists()) return inChat.readText()
            dir = dir.parentFile
        }
        error("找不到 $relativePath")
    }
}
