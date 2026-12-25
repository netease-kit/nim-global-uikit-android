/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.chat.R

/**
 * Replace the bottom operation bar of the input area in multi-select mode。
 *
 * ## ⚠️ Missing design draft
 *
 * v4 Design draft（33 screen）**No multi-select mode drawn**——Not checked、no bottom bar。
 * only v4 Feature List No. 141/159 Line writes functional requirements：
 *
 * > Multiple choice（merge forward / forward one by one / Delete）
 *
 * So the visual here is**Existing by project token with IM convention**Take it，
 * Not copying the design draft：
 *
 * - The height inherits the height magnitude of the input area（56 + safe zone），Avoid page jumps when switching
 * - Three actions arranged equally，with icon + text
 * - All three actions are unavailable when no message is selected.（avoid「empty delete」）
 *
 * ## why not「merge forward」and「forward one by one」two buttons
 *
 * forward**target session**Can't choose yet（There is also no design draft for the forwarding selection page.）。
 * Nothing happens when you click a button, which is worse than no button at all.，Therefore, the forwarding related information will not be displayed for now.，
 * only keep「Delete」This is an action that can really be accomplished now。
 *
 * Wait until the forwarding page is in place，press here `selected.size > 1` decide to show
 * 「merge forward」Still「forward one by one」That’s it。
 *
 * @param selectedCount Number of selected messages
 * @param onDelete Delete selected
 * @param modifier external modifier
 */
@Composable
fun MultiSelectBar(
    selectedCount: Int,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    /** Multiple selection merge forwarding*/
    onMergeForward: () -> Unit = {},
    /** Multiple selection and forwarding one by one*/
    onSingleForward: () -> Unit = {},
) {
    val colors = NIMTheme.colors
    val enabled = selectedCount > 0

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface),
    ) {
        // A sense of separation consistent with the top edge of the input area：a very shallow line，avoid「Bottom bar appears out of thin air」
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.divider),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(BAR_HEIGHT)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            MultiSelectAction(
                icon = NIMTheme.icons.menu.forward.resolve(),
                label = stringResource(R.string.chat_multiselect_merge_forward),
                enabled = enabled,
                onClick = onMergeForward,
            )
            MultiSelectAction(
                icon = NIMTheme.icons.menu.forward.resolve(),
                label = stringResource(R.string.chat_multiselect_single_forward),
                enabled = enabled,
                onClick = onSingleForward,
            )
            MultiSelectAction(
                icon = NIMTheme.icons.menu.delete.resolve(),
                label = stringResource(R.string.chat_multiselect_delete),
                enabled = enabled,
                onClick = onDelete,
            )
        }
    }
}

/**
 * An action on the bottom bar。
 *
 * icon on top、Text below（IM Traffic arrangement of bottom rails），When unavailable, the overall 30% Transparency。
 */
@Composable
private fun MultiSelectAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val alpha = if (enabled) 1f else DISABLED_ALPHA
    val tint = NIMTheme.colors.onSurface.copy(alpha = alpha)

    Column(
        modifier = Modifier
            .width(TARGET_WIDTH)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(ICON_SIZE),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            color = tint,
        )
    }
}

/**
 * Bottom bar height。
 *
 * take 56：Close to the height of the single-line state of the input area，
 * Page height changes little when switching multiple selections，No「jump」。
 */
private val BAR_HEIGHT = 56.dp

/** Clickable width of a single action*/
private val TARGET_WIDTH = 72.dp

/** Action icon size*/
private val ICON_SIZE = 22.dp

/** Transparency when not available，Same as long press menu*/
private const val DISABLED_ALPHA = 0.3f
