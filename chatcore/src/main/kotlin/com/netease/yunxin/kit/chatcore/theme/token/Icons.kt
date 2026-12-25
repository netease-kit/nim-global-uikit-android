/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme.token

import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.PathParser

/**
 * Icon library.
 *
 * ## Path source
 *
 * All taken from the inline `<svg>` of `im-design/v2/skin-default.html`, **extracted one by one, no manual drawing**.
 * Supports three elements: `path` / `circle` / `rect` (`circle`/`rect` have been converted into equivalent paths).
 *
 * ⚠️ **The entire svg element must be parsed when extracting**: The pictures and lines of the design draft are separate elements, such as
 * The search icon is `<circle>` + `<path>` (handle), taking only `<path>` will lose the magnifying glass circle.
 * This is the direct reason for the inconsistent icons on 2026-12-03.
 *
 * ## Color
 *
 * The icon itself is **without color** and is colored by `Icon(tint = ...)` when drawn.
 * The same [ImageVector] changes color following `NIMTheme.colors`, adapting to all skin and dark colors.
 *
 * ## Directional icon
 *
 * [back] / [arrowRight] needs to be mirrored under RTL, which is processed by the component layer `scaleX = -1`. There are no two graphics here.
 */
internal object Icons {

    // ---- Navigation ----

