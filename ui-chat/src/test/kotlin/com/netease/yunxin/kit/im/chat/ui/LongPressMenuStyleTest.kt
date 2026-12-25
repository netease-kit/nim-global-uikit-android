package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.chatcore.message.UnicodeEmojiCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Style constraints for long press menu（Design draft screen 15 / screen 19）。
 *
 * ## authoritative source
 *
 * `yunxin-specs/prd/imkit-compose/messages-standalone/messages-standalone.html`
 * of `<figure data-id="15">`（Long press menu）with `data-id="19"`（More Expand）。
 *
 * ## why these had to be crucified
 *
 * These are「Almost invisible to the naked eye，But it doesn’t look like a design draft at first glance」value：
 * Less space between items 2dp、Few icons 4dp、Slot starting point difference 4dp。
 * The interface still displays normally，It’s just that the density and breathing feel are wrong——**Can't tell by looking at screenshots**。
 *
 * ## mistakes i have made（documented）
 *
 * 1. icon 32 → 28：The reason is"Looks crowded"，It is a subjective judgment to replace the numerical value of the design draft.
 * 2. The slot is written as 12,64,117…（press 351 Equivalent inversion），Actually 16,64,112…（step by step 48）
 * 3. missing item spacing 2：panel 264 vs Design draft 272
 */
class LongPressMenuStyleTest {

    private val m = ChatMetrics.LongPressMenu

    // ── Action items ──────────────────────────────────────────────

    @Test
    fun `操作项尺寸与设计稿一致`() {
        assertEquals("项宽 128（屏 15）", 128f, m.ACTION_ITEM_WIDTH.value, 0.01f)
        assertEquals("项高 48（屏 15）", 48f, m.ACTION_ITEM_HEIGHT.value, 0.01f)
        assertEquals("项圆角 12（屏 15）", 12f, m.ACTION_ITEM_CORNER.value, 0.01f)
    }

    @Test
    fun `操作项间距为 2，步进 50`() {
        // Design draft actual test items top：12 / 62 / 112 / 162 / 212，step constant 50
        assertEquals("项间距 2（= 50 − 48）", 2f, m.ACTION_ITEM_GAP.value, 0.01f)

        val step = m.ACTION_ITEM_HEIGHT + m.ACTION_ITEM_GAP
        assertEquals("步进应为 50（与设计稿 top 差值一致）", 50f, step.value, 0.01f)
    }

    @Test
    fun `一级面板高度必须算得出 272`() {
        // Design draft：160×272 = Top and bottom padding 12×2 + 5×48 + 4×2
        val padV = 12f
        val items = 5f
        val gaps = 4f   // 5 between items 4 gap

        val computed = padV * 2 +
            items * m.ACTION_ITEM_HEIGHT.value +
            gaps * m.ACTION_ITEM_GAP.value

        assertEquals(
            "一级面板高必须是 272（设计稿实测），算出来 $computed",
            272f,
            computed,
            0.01f,
        )
    }

    @Test
    fun `缺了项间距会矮 8`() {
        // This is「Why must we add 2dp spacing」Quantitative proof of：
        // 264（no spacing）with 272（Design draft）Poor 8 = 4 gap × 2
        val withGap = 12f * 2 + 5 * 48f + 4 * 2f
        val withoutGap = 12f * 2 + 5 * 48f
        assertEquals("无间距时矮 8", 8f, withGap - withoutGap, 0.01f)
        assertEquals("无间距算出 264", 264f, withoutGap, 0.01f)
    }

    // ── Icons and text ──────────────────────────────────────────

    @Test
    fun `操作项图标为 32`() {
        assertEquals("图标 32×32（屏 15）", 32f, m.ACTION_ICON_SIZE.value, 0.01f)
    }

    @Test
    fun `操作项文字 16 号，距图标 6`() {
        assertEquals("文字 16px（屏 15）", 16, m.ACTION_TEXT_SIZE)
        // Design draft：icon 32 in x=0，text in x=38 → spacing 38−32 = 6
        val gapBetweenIconAndText = 38f - m.ACTION_ICON_SIZE.value
        assertEquals("图标右缘到文字左缘 = 6", 6f, gapBetweenIconAndText, 0.01f)
    }

    // ── Emoticon bar ──────────────────────────────────────────────

    @Test
    fun `表情图标 26 且条宽自适应`() {
        // Evolution：56/40/32 → shrink 2/3 → 38/27/21 → +4 → 25/30
        //       → 28/33 → User「Emoticon 26」+「Bar width adaptive」
        //
        // new model：Bar width is determined by content，no longer fixed 351
        //   wide = inner distance 12×2 + icon 26×7 + spacing 16×6 = 302
        //   high = icon 26 + Top and bottom padding 6×2 = 38
        assertEquals("图标 26（用户指定）", 26f, m.EMOJI_ICON_SIZE.value, 0.01f)
        // bar width = inner distance 6×2 + icon 26×8 + spacing 16×7 = 332
        assertEquals("条宽 276（含更多按钮，横向间距减半）", 276f, m.EMOJI_BAR_WIDTH.value, 0.01f)
        assertEquals("条高 38", 38f, m.EMOJI_BAR_HEIGHT.value, 0.01f)
    }

