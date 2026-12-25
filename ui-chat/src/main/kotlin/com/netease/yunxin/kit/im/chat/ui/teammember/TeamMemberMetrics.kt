/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teammember

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Group member list page size constant.
 *
 * ✅ All from Ardot design draft `214:5611` (page title "Members", 402×874 canvas),
 * 1dp = 1px direct mapping. **Do not mix with `TeamSettingMetrics`** ——
 * That is the "10 member small grid" on the group settings homepage (avatar 36dp), and this page is an independent list page (avatar 40dp).
 *
 * ## Numerical sources are marked one by one.
 *
 * | Constant | Value | Source of design draft |
 * | --- | --- | --- |
 * | [NAV_BAR_HEIGHT] | 60 | `214:5710` Frame 1321316277 height=60 |
 * | [NAV_BAR_INSET] | 12 | Same as above padding.left/right=12 |
 * | [NAV_ACTION_SIZE] | 44 | `214:5717` / `214:5721` width=height=44 |
 * | [NAV_ICON_SIZE] | 24 | `214:5720` / `214:5724` width=height=24 |
 * | [NAV_TITLE_SIZE] | 16sp | `214:5711` fontSize=16 Semibold |
 * | [CONTENT_INSET] | 8 | `214:5622` padding.left/right=8 |
 * | [SEARCH_WRAP_PADDING] | 12 | `214:5704` padding=12 |
 * | [SEARCH_HEIGHT] | 40 | `214:5705` height=40 cornerRadius=20 |
 * | [SEARCH_RADIUS] | 20 | Same as above |
 * | [SEARCH_ICON_SIZE] | 24 | `214:5706` width=height=24 |
 * | [SEARCH_TEXT_SIZE] | 13sp | `214:5709` fontSize=13 |
 * | [MEMBER_ROW_HEIGHT] | 64 | `214:5639` height=64 |
 * | [MEMBER_ROW_INSET] | 12 | Same as above padding.left/right=12 |
 * | [MEMBER_ROW_GAP] | 12 | Same as above gap=12 |
 * | [MEMBER_AVATAR] | 40 | `214:5652` width=height=40 |
 * | [MEMBER_NAME_SIZE] | 16sp | `214:5646` textStyle 16 |
 */
object TeamMemberMetrics {

    // ──────── Headbar ─────────

    /** Header height. Design draft `214:5710` h=60*/
    val NAV_BAR_HEIGHT = 60.dp

    /** The left and right padding of the header bar. Design draft `214:5710` padding=12*/
    val NAV_BAR_INSET = 12.dp

    /** Headbar button hot area. Design draft `214:5717` / `214:5721` are both 44×44*/
    val NAV_ACTION_SIZE = 44.dp

    /** Header icon. Design Draft `214:5720` 24×24*/
    val NAV_ICON_SIZE = 24.dp

    /** The font size of the header column title. Design draft `214:5711` fontSize=16 Semibold*/
    val NAV_TITLE_SIZE = 16.sp

    // ───────── Content area ─────────

    /** The left and right padding of the content area. Design draft `214:5622` padding.left/right=8*/
    val CONTENT_INSET = 8.dp

    /** The inner spacing around the outer layer of the search area. Design draft `214:5704` padding=12*/
    val SEARCH_WRAP_PADDING = 12.dp

    /** Search box height. Design draft `214:5705` height=40*/
    val SEARCH_HEIGHT = 40.dp

    /** Search box rounded corners (capsule). Design draft `214:5705` cornerRadius=20 = half the height*/
    val SEARCH_RADIUS = 20.dp

    /** The left and right padding of the search box. Design draft `214:5705` padding.left/right=15*/
    val SEARCH_INNER_INSET = 15.dp

    /** The spacing between the search icon and text. Design draft `214:5705` gap=12*/
    val SEARCH_ICON_GAP = 12.dp

    /** Search icon size. Design Draft `214:5706` 24×24*/
    val SEARCH_ICON_SIZE = 24.dp

    /** Search text font size. Design draft `214:5709` fontSize=13*/
    val SEARCH_TEXT_SIZE = 13.sp

    /** Clear button. The design draft has not been drawn yet. Take 16dp according to the common size in the search box.*/
    val SEARCH_CLEAR_SIZE = 16.dp

    // ───────── Member row ─────────

    /** Member row height. Design draft `214:5639` height=64*/
    val MEMBER_ROW_HEIGHT = 64.dp

    /**
     * Row height with search subtitle.
     *
     * Design draft `214:5611` has no subtitle sample (that screen is copied from the conversation list, and the subtitle is hidden).
     * The subtitle request comes from the user 2026-12-09 "2 display", corresponding to the old project
     * `tvUserNameSub` behavior of `BaseTeamMemberListAdapter`.
     *
     * Calculation: name 18 + gap 2 + subtitle 15 = 35, leaving 18.5 above and below → 72.
     */
    val MEMBER_ROW_HEIGHT_WITH_SUB = 72.dp

    /** The left and right padding of member rows. Design draft `214:5639` padding=12*/
    val MEMBER_ROW_INSET = 12.dp

    /** The distance between the avatar and the name. Design draft `214:5639` gap=12*/
    val MEMBER_ROW_GAP = 12.dp

    /** Member avatar diameter. Design Draft `214:5652` 40×40*/
    val MEMBER_AVATAR = 40.dp

    /** Font size of member's name. Design draft `214:5646` 16*/
    val MEMBER_NAME_SIZE = 16.sp

    /** Line height of member names. The font size of 16 in the design draft corresponds to the line height of 18 (the same proportion as the header column title)*/
    val MEMBER_NAME_LINE_HEIGHT = 18.sp

    /** Search for subtitle font size. Old project `tvUserNameSub` 12sp*/
    val MEMBER_SUB_SIZE = 12.sp

    /** Search subtitle row height*/
    val MEMBER_SUB_LINE_HEIGHT = 15.sp

    /** Spacing between name and subtitle*/
    val MEMBER_NAME_SUB_GAP = 2.dp

    // ──────── Character tag (old project normal skin)─────────

    /**
     * Character label size and style are all the same as the old project
     * `tvIdentify` of `teamkit-ui/res-normal/layout/team_member_list_item.xml`:
     *
     * - `paddingStart=12dp / paddingTop=4dp / paddingEnd=12dp / paddingBottom=4dp`
     * - `textSize=12dp` (misuse of dp in XML, with `tools:ignore="SpUsage"`)
     * - `textColor=#656a72`
     * - Background `bg_item_team_owner`: `corners=12dp`, `solid=#f7f7f7`, `stroke=1dp #d6d8db`
     *
     * ⚠️ Under the normal skin **the styles of group owners and administrators are exactly the same**, only the copywriting is different
     * (`TeamMemberListAdapter.java:82-90`). fun skins use different colors,
     * However, this project currently only has a set of normal group member list skins, so the second set will not be introduced.
     */
    val ROLE_TAG_H_INSET = 12.dp
    val ROLE_TAG_V_INSET = 4.dp
    val ROLE_TAG_RADIUS = 12.dp
    val ROLE_TAG_TEXT_SIZE = 12.sp
    val ROLE_TAG_BORDER = 1.dp

    /** Minimum spacing between role label and name area to prevent long names from squeezing the label to the edge*/
    val ROLE_TAG_GAP = 8.dp
}
