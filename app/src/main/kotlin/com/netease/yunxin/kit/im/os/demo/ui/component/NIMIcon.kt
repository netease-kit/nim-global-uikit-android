/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.ui.component

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.ui.Modifier

/**
 * Icon, supports RTL automatic mirroring.
 *
 * **Why this package is needed**: Directional icons (return arrow, right arrow, send, etc.) need to be flipped under RTL,
 * But `LocalLayoutDirection` only affects the layout and does not automatically flip the icon graphic itself.
 * So explicit `scaleX = -1` is required.
 *
 * usage:
 * ```kotlin
 * NIMIcon(NIMTheme.icons.arrowRight.resolve(), contentDescription = null, mirroredInRtl = true)
 * ```
 *
 * ⚠️ **Not all icons need to be mirrored**:
 * - To mirror: Back, Right Arrow, Forward, Play, Send (with directional semantics)
 * - No mirroring: search, gears, avatars, clocks, numbers (no direction semantics)
 */
@Composable
fun NIMIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    tint: Color,
    // ⚠️ modifier must be the "first optional parameter" - Compose official API guidelines.
    // This way callers can always write `Foo(...) { }` or `Foo(..., modifier = ...)` without ambiguity.
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    /*Whether to flip horizontally under RTL*/
    mirroredInRtl: Boolean = false,
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val rtlModifier = if (mirroredInRtl && isRtl) Modifier.scale(scaleX = -1f, scaleY = 1f) else Modifier

    Box(modifier = modifier.size(size)) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = tint,
            modifier = rtlModifier.matchParentSize(),
        )
    }
}

/*Convenience overloading of 24dp icons*/
@Composable
fun NIMIcon24(
    imageVector: ImageVector,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier,
    mirroredInRtl: Boolean = false,
) = NIMIcon(
    imageVector = imageVector,
    contentDescription = contentDescription,
    modifier = modifier,
    tint = tint,
    size = 24.dp,
    mirroredInRtl = mirroredInRtl,
)
