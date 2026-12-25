/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.ui.component

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import com.netease.yunxin.kit.chatcore.theme.NIMTheme

/**
 * Full screen mask with cutouts.
 *
 * ## What problem does it solve?
 *
 * When you long-press a list item, you need to "dark the entire page, but the long-pressed item remains unchanged."
 * The intuitive approach is to add a `zIndex` to that item to cover the mask - but then it just floats above the mask,
 * The masking layer itself is still complete; the border is determined by the item background color, and the edges will be exposed under dark skin.
 *
 * This component is **real geometric hollowing**: the masking layer is a whole piece, and the [holeBounds] piece is missing in the middle.
 *
 * ## Why it must be full screen (without avoiding the system bar)
 *
 * The requirement is "Both the bottom TabBar and the top status bar must have masks." Therefore, this component should be placed in
 * **Position not constrained by `statusBarsPadding()` / `navigationBarsPadding()`**
 * (Inside the Activity root Box and outside the navigation content).
 *
 * If placed into a container that has been inset-avoided, the status bar and gesture bar areas will not be masked.
 *
 * ## About "Virtualization"
 *
 * This project **does not use** `Modifier.blur` to blur the mask layer, the reason is:
 *
 * 1. `Modifier.blur` fails silently (no crash, no error) when API < 31, minSdk 21
 *    most devicescannot see at allblur
 * 2. More importantly: blur acts on the entire Box and will also blur the boundaries of the holes.
 * A 60px gradient transition appears on the measured edge (#8E8E8E → #F7F7F7),
 * Conflicts with the requirement of "direct separation of masked layer and non-mask layer"
 *
 * The current effect is a solid color mask with sharp edges, and the layers are distinguished by the opacity of [scrimColor].
 * This is also the reason why the default alpha is 0.45 - the masking layer itself must be visible, and the blur is just a bonus.
 *
 * ## Hole digging implementation
 *
 * Use `Path.combine(Difference)` to do geometric subtraction - pure path operation,
 * Does not rely on `BlendMode.Clear` (the latter behaves inconsistently below API 29, while this project has minSdk = 21).
 *
 * @param holeBounds The area to be hollowed out, the coordinates are relative to the upper left corner of this component, the unit is px**.
 * When the width or height is 0, it degenerates into a normal full-screen mask.
 * @param modifier external modifier
 * @param holeCornerRadius Hole rounded corner.
 * **Default 0 (right angle)**——The user explicitly requested "there should be no transition between the masked layer and the non-mask layered area, and they should be divided directly."
 * Rounding the corners will create a gradient transition on the edge, which looks like "a round hole has been dug" rather than "a strip has been cut off".
 * The right angle is a hard boundary, where the masking layer ends and the content is exposed in place.
 * @param scrimColor mask color, **must follow the skin** (darker in dark colors)
 * @param onDismiss Callback when clicking on the "masked area" (non-hole area)
 */
@Composable
fun NIMScrimHole(
    holeBounds: Rect,
    modifier: Modifier = Modifier,
    holeCornerRadius: Dp = 0.dp,
    scrimColor: Color = NIMTheme.DialogScrim,
    onDismiss: () -> Unit = {},
) {
    // ⚠️ **Don’t add blur to the mask layer itself**.
    //
    // I wrote `Modifier.blur(blurRadius)` before, and a 60px gradient transition appeared on the edge of the measured hole.
    // (Smooth transition from #8E8E8E to #F7F7F7), the user clearly requested "no transition, split directly".
    //
    // Reason: blur acts on the entire Box, and the mask layer is drawn by drawWithContent inside the Box.
    // As a result, even the "boundary of the hole" was blurred.
    //
    // In addition, blurring a solid color mask itself is meaningless - what should be blurred is the content behind it.
    // But that requires off-screen screenshots, which is expensive and not supported by lower versions. Now that the mask is opaque white/black,
    // Clean and sharp edges are the correct result.
    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(holeBounds) {
                detectTapGestures { offset ->
                    // The area inside the hole belongs to the item that has been long-pressed. The click is left to it to handle itself and should not be regarded as "clicking to close the mask".
                    val insideHole = holeBounds.width > 0f &&
                        holeBounds.height > 0f &&
                        holeBounds.contains(offset)
                    if (!insideHole) onDismiss()
                }
            }
            .drawWithContent {
                // Do not call drawContent(): this component only has a mask layer and no sub-content.
                drawScrimWithHole(holeBounds, holeCornerRadius, scrimColor)
            },
    )
}

/**
 * Draw the "whole piece minus the hole" mask.
 *
 * 1. Outer path = full screen rectangle
 * 2. Hole = rounded rectangle
 * 3. `Difference` does subtraction
 * 4. One filling
 */
private fun DrawScope.drawScrimWithHole(
    holeBounds: Rect,
    holeCornerRadius: Dp,
    scrimColor: Color,
) {
    val full = Path().apply { addRect(Rect(Offset.Zero, size)) }

    val hasHole = holeBounds.width > 0f && holeBounds.height > 0f
    if (!hasHole) {
        drawPath(full, scrimColor)
        return
    }

    val radiusPx = holeCornerRadius.toPx()
    val hole = Path().apply {
        addRoundRect(
            RoundRect(rect = holeBounds, cornerRadius = CornerRadius(radiusPx, radiusPx)),
        )
    }

    drawPath(Path.combine(PathOperation.Difference, full, hole), scrimColor)
}