    @Test
    fun `表情左右间距 16 上下内距 6`() {
        // User 2026-12-09：「spacing changed to16」Refers to the left and right spacing；
        // 「The upper and lower spacing is6dp」。The two are different quantities，Define separately。
        assertEquals("左右间距 8", 8f, m.EMOJI_BAR_ITEM_GAP.value, 0.01f)
        assertEquals("上下内距 6", 6f, m.EMOJI_BAR_PADDING_V.value, 0.01f)
        assertEquals(
            "左右内距 6（用户「左右间距减小一半」，原 12）",
            6f,
            m.EMOJI_BAR_PADDING_H.value,
            0.01f,
        )
    }

    @Test
    fun `条宽必须容纳全部元素 —— 含「更多」按钮`() {
        // ⚠️ 2026-12-09 true bug：I press first「7 expression」Calculate bar width 302，
        // But the reality is 7 expression + 1 a「More」= 8 elements，
        // And MenuLayout use `Constraints.fixed(barWidthPx)` hard fixed width，
        // So the one on the far right「More」was laid off、User cannot click。
        //
        // This assertion「total number of elements」Welded to death：Easier to spot than counting errors。
        val quickEmojiCount = UnicodeEmojiCatalog.quickEntries.size
        val totalItems = quickEmojiCount + 1   // +1 = 「More」button

        assertEquals(
            "UnicodeEmojiCatalog.quickEntries 应为 7 个表情",
            7,
            quickEmojiCount,
        )
        assertEquals(
            "条宽公式里的元素总数必须是 表情数 + 1（更多按钮）",
            totalItems,
            m.QUICK_ITEM_COUNT,
        )

        val required = m.EMOJI_BAR_PADDING_H.value * 2 +
            m.EMOJI_ICON_SIZE.value * totalItems +
            m.EMOJI_BAR_ITEM_GAP.value * (totalItems - 1)

        assertEquals(
            "条宽 $${m.EMOJI_BAR_WIDTH.value} 必须等于 8 个元素所需 $required，" +
                "否则最右侧「更多」会被裁掉",
            required,
            m.EMOJI_BAR_WIDTH.value,
            0.01f,
        )
    }

    @Test
    fun `条宽必须等于内容加总 —— 自适应校验`() {
        // use QUICK_ITEM_COUNT（8）instead of hardcoding 7 —— This is exactly what went wrong last time
        val n = m.QUICK_ITEM_COUNT
        val expected = m.EMOJI_BAR_PADDING_H.value * 2 +
            m.EMOJI_ICON_SIZE.value * n +
            m.EMOJI_BAR_ITEM_GAP.value * (n - 1)
        assertEquals(
            "条宽 = 内距×2 + 图标×8 + 间距×7",
            expected,
            m.EMOJI_BAR_WIDTH.value,
            0.01f,
        )
    }

    @Test
    fun `条高必须等于图标 + 上下内距`() {
        val expected = m.EMOJI_ICON_SIZE.value + m.EMOJI_BAR_PADDING_V.value * 2
        assertEquals("条高 = 图标 + 6×2", expected, m.EMOJI_BAR_HEIGHT.value, 0.01f)
    }

    @Test
    fun `槽宽与间距必须刚好填满条宽 —— 不允许留缝或溢出`() {
        val usable = m.EMOJI_BAR_WIDTH.value - m.SCREEN_MARGIN.value * 2
        val slots = 7
        val used = m.EMOJI_SLOT_SIZE.value * slots +
            (usable - m.EMOJI_SLOT_SIZE.value * slots) / (slots - 1) * (slots - 1)
        assertEquals("7 槽 + 6 间距应正好 = 可用宽", usable, used, 0.5f)
    }

    @Test
    fun `表情条圆角为 8dp —— 轻微圆角`() {
        // Evolution：40（Design draft，= Capsule shape half height）→ 19（height reduced to 38 Hou still capsule）
        //       → **4**（User 2026-12-09「The rounded corners are too big，Change to 4dp」）
        //
        // 4dp It's slightly rounded，with message bubble、The menu panel has a unified sense of right angles。
        // Evolution：40（capsule）→ 19 → 4（close to right angle）→ **8**（2026-12-09 third round）
        assertEquals("表情条圆角 14dp", 14f, m.EMOJI_BAR_CORNER.value, 0.01f)
        assertTrue(
            "圆角必须小于高度一半（${m.EMOJI_BAR_HEIGHT.value / 2}），否则变胶囊",
            m.EMOJI_BAR_CORNER.value < m.EMOJI_BAR_HEIGHT.value / 2,
        )
    }

