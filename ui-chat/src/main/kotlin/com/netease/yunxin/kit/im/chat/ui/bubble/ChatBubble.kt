/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.bubble

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier

/**
 * Bubble Container: **Background/Rounded Corners/Sharp Corners/Padding**.
 *
 * ## Three-tier division of responsibilities (architecture document 3.1)
 *
 * ```
 * MessageRow left and right alignment, avatar, maximum width, sending status
 *   └ Bubble background, rounded corners, sharp corners, padding ← This file
 *       └ Content specific content, own aspect ratio
 * ```
 *
 * **The inner spacing belongs here, and the size belongs to Content**. The reason is that different types of padding are different:
 * - Text: 12 × 8
 * - Picture: **0** (pictures must have bubble edges)
 * - Voice: rely on internal Row padding, not the unified 12×8 here
 *
 * If padding is written into Content, "I have no padding" must be rewritten for each type.
 *
 * ## Rounded corners and sharp corners
 *
 * In the design draft, our bubble is `20 20 4 20` (4 in the lower right corner), and the other party's is a mirror image.
 * The sharp corner means "the bubble tail points to your own avatar", so:
 * - Our side (right side) → Harvest 4 in the lower right corner
 * - Opponent (left side) → Lower left corner harvests 4
 *
 * The corners will only be closed when [tailCorner] is true (only the **last** of the fan group has sharp corners).
 *
 * ## Why is the color transmitted from outside?
 *
 * The background colors of our side and the other side are different (`bubbleSelf` / `bubbleOther`),
 * But the rules for rounded corners and padding are the same. So the color is taken as a parameter and the layout rules stay inside.
 *
 * @param isSelf Whether you send it yourself, determine whether the sharp corner is on the left or right
 * @param tailCorner Whether to display sharp corners (only displayed at the end of the fan group)
 * @param paddingH horizontal padding. Picture message 0
 * @param paddingV vertical padding. Picture message 0
 * @param background bubble background color, taken from the skin token by the caller
 * @param content bubble content
 */
@Composable
fun ChatBubble(
    isSelf: Boolean,
    tailCorner: Boolean,
    modifier: Modifier = Modifier,
    paddingH: Dp = ChatMetrics.Bubble.PADDING_H,
    paddingV: Dp = ChatMetrics.Bubble.PADDING_V,
    background: Color = if (isSelf) NIMTheme.colors.bubbleSelf else NIMTheme.colors.bubbleOther,
    /**
     * Whether to paint the background color yourself.
     *
     * ## When to pass false
     *
     * `MessageRow` will **draw an additional layer of background** when "replying with an emoticon":
     * The width of the background layer = max (width of the bubble content, width of the emoticon bar), so that the bubbles visually become wider with the emoticon bar.
     *
     * At this time, the background of the bubble itself must be turned off, otherwise **two layers** will be drawn——
     * The inner layer is narrow (the content is wide), the outer layer is wide (the expression bar is wide), and the background color difference is exposed in the middle.
     *
     * See `MessageRow`’s `Layout` and `BubbleBackground`.
     */
    drawBackground: Boolean = true,
    content: @Composable () -> Unit,
) {
    val shape = bubbleShape(isSelf = isSelf, tailCorner = tailCorner)

    var m = modifier
    // clip should still be retained: the image/click ripple inside the bubble should not exceed the rounded corners
    m = m.clip(shape)
    if (drawBackground) m = m.background(background)
    m = m.padding(horizontal = paddingH, vertical = paddingV)

    Box(modifier = m) {
        content()
    }
}

/**
 * Bubble shape.
 *
 * There are two advantages to extracting independent functions (rather than writing them in Composable):
 * 1. It can be tested individually - whether the rounded corners are correct or not is the easiest place to "look similar"
 * 2. `remember` can be compared directly by parameters
 *
 * ## Two meanings of sharp corners (don’t confuse)
 *
 * - **Our side** (bubble on the right): tail on the lower right → `bottomEnd = 4`
 * - **Other** (bubble on the left): tail on the lower left → `bottomStart = 4`
 *
 * Use `start`/`end` instead of `left`/`right` for automatic mirroring in Arabic (RTL).
 */
fun bubbleShape(isSelf: Boolean, tailCorner: Boolean): RoundedCornerShape {
    val normal = ChatMetrics.Bubble.CORNER
    val tail = if (tailCorner) ChatMetrics.Bubble.TAIL_CORNER else normal

    return if (isSelf) {
        // Our side: The lower right corner is the tail
        RoundedCornerShape(
            topStart = normal,
            topEnd = normal,
            bottomEnd = tail,
            bottomStart = normal,
        )
    } else {
        // Opponent: The lower left corner is the tail
        RoundedCornerShape(
            topStart = normal,
            topEnd = normal,
            bottomEnd = normal,
            bottomStart = tail,
        )
    }
}

/** For pictures/video messages: **zero padding** bubbles (the content must be on the edge)*/
@Composable
fun ChatMediaBubble(
    isSelf: Boolean,
    tailCorner: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    ChatBubble(
        isSelf = isSelf,
        tailCorner = tailCorner,
        modifier = modifier,
        paddingH = 0.dp,
        paddingV = 0.dp,
        content = content,
    )
}
