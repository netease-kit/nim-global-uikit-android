/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme

/**
 * Circular selection control.
 *
 * ## Three forms (user decision on 2026-12-09)
 *
 * | Status | Vision |
 * | --- | --- |
 * | Not selected | Transparent base + 1dp stroke `#E8EAF0` |
 * | Selected · Multiple selection | Solid `#0078FF` + **White check** |
 * | Selected · Single choice | Solid `#0078FF` + **White solid dot** |
 *
 * ## Why use dots instead of ticks for single selection?
 *
 * The design draft only draws multiple selections (checks). If you use the same check mark for single selection, the user cannot tell whether it is a single selection or multiple selection.
 * Will repeatedly click on the second person to test. The dots reuse the same circular outline and are semantically distinguished.
 * without having to introduce a set of square/diamond controls.
 *
 * ⚠️ The dots in the single-select state are **inferred design** (there is no sample in the design draft), and the adoption has been confirmed with the user.
 *
 * @param checked Is it selected?
 * @param singleSelect single selection mode (when selected, draw a dot instead of a check mark)
 * @param enabled Whether it is interactive. When false, the overall opacity is reduced.
 *   But **the selected one still remains selected** (just cannot be clicked)
 */
@Composable
fun MemberPickerCheck(
    checked: Boolean,
    singleSelect: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = MemberPickerMetrics.CHECK_SIZE,
) {
    val alpha = if (enabled) 1f else DisabledAlpha
    val colors = NIMTheme.colors

    Box(
        modifier = modifier
            .size(size)
            .then(
                if (checked) {
                    Modifier
                        .clip(CircleShape)
                        .background(colors.primary.copy(alpha = alpha))
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            if (singleSelect) {
                // Single choice: Internal solid dot
                Box(
                    modifier = Modifier
                        .size(MemberPickerMetrics.RADIO_DOT_SIZE)
                        .clip(CircleShape)
                        .background(colors.onPrimary.copy(alpha = alpha)),
                )
            } else {
                CheckMark(alpha = alpha)
            }
        } else {
            // Unselected: stroked circle.
            // Use Canvas instead of border(): the stroke of border is **inward**,
            // There will be a 0.5dp diameter difference from the design draft Ellipse's stroke (centered on the path).
            // Visible to the naked eye at small size.
            Canvas(modifier = Modifier.size(size)) {
                // 1dp stroke converted to px of current drawscope:
                // Use density instead of hard-coding 1f, otherwise the stroke thickness will be inconsistent under different screen densities.
                val strokePx = MemberPickerMetrics.CHECK_BORDER_WIDTH.toPx()
                drawCircle(
                    color = colors.divider.copy(alpha = alpha),
                    radius = this.size.minDimension / 2f - strokePx / 2f,
                    style = Stroke(width = strokePx),
                )
            }
        }
    }
}

/**White check mark. */
@Composable
private fun CheckMark(alpha: Float) {
    val checkColor = NIMTheme.colors.onPrimary
    Canvas(modifier = Modifier.size(MemberPickerMetrics.CHECK_SIZE)) {
        val w = size.width
        val h = size.height
        // The three points of the hook are selected according to the 20dp canvas ratio: starting point (6,10.5) → inflection point (9,13.5) → end point (14.5,7)
        // Consistent with the 8×5 bounding box of the design draft Vector 2435 (converted to this 20dp canvas)
        val path = Path().apply {
            moveTo(w * 0.30f, h * 0.52f)
            lineTo(w * 0.45f, h * 0.67f)
            lineTo(w * 0.72f, h * 0.36f)
        }
        drawPath(
            path = path,
            color = checkColor.copy(alpha = alpha),
            style = Stroke(
                width = w * 0.11f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

// ──Design draft final value──

/** Disable opacity. There is no correspondence with the design draft, so it is taken as 0.45 according to common gray setting standards. */
const val DisabledAlpha = 0.45f