    /** Return arrow (Draft `m15 5-7 7 7 7`, LTR facing left; RTL mirrored by component layer) */
    val back: ImageVector = NIMIcons.stroke("back") {
        moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f)
    }

    /** Right arrow (design draft `m9 5 7 7-7 7`, list item line end; RTL mirrored by component layer) */
    val arrowRight: ImageVector = NIMIcons.stroke("arrowRight") {
        moveTo(9f, 5f); lineTo(16f, 12f); lineTo(9f, 19f)
    }

    /**
     * Message Mark icon below the bubble.
     *
     * Source: `Frame (6).svg` (16×16 viewBox) provided by user 2026-12-23.
     * The original text contains both a mask outline and a stroke path of `stroke-width=2`;
     * Here, I used `clipPathData` to copy the mask to crop it, and then drew the stroke without manually changing the points.
     * Colors are still uniformly tinted by `Icon(tint = NIMTheme.colors.markAccent)`.
     */
    val mark: ImageVector = ImageVector.Builder(
        name = "mark",
        defaultWidth = 16.dp,
        defaultHeight = 16.dp,
        viewportWidth = 16f,
        viewportHeight = 16f,
    ).apply {
        val clip = PathParser().parsePathString(
            "M13.7791 4.87973L11.2028 2.30335C10.8122 1.91282 10.1791 1.91282 9.78855 2.30335L7.94546 4.14643C7.52666 4.56523 6.99326 4.8507 6.41249 4.96685L5.14481 5.22039C4.36162 5.37703 4.06906 6.34331 4.63382 6.90808L5.50741 7.78166L6.20576 8.48002L3.67522 11.9885C3.47607 12.2646 3.81792 12.6064 4.09403 12.4073L7.60247 9.87673L8.30082 10.5751L9.17441 11.4487C9.73917 12.0134 10.7055 11.7209 10.8621 10.9377L11.1156 9.67C11.2318 9.08923 11.5173 8.55583 11.9361 8.13703L13.7791 6.29394C14.1697 5.90342 14.1697 5.27025 13.7791 4.87973Z",
        ).toNodes()
        val outline = PathParser().parsePathString(
            "M11.2028 2.30335L13.7791 4.87973C14.1697 5.27025 14.1697 5.90342 13.7791 6.29394L11.9361 8.13703C11.5173 8.55583 11.2318 9.08923 11.1156 9.67L10.8621 10.9377C10.7055 11.7209 9.73917 12.0134 9.17441 11.4487L8.30082 10.5751L7.60247 9.87673L4.09403 12.4073C3.81792 12.6064 3.47607 12.2646 3.67522 11.9885L6.20576 8.48002L5.50741 7.78166L4.63382 6.90808C4.06906 6.34331 4.36162 5.37703 5.14481 5.22039L6.41249 4.96685C6.99326 4.8507 7.52666 4.56523 7.94546 4.14643L9.78855 2.30335C10.1791 1.91282 10.8122 1.91282 11.2028 2.30335Z",
        ).toNodes()
        addGroup(name = "markMask", clipPathData = clip)
        addPath(
            name = "markOutline",
            pathData = outline,
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
        )
        clearGroup()
    }.build()

    // ---- The following is generated from the design draft by a script ----

    /** New Session: Bubble Plus (20×20 path, inherits existing 24×24 viewport). */
    val newChat: ImageVector = NIMIcons.solid("newChat") {
        chatBubblePlusPath()
    }

    /**
     * Join group: shares the same bubble plus path as [newChat], but retains the 20×20 viewport,
     * To match the 18dp icon slot of `NIMTitleBarMenu` to avoid the 24×24 viewport causing the graphics to be too small.
     */
    val joinGroup: ImageVector = NIMIcons.solidExtended(
        name = "joinGroup",
        viewportWidth = 20f,
        viewportHeight = 20f,
    ) {
        chatBubblePlusPath()
    }

    val search: ImageVector = NIMIcons.stroke("search") {
        moveTo(4f, 11f)
        arcToRelative(7f, 7f, 0f, true, false, 14f, 0f)
        arcToRelative(7f, 7f, 0f, true, false, -14f, 0f)
        close()
        moveTo(20f, 20f)
        lineTo(16.5f, 16.5f)
    }

    /**
     * Solid thick cross - engineering unified close button (specified by user on 2026-12-15).
     *
     * ## Source
     *
     * User-provided `Union.svg` (13.874×13.874, `fill=#111`, `fill-rule=evenodd`),
     * Converted by `tools/svg2compose_full.py`, **No manual drawing**.
     *
     * ## Division of labor with existing cross icons (do not mix)
     *
     * - [close] (this icon): **thick solid filled cross**, all buttons with "close" semantics use this
     *   ——Cancel the reply bar, delete the Mark reading pop-up window, and delete the recent search line.
     * - [closeSmall]: Thin line stroke cross, to be eliminated (historical specification), the current call point will be gradually moved to this icon.
     * - [clearInput]: Search box clear key - **Gray circle + white cross composite icon**,
     *   It has its own round-bottomed container, and its semantics are more "clear" than "close". **It is clear that it will not be changed**
     *   (User 2026-12-15: "The clean button in the search box cannot be changed").
     *
     * ## Size Agreement
     *
     * Viewport 13.874, 1 unit = 1dp.Use `Modifier.size(...)` to explicitly give the size at the calling site:
     * - Reply strip: 14dp (close to the proportion of 18.5 visual undertaking 32dp hot zone in the design draft Nav)
     * - Other call points: maintain their existing rendering sizes and only change shapes.
     *
     * ## Color
     *
     * The icon itself has no color, `Icon(tint = ...)` colors it, and cooperates with [SkinIcons.close]
     * The two-state token automatically adapts to the Default / WarmSand / Dark skin.
     */
    val close: ImageVector = NIMIcons.solidExtended(
        name = "close",
        viewportWidth = 13.874f,
        viewportHeight = 13.874f,
        evenOdd = true,
    ) {
        moveTo(12.594f, 0.22f)
        curveTo(12.886f, -0.073f, 13.361f, -0.073f, 13.654f, 0.22f)
        curveTo(13.947f, 0.512f, 13.947f, 0.987f, 13.654f, 1.28f)
        lineTo(7.997f, 6.937f)
        lineTo(13.654f, 12.594f)
        curveTo(13.947f, 12.887f, 13.947f, 13.361f, 13.654f, 13.654f)
        curveTo(13.361f, 13.947f, 12.886f, 13.947f, 12.593f, 13.654f)
        lineTo(6.937f, 7.998f)
        lineTo(1.28f, 13.654f)
        curveTo(0.987f, 13.947f, 0.512f, 13.947f, 0.22f, 13.654f)
        curveTo(-0.073f, 13.361f, -0.073f, 12.886f, 0.22f, 12.594f)
        lineTo(5.876f, 6.937f)
        lineTo(0.219f, 1.28f)
        curveTo(-0.074f, 0.988f, -0.074f, 0.513f, 0.219f, 0.22f)
        curveTo(0.512f, -0.073f, 0.987f, -0.073f, 1.28f, 0.22f)
        lineTo(6.937f, 5.877f)
        lineTo(12.594f, 0.22f)
        close()
    }

    /**
     * Thin cross (delete button for recent search rows).
     *
     * Design draft 1.svg: `M377.647 197.646 ...` → **10×10**, thin line, no filling.
     * It’s different from the “gray circle + white cross” clear button ([clearInput]) in the search box——
     * That one is 14dp with a rounded base, and this one is 10dp with solid lines.
     *
     * Viewport 10 (1 unit = 1dp), calling `size(10.dp)` is 10dp.
     *
     * ⚠️ The endpoint must **fill the viewport** (0.6 → 9.4, plus 1.2 for the stroke, which is exactly 0 → 10).
     * The first version was drawn from 1.3 → 8.7, resulting in an ink mark of only 8.3dp.
     * It is a circle smaller than the 10dp in the design draft (this deviation is the actual measurement on the real machine).
     */
    val closeSmall: ImageVector = ImageVector.Builder(
        name = "closeSmall",
        defaultWidth = 10.dp,
        defaultHeight = 10.dp,
        viewportWidth = 10f,
        viewportHeight = 10f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.2f,
            strokeLineCap = StrokeCap.Round,
        ) {
            // The endpoints are 0.6 and 9.4: plus the radius of 1.2 and the line width of 0.6, the ink is exactly 0~10
            moveTo(0.6f, 0.6f)
            lineTo(9.4f, 9.4f)
            moveTo(9.4f, 0.6f)
            lineTo(0.6f, 9.4f)
        }
    }.build()

    /**
     * Clock (icon to the left of the recent search row).
     *
     * ## Specifications come from design draft 1.svg
     *
     * ```
     * Outer circle M40 193 → r=9 (diameter 18)
     * Inner circle M40 194.5 → r=7.5 (diameter 15)
     * Pointer M40 196.3 ... V201.434 L43.5 202.222 ...
     * ```
     *
     * Use two layers of fill "solid outer circle + white inner circle" to dig out a ring from the design draft.
     *
     * ## ⚠️ But stroke must be used here, and two layers of fill cannot be copied.
     *
     * `Icon(tint = single color)` will dye all paths the same color.
     * If you copy "black outer circle + white inner circle", both layers will be tint to the same color.
     * The ring disappears and the entire icon becomes a solid disk (this is how it was tested on the real machine).
     *
     * So change it to **stroke to draw a circle**: outer circle radius = (18 − 1.5) / 2 = 8.25,
     * Line width 1.5 - visually equivalent to the "18 outer diameter / 15 inner diameter" of the design draft.
     *
     * ## Use 18 for viewport (1 unit = 1dp)
     *
     * When calling `size(18.dp)`, the entire viewport will be scaled to 18dp.
     * The viewport needs to be 18 to make "1 unit = 1dp".
     *
     * Pointer: The design draft is a solid L shape (center upward 5.7, downward right 3.8),
     * Here we use a **stroke polyline** of the same shape, following the tint.
     */
    val clock: ImageVector = ImageVector.Builder(
        name = "clock",
        defaultWidth = 18.dp,
        defaultHeight = 18.dp,
        viewportWidth = 18f,
        viewportHeight = 18f,
    ).apply {
        // Ring: r=8.25 + line width 1.5 → outer diameter 18 / inner diameter 15, consistent with the design draft
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.5f,
        ) {
            moveTo(9f, 0.75f)
            arcToRelative(8.25f, 8.25f, 0f, true, false, 0f, 16.5f)
            arcToRelative(8.25f, 8.25f, 0f, true, false, 0f, -16.5f)
            close()
        }
        // Pointer: Center (9,9) up to 3.3, then fold right down to (11.9,9.6)
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(9f, 3.6f)
            lineTo(9f, 9f)
            lineTo(11.9f, 9.6f)
        }
    }.build()

    /**
     * Attachments (1st button on the right side of the input field)
     *
     * ## Specifications come from design draft `messages.html`
     *
     * This is a **solid graphic** (design draft `fill="currentColor"`), not a stroke.
     * So use `fill = SolidColor(Color.Black)` + `Icon(tint=)` to inject color.
     *
     * ## ⚠️ The viewport is 19f × 18.1924f, not a square
     *
     * Pitfalls encountered in previous rounds: `Icon(size(N.dp))` will scale the **entire viewport** to N dp.
     * If the viewport is inconsistent with the actual proportions of the graphic, the graphic will be stretched or shrunk.
     *
     * The original width and height of the design draft are given directly here, let "1 unit = 1dp",
     * Just keep the calling point `size(width, height)` in the same proportion as the viewport.
     */
    val attach: ImageVector = ImageVector.Builder(
        name = "attach",
        defaultWidth = 20.dp,
        defaultHeight = 20.dp,
        viewportWidth = 19f,
        viewportHeight = 18.1924f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
        moveTo(13.447f, 1.312f)
        quadTo(13.12f, 0.706f, 12.528f, 0.352f)
        quadTo(11.936f, 0f, 11.247f, 0f)
        lineTo(7.753f, 0f)
        quadTo(7.065f, 0f, 6.473f, 0.352f)
        quadTo(5.882f, 0.705f, 5.554f, 1.31f)
        lineTo(5.126f, 2.101f)
        quadTo(4.995f, 2.342f, 4.759f, 2.483f)
        quadTo(4.522f, 2.625f, 4.247f, 2.625f)
        quadTo(2.488f, 2.625f, 1.244f, 3.869f)
        quadTo(-0.001f, 5.113f, -0.001f, 6.872f)
        lineTo(-0.001f, 12.945f)
        quadTo(-0.001f, 15.119f, 1.536f, 16.656f)
        quadTo(3.073f, 18.193f, 5.247f, 18.193f)
        lineTo(13.752f, 18.193f)
        quadTo(15.926f, 18.193f, 17.463f, 16.656f)
        quadTo(19f, 15.119f, 19f, 12.945f)
        lineTo(19f, 6.872f)
        quadTo(19f, 5.113f, 17.756f, 3.869f)
        quadTo(16.512f, 2.625f, 14.752f, 2.625f)
        quadTo(14.477f, 2.625f, 14.24f, 2.483f)
        quadTo(14.003f, 2.342f, 13.872f, 2.1f)
        lineTo(13.447f, 1.312f)
        close()
        moveTo(11.247f, 1.5f)
        quadTo(11.523f, 1.5f, 11.759f, 1.641f)
        quadTo(11.996f, 1.782f, 12.127f, 2.025f)
        lineTo(12.552f, 2.812f)
        quadTo(12.88f, 3.419f, 13.472f, 3.772f)
        quadTo(14.063f, 4.125f, 14.752f, 4.125f)
        quadTo(15.89f, 4.125f, 16.695f, 4.929f)
        quadTo(17.5f, 5.734f, 17.5f, 6.872f)
        lineTo(17.5f, 12.945f)
        quadTo(17.5f, 14.497f, 16.402f, 15.595f)
        quadTo(15.305f, 16.693f, 13.752f, 16.693f)
        lineTo(5.247f, 16.693f)
        quadTo(3.695f, 16.693f, 2.597f, 15.595f)
        quadTo(1.5f, 14.497f, 1.5f, 12.945f)
        lineTo(1.5f, 6.872f)
        quadTo(1.5f, 5.734f, 2.304f, 4.929f)
        quadTo(3.109f, 4.125f, 4.247f, 4.125f)
        quadTo(4.935f, 4.125f, 5.527f, 3.772f)
        quadTo(6.118f, 3.42f, 6.446f, 2.815f)
        lineTo(6.873f, 2.024f)
        quadTo(7.005f, 1.782f, 7.241f, 1.641f)
        quadTo(7.478f, 1.5f, 7.753f, 1.5f)
        lineTo(11.247f, 1.5f)
        close()
        moveTo(6.628f, 12.842f)
        quadTo(7.817f, 14.031f, 9.499f, 14.031f)
        quadTo(11.181f, 14.031f, 12.37f, 12.842f)
        quadTo(13.56f, 11.653f, 13.56f, 9.971f)
        quadTo(13.56f, 8.289f, 12.37f, 7.1f)
        quadTo(11.181f, 5.911f, 9.499f, 5.911f)
        quadTo(7.817f, 5.911f, 6.628f, 7.1f)
        quadTo(5.439f, 8.289f, 5.439f, 9.971f)
        quadTo(5.439f, 11.653f, 6.628f, 12.842f)
        close()
        moveTo(11.31f, 11.781f)
        quadTo(10.56f, 12.531f, 9.499f, 12.531f)
        quadTo(8.438f, 12.531f, 7.689f, 11.781f)
        quadTo(6.939f, 11.032f, 6.939f, 9.971f)
        quadTo(6.939f, 8.911f, 7.689f, 8.161f)
        quadTo(8.438f, 7.411f, 9.499f, 7.411f)
        quadTo(10.56f, 7.411f, 11.31f, 8.161f)
        quadTo(12.06f, 8.911f, 12.06f, 9.971f)
        quadTo(12.06f, 11.032f, 11.31f, 11.781f)
        close()
        }
    }.build()


    /**
     * Voice (2nd button on the right side of the input field)
     *
     * ## Specifications come from design draft `messages.html`
     *
     * This is a **solid graphic** (design draft `fill="currentColor"`), not a stroke.
     * So use `fill = SolidColor(Color.Black)` + `Icon(tint=)` to inject color.
     *
     * ## ⚠️ The viewport is 16.15f × 19f, not square
     *
     * Pitfalls encountered in previous rounds: `Icon(size(N.dp))` will scale the **entire viewport** to N dp.
     * If the viewport is inconsistent with the actual proportions of the graphic, the graphic will be stretched or shrunk.
     *
     * The original width and height of the design draft are given directly here, let "1 unit = 1dp",
     * Just keep the calling point `size(width, height)` in the same proportion as the viewport.
     */
    val voice: ImageVector = ImageVector.Builder(
        name = "voice",
        defaultWidth = 20.dp,
        defaultHeight = 20.dp,
        viewportWidth = 16.15f,
        viewportHeight = 19f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
        moveTo(8.787f, 17.069f)
        lineTo(8.787f, 18.288f)
        curveTo(8.787f, 18.477f, 8.712f, 18.658f, 8.579f, 18.791f)
        curveTo(8.445f, 18.925f, 8.264f, 19f, 8.075f, 19f)
        curveTo(7.886f, 19f, 7.705f, 18.925f, 7.571f, 18.791f)
        curveTo(7.438f, 18.658f, 7.362f, 18.477f, 7.362f, 18.288f)
        lineTo(7.362f, 17.069f)
        curveTo(3.236f, 16.708f, 0f, 13.244f, 0f, 9.025f)
        lineTo(0f, 8.55f)
        curveTo(0f, 8.361f, 0.075f, 8.18f, 0.209f, 8.046f)
        curveTo(0.342f, 7.913f, 0.523f, 7.838f, 0.713f, 7.838f)
        curveTo(0.901f, 7.838f, 1.083f, 7.913f, 1.216f, 8.046f)
        curveTo(1.35f, 8.18f, 1.425f, 8.361f, 1.425f, 8.55f)
        lineTo(1.425f, 9.025f)
        curveTo(1.425f, 12.698f, 4.402f, 15.675f, 8.075f, 15.675f)
        curveTo(11.748f, 15.675f, 14.725f, 12.698f, 14.725f, 9.025f)
        lineTo(14.725f, 8.55f)
        curveTo(14.725f, 8.361f, 14.8f, 8.18f, 14.934f, 8.046f)
        curveTo(15.067f, 7.913f, 15.248f, 7.838f, 15.438f, 7.838f)
        curveTo(15.627f, 7.838f, 15.808f, 7.913f, 15.941f, 8.046f)
        curveTo(16.075f, 8.18f, 16.15f, 8.361f, 16.15f, 8.55f)
        lineTo(16.15f, 9.025f)
        curveTo(16.15f, 13.245f, 12.914f, 16.708f, 8.787f, 17.069f)
        lineTo(8.787f, 17.069f)
        close()
        moveTo(3.325f, 4.748f)
        curveTo(3.325f, 2.126f, 5.451f, 0f, 8.075f, 0f)
        curveTo(10.697f, 0f, 12.825f, 2.127f, 12.825f, 4.748f)
        lineTo(12.825f, 9.027f)
        curveTo(12.825f, 11.649f, 10.699f, 13.775f, 8.075f, 13.775f)
        curveTo(5.452f, 13.775f, 3.325f, 11.648f, 3.325f, 9.027f)
        lineTo(3.325f, 4.748f)
        lineTo(3.325f, 4.748f)
        close()
        moveTo(4.75f, 4.748f)
        lineTo(4.75f, 9.027f)
        curveTo(4.75f, 10.861f, 6.239f, 12.35f, 8.075f, 12.35f)
        curveTo(9.912f, 12.35f, 11.4f, 10.863f, 11.4f, 9.027f)
        lineTo(11.4f, 4.748f)
        curveTo(11.4f, 2.914f, 9.911f, 1.425f, 8.075f, 1.425f)
        curveTo(6.238f, 1.425f, 4.75f, 2.913f, 4.75f, 4.748f)
        lineTo(4.75f, 4.748f)
        close()
        }
    }.build()


    /**
     * Input field·Close icon (circle + cross) when "More panels are expanded".
     *
     * User 2026-12-10 provided `Frame (1).svg`:
     * > "Click more + signs to expand more areas, and the plus icon changes to the cross in the attachment.
     * > When you put it away, switch to the + icon."
     *
     * ## Viewport 20×20 (**not** SVG’s 24×24)
     *
     * SVG original text `width=24`, the `d` coordinate of path itself is `(0,0)~(20,20)`,
     * Wrap `transform="matrix(1 0 0 1 2 2)"` outside and just center it to the 24 viewport.
     *
     * So the graphical entity is 20×20 and does not require any translation.Directly take 20 viewports,
     * Remove the transform, and the graphics will be fully covered, exactly the same size as [plus]’s 20dp.
     *
     * If you copy the 24 viewport: the calling point `size(20.dp)` will shrink 24 to 20.
     * The only remaining graphic is `20 × 20/24 ≈ 16.7dp`, which is one circle smaller than the plus sign. The jump can be seen with the naked eye when switching.
     *
     * ## ⚠️Required `PathFillType.EvenOdd`
     *
     * 4 sub-paths (outer circle/inner circle/X two strokes) are hollowed out by EvenOdd:
     * `outer circle − inner circle = ring`, the X inside the circle is hollowed out.
     * By default NonZero will render as a solid circle.
     */
    val plusExpanded: ImageVector = ImageVector.Builder(
        name = "plusExpanded",
        defaultWidth = 20.dp,
        defaultHeight = 20.dp,
        viewportWidth = 20f,
        viewportHeight = 20f,
    ).apply {
        // The original SVG's translate(2,2) is only centered to viewport 24; here the viewport is already 20,
        // Remove the translation, and the graphics will be completely covered with (0,0)~(20,20)
        path(
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.EvenOdd,
        ) {
            moveTo(0.0002f, 10.0002f)
            curveTo(0.0002f, 4.4774f, 4.4775f, 0.0001f, 10.0006f, 0.0001f)
            curveTo(15.5236f, 0.0001f, 20.0009f, 4.4774f, 20.0009f, 10.0002f)
            curveTo(20.0009f, 15.5235f, 15.5236f, 20.0008f, 10.0006f, 20.0008f)
            curveTo(4.4775f, 20.0008f, 0.0002f, 15.5235f, 0.0002f, 10.0002f)
            close()
            moveTo(10.0006f, 1.5001f)
            curveTo(5.3059f, 1.5001f, 1.5002f, 5.3058f, 1.5002f, 10.0002f)
            curveTo(1.5002f, 14.6951f, 5.3059f, 18.5008f, 10.0006f, 18.5008f)
            curveTo(14.6952f, 18.5008f, 18.5009f, 14.6951f, 18.5009f, 10.0002f)
            curveTo(18.5009f, 5.3058f, 14.6952f, 1.5001f, 10.0006f, 1.5001f)
            close()
            moveTo(13.1473f, 6.8534f)
            curveTo(12.8545f, 6.5605f, 12.3796f, 6.5605f, 12.0867f, 6.8534f)
            lineTo(10.0006f, 8.9395f)
            lineTo(7.9145f, 6.8534f)
            curveTo(7.6217f, 6.5605f, 7.1468f, 6.5605f, 6.8539f, 6.8534f)
            curveTo(6.561f, 7.1463f, 6.561f, 7.6212f, 6.8539f, 7.9141f)
            lineTo(8.9399f, 10.0002f)
            lineTo(6.8539f, 12.0862f)
            curveTo(6.561f, 12.3791f, 6.561f, 12.854f, 6.8539f, 13.1469f)
            curveTo(7.1468f, 13.4398f, 7.6217f, 13.4398f, 7.9145f, 13.1469f)
            lineTo(10.0006f, 11.0608f)
            lineTo(12.0867f, 13.1469f)
            curveTo(12.3796f, 13.4398f, 12.8545f, 13.4398f, 13.1473f, 13.1469f)
            curveTo(13.4402f, 12.854f, 13.4402f, 12.3791f, 13.1473f, 12.0862f)
            lineTo(11.0612f, 10.0002f)
            lineTo(13.1473f, 7.9141f)
            curveTo(13.4402f, 7.6212f, 13.4402f, 7.1463f, 13.1473f, 6.8534f)
            close()
        }
    }.build()


    /**
     * Add (3rd button on the right side of the input field)
     *
     * ## Specifications come from design draft `messages.html`
     *
     * This is a **solid graphic** (design draft `fill="currentColor"`), not a stroke.
     * So use `fill = SolidColor(Color.Black)` + `Icon(tint=)` to inject color.
     *
     * ## ⚠️ The viewport is 20.001f × 20.001f, not a square
     *
     * Pitfalls encountered in previous rounds: `Icon(size(N.dp))` will scale the **entire viewport** to N dp.
     * If the viewport is inconsistent with the actual proportions of the graphic, the graphic will be stretched or shrunk.
     *
     * The original width and height of the design draft are given directly here, let "1 unit = 1dp",
     * Just keep the calling point `size(width, height)` in the same proportion as the viewport.
     */
    val plus: ImageVector = ImageVector.Builder(
        name = "plus",
        defaultWidth = 20.dp,
        defaultHeight = 20.dp,
        viewportWidth = 20.001f,
        viewportHeight = 20.001f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
        moveTo(10.001f, 20.001f)
        quadTo(7.966f, 20.001f, 6.108f, 19.215f)
        quadTo(4.313f, 18.456f, 2.929f, 17.072f)
        quadTo(1.546f, 15.688f, 0.786f, 13.893f)
        quadTo(0f, 12.034f, 0f, 10f)
        quadTo(0f, 7.966f, 0.786f, 6.108f)
        quadTo(1.546f, 4.313f, 2.929f, 2.929f)
        quadTo(4.313f, 1.545f, 6.108f, 0.786f)
        quadTo(7.966f, 0f, 10.001f, 0f)
        quadTo(12.035f, 0f, 13.893f, 0.786f)
        quadTo(15.688f, 1.545f, 17.072f, 2.929f)
        quadTo(18.456f, 4.313f, 19.215f, 6.108f)
        quadTo(20.001f, 7.966f, 20.001f, 10f)
        quadTo(20.001f, 12.034f, 19.215f, 13.893f)
        quadTo(18.456f, 15.688f, 17.072f, 17.072f)
        quadTo(15.688f, 18.456f, 13.893f, 19.215f)
        quadTo(12.035f, 20.001f, 10.001f, 20.001f)
        close()
        moveTo(10.001f, 18.501f)
        quadTo(13.521f, 18.501f, 16.011f, 16.011f)
        quadTo(18.501f, 13.521f, 18.501f, 10f)
        quadTo(18.501f, 6.479f, 16.011f, 3.99f)
        quadTo(13.521f, 1.5f, 10.001f, 1.5f)
        quadTo(6.48f, 1.5f, 3.99f, 3.99f)
        quadTo(1.5f, 6.479f, 1.5f, 10f)
        quadTo(1.5f, 13.521f, 3.99f, 16.011f)
        quadTo(6.48f, 18.501f, 10.001f, 18.501f)
        close()
        moveTo(10.751f, 13.701f)
        lineTo(10.751f, 10.751f)
        lineTo(13.701f, 10.751f)
        quadTo(14.015f, 10.759f, 14.231f, 10.531f)
        quadTo(14.46f, 10.315f, 14.451f, 10f)
        quadTo(14.46f, 9.686f, 14.231f, 9.47f)
        quadTo(14.015f, 9.241f, 13.701f, 9.251f)
        lineTo(10.751f, 9.251f)
        lineTo(10.751f, 6.3f)
        quadTo(10.759f, 5.986f, 10.531f, 5.77f)
        quadTo(10.315f, 5.541f, 10.001f, 5.55f)
        quadTo(9.686f, 5.541f, 9.47f, 5.77f)
        quadTo(9.241f, 5.986f, 9.251f, 6.3f)
        lineTo(9.251f, 9.251f)
        lineTo(6.301f, 9.251f)
        quadTo(5.986f, 9.241f, 5.77f, 9.47f)
        quadTo(5.542f, 9.686f, 5.551f, 10f)
        quadTo(5.542f, 10.315f, 5.77f, 10.531f)
        quadTo(5.986f, 10.759f, 6.301f, 10.751f)
        lineTo(9.251f, 10.751f)
        lineTo(9.251f, 13.701f)
        quadTo(9.241f, 14.015f, 9.47f, 14.231f)
        quadTo(9.686f, 14.46f, 10.001f, 14.451f)
        quadTo(10.315f, 14.46f, 10.531f, 14.231f)
        quadTo(10.759f, 14.015f, 10.751f, 13.701f)
        close()
        }
    }.build()


    /**
     * Clear input: **Gray solid circle + white cross** (corresponds to the clear button of the design draft).
     *
     * ## Specifications come from design draft (0.svg search results page)
     *
     * ```
     * <circle cx="360" cy="91" r="7" fill="#AAAAAA"/>
     * <path d="...fork..." fill="white"/> // x 357~363 / y 88~94
     * ```
     *
     * - Circle: diameter **14dp**, padding `#AAAAAA`
     * - Cross: **6×6dp** (43% of the circle), white, rounded strokes
     *
     * ## ⚠️ The viewport must be 14, not 24
     *
     * `Icon(modifier = Modifier.size(14.dp))` will scale the entire viewport to 14dp.
     * If the viewport is 24 and the circle only occupies 14 of them, the actual displayed diameter becomes
     * `14 × (14/24) ≈ 8.2dp` - only half of the design draft (the actual measurement is indeed 7.7dp).
     *
     * So here the **viewport directly takes 14**, let "1 unit = 1dp",
     * circle r=7 at size(14.dp), this is exactly 14dp diameter。
     *
     * ⚠️ cannot usesingle color `NIMIcons.stroke`：this icon itself has two colors
     * （gray circle + white cross），`Icon(tint=)` single-color tinting cannot produce it，
     * The calling site must pass `Color.Unspecified`.
     */
    val clearInput: ImageVector = ImageVector.Builder(
        name = "clearInput",
        defaultWidth = 14.dp,
        defaultHeight = 14.dp,
        viewportWidth = 14f,
        viewportHeight = 14f,
    ).apply {
        // solid gray circle r=7，center (7,7) —— exactly fills 14 viewport
        path(fill = SolidColor(Color(0xFFAAAAAA))) {
            moveTo(7f, 0f)
            arcToRelative(7f, 7f, 0f, true, false, 0f, 14f)
            arcToRelative(7f, 7f, 0f, true, false, 0f, -14f)
            close()
        }
        // white cross：6×6（design draft 357~363 / 88~94），namelywith (7,7) as the center ±3
        path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(4.6f, 4.6f)
            lineTo(9.4f, 9.4f)
            moveTo(9.4f, 4.6f)
            lineTo(4.6f, 9.4f)
        }
    }.build()

    val mute: ImageVector = NIMIcons.stroke("mute") {
        moveTo(13.7f, 20.5f)
        arcToRelative(2f, 2f, 0f, false, true, -3.4f, 0f)
        moveTo(18.6f, 13f)
        arcTo(17.9f, 17.9f, 0f, false, true, 18f, 8f)
        moveTo(6.3f, 6.3f)
        arcTo(5.9f, 5.9f, 0f, false, false, 6f, 8f)
        curveTo(6f, 15f, 3f, 17f, 3f, 17f)
        lineTo(17f, 17f)
        moveTo(18f, 8f)
        arcToRelative(6f, 6f, 0f, false, false, -9.3f, -5f)
        moveTo(2f, 2f)
        lineTo(22f, 22f)
    }

    val chatBubble: ImageVector = NIMIcons.stroke("chatBubble") {
        moveTo(20.6f, 11.6f)
        arcToRelative(8f, 8f, 0f, false, true, -8.6f, 8f)
        arcToRelative(9f, 9f, 0f, false, true, -3.8f, -0.9f)
        lineTo(3.4f, 20.6f)
        lineTo(5.3f, 15.9f)
        arcToRelative(8f, 8f, 0f, false, true, -0.9f, -3.7f)
        arcToRelative(8f, 8f, 0f, false, true, 8f, -7.9f)
        arcToRelative(8f, 8f, 0f, false, true, 8.2f, 7.3f)
        close()
    }

    /** Conversation Tab: solid double bubble icon. */
    val tabChat: ImageVector = NIMIcons.solid("tabChat") {
        moveTo(8.93551f, 1.5f)
        curveTo(4.70551f, 1.5f, 1.24951f, 4.3665f, 1.24951f, 7.9155f)
        curveTo(1.24951f, 11.0205f, 3.93451f, 13.5435f, 7.42501f, 14.1405f)
        verticalLineTo(18.2955f)
        curveTo(7.42501f, 18.2955f, 16.482f, 12.888f, 16.482f, 7.7265f)
        curveTo(16.482f, 3.6915f, 13.1655f, 1.5f, 8.93551f, 1.5f)
        close()
        moveTo(23.9792f, 13.4939f)
        curveTo(23.7602f, 16.0304f, 21.6032f, 17.9084f, 18.6527f, 18.1469f)
        lineTo(18.2282f, 21.3434f)
        lineTo(12.8447f, 16.3529f)
        curveTo(15.3767f, 14.2979f, 18.3257f, 11.2754f, 18.3257f, 8.32938f)
        curveTo(18.3257f, 8.09838f, 18.2777f, 7.89588f, 18.2552f, 7.67688f)
        curveTo(18.3812f, 7.68138f, 18.5222f, 7.68438f, 18.6272f, 7.69338f)
        curveTo(22.1537f, 7.99788f, 24.2312f, 10.5929f, 23.9792f, 13.4939f)
        close()
    }

    /** Address Book Tab: Solid address book. */
    val contacts: ImageVector = NIMIcons.solid("contacts") {
        moveTo(18.835f, 2.235f)
        curveTo(19.91f, 2.235f, 20.788f, 3.114f, 20.788f, 4.188f)
        verticalLineTo(19.812f)
        curveTo(20.788f, 20.886f, 19.91f, 21.765f, 18.835f, 21.765f)
        horizontalLineTo(7.117f)
        curveTo(6.043f, 21.765f, 5.164f, 20.886f, 5.164f, 19.812f)
        verticalLineTo(16.883f)
        horizontalLineTo(6.141f)
        curveTo(7.215f, 16.883f, 8.094f, 16.004f, 8.094f, 14.929f)
        curveTo(8.094f, 13.855f, 7.215f, 12.976f, 6.141f, 12.976f)
        horizontalLineTo(5.164f)
        verticalLineTo(11.023f)
        horizontalLineTo(6.141f)
        curveTo(7.215f, 11.023f, 8.094f, 10.145f, 8.094f, 9.07f)
        curveTo(8.094f, 7.996f, 7.215f, 7.117f, 6.141f, 7.117f)
        horizontalLineTo(5.164f)
        verticalLineTo(4.188f)
        curveTo(5.164f, 3.114f, 6.043f, 2.235f, 7.117f, 2.235f)
        horizontalLineTo(18.835f)
        close()
        moveTo(17.859f, 7.117f)
        curveTo(17.371f, 7.117f, 16.98f, 7.508f, 16.882f, 7.996f)
        verticalLineTo(15.906f)
        curveTo(16.882f, 16.492f, 17.273f, 16.883f, 17.859f, 16.883f)
        curveTo(18.347f, 16.883f, 18.738f, 16.492f, 18.835f, 16.004f)
        verticalLineTo(8.094f)
        curveTo(18.835f, 7.508f, 18.445f, 7.117f, 17.859f, 7.117f)
        verticalLineTo(7.117f)
        close()
        moveTo(6.141f, 13.953f)
        curveTo(6.727f, 13.953f, 7.117f, 14.344f, 7.117f, 14.929f)
        curveTo(7.117f, 15.515f, 6.727f, 15.906f, 6.141f, 15.906f)
        horizontalLineTo(4.188f)
        curveTo(3.602f, 15.906f, 3.211f, 15.515f, 3.211f, 14.929f)
        curveTo(3.211f, 14.344f, 3.602f, 13.953f, 4.188f, 13.953f)
        horizontalLineTo(6.141f)
        close()
        moveTo(6.141f, 8.094f)
        curveTo(6.727f, 8.094f, 7.117f, 8.485f, 7.117f, 9.07f)
        curveTo(7.117f, 9.656f, 6.727f, 10.047f, 6.141f, 10.047f)
        horizontalLineTo(4.188f)
        curveTo(3.602f, 10.047f, 3.211f, 9.656f, 3.211f, 9.07f)
        curveTo(3.211f, 8.485f, 3.602f, 8.094f, 4.188f, 8.094f)
        horizontalLineTo(6.141f)
        close()
    }

    /** Settings Tab: Solid silhouette. */
    val settings: ImageVector = NIMIcons.solid("settings") {
        moveTo(12.0f, 14.929f)
        curveTo(21.36f, 14.929f, 21.266f, 20.8f, 21.266f, 20.8f)
        curveTo(21.336f, 21.333f, 20.957f, 21.765f, 20.417f, 21.765f)
        horizontalLineTo(3.583f)
        curveTo(3.042f, 21.765f, 2.641f, 21.327f, 2.733f, 20.8f)
        curveTo(2.733f, 20.8f, 2.64f, 14.929f, 12.0f, 14.929f)
        close()
        moveTo(11.997f, 2.235f)
        horizontalLineTo(17.856f)
        verticalLineTo(8.094f)
        curveTo(17.856f, 11.33f, 15.234f, 13.953f, 11.997f, 13.953f)
        curveTo(8.762f, 13.953f, 6.138f, 11.33f, 6.138f, 8.094f)
        curveTo(6.138f, 4.858f, 8.762f, 2.235f, 11.997f, 2.235f)
        close()
    }

    val shieldCheck: ImageVector = NIMIcons.stroke("shieldCheck") {
        moveTo(12f, 21.5f)
        curveTo(12f, 21.5f, 19.5f, 17.9f, 19.5f, 12.1f)
        lineTo(19.5f, 5.6f)
        lineTo(12f, 2.5f)
        lineTo(4.5f, 5.6f)
        lineTo(4.5f, 12.1f)
        curveTo(4.5f, 17.9f, 12f, 21.5f, 12f, 21.5f)
        close()
        moveTo(8.8f, 11.8f)
        lineTo(11.1f, 14.1f)
        lineTo(15.2f, 9.7f)
    }

    val lock: ImageVector = NIMIcons.stroke("lock") {
        moveTo(6.8f, 10.3f)
        lineTo(17.2f, 10.3f)
        arcToRelative(2.4f, 2.4f, 0f, false, true, 2.4f, 2.4f)
        lineTo(19.6f, 18.5f)
        arcToRelative(2.4f, 2.4f, 0f, false, true, -2.4f, 2.4f)
        lineTo(6.8f, 20.9f)
        arcToRelative(2.4f, 2.4f, 0f, false, true, -2.4f, -2.4f)
        lineTo(4.4f, 12.7f)
        arcToRelative(2.4f, 2.4f, 0f, false, true, 2.4f, -2.4f)
        close()
        moveTo(8f, 10.3f)
        lineTo(8f, 7.4f)
        arcToRelative(4f, 4f, 0f, false, true, 8f, 0f)
        lineTo(16f, 10.3f)
        moveTo(12f, 14.6f)
        lineTo(12f, 17f)
    }

    val chatSettings: ImageVector = NIMIcons.stroke("chatSettings") {
        moveTo(20.6f, 11.6f)
        arcToRelative(8f, 8f, 0f, false, true, -8.6f, 8f)
        arcToRelative(9f, 9f, 0f, false, true, -3.8f, -0.9f)
        lineTo(3.4f, 20.6f)
        lineTo(5.3f, 15.9f)
        arcToRelative(8f, 8f, 0f, false, true, -0.9f, -3.7f)
        arcToRelative(8f, 8f, 0f, false, true, 8f, -7.9f)
        arcToRelative(8f, 8f, 0f, false, true, 8.2f, 7.3f)
        close()
    }

    val palette: ImageVector = NIMIcons.stroke("palette") {
        moveTo(12f, 3.2f)
        arcToRelative(8.8f, 8.8f, 0f, false, false, 0f, 17.6f)
        curveTo(13f, 20.8f, 13.7f, 20.1f, 13.7f, 19.1f)
        curveTo(13.7f, 18.6f, 13.5f, 18.2f, 13.2f, 17.9f)
        curveTo(12.9f, 17.6f, 12.7f, 17.2f, 12.7f, 16.7f)
        curveTo(12.7f, 15.7f, 13.5f, 15f, 14.4f, 15f)
        lineTo(16.4f, 15f)
        arcToRelative(4.4f, 4.4f, 0f, false, false, 4.4f, -4.4f)
        curveTo(20.8f, 6.7f, 16.9f, 3.2f, 12f, 3.2f)
        close()
        moveTo(7.6f, 12.3f)
        lineTo(7.61f, 12.3f)
        moveTo(9.8f, 8.6f)
        lineTo(9.81f, 8.6f)
        moveTo(13.6f, 7.9f)
        lineTo(13.61f, 7.9f)
        moveTo(16.9f, 10.2f)
        lineTo(16.91f, 10.2f)
    }

    val help: ImageVector = NIMIcons.stroke("help") {
        moveTo(3f, 12f)
        arcToRelative(9f, 9f, 0f, true, false, 18f, 0f)
        arcToRelative(9f, 9f, 0f, true, false, -18f, 0f)
        close()
        moveTo(9.6f, 9.4f)
        arcToRelative(2.5f, 2.5f, 0f, false, true, 4.9f, 0.6f)
        curveTo(14.5f, 11.6f, 12f, 11.9f, 12f, 13.4f)
        moveTo(12f, 17.3f)
        lineTo(12.01f, 17.3f)
    }


    // ---- icons already in the design but outside the five rows on the settings page ----

    /**
     * Notification: Bell.
     *
     * Design draft `M18 8a6 6 0 1 0-12 0c0 7-3 9-3 9h18s-3-2-3-9` + `M13.7 21a2 2 0 0 1-3.4 0`.
     *
     * ⚠️ original d **does not have `Z`**，do not add `close()`——closing it would draw an extra horizontal line at the bottom of the bell。
     */
    val bell: ImageVector = NIMIcons.stroke("bell") {
        moveTo(18f, 8f)
        arcToRelative(6f, 6f, 0f, true, false, -12f, 0f)
        curveTo(6f, 15f, 3f, 17f, 3f, 17f)
        lineTo(21f, 17f)
        curveTo(21f, 17f, 18f, 15f, 18f, 8f)
        moveTo(13.7f, 21f)
        arcToRelative(2f, 2f, 0f, false, true, -3.4f, 0f)
    }

    /** Language：globe（design draft：outer circle + equator + meridian） */
    val globe: ImageVector = NIMIcons.stroke("globe") {
        moveTo(3f, 12f)
        arcToRelative(9f, 9f, 0f, true, false, 18f, 0f)
        arcToRelative(9f, 9f, 0f, true, false, -18f, 0f)
        close()
        moveTo(3.2f, 12f)
        lineTo(20.8f, 12f)
        moveTo(12f, 3f)
        arcToRelative(15f, 15f, 0f, false, true, 0f, 18f)
        arcToRelative(15f, 15f, 0f, false, true, 0f, -18f)
        close()
    }

    /** About：information circle（design draft：outer circle + vertical line + dot） */
    val info: ImageVector = NIMIcons.stroke("info") {
        moveTo(3f, 12f)
        arcToRelative(9f, 9f, 0f, true, false, 18f, 0f)
        arcToRelative(9f, 9f, 0f, true, false, -18f, 0f)
        close()
        moveTo(12f, 11f)
        lineTo(12f, 16.4f)
        moveTo(12f, 7.9f)
        lineTo(12.01f, 7.9f)
    }

    /** Add contact：person shape + plus sign（design draftcontacts header） */
    // ── conversation list TitleBar plus signmenu（taken from the old project ic_conversation_*，14 viewport scaled to 24）──

    val addFriend: ImageVector = NIMIcons.stroke("addFriend") {
        moveTo(15.57f, 18f)
        lineTo(22.29f, 18f)
        moveTo(18.86f, 14.71f)
        lineTo(18.86f, 21.43f)
        moveTo(11.07f, 6f)
        moveTo(6.78f, 6f)
        arcToRelative(4.29f, 4.29f, 0f, true, true, 8.57f, 0f)
        arcToRelative(4.29f, 4.29f, 0f, true, true, -8.57f, 0f)
        moveTo(14.63f, 13.71f)
        lineTo(8.14f, 13.71f)
        curveTo(4.59f, 13.71f, 1.71f, 16.59f, 1.71f, 20.14f)
        lineTo(1.71f, 20.14f)
        curveTo(1.71f, 21.33f, 2.67f, 22.29f, 3.86f, 22.29f)
        lineTo(14.63f, 22.29f)
    }

    /**
     * Discussion Group: Double Bubble Graphics.
     *
     * To match 18dp the visible size in the menu icon slot，use the center 22×22 effective area mapped to 24×24 viewport。
     */
    val discussionGroup: ImageVector = NIMIcons.solid("discussionGroup") {
        moveTo(19.226f, 9.507f)
        curveTo(19.545f, 9.188f, 20.063f, 9.188f, 20.383f, 9.507f)
        curveTo(21.493f, 10.618f, 22.237f, 12.041f, 22.514f, 13.587f)
        curveTo(22.791f, 15.133f, 22.589f, 16.727f, 21.934f, 18.155f)
        curveTo(21.928f, 18.166f, 21.923f, 18.178f, 21.916f, 18.19f)
        curveTo(21.907f, 18.209f, 21.9f, 18.231f, 21.899f, 18.253f)
        lineTo(21.908f, 18.319f)
        lineTo(21.913f, 18.334f)
        lineTo(22.575f, 20.385f)
        lineTo(22.598f, 20.472f)
        curveTo(22.659f, 20.772f, 22.643f, 21.083f, 22.551f, 21.375f)
        curveTo(22.459f, 21.668f, 22.294f, 21.932f, 22.071f, 22.142f)
        curveTo(21.849f, 22.353f, 21.575f, 22.502f, 21.278f, 22.577f)
        curveTo(20.98f, 22.653f, 20.669f, 22.652f, 20.373f, 22.573f)
        curveTo(20.366f, 22.572f, 20.36f, 22.569f, 20.353f, 22.567f)
        lineTo(18.237f, 21.948f)
        lineTo(18.224f, 21.944f)
        curveTo(18.183f, 21.932f, 18.14f, 21.935f, 18.101f, 21.953f)
        curveTo(18.092f, 21.959f, 18.08f, 21.964f, 18.069f, 21.97f)
        curveTo(16.648f, 22.601f, 15.07f, 22.788f, 13.543f, 22.504f)
        curveTo(12.014f, 22.221f, 10.607f, 21.481f, 9.508f, 20.383f)
        curveTo(9.189f, 20.063f, 9.189f, 19.545f, 9.508f, 19.225f)
        curveTo(9.827f, 18.905f, 10.345f, 18.905f, 10.665f, 19.225f)
        curveTo(11.53f, 20.09f, 12.637f, 20.673f, 13.84f, 20.895f)
        curveTo(15.044f, 21.119f, 16.286f, 20.972f, 17.404f, 20.475f)
        curveTo(17.808f, 20.283f, 18.268f, 20.248f, 18.696f, 20.378f)
        lineTo(18.697f, 20.378f)
        lineTo(20.796f, 20.991f)
        curveTo(20.822f, 20.998f, 20.849f, 20.999f, 20.875f, 20.992f)
        curveTo(20.902f, 20.986f, 20.927f, 20.972f, 20.948f, 20.952f)
        curveTo(20.967f, 20.933f, 20.983f, 20.909f, 20.991f, 20.883f)
        curveTo(20.998f, 20.861f, 20.998f, 20.84f, 20.996f, 20.818f)
        lineTo(20.355f, 18.838f)
        lineTo(20.355f, 18.837f)
        curveTo(20.279f, 18.61f, 20.249f, 18.371f, 20.267f, 18.133f)
        curveTo(20.283f, 17.903f, 20.347f, 17.678f, 20.448f, 17.472f)
        lineTo(20.447f, 17.472f)
        curveTo(20.963f, 16.348f, 21.123f, 15.093f, 20.905f, 13.876f)
        curveTo(20.687f, 12.659f, 20.1f, 11.539f, 19.226f, 10.664f)
        curveTo(18.907f, 10.344f, 18.907f, 9.827f, 19.226f, 9.507f)
        close()
        moveTo(4.641f, 2.758f)
        curveTo(6.115f, 1.725f, 7.904f, 1.24f, 9.697f, 1.391f)
        curveTo(11.491f, 1.543f, 13.176f, 2.317f, 14.457f, 3.581f)
        curveTo(15.736f, 4.846f, 16.534f, 6.52f, 16.707f, 8.312f)
        curveTo(16.881f, 10.103f, 16.42f, 11.9f, 15.407f, 13.385f)
        curveTo(14.392f, 14.873f, 12.889f, 15.958f, 11.158f, 16.45f)
        curveTo(9.427f, 16.942f, 7.577f, 16.812f, 5.932f, 16.081f)
        curveTo(5.921f, 16.077f, 5.908f, 16.071f, 5.897f, 16.066f)
        curveTo(5.859f, 16.046f, 5.816f, 16.043f, 5.776f, 16.055f)
        lineTo(5.763f, 16.059f)
        lineTo(3.648f, 16.678f)
        curveTo(3.641f, 16.68f, 3.635f, 16.681f, 3.628f, 16.683f)
        curveTo(3.333f, 16.762f, 3.021f, 16.763f, 2.724f, 16.688f)
        curveTo(2.427f, 16.612f, 2.153f, 16.462f, 1.931f, 16.252f)
        curveTo(1.708f, 16.042f, 1.543f, 15.778f, 1.451f, 15.485f)
        curveTo(1.358f, 15.194f, 1.343f, 14.882f, 1.404f, 14.582f)
        curveTo(1.409f, 14.553f, 1.417f, 14.523f, 1.426f, 14.495f)
        lineTo(2.089f, 12.443f)
        lineTo(2.095f, 12.43f)
        curveTo(2.101f, 12.409f, 2.104f, 12.386f, 2.102f, 12.364f)
        curveTo(2.101f, 12.343f, 2.095f, 12.321f, 2.085f, 12.301f)
        curveTo(2.078f, 12.29f, 2.073f, 12.278f, 2.067f, 12.266f)
        curveTo(1.316f, 10.631f, 1.162f, 8.784f, 1.632f, 7.046f)
        curveTo(2.102f, 5.308f, 3.166f, 3.791f, 4.641f, 2.758f)
        close()
        moveTo(9.561f, 3.023f)
        curveTo(8.149f, 2.904f, 6.74f, 3.284f, 5.579f, 4.097f)
        curveTo(4.418f, 4.91f, 3.58f, 6.106f, 3.211f, 7.474f)
        curveTo(2.841f, 8.841f, 2.963f, 10.295f, 3.554f, 11.582f)
        lineTo(3.552f, 11.582f)
        curveTo(3.655f, 11.789f, 3.718f, 12.014f, 3.734f, 12.244f)
        curveTo(3.753f, 12.487f, 3.721f, 12.731f, 3.641f, 12.961f)
        lineTo(3.641f, 12.96f)
        lineTo(3.005f, 14.929f)
        curveTo(3.004f, 14.95f, 3.004f, 14.972f, 3.011f, 14.992f)
        curveTo(3.02f, 15.019f, 3.035f, 15.043f, 3.055f, 15.062f)
        curveTo(3.075f, 15.081f, 3.099f, 15.095f, 3.127f, 15.101f)
        curveTo(3.153f, 15.108f, 3.18f, 15.108f, 3.206f, 15.101f)
        lineTo(5.291f, 14.492f)
        curveTo(5.722f, 14.359f, 6.188f, 14.392f, 6.596f, 14.585f)
        lineTo(6.596f, 14.585f)
        curveTo(7.891f, 15.16f, 9.347f, 15.264f, 10.709f, 14.877f)
        curveTo(12.072f, 14.488f, 13.257f, 13.635f, 14.054f, 12.465f)
        curveTo(14.853f, 11.294f, 15.215f, 9.879f, 15.079f, 8.47f)
        curveTo(14.942f, 7.059f, 14.315f, 5.741f, 13.307f, 4.747f)
        curveTo(12.299f, 3.751f, 10.972f, 3.141f, 9.561f, 3.023f)
        close()
    }

    /**
     * Advanced Group: Two-player graphics.
     *
     * To match 18dp the visible size in the menu icon slot，use the center 22×22 effective area mapped to 24×24 viewport。
     */
    val advancedGroup: ImageVector = NIMIcons.solid("advancedGroup") {
        moveTo(10.071f, 2.182f)
        curveTo(13.132f, 2.182f, 15.615f, 4.664f, 15.615f, 7.725f)
        curveTo(15.615f, 9.676f, 14.605f, 11.391f, 13.08f, 12.38f)
        curveTo(14.179f, 12.799f, 15.189f, 13.447f, 16.036f, 14.293f)
        curveTo(17.618f, 15.876f, 18.508f, 18.021f, 18.508f, 20.257f)
        curveTo(18.508f, 20.656f, 18.184f, 20.98f, 17.785f, 20.98f)
        curveTo(17.386f, 20.98f, 17.062f, 20.656f, 17.062f, 20.257f)
        curveTo(17.062f, 18.404f, 16.324f, 16.627f, 15.014f, 15.316f)
        curveTo(13.703f, 14.006f, 11.925f, 13.269f, 10.071f, 13.269f)
        curveTo(8.218f, 13.269f, 6.441f, 14.006f, 5.129f, 15.316f)
        curveTo(3.819f, 16.627f, 3.082f, 18.404f, 3.082f, 20.257f)
        curveTo(3.082f, 20.656f, 2.759f, 20.98f, 2.36f, 20.98f)
        curveTo(1.96f, 20.98f, 1.636f, 20.656f, 1.636f, 20.257f)
        curveTo(1.636f, 18.021f, 2.527f, 15.876f, 4.108f, 14.293f)
        curveTo(4.955f, 13.447f, 5.965f, 12.799f, 7.064f, 12.38f)
        curveTo(5.539f, 11.391f, 4.528f, 9.676f, 4.528f, 7.725f)
        curveTo(4.529f, 4.664f, 7.01f, 2.182f, 10.071f, 2.182f)
        close()
        moveTo(16.729f, 3.211f)
        curveTo(16.933f, 2.868f, 17.375f, 2.755f, 17.719f, 2.959f)
        curveTo(18.502f, 3.423f, 19.161f, 4.072f, 19.633f, 4.851f)
        curveTo(20.105f, 5.631f, 20.377f, 6.516f, 20.427f, 7.426f)
        curveTo(20.476f, 8.335f, 20.301f, 9.243f, 19.916f, 10.068f)
        curveTo(19.657f, 10.623f, 19.307f, 11.127f, 18.885f, 11.566f)
        curveTo(20.719f, 13.263f, 22.364f, 16.163f, 22.364f, 19.294f)
        curveTo(22.364f, 19.692f, 22.041f, 20.015f, 21.641f, 20.016f)
        curveTo(21.242f, 20.016f, 20.918f, 19.693f, 20.918f, 19.294f)
        curveTo(20.918f, 16.305f, 19.124f, 13.49f, 17.35f, 12.159f)
        curveTo(17.169f, 12.023f, 17.062f, 11.809f, 17.062f, 11.581f)
        curveTo(17.062f, 11.354f, 17.169f, 11.14f, 17.35f, 11.004f)
        curveTo(17.889f, 10.599f, 18.321f, 10.067f, 18.605f, 9.457f)
        curveTo(18.889f, 8.847f, 19.02f, 8.176f, 18.983f, 7.504f)
        curveTo(18.947f, 6.831f, 18.744f, 6.178f, 18.395f, 5.602f)
        curveTo(18.046f, 5.026f, 17.56f, 4.544f, 16.981f, 4.201f)
        curveTo(16.639f, 3.997f, 16.525f, 3.554f, 16.729f, 3.211f)
        close()
        moveTo(10.071f, 3.627f)
        curveTo(7.81f, 3.627f, 5.975f, 5.462f, 5.975f, 7.725f)
        curveTo(5.975f, 9.981f, 7.798f, 11.81f, 10.051f, 11.822f)
        lineTo(10.092f, 11.822f)
        curveTo(12.346f, 11.811f, 14.17f, 9.981f, 14.17f, 7.725f)
        curveTo(14.17f, 5.462f, 12.334f, 3.627f, 10.071f, 3.627f)
        close()
    }

    val addContact: ImageVector = NIMIcons.stroke("addContact") {
        moveTo(15.5f, 20.5f)
        lineTo(15.5f, 18.6f)
        arcToRelative(4f, 4f, 0f, false, false, -4f, -4f)
        lineTo(5.2f, 14.6f)
        arcToRelative(4f, 4f, 0f, false, false, -4f, 4f)
        lineTo(1.2f, 20.5f)
        moveTo(4.5f, 7.3f)
        arcToRelative(3.8f, 3.8f, 0f, true, false, 7.6f, 0f)
        arcToRelative(3.8f, 3.8f, 0f, true, false, -7.6f, 0f)
        close()
        moveTo(19f, 8.2f)
        lineTo(19f, 14.2f)
        moveTo(22f, 11.2f)
        lineTo(16f, 11.2f)
    }

    // ---- Status / Input ----

    /** Single tick (sent) */
    val check: ImageVector = NIMIcons.stroke("check") {
        moveTo(20f, 6f); lineTo(9f, 17f); lineTo(4f, 12f)
    }

    /** Double tick (read, design draft `m1.8 12.6 4.2 4.2 8.6-9.2` ×2) */
    val checkDouble: ImageVector = NIMIcons.stroke("checkDouble") {
        moveTo(1.8f, 12.6f); lineTo(6f, 16.8f); lineTo(14.6f, 7.6f)
        moveTo(9.4f, 12.6f); lineTo(13.6f, 16.8f); lineTo(22.2f, 7.6f)
    }

    /** Error (filled circle + exclamation mark) */
    val error: ImageVector = NIMIcons.solid("error") {
        moveTo(12f, 2f)
        arcToRelative(10f, 10f, 0f, true, true, 0f, 20f)
        arcToRelative(10f, 10f, 0f, true, true, 0f, -20f)
        close()
    }

    /**
     * Message delivery failed icon (circle + exclamation point).**Align old project `drawable/ic_error.xml`**.
     *
     * The difference between ## and [error]
     *
     * [error] is a solid circle (without an exclamation point), used as a general "error" embellishment.
     * Old projects that failed to send used a complete icon with an exclamation mark——
     * If there is only a red dot, the user cannot tell whether it is "failed" or "unread mark".
     *
     * ## Geometry
     *
     * The old project viewport is 21×21, width/height 20dp, and the path is moved as it is.
     * (`tools/svg2compose_full.py` conversion, no manual drawing).
     *
     * ⚠️ Required `evenOdd`: The outer circle is a closed path, and the exclamation point is the other two closed paths.
     * Using the default NonZero will fill in the exclamation points together, and the icon will become a dot.
     * This is directly related to "the design is visually consistent with the old project" and is not an optional detail.
     */
    val sendFailed: ImageVector = NIMIcons.solidExtended(
        name = "sendFailed",
        viewportWidth = 21f,
        viewportHeight = 21f,
        evenOdd = true,
    ) {
        // outer circle
        moveTo(10.5f, 0f)
        curveTo(4.706f, 0f, 0f, 4.706f, 0f, 10.5f)
        curveTo(0f, 16.294f, 4.706f, 21f, 10.5f, 21f)
        curveTo(16.294f, 21f, 21f, 16.294f, 21f, 10.5f)
        curveTo(21f, 4.706f, 16.294f, 0f, 10.5f, 0f)
        close()
        // Under the exclamation point
        moveTo(11.25f, 16.5f)
        lineTo(9.75f, 16.5f)
        lineTo(9.75f, 15f)
        lineTo(11.25f, 15f)
        lineTo(11.25f, 16.5f)
        close()
        // Exclamation mark vertical bar
        moveTo(9.75f, 13.5f)
        lineTo(9.75f, 4.5f)
        lineTo(11.25f, 4.5f)
        lineTo(11.25f, 13.5f)
        lineTo(9.75f, 13.5f)
        close()
    }

    /**
     * Send (design draft solid `M3.4 20.4 21 12 3.4 3.6 3.4 10l12 2-12 2 0 6.4Z`).
     *
     * Note that the penultimate step is relative to the vertical line `0 6.4` (draw to y=20.4 and close), then close.
     * Missing this step will result in a triangle with missing corners.
     */
    val sendSolid: ImageVector = NIMIcons.solid("sendSolid") {
        moveTo(3.4f, 20.4f)
        lineTo(21f, 12f)
        lineTo(3.4f, 3.6f)
        lineTo(3.4f, 10f)
        lineTo(15.4f, 12f)
        lineTo(3.4f, 14f)
        lineTo(3.4f, 20.4f)
        close()
    }

    /** Attachment panel "camera", SVG from design draft screen 33 (viewBox 28.9971×27.752) */
    val camera: ImageVector = ImageVector.Builder(
        name = "camera",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 28.9971f,
        viewportHeight = 27.752f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(20.4496f, 1.9417f)
            quadTo(19.9653f, 1.0446f, 19.0895f, 0.5222f)
            quadTo(18.2137f, -0.0002f, 17.194f, -0.0002f)
            lineTo(11.804f, -0.0002f)
            quadTo(10.7854f, -0.0002f, 9.9103f, 0.5211f)
            quadTo(9.0351f, 1.0424f, 8.5502f, 1.9382f)
            lineTo(7.89f, 3.1585f)
            quadTo(7.6674f, 3.5697f, 7.2653f, 3.8087f)
            quadTo(6.8632f, 4.0487f, 6.3951f, 4.0487f)
            quadTo(3.7461f, 4.0487f, 1.8729f, 5.9219f)
            quadTo(-0.0002f, 7.795f, -0.0002f, 10.4441f)
            lineTo(-0.0002f, 19.814f)
            quadTo(-0.0002f, 23.1021f, 2.3248f, 25.4271f)
            quadTo(4.6498f, 27.7521f, 7.9378f, 27.7521f)
            lineTo(21.0588f, 27.7521f)
            quadTo(24.3469f, 27.7521f, 26.6719f, 25.4271f)
            quadTo(28.9969f, 23.1021f, 28.9969f, 19.814f)
            lineTo(28.9969f, 10.4441f)
            quadTo(28.9969f, 7.795f, 27.1237f, 5.9219f)
            quadTo(25.2506f, 4.0487f, 22.6015f, 4.0487f)
            quadTo(22.133f, 4.0487f, 21.7306f, 3.8087f)
            quadTo(21.3283f, 3.5687f, 21.1057f, 3.1565f)
            lineTo(20.4496f, 1.9417f)
            close()
            moveTo(17.194f, 1.9998f)
            quadTo(17.6626f, 1.9998f, 18.0649f, 2.2393f)
            quadTo(18.4673f, 2.4798f, 18.6899f, 2.8922f)
            lineTo(19.3458f, 4.1067f)
            quadTo(19.8302f, 5.004f, 20.706f, 5.5263f)
            quadTo(21.5818f, 6.0487f, 22.6015f, 6.0487f)
            quadTo(24.4221f, 6.0487f, 25.7095f, 7.3361f)
            quadTo(26.9969f, 8.6235f, 26.9969f, 10.4441f)
            lineTo(26.9969f, 19.814f)
            quadTo(26.9969f, 22.2736f, 25.2577f, 24.0129f)
            quadTo(23.5185f, 25.7521f, 21.0588f, 25.7521f)
            lineTo(7.9378f, 25.7521f)
            quadTo(5.4782f, 25.7521f, 3.739f, 24.0129f)
            quadTo(1.9998f, 22.2736f, 1.9998f, 19.814f)
            lineTo(1.9998f, 10.4441f)
            quadTo(1.9998f, 8.6235f, 3.2871f, 7.3361f)
            quadTo(4.5745f, 6.0487f, 6.3951f, 6.0487f)
            quadTo(7.4137f, 6.0487f, 8.2889f, 5.5275f)
            quadTo(9.164f, 5.0061f, 9.6491f, 4.1102f)
            lineTo(10.309f, 2.8903f)
            quadTo(10.5318f, 2.4788f, 10.9338f, 2.2393f)
            quadTo(11.3359f, 1.9998f, 11.804f, 1.9998f)
            lineTo(17.194f, 1.9998f)
            close()
            moveTo(10.1791f, 19.5437f)
            quadTo(11.9679f, 21.3323f, 14.4976f, 21.3323f)
            quadTo(17.0273f, 21.3323f, 18.8161f, 19.5437f)
            quadTo(20.605f, 17.7551f, 20.605f, 15.2256f)
            quadTo(20.605f, 12.6961f, 18.8161f, 10.9074f)
            quadTo(17.0273f, 9.1189f, 14.4976f, 9.1189f)
            quadTo(11.9679f, 9.1189f, 10.1791f, 10.9074f)
            quadTo(8.3903f, 12.6961f, 8.3903f, 15.2256f)
            quadTo(8.3903f, 17.7551f, 10.1791f, 19.5437f)
            close()
            moveTo(17.402f, 18.1294f)
            quadTo(16.199f, 19.3323f, 14.4976f, 19.3323f)
            quadTo(12.7963f, 19.3323f, 11.5932f, 18.1294f)
            quadTo(10.3903f, 16.9266f, 10.3903f, 15.2256f)
            quadTo(10.3903f, 13.5246f, 11.5932f, 12.3217f)
            quadTo(12.7963f, 11.1189f, 14.4976f, 11.1189f)
            quadTo(16.199f, 11.1189f, 17.402f, 12.3217f)
            quadTo(18.605f, 13.5246f, 18.605f, 15.2256f)
            quadTo(18.605f, 16.9266f, 17.402f, 18.1294f)
            close()
        }
    }.build()

    /** Attachment panel "file", SVG from design draft screen 33 (viewBox 28.7998×26.3311) */
    val file: ImageVector = ImageVector.Builder(
        name = "file",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 28.7998f,
        viewportHeight = 26.3311f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(7.0004f, 0f)
            curveTo(3.1344f, 0f, 0.0004f, 3.134f, 0.0004f, 7f)
            lineTo(0.0004f, 19.3314f)
            curveTo(0.0004f, 23.1974f, 3.1344f, 26.3314f, 7.0004f, 26.3314f)
            lineTo(21.8004f, 26.3314f)
            curveTo(25.6664f, 26.3314f, 28.8004f, 23.1974f, 28.8004f, 19.3314f)
            lineTo(28.8004f, 11.1143f)
            curveTo(28.8004f, 7.2483f, 25.6664f, 4.1143f, 21.8004f, 4.1143f)
            lineTo(16.6789f, 4.1143f)
            curveTo(15.8921f, 4.1143f, 15.1511f, 3.7438f, 14.6789f, 3.1143f)
            lineTo(13.8433f, 2f)
            curveTo(12.899f, 0.741f, 11.417f, 0f, 9.8433f, 0f)
            lineTo(7.0004f, 0f)
            close()
            moveTo(7.0004f, 2f)
            curveTo(4.239f, 2f, 2.0004f, 4.2386f, 2.0004f, 7f)
            lineTo(2.0004f, 10.3143f)
            lineTo(26.7367f, 10.3143f)
            curveTo(26.3538f, 7.9331f, 24.2895f, 6.1143f, 21.8004f, 6.1143f)
            lineTo(16.6789f, 6.1143f)
            curveTo(15.2626f, 6.1143f, 13.9288f, 5.4474f, 13.079f, 4.3143f)
            lineTo(12.2432f, 3.2f)
            curveTo(11.6767f, 2.4446f, 10.7875f, 2f, 9.8433f, 2f)
            lineTo(7.0004f, 2f)
            close()
            moveTo(2.0004f, 19.3314f)
            lineTo(2.0004f, 12.3143f)
            lineTo(26.8004f, 12.3143f)
            lineTo(26.8004f, 19.3314f)
            curveTo(26.8004f, 22.0928f, 24.5618f, 24.3314f, 21.8004f, 24.3314f)
            lineTo(7.0004f, 24.3314f)
            curveTo(4.239f, 24.3314f, 2.0004f, 22.0928f, 2.0004f, 19.3314f)
            close()
        }
    }.build()

    /** Attachment panel "Video", SVG from design draft screen 33 (frame + lens two layers) */
    val video: ImageVector = ImageVector.Builder(
        name = "video",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 33.6504f,
        viewportHeight = 23f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(8f, 0f)
            curveTo(3.5817f, 0f, 0f, 3.5817f, 0f, 8f)
            lineTo(0f, 15f)
            curveTo(0f, 19.4183f, 3.5817f, 23f, 8f, 23f)
            lineTo(16f, 23f)
            curveTo(20.4183f, 23f, 24f, 19.4183f, 24f, 15f)
            lineTo(24f, 8f)
            curveTo(24f, 3.5817f, 20.4183f, 0f, 16f, 0f)
            lineTo(8f, 0f)
            close()
            moveTo(8f, 2f)
            curveTo(4.6863f, 2f, 2f, 4.6863f, 2f, 8f)
            lineTo(2f, 15f)
            curveTo(2f, 18.3137f, 4.6863f, 21f, 8f, 21f)
            lineTo(16f, 21f)
            curveTo(19.3137f, 21f, 22f, 18.3137f, 22f, 15f)
            lineTo(22f, 8f)
            curveTo(22f, 4.6863f, 19.3137f, 2f, 16f, 2f)
            lineTo(8f, 2f)
            close()
            moveTo(24.1325f, 16.1936f)
            lineTo(29.1508f, 19.0909f)
            quadTo(29.8763f, 19.5098f, 30.6995f, 19.4954f)
            quadTo(31.4737f, 19.4818f, 32.1508f, 19.0909f)
            quadTo(32.8279f, 18.7f, 33.2267f, 18.0363f)
            quadTo(33.6508f, 17.3306f, 33.6508f, 16.4928f)
            lineTo(33.6508f, 6.5038f)
            quadTo(33.6508f, 5.6661f, 33.2267f, 4.9603f)
            quadTo(32.8279f, 4.2966f, 32.1508f, 3.9057f)
            quadTo(31.4737f, 3.5148f, 30.6995f, 3.5013f)
            quadTo(29.8763f, 3.4869f, 29.1508f, 3.9057f)
            lineTo(24.1325f, 6.8029f)
            curveTo(24.2148f, 7.2628f, 24.2577f, 7.7364f, 24.2577f, 8.2199f)
            lineTo(24.2577f, 9.0401f)
            lineTo(30.1508f, 5.6378f)
            quadTo(30.6508f, 5.3491f, 31.1508f, 5.6378f)
            quadTo(31.6508f, 5.9264f, 31.6508f, 6.5038f)
            lineTo(31.6508f, 16.4928f)
            quadTo(31.6508f, 17.0702f, 31.1508f, 17.3589f)
            quadTo(30.6508f, 17.6475f, 30.1508f, 17.3589f)
            lineTo(24.2577f, 13.9565f)
            lineTo(24.2577f, 14.7762f)
            curveTo(24.2577f, 15.2599f, 24.2148f, 15.7336f, 24.1325f, 16.1936f)
            close()
        }
        path(fill = SolidColor(Color.Black)) {
            moveTo(0.0017f, 12.6942f)
            lineTo(5.0199f, 15.5915f)
            quadTo(5.7454f, 16.0103f, 6.5687f, 15.9959f)
            quadTo(7.3428f, 15.9824f, 8.0199f, 15.5915f)
            quadTo(8.697f, 15.2005f, 9.0958f, 14.5369f)
            quadTo(9.5199f, 13.8311f, 9.5199f, 12.9934f)
            lineTo(9.5199f, 3.0043f)
            quadTo(9.5199f, 2.1666f, 9.0958f, 1.4608f)
            quadTo(8.697f, 0.7972f, 8.0199f, 0.4062f)
            quadTo(7.3428f, 0.0153f, 6.5687f, 0.0018f)
            quadTo(5.7454f, -0.0126f, 5.0199f, 0.4062f)
            lineTo(0.0018f, 3.3035f)
            curveTo(0.084f, 3.7634f, 0.1269f, 4.2369f, 0.1269f, 4.7204f)
            lineTo(0.1269f, 5.5407f)
            lineTo(6.0199f, 2.1383f)
            quadTo(6.5199f, 1.8496f, 7.0199f, 2.1383f)
            quadTo(7.5199f, 2.427f, 7.5199f, 3.0043f)
            lineTo(7.5199f, 12.9934f)
            quadTo(7.5199f, 13.5707f, 7.0199f, 13.8594f)
            quadTo(6.5199f, 14.1481f, 6.0199f, 13.8594f)
            lineTo(0.1269f, 10.457f)
            lineTo(0.1269f, 11.2768f)
            curveTo(0.1269f, 11.7605f, 0.0839f, 12.2341f, 0.0017f, 12.6942f)
            close()
        }
    }.build()
    // ----Header bar and more panels (extracted item by item from SVG provided by user on 2026-12-07)----

    /**
     * "More" on the right side of the header bar: three horizontal dots.
     *
     * Source `Frame 1321316196 (1).svg`.The SVG also has a layer of `44×44`'s glass mimic capsule on the outside.
     * (Black 25% + White 25% + #444 60% + #F8F8F8 20% mixed), that is the decorative effect of Figma,
     * **Don't draw here** - `design.md §2.6` prohibits hard-coded colors, and the component layer has Touch hot spots.
     * The center of the three-point circle is y=29.7, x=31/38.5/46, and the radius is 1.5. In the 77 viewport, it is the coordinate of the 24 viewport below.
     */
    /**
     * "More" on the right side of the header bar: three horizontal dots.
     *
     * Source `Frame 1321316196 (1).svg` (viewBox 77).This SVG has another layer of `44×44`
     * Glass Mimicry Capsule (Black 25% + White 25% + #444 60% + #F8F8F8 20% Mix), that’s from Figma
     * Decoration effect, **not drawn here** - `design.md §2.6` prohibits hard-coded colors, and the component layer has its own Touch hot zone.
     *
     * The geometry is taken verbatim from the SVG: center y=29.7, x=31 / 38.5 / 46, radius 1.5, fill #111111.
     * Use `curveTo` to draw a circle (`PathBuilder` does not have `addOval`), and use 0.5523r as the control point offset for the circle with radius r.
     */
    /**
     * There are three "More" dots on the right side of the header bar (`Frame 1321316196.svg` provided by user 2026-12-07).
     *
     * ## ⚠️ The viewport must be tightened close to the graphics, otherwise the visual "frame will be larger or smaller"
     *
     * The original SVG canvas is **77×77**, but three points only occupy x 29.5~47.5 (width 18),
     * y 28.2~31.2 (high 3) - **Horizontal only takes up 23% of the canvas**.
     * `ImageVector` will zoom the entire viewport into `Icon(size)`,
     * So in the 24dp box, only 24×23% ≈ **5.6dp width and point diameter 0.94dp** are actually drawn.
     * It looks like "the button is not small but the icon is small" (user feedback 2026-12-09).
     *
     * This is not a scaleType problem - `Icon` uses `ContentScale.Fit` internally
     * (Scale to the box proportionally). When the viewport proportion is unbalanced, Fit will only make the graphic smaller.
     *
     * ## Cultivation
     *
     * The viewport receives **27** and translates the coordinates `(-4.5, -4.5)` to center the graphic:
     * - Horizontal proportion 18/27 ≈ **67%**;
     * - The visible width of the 24dp frame is **16dp**, the point diameter is **2.67dp**, and the point spacing is 6.67dp;
     * -Leave 4dp horizontally on the left and right sides, so as not to hit the edge of the frame.
     *
     * Only the viewport and translation amount are changed, and the shape/spacing ratio of the points remains completely unchanged.
     *
     * Evolution: 77 (accounting for 23%, too small) → 36 (accounting for 50%) → **27 (accounting for 67%, users require a larger size)**.
     */
    val headerMore: ImageVector = NIMIcons.solid("headerMore", viewport = 27f) {
        val cy = 13.5f
        val r = 1.5f
        val k = 0.5523f * r
        for (cx in floatArrayOf(6f, 13.5f, 21f)) {
            moveTo(cx - r, cy)
            curveTo(cx - r, cy - k, cx - k, cy - r, cx, cy - r)
            curveTo(cx + k, cy - r, cx + r, cy - k, cx + r, cy)
            curveTo(cx + r, cy + k, cx + k, cy + r, cx, cy + r)
            curveTo(cx - k, cy + r, cx - r, cy + k, cx - r, cy)
            close()
        }
    }

    /**
     * More panels·Photography
     *
     * User provides `icon/shoot.svg`,
     * viewBox 64×64。
     *
     * ## ⚠️ It is a **two-color** icon and cannot be used with `NIMIcons.solid`
     *
     * SVG original text has two layers:
     * ```xml
     * <rect fill="#F0F2F5"/> ← 64×64 rounded corners 20 gray background
     * <path fill="#111111"/> ← Icon body
     * ```
     *
     * `solid` will dye the entire graphic into the same color, and the gray background will disappear directly;
     * When used with `tint = Unspecified`, it will render into pure black (tested on a real machine).
     *
     * Therefore, each of the two paths writes a fixed color, and the caller passes `tint = Unspecified` to retain the original color.
     */
    val attachCamera: ImageVector = ImageVector.Builder(
        name = "attachCamera",
        defaultWidth = 64.dp,
        defaultHeight = 64.dp,
        viewportWidth = 64f,
        viewportHeight = 64f,
    ).apply {
        // Gray rounded bottom #F0F2F5
        path(fill = SolidColor(Color(0xFFF0F2F5))) {
            moveTo(20f, 0f)
            lineTo(44f, 0f)
            arcToRelative(20f, 20f, 0f, false, true, 20f, 20f)
            lineTo(64f, 44f)
            arcToRelative(20f, 20f, 0f, false, true, -20f, 20f)
            lineTo(20f, 64f)
            arcToRelative(20f, 20f, 0f, false, true, -20f, -20f)
            lineTo(0f, 20f)
            arcToRelative(20f, 20f, 0f, false, true, 20f, -20f)
            close()
        }
        // Icon body #111111
        path(fill = SolidColor(Color(0xFF111111))) {
            moveTo(34.694f, 18.4f)
            curveTo(35.362f, 18.4f, 36.017f, 18.581f, 36.59f, 18.923f)
            curveTo(37.163f, 19.265f, 37.632f, 19.755f, 37.949f, 20.342f)
            lineTo(37.95f, 20.342f)
            lineTo(38.605f, 21.557f)
            lineTo(38.606f, 21.557f)
            curveTo(38.752f, 21.826f, 38.967f, 22.052f, 39.23f, 22.209f)
            curveTo(39.494f, 22.366f, 39.795f, 22.449f, 40.102f, 22.449f)
            curveTo(43.633f, 22.449f, 46.497f, 25.313f, 46.497f, 28.845f)
            lineTo(46.497f, 38.215f)
            curveTo(46.497f, 42.599f, 42.943f, 46.152f, 38.56f, 46.152f)
            lineTo(25.439f, 46.152f)
            curveTo(21.055f, 46.152f, 17.5f, 42.599f, 17.5f, 38.215f)
            lineTo(17.5f, 28.845f)
            curveTo(17.5f, 25.313f, 20.363f, 22.449f, 23.895f, 22.449f)
            curveTo(24.202f, 22.449f, 24.503f, 22.367f, 24.766f, 22.21f)
            curveTo(25.029f, 22.053f, 25.245f, 21.828f, 25.391f, 21.559f)
            lineTo(26.051f, 20.339f)
            lineTo(26.177f, 20.123f)
            curveTo(26.487f, 19.632f, 26.909f, 19.22f, 27.41f, 18.922f)
            curveTo(27.983f, 18.581f, 28.638f, 18.4f, 29.305f, 18.4f)
            lineTo(34.694f, 18.4f)
            close()
            moveTo(29.305f, 20.4f)
            curveTo(28.998f, 20.4f, 28.697f, 20.483f, 28.434f, 20.64f)
            curveTo(28.171f, 20.796f, 27.955f, 21.022f, 27.81f, 21.291f)
            lineTo(27.149f, 22.511f)
            curveTo(26.832f, 23.097f, 26.362f, 23.587f, 25.789f, 23.928f)
            curveTo(25.216f, 24.269f, 24.562f, 24.449f, 23.895f, 24.449f)
            curveTo(21.468f, 24.449f, 19.5f, 26.417f, 19.5f, 28.845f)
            lineTo(19.5f, 38.215f)
            curveTo(19.5f, 41.494f, 22.159f, 44.152f, 25.439f, 44.152f)
            lineTo(38.56f, 44.152f)
            curveTo(41.839f, 44.152f, 44.497f, 41.494f, 44.497f, 38.215f)
            lineTo(44.497f, 28.845f)
            curveTo(44.497f, 26.417f, 42.529f, 24.449f, 40.102f, 24.449f)
            curveTo(39.434f, 24.449f, 38.779f, 24.268f, 38.206f, 23.927f)
            curveTo(37.633f, 23.585f, 37.163f, 23.094f, 36.846f, 22.507f)
            lineTo(36.19f, 21.293f)
            curveTo(36.045f, 21.023f, 35.828f, 20.798f, 35.565f, 20.641f)
            curveTo(35.302f, 20.484f, 35.001f, 20.4f, 34.694f, 20.4f)
            lineTo(29.305f, 20.4f)
            close()
            moveTo(31.998f, 27.52f)
            curveTo(35.371f, 27.52f, 38.105f, 30.253f, 38.105f, 33.626f)
            curveTo(38.105f, 36.998f, 35.371f, 39.733f, 31.998f, 39.733f)
            curveTo(28.625f, 39.733f, 25.891f, 36.999f, 25.891f, 33.626f)
            curveTo(25.891f, 30.253f, 28.625f, 27.52f, 31.998f, 27.52f)
            close()
            moveTo(31.998f, 29.52f)
            curveTo(29.73f, 29.52f, 27.891f, 31.358f, 27.891f, 33.626f)
            curveTo(27.891f, 35.894f, 29.73f, 37.733f, 31.998f, 37.733f)
            curveTo(34.266f, 37.733f, 36.105f, 35.894f, 36.105f, 33.626f)
            curveTo(36.105f, 31.358f, 34.266f, 29.52f, 31.998f, 29.52f)
            close()
        }
    }.build()

    /**
     * Title bar·Audio call (single chat).
     *
     * User 2026-12-10 provided `audio_call.svg`, viewBox 24×24, monochrome `#111111`.
     * Extract paths one by one, no hand-drawing.
     */
    val audioCall: ImageVector = ImageVector.Builder(
        name = "audioCall",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
    moveTo(7.62598f, 2.5f)
    curveTo(8.28892f, 2.50003f, 8.92471f, 2.76375f, 9.39355f, 3.23242f)
    curveTo(9.86238f, 3.70125f, 10.1259f, 4.33699f, 10.126f, 5.0f)
    verticalLineTo(7.62598f)
    curveTo(10.126f, 8.01409f, 10.0359f, 8.397f, 9.8623f, 8.74414f)
    curveTo(9.68872f, 9.09121f, 9.43643f, 9.39314f, 9.12598f, 9.62598f)
    lineTo(8.72168f, 9.92969f)
    lineTo(8.69238f, 9.96094f)
    curveTo(8.68479f, 9.97275f, 8.67907f, 9.98613f, 8.67578f, 10.0f)
    curveTo(8.66918f, 10.028f, 8.67296f, 10.0581f, 8.68555f, 10.084f)
    curveTo(9.80638f, 12.3588f, 11.6479f, 14.1992f, 13.9229f, 15.3193f)
    curveTo(13.9474f, 15.3295f, 13.9751f, 15.3316f, 14.001f, 15.3252f)
    curveTo(14.0283f, 15.3183f, 14.0532f, 15.3027f, 14.0703f, 15.2803f)
    verticalLineTo(15.2793f)
    lineTo(14.3809f, 14.8721f)
    curveTo(14.6132f, 14.564f, 14.9146f, 14.3142f, 15.2598f, 14.1416f)
    curveTo(15.6068f, 13.9681f, 15.99f, 13.877f, 16.3779f, 13.877f)
    horizontalLineTo(19.0029f)
    curveTo(19.666f, 13.877f, 20.3026f, 14.1406f, 20.7715f, 14.6094f)
    curveTo(21.2404f, 15.0783f, 21.5039f, 15.7148f, 21.5039f, 16.3779f)
    verticalLineTo(19.0029f)
    curveTo(21.5039f, 19.666f, 21.2404f, 20.3026f, 20.7715f, 20.7715f)
    curveTo(20.3026f, 21.2402f, 19.6659f, 21.5039f, 19.0029f, 21.5039f)
    curveTo(14.6264f, 21.5037f, 10.4287f, 19.7646f, 7.33398f, 16.6699f)
    curveTo(4.23919f, 13.575f, 2.50001f, 9.37679f, 2.5f, 5.0f)
    curveTo(2.50009f, 4.33711f, 2.76375f, 3.70122f, 3.23242f, 3.23242f)
    curveTo(3.70114f, 2.7637f, 4.33716f, 2.50021f, 5.0f, 2.5f)
    horizontalLineTo(7.62598f)
    moveTo(5.0f, 4.0f)
    curveTo(4.73498f, 4.00021f, 4.48038f, 4.10556f, 4.29297f, 4.29297f)
    curveTo(4.1056f, 4.48046f, 4.00009f, 4.73493f, 4.0f, 5.0f)
    curveTo(4.00001f, 8.97897f, 5.58104f, 12.7958f, 8.39453f, 15.6094f)
    curveTo(11.208f, 18.4227f, 15.0242f, 20.0037f, 19.0029f, 20.0039f)
    curveTo(19.2681f, 20.0039f, 19.5234f, 19.8984f, 19.7109f, 19.7109f)
    curveTo(19.8985f, 19.5233f, 20.0039f, 19.2682f, 20.0039f, 19.0029f)
    verticalLineTo(16.3779f)
    curveTo(20.0039f, 16.1126f, 19.8985f, 15.8575f, 19.7109f, 15.6699f)
    curveTo(19.5234f, 15.4825f, 19.2681f, 15.377f, 19.0029f, 15.377f)
    horizontalLineTo(16.3779f)
    curveTo(16.223f, 15.377f, 16.0693f, 15.4132f, 15.9307f, 15.4824f)
    curveTo(15.7919f, 15.5519f, 15.6702f, 15.6532f, 15.5771f, 15.7773f)
    lineTo(15.5732f, 15.7822f)
    lineTo(15.2627f, 16.1875f)
    lineTo(15.2637f, 16.1885f)
    curveTo(15.04f, 16.4822f, 14.7225f, 16.6918f, 14.3643f, 16.7812f)
    curveTo(14.0061f, 16.8706f, 13.6275f, 16.8347f, 13.292f, 16.6807f)
    curveTo(13.2863f, 16.6781f, 13.28f, 16.6756f, 13.2744f, 16.6729f)
    curveTo(10.6951f, 15.4068f, 8.60712f, 13.3219f, 7.33789f, 10.7441f)
    lineTo(7.33691f, 10.7412f)
    curveTo(7.1725f, 10.4039f, 7.12937f, 10.0195f, 7.21582f, 9.6543f)
    curveTo(7.3023f, 9.28915f, 7.51333f, 8.9651f, 7.81152f, 8.7373f)
    lineTo(7.81641f, 8.7334f)
    lineTo(8.22656f, 8.42578f)
    curveTo(8.3505f, 8.33271f, 8.45115f, 8.21186f, 8.52051f, 8.07324f)
    curveTo(8.58994f, 7.93438f, 8.62595f, 7.78123f, 8.62598f, 7.62598f)
    verticalLineTo(5.0f)
    curveTo(8.62588f, 4.73482f, 8.52053f, 4.48049f, 8.33301f, 4.29297f)
    curveTo(8.14546f, 4.1056f, 7.89109f, 4.00003f, 7.62598f, 4.0f)
    horizontalLineTo(5.0f)
        }
    }.build()

    /**
     * Title bar·Video call (single chat).
     *
     * User 2026-12-10 provided `video_call.svg`, viewBox 24×24.
     *
     * ⚠️ Graphics x range `0.9995~23.03`, almost full of 24 viewports——
     * The calling point `size(24.dp)` will appear larger than the audio icon. It is the original design draft, do not shrink it.
     */
    val videoCall: ImageVector = ImageVector.Builder(
        name = "videoCall",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
    moveTo(11.9419f, 4.34009f)
    curveTo(14.4457f, 4.46737f, 16.4914f, 6.32199f, 16.9165f, 8.7356f)
    lineTo(20.0337f, 6.93677f)
    curveTo(21.3669f, 6.16721f, 23.0335f, 7.12982f, 23.0337f, 8.66919f)
    verticalLineTo(15.3284f)
    curveTo(23.0337f, 16.868f, 21.367f, 17.8306f, 20.0337f, 17.0608f)
    lineTo(16.9907f, 15.303f)
    curveTo(16.8387f, 18.0164f, 14.659f, 20.1883f, 11.9419f, 20.3264f)
    lineTo(11.6675f, 20.3333f)
    horizontalLineTo(6.3335f)
    curveTo(3.48028f, 20.3331f, 1.15032f, 18.0924f, 1.00732f, 15.2747f)
    lineTo(0.999512f, 15.0002f)
    verticalLineTo(9.66626f)
    curveTo(0.999688f, 6.721f, 3.38824f, 4.33343f, 6.3335f, 4.33325f)
    horizontalLineTo(11.6675f)
    lineTo(11.9419f, 4.34009f)
    moveTo(6.3335f, 5.83325f)
    curveTo(4.21666f, 5.83343f, 2.50066f, 7.54943f, 2.50049f, 9.66626f)
    verticalLineTo(15.0002f)
    curveTo(2.50066f, 17.1171f, 4.21666f, 18.8331f, 6.3335f, 18.8333f)
    horizontalLineTo(11.6675f)
    curveTo(13.7841f, 18.8328f, 15.5003f, 17.1169f, 15.5005f, 15.0002f)
    verticalLineTo(9.66626f)
    curveTo(15.5003f, 7.54959f, 13.7841f, 5.83369f, 11.6675f, 5.83325f)
    horizontalLineTo(6.3335f)
    moveTo(21.7007f, 8.66919f)
    curveTo(21.7005f, 8.15622f, 21.145f, 7.83568f, 20.7007f, 8.09204f)
    lineTo(17.0005f, 10.2268f)
    verticalLineTo(13.7688f)
    lineTo(20.7007f, 15.9055f)
    curveTo(21.1451f, 16.1621f, 21.7007f, 15.8416f, 21.7007f, 15.3284f)
    verticalLineTo(8.66919f)
        }
    }.build()

    /**
     * Emoticon reply overlay·"Quickly add emoticon" entrance (smiley face + plus sign).
     *
     * User 2026-12-10 provided `Frame.svg`, 18×18, `#555` monochrome.
     *
     * ## Why keep 6 group translations as they are?
     *
     * The `transform="matrix(1 0 0 1 tx ty)"` of each of the 6 paths in SVG is for the design tool
     * Export product (graphic body coordinates + independent translation).Merging into a path requires manual calculation of the displacement of each segment.
     * It is easy to miscalculate; keep group and SVG in one-to-one correspondence, so it is easier to check when making changes.
     *
     * ## Visual properties
     *
     * This is the **stroke** icon (SVG is converted to a filled shape with a 1.5px line width, so `-0.75`/`0.75` appears
     * compensation coordinates).It is not a solid shape. Do not add strokes at the calling location when scaling.
     */
    val reactionQuickAdd: ImageVector = ImageVector.Builder(
        name = "reactionQuickAdd",
        defaultWidth = 18.dp,
        defaultHeight = 18.dp,
        viewportWidth = 18f,
        viewportHeight = 18f,
    ).apply {
            group(translationX = 1.50038f, translationY = 1.4996f) {
                path(fill = SolidColor(Color(0xFF555555))) {
                moveTo(8.3549f, 0.8044f)
                curveTo(8.7658f, 0.8568f, 9.1414f, 0.5663f, 9.1938f, 0.1554f)
                curveTo(9.2463f, -0.2555f, 8.9557f, -0.6311f, 8.5449f, -0.6836f)
                lineTo(8.4499f, 0.0604f)
                lineTo(8.3549f, 0.8044f)
                close()
                moveTo(15.6836f, 6.4552f)
                curveTo(15.6311f, 6.0443f, 15.2555f, 5.7537f, 14.8446f, 5.8062f)
                curveTo(14.4338f, 5.8586f, 14.1432f, 6.2343f, 14.1956f, 6.6451f)
                lineTo(14.9396f, 6.5501f)
                lineTo(15.6836f, 6.4552f)
                close()
                moveTo(8.4499f, 0.0604f)
                lineTo(8.5449f, -0.6836f)
                curveTo(6.8377f, -0.9015f, 5.1051f, -0.5801f, 3.5897f, 0.2356f)
                lineTo(3.9452f, 0.896f)
                lineTo(4.3006f, 1.5564f)
                curveTo(5.5405f, 0.889f, 6.9581f, 0.626f, 8.3549f, 0.8044f)
                lineTo(8.4499f, 0.0604f)
                close()
                moveTo(3.9452f, 0.896f)
                lineTo(3.5897f, 0.2356f)
                curveTo(2.0742f, 1.0513f, 0.8519f, 2.3206f, 0.0937f, 3.8656f)
                lineTo(0.767f, 4.196f)
                lineTo(1.4403f, 4.5264f)
                curveTo(2.0606f, 3.2623f, 3.0607f, 2.2238f, 4.3006f, 1.5564f)
                lineTo(3.9452f, 0.896f)
                close()
                moveTo(0.767f, 4.196f)
                lineTo(0.0937f, 3.8656f)
                curveTo(-0.6645f, 5.4106f, -0.9205f, 7.1541f, -0.6385f, 8.8519f)
                lineTo(0.1014f, 8.729f)
                lineTo(0.8412f, 8.6061f)
                curveTo(0.6105f, 7.217f, 0.82f, 5.7905f, 1.4403f, 4.5264f)
                lineTo(0.767f, 4.196f)
                close()
                moveTo(0.1014f, 8.729f)
                lineTo(-0.6385f, 8.8519f)
                curveTo(-0.3565f, 10.5496f, 0.4494f, 12.1167f, 1.6664f, 13.3336f)
                lineTo(2.1967f, 12.8033f)
                lineTo(2.7271f, 12.273f)
                curveTo(1.7313f, 11.2773f, 1.072f, 9.9951f, 0.8412f, 8.6061f)
                lineTo(0.1014f, 8.729f)
                close()
                moveTo(2.1967f, 12.8033f)
                lineTo(1.6664f, 13.3336f)
                curveTo(2.8833f, 14.5506f, 4.4504f, 15.3565f, 6.1482f, 15.6385f)
                lineTo(6.2711f, 14.8986f)
                lineTo(6.394f, 14.1588f)
                curveTo(5.0049f, 13.928f, 3.7227f, 13.2687f, 2.7271f, 12.273f)
                lineTo(2.1967f, 12.8033f)
                close()
                moveTo(6.2711f, 14.8986f)
                lineTo(6.1482f, 15.6385f)
                curveTo(7.8459f, 15.9205f, 9.5894f, 15.6645f, 11.1344f, 14.9063f)
                lineTo(10.804f, 14.233f)
                lineTo(10.4736f, 13.5597f)
                curveTo(9.2095f, 14.18f, 7.783f, 14.3895f, 6.394f, 14.1588f)
                lineTo(6.2711f, 14.8986f)
                close()
                moveTo(10.804f, 14.233f)
                lineTo(11.1344f, 14.9063f)
                curveTo(12.6794f, 14.1482f, 13.9487f, 12.9258f, 14.7644f, 11.4104f)
                lineTo(14.104f, 11.0549f)
                lineTo(13.4436f, 10.6994f)
                curveTo(12.7762f, 11.9393f, 11.7377f, 12.9394f, 10.4736f, 13.5597f)
                lineTo(10.804f, 14.233f)
                close()
                moveTo(14.104f, 11.0549f)
                lineTo(14.7644f, 11.4104f)
                curveTo(15.5802f, 9.8949f, 15.9015f, 8.1623f, 15.6836f, 6.4552f)
                lineTo(14.9396f, 6.5501f)
                lineTo(14.1956f, 6.6451f)
                curveTo(14.374f, 8.0419f, 14.111f, 9.4595f, 13.4436f, 10.6994f)
                lineTo(14.104f, 11.0549f)
                close()
                }
            }
            group(translationX = 11.25f, translationY = 6.75f) {
                path(fill = SolidColor(Color(0xFF555555))) {
                moveTo(-0.75f, 0.75f)
                curveTo(-0.75f, 1.1642f, -0.4142f, 1.5f, 0f, 1.5f)
                curveTo(0.4142f, 1.5f, 0.75f, 1.1642f, 0.75f, 0.75f)
                lineTo(0f, 0.75f)
                lineTo(-0.75f, 0.75f)
                close()
                moveTo(0.75f, 0f)
                curveTo(0.75f, -0.4142f, 0.4142f, -0.75f, 0f, -0.75f)
                curveTo(-0.4142f, -0.75f, -0.75f, -0.4142f, -0.75f, 0f)
                lineTo(0f, 0f)
                lineTo(0.75f, 0f)
                close()
                moveTo(0f, 0.75f)
                lineTo(0.75f, 0.75f)
                lineTo(0.75f, 0f)
                lineTo(0f, 0f)
                lineTo(-0.75f, 0f)
                lineTo(-0.75f, 0.75f)
                lineTo(0f, 0.75f)
                close()
                }
            }
            group(translationX = 12.0f, translationY = 3.75f) {
                path(fill = SolidColor(Color(0xFF555555))) {
                moveTo(0f, -0.75f)
                curveTo(-0.4142f, -0.75f, -0.75f, -0.4142f, -0.75f, 0f)
                curveTo(-0.75f, 0.4142f, -0.4142f, 0.75f, 0f, 0.75f)
                lineTo(0f, 0f)
                lineTo(0f, -0.75f)
                close()
                moveTo(4.5f, 0.75f)
                curveTo(4.9142f, 0.75f, 5.25f, 0.4142f, 5.25f, 0f)
                curveTo(5.25f, -0.4142f, 4.9142f, -0.75f, 4.5f, -0.75f)
                lineTo(4.5f, 0f)
                lineTo(4.5f, 0.75f)
                close()
                moveTo(0f, 0f)
                lineTo(0f, 0.75f)
                lineTo(4.5f, 0.75f)
                lineTo(4.5f, 0f)
                lineTo(4.5f, -0.75f)
                lineTo(0f, -0.75f)
                lineTo(0f, 0f)
                close()
                }
            }
            group(translationX = 5.64675f, translationY = 11.25f) {
                path(fill = SolidColor(Color(0xFF555555))) {
                moveTo(7.2662f, 0.5001f)
                curveTo(7.5424f, 0.1914f, 7.516f, -0.2827f, 7.2073f, -0.5589f)
                curveTo(6.8986f, -0.8351f, 6.4245f, -0.8088f, 6.1483f, -0.5001f)
                lineTo(6.7072f, 0f)
                lineTo(7.2662f, 0.5001f)
                close()
                moveTo(0.5589f, -0.5001f)
                curveTo(0.2827f, -0.8088f, -0.1914f, -0.8351f, -0.5001f, -0.5589f)
                curveTo(-0.8088f, -0.2827f, -0.8351f, 0.1914f, -0.5589f, 0.5001f)
                lineTo(0f, 0f)
                lineTo(0.5589f, -0.5001f)
                close()
                moveTo(6.7072f, 0f)
                lineTo(6.1483f, -0.5001f)
                curveTo(5.7966f, -0.107f, 5.3659f, 0.2075f, 4.8843f, 0.4229f)
                lineTo(5.1904f, 1.1075f)
                lineTo(5.4966f, 1.7922f)
                curveTo(6.1707f, 1.4908f, 6.7738f, 1.0505f, 7.2662f, 0.5001f)
                lineTo(6.7072f, 0f)
                close()
                moveTo(5.1904f, 1.1075f)
                lineTo(4.8843f, 0.4229f)
                curveTo(4.4027f, 0.6382f, 3.8811f, 0.7495f, 3.3536f, 0.7495f)
                lineTo(3.3536f, 1.4995f)
                lineTo(3.3536f, 2.2495f)
                curveTo(4.0921f, 2.2495f, 4.8224f, 2.0937f, 5.4966f, 1.7922f)
                lineTo(5.1904f, 1.1075f)
                close()
                moveTo(3.3536f, 1.4995f)
                lineTo(3.3536f, 0.7495f)
                curveTo(2.8261f, 0.7495f, 2.3045f, 0.6382f, 1.823f, 0.4229f)
                lineTo(1.5168f, 1.1075f)
                lineTo(1.2107f, 1.7922f)
                curveTo(1.8849f, 2.0937f, 2.6151f, 2.2495f, 3.3536f, 2.2495f)
                lineTo(3.3536f, 1.4995f)
                close()
                moveTo(1.5168f, 1.1075f)
                lineTo(1.823f, 0.4229f)
                curveTo(1.3414f, 0.2075f, 0.9107f, -0.107f, 0.5589f, -0.5001f)
                lineTo(0f, 0f)
                lineTo(-0.5589f, 0.5001f)
                curveTo(-0.0665f, 1.0505f, 0.5365f, 1.4908f, 1.2107f, 1.7922f)
                lineTo(1.5168f, 1.1075f)
                close()
                }
            }
            group(translationX = 14.25f, translationY = 1.5f) {
                path(fill = SolidColor(Color(0xFF555555))) {
                moveTo(0.75f, 0f)
                curveTo(0.75f, -0.4142f, 0.4142f, -0.75f, 0f, -0.75f)
                curveTo(-0.4142f, -0.75f, -0.75f, -0.4142f, -0.75f, 0f)
                lineTo(0f, 0f)
                lineTo(0.75f, 0f)
                close()
                moveTo(-0.75f, 4.5f)
                curveTo(-0.75f, 4.9142f, -0.4142f, 5.25f, 0f, 5.25f)
                curveTo(0.4142f, 5.25f, 0.75f, 4.9142f, 0.75f, 4.5f)
                lineTo(0f, 4.5f)
                lineTo(-0.75f, 4.5f)
                close()
                moveTo(0f, 0f)
                lineTo(-0.75f, 0f)
                lineTo(-0.75f, 4.5f)
                lineTo(0f, 4.5f)
                lineTo(0.75f, 4.5f)
                lineTo(0.75f, 0f)
                lineTo(0f, 0f)
                close()
                }
            }
            group(translationX = 6.75f, translationY = 6.75f) {
                path(fill = SolidColor(Color(0xFF555555))) {
                moveTo(-0.75f, 0.75f)
                curveTo(-0.75f, 1.1642f, -0.4142f, 1.5f, 0f, 1.5f)
                curveTo(0.4142f, 1.5f, 0.75f, 1.1642f, 0.75f, 0.75f)
                lineTo(0f, 0.75f)
                lineTo(-0.75f, 0.75f)
                close()
                moveTo(0.75f, 0f)
                curveTo(0.75f, -0.4142f, 0.4142f, -0.75f, 0f, -0.75f)
                curveTo(-0.4142f, -0.75f, -0.75f, -0.4142f, -0.75f, 0f)
                lineTo(0f, 0f)
                lineTo(0.75f, 0f)
                close()
                moveTo(0f, 0.75f)
                lineTo(0.75f, 0.75f)
                lineTo(0.75f, 0f)
                lineTo(0f, 0f)
                lineTo(-0.75f, 0f)
                lineTo(-0.75f, 0.75f)
                lineTo(0f, 0.75f)
                close()
                }
            }
    }.build()

    /**
     * More panels·Albums
     *
     * Original graphics of `Male Memojis.svg` provided by user 2026-12-16:
     * 64×64 rounded corners 20 gray `#F0F2F5`, internal 36×36 album graphics by
     * `path transform=matrix(1 0 0 1 17.5 17.5)` positioning, fill color `#111111`.
     *
     * The base plate and graphics retain the original color, and the caller passes `tint = Color.Unspecified`.
     */
    val attachAlbum: ImageVector = ImageVector.Builder(
        name = "attachAlbum",
        defaultWidth = 64.dp,
        defaultHeight = 64.dp,
        viewportWidth = 64f,
        viewportHeight = 64f,
    ).apply {
        // Original rectangle: 64×64, rounded corners 20, fill #F0F2F5
        path(fill = SolidColor(Color(0xFFF0F2F5))) {
            moveTo(20f, 0f)
            lineTo(44f, 0f)
            curveTo(55.0457f, 0f, 64f, 8.9543f, 64f, 20f)
            lineTo(64f, 44f)
            curveTo(64f, 55.0457f, 55.0457f, 64f, 44f, 64f)
            lineTo(20f, 64f)
            curveTo(8.9543f, 64f, 0f, 55.0457f, 0f, 44f)
            lineTo(0f, 20f)
            curveTo(0f, 8.9543f, 8.9543f, 0f, 20f, 0f)
            close()
        }
        // Original path: 36×36 album graphic, coordinates are superimposed with transform (17.5, 17.5)
        path(
            fill = SolidColor(Color(0xFF111111)),
            pathFillType = PathFillType.EvenOdd,
        ) {
            moveTo(25.5f, 17.5f)
            lineTo(37.5f, 17.5f)
            curveTo(41.9183f, 17.5f, 45.5f, 21.0817f, 45.5f, 25.5f)
            lineTo(45.5f, 37.5f)
            curveTo(45.5f, 41.9183f, 41.9183f, 45.5f, 37.5f, 45.5f)
            lineTo(25.5f, 45.5f)
            curveTo(21.0817f, 45.5f, 17.5f, 41.9183f, 17.5f, 37.5f)
            lineTo(17.5f, 25.5f)
            curveTo(17.5f, 21.0817f, 21.0817f, 17.5f, 25.5f, 17.5f)
            close()
            moveTo(25.5f, 19.5f)
            quadTo(23.0147f, 19.5f, 21.2574f, 21.2574f)
            quadTo(19.5f, 23.0147f, 19.5f, 25.5f)
            lineTo(19.5f, 37.5f)
            quadTo(19.5f, 39.9853f, 21.2574f, 41.7426f)
            quadTo(22.0007f, 42.486f, 22.8743f, 42.9149f)
            curveTo(22.9169f, 42.8416f, 22.9695f, 42.7726f, 23.0323f, 42.7098f)
            lineTo(35.155f, 30.5871f)
            curveTo(35.8826f, 29.8597f, 36.8692f, 29.4511f, 37.898f, 29.4511f)
            curveTo(38.9268f, 29.4511f, 39.9134f, 29.8597f, 40.641f, 30.5871f)
            lineTo(43.5f, 33.4461f)
            lineTo(43.5f, 25.5f)
            quadTo(43.5f, 23.0147f, 41.7426f, 21.2574f)
            quadTo(39.9853f, 19.5f, 37.5f, 19.5f)
            lineTo(25.5f, 19.5f)
            close()
            moveTo(23.2196f, 27.0993f)
            curveTo(23.2196f, 24.9566f, 24.9566f, 23.2196f, 27.0993f, 23.2196f)
            curveTo(29.242f, 23.2196f, 30.979f, 24.9566f, 30.979f, 27.0993f)
            curveTo(30.979f, 29.242f, 29.242f, 30.979f, 27.0993f, 30.979f)
            curveTo(24.9566f, 30.979f, 23.2196f, 29.242f, 23.2196f, 27.0993f)
            close()
            moveTo(27.0993f, 25.2196f)
            curveTo(26.0612f, 25.2196f, 25.2196f, 26.0612f, 25.2196f, 27.0993f)
            curveTo(25.2196f, 28.1374f, 26.0612f, 28.979f, 27.0993f, 28.979f)
            curveTo(28.1374f, 28.979f, 28.979f, 28.1374f, 28.979f, 27.0993f)
            curveTo(28.979f, 26.0612f, 28.1374f, 25.2196f, 27.0993f, 25.2196f)
            close()
            moveTo(25.5f, 43.5f)
            quadTo(25.289f, 43.5f, 25.0832f, 43.4873f)
            lineTo(36.569f, 32.0014f)
            curveTo(37.1496f, 31.6491f, 37.6276f, 31.4511f, 38.126f, 31.4511f)
            curveTo(38.6244f, 31.4511f, 39.1024f, 31.6491f, 39.4549f, 32.0014f)
            lineTo(43.5f, 36.2745f)
            lineTo(43.5f, 37.5f)
            quadTo(43.5f, 39.9853f, 41.7426f, 41.7426f)
            quadTo(39.9853f, 43.5f, 37.5f, 43.5f)
            lineTo(25.5f, 43.5f)
            close()
        }
    }.build()

    /**
     * More panels·Files
     *
     * User provides `icon/file.svg`,
     * viewBox 64×64。
     *
     * ## ⚠️ It is a **two-color** icon and cannot be used with `NIMIcons.solid`
     *
     * SVG original text has two layers:
     * ```xml
     * <rect fill="#F0F2F5"/> ← 64×64 rounded corners 20 gray background
     * <path fill="#111111"/> ← Icon body
     * ```
     *
     * `solid` will dye the entire graphic into the same color, and the gray background will disappear directly;
     * When used with `tint = Unspecified`, it will render into pure black (tested on a real machine).
     *
     * Therefore, each of the two paths writes a fixed color, and the caller passes `tint = Unspecified` to retain the original color.
     */
    val attachFile: ImageVector = ImageVector.Builder(
        name = "attachFile",
        defaultWidth = 64.dp,
        defaultHeight = 64.dp,
        viewportWidth = 64f,
        viewportHeight = 64f,
    ).apply {
        // Gray rounded bottom #F0F2F5
        path(fill = SolidColor(Color(0xFFF0F2F5))) {
            moveTo(20f, 0f)
            lineTo(44f, 0f)
            arcToRelative(20f, 20f, 0f, false, true, 20f, 20f)
            lineTo(64f, 44f)
            arcToRelative(20f, 20f, 0f, false, true, -20f, 20f)
            lineTo(20f, 64f)
            arcToRelative(20f, 20f, 0f, false, true, -20f, -20f)
            lineTo(0f, 20f)
            arcToRelative(20f, 20f, 0f, false, true, 20f, -20f)
            close()
        }
        // Icon body #111111
        path(fill = SolidColor(Color(0xFF111111))) {
            moveTo(27.442f, 18.5f)
            curveTo(29.016f, 18.5f, 30.498f, 19.241f, 31.442f, 20.5f)
            lineTo(32.278f, 21.614f)
            curveTo(32.721f, 22.204f, 33.4f, 22.567f, 34.131f, 22.61f)
            lineTo(34.278f, 22.614f)
            lineTo(39.399f, 22.614f)
            curveTo(43.265f, 22.614f, 46.399f, 25.748f, 46.399f, 29.614f)
            lineTo(46.399f, 37.831f)
            curveTo(46.399f, 41.697f, 43.265f, 44.831f, 39.399f, 44.831f)
            lineTo(24.6f, 44.831f)
            curveTo(20.734f, 44.831f, 17.6f, 41.697f, 17.6f, 37.831f)
            lineTo(17.6f, 25.5f)
            curveTo(17.6f, 21.634f, 20.734f, 18.5f, 24.6f, 18.5f)
            lineTo(27.442f, 18.5f)
            close()
            moveTo(19.6f, 30.814f)
            lineTo(19.6f, 37.831f)
            curveTo(19.6f, 40.592f, 21.838f, 42.831f, 24.6f, 42.831f)
            lineTo(39.399f, 42.831f)
            curveTo(42.161f, 42.831f, 44.399f, 40.593f, 44.399f, 37.831f)
            lineTo(44.399f, 30.814f)
            lineTo(19.6f, 30.814f)
            close()
            moveTo(24.6f, 20.5f)
            curveTo(21.838f, 20.5f, 19.6f, 22.739f, 19.6f, 25.5f)
            lineTo(19.6f, 28.814f)
            lineTo(44.335f, 28.814f)
            curveTo(43.952f, 26.433f, 41.889f, 24.614f, 39.399f, 24.614f)
            lineTo(34.278f, 24.614f)
            curveTo(32.862f, 24.614f, 31.527f, 23.948f, 30.678f, 22.814f)
            lineTo(29.843f, 21.7f)
            curveTo(29.276f, 20.945f, 28.387f, 20.5f, 27.442f, 20.5f)
            lineTo(24.6f, 20.5f)
            close()
        }
    }.build()

    /**
     * More panels·Video calls
     *
     * User provides `icon/video call.svg`,
     * viewBox 64×64。
     *
     * ## ⚠️ It is a **two-color** icon and cannot be used with `NIMIcons.solid`
     *
     * SVG original text has two layers:
     * ```xml
     * <rect fill="#F0F2F5"/> ← 64×64 rounded corners 20 gray background
     * <path fill="#111111"/> ← Icon body
     * ```
     *
     * `solid` will dye the entire graphic into the same color, and the gray background will disappear directly;
     * When used with `tint = Unspecified`, it will render into pure black (tested on a real machine).
     *
     * Therefore, each of the two paths writes a fixed color, and the caller passes `tint = Unspecified` to retain the original color.
     */
    val attachVideoCall: ImageVector = ImageVector.Builder(
        name = "attachVideoCall",
        defaultWidth = 64.dp,
        defaultHeight = 64.dp,
        viewportWidth = 64f,
        viewportHeight = 64f,
    ).apply {
        // Gray rounded bottom #F0F2F5
        path(fill = SolidColor(Color(0xFFF0F2F5))) {
            moveTo(20f, 0f)
            lineTo(44f, 0f)
            arcToRelative(20f, 20f, 0f, false, true, 20f, 20f)
            lineTo(64f, 44f)
            arcToRelative(20f, 20f, 0f, false, true, -20f, 20f)
            lineTo(20f, 64f)
            arcToRelative(20f, 20f, 0f, false, true, -20f, -20f)
            lineTo(0f, 20f)
            arcToRelative(20f, 20f, 0f, false, true, 20f, -20f)
            close()
        }
        // Icon body #111111
        path(fill = SolidColor(Color(0xFF111111))) {
            moveTo(32f, 20.5f)
            curveTo(36.418f, 20.5f, 40f, 24.082f, 40f, 28.5f)
            lineTo(40f, 35.5f)
            curveTo(40f, 39.918f, 36.418f, 43.5f, 32f, 43.5f)
            lineTo(24f, 43.5f)
            lineTo(23.588f, 43.489f)
            curveTo(19.361f, 43.275f, 16f, 39.78f, 16f, 35.5f)
            lineTo(16f, 28.5f)
            curveTo(16f, 24.082f, 19.582f, 20.5f, 24f, 20.5f)
            lineTo(32f, 20.5f)
            close()
            moveTo(24f, 22.5f)
            curveTo(20.686f, 22.5f, 18f, 25.186f, 18f, 28.5f)
            lineTo(18f, 35.5f)
            curveTo(18f, 38.814f, 20.686f, 41.5f, 24f, 41.5f)
            lineTo(32f, 41.5f)
            curveTo(35.314f, 41.5f, 38f, 38.814f, 38f, 35.5f)
            lineTo(38f, 28.5f)
            curveTo(38f, 25.186f, 35.314f, 22.5f, 32f, 22.5f)
            lineTo(24f, 22.5f)
            close()
            moveTo(45.15f, 24.405f)
            curveTo(47.15f, 23.251f, 49.65f, 24.694f, 49.65f, 27.003f)
            lineTo(49.65f, 36.992f)
            curveTo(49.65f, 39.302f, 47.15f, 40.745f, 45.15f, 39.59f)
            lineTo(40.131f, 36.691f)
            curveTo(40.213f, 36.232f, 40.258f, 35.758f, 40.258f, 35.275f)
            lineTo(40.258f, 34.455f)
            lineTo(46.15f, 37.858f)
            curveTo(46.817f, 38.243f, 47.65f, 37.762f, 47.65f, 36.992f)
            lineTo(47.65f, 27.003f)
            curveTo(47.65f, 26.234f, 46.817f, 25.752f, 46.15f, 26.137f)
            lineTo(40.258f, 29.539f)
            lineTo(40.258f, 28.72f)
            curveTo(40.258f, 28.236f, 40.213f, 27.762f, 40.131f, 27.303f)
            lineTo(45.15f, 24.405f)
            close()
        }
    }.build()
    // ----Input field and read status (2026-12-07 SVG provided by user extracted one by one)----

    /**
     * Emoticon button: smiley face (outer ring + eyes + smile arc), source `icon/emoji.svg`.
     *
     * viewBox 32, pure fill path.Color is determined by `Icon(tint=...)` (primary color #111111 is not retained).
     */
    val emoji: ImageVector = NIMIcons.solid("emoji", viewport = 32f) {
        moveTo(16f, 6f)
        curveTo(21.5229f, 6f, 26.0007f, 10.4772f, 26.001f, 16f)
        curveTo(26.001f, 21.523f, 21.523f, 26.001f, 16f, 26.001f)
        curveTo(10.4772f, 26.0007f, 6f, 21.5229f, 6f, 16f)
        curveTo(6.00024f, 10.4773f, 10.4774f, 6.0003f, 16f, 6f)
        close()
        moveTo(16f, 7.5f)
        curveTo(11.3058f, 7.5003f, 7.50024f, 11.3058f, 7.5f, 16f)
        curveTo(7.5f, 20.6944f, 11.3056f, 24.5007f, 16f, 24.501f)
        curveTo(20.6946f, 24.501f, 24.501f, 20.6946f, 24.501f, 16f)
        curveTo(24.5007f, 11.3056f, 20.6945f, 7.5f, 16f, 7.5f)
        close()
        // smile arc
        moveTo(19.5781f, 18.2754f)
        curveTo(19.8543f, 17.9668f, 20.328f, 17.9408f, 20.6367f, 18.2168f)
        curveTo(20.9454f, 18.493f, 20.9715f, 18.9667f, 20.6953f, 19.2754f)
        curveTo(20.1044f, 19.9358f, 19.3812f, 20.4645f, 18.5723f, 20.8262f)
        curveTo(17.7634f, 21.1878f, 16.8871f, 21.3749f, 16.001f, 21.375f)
        curveTo(15.1148f, 21.375f, 14.2377f, 21.1879f, 13.4287f, 20.8262f)
        curveTo(12.6198f, 20.4645f, 11.8965f, 19.9357f, 11.3057f, 19.2754f)
        curveTo(11.0297f, 18.9667f, 11.0557f, 18.493f, 11.3643f, 18.2168f)
        curveTo(11.6729f, 17.9407f, 12.1466f, 17.967f, 12.4229f, 18.2754f)
        curveTo(12.873f, 18.7786f, 13.4247f, 19.1814f, 14.041f, 19.457f)
        curveTo(14.6574f, 19.7326f, 15.3258f, 19.875f, 16.001f, 19.875f)
        curveTo(16.676f, 19.8749f, 17.3437f, 19.7326f, 17.96f, 19.457f)
        curveTo(18.5764f, 19.1814f, 19.1279f, 18.7786f, 19.5781f, 18.2754f)
        close()
        // left eye
        moveTo(13.2256f, 12.4756f)
        curveTo(13.6398f, 12.4756f, 13.9756f, 12.8114f, 13.9756f, 13.2256f)
        lineTo(13.9756f, 14.1514f)
        curveTo(13.9753f, 14.5653f, 13.6396f, 14.9014f, 13.2256f, 14.9014f)
        curveTo(12.8116f, 14.9013f, 12.4759f, 14.5653f, 12.4756f, 14.1514f)
        lineTo(12.4756f, 13.2256f)
        curveTo(12.4756f, 12.8114f, 12.8114f, 12.4756f, 13.2256f, 12.4756f)
        close()
        // right eye
        moveTo(18.7754f, 12.4756f)
        curveTo(19.1896f, 12.4756f, 19.5254f, 12.8114f, 19.5254f, 13.2256f)
        lineTo(19.5254f, 14.1514f)
        curveTo(19.5251f, 14.5653f, 19.1894f, 14.9013f, 18.7754f, 14.9014f)
        curveTo(18.3614f, 14.9014f, 18.0257f, 14.5653f, 18.0254f, 14.1514f)
        lineTo(18.0254f, 13.2256f)
        curveTo(18.0254f, 12.8114f, 18.3612f, 12.4756f, 18.7754f, 12.4756f)
        close()
    }

    /**
     * Message read: single tick, source `Frame 422.svg` (viewBox 16) provided by user 2026-12-23.
     *
     * Original SVG path: `M12.5 5 L6.625 11 L3.5 7.81818`, `stroke-width=1.5`,
     * `stroke-linecap=round`, `stroke-linejoin=round`, stroke color `#269244`.
     *
     * ## Why stroke instead of fill
     *
     * Original SVG only has stroke (no fill).Use 16 viewport strokes, `1.5` line weight, rounded corners,
     * Colored by component layer `Icon(tint = read green)` (the icon itself still uses `Color.Black` placeholder).
     *
     * The replacement is the double-hook `read.svg` of the 2026-12-07 version; the old double-hook graphic has been deleted.
     */
    val messageRead: ImageVector = ImageVector.Builder(
        name = "messageRead",
        defaultWidth = 16.dp,
        defaultHeight = 16.dp,
        viewportWidth = 16f,
        viewportHeight = 16f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(12.5f, 5f)
            lineTo(6.625f, 11f)
            lineTo(3.5f, 7.81818f)
        }
    }.build()

    /**
     * Voice playback (triangle)
     *
     * `audio_message_play.svg` provided by user 2026-12-07, viewBox 32×32.
     * The original SVG is `fill="white"`, here it is uniformly injected with `Color.Black` + `Icon(tint=)`.
     * Consistent with other icons: the graphic itself has no color, determined by the skin.
     *
     * Change to [audioPause] during playback, **no need** "triangle to square"——
     * The user provides a paired design (play/pause), so use it accordingly.
     */
    val audioPlay: ImageVector = ImageVector.Builder(
        name = "audioPlay",
        defaultWidth = 32.dp,
        defaultHeight = 32.dp,
        viewportWidth = 32f,
        viewportHeight = 32f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
        moveTo(9.797f, 6.25f)
        curveTo(10.287f, 6.252f, 10.768f, 6.379f, 11.192f, 6.619f)
        lineTo(23.613f, 13.658f)
        curveTo(24.035f, 13.896f, 24.384f, 14.237f, 24.628f, 14.648f)
        curveTo(24.871f, 15.058f, 25f, 15.524f, 25f, 15.997f)
        curveTo(25f, 16.471f, 24.873f, 16.937f, 24.63f, 17.348f)
        curveTo(24.387f, 17.759f, 24.037f, 18.101f, 23.615f, 18.34f)
        lineTo(11.192f, 25.381f)
        curveTo(10.768f, 25.621f, 10.287f, 25.748f, 9.797f, 25.75f)
        curveTo(9.307f, 25.752f, 8.824f, 25.627f, 8.399f, 25.39f)
        curveTo(7.974f, 25.152f, 7.621f, 24.81f, 7.375f, 24.398f)
        curveTo(7.13f, 23.985f, 7f, 23.517f, 7f, 23.04f)
        lineTo(7f, 8.958f)
        curveTo(7f, 8.482f, 7.13f, 8.014f, 7.375f, 7.602f)
        curveTo(7.621f, 7.19f, 7.974f, 6.848f, 8.399f, 6.61f)
        curveTo(8.824f, 6.373f, 9.307f, 6.248f, 9.797f, 6.25f)
        close()
        }
    }.build()

    /**
     * Voice pause (double vertical bars)
     *
     * `audio_message_pause.svg` provided by user 2026-12-07, paired with [audioPlay].
     */
    val audioPause: ImageVector = ImageVector.Builder(
        name = "audioPause",
        defaultWidth = 32.dp,
        defaultHeight = 32.dp,
        viewportWidth = 32f,
        viewportHeight = 32f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
        moveTo(11.2f, 6.5f)
        curveTo(12.305f, 6.5f, 13.2f, 7.396f, 13.2f, 8.5f)
        lineTo(13.2f, 23.501f)
        curveTo(13.2f, 24.605f, 12.305f, 25.501f, 11.2f, 25.501f)
        curveTo(10.096f, 25.501f, 9.2f, 24.605f, 9.2f, 23.501f)
        lineTo(9.2f, 8.5f)
        curveTo(9.2f, 7.395f, 10.096f, 6.5f, 11.2f, 6.5f)
        close()
        moveTo(20.727f, 6.5f)
        curveTo(21.832f, 6.5f, 22.727f, 7.396f, 22.727f, 8.5f)
        lineTo(22.727f, 23.501f)
        curveTo(22.727f, 24.605f, 21.832f, 25.501f, 20.727f, 25.501f)
        curveTo(19.623f, 25.501f, 18.728f, 24.605f, 18.727f, 23.501f)
        lineTo(18.727f, 8.5f)
        curveTo(18.727f, 7.396f, 19.623f, 6.5f, 20.727f, 6.5f)
        close()
        }
    }.build()

    /**
     * The "Cancel Recording" button on the left side during recording (white circle + trash can)
     *
     * `message_record_delete.svg` provided by user 2026-12-07, viewBox 32×32.
     *
     * ## ⚠️ The two layers of color are **hard-wired**, no tint
     *
     * The original SVG text is two elements:
     * ```
     * <rect rx=16 fill="white"/> ← white round bottom
     * <path fill="#555555"/> ← Trash can (on circle)
     * ```
     *
     * This is a **color icon** (white background + dark gray graphic), not a monochrome vector.
     * If you dye the entire image with a tint like other icons:
     * - Dyeing white → Both the circle and the trash can turn white, and the trash can disappears (this is the actual measurement)
     * - Dye darker → become dark circles without white background
     *
     * So here the two paths each use a fixed color:
     * - Circle: `Color.White`
     * - Trash can: `#555555`
     *
     * Pass `tint = Color.Unspecified` at the calling point to retain the original color
     * (The tint of `Icon` will cover all path colors).
     */
    val recordDelete: ImageVector = ImageVector.Builder(
        name = "recordDelete",
        defaultWidth = 32.dp,
        defaultHeight = 32.dp,
        viewportWidth = 32f,
        viewportHeight = 32f,
    ).apply {
        // white round bottom
        path(fill = SolidColor(Color.White)) {
            moveTo(16f, 0f)
            lineTo(16f, 0f)
            arcToRelative(16f, 16f, 0f, false, true, 16f, 16f)
            lineTo(32f, 16f)
            arcToRelative(16f, 16f, 0f, false, true, -16f, 16f)
            lineTo(16f, 32f)
            arcToRelative(16f, 16f, 0f, false, true, -16f, -16f)
            lineTo(0f, 16f)
            arcToRelative(16f, 16f, 0f, false, true, 16f, -16f)
            close()
        }
        // Trash can body #555555
        path(fill = SolidColor(Color(0xFF555555))) {
            moveTo(17.588f, 7f)
            curveTo(18.209f, 7f, 18.804f, 7.247f, 19.243f, 7.686f)
            curveTo(19.682f, 8.125f, 19.929f, 8.72f, 19.929f, 9.341f)
            lineTo(19.929f, 10.183f)
            lineTo(24.75f, 10.183f)
            curveTo(25.164f, 10.183f, 25.5f, 10.519f, 25.5f, 10.933f)
            curveTo(25.5f, 11.347f, 25.164f, 11.682f, 24.75f, 11.683f)
            lineTo(23.852f, 11.683f)
            curveTo(23.822f, 12.044f, 23.782f, 12.523f, 23.736f, 13.06f)
            curveTo(23.636f, 14.236f, 23.503f, 15.703f, 23.373f, 16.851f)
            curveTo(23.124f, 19.044f, 23.073f, 20.866f, 22.557f, 22.794f)
            curveTo(22.229f, 24.015f, 21.347f, 24.694f, 20.47f, 25.051f)
            curveTo(19.61f, 25.401f, 18.697f, 25.471f, 18.12f, 25.471f)
            lineTo(13.878f, 25.471f)
            curveTo(13.3f, 25.471f, 12.427f, 25.401f, 11.607f, 25.044f)
            curveTo(10.763f, 24.676f, 9.955f, 23.989f, 9.635f, 22.794f)
            curveTo(9.122f, 20.881f, 8.884f, 19.129f, 8.625f, 16.851f)
            curveTo(8.495f, 15.703f, 8.361f, 14.236f, 8.261f, 13.06f)
            curveTo(8.215f, 12.523f, 8.175f, 12.044f, 8.146f, 11.683f)
            lineTo(7.25f, 11.683f)
            curveTo(6.836f, 11.683f, 6.5f, 11.347f, 6.5f, 10.933f)
            curveTo(6.5f, 10.518f, 6.836f, 10.183f, 7.25f, 10.183f)
            lineTo(12.066f, 10.183f)
            lineTo(12.066f, 9.341f)
            curveTo(12.066f, 8.72f, 12.313f, 8.125f, 12.752f, 7.686f)
            curveTo(13.191f, 7.247f, 13.787f, 7f, 14.407f, 7f)
            lineTo(17.588f, 7f)
            close()
            moveTo(9.756f, 12.934f)
            curveTo(9.856f, 14.106f, 9.988f, 15.556f, 10.115f, 16.682f)
            curveTo(10.373f, 18.948f, 10.602f, 20.606f, 11.084f, 22.405f)
            curveTo(11.261f, 23.065f, 11.682f, 23.44f, 12.207f, 23.669f)
            curveTo(12.757f, 23.908f, 13.396f, 23.971f, 13.878f, 23.971f)
            lineTo(18.12f, 23.971f)
            curveTo(18.604f, 23.971f, 19.298f, 23.908f, 19.904f, 23.661f)
            curveTo(20.494f, 23.421f, 20.938f, 23.039f, 21.107f, 22.405f)
            curveTo(21.585f, 20.621f, 21.615f, 19.034f, 21.882f, 16.682f)
            curveTo(22.01f, 15.556f, 22.142f, 14.106f, 22.242f, 12.934f)
            curveTo(22.283f, 12.456f, 22.318f, 12.025f, 22.346f, 11.683f)
            lineTo(9.652f, 11.683f)
            curveTo(9.68f, 12.025f, 9.715f, 12.456f, 9.756f, 12.934f)
            close()
            moveTo(13.534f, 13.369f)
            curveTo(13.941f, 13.292f, 14.306f, 13.562f, 14.35f, 13.974f)
            lineTo(15.025f, 20.289f)
            curveTo(15.069f, 20.701f, 14.775f, 21.098f, 14.368f, 21.176f)
            curveTo(13.961f, 21.253f, 13.596f, 20.982f, 13.552f, 20.57f)
            lineTo(12.877f, 14.255f)
            curveTo(12.833f, 13.843f, 13.127f, 13.447f, 13.534f, 13.369f)
            close()
            moveTo(17.528f, 13.974f)
            curveTo(17.572f, 13.562f, 17.938f, 13.291f, 18.345f, 13.369f)
            curveTo(18.751f, 13.447f, 19.045f, 13.843f, 19.001f, 14.255f)
            lineTo(18.326f, 20.57f)
            curveTo(18.282f, 20.982f, 17.917f, 21.253f, 17.51f, 21.176f)
            curveTo(17.103f, 21.098f, 16.809f, 20.701f, 16.854f, 20.289f)
            lineTo(17.528f, 13.974f)
            close()
            moveTo(14.407f, 8.5f)
            curveTo(14.184f, 8.5f, 13.97f, 8.588f, 13.812f, 8.746f)
            curveTo(13.655f, 8.904f, 13.566f, 9.118f, 13.566f, 9.341f)
            lineTo(13.566f, 10.183f)
            lineTo(18.429f, 10.183f)
            lineTo(18.429f, 9.341f)
            curveTo(18.429f, 9.118f, 18.34f, 8.904f, 18.183f, 8.746f)
            curveTo(18.025f, 8.589f, 17.811f, 8.5f, 17.588f, 8.5f)
            lineTo(14.407f, 8.5f)
            close()
        }
    }.build()


    // ══════════════════════════════════════════════════════════════
    // Long press menu action icon (SVG provided by user 2026-12-08, 32×32 canvas)
    // Generator: tools/svg2vector_user_icons.py, do not modify it by hand
    //
    // Icons are **without color**, uniformly colored by Icon(tint=) (#111111).
    // This is also the implementation method of "changing the color of the old project icon to the same": instead of changing the color value in the path,
    // But all go tint.
    // ══════════════════════════════════════════════════════════════
    /** Menu "Copy" icon.User provided: `Nav (2).svg`, 32×32 canvas */
    val actionCopy: ImageVector = NIMIcons.solidExtended(
        name = "actionCopy",
        viewportWidth = 32.0f,
        viewportHeight = 32.0f,
        evenOdd = true,
    ) {
        moveTo(7.975f, 10f)
        curveTo(7.975f, 8.914f, 8.914f, 7.975f, 10f, 7.975f)
        lineTo(17.012f, 7.975f)
        curveTo(17.576f, 7.975f, 18.027f, 8.174f, 18.329f, 8.42f)
        curveTo(18.481f, 8.544f, 18.588f, 8.674f, 18.653f, 8.785f)
        curveTo(18.685f, 8.84f, 18.704f, 8.887f, 18.715f, 8.921f)
        curveTo(18.721f, 8.939f, 18.723f, 8.952f, 18.725f, 8.961f)
        curveTo(18.725f, 8.966f, 18.726f, 8.969f, 18.726f, 8.972f)
        lineTo(18.726f, 8.975f)
        curveTo(18.726f, 9.389f, 19.062f, 9.725f, 19.477f, 9.725f)
        curveTo(19.891f, 9.725f, 20.227f, 9.389f, 20.227f, 8.975f)
        curveTo(20.227f, 8.316f, 19.803f, 7.686f, 19.277f, 7.257f)
        curveTo(18.719f, 6.803f, 17.937f, 6.475f, 17.012f, 6.475f)
        lineTo(10f, 6.475f)
        curveTo(8.086f, 6.475f, 6.475f, 8.086f, 6.475f, 10f)
        lineTo(6.475f, 17.025f)
        curveTo(6.475f, 17.99f, 6.832f, 18.774f, 7.302f, 19.32f)
        curveTo(7.739f, 19.829f, 8.366f, 20.226f, 8.975f, 20.226f)
        curveTo(9.39f, 20.226f, 9.725f, 19.89f, 9.725f, 19.476f)
        curveTo(9.725f, 19.063f, 9.391f, 18.727f, 8.978f, 18.726f)
        curveTo(8.978f, 18.726f, 8.92f, 18.719f, 8.812f, 18.658f)
        curveTo(8.7f, 18.594f, 8.567f, 18.49f, 8.439f, 18.342f)
        curveTo(8.187f, 18.049f, 7.975f, 17.607f, 7.975f, 17.025f)
        lineTo(7.975f, 10f)
        close()
        moveTo(15.25f, 11.726f)
        curveTo(13.336f, 11.726f, 11.726f, 13.336f, 11.726f, 15.25f)
        lineTo(11.726f, 22f)
        curveTo(11.726f, 23.931f, 13.353f, 25.477f, 15.25f, 25.477f)
        lineTo(22f, 25.477f)
        curveTo(23.914f, 25.477f, 25.477f, 23.914f, 25.477f, 22f)
        lineTo(25.477f, 15.25f)
        curveTo(25.477f, 13.353f, 23.931f, 11.726f, 22f, 11.726f)
        lineTo(15.25f, 11.726f)
        close()
        moveTo(13.226f, 15.25f)
        curveTo(13.226f, 14.164f, 14.164f, 13.226f, 15.25f, 13.226f)
        lineTo(22f, 13.226f)
        curveTo(23.069f, 13.226f, 23.977f, 14.148f, 23.977f, 15.25f)
        lineTo(23.977f, 22f)
        curveTo(23.977f, 23.086f, 23.086f, 23.977f, 22f, 23.977f)
        lineTo(15.25f, 23.977f)
        curveTo(14.148f, 23.977f, 13.226f, 23.07f, 13.226f, 22f)
        lineTo(13.226f, 15.25f)
        close()
    }

    /** Menu "Reply" icon.User provided: `reply.svg`, 32×32 canvas */
    val actionReply: ImageVector = NIMIcons.solidExtended(
        name = "actionReply",
        viewportWidth = 32.0f,
        viewportHeight = 32.0f,
        evenOdd = false,
    ) {
        moveTo(10.332f, 8.066f)
        curveTo(12.202f, 6.73f, 14.483f, 6.098f, 16.774f, 6.28f)
        curveTo(19.065f, 6.463f, 21.217f, 7.448f, 22.852f, 9.063f)
        curveTo(24.487f, 10.678f, 25.498f, 12.819f, 25.709f, 15.107f)
        curveTo(25.919f, 17.395f, 25.315f, 19.684f, 24.002f, 21.57f)
        curveTo(22.689f, 23.456f, 20.753f, 24.817f, 18.534f, 25.415f)
        curveTo(16.325f, 26.009f, 13.978f, 25.808f, 11.903f, 24.847f)
        curveTo(11.735f, 24.787f, 11.553f, 24.772f, 11.377f, 24.802f)
        lineTo(8.341f, 25.689f)
        curveTo(8.335f, 25.691f, 8.329f, 25.693f, 8.323f, 25.695f)
        curveTo(8.052f, 25.767f, 7.766f, 25.768f, 7.494f, 25.699f)
        curveTo(7.221f, 25.63f, 6.971f, 25.492f, 6.767f, 25.299f)
        curveTo(6.562f, 25.106f, 6.411f, 24.864f, 6.326f, 24.596f)
        curveTo(6.242f, 24.328f, 6.227f, 24.043f, 6.284f, 23.767f)
        curveTo(6.289f, 23.74f, 6.296f, 23.714f, 6.305f, 23.687f)
        lineTo(7.251f, 20.765f)
        curveTo(7.286f, 20.578f, 7.27f, 20.384f, 7.203f, 20.205f)
        curveTo(6.217f, 18.142f, 5.987f, 15.797f, 6.555f, 13.581f)
        curveTo(7.125f, 11.355f, 8.463f, 9.402f, 10.332f, 8.066f)
        close()
        moveTo(16.655f, 7.776f)
        curveTo(14.717f, 7.621f, 12.786f, 8.157f, 11.204f, 9.287f)
        curveTo(9.622f, 10.417f, 8.49f, 12.069f, 8.008f, 13.953f)
        curveTo(7.525f, 15.837f, 7.724f, 17.83f, 8.568f, 19.582f)
        curveTo(8.576f, 19.598f, 8.583f, 19.614f, 8.59f, 19.631f)
        curveTo(8.777f, 20.104f, 8.819f, 20.622f, 8.709f, 21.119f)
        curveTo(8.704f, 21.141f, 8.698f, 21.165f, 8.691f, 21.188f)
        lineTo(7.75f, 24.093f)
        curveTo(7.749f, 24.111f, 7.752f, 24.128f, 7.757f, 24.145f)
        curveTo(7.765f, 24.169f, 7.778f, 24.191f, 7.797f, 24.209f)
        curveTo(7.816f, 24.226f, 7.838f, 24.239f, 7.863f, 24.245f)
        curveTo(7.886f, 24.251f, 7.91f, 24.251f, 7.933f, 24.246f)
        lineTo(10.992f, 23.352f)
        curveTo(11.013f, 23.345f, 11.035f, 23.34f, 11.057f, 23.336f)
        curveTo(11.526f, 23.243f, 12.011f, 23.283f, 12.458f, 23.453f)
        curveTo(12.475f, 23.46f, 12.492f, 23.467f, 12.509f, 23.475f)
        curveTo(14.271f, 24.297f, 16.266f, 24.471f, 18.144f, 23.966f)
        curveTo(20.021f, 23.461f, 21.66f, 22.309f, 22.771f, 20.713f)
        curveTo(23.882f, 19.117f, 24.393f, 17.18f, 24.215f, 15.244f)
        curveTo(24.037f, 13.308f, 23.181f, 11.497f, 21.798f, 10.131f)
        curveTo(20.415f, 8.764f, 18.593f, 7.93f, 16.655f, 7.776f)
        close()
        moveTo(12f, 15f)
        curveTo(11.448f, 15f, 11f, 15.448f, 11f, 16f)
        curveTo(11f, 16.552f, 11.448f, 17f, 12f, 17f)
        lineTo(12f, 16f)
        lineTo(12f, 15f)
        close()
        moveTo(12.01f, 17f)
        curveTo(12.562f, 17f, 13.01f, 16.552f, 13.01f, 16f)
        curveTo(13.01f, 15.448f, 12.562f, 15f, 12.01f, 15f)
        lineTo(12.01f, 16f)
        lineTo(12.01f, 17f)
        close()
        moveTo(12f, 16f)
        lineTo(12f, 17f)
        lineTo(12.01f, 17f)
        lineTo(12.01f, 16f)
        lineTo(12.01f, 15f)
        lineTo(12f, 15f)
        lineTo(12f, 16f)
        close()
        moveTo(16f, 15f)
        curveTo(15.448f, 15f, 15f, 15.448f, 15f, 16f)
        curveTo(15f, 16.552f, 15.448f, 17f, 16f, 17f)
        lineTo(16f, 16f)
        lineTo(16f, 15f)
        close()
        moveTo(16.01f, 17f)
        curveTo(16.562f, 17f, 17.01f, 16.552f, 17.01f, 16f)
        curveTo(17.01f, 15.448f, 16.562f, 15f, 16.01f, 15f)
        lineTo(16.01f, 16f)
        lineTo(16.01f, 17f)
        close()
        moveTo(16f, 16f)
        lineTo(16f, 17f)
        lineTo(16.01f, 17f)
        lineTo(16.01f, 16f)
        lineTo(16.01f, 15f)
        lineTo(16f, 15f)
        lineTo(16f, 16f)
        close()
        moveTo(20f, 15f)
        curveTo(19.448f, 15f, 19f, 15.448f, 19f, 16f)
        curveTo(19f, 16.552f, 19.448f, 17f, 20f, 17f)
        lineTo(20f, 16f)
        lineTo(20f, 15f)
        close()
        moveTo(20.01f, 17f)
        curveTo(20.562f, 17f, 21.01f, 16.552f, 21.01f, 16f)
        curveTo(21.01f, 15.448f, 20.562f, 15f, 20.01f, 15f)
        lineTo(20.01f, 16f)
        lineTo(20.01f, 17f)
        close()
        moveTo(20f, 16f)
        lineTo(20f, 17f)
        lineTo(20.01f, 17f)
        lineTo(20.01f, 16f)
        lineTo(20.01f, 15f)
        lineTo(20f, 15f)
        lineTo(20f, 16f)
        close()
    }

    /** Menu "Forward" icon.User provided: `forward.svg`, 32×32 canvas */
    val actionForward: ImageVector = NIMIcons.solidExtended(
        name = "actionForward",
        viewportWidth = 32.0f,
        viewportHeight = 32.0f,
        evenOdd = false,
    ) {
        moveTo(15.202f, 8.252f)
        curveTo(15.202f, 7.168f, 16.485f, 6.6f, 17.289f, 7.323f)
        lineTo(24.868f, 14.149f)
        curveTo(25.393f, 14.622f, 25.422f, 15.436f, 24.932f, 15.945f)
        lineTo(17.353f, 23.821f)
        curveTo(16.573f, 24.632f, 15.202f, 24.08f, 15.202f, 22.954f)
        lineTo(15.202f, 19.373f)
        curveTo(13.029f, 19.633f, 10.254f, 21.075f, 8.387f, 25.21f)
        curveTo(8.333f, 25.33f, 8.253f, 25.473f, 8.131f, 25.598f)
        curveTo(8.003f, 25.727f, 7.795f, 25.867f, 7.512f, 25.878f)
        curveTo(7.234f, 25.889f, 7.021f, 25.769f, 6.891f, 25.662f)
        curveTo(6.763f, 25.557f, 6.673f, 25.433f, 6.611f, 25.33f)
        curveTo(6.378f, 24.945f, 6.221f, 24.335f, 6.125f, 23.686f)
        curveTo(5.925f, 22.338f, 5.925f, 20.38f, 6.43f, 18.514f)
        curveTo(7.695f, 13.839f, 11.993f, 11.937f, 15.202f, 11.684f)
        lineTo(15.202f, 8.252f)
        close()
        moveTo(16.702f, 8.814f)
        lineTo(16.702f, 11.906f)
        curveTo(16.702f, 12.608f, 16.14f, 13.131f, 15.496f, 13.168f)
        curveTo(12.636f, 13.332f, 8.939f, 14.983f, 7.878f, 18.906f)
        curveTo(7.439f, 20.524f, 7.434f, 22.25f, 7.603f, 23.426f)
        curveTo(9.768f, 19.504f, 12.843f, 18.031f, 15.399f, 17.848f)
        curveTo(16.144f, 17.794f, 16.702f, 18.403f, 16.702f, 19.078f)
        lineTo(16.702f, 22.334f)
        lineTo(23.672f, 15.091f)
        lineTo(16.702f, 8.814f)
        close()
        moveTo(7.015f, 24.603f)
        curveTo(7.014f, 24.605f, 7.014f, 24.606f, 7.014f, 24.606f)
        lineTo(7.015f, 24.603f)
        close()
        moveTo(7.897f, 24.558f)
        lineTo(7.897f, 24.558f)
        lineTo(7.899f, 24.559f)
        curveTo(7.899f, 24.559f, 7.898f, 24.559f, 7.897f, 24.558f)
        close()
    }

    /** Menu "Delete" icon.User provided: `delete.svg`, 32×32 canvas */
    val actionDelete: ImageVector = NIMIcons.solidExtended(
        name = "actionDelete",
        viewportWidth = 32.0f,
        viewportHeight = 32.0f,
        evenOdd = true,
    ) {
        moveTo(12.067f, 10.182f)
        lineTo(12.067f, 9.341f)
        curveTo(12.067f, 8.72f, 12.313f, 8.125f, 12.752f, 7.686f)
        curveTo(13.191f, 7.247f, 13.787f, 7f, 14.407f, 7f)
        lineTo(17.588f, 7f)
        curveTo(18.209f, 7f, 18.805f, 7.247f, 19.244f, 7.686f)
        curveTo(19.683f, 8.125f, 19.929f, 8.72f, 19.929f, 9.341f)
        lineTo(19.929f, 10.182f)
        lineTo(24.749f, 10.182f)
        curveTo(25.164f, 10.182f, 25.499f, 10.518f, 25.499f, 10.932f)
        curveTo(25.499f, 11.346f, 25.164f, 11.682f, 24.749f, 11.682f)
        lineTo(23.851f, 11.682f)
        curveTo(23.822f, 12.043f, 23.782f, 12.522f, 23.736f, 13.06f)
        curveTo(23.636f, 14.236f, 23.503f, 15.703f, 23.372f, 16.85f)
        curveTo(23.123f, 19.044f, 23.073f, 20.865f, 22.556f, 22.793f)
        curveTo(22.229f, 24.015f, 21.347f, 24.694f, 20.47f, 25.05f)
        curveTo(19.61f, 25.4f, 18.697f, 25.47f, 18.12f, 25.47f)
        lineTo(13.877f, 25.47f)
        curveTo(13.299f, 25.47f, 12.427f, 25.4f, 11.607f, 25.043f)
        curveTo(10.763f, 24.675f, 9.955f, 23.989f, 9.635f, 22.793f)
        curveTo(9.122f, 20.88f, 8.883f, 19.129f, 8.624f, 16.85f)
        curveTo(8.494f, 15.703f, 8.361f, 14.236f, 8.26f, 13.06f)
        curveTo(8.214f, 12.522f, 8.175f, 12.043f, 8.146f, 11.682f)
        lineTo(7.25f, 11.682f)
        curveTo(6.835f, 11.682f, 6.499f, 11.346f, 6.499f, 10.932f)
        curveTo(6.499f, 10.518f, 6.835f, 10.182f, 7.25f, 10.182f)
        lineTo(12.067f, 10.182f)
        close()
        moveTo(13.813f, 8.746f)
        curveTo(13.971f, 8.589f, 14.184f, 8.5f, 14.407f, 8.5f)
        lineTo(17.588f, 8.5f)
        curveTo(17.811f, 8.5f, 18.025f, 8.589f, 18.183f, 8.746f)
        curveTo(18.341f, 8.904f, 18.429f, 9.118f, 18.429f, 9.341f)
        lineTo(18.429f, 10.182f)
        lineTo(13.567f, 10.182f)
        lineTo(13.567f, 9.341f)
        curveTo(13.567f, 9.118f, 13.655f, 8.904f, 13.813f, 8.746f)
        close()
        moveTo(9.651f, 11.682f)
        lineTo(22.346f, 11.682f)
        curveTo(22.318f, 12.025f, 22.283f, 12.455f, 22.242f, 12.933f)
        curveTo(22.142f, 14.106f, 22.01f, 15.556f, 21.882f, 16.681f)
        curveTo(21.615f, 19.033f, 21.585f, 20.621f, 21.107f, 22.405f)
        curveTo(20.937f, 23.039f, 20.494f, 23.421f, 19.904f, 23.661f)
        curveTo(19.298f, 23.908f, 18.603f, 23.97f, 18.12f, 23.97f)
        lineTo(13.877f, 23.97f)
        curveTo(13.395f, 23.97f, 12.757f, 23.908f, 12.207f, 23.668f)
        curveTo(11.682f, 23.439f, 11.261f, 23.065f, 11.084f, 22.405f)
        curveTo(10.602f, 20.606f, 10.372f, 18.948f, 10.115f, 16.681f)
        curveTo(9.987f, 15.556f, 9.855f, 14.106f, 9.755f, 12.933f)
        curveTo(9.714f, 12.455f, 9.679f, 12.025f, 9.651f, 11.682f)
        close()
        moveTo(14.35f, 13.974f)
        curveTo(14.306f, 13.562f, 13.941f, 13.291f, 13.534f, 13.369f)
        curveTo(13.127f, 13.446f, 12.833f, 13.843f, 12.877f, 14.255f)
        lineTo(13.552f, 20.571f)
        curveTo(13.596f, 20.983f, 13.961f, 21.254f, 14.368f, 21.176f)
        curveTo(14.775f, 21.098f, 15.069f, 20.701f, 15.025f, 20.29f)
        lineTo(14.35f, 13.974f)
        close()
        moveTo(17.528f, 13.974f)
        curveTo(17.572f, 13.562f, 17.938f, 13.291f, 18.344f, 13.369f)
        curveTo(18.751f, 13.446f, 19.045f, 13.843f, 19.001f, 14.255f)
        lineTo(18.326f, 20.571f)
        curveTo(18.283f, 20.983f, 17.917f, 21.254f, 17.51f, 21.176f)
        curveTo(17.103f, 21.098f, 16.809f, 20.701f, 16.853f, 20.29f)
        lineTo(17.528f, 13.974f)
        close()
    }

    /** Menu "Unsend" icon.User provided: `revoke.svg`, 32×32 canvas */
    val actionUnsend: ImageVector = NIMIcons.solidExtended(
        name = "actionUnsend",
        viewportWidth = 32.0f,
        viewportHeight = 32.0f,
        evenOdd = true,
    ) {
        moveTo(6.733f, 12.175f)
        lineTo(12.189f, 6.719f)
        curveTo(12.481f, 6.426f, 12.956f, 6.426f, 13.249f, 6.719f)
        curveTo(13.542f, 7.012f, 13.542f, 7.487f, 13.249f, 7.78f)
        lineTo(9.061f, 11.968f)
        lineTo(18.734f, 11.968f)
        curveTo(19.623f, 11.968f, 20.502f, 12.143f, 21.323f, 12.483f)
        curveTo(22.144f, 12.823f, 22.89f, 13.321f, 23.518f, 13.949f)
        curveTo(24.146f, 14.577f, 24.645f, 15.323f, 24.985f, 16.144f)
        curveTo(25.325f, 16.965f, 25.5f, 17.845f, 25.5f, 18.733f)
        curveTo(25.5f, 19.621f, 25.325f, 20.501f, 24.985f, 21.322f)
        curveTo(24.645f, 22.143f, 24.146f, 22.889f, 23.518f, 23.517f)
        curveTo(22.89f, 24.145f, 22.144f, 24.643f, 21.323f, 24.983f)
        curveTo(20.502f, 25.323f, 19.623f, 25.498f, 18.734f, 25.498f)
        lineTo(14.906f, 25.498f)
        curveTo(14.492f, 25.498f, 14.156f, 25.163f, 14.156f, 24.748f)
        curveTo(14.156f, 24.334f, 14.492f, 23.998f, 14.906f, 23.998f)
        lineTo(18.734f, 23.998f)
        curveTo(19.426f, 23.998f, 20.11f, 23.862f, 20.749f, 23.598f)
        curveTo(21.388f, 23.333f, 21.968f, 22.945f, 22.457f, 22.456f)
        curveTo(22.946f, 21.967f, 23.334f, 21.387f, 23.599f, 20.748f)
        curveTo(23.863f, 20.109f, 24f, 19.425f, 24f, 18.733f)
        curveTo(24f, 18.041f, 23.863f, 17.357f, 23.599f, 16.718f)
        curveTo(23.334f, 16.079f, 22.946f, 15.499f, 22.457f, 15.01f)
        curveTo(21.968f, 14.521f, 21.388f, 14.133f, 20.749f, 13.869f)
        curveTo(20.11f, 13.604f, 19.426f, 13.468f, 18.734f, 13.468f)
        lineTo(9.061f, 13.468f)
        lineTo(13.249f, 17.656f)
        curveTo(13.542f, 17.949f, 13.542f, 18.424f, 13.249f, 18.717f)
        curveTo(12.956f, 19.01f, 12.481f, 19.01f, 12.189f, 18.717f)
        lineTo(6.72f, 13.248f)
        curveTo(6.611f, 13.139f, 6.543f, 13.005f, 6.515f, 12.864f)
        curveTo(6.51f, 12.841f, 6.507f, 12.817f, 6.504f, 12.793f)
        curveTo(6.502f, 12.768f, 6.5f, 12.742f, 6.5f, 12.716f)
        curveTo(6.501f, 12.525f, 6.574f, 12.334f, 6.72f, 12.188f)
        lineTo(6.733f, 12.175f)
        curveTo(6.59f, 12.311f, 6.501f, 12.503f, 6.5f, 12.716f)
        lineTo(6.733f, 12.175f)
        close()
    }

    /** Menu "More" icon.User provided: `more.svg`, 32×32 canvas */
    val actionMore: ImageVector = NIMIcons.solidExtended(
        name = "actionMore",
        viewportWidth = 32.0f,
        viewportHeight = 32.0f,
        evenOdd = false,
    ) {
        moveTo(16f, 18f)
        curveTo(16.736f, 18f, 17.333f, 17.328f, 17.333f, 16.5f)
        curveTo(17.333f, 15.672f, 16.736f, 15f, 16f, 15f)
        curveTo(15.264f, 15f, 14.667f, 15.672f, 14.667f, 16.5f)
        curveTo(14.667f, 17.328f, 15.264f, 18f, 16f, 18f)
        close()
        moveTo(22.667f, 18f)
        curveTo(23.403f, 18f, 24f, 17.328f, 24f, 16.5f)
        curveTo(24f, 15.672f, 23.403f, 15f, 22.667f, 15f)
        curveTo(21.93f, 15f, 21.333f, 15.672f, 21.333f, 16.5f)
        curveTo(21.333f, 17.328f, 21.93f, 18f, 22.667f, 18f)
        close()
        moveTo(9.333f, 18f)
        curveTo(10.07f, 18f, 10.667f, 17.328f, 10.667f, 16.5f)
        curveTo(10.667f, 15.672f, 10.07f, 15f, 9.333f, 15f)
        curveTo(8.597f, 15f, 8f, 15.672f, 8f, 16.5f)
        curveTo(8f, 17.328f, 8.597f, 18f, 9.333f, 18f)
        close()
    }

    /** Menu "MultiSelect" icon.User provided: `select.svg`, 32×32 canvas */
    val actionMultiSelect: ImageVector = NIMIcons.solidExtended(
        name = "actionMultiSelect",
        viewportWidth = 32.0f,
        viewportHeight = 32.0f,
        evenOdd = false,
    ) {
        moveTo(13.779f, 9.22f)
        curveTo(14.072f, 9.513f, 14.072f, 9.988f, 13.779f, 10.281f)
        lineTo(10.113f, 13.947f)
        curveTo(9.82f, 14.24f, 9.345f, 14.24f, 9.052f, 13.947f)
        lineTo(7.219f, 12.114f)
        curveTo(6.926f, 11.821f, 6.926f, 11.346f, 7.219f, 11.053f)
        curveTo(7.512f, 10.76f, 7.987f, 10.76f, 8.279f, 11.053f)
        lineTo(9.582f, 12.356f)
        lineTo(12.719f, 9.22f)
        curveTo(13.012f, 8.927f, 13.487f, 8.927f, 13.779f, 9.22f)
        close()
        moveTo(16.166f, 9.75f)
        curveTo(16.166f, 9.336f, 16.502f, 9.001f, 16.916f, 9.001f)
        lineTo(24.249f, 9.001f)
        curveTo(24.664f, 9.001f, 24.999f, 9.336f, 24.999f, 9.75f)
        curveTo(24.999f, 10.165f, 24.664f, 10.5f, 24.249f, 10.5f)
        lineTo(16.916f, 10.5f)
        curveTo(16.502f, 10.5f, 16.166f, 10.165f, 16.166f, 9.75f)
        close()
        moveTo(16.166f, 16.167f)
        curveTo(16.166f, 15.752f, 16.502f, 15.417f, 16.916f, 15.417f)
        lineTo(24.249f, 15.417f)
        curveTo(24.664f, 15.417f, 24.999f, 15.752f, 24.999f, 16.167f)
        curveTo(24.999f, 16.581f, 24.664f, 16.917f, 24.249f, 16.917f)
        lineTo(16.916f, 16.917f)
        curveTo(16.502f, 16.917f, 16.166f, 16.581f, 16.166f, 16.167f)
        close()
        moveTo(13.779f, 18.386f)
        curveTo(14.072f, 18.679f, 14.072f, 19.154f, 13.779f, 19.447f)
        lineTo(10.113f, 23.113f)
        curveTo(9.82f, 23.406f, 9.345f, 23.406f, 9.052f, 23.113f)
        lineTo(7.219f, 21.28f)
        curveTo(6.926f, 20.987f, 6.926f, 20.512f, 7.219f, 20.219f)
        curveTo(7.512f, 19.926f, 7.987f, 19.926f, 8.279f, 20.219f)
        lineTo(9.582f, 21.522f)
        lineTo(12.719f, 18.386f)
        curveTo(13.012f, 18.093f, 13.487f, 18.093f, 13.779f, 18.386f)
        close()
        moveTo(16.166f, 22.583f)
        curveTo(16.166f, 22.169f, 16.502f, 21.833f, 16.916f, 21.833f)
        lineTo(24.249f, 21.833f)
        curveTo(24.664f, 21.833f, 24.999f, 22.169f, 24.999f, 22.583f)
        curveTo(24.999f, 22.997f, 24.664f, 23.333f, 24.249f, 23.333f)
        lineTo(16.916f, 23.333f)
        curveTo(16.502f, 23.333f, 16.166f, 22.997f, 16.166f, 22.583f)
        close()
    }

    /** Menu "Pin" icon.User provided: `Nav.svg`, 32×32 canvas */
    val actionMark: ImageVector = NIMIcons.solidExtended(
        name = "actionMark",
        viewportWidth = 32.0f,
        viewportHeight = 32.0f,
        evenOdd = false,
    ) {
        moveTo(23f, 24f)
        lineTo(23.75f, 24f)
        lineTo(23.75f, 24f)
        lineTo(23f, 24f)
        close()
        moveTo(21.504f, 24.868f)
        lineTo(21.132f, 25.519f)
        lineTo(21.132f, 25.519f)
        lineTo(21.504f, 24.868f)
        close()
        moveTo(16.992f, 22.29f)
        lineTo(17.364f, 21.639f)
        lineTo(17.364f, 21.639f)
        lineTo(16.992f, 22.29f)
        close()
        moveTo(15.008f, 22.29f)
        lineTo(14.636f, 21.639f)
        lineTo(14.636f, 21.639f)
        lineTo(15.008f, 22.29f)
        close()
        moveTo(10.496f, 24.868f)
        lineTo(10.868f, 25.519f)
        lineTo(10.868f, 25.519f)
        lineTo(10.496f, 24.868f)
        close()
        moveTo(9f, 24f)
        lineTo(8.25f, 24f)
        lineTo(8.25f, 24f)
        lineTo(9f, 24f)
        close()
        moveTo(21f, 8f)
        lineTo(21f, 8.75f)
        curveTo(21.332f, 8.75f, 21.649f, 8.882f, 21.884f, 9.116f)
        lineTo(22.414f, 8.586f)
        lineTo(22.944f, 8.056f)
        curveTo(22.429f, 7.54f, 21.729f, 7.25f, 21f, 7.25f)
        lineTo(21f, 8f)
        close()
        moveTo(22.414f, 8.586f)
        lineTo(21.884f, 9.116f)
        curveTo(22.118f, 9.351f, 22.25f, 9.669f, 22.25f, 10f)
        lineTo(23f, 10f)
        lineTo(23.75f, 10f)
        curveTo(23.75f, 9.271f, 23.46f, 8.571f, 22.944f, 8.056f)
        lineTo(22.414f, 8.586f)
        close()
        moveTo(23f, 10f)
        lineTo(22.25f, 10f)
        lineTo(22.25f, 24f)
        lineTo(23f, 24f)
        lineTo(23.75f, 24f)
        lineTo(23.75f, 10f)
        lineTo(23f, 10f)
        close()
        moveTo(23f, 24f)
        lineTo(22.25f, 24f)
        curveTo(22.25f, 24.044f, 22.239f, 24.087f, 22.217f, 24.125f)
        lineTo(22.867f, 24.499f)
        lineTo(23.516f, 24.873f)
        curveTo(23.669f, 24.608f, 23.75f, 24.307f, 23.75f, 24f)
        lineTo(23f, 24f)
        close()
        moveTo(22.867f, 24.499f)
        lineTo(22.217f, 24.125f)
        curveTo(22.195f, 24.162f, 22.163f, 24.194f, 22.126f, 24.216f)
        lineTo(22.502f, 24.865f)
        lineTo(22.878f, 25.513f)
        curveTo(23.143f, 25.36f, 23.363f, 25.139f, 23.516f, 24.873f)
        lineTo(22.867f, 24.499f)
        close()
        moveTo(22.502f, 24.865f)
        lineTo(22.126f, 24.216f)
        curveTo(22.088f, 24.238f, 22.045f, 24.25f, 22.001f, 24.25f)
        lineTo(22.003f, 25f)
        lineTo(22.006f, 25.75f)
        curveTo(22.312f, 25.749f, 22.613f, 25.667f, 22.878f, 25.513f)
        lineTo(22.502f, 24.865f)
        close()
        moveTo(22.003f, 25f)
        lineTo(22.001f, 24.25f)
        curveTo(21.957f, 24.25f, 21.914f, 24.238f, 21.876f, 24.217f)
        lineTo(21.504f, 24.868f)
        lineTo(21.132f, 25.519f)
        curveTo(21.398f, 25.671f, 21.7f, 25.751f, 22.006f, 25.75f)
        lineTo(22.003f, 25f)
        close()
        moveTo(21.504f, 24.868f)
        lineTo(21.876f, 24.217f)
        lineTo(17.364f, 21.639f)
        lineTo(16.992f, 22.29f)
        lineTo(16.62f, 22.941f)
        lineTo(21.132f, 25.519f)
        lineTo(21.504f, 24.868f)
        close()
        moveTo(16.992f, 22.29f)
        lineTo(17.364f, 21.639f)
        curveTo(16.949f, 21.402f, 16.478f, 21.277f, 16f, 21.277f)
        lineTo(16f, 22.027f)
        lineTo(16f, 22.777f)
        curveTo(16.218f, 22.777f, 16.431f, 22.833f, 16.62f, 22.941f)
        lineTo(16.992f, 22.29f)
        close()
        moveTo(16f, 22.027f)
        lineTo(16f, 21.277f)
        curveTo(15.522f, 21.277f, 15.051f, 21.402f, 14.636f, 21.639f)
        lineTo(15.008f, 22.29f)
        lineTo(15.38f, 22.941f)
        curveTo(15.569f, 22.833f, 15.782f, 22.777f, 16f, 22.777f)
        lineTo(16f, 22.027f)
        close()
        moveTo(15.008f, 22.29f)
        lineTo(14.636f, 21.639f)
        lineTo(10.124f, 24.217f)
        lineTo(10.496f, 24.868f)
        lineTo(10.868f, 25.519f)
        lineTo(15.38f, 22.941f)
        lineTo(15.008f, 22.29f)
        close()
        moveTo(10.496f, 24.868f)
        lineTo(10.124f, 24.217f)
        curveTo(10.086f, 24.238f, 10.043f, 24.25f, 9.999f, 24.25f)
        lineTo(9.997f, 25f)
        lineTo(9.994f, 25.75f)
        curveTo(10.3f, 25.751f, 10.602f, 25.671f, 10.868f, 25.519f)
        lineTo(10.496f, 24.868f)
        close()
        moveTo(9.997f, 25f)
        lineTo(9.999f, 24.25f)
        curveTo(9.955f, 24.25f, 9.912f, 24.238f, 9.875f, 24.216f)
        lineTo(9.498f, 24.865f)
        lineTo(9.122f, 25.513f)
        curveTo(9.387f, 25.667f, 9.688f, 25.749f, 9.994f, 25.75f)
        lineTo(9.997f, 25f)
        close()
        moveTo(9.498f, 24.865f)
        lineTo(9.875f, 24.216f)
        curveTo(9.837f, 24.194f, 9.805f, 24.162f, 9.783f, 24.125f)
        lineTo(9.134f, 24.499f)
        lineTo(8.484f, 24.873f)
        curveTo(8.637f, 25.139f, 8.857f, 25.36f, 9.122f, 25.513f)
        lineTo(9.498f, 24.865f)
        close()
        moveTo(9.134f, 24.499f)
        lineTo(9.783f, 24.125f)
        curveTo(9.761f, 24.087f, 9.75f, 24.044f, 9.75f, 24f)
        lineTo(9f, 24f)
        lineTo(8.25f, 24f)
        curveTo(8.25f, 24.307f, 8.331f, 24.608f, 8.484f, 24.873f)
        lineTo(9.134f, 24.499f)
        close()
        moveTo(9f, 24f)
        lineTo(9.75f, 24f)
        lineTo(9.75f, 10f)
        lineTo(9f, 10f)
        lineTo(8.25f, 10f)
        lineTo(8.25f, 24f)
        lineTo(9f, 24f)
        close()
        moveTo(9f, 10f)
        lineTo(9.75f, 10f)
        curveTo(9.75f, 9.669f, 9.882f, 9.351f, 10.116f, 9.116f)
        lineTo(9.586f, 8.586f)
        lineTo(9.056f, 8.056f)
        curveTo(8.54f, 8.571f, 8.25f, 9.271f, 8.25f, 10f)
        lineTo(9f, 10f)
        close()
        moveTo(9.586f, 8.586f)
        lineTo(10.116f, 9.116f)
        curveTo(10.351f, 8.882f, 10.669f, 8.75f, 11f, 8.75f)
        lineTo(11f, 8f)
        lineTo(11f, 7.25f)
        curveTo(10.271f, 7.25f, 9.571f, 7.54f, 9.056f, 8.056f)
        lineTo(9.586f, 8.586f)
        close()
        moveTo(11f, 8f)
        lineTo(11f, 8.75f)
        lineTo(21f, 8.75f)
        lineTo(21f, 8f)
        lineTo(21f, 7.25f)
        lineTo(11f, 7.25f)
        lineTo(11f, 8f)
        close()
    }

    /** Menu "Collect" icon.User provided: `collect.svg`, 32×32 canvas */
    val actionCollect: ImageVector = NIMIcons.solidExtended(
        name = "actionCollect",
        viewportWidth = 32.0f,
        viewportHeight = 32.0f,
        evenOdd = false,
    ) {
        moveTo(15.573f, 7.263f)
        lineTo(14.902f, 6.928f)
        lineTo(14.902f, 6.928f)
        lineTo(15.573f, 7.263f)
        close()
        moveTo(16.001f, 7f)
        lineTo(16.001f, 6.25f)
        lineTo(16.001f, 7f)
        close()
        moveTo(16.428f, 7.263f)
        lineTo(17.1f, 6.928f)
        lineTo(17.099f, 6.928f)
        lineTo(16.428f, 7.263f)
        close()
        moveTo(18.507f, 11.434f)
        lineTo(17.836f, 11.768f)
        lineTo(17.836f, 11.768f)
        lineTo(18.507f, 11.434f)
        close()
        moveTo(19.942f, 12.468f)
        lineTo(19.835f, 13.21f)
        lineTo(19.835f, 13.21f)
        lineTo(19.942f, 12.468f)
        close()
        moveTo(24.591f, 13.141f)
        lineTo(24.484f, 13.884f)
        lineTo(24.485f, 13.884f)
        lineTo(24.591f, 13.141f)
        close()
        moveTo(24.856f, 13.947f)
        lineTo(25.377f, 14.487f)
        lineTo(25.377f, 14.487f)
        lineTo(24.856f, 13.947f)
        close()
        moveTo(21.494f, 17.19f)
        lineTo(20.973f, 16.65f)
        lineTo(20.973f, 16.65f)
        lineTo(21.494f, 17.19f)
        close()
        moveTo(20.944f, 18.864f)
        lineTo(20.205f, 18.991f)
        lineTo(20.205f, 18.992f)
        lineTo(20.944f, 18.864f)
        close()
        moveTo(21.738f, 23.445f)
        lineTo(20.999f, 23.573f)
        lineTo(20.999f, 23.577f)
        lineTo(21.738f, 23.445f)
        close()
        moveTo(21.044f, 23.945f)
        lineTo(21.394f, 23.281f)
        lineTo(21.39f, 23.279f)
        lineTo(21.044f, 23.945f)
        close()
        moveTo(16.888f, 21.78f)
        lineTo(17.235f, 21.115f)
        lineTo(17.234f, 21.115f)
        lineTo(16.888f, 21.78f)
        close()
        moveTo(16f, 21.563f)
        lineTo(16f, 20.813f)
        lineTo(16f, 21.563f)
        close()
        moveTo(15.113f, 21.78f)
        lineTo(14.766f, 21.115f)
        lineTo(14.766f, 21.115f)
        lineTo(15.113f, 21.78f)
        close()
        moveTo(10.958f, 23.945f)
        lineTo(10.611f, 23.279f)
        lineTo(10.609f, 23.28f)
        lineTo(10.958f, 23.945f)
        close()
        moveTo(10.265f, 23.445f)
        lineTo(11.003f, 23.576f)
        lineTo(11.004f, 23.573f)
        lineTo(10.265f, 23.445f)
        close()
        moveTo(11.058f, 18.865f)
        lineTo(10.318f, 18.737f)
        lineTo(10.318f, 18.737f)
        lineTo(11.058f, 18.865f)
        close()
        moveTo(10.508f, 17.19f)
        lineTo(11.028f, 16.65f)
        lineTo(11.028f, 16.65f)
        lineTo(10.508f, 17.19f)
        close()
        moveTo(7.146f, 13.948f)
        lineTo(7.666f, 13.408f)
        lineTo(7.664f, 13.406f)
        lineTo(7.146f, 13.948f)
        close()
        moveTo(7.41f, 13.14f)
        lineTo(7.514f, 13.883f)
        lineTo(7.518f, 13.883f)
        lineTo(7.41f, 13.14f)
        close()
        moveTo(12.058f, 12.468f)
        lineTo(11.951f, 11.725f)
        lineTo(11.951f, 11.725f)
        lineTo(12.058f, 12.468f)
        close()
        moveTo(13.495f, 11.434f)
        lineTo(14.167f, 11.768f)
        lineTo(14.167f, 11.768f)
        lineTo(13.495f, 11.434f)
        close()
        moveTo(15.573f, 7.263f)
        lineTo(16.244f, 7.598f)
        curveTo(16.221f, 7.645f, 16.185f, 7.683f, 16.142f, 7.71f)
        lineTo(15.749f, 7.071f)
        lineTo(15.356f, 6.432f)
        curveTo(15.162f, 6.551f, 15.005f, 6.723f, 14.902f, 6.928f)
        lineTo(15.573f, 7.263f)
        close()
        moveTo(15.749f, 7.071f)
        lineTo(16.142f, 7.71f)
        curveTo(16.099f, 7.736f, 16.05f, 7.75f, 16.001f, 7.75f)
        lineTo(16.001f, 7f)
        lineTo(16.001f, 6.25f)
        curveTo(15.774f, 6.25f, 15.55f, 6.313f, 15.356f, 6.432f)
        lineTo(15.749f, 7.071f)
        close()
        moveTo(16.001f, 7f)
        lineTo(16.001f, 7.75f)
        curveTo(15.951f, 7.75f, 15.902f, 7.736f, 15.86f, 7.71f)
        lineTo(16.252f, 7.071f)
        lineTo(16.645f, 6.432f)
        curveTo(16.451f, 6.313f, 16.228f, 6.25f, 16.001f, 6.25f)
        lineTo(16.001f, 7f)
        close()
        moveTo(16.252f, 7.071f)
        lineTo(15.86f, 7.71f)
        curveTo(15.816f, 7.683f, 15.781f, 7.645f, 15.757f, 7.598f)
        lineTo(16.428f, 7.263f)
        lineTo(17.099f, 6.928f)
        curveTo(16.997f, 6.723f, 16.839f, 6.551f, 16.645f, 6.432f)
        lineTo(16.252f, 7.071f)
        close()
        moveTo(16.428f, 7.263f)
        lineTo(15.757f, 7.597f)
        lineTo(17.836f, 11.768f)
        lineTo(18.507f, 11.434f)
        lineTo(19.178f, 11.099f)
        lineTo(17.1f, 6.928f)
        lineTo(16.428f, 7.263f)
        close()
        moveTo(18.507f, 11.434f)
        lineTo(17.836f, 11.768f)
        curveTo(18.027f, 12.152f, 18.31f, 12.483f, 18.658f, 12.734f)
        lineTo(19.096f, 12.126f)
        lineTo(19.535f, 11.517f)
        curveTo(19.383f, 11.408f, 19.261f, 11.264f, 19.178f, 11.099f)
        lineTo(18.507f, 11.434f)
        close()
        moveTo(19.096f, 12.126f)
        lineTo(18.658f, 12.734f)
        curveTo(19.006f, 12.985f, 19.41f, 13.148f, 19.835f, 13.21f)
        lineTo(19.942f, 12.468f)
        lineTo(20.05f, 11.725f)
        curveTo(19.863f, 11.698f, 19.686f, 11.627f, 19.535f, 11.517f)
        lineTo(19.096f, 12.126f)
        close()
        moveTo(19.942f, 12.468f)
        lineTo(19.835f, 13.21f)
        lineTo(24.484f, 13.884f)
        lineTo(24.591f, 13.141f)
        lineTo(24.699f, 12.399f)
        lineTo(20.05f, 11.725f)
        lineTo(19.942f, 12.468f)
        close()
        moveTo(24.591f, 13.141f)
        lineTo(24.485f, 13.884f)
        curveTo(24.436f, 13.877f, 24.389f, 13.856f, 24.35f, 13.823f)
        lineTo(24.83f, 13.248f)
        lineTo(25.311f, 12.672f)
        curveTo(25.136f, 12.526f, 24.923f, 12.431f, 24.698f, 12.399f)
        lineTo(24.591f, 13.141f)
        close()
        moveTo(24.83f, 13.248f)
        lineTo(24.35f, 13.823f)
        curveTo(24.311f, 13.791f, 24.28f, 13.747f, 24.264f, 13.697f)
        lineTo(24.977f, 13.463f)
        lineTo(25.689f, 13.229f)
        curveTo(25.618f, 13.011f, 25.486f, 12.818f, 25.311f, 12.672f)
        lineTo(24.83f, 13.248f)
        close()
        moveTo(24.977f, 13.463f)
        lineTo(24.264f, 13.697f)
        curveTo(24.247f, 13.646f, 24.245f, 13.592f, 24.258f, 13.541f)
        lineTo(24.986f, 13.722f)
        lineTo(25.714f, 13.903f)
        curveTo(25.769f, 13.681f, 25.761f, 13.447f, 25.689f, 13.229f)
        lineTo(24.977f, 13.463f)
        close()
        moveTo(24.986f, 13.722f)
        lineTo(24.258f, 13.541f)
        curveTo(24.271f, 13.489f, 24.298f, 13.443f, 24.335f, 13.408f)
        lineTo(24.856f, 13.947f)
        lineTo(25.377f, 14.487f)
        curveTo(25.541f, 14.328f, 25.659f, 14.126f, 25.714f, 13.903f)
        lineTo(24.986f, 13.722f)
        close()
        moveTo(24.856f, 13.947f)
        lineTo(24.335f, 13.407f)
        lineTo(20.973f, 16.65f)
        lineTo(21.494f, 17.19f)
        lineTo(22.015f, 17.73f)
        lineTo(25.377f, 14.487f)
        lineTo(24.856f, 13.947f)
        close()
        moveTo(21.494f, 17.19f)
        lineTo(20.973f, 16.65f)
        curveTo(20.664f, 16.949f, 20.432f, 17.318f, 20.298f, 17.726f)
        lineTo(21.011f, 17.96f)
        lineTo(21.723f, 18.194f)
        curveTo(21.781f, 18.019f, 21.88f, 17.859f, 22.015f, 17.729f)
        lineTo(21.494f, 17.19f)
        close()
        moveTo(21.011f, 17.96f)
        lineTo(20.298f, 17.726f)
        curveTo(20.164f, 18.134f, 20.132f, 18.568f, 20.205f, 18.991f)
        lineTo(20.944f, 18.864f)
        lineTo(21.683f, 18.736f)
        curveTo(21.652f, 18.555f, 21.665f, 18.369f, 21.723f, 18.194f)
        lineTo(21.011f, 17.96f)
        close()
        moveTo(20.944f, 18.864f)
        lineTo(20.205f, 18.992f)
        lineTo(20.999f, 23.573f)
        lineTo(21.738f, 23.445f)
        lineTo(22.477f, 23.317f)
        lineTo(21.683f, 18.736f)
        lineTo(20.944f, 18.864f)
        close()
        moveTo(21.738f, 23.445f)
        lineTo(20.999f, 23.577f)
        curveTo(20.99f, 23.524f, 20.996f, 23.47f, 21.016f, 23.421f)
        lineTo(21.71f, 23.704f)
        lineTo(22.405f, 23.988f)
        curveTo(22.492f, 23.774f, 22.517f, 23.541f, 22.476f, 23.314f)
        lineTo(21.738f, 23.445f)
        close()
        moveTo(21.71f, 23.704f)
        lineTo(21.016f, 23.421f)
        curveTo(21.036f, 23.372f, 21.069f, 23.331f, 21.11f, 23.301f)
        lineTo(21.548f, 23.91f)
        lineTo(21.986f, 24.519f)
        curveTo(22.172f, 24.385f, 22.318f, 24.201f, 22.405f, 23.988f)
        lineTo(21.71f, 23.704f)
        close()
        moveTo(21.548f, 23.91f)
        lineTo(21.11f, 23.301f)
        curveTo(21.152f, 23.271f, 21.2f, 23.254f, 21.25f, 23.251f)
        lineTo(21.301f, 23.999f)
        lineTo(21.353f, 24.747f)
        curveTo(21.581f, 24.731f, 21.8f, 24.652f, 21.986f, 24.519f)
        lineTo(21.548f, 23.91f)
        close()
        moveTo(21.301f, 23.999f)
        lineTo(21.25f, 23.251f)
        curveTo(21.299f, 23.247f, 21.349f, 23.258f, 21.394f, 23.281f)
        lineTo(21.044f, 23.945f)
        lineTo(20.694f, 24.608f)
        curveTo(20.897f, 24.715f, 21.125f, 24.763f, 21.353f, 24.747f)
        lineTo(21.301f, 23.999f)
        close()
        moveTo(21.044f, 23.945f)
        lineTo(21.39f, 23.279f)
        lineTo(17.235f, 21.115f)
        lineTo(16.888f, 21.78f)
        lineTo(16.542f, 22.446f)
        lineTo(20.697f, 24.61f)
        lineTo(21.044f, 23.945f)
        close()
        moveTo(16.888f, 21.78f)
        lineTo(17.234f, 21.115f)
        curveTo(16.853f, 20.917f, 16.43f, 20.813f, 16f, 20.813f)
        lineTo(16f, 21.563f)
        lineTo(16f, 22.313f)
        curveTo(16.189f, 22.313f, 16.375f, 22.359f, 16.542f, 22.446f)
        lineTo(16.888f, 21.78f)
        close()
        moveTo(16f, 21.563f)
        lineTo(16f, 20.813f)
        curveTo(15.571f, 20.813f, 15.148f, 20.917f, 14.766f, 21.115f)
        lineTo(15.113f, 21.78f)
        lineTo(15.459f, 22.446f)
        curveTo(15.625f, 22.359f, 15.811f, 22.313f, 16f, 22.313f)
        lineTo(16f, 21.563f)
        close()
        moveTo(15.113f, 21.78f)
        lineTo(14.766f, 21.115f)
        lineTo(10.611f, 23.279f)
        lineTo(10.958f, 23.945f)
        lineTo(11.304f, 24.61f)
        lineTo(15.459f, 22.445f)
        lineTo(15.113f, 21.78f)
        close()
        moveTo(10.958f, 23.945f)
        lineTo(10.609f, 23.28f)
        curveTo(10.654f, 23.257f, 10.704f, 23.247f, 10.753f, 23.25f)
        lineTo(10.701f, 23.998f)
        lineTo(10.648f, 24.746f)
        curveTo(10.876f, 24.762f, 11.104f, 24.715f, 11.306f, 24.609f)
        lineTo(10.958f, 23.945f)
        close()
        moveTo(10.701f, 23.998f)
        lineTo(10.753f, 23.25f)
        curveTo(10.803f, 23.254f, 10.851f, 23.271f, 10.892f, 23.301f)
        lineTo(10.454f, 23.909f)
        lineTo(10.016f, 24.518f)
        curveTo(10.201f, 24.651f, 10.42f, 24.73f, 10.648f, 24.746f)
        lineTo(10.701f, 23.998f)
        close()
        moveTo(10.454f, 23.909f)
        lineTo(10.892f, 23.301f)
        curveTo(10.934f, 23.33f, 10.967f, 23.372f, 10.987f, 23.421f)
        lineTo(10.292f, 23.704f)
        lineTo(9.598f, 23.988f)
        curveTo(9.685f, 24.2f, 9.83f, 24.384f, 10.016f, 24.518f)
        lineTo(10.454f, 23.909f)
        close()
        moveTo(10.292f, 23.704f)
        lineTo(10.987f, 23.421f)
        curveTo(11.007f, 23.47f, 11.013f, 23.524f, 11.003f, 23.576f)
        lineTo(10.265f, 23.445f)
        lineTo(9.526f, 23.315f)
        curveTo(9.486f, 23.541f, 9.511f, 23.775f, 9.598f, 23.988f)
        lineTo(10.292f, 23.704f)
        close()
        moveTo(10.265f, 23.445f)
        lineTo(11.004f, 23.573f)
        lineTo(11.797f, 18.993f)
        lineTo(11.058f, 18.865f)
        lineTo(10.318f, 18.737f)
        lineTo(9.526f, 23.317f)
        lineTo(10.265f, 23.445f)
        close()
        moveTo(11.058f, 18.865f)
        lineTo(11.796f, 18.993f)
        curveTo(11.87f, 18.569f, 11.838f, 18.134f, 11.704f, 17.726f)
        lineTo(10.991f, 17.96f)
        lineTo(10.279f, 18.194f)
        curveTo(10.336f, 18.369f, 10.35f, 18.555f, 10.318f, 18.737f)
        lineTo(11.058f, 18.865f)
        close()
        moveTo(10.991f, 17.96f)
        lineTo(11.704f, 17.726f)
        curveTo(11.57f, 17.318f, 11.338f, 16.949f, 11.028f, 16.65f)
        lineTo(10.508f, 17.19f)
        lineTo(9.987f, 17.73f)
        curveTo(10.121f, 17.859f, 10.221f, 18.019f, 10.279f, 18.194f)
        lineTo(10.991f, 17.96f)
        close()
        moveTo(10.508f, 17.19f)
        lineTo(11.028f, 16.65f)
        lineTo(7.666f, 13.408f)
        lineTo(7.146f, 13.948f)
        lineTo(6.625f, 14.488f)
        lineTo(9.987f, 17.73f)
        lineTo(10.508f, 17.19f)
        close()
        moveTo(7.146f, 13.948f)
        lineTo(7.664f, 13.406f)
        curveTo(7.701f, 13.442f, 7.729f, 13.488f, 7.742f, 13.539f)
        lineTo(7.014f, 13.723f)
        lineTo(6.287f, 13.906f)
        curveTo(6.343f, 14.129f, 6.461f, 14.331f, 6.627f, 14.49f)
        lineTo(7.146f, 13.948f)
        close()
        moveTo(7.014f, 13.723f)
        lineTo(7.742f, 13.539f)
        curveTo(7.754f, 13.591f, 7.753f, 13.645f, 7.736f, 13.696f)
        lineTo(7.023f, 13.462f)
        lineTo(6.311f, 13.229f)
        curveTo(6.239f, 13.448f, 6.231f, 13.682f, 6.287f, 13.906f)
        lineTo(7.014f, 13.723f)
        close()
        moveTo(7.023f, 13.462f)
        lineTo(7.736f, 13.696f)
        curveTo(7.72f, 13.746f, 7.689f, 13.79f, 7.65f, 13.823f)
        lineTo(7.17f, 13.247f)
        lineTo(6.69f, 12.67f)
        curveTo(6.514f, 12.817f, 6.382f, 13.01f, 6.311f, 13.229f)
        lineTo(7.023f, 13.462f)
        close()
        moveTo(7.17f, 13.247f)
        lineTo(7.65f, 13.823f)
        curveTo(7.611f, 13.856f, 7.564f, 13.876f, 7.514f, 13.883f)
        lineTo(7.41f, 13.14f)
        lineTo(7.306f, 12.398f)
        curveTo(7.08f, 12.429f, 6.867f, 12.523f, 6.69f, 12.67f)
        lineTo(7.17f, 13.247f)
        close()
        moveTo(7.41f, 13.14f)
        lineTo(7.518f, 13.883f)
        lineTo(12.166f, 13.21f)
        lineTo(12.058f, 12.468f)
        lineTo(11.951f, 11.725f)
        lineTo(7.303f, 12.398f)
        lineTo(7.41f, 13.14f)
        close()
        moveTo(12.058f, 12.468f)
        lineTo(12.165f, 13.21f)
        curveTo(12.59f, 13.149f, 12.995f, 12.986f, 13.344f, 12.735f)
        lineTo(12.906f, 12.126f)
        lineTo(12.468f, 11.517f)
        curveTo(12.316f, 11.627f, 12.138f, 11.698f, 11.951f, 11.725f)
        lineTo(12.058f, 12.468f)
        close()
        moveTo(12.906f, 12.126f)
        lineTo(13.344f, 12.735f)
        curveTo(13.692f, 12.484f, 13.975f, 12.152f, 14.167f, 11.768f)
        lineTo(13.495f, 11.434f)
        lineTo(12.824f, 11.099f)
        curveTo(12.742f, 11.264f, 12.62f, 11.408f, 12.468f, 11.517f)
        lineTo(12.906f, 12.126f)
        close()
        moveTo(13.495f, 11.434f)
        lineTo(14.167f, 11.768f)
        lineTo(16.245f, 7.597f)
        lineTo(15.573f, 7.263f)
        lineTo(14.902f, 6.928f)
        lineTo(12.824f, 11.099f)
        lineTo(13.495f, 11.434f)
        close()
    }

    // ══════════════════════════════════════════════════════════════
    // Long press menu · Icon moved from old project
    // (User 2026-12-08: "Translation, multiple selection, and making phone calls use the SVG of the old project.
    //   But the color should be changed to the same color as the icon above")
    //
    // Color unification is achieved by Icon(tint=#111111), and the path itself is not colored.
    // Generator: tools/import-old-icons.py, do not modify it by hand
    // ══════════════════════════════════════════════════════════════
    /** Long press the menu "Translate" icon.Source: old project (user specifies "use old project") */
    val actionTranslate: ImageVector = NIMIcons.solidExtended(
        name = "actionTranslate",
        viewportWidth = 30f,
        viewportHeight = 30f,
        evenOdd = true,
    ) {
        moveTo(3.478f, 23.954f)
        lineTo(3.478f, 4.989f)
        quadTo(3.478f, 4.877f, 3.489f, 4.765f)
        quadTo(3.5f, 4.653f, 3.522f, 4.543f)
        quadTo(3.543f, 4.432f, 3.576f, 4.325f)
        quadTo(3.609f, 4.217f, 3.652f, 4.113f)
        quadTo(3.695f, 4.01f, 3.748f, 3.91f)
        quadTo(3.801f, 3.811f, 3.863f, 3.718f)
        quadTo(3.926f, 3.624f, 3.997f, 3.538f)
        quadTo(4.068f, 3.451f, 4.148f, 3.371f)
        quadTo(4.227f, 3.292f, 4.314f, 3.22f)
        quadTo(4.401f, 3.149f, 4.494f, 3.087f)
        quadTo(4.588f, 3.024f, 4.687f, 2.971f)
        quadTo(4.786f, 2.918f, 4.89f, 2.875f)
        quadTo(4.994f, 2.832f, 5.101f, 2.8f)
        quadTo(5.209f, 2.767f, 5.319f, 2.745f)
        quadTo(5.429f, 2.723f, 5.541f, 2.712f)
        quadTo(5.653f, 2.701f, 5.766f, 2.701f)
        lineTo(20.623f, 2.701f)
        quadTo(20.736f, 2.701f, 20.848f, 2.712f)
        quadTo(20.959f, 2.723f, 21.07f, 2.745f)
        quadTo(21.18f, 2.767f, 21.287f, 2.8f)
        quadTo(21.395f, 2.832f, 21.499f, 2.875f)
        quadTo(21.603f, 2.918f, 21.702f, 2.971f)
        quadTo(21.801f, 3.024f, 21.894f, 3.087f)
        quadTo(21.988f, 3.149f, 22.075f, 3.22f)
        quadTo(22.162f, 3.292f, 22.241f, 3.371f)
        quadTo(22.321f, 3.451f, 22.392f, 3.538f)
        quadTo(22.463f, 3.624f, 22.526f, 3.718f)
        quadTo(22.588f, 3.811f, 22.641f, 3.91f)
        quadTo(22.694f, 4.01f, 22.737f, 4.113f)
        quadTo(22.78f, 4.217f, 22.813f, 4.325f)
        quadTo(22.845f, 4.432f, 22.867f, 4.543f)
        quadTo(22.889f, 4.653f, 22.9f, 4.765f)
        quadTo(22.911f, 4.877f, 22.911f, 4.989f)
        lineTo(22.911f, 10.181f)
        quadTo(22.16f, 11.063f, 21.706f, 11.724f)
        lineTo(17.45f, 17.924f)
        lineTo(13.559f, 7.444f)
        curveTo(13.548f, 7.414f, 13.536f, 7.383f, 13.522f, 7.353f)
        lineTo(13.509f, 7.326f)
        curveTo(13.402f, 7.117f, 13.222f, 6.956f, 13.004f, 6.877f)
        lineTo(12.992f, 6.873f)
        curveTo(12.898f, 6.84f, 12.799f, 6.824f, 12.699f, 6.824f)
        lineTo(12.69f, 6.824f)
        lineTo(12.69f, 6.824f)
        curveTo(12.583f, 6.825f, 12.477f, 6.845f, 12.376f, 6.884f)
        curveTo(12.114f, 6.985f, 11.917f, 7.202f, 11.833f, 7.465f)
        lineTo(7.628f, 19.551f)
        curveTo(7.593f, 19.65f, 7.575f, 19.756f, 7.575f, 19.861f)
        lineTo(7.575f, 19.863f)
        curveTo(7.575f, 20.001f, 7.606f, 20.137f, 7.664f, 20.261f)
        curveTo(7.768f, 20.483f, 7.954f, 20.655f, 8.181f, 20.737f)
        curveTo(8.279f, 20.773f, 8.382f, 20.791f, 8.486f, 20.791f)
        lineTo(8.519f, 20.79f)
        curveTo(8.892f, 20.776f, 9.22f, 20.532f, 9.345f, 20.172f)
        lineTo(10.329f, 17.345f)
        lineTo(15.287f, 17.345f)
        lineTo(16.145f, 19.654f)
        curveTo(16.158f, 19.69f, 16.173f, 19.725f, 16.191f, 19.759f)
        lineTo(15.244f, 21.138f)
        quadTo(14.336f, 22.461f, 14.468f, 24.07f)
        lineTo(14.647f, 26.242f)
        lineTo(5.766f, 26.242f)
        quadTo(5.653f, 26.242f, 5.541f, 26.231f)
        quadTo(5.429f, 26.22f, 5.319f, 26.198f)
        quadTo(5.209f, 26.176f, 5.101f, 26.143f)
        quadTo(4.994f, 26.111f, 4.89f, 26.068f)
        quadTo(4.786f, 26.025f, 4.687f, 25.972f)
        quadTo(4.588f, 25.919f, 4.494f, 25.856f)
        quadTo(4.401f, 25.794f, 4.314f, 25.722f)
        quadTo(4.227f, 25.651f, 4.148f, 25.572f)
        quadTo(4.068f, 25.492f, 3.997f, 25.405f)
        quadTo(3.926f, 25.318f, 3.863f, 25.225f)
        quadTo(3.801f, 25.131f, 3.748f, 25.032f)
        quadTo(3.695f, 24.933f, 3.652f, 24.829f)
        quadTo(3.609f, 24.726f, 3.576f, 24.618f)
        quadTo(3.543f, 24.51f, 3.522f, 24.4f)
        quadTo(3.5f, 24.29f, 3.489f, 24.178f)
        quadTo(3.478f, 24.066f, 3.478f, 23.954f)
        close()
        moveTo(14.597f, 15.486f)
        lineTo(10.975f, 15.486f)
        lineTo(12.727f, 10.451f)
        lineTo(14.597f, 15.486f)
        close()
        moveTo(16.414f, 26.073f)
        lineTo(16.33f, 23.011f)
        lineTo(20.866f, 16.403f)
        lineTo(25.225f, 19.674f)
        lineTo(20.762f, 26.176f)
        lineTo(17.912f, 27.144f)
        curveTo(17.189f, 27.389f, 16.435f, 26.85f, 16.414f, 26.073f)
        close()
        moveTo(26.269f, 18.154f)
        lineTo(27.778f, 15.955f)
        curveTo(28.136f, 15.434f, 28.009f, 14.714f, 27.495f, 14.347f)
        lineTo(24.925f, 12.511f)
        curveTo(24.41f, 12.144f, 23.704f, 12.269f, 23.346f, 12.79f)
        lineTo(21.91f, 14.882f)
        lineTo(26.269f, 18.154f)
        close()
    }

    /** Long press the menu "TranslateHide" icon.Source: old project (user specifies "use old project") */
    val actionTranslateHide: ImageVector = NIMIcons.solidExtended(
        name = "actionTranslateHide",
        viewportWidth = 18f,
        viewportHeight = 18f,
        evenOdd = true,
    ) {
        moveTo(3.058f, 6.179f)
        curveTo(3.316f, 6.437f, 3.307f, 6.858f, 3.05f, 7.118f)
        curveTo(2.288f, 7.888f, 1.716f, 8.632f, 1.381f, 9.106f)
        curveTo(1.32f, 9.194f, 1.324f, 9.298f, 1.386f, 9.377f)
        curveTo(1.881f, 10.009f, 2.861f, 11.141f, 4.193f, 12.109f)
        curveTo(5.526f, 13.08f, 7.168f, 13.856f, 9f, 13.856f)
        curveTo(9.403f, 13.855f, 9.797f, 13.816f, 10.18f, 13.747f)
        curveTo(10.41f, 13.705f, 10.65f, 13.771f, 10.816f, 13.937f)
        curveTo(11.172f, 14.293f, 11.026f, 14.897f, 10.531f, 14.994f)
        curveTo(10.039f, 15.09f, 9.528f, 15.144f, 9f, 15.144f)
        curveTo(6.799f, 15.144f, 4.895f, 14.216f, 3.434f, 13.152f)
        curveTo(1.971f, 12.088f, 0.907f, 10.857f, 0.37f, 10.172f)
        curveTo(-0.047f, 9.639f, -0.059f, 8.909f, 0.328f, 8.361f)
        curveTo(0.694f, 7.844f, 1.325f, 7.023f, 2.173f, 6.171f)
        curveTo(2.418f, 5.926f, 2.813f, 5.934f, 3.058f, 6.179f)
        close()
        moveTo(9f, 2.855f)
        curveTo(11.237f, 2.856f, 13.162f, 3.901f, 14.624f, 5.08f)
        curveTo(16.091f, 6.262f, 17.15f, 7.623f, 17.672f, 8.361f)
        curveTo(18.059f, 8.909f, 18.047f, 9.639f, 17.63f, 10.172f)
        curveTo(17.094f, 10.857f, 16.03f, 12.088f, 14.567f, 13.152f)
        curveTo(14.468f, 13.224f, 14.332f, 13.211f, 14.246f, 13.125f)
        lineTo(13.76f, 12.639f)
        curveTo(13.608f, 12.487f, 13.634f, 12.236f, 13.808f, 12.109f)
        curveTo(15.139f, 11.141f, 16.119f, 10.009f, 16.615f, 9.377f)
        curveTo(16.676f, 9.298f, 16.681f, 9.194f, 16.619f, 9.106f)
        curveTo(16.134f, 8.42f, 15.153f, 7.163f, 13.815f, 6.085f)
        curveTo(12.473f, 5.003f, 10.828f, 4.145f, 9f, 4.145f)
        curveTo(8.1f, 4.145f, 7.244f, 4.354f, 6.447f, 4.695f)
        curveTo(6.186f, 4.807f, 5.881f, 4.759f, 5.68f, 4.559f)
        curveTo(5.37f, 4.249f, 5.444f, 3.727f, 5.845f, 3.55f)
        curveTo(6.802f, 3.127f, 7.861f, 2.855f, 9f, 2.855f)
        close()
        moveTo(9f, 5.855f)
        curveTo(10.737f, 5.855f, 12.144f, 7.263f, 12.144f, 9f)
        curveTo(12.144f, 10.125f, 11.552f, 11.108f, 10.664f, 11.664f)
        lineTo(9.713f, 10.713f)
        curveTo(10.384f, 10.433f, 10.856f, 9.772f, 10.856f, 9f)
        curveTo(10.856f, 7.976f, 10.024f, 7.145f, 9f, 7.145f)
        curveTo(8.228f, 7.145f, 7.566f, 7.616f, 7.286f, 8.286f)
        lineTo(6.335f, 7.335f)
        curveTo(6.891f, 6.447f, 7.875f, 5.855f, 9f, 5.855f)
        close()
    }

    /**
     * emoji tab smiley icon (second tab at the bottom of screen 16).
     *
     * ✅ Original design draft: 24×24 viewport, 4 closed paths.
     * I used Canvas to draw approximate shapes (circle + eyes + upper curved mouth) before, but they have been replaced with real paths.
     */
    val emojiTab: ImageVector = NIMIcons.solidExtended(
        name = "emojiTab",
        viewportWidth = 24f,
        viewportHeight = 24f,
    ) {
        moveTo(14.25f, 10f)
        curveTo(14.25f, 10.414f, 14.586f, 10.75f, 15f, 10.75f)
        curveTo(15.414f, 10.75f, 15.75f, 10.414f, 15.75f, 10f)
        lineTo(15f, 10f)
        lineTo(14.25f, 10f)
        close()
        moveTo(15.75f, 9f)
        curveTo(15.75f, 8.586f, 15.414f, 8.25f, 15f, 8.25f)
        curveTo(14.586f, 8.25f, 14.25f, 8.586f, 14.25f, 9f)
        lineTo(15f, 9f)
        lineTo(15.75f, 9f)
        close()
        moveTo(15f, 10f)
        lineTo(15.75f, 10f)
        lineTo(15.75f, 9f)
        lineTo(15f, 9f)
        lineTo(14.25f, 9f)
        lineTo(14.25f, 10f)
        lineTo(15f, 10f)
        close()
        moveTo(17.031f, 15.5f)
        curveTo(17.307f, 15.191f, 17.281f, 14.717f, 16.972f, 14.441f)
        curveTo(16.663f, 14.165f, 16.189f, 14.191f, 15.913f, 14.5f)
        lineTo(16.472f, 15f)
        lineTo(17.031f, 15.5f)
        close()
        moveTo(8.088f, 14.5f)
        curveTo(7.812f, 14.191f, 7.338f, 14.165f, 7.029f, 14.441f)
        curveTo(6.72f, 14.717f, 6.694f, 15.191f, 6.97f, 15.5f)
        lineTo(7.529f, 15f)
        lineTo(8.088f, 14.5f)
        close()
        moveTo(16.472f, 15f)
        lineTo(15.913f, 14.5f)
        curveTo(15.421f, 15.05f, 14.818f, 15.491f, 14.143f, 15.792f)
        lineTo(14.45f, 16.477f)
        lineTo(14.756f, 17.161f)
        curveTo(15.623f, 16.774f, 16.398f, 16.208f, 17.031f, 15.5f)
        lineTo(16.472f, 15f)
        close()
        moveTo(14.45f, 16.477f)
        lineTo(14.143f, 15.792f)
        curveTo(13.469f, 16.093f, 12.739f, 16.249f, 12f, 16.249f)
        lineTo(12f, 16.999f)
        lineTo(12f, 17.749f)
        curveTo(12.95f, 17.749f, 13.889f, 17.549f, 14.756f, 17.161f)
        lineTo(14.45f, 16.477f)
        close()
        moveTo(12f, 16.999f)
        lineTo(12f, 16.249f)
        curveTo(11.262f, 16.249f, 10.532f, 16.093f, 9.858f, 15.792f)
        lineTo(9.551f, 16.477f)
        lineTo(9.245f, 17.161f)
        curveTo(10.112f, 17.549f, 11.051f, 17.749f, 12f, 17.749f)
        lineTo(12f, 16.999f)
        close()
        moveTo(9.551f, 16.477f)
        lineTo(9.858f, 15.792f)
        curveTo(9.183f, 15.491f, 8.58f, 15.05f, 8.088f, 14.5f)
        lineTo(7.529f, 15f)
        lineTo(6.97f, 15.5f)
        curveTo(7.603f, 16.208f, 8.379f, 16.774f, 9.245f, 17.161f)
        lineTo(9.551f, 16.477f)
        close()
        moveTo(8.25f, 10f)
        curveTo(8.25f, 10.414f, 8.586f, 10.75f, 9f, 10.75f)
        curveTo(9.414f, 10.75f, 9.75f, 10.414f, 9.75f, 10f)
        lineTo(9f, 10f)
        lineTo(8.25f, 10f)
        close()
        moveTo(9.75f, 9f)
        curveTo(9.75f, 8.586f, 9.414f, 8.25f, 9f, 8.25f)
        curveTo(8.586f, 8.25f, 8.25f, 8.586f, 8.25f, 9f)
        lineTo(9f, 9f)
        lineTo(9.75f, 9f)
        close()
        moveTo(9f, 10f)
        lineTo(9.75f, 10f)
        lineTo(9.75f, 9f)
        lineTo(9f, 9f)
        lineTo(8.25f, 9f)
        lineTo(8.25f, 10f)
        lineTo(9f, 10f)
        close()
        moveTo(22f, 12f)
        lineTo(21.25f, 12f)
        curveTo(21.25f, 17.109f, 17.109f, 21.25f, 12f, 21.25f)
        lineTo(12f, 22f)
        lineTo(12f, 22.75f)
        curveTo(17.937f, 22.75f, 22.75f, 17.937f, 22.75f, 12f)
        lineTo(22f, 12f)
        close()
        moveTo(12f, 22f)
        lineTo(12f, 21.25f)
        curveTo(6.891f, 21.25f, 2.75f, 17.109f, 2.75f, 12f)
        lineTo(2f, 12f)
        lineTo(1.25f, 12f)
        curveTo(1.25f, 17.937f, 6.063f, 22.75f, 12f, 22.75f)
        lineTo(12f, 22f)
        close()
        moveTo(2f, 12f)
        lineTo(2.75f, 12f)
        curveTo(2.75f, 6.891f, 6.891f, 2.75f, 12f, 2.75f)
        lineTo(12f, 2f)
        lineTo(12f, 1.25f)
        curveTo(6.063f, 1.25f, 1.25f, 6.063f, 1.25f, 12f)
        lineTo(2f, 12f)
        close()
        moveTo(12f, 2f)
        lineTo(12f, 2.75f)
        curveTo(17.109f, 2.75f, 21.25f, 6.891f, 21.25f, 12f)
        lineTo(22f, 12f)
        lineTo(22.75f, 12f)
        curveTo(22.75f, 6.063f, 17.937f, 1.25f, 12f, 1.25f)
        lineTo(12f, 2f)
        close()
    }

    /**
     * "More" icon (`Nav (3).svg` provided by user 2026-12-08).
     *
     * ## Which two places are used?
     *
     * 1. Long press the last item "More" in the first-level menu list
     * 2. The rightmost space in the shortcut row of the expression details panel
     *
     * ## ⚠️ Not the same graphic as `Nav.svg`
     *
     * The `d` attributes of the two files are **word for word** identical, but `Nav (3).svg` is covered
     * `matrix(0.707107 -0.707107 0.707107 0.707107 6.91792 20.0015)`，
     * That is **Rotation 45° + Translation**.After baking it is an **X-shaped arrow** (four diagonal directions).
     *
     * `Nav.svg` only translates, and is rendered as a **positive cross+**.
     *
     * Therefore, this icon is visually different from [actionQuickMore] and cannot be merged.
     * Using md5 to compare `d` will misjudge it to be the same - this is why md5 should not be used to judge images.
     */
    val actionNavMore: ImageVector = NIMIcons.solidExtended(
        name = "actionNavMore",
        viewportWidth = 40f,
        viewportHeight = 40f,
    ) {
        moveTo(13.46f, 13.459f)
        curveTo(13.753f, 13.167f, 14.228f, 13.167f, 14.521f, 13.459f)
        lineTo(20.002f, 18.941f)
        lineTo(25.483f, 13.46f)
        curveTo(25.776f, 13.167f, 26.25f, 13.167f, 26.544f, 13.46f)
        curveTo(26.836f, 13.753f, 26.836f, 14.228f, 26.544f, 14.521f)
        lineTo(21.063f, 20.002f)
        lineTo(26.544f, 25.482f)
        curveTo(26.836f, 25.775f, 26.836f, 26.25f, 26.544f, 26.543f)
        curveTo(26.25f, 26.836f, 25.776f, 26.836f, 25.483f, 26.543f)
        lineTo(20.002f, 21.062f)
        lineTo(14.521f, 26.544f)
        curveTo(14.228f, 26.836f, 13.753f, 26.836f, 13.46f, 26.544f)
        curveTo(13.167f, 26.25f, 13.167f, 25.776f, 13.46f, 25.483f)
        lineTo(18.942f, 20.002f)
        lineTo(13.46f, 14.52f)
        curveTo(13.167f, 14.227f, 13.167f, 13.753f, 13.46f, 13.459f)
        close()
    }

    /**
     * More icons when quickly replying to "Single Line Display" (`Nav.svg` provided by user 2026-12-08).
     *
     * ## Differences from [actionNavMore]
     *
     * Both `d` are the same, but `Nav (3).svg` is rotated an additional 45° (see [actionNavMore]).
     * This icon is **positive cross +**, used for more buttons in "Quick Reply Single Line Display".
     *
     * The user specifies two scenarios twice:
     * - `Nav (3).svg` (X shape) → the rightmost box of the shortcut line in the expression details panel
     * - `Nav.svg` (+ shape) → More icons for quick reply to single-line display
     */
    val actionQuickMore: ImageVector = NIMIcons.solidExtended(
        name = "actionQuickMore",
        viewportWidth = 40f,
        viewportHeight = 40f,
    ) {
        moveTo(20.002f, 10.75f)
        curveTo(20.416f, 10.75f, 20.752f, 11.086f, 20.752f, 11.5f)
        lineTo(20.752f, 19.252f)
        lineTo(28.503f, 19.252f)
        curveTo(28.917f, 19.252f, 29.253f, 19.587f, 29.253f, 20.002f)
        curveTo(29.253f, 20.416f, 28.917f, 20.752f, 28.503f, 20.752f)
        lineTo(20.752f, 20.752f)
        lineTo(20.752f, 28.503f)
        curveTo(20.752f, 28.917f, 20.416f, 29.253f, 20.002f, 29.253f)
        curveTo(19.587f, 29.253f, 19.252f, 28.917f, 19.252f, 28.503f)
        lineTo(19.252f, 20.752f)
        lineTo(11.5f, 20.752f)
        curveTo(11.086f, 20.752f, 10.75f, 20.416f, 10.75f, 20.002f)
        curveTo(10.75f, 19.587f, 11.086f, 19.252f, 11.5f, 19.252f)
        lineTo(19.252f, 19.252f)
        lineTo(19.252f, 11.5f)
        curveTo(19.252f, 11.086f, 19.587f, 10.75f, 20.002f, 10.75f)
        close()
    }

    /**
     * "Quickly add emoticon" icon (`Frame.svg` provided by user 2026-12-08).
     *
     * ## Where to use it
     *
     * The first chip in the emoticon reply line - click to pop up the quick emoticon panel.
     *
     * ## The original design draft replaces the self-drawn Canvas version
     *
     * Previously, I drew a bounding box using circle + straight line + quadratic Bezier **approximation** (φ15 ring,
     * Vertical lines for both eyes, lower curved mouth, plus sign on the upper right).This time the user gave the exported real SVG,
     * The curve control points are no longer derived by me - instead they are raw paths baked one by one.
     *
     * | path | content | bounding box |
     * |---|---|---|
     * | 0 | Smiley ring φ15 (center 9,9) | x[0.58,17.40] y[0.60,17.42] |
     * | 1 / 5 | Left eye / Right eye (0×0.75) | (10.5,6.0) / (6.0,6.0) |
     * | 3 | Mouth (6.71×1.50 lower arc) | x[4.81,13.19] y[10.42,13.50] |
     * | 2 / 4 | Plus sign horizontal 4.5 / vertical 4.5 | Crossed by (14.25,3.75) |
     *
     * Note that the ring is a "double contour closed ring" with a gap between (10,0.8) and (17,8)
     * (The part where the plus sign is pressed has been cut off), so it cannot be drawn with `drawCircle`.
     *
     * ⚠️ This is a **filled** graphic (the strokes have been converted to outlines on export),
     * Unlike the single-line cross of [actionQuickMore], they cannot be interchanged.
     *
     * ## Color with current color
     *
     * The graphic has only one path, and the fill color is fixed to `Color.Black` placeholder.
     * The actual color is determined by `Icon(tint = ...)` where it is used - the same set as the other menu icons.
     */
    val actionAddReaction: ImageVector = NIMIcons.solidExtended(
        name = "actionAddReaction",
        viewportWidth = 18f,
        viewportHeight = 18f,
    ) {
        moveTo(9.855f, 2.304f)
        curveTo(10.266f, 2.357f, 10.641f, 2.066f, 10.694f, 1.655f)
        curveTo(10.746f, 1.244f, 10.456f, 0.869f, 10.045f, 0.816f)
        lineTo(9.95f, 1.56f)
        lineTo(9.855f, 2.304f)
        close()
        moveTo(17.184f, 7.955f)
        curveTo(17.131f, 7.544f, 16.755f, 7.254f, 16.345f, 7.306f)
        curveTo(15.934f, 7.359f, 15.643f, 7.734f, 15.696f, 8.145f)
        lineTo(16.44f, 8.05f)
        lineTo(17.184f, 7.955f)
        close()
        moveTo(9.95f, 1.56f)
        lineTo(10.045f, 0.816f)
        curveTo(8.338f, 0.599f, 6.605f, 0.92f, 5.09f, 1.736f)
        lineTo(5.445f, 2.396f)
        lineTo(5.801f, 3.056f)
        curveTo(7.04f, 2.389f, 8.458f, 2.126f, 9.855f, 2.304f)
        lineTo(9.95f, 1.56f)
        close()
        moveTo(5.445f, 2.396f)
        lineTo(5.09f, 1.736f)
        curveTo(3.574f, 2.551f, 2.352f, 3.821f, 1.594f, 5.366f)
        lineTo(2.267f, 5.696f)
        lineTo(2.94f, 6.026f)
        curveTo(3.561f, 4.762f, 4.561f, 3.724f, 5.801f, 3.056f)
        lineTo(5.445f, 2.396f)
        close()
        moveTo(2.267f, 5.696f)
        lineTo(1.594f, 5.366f)
        curveTo(0.836f, 6.911f, 0.58f, 8.654f, 0.862f, 10.352f)
        lineTo(1.601f, 10.229f)
        lineTo(2.341f, 10.106f)
        curveTo(2.111f, 8.717f, 2.32f, 7.29f, 2.94f, 6.026f)
        lineTo(2.267f, 5.696f)
        close()
        moveTo(1.601f, 10.229f)
        lineTo(0.862f, 10.352f)
        curveTo(1.144f, 12.05f, 1.949f, 13.617f, 3.166f, 14.834f)
        lineTo(3.697f, 14.303f)
        lineTo(4.227f, 13.773f)
        curveTo(3.231f, 12.777f, 2.572f, 11.495f, 2.341f, 10.106f)
        lineTo(1.601f, 10.229f)
        close()
        moveTo(3.697f, 14.303f)
        lineTo(3.166f, 14.834f)
        curveTo(4.383f, 16.051f, 5.95f, 16.857f, 7.648f, 17.139f)
        lineTo(7.771f, 16.399f)
        lineTo(7.894f, 15.659f)
        curveTo(6.505f, 15.428f, 5.223f, 14.769f, 4.227f, 13.773f)
        lineTo(3.697f, 14.303f)
        close()
        moveTo(7.771f, 16.399f)
        lineTo(7.648f, 17.139f)
        curveTo(9.346f, 17.421f, 11.089f, 17.165f, 12.634f, 16.406f)
        lineTo(12.304f, 15.733f)
        lineTo(11.974f, 15.06f)
        curveTo(10.71f, 15.68f, 9.283f, 15.889f, 7.894f, 15.659f)
        lineTo(7.771f, 16.399f)
        close()
        moveTo(12.304f, 15.733f)
        lineTo(12.634f, 16.406f)
        curveTo(14.179f, 15.648f, 15.449f, 14.426f, 16.264f, 12.91f)
        lineTo(15.604f, 12.555f)
        lineTo(14.944f, 12.199f)
        curveTo(14.276f, 13.439f, 13.238f, 14.439f, 11.974f, 15.06f)
        lineTo(12.304f, 15.733f)
        close()
        moveTo(15.604f, 12.555f)
        lineTo(16.264f, 12.91f)
        curveTo(17.08f, 11.395f, 17.402f, 9.662f, 17.184f, 7.955f)
        lineTo(16.44f, 8.05f)
        lineTo(15.696f, 8.145f)
        curveTo(15.874f, 9.542f, 15.611f, 10.96f, 14.944f, 12.199f)
        lineTo(15.604f, 12.555f)
        close()
        moveTo(10.5f, 7.5f)
        curveTo(10.5f, 7.914f, 10.836f, 8.25f, 11.25f, 8.25f)
        curveTo(11.664f, 8.25f, 12f, 7.914f, 12f, 7.5f)
        lineTo(11.25f, 7.5f)
        lineTo(10.5f, 7.5f)
        close()
        moveTo(12f, 6.75f)
        curveTo(12f, 6.336f, 11.664f, 6f, 11.25f, 6f)
        curveTo(10.836f, 6f, 10.5f, 6.336f, 10.5f, 6.75f)
        lineTo(11.25f, 6.75f)
        lineTo(12f, 6.75f)
        close()
        moveTo(11.25f, 7.5f)
        lineTo(12f, 7.5f)
        lineTo(12f, 6.75f)
        lineTo(11.25f, 6.75f)
        lineTo(10.5f, 6.75f)
        lineTo(10.5f, 7.5f)
        lineTo(11.25f, 7.5f)
        close()
        moveTo(12f, 3f)
        curveTo(11.586f, 3f, 11.25f, 3.336f, 11.25f, 3.75f)
        curveTo(11.25f, 4.164f, 11.586f, 4.5f, 12f, 4.5f)
        lineTo(12f, 3.75f)
        lineTo(12f, 3f)
        close()
        moveTo(16.5f, 4.5f)
        curveTo(16.914f, 4.5f, 17.25f, 4.164f, 17.25f, 3.75f)
        curveTo(17.25f, 3.336f, 16.914f, 3f, 16.5f, 3f)
        lineTo(16.5f, 3.75f)
        lineTo(16.5f, 4.5f)
        close()
        moveTo(12f, 3.75f)
        lineTo(12f, 4.5f)
        lineTo(16.5f, 4.5f)
        lineTo(16.5f, 3.75f)
        lineTo(16.5f, 3f)
        lineTo(12f, 3f)
        lineTo(12f, 3.75f)
        close()
        moveTo(12.913f, 11.75f)
        curveTo(13.189f, 11.441f, 13.163f, 10.967f, 12.854f, 10.691f)
        curveTo(12.546f, 10.415f, 12.072f, 10.441f, 11.795f, 10.75f)
        lineTo(12.354f, 11.25f)
        lineTo(12.913f, 11.75f)
        close()
        moveTo(6.206f, 10.75f)
        curveTo(5.93f, 10.441f, 5.456f, 10.415f, 5.147f, 10.691f)
        curveTo(4.838f, 10.967f, 4.812f, 11.441f, 5.088f, 11.75f)
        lineTo(5.647f, 11.25f)
        lineTo(6.206f, 10.75f)
        close()
        moveTo(12.354f, 11.25f)
        lineTo(11.795f, 10.75f)
        curveTo(11.444f, 11.143f, 11.013f, 11.457f, 10.531f, 11.673f)
        lineTo(10.837f, 12.357f)
        lineTo(11.144f, 13.042f)
        curveTo(11.818f, 12.741f, 12.421f, 12.3f, 12.913f, 11.75f)
        lineTo(12.354f, 11.25f)
        close()
        moveTo(10.837f, 12.357f)
        lineTo(10.531f, 11.673f)
        curveTo(10.05f, 11.888f, 9.528f, 12f, 9.001f, 12f)
        lineTo(9.001f, 12.75f)
        lineTo(9.001f, 13.499f)
        curveTo(9.739f, 13.499f, 10.469f, 13.344f, 11.144f, 13.042f)
        lineTo(10.837f, 12.357f)
        close()
        moveTo(9.001f, 12.75f)
        lineTo(9.001f, 12f)
        curveTo(8.473f, 12f, 7.951f, 11.888f, 7.47f, 11.673f)
        lineTo(7.164f, 12.357f)
        lineTo(6.858f, 13.042f)
        curveTo(7.532f, 13.344f, 8.262f, 13.499f, 9.001f, 13.499f)
        lineTo(9.001f, 12.75f)
        close()
        moveTo(7.164f, 12.357f)
        lineTo(7.47f, 11.673f)
        curveTo(6.988f, 11.457f, 6.558f, 11.143f, 6.206f, 10.75f)
        lineTo(5.647f, 11.25f)
        lineTo(5.088f, 11.75f)
        curveTo(5.58f, 12.3f, 6.183f, 12.741f, 6.858f, 13.042f)
        lineTo(7.164f, 12.357f)
        close()
        moveTo(15f, 1.5f)
        curveTo(15f, 1.086f, 14.664f, 0.75f, 14.25f, 0.75f)
        curveTo(13.836f, 0.75f, 13.5f, 1.086f, 13.5f, 1.5f)
        lineTo(14.25f, 1.5f)
        lineTo(15f, 1.5f)
        close()
        moveTo(13.5f, 6f)
        curveTo(13.5f, 6.414f, 13.836f, 6.75f, 14.25f, 6.75f)
        curveTo(14.664f, 6.75f, 15f, 6.414f, 15f, 6f)
        lineTo(14.25f, 6f)
        lineTo(13.5f, 6f)
        close()
        moveTo(14.25f, 1.5f)
        lineTo(13.5f, 1.5f)
        lineTo(13.5f, 6f)
        lineTo(14.25f, 6f)
        lineTo(15f, 6f)
        lineTo(15f, 1.5f)
        lineTo(14.25f, 1.5f)
        close()
        moveTo(6f, 7.5f)
        curveTo(6f, 7.914f, 6.336f, 8.25f, 6.75f, 8.25f)
        curveTo(7.164f, 8.25f, 7.5f, 7.914f, 7.5f, 7.5f)
        lineTo(6.75f, 7.5f)
        lineTo(6f, 7.5f)
        close()
        moveTo(7.5f, 6.75f)
        curveTo(7.5f, 6.336f, 7.164f, 6f, 6.75f, 6f)
        curveTo(6.336f, 6f, 6f, 6.336f, 6f, 6.75f)
        lineTo(6.75f, 6.75f)
        lineTo(7.5f, 6.75f)
        close()
        moveTo(6.75f, 7.5f)
        lineTo(7.5f, 7.5f)
        lineTo(7.5f, 6.75f)
        lineTo(6.75f, 6.75f)
        lineTo(6f, 6.75f)
        lineTo(6f, 7.5f)
        lineTo(6.75f, 7.5f)
        close()
    }
    /**
     * Group settings "More" popup layer·Edit Name.
     *
     * Path taken from user-supplied `Nav (4).svg`, viewBox 24×24, solid padding.
     */
    val groupName: ImageVector = NIMIcons.solidExtended("groupName", 24f, 24f) {
        moveTo(10.232f, 3f)
        curveTo(13.039f, 3f, 15.314f, 5.275f, 15.315f, 8.081f)
        curveTo(15.314f, 9.87f, 14.388f, 11.442f, 12.99f, 12.348f)
        curveTo(13.997f, 12.732f, 14.923f, 13.326f, 15.7f, 14.102f)
        curveTo(17.15f, 15.553f, 17.966f, 17.519f, 17.966f, 19.569f)
        curveTo(17.966f, 19.935f, 17.669f, 20.232f, 17.303f, 20.232f)
        curveTo(16.937f, 20.232f, 16.64f, 19.935f, 16.64f, 19.569f)
        curveTo(16.64f, 17.87f, 15.964f, 16.241f, 14.763f, 15.04f)
        curveTo(13.561f, 13.839f, 11.931f, 13.163f, 10.232f, 13.163f)
        curveTo(8.533f, 13.163f, 6.904f, 13.839f, 5.702f, 15.04f)
        curveTo(4.501f, 16.241f, 3.825f, 17.87f, 3.825f, 19.569f)
        curveTo(3.825f, 19.935f, 3.529f, 20.232f, 3.163f, 20.232f)
        curveTo(2.797f, 20.232f, 2.5f, 19.935f, 2.5f, 19.569f)
        curveTo(2.5f, 17.519f, 3.316f, 15.553f, 4.766f, 14.102f)
        curveTo(5.542f, 13.326f, 6.468f, 12.732f, 7.475f, 12.348f)
        curveTo(6.077f, 11.442f, 5.151f, 9.87f, 5.151f, 8.081f)
        curveTo(5.152f, 5.275f, 7.426f, 3f, 10.232f, 3f)
        close()
        moveTo(16.335f, 3.943f)
        curveTo(16.522f, 3.629f, 16.927f, 3.525f, 17.242f, 3.712f)
        curveTo(17.96f, 4.138f, 18.564f, 4.733f, 18.997f, 5.447f)
        curveTo(19.43f, 6.161f, 19.679f, 6.973f, 19.725f, 7.807f)
        curveTo(19.77f, 8.64f, 19.609f, 9.473f, 19.256f, 10.229f)
        curveTo(19.019f, 10.738f, 18.698f, 11.2f, 18.311f, 11.602f)
        curveTo(19.992f, 13.158f, 21.5f, 15.816f, 21.5f, 18.686f)
        curveTo(21.5f, 19.051f, 21.204f, 19.347f, 20.838f, 19.348f)
        curveTo(20.472f, 19.348f, 20.175f, 19.052f, 20.175f, 18.686f)
        curveTo(20.175f, 15.946f, 18.53f, 13.366f, 16.904f, 12.146f)
        curveTo(16.738f, 12.021f, 16.64f, 11.825f, 16.64f, 11.616f)
        curveTo(16.64f, 11.408f, 16.738f, 11.212f, 16.904f, 11.087f)
        curveTo(17.398f, 10.716f, 17.794f, 10.228f, 18.055f, 9.669f)
        curveTo(18.315f, 9.11f, 18.435f, 8.495f, 18.401f, 7.879f)
        curveTo(18.368f, 7.262f, 18.182f, 6.663f, 17.862f, 6.135f)
        curveTo(17.542f, 5.607f, 17.097f, 5.165f, 16.566f, 4.851f)
        curveTo(16.252f, 4.664f, 16.148f, 4.258f, 16.335f, 3.943f)
        close()
        moveTo(10.232f, 4.325f)
        curveTo(8.158f, 4.325f, 6.477f, 6.007f, 6.477f, 8.081f)
        curveTo(6.477f, 10.149f, 8.148f, 11.826f, 10.213f, 11.837f)
        lineTo(10.251f, 11.837f)
        curveTo(12.317f, 11.827f, 13.989f, 10.149f, 13.989f, 8.081f)
        curveTo(13.989f, 6.007f, 12.306f, 4.325f, 10.232f, 4.325f)
        close()
    }

    /**
     * Group settings "More" popup layer·Edit Description.
     *
     * Path taken from user-supplied `Frame (5).svg`, viewBox 24×24, solid padding.
     */
    val groupIntro: ImageVector = NIMIcons.solidExtended("groupIntro", 24f, 24f) {
        moveTo(12f, 2.613f)
        curveTo(17.184f, 2.613f, 21.386f, 6.816f, 21.386f, 12f)
        curveTo(21.386f, 17.184f, 17.184f, 21.386f, 12f, 21.386f)
        curveTo(6.816f, 21.386f, 2.613f, 17.184f, 2.613f, 12f)
        curveTo(2.613f, 6.816f, 6.816f, 2.613f, 12f, 2.613f)
        close()
        moveTo(12f, 4.113f)
        curveTo(7.645f, 4.113f, 4.113f, 7.645f, 4.113f, 12f)
        curveTo(4.113f, 16.355f, 7.645f, 19.886f, 12f, 19.886f)
        curveTo(16.355f, 19.886f, 19.886f, 16.355f, 19.886f, 12f)
        curveTo(19.886f, 7.645f, 16.355f, 4.113f, 12f, 4.113f)
        close()
        moveTo(12f, 11.25f)
        curveTo(12.414f, 11.25f, 12.75f, 11.586f, 12.75f, 12f)
        lineTo(12.75f, 15.454f)
        curveTo(12.75f, 15.868f, 12.414f, 16.204f, 12f, 16.204f)
        curveTo(11.586f, 16.204f, 11.25f, 15.868f, 11.25f, 15.454f)
        lineTo(11.25f, 12f)
        curveTo(11.25f, 11.586f, 11.586f, 11.25f, 12f, 11.25f)
        close()
        moveTo(12.009f, 7.796f)
        curveTo(12.423f, 7.796f, 12.759f, 8.132f, 12.759f, 8.546f)
        curveTo(12.758f, 8.96f, 12.423f, 9.296f, 12.009f, 9.296f)
        lineTo(12f, 9.296f)
        curveTo(11.586f, 9.296f, 11.25f, 8.96f, 11.25f, 8.546f)
        curveTo(11.25f, 8.132f, 11.586f, 7.796f, 12f, 7.796f)
        lineTo(12.009f, 7.796f)
        close()
    }
}

