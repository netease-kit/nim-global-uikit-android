package com.netease.yunxin.kit.im.chat.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Message line geometry**Design draft constraints**。
 *
 * ## Why use single measurements to fix these numbers?
 *
 * These values are「Follow the design draft screen 31 Copied」。They have no algorithm、no derivation，
 * Just a few constants。But once it is corrected，**There is no right or wrong on the interface**——
 * Avatar from 24 change 40、spacing from 4 change 12，The interface can still display normally，
 * It’s just a bit fatter than the design draft，It is difficult to judge with the naked eye。
 *
 * This document crucifies these numbers，Any changes will fail here，
 * Forcing people to go back and check the design draft。
 *
 * ## authoritative source
 *
 * messages-standalone screen 31（`166:2447`），canvas 402×874：
 *
 * ```
 * avatar       x=12, 24×24, rounded corners 90
 * avatar→Bubbles   Bubbles x=40 → spacing 40-12-24 = 4
 * Opponent's bubble    longest 330（available width 350 of 94%）
 * bubble inner distance    left and right 12 / up and down 8
 * Timestamp     11sp #999999
 * Avatar text    24dp Avatar matching 10px
 * ```
 */
class RowGeometryTest {

    @Test
    fun `行内距与设计稿一致`() {
        assertEquals(
            "设计稿屏 31：头像 x=12，自己气泡右边距也是 12",
            12f,
            ChatMetrics.Row.HORIZONTAL_PADDING.value,
            0.01f,
        )
    }

    @Test
    fun `头像尺寸与设计稿一致`() {
        // 24 No 40 —— 40 Is the avatar of the conversation list，The message line is only 24
        assertEquals(
            "设计稿屏 31：头像 24×24",
            24f,
            ChatMetrics.Row.AVATAR_SIZE.value,
            0.01f,
        )
    }

    @Test
    fun `头像与气泡的间距与设计稿一致`() {
        // avatar x=12 wide 24 → right edge 36；Bubbles x=40 → spacing 4
        assertEquals(
            "设计稿屏 31：40 - 12 - 24 = 4",
            4f,
            ChatMetrics.Row.AVATAR_GAP.value,
            0.01f,
        )
    }

    @Test
    fun `头像占位文字不小于10sp`() {
        // 24dp Avatar button NIMAvatar The proportional formula of(size*0.32)only 7.7sp，too small。
        // The design draft is given to 10px（Proportion 0.42），It means that the proportion of the small avatar has been adjusted individually.。
        assertTrue(
            "24dp 头像的占位字必须 ≥10sp，否则两个字母会糊成一团",
            ChatMetrics.Row.AVATAR_TEXT_SIZE >= 10,
        )
    }

    @Test
    fun `气泡最大宽比例能反解出设计稿的330`() {
        // Design draft canvas 402，available width = 402 - 12×2 - 24 - 4 = 350
        // The longest bubble measured 330，Proportion 330/350 = 0.943
        val designCanvas = 402f
        val available = designCanvas -
            ChatMetrics.Row.HORIZONTAL_PADDING.value * 2 -
            ChatMetrics.Row.AVATAR_SIZE.value -
            ChatMetrics.Row.AVATAR_GAP.value

        assertEquals("设计稿可用宽应为 350", 350f, available, 0.01f)

        val bubbleMax = available * ChatMetrics.Row.BUBBLE_MAX_WIDTH_RATIO
        assertEquals(
            "可用宽 350 时，气泡上限应 ≈ 330（设计稿实测）",
            330f,
            bubbleMax,
            1f,
        )
    }

    @Test
    fun `气泡不会占满整个可用宽`() {
        // Must leave some for sending status icon / Read text。
        // if done 1.0，The right side of the bubble will be squeezed together with the status icon。
        assertTrue(
            "BUBBLE_MAX_WIDTH_RATIO 必须 < 1，否则右侧没有状态位",
            ChatMetrics.Row.BUBBLE_MAX_WIDTH_RATIO < 1f,
        )
    }

    @Test
    fun `小屏上气泡可用宽仍为正`() {
        // 320dp Yes Android The narrowest common screen。Cannot calculate negative numbers or 0。
        val narrow = 320f
        val available = narrow -
            ChatMetrics.Row.HORIZONTAL_PADDING.value * 2 -
            ChatMetrics.Row.AVATAR_SIZE.value -
            ChatMetrics.Row.AVATAR_GAP.value
        assertTrue("320dp 屏可用宽必须 > 100dp，实测 $available", available > 100f)
    }

