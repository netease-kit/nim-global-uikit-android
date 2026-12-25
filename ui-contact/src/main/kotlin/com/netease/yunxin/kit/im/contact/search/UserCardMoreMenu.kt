/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.contact.R

// ══════════════════════════════════════════════════════════════════
// "More" menu in the upper right corner
// ══════════════════════════════════════════════════════════════════

/**
 * The "More" drop-down menu in the upper right corner (required by user 2026-12-10).
 *
 * Two items: **Remarks** / **Delete Friend**.
 * Use `Dialog` + full-screen transparent click area to achieve "click external close",
 * Instead of using `DropdownMenu` - the latter's anchor point is positioned in this custom navigation bar
 * It's difficult to align below the button.
 */
@Composable
internal fun UserCardMoreMenu(
    onEditAlias: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnClickOutside = true,
            dismissOnBackPress = true,
            usePlatformDefaultWidth = false,
        ),
    ) {
        // Transparent full-screen layer: click on the blank space to close
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NIMTheme.DialogScrim)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onDismiss,
                ),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        top = UserCardMenuMetrics.MENU_TOP,
                        end = UserCardMetrics.NAV_INSET,
                    )
                    .width(UserCardMenuMetrics.MENU_WIDTH)
                    .clip(RoundedCornerShape(UserCardMenuMetrics.MENU_RADIUS))
                    .background(NIMTheme.colors.surface),
            ) {
                MenuItem(
                    text = stringResource(R.string.user_card_action_edit_alias),
                    color = NIMTheme.colors.onSurface,
                    onClick = onEditAlias,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(NIMTheme.colors.divider),
                )
                MenuItem(
                    text = stringResource(R.string.user_card_action_delete),
                    // Deleting friends is a destructive operation, use red
                    color = NIMTheme.colors.unreadBadge,
                    onClick = onDelete,
                )
            }
        }
    }
}

@Composable
private fun MenuItem(text: String, color: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(UserCardMenuMetrics.ITEM_HEIGHT)
            .clickable(onClick = onClick)
            .padding(horizontal = UserCardMenuMetrics.ITEM_PADDING_H),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(text = text, fontSize = 16.sp, color = color)
    }
}

/**
 * More menu sizes.
 *
 * The design draft does not draw this menu (`341:9295` only has the "..." button),
 * According to the convention of iOS system menu, the value is: entry 48 height, rounded corner 12, width 160.
 */
private object UserCardMenuMetrics {

    /** Position at the top of the menu: leave 4dp at the bottom edge of the navigation bar, visually sticking to the button */
    val MENU_TOP = 64.dp

    val MENU_WIDTH = 160.dp
    val MENU_RADIUS = 12.dp
    val ITEM_HEIGHT = 48.dp
    val ITEM_PADDING_H = 16.dp
}
