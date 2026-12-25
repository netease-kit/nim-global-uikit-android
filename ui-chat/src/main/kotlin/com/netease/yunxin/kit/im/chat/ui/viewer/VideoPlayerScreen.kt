/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.viewer

import android.view.SurfaceView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.util.formatDurationClock
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import com.netease.yunxin.kit.im.chat.ui.media.displayAspectRatio
import kotlinx.coroutines.delay

/**
 * Full-screen video playback page (single video, user confirmation: multi-video switching is not supported).
 *
 * ## Format (Design Draft 413:5087)
 *
 * ```
 * ┌──────────────────────────────────────┐
 * │ ← ↗ ↓ │ Top bar 60, white gradient (413:5097)
 * │ Video screen │ SurfaceView covered (413:5138)
 * │ ▶ ━━━━━━━━●───── 0:25 │ Control strip 378×48 (413:5129)
 * └───────────────────────────────────────┘
 * ```
 *
 * ## Why use AndroidView + SurfaceView instead of Compose's player
 *
 * Compose does not have a built-in video rendering component. `AndroidView` packages a `SurfaceView`
 * Handing it over to `MediaPlayer.setDisplay()` is the most direct path (old projects also do this).
 * You can get `PlayerView` by citing media3, but it requires 2MB more dependencies and the business behavior needs to be learned again.
 *
 * ## The behavior of automatic hiding of controls
 *
 * Click on the screen → switch the control between visible and hidden; it will automatically hide if there is no operation for 3 seconds during playback;
 * **Do not automatically hide when paused**——The user is looking for the progress bar in the paused state.
 * This is when hiding controls is most annoying.
 *
 * @param video video content
 * @param onDismiss close
 */
@Composable
fun VideoPlayerScreen(
    video: Content.Video,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onForward: () -> Unit = {},
    onSave: (Content.Video) -> Unit = {},
) {
    BackHandler { onDismiss() }
    val tb = ChatMetrics.ViewerTopBar
    // The video screen (SurfaceView) fills the stage; the basic color is only visible for the moment before the video is drawn.
    // Design Draft 413:5087 The root node is filled with pure white to keep it consistent.
    Box(modifier = modifier.fillMaxSize().background(Color.White)) {
        // The host of the full-screen floating layer does not consume the system bar inset, and the viewer is responsible for the safe area:
        // The top bar must be below the status bar, and the bottom control bar must avoid the gesture navigation/notch area.
        Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            // The display area and the picture page have the same set of boundaries (user confirmation: the display areas on the two pages are unified,
            // Do not cross the top bar/status bar): below the top bar and above the bottom spacing.
            VideoPage(
                video = video,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = ChatMetrics.ImageViewer.CONTENT_TOP_INSET,
                        bottom = ChatMetrics.ImageViewer.CONTENT_BOTTOM_INSET,
                    ),
            )
            // Top bar (413:5097): White linear gradient (white 100% → white 80% @70% → transparent @90%) + 4dp background blur.
            // Icon Dark #111111: Design Draft 413:5100 Union Close X /413:5114 Forward /413:5121 Download
            // All dark fills - the white gradient of the top bar provides contrast.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(tb.HEIGHT)
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.White,
                                0.7f to Color.White.copy(alpha = 0.8f),
                                0.9f to Color.Transparent,
                            ),
                        ),
                    )
                    .padding(horizontal = tb.PADDING_H, vertical = tb.PADDING_V),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MediaCloseButton(onClick = onDismiss)
                Row(horizontalArrangement = Arrangement.spacedBy(tb.ACTION_GAP)) {
                    MediaActionButton(
                        iconRes = R.drawable.nim_ic_media_share,
                        contentDescription = stringResource(R.string.chat_action_forward),
                        onClick = onForward,
                    )
                    MediaActionButton(
                        iconRes = R.drawable.nim_ic_media_download,
                        contentDescription = stringResource(R.string.chat_video_save),
                        onClick = { onSave(video) },
                    )
                }
            }
        }
    }
}

/**
 * Video screen + control bar.
 *
 * ## Screen size: Same rules as message bubbles (confirmed by user 2026-12-15)
 *
 * `displayAspectRatio()` (real aspect ratio, unknown fallback 16:9) unwraps FIT stage within window -
 * No longer stretch SurfaceView in full screen (stretching will deform the picture, 413:5132 is also a proportional frame).
 *
 * ## Player life cycle
 *
 * `VideoPlayerState` holds `MediaPlayer`; automatically prepares and plays when entering the page,
 * `DisposableEffect` is released on exit to prevent decoder leaks.
 */
