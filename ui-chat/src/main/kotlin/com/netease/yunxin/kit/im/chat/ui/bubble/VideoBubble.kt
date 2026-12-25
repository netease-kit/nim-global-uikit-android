/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.bubble

import android.media.MediaMetadataRetriever
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.util.formatDurationClock
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier

/**
 * Video message bubbles.
 *
 * ## Structure (same family as picture bubble)
 *
 * ```
 * ┌────────────────────┐
 * │ │ 200×112 thumbnail (16:9 crop)
 * │ ▶ │ Center 44 play button
 * │ 0:15 │ Lower right corner duration
 * └────────────────────┘
 * ```
 *
 * ## Where do the thumbnails come from (choose one from three, sorted by reliability)
 *
 * 1. **First frame of local video**: `MediaMetadataRetriever.getFrameAtTime(0)`
 * 2. Server-side screenshot of the remote video (not provided by the SDK, but provided when business upload is required)
 * 3. None → Display dark placeholder block + play button (**cannot display "not supported"**)
 *
 * The implementation is 1 and 3. The second type requires the cooperation of the server and is beyond the scope of the client.
 *
 * ## Why take the first frame instead of the middle frame?
 *
 * The content of the middle frame is more "representative", but to get the middle frame, you must first read the duration,
 * Seek again, it is obviously slower on low-end machines (measured first frame < 100ms, middle frame 300ms+).
 * This gap will accumulate into lag when the list is scrolled.
 *
 * @param content video content
 * @param onPlayClick Click to play
 */
@Composable
fun VideoBubble(
    content: Content.Video,
    modifier: Modifier = Modifier,
    onPlayClick: (() -> Unit)? = null,
) {
    val m = ChatMetrics.VideoBubble
    val context = LocalContext.current

    // Prioritize the local path (the one just sent has not been uploaded yet), otherwise use the URL
    val source = content.path.ifBlank { content.url }

    var thumbnail by remember(source) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(source) {
        if (source.isBlank()) return@LaunchedEffect
        thumbnail = withContext(Dispatchers.IO) { extractFirstFrame(source) }
    }

    Box(
        modifier = modifier
            .size(width = m.WIDTH, height = m.HEIGHT)
            .clip(RoundedCornerShape(m.CORNER))
            // Before the thumbnail came out, there was this dark background—it was also a visual cue for the “video”
            .background(NIMTheme.colors.bubbleImagePlaceholder)

    ) {
        thumbnail?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }

        PlayButton(
            modifier = Modifier.align(Alignment.Center),
        )

        DurationBadge(
            durationMs = content.durationMs,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(m.DURATION_MARGIN),
        )
    }
}

/**
 * Central play button: translucent black circle + white triangle.
 *
 * Semi-transparent instead of solid color because the thumbnail content is unpredictable——
 * Pure white circles will appear blurry on light-colored images. Black 40% is visible on both dark and light backgrounds.
 */
@Composable
private fun PlayButton(modifier: Modifier = Modifier) {
    val m = ChatMetrics.VideoBubble
    Box(
        modifier = modifier
            .size(m.PLAY_SIZE)
            .background(Color.Black.copy(alpha = PLAY_BG_ALPHA), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(m.PLAY_TRIANGLE_SIZE)) {
            val path = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, size.height / 2)
                lineTo(0f, size.height)
                close()
            }
            drawPath(path = path, color = Color.White)
        }
    }
}

/** Duration label in the lower right corner: `0:15`*/
@Composable
private fun DurationBadge(durationMs: Long, modifier: Modifier = Modifier) {
    val m = ChatMetrics.VideoBubble
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(BADGE_CORNER))
            .background(Color.Black.copy(alpha = PLAY_BG_ALPHA))
            .padding(horizontal = m.DURATION_PADDING_H, vertical = m.DURATION_PADDING_V),
    ) {
        Text(
            text = formatDurationClock(durationMs),
            color = Color.White,
            fontSize = m.DURATION_FONT_SIZE.sp,
        )
    }
}

/**
 * Get the first frame of the video.
 *
 * Returns null on failure (the caller degenerates into a solid color placeholder), **no exception**——
 * Video file corruption and unsupported encoding will all happen here, and crashing the entire page is not worth it.
 */
private fun extractFirstFrame(source: String): ImageBitmap? = runCatching {
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(source)
        // timeUs = 0: first frame. Using -1 will return null on some models.
        retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?.asImageBitmap()
    } finally {
        // API 21 does not have close(), only release()
        retriever.release()
    }
}.getOrNull()

/** Black background opacity of play button and duration label*/
private const val PLAY_BG_ALPHA = 0.5f

/** Duration label rounded corners*/
private val BADGE_CORNER = 4.dp
