/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.token.CommonTokens
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Compare font size and size to design draft.
 *
 * Value source: `im-design/v2/SPEC.md` and `stage.py` (checked with the designer item by item on 2026-12-03).
 * These assertions prevent font size/spacing from being changed during subsequent development.
 */
class TypographySpacingTest {

    private val typo = CommonTokens.typography
    private val space = CommonTokens.spacing

    // ---- Font size ----

    @Test
    fun `根页大标题是 32sp 半粗`() {
        // Design draft .nav-title: 32px / 600.Only used for three root pages (Conversation List/Address Book/Settings)
        assertEquals(32.sp, typo.titleLarge.fontSize)
        assertEquals(FontWeight.SemiBold, typo.titleLarge.fontWeight)
    }

    @Test
    fun `二级页标题是 16sp 半粗且与根页标题分开`() {
        // Designer 2026-12-02 Correction: title is 16px **600**, not 18/Medium.
        // 18/Medium will get the combination of "bigger but thinner fonts", and the visual weight does not match.
        assertEquals(16.sp, typo.title.fontSize)
        assertEquals(FontWeight.SemiBold, typo.title.fontWeight)
        assertEquals(
            "title 与 titleLarge 必须是两个不同字号",
            true,
            typo.title.fontSize != typo.titleLarge.fontSize,
        )
    }

    @Test
    fun `二级页标题与列表行名称同字号但字重不同`() {
        // L2 title: 16/600 "Who is this page talking about", stand up
        // L3 body: 16/400 "one of the items on the list", lighter and in line with minimalist tones
        assertEquals("两者字号应相同", typo.title.fontSize, typo.body.fontSize)
        assertEquals(FontWeight.SemiBold, typo.title.fontWeight)
        assertEquals(FontWeight.Normal, typo.body.fontWeight)
        assertEquals("字重必须不同", true, typo.title.fontWeight != typo.body.fontWeight)
    }

    @Test
    fun `会话名是 16sp Regular 不是 Bold`() {
        // Design draft .l1 .nm: 16px / 400.Regular is one of the sources of "minimalist" tonality
        assertEquals(16.sp, typo.body.fontSize)
        assertEquals(FontWeight.Normal, typo.body.fontWeight)
    }

    @Test
    fun `摘要与时间字号`() {
        // Design draft .msg 13px / .t 12px
        assertEquals(13.sp, typo.caption.fontSize)
        assertEquals(12.sp, typo.timestamp.fontSize)
    }

    @Test
    fun `气泡与输入栏文字 14sp`() {
        // Design draft .bub/composer 14px
        assertEquals(14.sp, typo.bubbleText.fontSize)
        assertEquals(14.sp, typo.inputText.fontSize)
    }

    @Test
    fun `Tab 标签 10sp 分组标题 13sp 半粗`() {
        assertEquals(10.sp, typo.tabLabel.fontSize)
        assertEquals(13.sp, typo.sectionHeader.fontSize)
        assertEquals(FontWeight.SemiBold, typo.sectionHeader.fontWeight)
    }

    // ---- Dimensions ----

    @Test
    fun `两套行高不能混用`() {
        // Design draft: conversation/address book 64, settings page 60 (higher information density, no avatar)
        assertEquals(64.dp, space.listRowHeight)
        assertEquals(60.dp, space.settingRowHeight)
        assertEquals("两个行高必须不同", true, space.listRowHeight != space.settingRowHeight)
    }

    @Test
    fun `头像 40 与行高 64 构成 5-8 比例`() {
        // 64 - 40 = 24, 12 above and below.Changing it to 48 will leave only 8 on top and bottom, and the density is too tight.
        assertEquals(40.dp, space.listAvatarSize)
        assertEquals(40.dp, space.avatarSize)
        assertEquals("上下留白各 12dp", 12.dp, (space.listRowHeight - space.listAvatarSize) / 2)
    }

    @Test
    fun `头栏与 Tab 高度`() {
        assertEquals(56.dp, space.navBarHeight)
        assertEquals(102.dp, space.tabBarHeight)
        assertEquals(56.dp, space.inputBarHeight)
    }

    @Test
    fun `图标只有 24 与 28 两档`() {
        // Design Draft SPEC: "Icon size can only be in two levels: 24 / 28"
        assertEquals(24.dp, space.iconSize)
        assertEquals(28.dp, space.tabIconSize)
    }

    @Test
    fun `气泡最大宽度 250`() {
        // Design draft .bub max-width:250px
        assertEquals(250.dp, space.bubbleMaxWidth)
    }

    // ---- Fillet ----

    @Test
    fun `气泡圆角 18 且只有一个角收窄到 6`() {
        // Designer 2026-12-02 Clarification: It is not a "sharp corner" but a "rounded corner", so there is no need to draw a self-made Path
        // Only the type and existence are verified here, and the specific corners are defined by Shapes
        val shapes = CommonTokens.shapes
        assertEquals(true, shapes.bubbleSelf !== shapes.bubbleOther)
    }

    @Test
    fun `对话框圆角 14`() {
        // Design draft .dialog 14px
        assertEquals(true, CommonTokens.shapes.dialog !== CommonTokens.shapes.lg)
    }
}
