/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.mark

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bumptech.glide.Glide
import com.netease.yunxin.kit.chatcore.message.MarkedKind
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Thumbnails of pictures/videos in Mark cards.
 *
 * ## The size is exactly the same as the message list** (requested by user 2026-12-11)
 *
 * Directly reuse the metrics in `ChatMetrics` without creating a new set of numbers:
 *
 * | Type | Width × Height | Rounded Corners | Source |
 * | --- | --- | --- | --- |
 * | Image | 200 × 150 | 20 | `ChatMetrics.Media.GROUP_WIDTH` / `FIRST_CARD_HEIGHT` / `CARD_CORNER` |
 * | Video | 200 × 112 | 20 | `ChatMetrics.VideoBubble.WIDTH` / `HEIGHT` / `CORNER` |
 *
 * **Why not write down 200/150** here:
 * If the image size of the message list is adjusted in the future, the Mark page should change accordingly - the same user will
 * It will be awkward to see your own pictures on the chat page and Mark page if the sizes are inconsistent.
 * Reference the same constant, and change it in one place to synchronize both sides.
 *
 * ## Why does the picture take the height of 150 instead of the height of "single picture"?
 *
 * There are two sets of image heights in `ChatMetrics.Media`:
 * - `FIRST_CARD_HEIGHT = 150`: The 1st and 2nd pictures in the vertical group
 * - `MAX_HEIGHT = 260`: Maximum height of a single image
 *
 * Mark card uses **150**: The card is a horizontal entry with a fixed height. The height of 260 will be occupied by a card.
 * It's half the screen, and I can't even scroll through a few items. 150 is also on the same scale as the video's 112, and the list is evenly paced.
 *
 * ## Why does the video overlap the play button + duration?
 *
 * It is not clear whether the first static frame is a video or a picture. The play button + duration marker are the only distinguishable visual signals.
 * Consistent with message list video bubbles (44 play keys / 11sp duration / 8dp bottom right).
 *
 * @param kind pictures or videos
 * @param url media address. Display placeholder when empty string
 * @param videoSeconds Video duration (seconds). Picture transfer 0
 */
@Composable
internal fun MarkedMediaThumb(
    kind: MarkedKind,
    url: String,
    videoSeconds: Int,
) {
    val context = LocalContext.current
    val colors = NIMTheme.colors
    var bitmap by remember(url) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(url) { mutableStateOf(false) }

    val isVideo = kind == MarkedKind.VIDEO
    val width: Dp = if (isVideo) ChatMetrics.VideoBubble.WIDTH else ChatMetrics.Media.GROUP_WIDTH
    val height: Dp = if (isVideo) {
        ChatMetrics.VideoBubble.HEIGHT
    } else {
        ChatMetrics.Media.FIRST_CARD_HEIGHT
    }
    val corner: Dp = if (isVideo) {
        ChatMetrics.VideoBubble.CORNER
    } else {
        ChatMetrics.Media.CARD_CORNER
    }

    // Decode the picture as soon as you get it. Silently fall back to the placeholder block on failure - the entire card should not be blank if the picture is displayed.
    LaunchedEffect(url) {
        if (url.isBlank()) {
            failed = true
            return@LaunchedEffect
        }
        bitmap = loadScaled(context.applicationContext, url, width, height)
        if (bitmap == null) failed = true
    }

    Box(
        modifier = Modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(corner))
            .background(colors.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = bitmap
        when {
            loaded != null -> Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            failed -> Icon(
                imageVector = if (isVideo) {
                    NIMTheme.icons.video.resolve()
                } else {
                    NIMTheme.icons.attachAlbum.resolve()
                },
                contentDescription = null,
                // The new album icon is a #111111 solid color graphic that does not follow the tint of the old placeholder color.
                tint = if (isVideo) colors.onSurfaceVariant else Color.Unspecified,
                modifier = Modifier.size(32.dp),
            )

            // Loading: Don’t draw anything, just reveal the background color.
            // Do not rotate in circles: spinning on a 200×150 block is too noisy, and most images come back in a few hundred milliseconds.
            else -> Unit
        }

        if (isVideo) {
            // Play button: 44 white translucent circle + black triangle (consistent with message list)
            Box(
                modifier = Modifier
                    .size(ChatMetrics.VideoBubble.PLAY_SIZE)
                    .background(Color(0xCCFFFFFF), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                PlayTriangle(size = ChatMetrics.VideoBubble.PLAY_TRIANGLE_SIZE)
            }

            // Duration subscript: lower right corner, black background and translucent (consistent with the message list)
            Text(
                text = formatDuration(videoSeconds),
                fontSize = ChatMetrics.VideoBubble.DURATION_FONT_SIZE.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(ChatMetrics.VideoBubble.DURATION_MARGIN)
                    .background(Color(0x99000000), RoundedCornerShape(4.dp))
                    .padding(
                        horizontal = ChatMetrics.VideoBubble.DURATION_PADDING_H,
                        vertical = ChatMetrics.VideoBubble.DURATION_PADDING_V,
                    ),
            )
        }
    }
}

/**
 * Play triangle.
 *
 * Use `Canvas` to draw instead of looking for icon resources: a triangle is a pure geometric shape,
 * The `VideoBubble` of the message list is also drawn in this way (`Canvas` + `Path`).
 * Use the same method to make the triangle shapes in the two places exactly the same.
 */
@Composable
private fun PlayTriangle(size: Dp) {
    Canvas(modifier = Modifier.size(size)) {
        val path = Path().apply {
            moveTo(this@Canvas.size.width * 0.2f, 0f)
            lineTo(this@Canvas.size.width, this@Canvas.size.height / 2f)
            lineTo(this@Canvas.size.width * 0.2f, this@Canvas.size.height)
            close()
        }
        drawPath(path = path, color = Color(0xFF111111), style = Fill)
    }
}

/**
 * Decode to target size.
 *
 * The same approach as the chat page `ImageGroupBubble.loadScaled`:
 * `×2` leaves a margin for high-density screens, but **does not decode according to the original image** - the Mark page may display more than a dozen items at a time,
 * Decoding the original image (4K photo ≈ 30MB) will directly OOM.
 */
private suspend fun loadScaled(
    appContext: Context,
    source: String,
    width: Dp,
    height: Dp,
): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val density = appContext.resources.displayMetrics.density
        val px = (width.value * density).toInt() * 2
        val py = (height.value * density).toInt() * 2
        Glide.with(appContext)
            .asBitmap()
            .load(source)
            .submit(px, py)
            .get()
    }.getOrNull()
}

/** Video duration `m:ss`. Display `0:00` for 0 seconds, and do not display empty strings (empty subscripts are even weirder).*/
private fun formatDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val m = safe / 60
    val s = safe % 60
    return "%d:%02d".format(m, s)
}
