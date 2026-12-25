/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.im.contact.R
import com.netease.yunxin.kit.im.contact.model.ContactItem
import androidx.compose.ui.unit.dp

/**
 * The "Selected" bar at the top (design draft `214:5903`).
 *
 * ```
 * [avatar 44][avatar 44][avatar 44][avatar 44] ... [›]
 * ```
 *
 * The avatars are arranged horizontally, and they are cropped by the outer layer if they exceed the width of the screen (the design draft is a horizontal RecyclerView,
 * Row + cropping is used here because the selected number is limited by [MemberPickerConfig.maxSelectCount].
 * There is no need to scroll - the meaning of scrolling is only when a lot has been selected, and in that case it is more appropriate to click the arrow to enter the pop-up window).
 *
 * Click the entire line (or the arrow on the right) to enter the "Selected List" pop-up window.
 */
@Composable
fun MemberPickerSelectedStrip(
    selected: List<ContactItem>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (selected.isEmpty()) return
    val arrowColor = NIMTheme.colors.onSurface

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(MemberPickerMetrics.SELECTED_STRIP_HEIGHT)
            .clickable(onClick = onClick)
            .padding(
                horizontal = MemberPickerMetrics.SELECTED_STRIP_PADDING_H,
                vertical = MemberPickerMetrics.SELECTED_STRIP_PADDING_V,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MemberPickerMetrics.SELECTED_STRIP_GAP),
    ) {
        selected.forEach { item ->
            NIMAvatar(
                url = item.avatarUrl,
                name = item.displayName,
                colorKey = item.accountId,
                size = MemberPickerMetrics.SELECTED_STRIP_AVATAR,
            )
        }

        Spacer(Modifier.weight(1f))

        // Right arrow 6×12 (design draft `214:5904`)
        val arrowColor = NIMTheme.colors.onSurface
        Canvas(
            modifier = Modifier.size(
                width = MemberPickerMetrics.SELECTED_STRIP_ARROW_WIDTH,
                height = MemberPickerMetrics.SELECTED_STRIP_ARROW_HEIGHT,
            ),
        ) {
            val w = size.width
            val h = size.height
            drawLine(
                color = arrowColor,
                start = Offset(w * 0.1f, h * 0.08f),
                end = Offset(w * 0.9f, h * 0.5f),
                strokeWidth = w * 0.28f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = arrowColor,
                start = Offset(w * 0.9f, h * 0.5f),
                end = Offset(w * 0.1f, h * 0.92f),
                strokeWidth = w * 0.28f,
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * A pop-up window appears at the bottom of the "Selected List".
 *
 * ## Why is it a pop-up window instead of a separate page?
 *
 * The old project is also `BottomSheetDialog` (`BaseSelectedDialog`),
 * The design draft `214:5973` draws a full page, but that is to make the **status visible**——
 * The user clicks the arrow just to "see who I selected", and then returns to continue selecting after reading.
 * Entering a separate page will return one more time, and the list scroll position will be lost.
 *
 * ⚠️ If you want to make a full page according to the design draft, please tell me to make changes.
 *
 * Each row: avatar 44 + name + right side × (click to remove)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberPickerSelectedSheet(
    selected: List<ContactItem>,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = NIMTheme.colors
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
                .padding(horizontal = MemberPickerMetrics.CONTENT_INSET)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.member_picker_title_selected),
                fontSize = MemberPickerMetrics.NAV_TITLE_SIZE,
                color = NIMTheme.colors.onSurface,
                modifier = Modifier.padding(
                    start = MemberPickerMetrics.SELECTED_ROW_INSET,
                    top = 8.dp,
                    bottom = 8.dp,
                ),
            )

            selected.forEach { item ->
                SelectedRow(
                    item = item,
                    onRemove = { onRemove(item.accountId) },
                )
            }
        }
    }
}

@Composable
private fun SelectedRow(
    item: ContactItem,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MemberPickerMetrics.SELECTED_ROW_HEIGHT)
            .padding(horizontal = MemberPickerMetrics.SELECTED_ROW_INSET),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MemberPickerMetrics.SELECTED_ROW_GAP),
    ) {
        NIMAvatar(
            url = item.avatarUrl,
            name = item.displayName,
            colorKey = item.accountId,
            size = MemberPickerMetrics.SELECTED_AVATAR_SIZE,
        )
        Text(
            text = item.displayName,
            fontSize = MemberPickerMetrics.NAME_SIZE,
            lineHeight = MemberPickerMetrics.NAME_LINE_HEIGHT,
            color = NIMTheme.colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(MemberPickerMetrics.REMOVE_ICON_SIZE)
                .clip(CircleShape)
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            SelectorRemoveCross(size = MemberPickerMetrics.REMOVE_ICON_SIZE)
        }
    }
}
