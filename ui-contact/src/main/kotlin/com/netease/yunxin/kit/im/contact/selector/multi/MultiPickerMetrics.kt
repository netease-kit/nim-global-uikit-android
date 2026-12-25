/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector.multi

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Multi-tab selector size.
 *
 * ✅ All from Ardot design draft, 1dp = 1px:
 * - Session Tab `341:119`
 * - Friend Tab `341:1822`
 * - Group Tab `341:4835`
 *
 * ## Relationship with "Personnel Selector"
 *
 * The two selectors look very similar, but the Tab bar and the Send button at the bottom are unique to this page.
 * Rows are the same size as checkboxes. Define them independently here to avoid changing one from affecting the other.
 */
object MultiPickerMetrics {

    /**
     * The ratio of the elastic layer height to the available screen height.
     *
     * User 2026-12-16 requested that the forward person picker height take up 80% of the screen and be bottom aligned.
     * Use proportions instead of fixed dp to adapt to different screen heights.
     */
    const val SHEET_HEIGHT_RATIO = 0.8f

    /** The height of elastic layer. Design draft `341:121` height=700 (old fixed height, retained for compatibility). */
    val SHEET_HEIGHT = 700.dp

    /** The top of the elastic layer is rounded. Design draft `341:121` cornerRadius.topLeft/topRight=20 */
    val SHEET_RADIUS = 20.dp

    /** Internal distance of elastic layer: left and right 8. Design draft `341:122` padding.left/right=8 */
    val SHEET_INSET_H = 8.dp

    /**
     * Spring layer inner distance: top 12. Design draft `341:121` padding.top=12.
     *
     * ⚠️ User 2026-12-10 requested "Use a transparent background for the title above/remove padding",
     * Change it here to 0 - the content is directly pushed to the edge of the rounded corner, no longer leaving a white edge.
     */
    val SHEET_INSET_TOP = 16.dp

    /**
     * Internal distance of elastic layer: bottom.
     *
     * ⚠️ User 2026-12-10: "Align the page content and the bottom of the button."
     * The design draft `341:121` is padding.bottom=40, but that is to make way for the Home Indicator;
     * The user requires that the Send button be placed at the bottom, so it is changed to 0, and the safe area is handled by the outer WindowInsets.
     */
    val SHEET_INSET_BOTTOM = 0.dp

    /** Block spacing. Design draft `341:122` gap=16 */
    val SHEET_GAP = 16.dp

    // ───────── Search box ─────────

    /** Search area outer layer inner distance. Design draft `341:123` padding=12 */
    val SEARCH_WRAP_PADDING = 12.dp

    /** Search box height. Design draft `341:124` height=40 */
    val SEARCH_HEIGHT = 40.dp

    /** Search box rounded corners. Design draft `341:124` cornerRadius=20 */
    val SEARCH_RADIUS = 20.dp

    /**Search box padding. Design draft `341:124` padding.left/right=15 */
    val SEARCH_INNER_INSET = 15.dp

    /** Spacing between icon and text. Design draft `341:124` gap=12 */
    val SEARCH_ICON_GAP = 12.dp

    /** Search icon. Design draft `341:124` within 24×24 */
    val SEARCH_ICON_SIZE = 24.dp

    /** Search text 13sp */
    val SEARCH_TEXT_SIZE = 13.sp

    /** Clear button. The design draft is not drawn, so take 16dp (consistent with the person selector). */
    val SEARCH_CLEAR_SIZE = 16.dp

    // ───────── Tab bar ─────────

    /**
     * Tab bar left and right padding. Design draft `341:190` padding.left/right=12.
     *
     * Note: Tab **equal width bisection**, not wrap_content.
     */
    val TAB_BAR_INSET = 12.dp

    /** Tab padding. Design draft `341:192` padding=14/9 */
    val TAB_PADDING_H = 14.dp
    val TAB_PADDING_V = 9.dp

    /** Tab text 14sp */
    val TAB_TEXT_SIZE = 14.sp

    /** The stroke width of the old circle frame remains compatible; the new UI has been changed to a horizontal line at the bottom of the selection. */
    val TAB_BORDER_WIDTH = 1.dp

    /** The old rounded corners remain compatible; the new UI has been changed to a bottom selection horizontal line, which is no longer used for tab containers. */
    val TAB_RADIUS = 20.dp

    /** The height of the selected horizontal line at the bottom of the Tab also serves as the dividing line between the tab and the list (the selected section maintains the original width). */
    val TAB_INDICATOR_HEIGHT = 1.dp

    /** The width of the dividing line corresponding to the unselected Tab (user 2026-12-16: the width of the unselected horizontal line is halved). */
    val TAB_INDICATOR_UNSELECTED_HEIGHT = 0.5.dp

    // ───────── Selected items ─────────

    /** Selected bar padding. Design draft `341:2004` padding=12/4 */
    val STRIP_PADDING_H = 12.dp
    val STRIP_PADDING_V = 4.dp

