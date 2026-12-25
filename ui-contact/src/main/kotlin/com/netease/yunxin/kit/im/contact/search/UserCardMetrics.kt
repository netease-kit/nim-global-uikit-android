/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.search

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.ui.component.NIMSectionCardDefaults

/**
 * Friend card page size.
 *
 * ✅ All from Ardot `341:9295` (1dp = 1px):
 *
 * | Block | Node |
 * | --- | --- |
 * | Blurred background | `341:9400` |
 * | Navigation bar | `341:9399` |
 * | Data area | `341:9355` |
 * | Quick Operation | `341:9366` |
 * | Content area | `341:9297` |
 */
internal object UserCardMetrics {

    /**
     * The left and right padding of the header bar.
     *
     * ## Only use now: right margin of more menu
     *
     * The header bar itself has been changed to use the global `NIMSecondaryNavBar` (its padding theme is `navBarPaddingH` = 20).
     * But this value is still **20**, which is used to post the "More" drop-down menu to the same line on the right side of the header bar——
     * The right edge of the menu is aligned with the right edge of the "More" button in the header bar, so that it visually pops up from the button.
     *
     * ⚠️ If the `navBarPaddingH` of the theme is changed, it must also be changed here, otherwise the menu will be misplaced.
     */
    val NAV_INSET = 20.dp

    // ──────── Top blurred background (341:9400) ─────────

    /** Background height. `341:9400` height=260 */
    val HERO_HEIGHT = 260.dp

    // ───────── Navigation bar (341:9399) ─────────

    // ───────── Data area (341:9355) ─────────

    /** The left and right inner spacing of the data area. `341:9355` padding.left/right=20 */
    val PROFILE_INSET_H = 20.dp

    /** Padding at the bottom of the data area. `341:9355` padding.bottom=12 */
    val PROFILE_INSET_V = 12.dp

    /** Padding at the top of the data area: original 12dp moved up 10dp → 2dp (user 2026-12-17). */
    val PROFILE_TOP_INSET = PROFILE_INSET_V - 10.dp

    /** Internal spacing of data area. `341:9355` gap=12 */
    val PROFILE_GAP = 12.dp

    /** Header row height. `341:9360` height=120 */
    val PROFILE_HEAD_HEIGHT = 120.dp

    /** Header padding. `341:9360` padding.top/bottom=8 */
    val PROFILE_HEAD_INSET_V = 8.dp

    /** Avatar size. `341:9365` 80×80, rounded corners 200 (round) */
    val AVATAR_SIZE = 80.dp

    /** The distance between the avatar and the information on the right. `341:9360` gap=12 */
    val AVATAR_GAP = 12.dp

    /** Name font size. `341:9362` 24px */
    val NAME_SIZE = 24.sp

    /** Phone font size. `341:9363` 15px */
    val PHONE_SIZE = 15.sp

    /**Signature number. `341:9359` 15px */
    val BIO_SIZE = 15.sp

    // ───────── Quick operation (341:9366) ─────────

    /** The left and right inner spacing of shortcut operations: consistent with the outer spacing of the white card block below (12dp). */
    val QUICK_INSET_H = NIMSectionCardDefaults.OUTER_HORIZONTAL_MARGIN

    /** Quickly operate the upper and lower padding. `341:9366` padding.top/bottom=8 */
    val QUICK_INSET_V = 8.dp

    /** Spacing between buttons: Reduce the spacing to give the four buttons greater content width. */
    val QUICK_GAP = 8.dp

    /** Left and right inner spacing of button text: Reduce the inner spacing, giving priority to ensuring that the longest copy is fully displayed. */
    val QUICK_PADDING_H = 8.dp
    val QUICK_PADDING_V = 12.dp

    /** Button rounded corners: consistent with the card below (12dp). */
    val QUICK_RADIUS = NIMSectionCardDefaults.CORNER_RADIUS

    /** Icon size. `341:9374` 24×24 */
    val QUICK_ICON_SIZE = 24.dp

    /** Spacing between icon and text. `341:9373` gap=2 */
    val QUICK_ICON_GAP = 2.dp

    /** Button text. `341:9386` 12px */
    val QUICK_TEXT_SIZE = 12.sp

    // ───────── Content area (2026-12-17 Unified card specifications set by group) ─────────

    /** Spacing between cards (consistent with group settings) */
    val CARD_GAP = 12.dp

    /** The left and right starting points of the text inside the card (consistent with the group settings) */
    val CARD_CONTENT_INSET = NIMSectionCardDefaults.CONTENT_INSET

    /** Row height of section title (group setting SectionTitle is the same as 32dp, vertically centered) */
    val SECTION_TITLE_HEIGHT = 32.dp

    /** Block title font size: black bold 16 (user 2026-12-17, consistent with group settings) */
    val SECTION_TITLE_SIZE = 16.sp

    /** List row height (set the same style 48dp for the group) */
    val ROW_HEIGHT = 48.dp

    /** Row main title font size (user 2026-12-17: 14, black) */
    val ROW_TITLE_SIZE = 14.sp

    /** The font size of the subtitle on the right side of the line (the same as the title on the left; gray) */
    val ROW_SUB_SIZE = 14.sp

    /** End of line arrow. `341:9323` 6×12 */
    val ROW_ARROW_WIDTH = 6.dp
    val ROW_ARROW_HEIGHT = 12.dp

    /** The top and bottom spacing between the Block button content and the card background (12dp for the bottom button in the same group) */
    val BLOCK_BUTTON_VERTICAL_PADDING = 12.dp

    /** Block button content line height (original 48dp, user 2026-12-17: reduced by 20dp → 28dp; text is centered, no right arrow) */
    val BLOCK_BUTTON_HEIGHT = 28.dp

    /** The distance from the bottom of the bottom Block button to the bottom of the page (user 2026-12-17: 20dp, to avoid being blocked by the bottom bar) */
    val BOTTOM_BUTTON_BOTTOM_GAP = NIMSectionCardDefaults.BOTTOM_BUTTON_BOTTOM_GAP

    /** Non-friend page: The distance between the Add Friend button and the preceding and following content blocks and content blocks (user 2026-12-24: 60dp). */
    val NON_FRIEND_SECTION_GAP = 60.dp

    /** Fixed spacing before the content on the right side of the line (subtitle/switch/arrow) */
    val ROW_TRAILING_GAP = NIMSectionCardDefaults.ROW_TRAILING_GAP
}
