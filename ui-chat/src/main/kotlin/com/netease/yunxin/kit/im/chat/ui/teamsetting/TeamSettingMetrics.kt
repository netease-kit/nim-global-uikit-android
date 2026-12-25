/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teamsetting

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.ui.component.NIMSectionCardDefaults

/**
 * Group settings home page size constant.
 *
 * ✅ All measured values ​​from the main page `214:5364` of the design draft `group-settings.html`
 * (See README.md "Special features of the page" and HTML inline style in the same directory).
 * The design draft is a 402 wide canvas, here it is mapped directly according to 1dp=1px.
 */
object TeamSettingMetrics {
    /** Left and right inner margins of the content area (design draft x=20)*/
    val CONTENT_INSET = 20.dp

    /** Rounded corners for group settings page cards (old project 8dp + 4dp = 12dp)*/
    val CARD_RADIUS = NIMSectionCardDefaults.CORNER_RADIUS

    /** The distance between the card and the left and right edges of the screen (user 2026-12-17: 12dp)*/
    val CARD_OUTER_INSET = NIMSectionCardDefaults.OUTER_HORIZONTAL_MARGIN

    /** The top and bottom spacing between the card content and the card background (user 2026-12-17: unified 16dp)*/
    val CARD_VERTICAL_PADDING = NIMSectionCardDefaults.VERTICAL_PADDING

    /** The top and bottom spacing between the bottom exit button content and the card background (user 2026-12-17: 12dp)*/
    val BOTTOM_BUTTON_VERTICAL_PADDING = 12.dp

    /** Bottom exit button content row height (original 48dp, user 2026-12-17: reduced by 20dp → 28dp; text is centered, no right arrow)*/
    val BOTTOM_BUTTON_HEIGHT = 28.dp

    /** The spacing between the bottom exit button and the bottom of the page (user 2026-12-17: 20dp, to avoid being blocked by the bottom bar)*/
    val BOTTOM_BUTTON_BOTTOM_GAP = NIMSectionCardDefaults.BOTTOM_BUTTON_BOTTOM_GAP

    /** Fixed spacing before the content on the right side of the line (subtitle/switch/arrow)*/
    val ROW_TRAILING_GAP = NIMSectionCardDefaults.ROW_TRAILING_GAP

    /** The vertical spacing between cards/cards and leaves (12dp between blocks in the old project)*/
    val CARD_GAP = 12.dp

    /** The left and right starting points of the internal content of the card (16dp in the old project block; another 12dp for the outer page)*/
    val CARD_CONTENT_INSET = NIMSectionCardDefaults.CONTENT_INSET

    /** Normal row height. Refer to the line height of the old project `team_setting_activity.xml` which is 48dp (the text is vertically centered).*/
    val ROW_HEIGHT = 48.dp

    /** Block title is high (design draft 32)*/
    val SECTION_TITLE_HEIGHT = 32.dp

    /** Diameter of group avatar (design draft 80×80)*/
    val GROUP_AVATAR = 80.dp

    /**
     * Member avatar diameter.
     *
     * Design draft `.m .av{width:44px}`, user request changed to **36dp** on 2026-12-09
     * (With "halving the spacing + removing horizontal scrolling and changing to an adaptive grid", the whole piece becomes more compact).
     */
    val MEMBER_AVATAR = 36.dp

    /**
     * Horizontal spacing between member columns.
     *
     * 2026-12-09 User request "reduce the gap by half": original design draft `.members{gap:20.5}`
     * Halved to 10. Members are changed to a grid that adapts the number of columns to the screen width (no longer scrolling horizontally),
     * So here we only control the space between columns and rows.
     *
     * 2026-12-23 User confirmed "Add + 5 members, a total of 6 slots, the 6th one is carded with a right rounded edge
     * (12dp from screen right) cropped in half". Press the 361dp screen of this machine (right edge of the card x=349.1,
     * Member rows from left x=28) Derivation: 5×(48+gap) + 48/2 = 349.1-28 = 321.1 →
     * With gap ≈ 11dp the 6th one is exposed at about 26dp (54%), which is nearly half.
     */
    val MEMBER_GAP = 11.dp

    /** Member single column width (accommodating the widest name, narrowed by 36dp of avatar)*/
    val MEMBER_COL_WIDTH = 48.dp

    /** Member name (design draft `.m .nm{font-size:12}`)*/
    val MEMBER_NAME_SIZE = 12.sp

    /** The distance between the avatar and the name (design draft `.m{gap:8}`)*/
    val MEMBER_AVATAR_NAME_GAP = 8.dp

    /**
     * Put several members in one row (excluding "add" slot).
     *
     * 2026-12-09 User final caliber: **Fixed 5 members in a row**,
     * Including "Add", there are 6 slots in total, one line is filled, no line breaks, no scrolling,
     * Exceeding members will be truncated directly (no special processing will be done for wide screen).
     */
    const val MEMBER_ROW_SLOTS = 5

    /**
     * The maximum number of members displayed in the member area (= the number of slots in a row).
     *
     * Consistent with [MEMBER_ROW_SLOTS]: ViewModel only loads so many,
     * The "Ellipsis/More Members" entry is no longer displayed.
     */
    const val MEMBER_PREVIEW_LIMIT = MEMBER_ROW_SLOTS

