/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.search

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme

/**
 * Business card page icon.
 *
 * Use `Canvas` to draw all paths, no characters or bitmaps (existing practice in the project):
 * Characters change shape in different fonts, and bitmaps appear gray on dark skin.
 */

/** Navigation "More": three horizontal dots. Design draft `more` icon for `341:9107`. */
@Composable
internal fun UserCardNavMoreIcon() {
    val color = NIMTheme.colors.onSurface
    Canvas(modifier = Modifier.size(24.dp)) {
        val r = size.width * 0.075f
        val cy = size.height / 2f
        listOf(0.21f, 0.5f, 0.79f).forEach { fx ->
            drawCircle(color = color, radius = r, center = Offset(size.width * fx, cy))
        }
    }
}

/**
 * Quick actions · Messages.
 *
 * A rounded bubble with a lower left tail. Use cubic Bezier approximation for fillets,
 * It's closer to the organic shape of the design than `drawRoundRect` + drawing the tail alone.
 */
@Composable
internal fun UserCardIconMessage() {
    val color = NIMTheme.colors.onSurface
    Canvas(modifier = Modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        drawPath(
            path = Path().apply {
                moveTo(w * 0.17f, h * 0.5f)
                cubicTo(w * 0.17f, h * 0.27f, w * 0.32f, h * 0.16f, w * 0.5f, h * 0.16f)
                cubicTo(w * 0.68f, h * 0.16f, w * 0.83f, h * 0.31f, w * 0.83f, h * 0.5f)
                cubicTo(w * 0.83f, h * 0.69f, w * 0.68f, h * 0.84f, w * 0.5f, h * 0.84f)
                lineTo(w * 0.32f, h * 0.84f)
                lineTo(w * 0.22f, h * 0.9f)
                lineTo(w * 0.26f, h * 0.78f)
                cubicTo(w * 0.2f, h * 0.71f, w * 0.17f, h * 0.61f, w * 0.17f, h * 0.5f)
            },
            color = color,
            style = Stroke(width = w * 0.07f, join = StrokeJoin.Round),
        )
    }
}

/**
 * The base side length of the icon SVG.
 *
 * The three SVGs provided by the user (video call/audio call/search) are all in the 24×24 coordinate system.
 * When drawing, scale according to the `canvas width / 24` ratio to ensure that the shape remains unchanged at any dp size.
 */
private const val ICON_VIEWPORT = 24f

/**
 * Quick operations · Video call.
 *
 * From user-supplied `video_call.svg` (24×24, solid padding).
 */
@Composable
internal fun UserCardIconVideo() {
    val color = NIMTheme.colors.onSurface
    Canvas(modifier = Modifier.size(UserCardMetrics.QUICK_ICON_SIZE)) {
        // Graphics are mapped proportionally to the actual canvas size using SVG's 24-base ratio
        val s = size.width / ICON_VIEWPORT
        val p = Path()
        p.moveTo(11.942f * s, 4.34f * s)
        p.cubicTo(14.446f * s, 4.467f * s, 16.491f * s, 6.322f * s, 16.916f * s, 8.736f * s)
        p.lineTo(20.034f * s, 6.937f * s)
        p.cubicTo(21.367f * s, 6.167f * s, 23.034f * s, 7.13f * s, 23.034f * s, 8.669f * s)
        p.lineTo(23.034f * s, 15.328f * s)
        p.cubicTo(23.034f * s, 16.868f * s, 21.367f * s, 17.831f * s, 20.034f * s, 17.061f * s)
        p.lineTo(16.991f * s, 15.303f * s)
        p.cubicTo(16.839f * s, 18.016f * s, 14.659f * s, 20.188f * s, 11.942f * s, 20.326f * s)
        p.lineTo(11.668f * s, 20.333f * s)
        p.lineTo(6.333f * s, 20.333f * s)
        p.cubicTo(3.48f * s, 20.333f * s, 1.15f * s, 18.092f * s, 1.007f * s, 15.275f * s)
        p.lineTo(1f * s, 15f * s)
        p.lineTo(1f * s, 9.666f * s)
        p.cubicTo(1f * s, 6.721f * s, 3.388f * s, 4.333f * s, 6.333f * s, 4.333f * s)
        p.lineTo(11.668f * s, 4.333f * s)
        p.lineTo(11.942f * s, 4.34f * s)
        p.close()
        p.moveTo(6.333f * s, 5.833f * s)
        p.cubicTo(4.217f * s, 5.833f * s, 2.501f * s, 7.549f * s, 2.5f * s, 9.666f * s)
        p.lineTo(2.5f * s, 15f * s)
        p.cubicTo(2.501f * s, 17.117f * s, 4.217f * s, 18.833f * s, 6.333f * s, 18.833f * s)
        p.lineTo(11.668f * s, 18.833f * s)
        p.cubicTo(13.784f * s, 18.833f * s, 15.5f * s, 17.117f * s, 15.501f * s, 15f * s)
        p.lineTo(15.501f * s, 9.666f * s)
        p.cubicTo(15.5f * s, 7.55f * s, 13.784f * s, 5.834f * s, 11.668f * s, 5.833f * s)
        p.lineTo(6.333f * s, 5.833f * s)
        p.close()
        p.moveTo(21.701f * s, 8.669f * s)
        p.cubicTo(21.701f * s, 8.156f * s, 21.145f * s, 7.836f * s, 20.701f * s, 8.092f * s)
        p.lineTo(17f * s, 10.227f * s)
        p.lineTo(17f * s, 13.769f * s)
        p.lineTo(20.701f * s, 15.905f * s)
        p.cubicTo(21.145f * s, 16.162f * s, 21.701f * s, 15.842f * s, 21.701f * s, 15.328f * s)
        p.lineTo(21.701f * s, 8.669f * s)
        p.close()
        drawPath(path = p, color = color)
    }
}

