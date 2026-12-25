/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.list

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme

/**
 * Multiple choice checkbox。
 *
 * ## Why use self-drawn circles instead of Material Checkbox
 *
 * Material of Checkbox Yes 18dp square belt 2dp rounded corners，Visual weight is too heavy。
 * IM The multiple choice convention is**round**（WeChat/Telegram/WhatsApp All），
 * Echoing the round shape of the avatar，Scanning a line is softer than a square。
 *
 * ## Why does the unselected state have a stroke?
 *
 * Without strokes「Not selected」Doesn't exist on a light background，
 * Users cannot see that they can click here。1.5dp Stroke + Transparent filling is a restrained and clear approach。
 */
@Composable
internal fun SelectionCircle(
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = NIMTheme.colors

    Box(
        modifier = Modifier
            .padding(top = SELECTION_TOP)
            .size(SELECTION_SIZE)
            .clip(CircleShape)
            .then(
                if (selected) {
                    Modifier.background(colors.primary)
                } else {
                    Modifier.border(SELECTION_STROKE, colors.divider, CircleShape)
                },
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            // Check mark：draw with two lines，Save one resource search compared to the citation icon，
            // And can ensure accurate alignment with the center of the circle
            Canvas(modifier = Modifier.size(SELECTION_SIZE)) {
                val w = size.width
                val h = size.height
                val stroke = w * 0.14f
                drawLine(
                    color = Color.White,
                    start = Offset(w * 0.26f, h * 0.52f),
                    end = Offset(w * 0.44f, h * 0.70f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color.White,
                    start = Offset(w * 0.44f, h * 0.70f),
                    end = Offset(w * 0.75f, h * 0.33f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

/** Check circle diameter*/
internal val SELECTION_SIZE = 22.dp

/** Check the spacing between circles and lines*/
internal val SELECTION_GAP = 8.dp

/** Move the check circle downward relative to the top of the row：Roughly flush with the vertical center of a single row of bubbles*/
internal val SELECTION_TOP = 8.dp

/** The stroke width of the unselected state*/
internal val SELECTION_STROKE = 1.5.dp

// ── emoticon ──────────────────────────────────────────────────

/** Mark background color。✅ Design draft `214:2083` / `214:2091`：`rgba(0.941,0.948,0.960)` = `#F0F2F5`*/
private val REACTION_CHIP_BG = Color(0xFFF0F2F5)

/** corner mark stroke color。✅ Design draft `214:2083` / `214:2091`：`strokes #FFFFFF`*/
private val REACTION_CHIP_STROKE = Color(0xFFFFFFFF)
