/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme

/**
 * "Remove" cross in the selected list.
 *
 * ## Why take a commission on public components?
 *
 * It is used in the selected lists of "People Selector" and "Multi-Tab Selector".
 * The size is exactly the same as the drawing method (design draft `214:5993` / two 45° lines).
 * Each copy of `private` will be deemed as duplicate by `code_guard`.
 *
 * Both selectors belong to `:ui-contact`, so they can be shared directly.
 * It is not necessary to mention chatcore as cross-module.
 *
 * @param size Square side length; determined by the caller, default 24dp
 */
@Composable
fun SelectorRemoveCross(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
) {
    // Early color picking: Canvas's DrawScope is not a Composable context
    val color = NIMTheme.colors.onSurface
    Canvas(modifier = modifier.size(size)) {
        // Leave 33% on each end and 34% on the middle
        val inset = this.size.minDimension * 0.33f
        val stroke = this.size.minDimension * 0.075f
        drawLine(
            color = color,
            start = Offset(inset, inset),
            end = Offset(this.size.width - inset, this.size.height - inset),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(this.size.width - inset, inset),
            end = Offset(inset, this.size.height - inset),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}