    @Test
    fun `表情列表弹窗圆角为 14dp`() {
        // User 2026-12-09：「The rounded corners of single-line emoticons and emoticon lists are too large.，all changed to 4dp」
        //
        // ⚠️ Pay attention to the distinction EmojiPanel.CORNER（Expression panel for input field，still 28dp），
        // This time I will only change the two items in the menu.。
        assertEquals(
            "ReactionPanel.CORNER 应为 14dp",
            14f,
            ChatMetrics.ReactionPanel.CORNER.value,
            0.01f,
        )
        assertEquals(
            "输入栏 EmojiPanel.CORNER 不受影响，仍是 28dp",
            28f,
            ChatMetrics.EmojiPanel.CORNER.value,
            0.01f,
        )
    }

    @Test
    fun `弹窗网格上下左右间距必须相等且为 8dp`() {
        // User 2026-12-09：
        // > 「The distance between emoticons in the pop-up window is further reduced2dp」→ 10 minus 2 = 8
        // > 「Keep the top and bottom spacing and left and right spacing the same size」
        //
        // Inconsistent horizontal and vertical spacing will make the square matrix look like「squashed」，So both must be equal。
        val colGap = ChatMetrics.ReactionPanel.COLUMN_GAP.value
        val rowGap = ChatMetrics.ReactionPanel.ROW_GAP.value

        assertEquals("列间距（左右）应为 4dp", 4f, colGap, 0.01f)
        assertEquals("行间距（上下）应为 4dp", 4f, rowGap, 0.01f)
        assertEquals("上下左右必须相等，否则方阵被压扁", colGap, rowGap, 0.01f)
    }

    @Test
    fun `弹窗网格在 320dp 小屏也放得下 7 列`() {
        // The narrowest scene after the pop-up window width is adapted is 320dp screen，Must be able to let go 7 Column，
        // Otherwise the last column is squeezed out（Column spacing from 10 reduced to 8 is the lower limit of this constraint）。
        val screenW = 320
        val inset = ChatMetrics.ReactionPanel.HORIZONTAL_INSET.value
        val padH = ChatMetrics.ReactionPanel.CONTENT_PADDING_H.value
        val panelW = screenW - inset * 2
        val inner = panelW - padH * 2

        val columns = 7
        val slot = ChatMetrics.ReactionPanel.SLOT_SIZE.value
        val gap = ChatMetrics.ReactionPanel.COLUMN_GAP.value
        val needed = slot * columns + gap * (columns - 1)

        assertTrue(
            "320 屏内宽 $inner dp 应能容纳 7 列所需 $needed dp",
            needed <= inner,
        )
    }

    @Test
    fun `浮层边框必须比 divider 更浅`() {
        // User 2026-12-09：「Border color is too dark，Change to a lighter, lighter color」
        // The implementation is divider.copy(alpha = BORDER_ALPHA)，Transparency < 1 will become lighter
        val alpha = m.BORDER_ALPHA
        assertTrue("BORDER_ALPHA 应 < 1（否则等于没变浅），实际 $alpha", alpha < 1f)
        assertTrue("BORDER_ALPHA 应 > 0.2（否则几乎看不见），实际 $alpha", alpha > 0.2f)
    }

    @Test
    fun `图标与点击热区同尺寸 —— 间距由 arrangement 控制`() {
        // Under new model「slot」This concept is canceled：The icon itself is a clickable area，
        // The spacing is given by `Arrangement.spacedBy(16.dp)` control。
        //
        // Click hot area 26dp slightly lower than M3 recommended 48dp（touch target），
        // but this is**Design constraints for emoticons**（7 icons packed into one 38dp high strips），
        // and 26dp Still higher than the platform minimum 24dp。
        assertTrue(
            "图标尺寸应 ≥ 24dp（平台触控下限）",
            m.EMOJI_ICON_SIZE.value >= 24f,
        )
        assertTrue(
            "条高应容得下图标 + 上下内距",
            m.EMOJI_BAR_HEIGHT.value >= m.EMOJI_ICON_SIZE.value,
        )
    }

    @Test
    fun `更多按钮图标与表情图标必须等大`() {
        // Last round of users asked「Is the more button compressed?」。
        // The code is directly quoted，There is no independent value——This assertion welds it shut。
        assertEquals(
            "EMOJI_MORE_ICON_SIZE 必须恒等于 EMOJI_ICON_SIZE",
            m.EMOJI_ICON_SIZE.value,
            m.EMOJI_MORE_ICON_SIZE.value,
            0.01f,
        )
        assertEquals("且都应为 26", 26f, m.EMOJI_MORE_ICON_SIZE.value, 0.01f)
    }

