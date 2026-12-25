/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Person selector size constants.
 *
 * ✅ All from Ardot design draft, 1dp = 1px:
 * - Default list `214:6084`
 * - Search results `214:6207`
 * - Select effect `214:5838`
 * - Selected list `214:5973`
 *
 * ## Relationship with the group member list page
 *
 * The two pages look similar, but are not the same page and have substantial differences in size:
 *
 * | Items | Group members list | People selector |
 * | --- | --- | --- |
 * | Line header control | None | **20×20 round check** |
 * | List avatar | 40 | 40 |
 * | Selected list avatar | — | **44** |
 *
 * Therefore, build Metrics separately and do not reuse `TeamMemberMetrics`.
 */
object MemberPickerMetrics {

    // ──────── Headbar ─────────

    /** Header height. Design draft `214:6182` h=60 */
    val NAV_BAR_HEIGHT = 60.dp

    /** The left and right padding of the header bar. Design draft `214:6182` padding=12 */
    val NAV_BAR_INSET = 12.dp

    /**Headbar button hot area. Design draft `214:6191` 44×44 */
    val NAV_ACTION_SIZE = 44.dp

    /** Header icon. Design draft `214:6192` 24×24 */
    val NAV_ICON_SIZE = 24.dp

    /** The font size of the header column title. Design draft `214:6189` fontSize=16 Semibold */
    val NAV_TITLE_SIZE = 16.sp

    /**
     * "Done" button size. Design draft `214:6186` BG 72×44, cornerRadius=26.
     *
     * Rounding the corners to 22 (= half the height) instead of 26:26 would cause the ends of the 72 wide capsule to be cut into shapes other than right angles,
     * In the design draft, 26 is written as "approximate capsule". For a real capsule, height/2 is more stable.
     * ⚠️ This is an inference. If it is inconsistent with the pixel level of the design draft, please refer to the design.
     */
    val DONE_BUTTON_WIDTH = 72.dp
    val DONE_BUTTON_HEIGHT = 44.dp
    val DONE_BUTTON_RADIUS = 22.dp

    /** "Done" button font size. Design draft `214:6185` fontSize=16 Semibold */
    val DONE_BUTTON_TEXT_SIZE = 16.sp

    // ───────── Content area ─────────

    /** Content left and right padding. Design draft `214:6089` padding.left/right=8 */
    val CONTENT_INSET = 8.dp

    /** Search area outer layer inner distance. Design draft `214:6176` padding=12 */
    val SEARCH_WRAP_PADDING = 12.dp

    /** Search box height. Design draft `214:6177` height=40 */
    val SEARCH_HEIGHT = 40.dp

    /** Search box rounded corners. Design draft `214:6177` cornerRadius=20 */
    val SEARCH_RADIUS = 20.dp

    /** The left and right padding of the search box. Design draft `214:6177` padding.left/right=15 */
    val SEARCH_INNER_INSET = 15.dp

    /** Search icon and text spacing. Design draft `214:6177` gap=12 */
    val SEARCH_ICON_GAP = 12.dp

    /** Search icon size. Design draft `214:6178` 24×24 */
    val SEARCH_ICON_SIZE = 24.dp

    /** Search text font size. Design draft `214:6181` fontSize=13 */
    val SEARCH_TEXT_SIZE = 13.sp

    /** Clear button. The design draft is not drawn, so take 16dp. */
    val SEARCH_CLEAR_SIZE = 16.dp

    // ───────── Group title ─────────

    /** Top and bottom padding of group title. Design draft `214:6138` padding.top/bottom=8 */
    val SECTION_PADDING_V = 8.dp

    /** The left and right padding of the group title. Design draft same as above padding.left/right=12 */
    val SECTION_PADDING_H = 12.dp

    /** Font size of group title. Design draft `214:5656` fontSize=12 Medium */
    val SECTION_TEXT_SIZE = 12.sp