@Composable
private fun VideoPage(video: Content.Video, modifier: Modifier = Modifier) {
    val m = ChatMetrics.VideoPlayer
    val scope = rememberCoroutineScope()
    val state = remember { VideoPlayerState() }
    var controlsVisible by remember { mutableStateOf(true) }
    var retryKey by remember { mutableIntStateOf(0) }
    val source = video.path.ifBlank { video.url }

    LaunchedEffect(source, retryKey) {
        state.retry(source, video.durationMs, scope)
    }

    DisposableEffect(Unit) {
        onDispose { state.release() }
    }

    // No operation for 3 seconds during playback → Hide controls. Do not hide when paused/finished playing
    LaunchedEffect(controlsVisible, state.isPlaying, state.isCompleted) {
        if (!controlsVisible || !state.isPlaying) return@LaunchedEffect
        delay(m.CONTROLS_AUTO_HIDE_MS)
        if (state.isPlaying) controlsVisible = false
    }

    Box(
        modifier = modifier
            // No black background: Design Draft 413:5087 The page has a white background, and the white space outside the screen area should show through.
            // The black window bottom left behind before is the direct cause of "black borders around the video" (not a player problem)——
            // SurfaceView only goes black for a moment before the first frame is synthesized, and after the screen comes out, it is the video itself.
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
            ) { controlsVisible = !controlsVisible },
    ) {
        // Screen stage: Same as the width and height rules of message bubbles
        MediaStage(
            aspectRatio = video.displayAspectRatio(),
            modifier = Modifier.fillMaxSize(),
        ) {
            VideoSurface(state = state, modifier = Modifier.fillMaxSize())

            // Black block occlusion before the first frame: SurfaceView decodes the first frame after the surface is created
            // Shows black before reaching (system composition behavior, cannot be eliminated from SurfaceView side).
            // prepare successfully = the player has obtained the renderable data, and subsequent frames are continued by the decoder
            // On the screen; now remove the white mask, the user will see "white → screen" instead of
            // "White → Black → Screen".
            if (shouldShowVideoLoading(state.isPrepared, state.isBuffering, state.hasError)) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Color(0xFF111111))
                }
            }
        }

        if (state.hasError) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // White background page (413:5087), error copy and picture page error state in the same dark color #111111
                Text(
                    text = stringResource(R.string.chat_video_play_failed),
                    color = Color(0xFF111111),
                    fontSize = 14.sp,
                )
                TextButton(onClick = { retryKey++ }) {
                    Text(stringResource(R.string.chat_media_retry), color = Color(0xFF111111))
                }
            }
        }

        // Bottom control bar (413:5129): 378×48 rounded corners 4 dark bars, automatically hidden for 3 seconds during playback
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            BottomControls(
                state = state,
                onTogglePlay = { state.togglePlay() },
                onSeek = { state.seekTo(it) },
            )
        }
    }
}

/** The loading indication is displayed when the video is being prepared or buffered; the error state is taken over by the error message.*/
internal fun shouldShowVideoLoading(
    isPrepared: Boolean,
    isBuffering: Boolean,
    hasError: Boolean,
): Boolean = !hasError && (!isPrepared || isBuffering)

/**
 * Video rendering surface.
 *
 * ## Why use `SurfaceView` instead of `TextureView`
 *
 * `SurfaceView` has an independent drawing layer, and the decoded frames are directly synthesized onto the screen.
 * Drawing process without View - CPU usage is significantly lower during 1080p playback.
 * `TextureView` is more flexible (can do transformation animation) but its performance is not as good.
 * Those animations are not required for full screen playback.
 */
@Composable
private fun VideoSurface(
    state: VideoPlayerState,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            SurfaceView(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                // Hand the surface to the player; holder readiness is asynchronous,
                // But MediaPlayer.setDisplay internally waits
                state.attachSurface(holder)
            }
        },
    )
}

/**
 * Bottom control bar (design draft 413:5130): rounded corners 4 dark bars,
 * Play Key 32 + Progress Area + Time Text 15sp Semibold White.
 */
