/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme.token

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.PathBuilder

/**
 * Icon building tool.
 *
 * The icon itself is **uncolored** - it is colored by `Icon(tint = ...)` when drawn,
 * In this way, the same [ImageVector] can change color following `NIMTheme.colors`,
 * There is no need to make multiple icons for each set of skins.
 *
 * Path source: `im-design/v2/kit.py` and generated HTML inline SVG (extracted on 2026-12-03).
 */
internal object NIMIcons {

    /** Linear icon (stroke 1.7, rounded corners) - the default style for design draft `.i` */
    fun stroke(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) { block() }
        }.build()

    /**
     * Solid Icon (Filled) - Design Draft `.i-solid`.
     *
     * @param viewport viewport size.ViewBox with offset in design draft (such as `-2.39 -2.39 24 24`)
     *   The offset has already been baked into the path coordinates during the generation phase, so only the dimensions need to be given here.
     *
     * (There was a `offset` parameter, which was never used by any call point or used in the function body.
     *   It is a reserved unimplemented semi-finished product and has been removed - to maintain symmetry with [stroke].)
     */
    fun solid(
        name: String,
        viewport: Float = 24f,
        block: PathBuilder.() -> Unit,
    ): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = viewport,
            viewportHeight = viewport,
        ).apply {
            path(fill = SolidColor(Color.Black)) { block() }
        }.build()

    /**
     * Solid icon, **viewport width and height separation**.
     *
     * ## Why is this variant needed?
     *
     * [solid] Assume the viewport is square (`viewportWidth == viewportHeight`),
     * This holds true for the 24×24 universal icon.But the icons in the long-press menu in the design draft are **non-square**:
     * Copy is 19.002×19.002, Forward is 19.281×18.8784, Mark is 15.5×18.4997…
     *
     * If forced into a square viewport, the graphic will be stretched - the user will see "the arrow becomes fatter"
     * This is a problem where I can’t tell what’s wrong but it’s just uneven.
     *
     * ## Why does the default size follow the viewport?
     *
     * `defaultWidth/Height` is just a fallback when `Icon()` does not specify a size.
     * Let them be equal to the viewport value here to ensure that the ** unscaled aspect ratio is consistent with the design draft **;
     * The call site also usually gives the size explicitly using `Modifier.size(...)` (24dp in the menu).
     */
    fun solidExtended(
        name: String,
        viewportWidth: Float,
        viewportHeight: Float,
        evenOdd: Boolean = false,
        block: PathBuilder.() -> Unit,
    ): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = viewportWidth.dp,
            defaultHeight = viewportHeight.dp,
            viewportWidth = viewportWidth,
            viewportHeight = viewportHeight,
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
            ) { block() }
        }.build()

    /**
     * Stroke icon, **Viewport width and height separation** + line width can be specified.
     *
     * The difference from [stroke]: that fixed 24 viewports, 1.7 line width (the unified style of the design draft `.i`);
     * This variant is used for icons that were moved from the old project - they have different viewports and line widths.
     * (For example, `ic_message_call_audio` is 24 viewports, 1.2 line width),
     * Forcing 1.7 will make the lines thicker and inconsistent with the original resources.
     */
    fun strokeExtended(
        name: String,
        viewportWidth: Float,
        viewportHeight: Float,
        strokeWidth: Float = 1.5f,
        block: PathBuilder.() -> Unit,
    ): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = viewportWidth.dp,
            defaultHeight = viewportHeight.dp,
            viewportWidth = viewportWidth,
            viewportHeight = viewportHeight,
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) { block() }
        }.build()
}