/**
 * Quick operations · Audio calls.
 *
 * From user-supplied `audio_call.svg` (24×24, solid padding).
 */
@Composable
internal fun UserCardIconAudio() {
    val color = NIMTheme.colors.onSurface
    Canvas(modifier = Modifier.size(UserCardMetrics.QUICK_ICON_SIZE)) {
        // Graphics are mapped proportionally to the actual canvas size using SVG's 24-base ratio
        val s = size.width / ICON_VIEWPORT
        val p = Path()
        p.moveTo(7.626f * s, 2.5f * s)
        p.cubicTo(8.289f * s, 2.5f * s, 8.925f * s, 2.764f * s, 9.394f * s, 3.232f * s)
        p.cubicTo(9.862f * s, 3.701f * s, 10.126f * s, 4.337f * s, 10.126f * s, 5f * s)
        p.lineTo(10.126f * s, 7.626f * s)
        p.cubicTo(10.126f * s, 8.014f * s, 10.036f * s, 8.397f * s, 9.862f * s, 8.744f * s)
        p.cubicTo(9.689f * s, 9.091f * s, 9.436f * s, 9.393f * s, 9.126f * s, 9.626f * s)
        p.lineTo(8.722f * s, 9.93f * s)
        p.lineTo(8.692f * s, 9.961f * s)
        p.cubicTo(8.685f * s, 9.973f * s, 8.679f * s, 9.986f * s, 8.676f * s, 10f * s)
        p.cubicTo(8.669f * s, 10.028f * s, 8.673f * s, 10.058f * s, 8.686f * s, 10.084f * s)
        p.cubicTo(9.806f * s, 12.359f * s, 11.648f * s, 14.199f * s, 13.923f * s, 15.319f * s)
        p.cubicTo(13.947f * s, 15.329f * s, 13.975f * s, 15.332f * s, 14.001f * s, 15.325f * s)
        p.cubicTo(14.028f * s, 15.318f * s, 14.053f * s, 15.303f * s, 14.07f * s, 15.28f * s)
        p.lineTo(14.07f * s, 15.279f * s)
        p.lineTo(14.381f * s, 14.872f * s)
        p.cubicTo(14.613f * s, 14.564f * s, 14.915f * s, 14.314f * s, 15.26f * s, 14.142f * s)
        p.cubicTo(15.607f * s, 13.968f * s, 15.99f * s, 13.877f * s, 16.378f * s, 13.877f * s)
        p.lineTo(19.003f * s, 13.877f * s)
        p.cubicTo(19.666f * s, 13.877f * s, 20.303f * s, 14.141f * s, 20.771f * s, 14.609f * s)
        p.cubicTo(21.24f * s, 15.078f * s, 21.504f * s, 15.715f * s, 21.504f * s, 16.378f * s)
        p.lineTo(21.504f * s, 19.003f * s)
        p.cubicTo(21.504f * s, 19.666f * s, 21.24f * s, 20.303f * s, 20.771f * s, 20.771f * s)
        p.cubicTo(20.303f * s, 21.24f * s, 19.666f * s, 21.504f * s, 19.003f * s, 21.504f * s)
        p.cubicTo(14.626f * s, 21.504f * s, 10.429f * s, 19.765f * s, 7.334f * s, 16.67f * s)
        p.cubicTo(4.239f * s, 13.575f * s, 2.5f * s, 9.377f * s, 2.5f * s, 5f * s)
        p.cubicTo(2.5f * s, 4.337f * s, 2.764f * s, 3.701f * s, 3.232f * s, 3.232f * s)
        p.cubicTo(3.701f * s, 2.764f * s, 4.337f * s, 2.5f * s, 5f * s, 2.5f * s)
        p.lineTo(7.626f * s, 2.5f * s)
        p.close()
        p.moveTo(5f * s, 4f * s)
        p.cubicTo(4.735f * s, 4f * s, 4.48f * s, 4.106f * s, 4.293f * s, 4.293f * s)
        p.cubicTo(4.106f * s, 4.48f * s, 4f * s, 4.735f * s, 4f * s, 5f * s)
        p.cubicTo(4f * s, 8.979f * s, 5.581f * s, 12.796f * s, 8.395f * s, 15.609f * s)
        p.cubicTo(11.208f * s, 18.423f * s, 15.024f * s, 20.004f * s, 19.003f * s, 20.004f * s)
        p.cubicTo(19.268f * s, 20.004f * s, 19.523f * s, 19.898f * s, 19.711f * s, 19.711f * s)
        p.cubicTo(19.898f * s, 19.523f * s, 20.004f * s, 19.268f * s, 20.004f * s, 19.003f * s)
        p.lineTo(20.004f * s, 16.378f * s)
        p.cubicTo(20.004f * s, 16.113f * s, 19.898f * s, 15.857f * s, 19.711f * s, 15.67f * s)
        p.cubicTo(19.523f * s, 15.482f * s, 19.268f * s, 15.377f * s, 19.003f * s, 15.377f * s)
        p.lineTo(16.378f * s, 15.377f * s)
        p.cubicTo(16.223f * s, 15.377f * s, 16.069f * s, 15.413f * s, 15.931f * s, 15.482f * s)
        p.cubicTo(15.792f * s, 15.552f * s, 15.67f * s, 15.653f * s, 15.577f * s, 15.777f * s)
        p.lineTo(15.573f * s, 15.782f * s)
        p.lineTo(15.263f * s, 16.188f * s)
        p.lineTo(15.264f * s, 16.189f * s)
        p.cubicTo(15.04f * s, 16.482f * s, 14.723f * s, 16.692f * s, 14.364f * s, 16.781f * s)
        p.cubicTo(14.006f * s, 16.871f * s, 13.627f * s, 16.835f * s, 13.292f * s, 16.681f * s)
        p.cubicTo(13.286f * s, 16.678f * s, 13.28f * s, 16.676f * s, 13.274f * s, 16.673f * s)
        p.cubicTo(10.695f * s, 15.407f * s, 8.607f * s, 13.322f * s, 7.338f * s, 10.744f * s)
        p.lineTo(7.337f * s, 10.741f * s)
        p.cubicTo(7.173f * s, 10.404f * s, 7.129f * s, 10.02f * s, 7.216f * s, 9.654f * s)
        p.cubicTo(7.302f * s, 9.289f * s, 7.513f * s, 8.965f * s, 7.812f * s, 8.737f * s)
        p.lineTo(7.816f * s, 8.733f * s)
        p.lineTo(8.227f * s, 8.426f * s)
        p.cubicTo(8.351f * s, 8.333f * s, 8.451f * s, 8.212f * s, 8.521f * s, 8.073f * s)
        p.cubicTo(8.59f * s, 7.934f * s, 8.626f * s, 7.781f * s, 8.626f * s, 7.626f * s)
        p.lineTo(8.626f * s, 5f * s)
        p.cubicTo(8.626f * s, 4.735f * s, 8.521f * s, 4.48f * s, 8.333f * s, 4.293f * s)
        p.cubicTo(8.145f * s, 4.106f * s, 7.891f * s, 4f * s, 7.626f * s, 4f * s)
        p.lineTo(5f * s, 4f * s)
        p.close()
        drawPath(path = p, color = color)
    }
}

