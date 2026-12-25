/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme.token

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Semantic word scale.It does not change with skin and darkness, all skins share the same instance.
 *
 * The font size is always sp, no specific font file is written (use the system default font).
 *
 * **Value source**: Actual measurement of `im-design/v2/SPEC.md` and `stage.py`, checked and confirmed with the designer item by item on 2026-12-03.
 */
data class SkinTypography(
    /**
     * Root page title (conversation list/address book/set the header bar of three Tab pages).
     *
     * Design draft 32px / 600.**Only used for root page** - Use [title] for secondary pages (chat page/group settings, etc.).
     */
    val titleLarge: TextStyle = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.SemiBold),

    /**
     * Second-level page header bar title (chat page header bar, group settings pages at all levels, appearance/language and other second-level pages).
     *
     * **16sp / SemiBold** (design draft `.ch-nm`, 2026-12-03 aligned with the designer).
     *
     * ⚠️ and [body] are both 16sp, but the **word weights are different**:
     * - Here it is 600, because "who is this page about", stand up
     * - [body] is 400, because "one item in the list" is lighter and conforms to minimalist tonality.
     *
     * ⛔ Don’t change to 18sp/Medium – the size is larger but thinner, and the visual weight does not match the design draft.
     */
    val title: TextStyle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),

    /** Group title (address book alphabetical index header, design draft 13px / 600) */
    val sectionHeader: TextStyle = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),

    /**
     * Main text, list main text.
     *
     * Design draft session name 16px / **400** (Regular, not Bold - this is one of the sources of "minimalist" tonality).
     */
    val body: TextStyle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Normal),

    /** The body text that needs to be emphasized (unread conversation name), the emphasized version of body */
    val bodyEmphasis: TextStyle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),

    /** Secondary description, list summary (design draft 13px) */
    val caption: TextStyle = TextStyle(fontSize = 13.sp),

    /** Button, setting item title (design draft setting item title 16px) */
    val label: TextStyle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Normal),

    /** Message text (design draft bubble 14px) */
    val bubbleText: TextStyle = TextStyle(fontSize = 14.sp),

    /** Nickname of message sender (displayed in group chat) */
    val nickname: TextStyle = TextStyle(fontSize = 12.sp),

    /** Message time, list time (design draft 12px) */
    val timestamp: TextStyle = TextStyle(fontSize = 12.sp),

    /** Subscript numbers */
    val badge: TextStyle = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium),

    /** Input box text (design draft composer 14px) */
    val inputText: TextStyle = TextStyle(fontSize = 14.sp),

    /** Search box placeholder (design draft 13px) */
    val searchHint: TextStyle = TextStyle(fontSize = 13.sp),

    /** Tab Bar label (design draft 10px / 400) */
    val tabLabel: TextStyle = TextStyle(fontSize = 10.sp),

    /** Setting item subtitle (design draft 13px) */
    val settingSubtitle: TextStyle = TextStyle(fontSize = 13.sp),
)
