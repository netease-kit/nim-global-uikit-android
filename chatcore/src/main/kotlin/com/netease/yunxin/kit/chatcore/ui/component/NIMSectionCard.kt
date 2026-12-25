/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme

/**
 * Group content card (group settings/shared by friends’ business cards).
 *
 * User 2026-12-17 Unified visual specifications:
 * - Rounded corners 12dp; card and screen left and right 12dp;
 * - 12dp between cards; 16dp above and below the card content and card background (the exit/Block button at the bottom is 12dp);
 * - The left and right starting points of text/line content within the card are 16dp.
 */
object NIMSectionCardDefaults {
    val CORNER_RADIUS: Dp = 12.dp
    val OUTER_HORIZONTAL_MARGIN: Dp = 12.dp
    val VERTICAL_PADDING: Dp = 16.dp
    val CONTENT_INSET: Dp = 16.dp
    val DIVIDER_HEIGHT: Dp = 0.5.dp
    val ROW_TRAILING_GAP: Dp = 8.dp
    val BOTTOM_BUTTON_BOTTOM_GAP: Dp = 20.dp
}

@Composable
fun NIMSectionCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = NIMSectionCardDefaults.CORNER_RADIUS,
    outerHorizontalMargin: Dp = NIMSectionCardDefaults.OUTER_HORIZONTAL_MARGIN,
    verticalPadding: Dp = NIMSectionCardDefaults.VERTICAL_PADDING,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = outerHorizontalMargin)
            .clip(shape)
            .background(NIMTheme.colors.sectionCardBackground)
            // Placed after the crop/background and before the padding: Click and ripple to cover the entire card (including top and bottom white space).
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
            .padding(vertical = verticalPadding),
        content = content,
    )
}

/**
 * In-card dividing line: 0.5dp thin line, from the starting point of the content (16dp) to the right side of the card.
 * Light color is taken from the old project `color_f5f8fc` = #F5F8FC; other skins are adapted by theme tokens.
 */
@Composable
fun NIMSectionDivider(
    startInset: Dp = NIMSectionCardDefaults.CONTENT_INSET,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startInset)
            .height(NIMSectionCardDefaults.DIVIDER_HEIGHT)
            .background(NIMTheme.colors.sectionCardDivider),
    )
}