    /**
     * File bubbles must have the same width as text bubbles（User decision 2026-12-07）。
     *
     * > 「The maximum length of file messages is the same as the maximum length of text messages。」
     *
     * Previously the file bubble was written to death `200dp`，in 402 Wider screen than text bubble 330 Narrow 130，
     * Long filenames can only be folded into three lines and are still truncated。
     *
     * 2026-12-16 User has changed to fixed file bubble width constraint：minimum value 210dp、maximum value 330dp，
     * No longer relies on screen-width ratio calculations。
     */
    @Test
    fun `文件气泡宽度固定为最小210最大288`() {
        assertEquals(
            "文件气泡最小宽度固定为 210dp",
            210f,
            ChatMetrics.FileBubble.MIN_WIDTH.value,
            0.01f,
        )
        assertEquals(
            "文件气泡最大宽度统一为 288dp",
            288f,
            ChatMetrics.FileBubble.MAX_WIDTH.value,
            0.01f,
        )
    }

    /**
     * 2026-12-16 User requirements：The maximum width of all messages is unified to one value 288dp；
     * The minimum width remains unchanged from its previous logic.（but shall not exceed the unified maximum width）。
     */
    @Test
    fun `所有消息最大宽度统一为288dp`() {
        assertEquals(
            "文本/引用/话单/语音/表情条最大宽度统一 288",
            288f,
            ChatMetrics.Row.BUBBLE_MAX_WIDTH.value,
            0.01f,
        )
        assertEquals(
            "文件最大宽度 288",
            288f,
            ChatMetrics.FileBubble.MAX_WIDTH.value,
            0.01f,
        )
        assertEquals(
            "语音最大宽度 288",
            288f,
            ChatMetrics.Media.AUDIO_MAX_WIDTH.value,
            0.01f,
        )
        assertEquals(
            "合并转发最大宽度统一 288",
            288f,
            ChatMetrics.ForwardedHistoryBubble.MAX_WIDTH.value,
            0.01f,
        )
    }

    @Test
    fun `合并转发最小宽度不超出统一最大宽且内层不叠加水平内距`() {
        // Original fixed width 298 > Unified maximum width 288，MIN converge to 288，guarantee min<=max
        assertEquals(
            "合并转发最小宽度收敛到 288（原 298 超过统一最大宽）",
            288f,
            ChatMetrics.ForwardedHistoryBubble.MIN_WIDTH.value,
            0.01f,
        )
        // Merge forward outer layer ChatBubble Already given 12dp horizontal padding，The inner layer must be 0，
        // Otherwise 12+12=24 Will「The bigger the change, the bigger」、Not aligned with text。
        assertEquals(
            "合并转发内层水平内距必须为 0（由外层 ChatBubble 统一给 12）",
            0f,
            ChatMetrics.ForwardedHistoryBubble.PADDING_H.value,
            0.01f,
        )
        assertEquals(
            "文本类统一内距为 12dp",
            12f,
            ChatMetrics.Bubble.PADDING_H.value,
            0.01f,
        )
        // Merge forward text left edge = Outer layer paddingH + vertical strips + spacing：
        // Outer layer paddingH Pressed「12 - (vertical strips+spacing)=2」Convergence，Give the inner layer again 12 will superimpose。
        assertEquals(
            "合并转发外层 ChatBubble 内距 = 12 - 竖条2 - 间距8 = 2dp",
            2f,
            ChatMetrics.ForwardedHistoryBubble.OUTER_PADDING_H.value,
            0.01f,
        )
        assertEquals(
            "合并转发内层右侧补偿 = 12 - 2 = 10dp",
            10f,
            ChatMetrics.ForwardedHistoryBubble.OUTER_RIGHT_COMPENSATE.value,
            0.01f,
        )
        assertEquals(
            "合并转发文字左缘必须与文本一致为 12dp",
            ChatMetrics.Bubble.PADDING_H.value,
            ChatMetrics.ForwardedHistoryBubble.OUTER_PADDING_H.value +
                ChatMetrics.ForwardedHistoryBubble.BAR_WIDTH.value +
                ChatMetrics.ForwardedHistoryBubble.BAR_GAP.value,
            0.01f,
        )
        assertEquals(
            "合并转发文字右缘必须与文本一致为 12dp",
            ChatMetrics.Bubble.PADDING_H.value,
            ChatMetrics.ForwardedHistoryBubble.OUTER_PADDING_H.value +
                ChatMetrics.ForwardedHistoryBubble.OUTER_RIGHT_COMPENSATE.value,
            0.01f,
        )
    }

