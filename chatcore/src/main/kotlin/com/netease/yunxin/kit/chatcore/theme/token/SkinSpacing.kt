/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme.token

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Spacing and size token.It does not change with skin and darkness, all skins share the same instance.
 *
 * **Value source**: `im-design/v2/stage.py` actual measurement, checked and confirmed with the designer on 2026-12-03.
 */
data class SkinSpacing(
    // ---- Universal spacing ladder ----
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,

    // ---- Line height (two sets of design drafts, cannot be mixed)----
    /**
     * Conversation list/address book row height (design draft `.row` / `.ct-row` = 64).
     *
     * Constitutes a 5:8 ratio with [listAvatarSize] 40: 40 + 12 × 2 = 64.
     */
    val listRowHeight: Dp = 64.dp,

    /**
     * Set the page row height (design draft `.set-row` = 60).
     *
     * 4dp shorter than list row - Settings page has higher information density and no avatar.
     */
    val settingRowHeight: Dp = 60.dp,

    // ---- Bubbles ----
    /** Bubble padding (horizontal) */
    val bubblePaddingH: Dp = 12.dp,
    /** Bubble padding (vertical) */
    val bubblePaddingV: Dp = 8.dp,
    /** Maximum width of bubble (design draft `.bub` max-width:250px) */
    val bubbleMaxWidth: Dp = 250.dp,
    /** Spacing between avatar and bubble */
    val avatarMessageGap: Dp = 8.dp,
    /** vertical spacing between messages */
    val messageVerticalGap: Dp = 4.dp,

    // ---- List ----
    /** List item inner margin (horizontal, design draft `.row` padding:0 12px) */
    val listItemPaddingH: Dp = 12.dp,
    /** List item padding (vertical) */
    val listItemPaddingV: Dp = 6.dp,
    /** List item element spacing (design draft `.row` gap:12px) */
    val listItemGap: Dp = 12.dp,

    // ---- Header bar and Tab ----
    /** Headrail height (design draft 56) */
    val navBarHeight: Dp = 56.dp,
    /** Header bar horizontal padding (design draft padding 0 20) */
    val navBarPaddingH: Dp = 20.dp,
    /** Tab Bar height (design draft 102) */
    val tabBarHeight: Dp = 102.dp,
    /** Search row height (Draft 64) */
    val searchRowHeight: Dp = 64.dp,
    /** Search box height (design draft 40) */
    val searchBoxHeight: Dp = 40.dp,

    // ---- Input field ----
    /** Input field height (design draft 56) */
    val inputBarHeight: Dp = 56.dp,

    // ---- Avatar size (design draft 40)----
    /** Avatar size in message bubble (design draft 40) */
    val avatarSize: Dp = 40.dp,
    /** The size of the avatar in the list (design draft 40, 64 lines, leaving 12 at the top and bottom) */
    val listAvatarSize: Dp = 40.dp,
    /** Set page profile card avatar size (design draft 56) */
    val profileAvatarSize: Dp = 56.dp,

    // ----Icon size (the design draft only has two levels: 24 / 28)----
    /** General icons (headbar, list, setting items) */
    val iconSize: Dp = 24.dp,
    /** Minimum touch hotspot for header bar and navigation actions; icon remains [iconSize]. */
    val touchTargetSize: Dp = 40.dp,
    /** Tab Bar Icon */
    val tabIconSize: Dp = 28.dp,

    // ----Group ----
    /** Gray band height between settings page/address book groups (design draft 8px) */
    val sectionGap: Dp = 8.dp,
    /** Address book partition header height (design draft `.sec-head` 32) */
    val sectionHeaderHeight: Dp = 32.dp,
)
