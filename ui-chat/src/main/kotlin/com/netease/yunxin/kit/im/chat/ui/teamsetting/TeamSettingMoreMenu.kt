/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teamsetting

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.chat.R

/**
 * The drop-down pop-up layer for "More" in the group settings header bar.
 *
 * ## Design draft basis (`group-settings.html` g-info `.fmenu`)
 *
 * ```
 * .fmenu left:182 top:115 width:200 height:122 z-index:20
 *         background:#fff border-radius:14px
 *         box-shadow:0 8px 32px rgba(0,0,0,.16)
 *         overflow:hidden padding:12px 0
 * .fmenu .mi height:48 display:flex align-items:center gap:8 padding:0 13px
 *             font-size:16 color:#111
 * ```
 *
 * That is: width 200, rounded corner 14, item height 48, icon 24, text 16.
 * Height 122 = 12 + 48 + 48 + 12 (upper and lower padding 12, both 48).
 *
 * ## Positioning
 *
 * The elastic layer expands from below the button in the upper right corner and sticks to the end side (RTL automatic mirroring). Use full screen transparent mask to undertake
 * "Click outside to close", the elastic layer itself uses [Modifier.clickable] to swallow clicks to avoid penetrating and closing.
 *
 * @param anchorTopPadding The distance between the spring layer and the top of the page (need to avoid the status bar + header bar)
 * @param onDismiss Click the mask to close
 * @param onEditName Click "Edit Name"
 * @param onEditIntro Click "Edit Description"
 */
@Composable
fun TeamSettingMoreMenu(
    anchorTopPadding: Dp,
    onDismiss: () -> Unit,
    onEditName: () -> Unit,
    onEditIntro: () -> Unit,
) {
    // Mask: Cover the entire page, click any blank space to close. The color is transparent and only accepts gestures.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = null,
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = anchorTopPadding, end = TeamSettingMetrics.MORE_MENU_END_INSET)
                .width(TeamSettingMetrics.MORE_MENU_WIDTH)
                .shadow(
                    elevation = TeamSettingMetrics.MORE_MENU_SHADOW,
                    shape = RoundedCornerShape(TeamSettingMetrics.MORE_MENU_RADIUS),
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.16f),
                    spotColor = Color.Black.copy(alpha = 0.16f),
                )
                .clip(RoundedCornerShape(TeamSettingMetrics.MORE_MENU_RADIUS))
                .background(NIMTheme.colors.surface)
                // Swallow the click of the bullet layer itself to avoid triggering the mask's onDismiss.
                .clickable(
                    interactionSource = null,
                    indication = null,
                    // The empty callback of guard:allow is a deliberate "event interception". Clicking in the pop-up layer does not close the menu, and the menu items are processed by the internal MoreMenuItem.
                    onClick = {},
                )
                .padding(vertical = TeamSettingMetrics.MORE_MENU_PADDING_V),
        ) {
            MoreMenuItem(
                icon = NIMTheme.icons.groupName.resolve(),
                label = stringResource(R.string.team_setting_edit_name),
                onClick = onEditName,
            )
            MoreMenuItem(
                icon = NIMTheme.icons.groupIntro.resolve(),
                label = stringResource(R.string.team_setting_edit_intro),
                onClick = onEditIntro,
            )
        }
    }
}

/** Elastic layer single item: icon 24 + text 16, height 48, left inner spacing 13.*/
@Composable
private fun MoreMenuItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(TeamSettingMetrics.MORE_MENU_ITEM_HEIGHT)
            .clickable(onClick = onClick)
            .padding(horizontal = TeamSettingMetrics.MORE_MENU_ITEM_PADDING_H),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = NIMTheme.colors.onSurface,
            modifier = Modifier.size(TeamSettingMetrics.MORE_MENU_ICON),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            fontSize = 16.sp,
            color = NIMTheme.colors.onSurface,
            textAlign = TextAlign.Start,
        )
    }
}

/** Contents of the "More" button in the header bar: three horizontal points, 36×36 circular hot zone.*/
@Composable
fun TeamSettingMoreButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(TeamSettingMetrics.MORE_BUTTON_SIZE)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = NIMTheme.icons.headerMore.resolve(),
            contentDescription = stringResource(R.string.team_setting_more),
            tint = NIMTheme.colors.onSurface,
            modifier = Modifier.size(TeamSettingMetrics.MORE_BUTTON_ICON),
        )
    }
}
