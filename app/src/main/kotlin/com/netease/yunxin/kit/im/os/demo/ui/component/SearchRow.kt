/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier

/**
 * searchrow。
 *
 * Specifications (design draft `.searchrow` + `.search`):
 * - Line height 64, padding 12
 * - Search box: height 40, capsule shape, background `surfaceVariant`, left and right padding 15
 * - icon 24 + spacing 12 + placeholder 13sp
 *
 * Use `start`/`end` to arrange, and the icons in Arabic will be automatically moved to the right.
 */
@Composable
fun SearchRow(
    placeholder: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val colors = NIMTheme.colors
    val spacing = NIMTheme.spacing
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(spacing.searchRowHeight)
            .padding(horizontal = spacing.md, vertical = spacing.md),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(spacing.searchBoxHeight)
                .background(colors.surfaceVariant, NIMTheme.shapes.pill)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            NIMIcon24(
                imageVector = NIMTheme.icons.search.resolve(),
                contentDescription = null,
                tint = colors.inputHint,
            )
            Text(
                text = placeholder,
                style = NIMTheme.typography.searchHint,
                color = colors.inputHint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