/**
 * Bubble + plus sign path.
 *
 * The path coordinates are saved as is in the 20×20 canvas; the caller passes `NIMIcons.solid` / `solidExtended`
 * The viewport parameter determines the proportions in a 24×24 or 20×20 canvas.
 */
private fun PathBuilder.chatBubblePlusPath() {
    moveTo(4.025f, 1.791f)
    curveTo(5.869f, 0.474f, 8.118f, -0.149f, 10.377f, 0.03f)
    curveTo(12.635f, 0.21f, 14.758f, 1.182f, 16.37f, 2.775f)
    curveTo(17.982f, 4.367f, 18.98f, 6.477f, 19.187f, 8.733f)
    curveTo(19.395f, 10.989f, 18.798f, 13.247f, 17.504f, 15.107f)
    curveTo(16.209f, 16.966f, 14.3f, 18.309f, 12.112f, 18.898f)
    curveTo(9.94f, 19.482f, 7.632f, 19.285f, 5.59f, 18.344f)
    curveTo(5.418f, 18.28f, 5.233f, 18.264f, 5.053f, 18.296f)
    lineTo(2.074f, 19.168f)
    curveTo(2.068f, 19.17f, 2.062f, 19.171f, 2.056f, 19.173f)
    curveTo(1.787f, 19.244f, 1.503f, 19.245f, 1.233f, 19.177f)
    curveTo(0.963f, 19.108f, 0.715f, 18.972f, 0.512f, 18.78f)
    curveTo(0.31f, 18.589f, 0.16f, 18.349f, 0.076f, 18.083f)
    curveTo(-0.008f, 17.817f, -0.022f, 17.535f, 0.034f, 17.262f)
    lineTo(0.054f, 17.182f)
    lineTo(0.981f, 14.318f)
    curveTo(1.02f, 14.127f, 1.004f, 13.928f, 0.933f, 13.746f)
    curveTo(-0.034f, 11.715f, -0.258f, 9.409f, 0.3f, 7.229f)
    curveTo(0.863f, 5.034f, 2.182f, 3.108f, 4.025f, 1.791f)
    close()
    moveTo(10.258f, 1.526f)
    curveTo(8.352f, 1.374f, 6.453f, 1.901f, 4.897f, 3.012f)
    curveTo(3.341f, 4.123f, 2.228f, 5.748f, 1.754f, 7.601f)
    curveTo(1.309f, 9.337f, 1.452f, 11.169f, 2.156f, 12.811f)
    lineTo(2.304f, 13.137f)
    lineTo(2.326f, 13.186f)
    curveTo(2.511f, 13.653f, 2.552f, 14.167f, 2.444f, 14.658f)
    curveTo(2.439f, 14.681f, 2.433f, 14.705f, 2.425f, 14.728f)
    lineTo(1.501f, 17.581f)
    curveTo(1.499f, 17.598f, 1.502f, 17.615f, 1.507f, 17.632f)
    curveTo(1.514f, 17.654f, 1.526f, 17.674f, 1.543f, 17.691f)
    curveTo(1.56f, 17.706f, 1.58f, 17.718f, 1.602f, 17.724f)
    curveTo(1.614f, 17.727f, 1.626f, 17.728f, 1.637f, 17.728f)
    lineTo(1.672f, 17.723f)
    lineTo(4.678f, 16.844f)
    lineTo(4.743f, 16.828f)
    curveTo(5.149f, 16.748f, 5.567f, 16.768f, 5.962f, 16.887f)
    lineTo(6.13f, 16.943f)
    lineTo(6.18f, 16.966f)
    curveTo(7.913f, 17.775f, 9.876f, 17.946f, 11.722f, 17.449f)
    curveTo(13.569f, 16.952f, 15.181f, 15.818f, 16.273f, 14.249f)
    curveTo(17.365f, 12.68f, 17.868f, 10.775f, 17.693f, 8.871f)
    curveTo(17.518f, 6.967f, 16.675f, 5.186f, 15.315f, 3.842f)
    curveTo(13.955f, 2.498f, 12.164f, 1.677f, 10.258f, 1.526f)
    close()
    moveTo(9.613f, 5.318f)
    curveTo(10.027f, 5.319f, 10.363f, 5.654f, 10.363f, 6.068f)
    lineTo(10.363f, 8.863f)
    lineTo(13.158f, 8.863f)
    curveTo(13.572f, 8.863f, 13.908f, 9.199f, 13.908f, 9.613f)
    curveTo(13.908f, 10.028f, 13.572f, 10.363f, 13.158f, 10.363f)
    lineTo(10.363f, 10.363f)
    lineTo(10.363f, 13.159f)
    curveTo(10.363f, 13.573f, 10.027f, 13.909f, 9.613f, 13.909f)
    curveTo(9.199f, 13.909f, 8.863f, 13.573f, 8.863f, 13.159f)
    lineTo(8.863f, 10.363f)
    lineTo(6.067f, 10.363f)
    curveTo(5.653f, 10.363f, 5.317f, 10.027f, 5.317f, 9.613f)
    curveTo(5.317f, 9.199f, 5.653f, 8.863f, 6.067f, 8.863f)
    lineTo(8.863f, 8.863f)
    lineTo(8.863f, 6.068f)
    curveTo(8.863f, 5.654f, 9.199f, 5.318f, 9.613f, 5.318f)
    close()
}