@Composable
private fun BottomControls(
    state: VideoPlayerState,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    val m = ChatMetrics.VideoPlayer
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = m.CONTROLS_PADDING_H)
            .height(m.CONTROLS_HEIGHT)
            .background(
                color = Color.Black.copy(alpha = m.CONTROLS_SCRIM_ALPHA),
                shape = RoundedCornerShape(m.CONTROLS_CORNER),
            )
            .padding(horizontal = m.CONTROLS_ITEM_GAP),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(m.CONTROLS_ITEM_GAP),
    ) {
        Box(
            modifier = Modifier
                .size(m.PLAY_BUTTON_SIZE)
                .clickable(onClick = onTogglePlay),
            contentAlignment = Alignment.Center,
        ) {
            // The pause icon (two vertical bars) is not in the material-icons core library.
            // Belongs to the extended package. It’s not worth it to import 2MB of dependencies for an icon, use Canvas to draw it.
            if (state.isPlaying) {
                PauseGlyph(
                    color = Color.White,
                    modifier = Modifier.size(m.PLAY_ICON_SIZE),
                )
            } else if (state.isCompleted) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.chat_video_replay),
                    tint = Color.White,
                    modifier = Modifier.size(m.PLAY_ICON_SIZE),
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = stringResource(R.string.chat_video_play),
                    tint = Color.White,
                    modifier = Modifier.size(m.PLAY_ICON_SIZE),
                )
            }
        }

        VideoProgress(
            positionMs = state.positionMs,
            durationMs = state.durationMs,
            bufferedPercent = state.bufferedPercent,
            onSeek = onSeek,
            modifier = Modifier.weight(1f),
        )

        Text(
            text = formatDurationClock(state.positionMs),
            color = Color.White,
            fontSize = m.TIME_FONT_SIZE.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * Clickable and draggable progress bar.
 *
 * Design draft 413:5133/413:5134: white line stroke 6 opacity 0.8 + white dot 19.5.
 */
@Composable
private fun VideoProgress(
    positionMs: Long,
    durationMs: Long,
    bufferedPercent: Float,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val m = ChatMetrics.VideoPlayer
    val played = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f

    Box(
        modifier = modifier
            .height(m.PROGRESS_TOUCH_HEIGHT)
            // Click/drag to position. Use pointerInput instead of Slider:
            // Slider comes with a 48dp height and handle style, which does not match the thin lines here.
            .pointerInput(durationMs) {
                detectTapGestures { offset ->
                    if (durationMs <= 0) return@detectTapGestures
                    onSeek((offset.x / size.width * durationMs).toLong())
                }
            }
            .pointerInput(durationMs) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        if (durationMs > 0) {
                            onSeek((offset.x / size.width * durationMs).toLong())
                        }
                    },
                ) { change, _ ->
                    if (durationMs > 0) {
                        onSeek((change.position.x / size.width * durationMs).toLong())
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        // Orbital: white opacity 0.8 (Draft 413:5134)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(m.PROGRESS_HEIGHT)
                .background(
                    color = Color.White.copy(alpha = PROGRESS_TRACK_ALPHA),
                    shape = RoundedCornerShape(m.PROGRESS_CORNER),
                ),
        )
        // Buffered
        Box(
            modifier = Modifier
                .fillMaxWidth(bufferedPercent.coerceIn(0f, 1f))
                .height(m.PROGRESS_HEIGHT)
                .background(
                    color = Color.White.copy(alpha = BUFFERED_ALPHA),
                    shape = RoundedCornerShape(m.PROGRESS_CORNER),
                ),
        )
        // Progress Dot (413:5133): White 19.5, center moves with progress.
        // Outer layer fillMaxWidth(fraction): width = progress ratio → its right edge is the center position of the dot;
        // The inner circle points are then shifted to the right by half a diameter, so that the "center" is aligned with the proportion point.
        if (durationMs > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = -m.PROGRESS_THUMB_SIZE / 2)
                    .fillMaxWidth(0f.coerceAtLeast(played).coerceAtMost(1f)),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .offset(x = 0.dp)
                        .size(m.PROGRESS_THUMB_SIZE)
                        .background(Color.White, CircleShape),
                )
            }
        }
    }
}

/**
 * Pause icon: two vertical bars.
 *
 * The material-icons core library only has PlayArrow/Refresh, but no Pause
 * (Pause belongs to extended package). It is not cost-effective to add 2MB dependencies for an icon, Canvas drawing.
 */
@Composable
private fun PauseGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val barWidth = size.width * 0.28f
        val gap = size.width * 0.16f
        val left = (size.width - barWidth * 2 - gap) / 2f
        drawRect(color, topLeft = Offset(left, 0f), size = Size(barWidth, size.height))
        drawRect(
            color,
            topLeft = Offset(left + barWidth + gap, 0f),
            size = Size(barWidth, size.height),
        )
    }
}

/** Progress bar track opacity. Design Draft 413:5134 White opacity 0.8*/
private const val PROGRESS_TRACK_ALPHA = 0.8f

/** Buffered segment opacity*/
private const val BUFFERED_ALPHA = 0.5f
