/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.im.contact.R

/**
 * A row of selectors.
 *
 * ## Layout (design draft `214:6122`)
 *
 * ```
 * [○20] gap12 [avatar 40] gap12 [name 16sp]
 *                            [Subtitle 12sp] ← Only if not selectable
 * ```
 *
 * Row height: optional 64; with subtitle (not optional) 72.
 *
 * ## Two manifestations of non-optional (user decision on 2026-12-09)
 *
 * - **Lower opacity for entire row** ([DisabledAlpha])
 * - **Reason displayed below the name**: "The limit has been reached"/"Already in the group", etc.
 *
 * ⚠️ Differences from the old project: The old project `selector_filter` **hides unselectable people from the list**
 * (`BaseContactSelectorActivity.java:217-228`). Hiding will allow users
 * "Can't find someone and don't know why", so here it is changed to display + gray + explain the reason.
 */
@Composable
fun MemberPickerRowItem(
    row: MemberPickerRow,
    singleSelect: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NIMTheme.colors
    val enabled = row.disabledReason == null
    val hasSub = row.disabledReason != null

    val rowHeight = if (hasSub) {
        MemberPickerMetrics.ROW_HEIGHT_WITH_SUB
    } else {
        MemberPickerMetrics.ROW_HEIGHT
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = rowHeight)
            // The entire row is still clickable when it is not selectable: the click is rejected by the ViewModel and a prompt may pop up.
            // It is easier for users to understand what happened than "no response at all".
            .clickable(onClick = onClick)
            .padding(horizontal = MemberPickerMetrics.ROW_INSET),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MemberPickerCheck(
            checked = row.selected,
            singleSelect = singleSelect,
            enabled = enabled,
        )

        Spacer(Modifier.width(MemberPickerMetrics.ROW_GAP))

        NIMAvatar(
            url = row.item.avatarUrl,
            name = row.item.displayName,
            colorKey = row.item.accountId,
            size = MemberPickerMetrics.AVATAR_SIZE,
            modifier = if (enabled) Modifier else Modifier.alpha(DisabledAlpha),
        )

        Spacer(Modifier.width(MemberPickerMetrics.ROW_GAP))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = row.item.displayName,
                fontSize = MemberPickerMetrics.NAME_SIZE,
                lineHeight = MemberPickerMetrics.NAME_LINE_HEIGHT,
                color = colors.onSurface.let { if (enabled) it else it.copy(alpha = DisabledAlpha) },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (row.disabledReason != null) {
                Spacer(Modifier.height(MemberPickerMetrics.NAME_SUB_GAP))
                Text(
                    text = disabledText(row.disabledReason),
                    fontSize = MemberPickerMetrics.SUB_SIZE,
                    lineHeight = MemberPickerMetrics.SUB_LINE_HEIGHT,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Convert the non-optional reasons into copywriting. */
@Composable
private fun disabledText(reason: DisabledReason): String = when (reason) {
    DisabledReason.LimitReached -> stringResource(R.string.member_picker_limit_reached)
    is DisabledReason.Excluded ->
        reason.reasonRes?.let { stringResource(it) }
            ?: stringResource(R.string.member_picker_excluded)
}