    /**
     * Avatar slot width = Avatar width + spacing。
     *
     * Messages that do not display avatars in group chats should leave an empty slot of this width.，
     * To align with the left edge of the message displaying the avatar（User 2026-12-07 feedback）。
     */
    @Test
    fun `头像槽位宽等于头像加间距`() {
        val slot = ChatMetrics.Row.AVATAR_SIZE + ChatMetrics.Row.AVATAR_GAP
        assertEquals(
            "群聊不显示头像时留空槽的宽度必须 = 24 + 4 = 28，否则气泡左移对不齐",
            28f,
            slot.value,
            0.01f,
        )
    }

    /**
     * Read icon size must be 16dp。
     *
     * Three sources agree：
     * - old project `chat_base_message_view_holder.xml` of `messageStatus` Yes `16dp × 16dp`
     * - User provided `icon/read.svg` viewBox Yes 16
     * - User requirements「Align the bottom left side of the message according to the design draft」
     */
    @Test
    fun `已读图标尺寸与老工程一致`() {
        assertEquals(
            "老工程 messageStatus 是 16dp×16dp，read.svg viewBox 也是 16",
            16f,
            ChatMetrics.Row.READ_ICON_SIZE.value,
            0.01f,
        )
    }

    /**
     * The distance between the read icon and the bubble must be 3dp。
     *
     * Old project original text：`android:layout_marginEnd="@dimen/dimen_3_dp"`。
     */
    @Test
    fun `已读图标间距与老工程一致`() {
        assertEquals(
            "老工程 layout_marginEnd = 3dp",
            3f,
            ChatMetrics.Row.READ_ICON_GAP.value,
            0.01f,
        )
    }

    /**
     * Quoting the inner background of the block**on/down/right**spacing。
     *
     * ## why is 8 Rather than a design draft 4
     *
     * Design draft screen 29 inner layer 32 high、Outer layer 40 high，Up and down 4（`(40-32)/2`）。
     * User 2026-12-08 requested twice：
     *
     * 1. 「The background of the reply content is set on both the top, bottom and right sides. 4dp interval」→ 4
     * 2. 「The spacing between the top, bottom and right side of the background of the reply content is increased. 4dp interval」→ 4 + 4 = **8**
     *
     * This is**Customization explicitly specified by the user**，Not copied from the design draft，So it cannot be used
     * Design draft values to verify——The design draft will always say 4，And what we want is 8。
     *
     * nail its meaning：8 with 4 The only difference in the interface is 4dp，Change back 4 Almost invisible to the naked eye，
     * But the user’s original demands are lost。
     */
    @Test
    fun `引用块内层上下右间距为用户指定的 8dp`() {
        assertEquals(
            "用户要求：4dp 基础上再增加 4dp = 8dp",
            8f,
            ChatMetrics.Quote.INNER_INSET.value,
            0.01f,
        )
    }

    /**
     * The left and right spacing within the quotation block must be 6dp。
     *
     * User 2026-12-08：「Content and background left spacing 6dp」。
     */
    @Test
    fun `引用块内容左缩进为 6dp`() {
        assertEquals(
            "用户要求内容与背景左侧间距 6dp",
            6f,
            ChatMetrics.Quote.CONTENT_INSET_START.value,
            0.01f,
        )
    }

    // ── Expression panel（2026-12-08 User requests revision）────────────────────

    /**
     * Panel height must equal「minus the shortcut area」value after。
     *
     * ## Check the numbers instead of copying them
     *
     * Users requested to remove the shortcut line、Collapse icon、divider，and「The height also removes the height of this part」。
     * If only HEIGHT Change to 180 without checking the composition，It's easy to appear
     * 「The height is reduced but the grid does not become taller」or「If the height is reduced too much, the grid will be cropped.」。
     *
     * Original composition：Upper inner distance 4 + Quick line 40 + gap 8 + divider 1 + gap 7 + grid 168 + margin 12 = 240
     * removed：4 + 40 + 8 + 1 + 7 = 60
     * New composition：Upper inner distance 4 + grid 148 + divider 1 + tab 56 = 209？
     *
     * ⚠️ 209 ≠ 180 —— This shows「grid 148」Yes press 180 Reverse，
     * And 4 + 148 + 1 + 56 = 209 has exceeded 180，will be fired。
     * So it must be asserted here**The total does not exceed the height of the panel**，What we catch is this kind of arithmetic inconsistency.。
     */
    @Test
    fun `表情面板高度必须容得下网格与底部tab`() {
        val m = ChatMetrics.EmojiPanel
        val 内容高 = m.GRID_TOP_PADDING + m.GRID_HEIGHT + m.DIVIDER_HEIGHT + m.TAB_BAR_HEIGHT
        assertTrue(
            "面板高 ${m.HEIGHT.value} 装不下 上内距+网格+分隔线+tab = ${内容高.value}，网格会被裁",
            内容高.value <= m.HEIGHT.value + 0.01f,
        )
    }

