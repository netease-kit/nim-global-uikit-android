/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector.multi

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.im.contact.R
import com.netease.yunxin.kit.im.contact.selector.SelectorRemoveCross

/**
 * The horizontal bar is selected at the top. Design draft `341:2004`.
 *
 * ```
 * [avatar 44][avatar 44][avatar 44] ... [› 16×16]
 * ```
 *
 * Click the entire item to enter the "Selected List" pop-up layer - the user wants to confirm "Who did I select?"
 */
@Composable
fun MultiPickerSelectedStrip(
    selected: List<MultiPickerItem>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (selected.isEmpty()) return
    val arrowColor = NIMTheme.colors.onSurface

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(
                horizontal = MultiPickerMetrics.STRIP_PADDING_H,
                vertical = MultiPickerMetrics.STRIP_PADDING_V,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MultiPickerMetrics.STRIP_GAP),
    ) {
        selected.forEach { item ->
            NIMAvatar(
                url = item.avatarUrl,
                name = item.displayName,
                colorKey = item.conversationId,
                size = MultiPickerMetrics.STRIP_AVATAR,
            )
        }

        Spacer(Modifier.weight(1f))

        // Right arrow 16×16 (design draft `341:2005`)
        val arrowColor = NIMTheme.colors.onSurface
        Canvas(modifier = Modifier.size(MultiPickerMetrics.STRIP_ARROW_SIZE)) {
            val w = size.width
            val h = size.height
            val stroke = w * 0.14f
            drawLine(
                color = arrowColor,
                start = Offset(w * 0.32f, h * 0.2f),
                end = Offset(w * 0.68f, h * 0.5f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = arrowColor,
                start = Offset(w * 0.68f, h * 0.5f),
                end = Offset(w * 0.32f, h * 0.8f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Selected list popup.
 *
 * The same approach as the person selector: **Use BottomSheet instead of the full page**——
 * Most users click on the arrow just to confirm who has been selected, and then return to continue selecting after reading.
 * Entering the entire page will result in one more return and the list scroll position will be lost.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiPickerSelectedSheet(
    selected: List<MultiPickerItem>,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        scrimColor = NIMTheme.DialogScrim,
        containerColor = NIMTheme.colors.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MultiPickerMetrics.SHEET_INSET_H)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.multi_picker_selected_title),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = NIMTheme.colors.onSurface,
                modifier = Modifier.padding(
                    start = MultiPickerMetrics.ROW_INSET,
                    top = 8.dp,
                    bottom = 8.dp,
                ),
            )

            selected.forEach { item ->
                SelectedRow(item = item, onRemove = { onRemove(item.conversationId) })
            }
        }
    }
}

@Composable
private fun SelectedRow(
    item: MultiPickerItem,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MultiPickerMetrics.ROW_HEIGHT)
            .padding(horizontal = MultiPickerMetrics.ROW_INSET),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MultiPickerMetrics.ROW_GAP),
    ) {
        NIMAvatar(
            url = item.avatarUrl,
            name = item.displayName,
            colorKey = item.conversationId,
            size = MultiPickerMetrics.STRIP_AVATAR,
        )
        Text(
            text = item.displayName,
            fontSize = MultiPickerMetrics.NAME_SIZE,
            color = NIMTheme.colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(24.dp)
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            SelectorRemoveCross()
        }
    }
}
