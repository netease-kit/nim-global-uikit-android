/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teamsetting

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.netease.yunxin.kit.chatcore.ui.component.NIMSectionCard

/**
 * Unified module card on the group settings page.
 *
 * User 2026-12-17 decided: hero The theme token is used at the bottom of the following pages
 * `NIMTheme.colors.sectionCardPageBackground` (default skin #EEF0F6),
 * Members / Setting / My Setting / Permission / leave are each an independent white rounded card.
 *
 * Geometry: white background, 12dp rounded corners; 12dp left and right between card and screen; 12dp between cards;
 * The top and bottom of the card content and card background are 16dp each; the starting point of the internal content of the card is 16dp.
 */
@Composable
internal fun TeamSettingCard(
    modifier: Modifier = Modifier,
    verticalPadding: Dp = TeamSettingMetrics.CARD_VERTICAL_PADDING,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    NIMSectionCard(
        modifier = modifier,
        cornerRadius = TeamSettingMetrics.CARD_RADIUS,
        outerHorizontalMargin = TeamSettingMetrics.CARD_OUTER_INSET,
        verticalPadding = verticalPadding,
        onClick = onClick,
        content = content,
    )
}