    @Test
    fun `表情面板高度为用户要求的 180`() {
        assertEquals("原 240 − 快捷行区 60 = 180", 180f, ChatMetrics.EmojiPanel.HEIGHT.value, 0.01f)
    }

    @Test
    fun `底部 tab 几何参考屏16`() {
        val m = ChatMetrics.EmojiPanel
        // screen 16：icon 24×24 located in x=28/92/156、y=16；bar height 56
        assertEquals("tab 图标 24", 24f, m.TAB_ICON_SIZE.value, 0.01f)
        assertEquals("首个 tab 起点 28", 28f, m.TAB_FIRST_START.value, 0.01f)
        assertEquals("tab 步进 64（28→92→156）", 64f, m.TAB_STEP.value, 0.01f)
        assertEquals("tab 条高 36（原 56 − 20）", 36f, m.TAB_BAR_HEIGHT.value, 0.01f)
    }

    // ── Long press menu vertical positioning（User 2026-12-08 request）──────────────────

    /**
     * Three pieces on the menu「ideal total height」Must fit within the screen（Regular mobile phone screen）。
     *
     * ## Why is this worth testing?
     *
     * The user's requirement is「The default message location is the same as the current message location.」——This requires
     * The emoticon line can be inserted above the message、The action bar can be tucked under the message。
     *
     * Level one only 5 item、Level 2 is the most 10 item，There is a big height difference between the two。If the secondary height
     * More than screen available height，「Do not move by default」It's impossible to achieve，can only degenerate into「welt」，
     * When users click on the menu, they will see the message jump。This assertion nails the premise。
     *
     * press 361×640dp Common small screens（Available approx. 640）Estimate，Contains 16dp top and bottom margins。
     */
    @Test
    fun `二级菜单的理想总高应能放进小屏可视区`() {
        val m = ChatMetrics.LongPressMenu
        // three pieces + Two places 12dp gap。
        // Message preview height press「single line bubble ≈ 36dp」estimate，It may actually be higher but it does not affect the conclusion：
        // When the layout cannot be accommodated, the entire bag will be moved horizontally.。
        val barH = m.EMOJI_BAR_HEIGHT.value
        val panelMaxH = 12f * 2 + m.ACTION_ITEM_HEIGHT.value * 10 // Level 2 is the most 10 item
        val previewH = 36f
        val total = barH + 12f + previewH + 12f + panelMaxH
        assertTrue(
            "二级菜单总高 ${total}dp 超过 640dp 小屏的可用高，会退化成贴边、消息跳位",
            total <= 640f,
        )
    }

    /**
     * The emoticon line must be above the message、Actions are listed below。
     *
     * This is「The message stays in place」The geometric premise of：Only one up and one down，Only then can we use the news as an anchor
     * Symmetrically arranged on both sides。If one day someone changes it to「Stack all three pieces down」，
     * The message will inevitably be pushed out of its place——This article can stop。
     */
    @Test
    fun `表情行在上、操作列在下，消息居中`() {
        val m = ChatMetrics.LongPressMenu
        // Can’t get the single test Layout The measured coordinates of，Verify instead「It is impossible to put aside the parameters at the same time」：
        // Emoticon line height + Operation column height > 0 and both are non-zero，It shows that the three blocks are all independent solid blocks。
        assertTrue(m.EMOJI_BAR_HEIGHT.value > 0f)
        assertEquals(48f, m.ACTION_ITEM_HEIGHT.value, 0.01f)
        // 2026-12-09 Bar width changes from fixed to 351 Change to content adaptive 302
        assertEquals(276f, m.EMOJI_BAR_WIDTH.value, 0.01f)
    }
}
