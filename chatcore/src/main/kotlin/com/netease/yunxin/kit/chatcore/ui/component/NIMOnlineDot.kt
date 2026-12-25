/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme

/**
 * Online status dot.
 *
 * Unified style:
 * - Outer diameter 10dp, white inner stroke 1dp
 * - Online fill follows theme `presenceOnline` (default light color is `#34C759`)
 *
 * Use a white inner stroke on the line point and press it on the lower right corner of the avatar to ensure that the border can be seen clearly even on light-colored avatars.
 * Offline gray points are only reserved for callers who still need to display the offline status; the current conversation list, address book, chat header and business card page are only drawn when online.
 *
 * @param online true displays online green dots, false displays compatible offline gray dots
 * @param size The outer diameter of the dot, default 10dp
 * @param borderColor inner stroke color, default white; the page usually passes the current surface adaptation skin
 * @param borderWidth inner stroke width, default 1dp
 */
@Composable
fun NIMOnlineDot(
    online: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = ONLINE_DOT_DEFAULT_SIZE,
    borderColor: Color = Color.White,
    borderWidth: Dp = ONLINE_DOT_DEFAULT_BORDER,
) {
    val fill = if (online) NIMTheme.colors.presenceOnline else OnlineGrey
    Box(
        modifier = modifier
            .size(size)
            .background(fill, CircleShape)
            .border(width = borderWidth, color = borderColor, shape = CircleShape),
    )
}

/** Unify the outer diameter at the line point. */
internal val ONLINE_DOT_DEFAULT_SIZE: Dp = 10.dp

/** Uniform white inner stroke width at line point. */
internal val ONLINE_DOT_DEFAULT_BORDER: Dp = 1.dp

/** On the 80dp large avatar, shrink the line point inward so that the green dot presses against the circular edge of the avatar. */
val NIMOnlineDotLargeAvatarInset: Dp = 6.dp

/** Compatible with offline colors; currently each business page only draws online green dots when online. */
private val OnlineGrey = Color(0xFFC6C9D0)