    // ───────── Member row ─────────

    /** Member row height. Design draft `214:6122` height=64 */
    val ROW_HEIGHT = 64.dp

    /** The left and right padding of member rows. Design draft `214:6122` padding=12 */
    val ROW_INSET = 12.dp

    /** Inline element spacing. Design draft `214:6122` gap=12 */
    val ROW_GAP = 12.dp

    /**
     * Circular selector size. Design Draft `214:6136` Ellipse 20×20.
     *
     * Not selected: transparent base + 1px stroke `#E8EAF0`
     * Selected (multiple selections): solid `#0078FF` + white check
     * Selected (single choice): solid `#0078FF` + white solid dot
     */
    val CHECK_SIZE = 20.dp

    /** No stroke width selected. Design draft Ellipse's strokewidth */
    val CHECK_BORDER_WIDTH = 1.dp

    /** The size of the selected check mark (the bounding box of the check mark is 8×5, drawn proportionally) */
    val CHECK_MARK_SIZE = 8.dp

    /**Single selection solid dot diameter (embedded within a 20dp circle). Inferred value, the single-select state is not drawn in the design draft. */
    val RADIO_DOT_SIZE = 8.dp

    /** List avatar. Design draft `214:5652` 40×40 */
    val AVATAR_SIZE = 40.dp

    /**
     * The avatar in the selected list. Design draft `214:6001` / `214:6015` 44×44.
     *
     * ⚠️ It is 4dp larger than the 40 in the ordinary list. It is the original design draft and is not a clerical error.
     */
    val SELECTED_AVATAR_SIZE = 44.dp

    /** Name font size. Design draft `214:5646` 16 */
    val NAME_SIZE = 16.sp

    /** Name line height */
    val NAME_LINE_HEIGHT = 18.sp

    /** Subtitle (reason not optional) font size. There is no such example in the design draft. Search for the subtitle 12sp by group member list */
    val SUB_SIZE = 12.sp

    /** Subtitle line height */
    val SUB_LINE_HEIGHT = 15.sp

    /** Spacing between name and subtitle */
    val NAME_SUB_GAP = 2.dp

    /** Line height with subtitle (18 + 2 + 15 = 35, leaving 18.5 at the top and bottom → 72) */
    val ROW_HEIGHT_WITH_SUB = 72.dp

    // ───────── The top bar is selected ─────────

    /**
     * Selected bar height. Design draft `214:5903` padding.top/bottom=4 + avatar 44 = 52
     */
    val SELECTED_STRIP_HEIGHT = 52.dp

    /** The top and bottom padding of the selected horizontal bar. Design draft `214:5903` padding=4 */
    val SELECTED_STRIP_PADDING_V = 4.dp

    /** The left and right padding of the selected horizontal bar. Design draft `214:5903` padding.left/right=12 */
    val SELECTED_STRIP_PADDING_H = 12.dp

    /** Selected avatar spacing. Design draft `214:5903` gap=12 */
    val SELECTED_STRIP_GAP = 12.dp

    /** Selected avatar diameter. Design draft `214:5906` 44×44 */
    val SELECTED_STRIP_AVATAR = 44.dp

    /** Right arrow. Design draft `214:5904` 6×12 */
    val SELECTED_STRIP_ARROW_WIDTH = 6.dp
    val SELECTED_STRIP_ARROW_HEIGHT = 12.dp

    // ───────── Selected list row ─────────

    /** Selected list row height. Design draft `214:5984` height=64 */
    val SELECTED_ROW_HEIGHT = 64.dp

    /** Selected list line padding. Design draft `214:5984` padding=12 */
    val SELECTED_ROW_INSET = 12.dp

    /** Selected list line spacing. Design draft gap=12 */
    val SELECTED_ROW_GAP = 12.dp

    /** Delete button. Design draft `214:5992` 24×24 */
    val REMOVE_ICON_SIZE = 24.dp
}
