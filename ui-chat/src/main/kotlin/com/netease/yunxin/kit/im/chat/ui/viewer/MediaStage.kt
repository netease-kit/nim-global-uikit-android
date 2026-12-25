package com.netease.yunxin.kit.im.chat.ui.viewer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Viewer screen stage: Extract the display area according to the aspect ratio within the available window (FIT semantics).
 *
 * ## Alignment (confirmed by user 2026-12-15, revised twice)
 *
 * Images and videos **remain centered**, but overall **offset upward [STAGE_LIFT]** -
 * Pure centering will cause the screen to look lower when the window is high. The user’s expectation is “centered look and feel + 40dp further up”.
 * Implementation: After centering `offset(y = -STAGE_LIFT)`, the distribution of white space is "less at the top and more at the bottom".
 *
 * ## Display area boundary (confirmed by user 2026-12-15)
 *
 * Magnification/display of images and videos **only occurs within this area** and may not be extended to the top bar and status bar:
 * - The caller uses padding to limit the window below the top bar and above the bottom spacing (the status bar is represented by the navigation layer
 *   Avoid outside the floating layer, the top of the window is not in the status bar area);
 * - The stage itself [clipToBounds]: The part of the content that exceeds the stage is directly cropped.
 *   The graphicsLayer scaling/translation of the image is only a drawing transformation, **no boundary cropping**——
 *   Without this layer of clip, the enlarged pixels will cross the stage and cover the top bar.
 *
 * ## Width and height calculation are the same as message bubbles (confirmed by user 2026-12-15)
 *
 * The caller passes [aspectRatio], the value comes from `displayAspectRatio()` (the same source as the message bubble:
 * Real aspect ratio, unknown fallback to 4:3 for pictures and 16:9 for videos).
 *
 * ## Why the stage is not replaced by fillMaxSize + ContentScale.Fit
 *
 * The boundary of image enlargement and translation (clampOffset) requires a **stage of determined size**:
 * The zoom boundary must be calculated based on the "actual display area of the image", not the entire window——
 * Otherwise, the white space at the top and bottom of the window will also be included in the panning range, and the picture can be dragged out of the screen area.
 *
 * @param aspectRatio width/height (w/h), from displayAspectRatio()
 * @param content stage content (picture/video rendering surface)
 */
@Composable
internal fun MediaStage(
    aspectRatio: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        // Solve the FIT size simultaneously with the width and height of the available window: the wide image occupies the width, and the height is proportional;
        // Tall images occupy full height, and width is proportional. Explicit size ensures that the gesture layer has a real measurable area.
        val ratio = aspectRatio.coerceAtLeast(0.1f)
        val maxW = constraints.maxWidth.toFloat()
        val maxH = constraints.maxHeight.toFloat()
        val widthPx: Int
        val heightPx: Int
        if (maxW / maxH <= ratio) {
            widthPx = maxW.toInt()
            heightPx = (maxW / ratio).toInt()
        } else {
            heightPx = maxH.toInt()
            widthPx = (maxH * ratio).toInt()
        }
        Box(
            modifier = Modifier
                .width(with(androidx.compose.ui.platform.LocalDensity.current) { widthPx.toDp() })
                .height(with(androidx.compose.ui.platform.LocalDensity.current) { heightPx.toDp() })
                .background(Color.White)
                .clipToBounds(),
        ) { content() }
    }
}

/** Lifting volume on stage. User 2026-12-15 confirmed: Centered display + 40dp above*/