    /**
     * Head blurred background height.
     *
     * ✅ Design draft `.hero{top:0;width:402px;height:260px}`.
     * The user provides a blurred finished image (700×544), no blur is added during runtime
     * (`Modifier.blur` requires API 31, this project minSdk 21).
     */
    val HERO_HEIGHT = 260.dp

    /** Starting position of the whitening gradient (design draft `.veil{top:205px;height:57px}`)*/
    val HERO_VEIL_TOP = 205.dp
    val HERO_VEIL_HEIGHT = 57.dp

    /** Switch capsule width (design draft 44×24)*/
    val SWITCH_WIDTH = 44.dp

    /** Switch capsule height*/
    val SWITCH_HEIGHT = 24.dp

    /** Switch slider diameter (design draft 20)*/
    val SWITCH_KNOB = 20.dp

    /** chevron arrow size*/
    val CHEVRON = 18.dp

    /** Group name (design draft 22 / 600)*/
    val GROUP_NAME_SIZE = 22.sp

    /** Internal item title/right subtitle font size (user 2026-12-17: unified 14)*/
    val BODY_SIZE = 14.sp

    /** The font size of the subtitle/auxiliary text (number of members, etc.) on the right side of the line (user 2026-12-17: consistent with the item title)*/
    val SUBTITLE_SIZE = 14.sp

    /** Block title font size (Design Draft 16 / #333)*/
    val SECTION_TITLE_SIZE = 16.sp

    /** Description font size (design draft 16 / line height 24)*/
    val DESC_SIZE = 16.sp
    val DESC_LINE_HEIGHT = 24.sp

    /** The maximum number of lines that can be displayed when the group profile is collapsed. If it exceeds the number of lines, "... more" will be displayed at the end of the line.*/
    const val INTRO_MAX_LINES = 3

    /**
     * The "more / less" at the end of the group introduction line occupies a wider space.
     *
     * This is the width of the `inlineContent` placeholder, which is slightly wider than the actual width of the text.
     * Prevent more from being cut off by half a character on the right side. The text itself is in 16sp, so 4 letters are about 36dp.
     */
    val INTRO_MORE_WIDTH = 44.sp

    /**
     * The spacing between the group avatar line and the group introduction.
     *
     * ✅ Design draft `.avatar{top:154;height:80}` (lower edge 234) → `.para{top:262}` = 28dp.
     * Writing 12dp will make the overall introduction about 16dp higher (the actual measurement on the real machine is 202.6dp, the target is about 218dp).
     */
    val HERO_INTRO_GAP = 28.dp

    /**
     * Bottom of group introduction → spacing between group member titles.
     *
     * ✅ Design draft `.para{top:262;height:78}` (lower edge 340) → Members title y=377 = 37dp.
     * Writing 20dp will be too tight (22dp measured on real machine).
     */
    val HERO_TO_MEMBERS_GAP = 35.dp

    /** Split line height (design draft 1px #EEEFF7)*/
    val DIVIDER = 1.dp

    // ── Headbar "More" button and drop-down pop-up layer (design draft g-info `.fmenu`) ──

    /** Head bar "More" button hot area side length (user specified 36×36 on 2026-12-09)*/
    val MORE_BUTTON_SIZE = 36.dp

    /** Icon size within the button (inheriting the 24dp visual size of the three-dot icon in the chat header bar)*/
    val MORE_BUTTON_ICON = 24.dp

    /** Spring layer width (design draft `.fmenu{width:200px}`)*/
    val MORE_MENU_WIDTH = 200.dp

    /** Spring layer rounded corners (design draft `.fmenu{border-radius:14px}`)*/
    val MORE_MENU_RADIUS = 14.dp

    /** Spring layer shadow (design draft `0 8px 32px rgba(0,0,0,.16)`, take blur radius 16/offset 8)*/
    val MORE_MENU_SHADOW = 16.dp

    /** Top and bottom padding of elastic layer (design draft `.fmenu{padding:12px 0}`)*/
    val MORE_MENU_PADDING_V = 12.dp

    /** The height of the elastic layer single item (design draft `.fmenu .mi{height:48px}`)*/
    val MORE_MENU_ITEM_HEIGHT = 48.dp

    /** The left and right inner spacing of the elastic layer (design draft `.fmenu .mi{padding:0 13px}`)*/
    val MORE_MENU_ITEM_PADDING_H = 13.dp

    /** Spring layer single item icon size (design draft inline svg 24×24)*/
    val MORE_MENU_ICON = 24.dp

    /** The margin on the end side of the elastic layer is kept visually aligned with the padding (20) on the right side of the header bar.*/
    val MORE_MENU_END_INSET = 12.dp

    /** The gap between the elastic layer and the header bar (expand below the button, leave a little breath)*/
    val MORE_MENU_TOP_GAP = 6.dp

    /** Height of the header bar (consistent with chatcore `spacing.navBarHeight`, used for elastic layer anchor point calculation)*/
    val NAV_BAR_HEIGHT = 56.dp
}
