/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teamsetting

import androidx.compose.runtime.Composable
import com.netease.yunxin.kit.chatcore.ui.component.NIMSectionDivider

/**
 * Group sets the dividing line between rows of cards.
 *
 * Refer to `markLine/historyLine/...` of the old project `team_setting_activity.xml`:
 * Height 0.5dp, starting from the content starting point (16dp) and extending to the right side of the card; light color value is `color_f5f8fc`
 * (#F5F8FC), the rest of the skins are adapted by [NIMTheme.colors.sectionCardDivider].
 */
@Composable
internal fun TeamSettingDivider() {
    NIMSectionDivider(startInset = TeamSettingMetrics.CARD_CONTENT_INSET)
}