    /** Selected avatar spacing. Design draft `341:2004` gap=12 */
    val STRIP_GAP = 12.dp

    /** Avatar selected. Design draft `341:2009` 44×44 */
    val STRIP_AVATAR = 44.dp

    /** Right arrow. Design draft `341:2005` 16×16 */
    val STRIP_ARROW_SIZE = 16.dp

    // ───────── List row ─────────

    /** Row height. Design draft `341:175` height=64 */
    val ROW_HEIGHT = 64.dp

    /** Line spacing. Design draft `341:175` padding=12 */
    val ROW_INSET = 12.dp

    /** Inline spacing. Design draft `341:175` gap=12 */
    val ROW_GAP = 12.dp

    /**
     * Round hook. Design Draft `341:189` Ellipse 20×20.
     *
     * The unselected stroke color `#C6CAD0` (one step darker than the people selector's `#E8EAF0`).
     */
    val CHECK_SIZE = 20.dp
    val CHECK_BORDER_WIDTH = 1.dp

    /** List avatar. Design draft `341:188` 40×40 */
    val AVATAR_SIZE = 40.dp

    /** Name 16sp */
    val NAME_SIZE = 16.sp

    /** Subtitle (reason not optional) 12sp */
    val SUB_SIZE = 12.sp

    /** Spacing between name and subtitle */
    val NAME_SUB_GAP = 2.dp

    /** Row height with subtitle */
    val ROW_HEIGHT_WITH_SUB = 72.dp

    // ───────── Bottom Send ─────────

    /** Send button height. Design draft `341:242` height=40 */
    val SEND_HEIGHT = 40.dp

    /** Send rounded corners. Design draft `341:242` cornerRadius=40 */
    val SEND_RADIUS = 40.dp

    /** Send inner spacing. Design draft `341:242` padding=16/13 */
    val SEND_PADDING_H = 16.dp

    /** Send text 15sp */
    val SEND_TEXT_SIZE = 15.sp

    /** The left and right inner spacing of the Send area. Design draft `341:241` padding.left/right=12 */
    val SEND_WRAP_INSET = 12.dp

    // ───────── "Postscript + Send" area at the bottom (design draft `341:241`) ─────────

    /**
     * The left and right inner spacing of the bottom area. Design draft `341:241` padding.left/right=12.
     */
    val COMPOSER_INSET_H = 12.dp

    /**
     * P.S. Input box padding. Design draft `341:1942` padding.top/bottom=12.
     */
    val COMPOSER_PADDING_V = 12.dp

    /**
     * P.S. The input box has rounded corners.
     *
     * Design draft `341:1943`: `topLeft/topRight/bottomRight = 20`, **`bottomLeft = 4`**.
     * The narrowed lower left corner is the language of "message bubble", indicating that this is what the user said.
     */
    val COMPOSER_RADIUS = 20.dp
    val COMPOSER_RADIUS_CORNER = 4.dp

    /** The distance between the P.S. input area and Send. Design draft `341:1941` gap=8 */
    val COMPOSER_GAP = 8.dp

    /** PS placeholder text color. Design draft `341:1944` `#999999` */
    val COMPOSER_HINT_SIZE = 16.sp

    // ───────── Recently forwarded (the design draft has not been drawn, it is based on the old project) ─────────

    /**
     * Block outer layer inner spacing. Old project `forward_contact_selector_layout.xml`
     * `recentForwardLayout` marginStart/End=8、marginTop=8、marginBottom=16。
     */
    val RECENT_INSET_H = 8.dp
    // Recently forwarded blocks no longer have their own upper and lower margins: the vertical spacing is uniformly controlled by the outer SHEET_GAP.
    // Avoid overlapping the parent padding between the search box/Tab (user feedback is that the spacing is too large).

    /** The left margin of the title "Recently forwarded". Old project `TextView` marginStart=12 */
    val RECENT_TITLE_INSET_START = 12.dp

    /**Title text. Old project `text_size_12`, color `#b3b7bc` */
    val RECENT_TITLE_SIZE = 12.sp

    /** Spacing between title and horizontal list. The old project title is immediately following the RecyclerView without extra spacing. */
    val RECENT_TITLE_GAP = 8.dp

    /**Recently forwarded avatar. Old project `image_contact_width_height = 36dp` */
    val RECENT_AVATAR = 36.dp

    /** Left and right margins of recently forwarded items. Old project item marginStart/End=12 */
    val RECENT_ITEM_INSET_H = 12.dp

    /** Recently forwarded names. Old project `text_size_14` */
    val RECENT_NAME_SIZE = 14.sp

    /** Spacing between avatar and name. Old project avatar marginBottom=8 */
    val RECENT_AVATAR_GAP = 8.dp

    /** Maximum width of single item to prevent long names from stretching the horizontal slide */
    val RECENT_ITEM_MAX_WIDTH = 72.dp
}