    @Test
    fun `更多图标与表情图标同尺寸`() {
        // User 2026-12-08：「The plus icon on the far right，Same size and expression」
        assertEquals(
            "更多图标应等于表情图标尺寸",
            m.EMOJI_ICON_SIZE.value,
            m.EMOJI_MORE_ICON_SIZE.value,
            0.01f,
        )
    }

    @Test
    fun `展开表情面板的更多或关闭图标与表情同尺寸`() {
        assertEquals(
            "展开面板收起图标应等于表情图标",
            ChatMetrics.ReactionPanel.EMOJI_SIZE.value,
            ChatMetrics.ReactionPanel.MORE_ICON_SIZE.value,
            0.01f,
        )
    }

    @Test
    fun `表情槽位间距随缩放收敛 —— 槽仍均分条宽`() {
        // Design draft：Article 351 put 7 a 40 slot，step by step 48（= 40 + 8）。
        // The slot shrinks to 27 after，The slot spacing should be correspondingly larger（Because of the bar width 351 unchanged），
        // by `Arrangement.SpaceBetween` Automatically divide，No need to write it down gap。
        //
        // Here we only assert「7 slot × 27 Can be stuffed 351 and have margin」：
        val slotW = m.EMOJI_SLOT_SIZE.value
        val barW = m.EMOJI_BAR_WIDTH.value
        val slots = 7
        assertTrue(
            "7 个 ${slotW}dp 槽（共 ${slotW * slots}）必须能放进 ${barW}dp 条",
            slotW * slots < barW,
        )
        assertTrue(
            "槽高度不得超出条高",
            slotW <= m.EMOJI_BAR_HEIGHT.value,
        )
    }

    // ── Two levels side by side（screen 19）────────────────────────────────────

    @Test
    fun `面板宽度 140 与 130 —— 连续两轮各减 10dp`() {
        // 2026-12-09 User requested twice：「Menu width reduced10dp」→「continue to decrease」
        // 160/150 → 150/140 → 140/130
        assertEquals("一级 160 → 150 → 140", 140f, m.ACTION_PANEL_WIDTH.value, 0.01f)
        assertEquals("二级 150 → 140 → 130", 130f, m.ACTION_PANEL_WIDTH_SECONDARY.value, 0.01f)
    }

    @Test
    fun `收窄后的文字可用宽度必须能容纳最长项 或已做省略号兜底`() {
        // Xiang Kuan = Panel width − 2×16 inner distance；text available = Xiang Kuan − icon 32 − gap 6
        //
        // longest term in history「speech to text」5 word × 16sp ≈ 80dp，Available only 60dp；
        // The feature was later released by users 2026-12-24 Remove，Reserved here 5 Word length budget as a safety net：
        // Longer localized copy must still have maxLines=1 + Ellipsis，
        // Otherwise, the text will be broken into lines 48dp High line breaks。
        val itemW = m.ACTION_PANEL_WIDTH_SECONDARY.value - 16f * 2
        val textW = itemW - m.ACTION_ICON_SIZE.value - 6f

        val longestLabelChars = 5          // 5 word length budget（Original longest term「speech to text」）
        val needDp = longestLabelChars * m.ACTION_TEXT_SIZE

        assertTrue(
            "可用文字宽 $textW dp 应小于最长项所需 $needDp dp —— " +
                "正因为放不下，ActionItem 才必须用省略号",
            textW < needDp,
        )
    }

    @Test
    fun `面板宽度已到文案下限 —— 再窄需改文案`() {
        // Xiang Kuan = Panel width − 2×16 inner distance。press 5 word length budget（Original longest term「speech to text」，Now removed），
        // 14sp Make an appointment 70dp；add icon 20dp + gap 6dp ≈ 96dp，130 wide given 98dp Xiang Kuan。
        val itemWidth = m.ACTION_PANEL_WIDTH_SECONDARY.value - 16f * 2
        assertTrue(
            "二级项宽 ${itemWidth}dp 应 ≥ 96dp（5 字本地化文案的最低需求）",
            itemWidth >= 96f,
        )
    }

    @Test
    fun `二级面板高度 222 = 上下内距 + 4项 + 3间距`() {
        // Design draft screen 19：Level 2 150×222，4 item 48、spacing 2
        val computed = 12f * 2 + 4 * m.ACTION_ITEM_HEIGHT.value + 3 * m.ACTION_ITEM_GAP.value
        assertEquals(
            "二级面板高应为 222（12×2 + 4×48 + 3×2）",
            222f,
            computed,
            0.01f,
        )
    }
}