/**
 * Quick actions · Search.
 *
 * From user-supplied `Frame (4).svg` (24×24, solid padding).
 *
 * Note that this SVG comes with `transform="matrix(1 0 0 1 4 4)"` - graphic whole
 * offset(4,4). Use `p.translate` to reproduce it here, otherwise the icon will be attached to the upper left corner.
 */
@Composable
internal fun UserCardIconSearch() {
    val color = NIMTheme.colors.onSurface
    Canvas(modifier = Modifier.size(UserCardMetrics.QUICK_ICON_SIZE)) {
        // Graphics are mapped proportionally to the actual canvas size using SVG's 24-base ratio
        val s = size.width / ICON_VIEWPORT
        val p = Path()
        p.translate(Offset(4f * s, 4f * s))
        p.moveTo(7.195f * s, 0f * s)
        p.cubicTo(3.222f * s, 0f * s, 0f * s, 3.222f * s, 0f * s, 7.195f * s)
        p.cubicTo(0f * s, 11.169f * s, 3.222f * s, 14.391f * s, 7.195f * s, 14.391f * s)
        p.cubicTo(8.912f * s, 14.391f * s, 10.489f * s, 13.79f * s, 11.725f * s, 12.786f * s)
        p.lineTo(14.722f * s, 15.782f * s)
        p.cubicTo(15.015f * s, 16.075f * s, 15.49f * s, 16.075f * s, 15.782f * s, 15.782f * s)
        p.cubicTo(16.075f * s, 15.49f * s, 16.075f * s, 15.015f * s, 15.782f * s, 14.722f * s)
        p.lineTo(12.786f * s, 11.725f * s)
        p.cubicTo(13.79f * s, 10.489f * s, 14.391f * s, 8.912f * s, 14.391f * s, 7.195f * s)
        p.cubicTo(14.391f * s, 3.222f * s, 11.169f * s, 0f * s, 7.195f * s, 0f * s)
        p.close()
        p.moveTo(1.5f * s, 7.195f * s)
        p.cubicTo(1.5f * s, 4.05f * s, 4.05f * s, 1.5f * s, 7.195f * s, 1.5f * s)
        p.cubicTo(10.341f * s, 1.5f * s, 12.891f * s, 4.05f * s, 12.891f * s, 7.195f * s)
        p.cubicTo(12.891f * s, 10.341f * s, 10.341f * s, 12.891f * s, 7.195f * s, 12.891f * s)
        p.cubicTo(4.05f * s, 12.891f * s, 1.5f * s, 10.341f * s, 1.5f * s, 7.195f * s)
        p.close()
        drawPath(path = p, color = color)
    }
}

/**
 * List row end arrow (design draft `341:9351`, 6×12).
 *
 * Each Shared Content line and Block line in the design draft have this arrow.
 * It means "click in and there will be content".
 */
@Composable
internal fun UserCardRowArrow() {
    val color = RowArrowColor
    Canvas(modifier = Modifier.size(UserCardMetrics.ROW_ARROW_WIDTH, UserCardMetrics.ROW_ARROW_HEIGHT)) {
        val w = size.width
        val h = size.height
        drawPath(
            path = Path().apply {
                moveTo(w * 0.17f, h * 0.08f)
                lineTo(w * 0.83f, h * 0.5f)
                lineTo(w * 0.17f, h * 0.92f)
            },
            color = color,
            style = Stroke(width = w * 0.27f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/**
 * The color of the end-of-line arrow. Design draft `341:9351` coloring `#555555`.
 *
 * No theme token is needed: `onSurfaceVariant` is `#666`, which is one level different from the design draft;
 * This arrow is purely decorative, the color is fixed and there will be no skin problems.
 */
private val RowArrowColor = androidx.compose.ui.graphics.Color(0xFF555555)
