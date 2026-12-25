/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.bubble

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.material3.Icon
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.util.formatDurationClock
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import kotlin.math.roundToInt
import androidx.compose.ui.Modifier
import kotlin.math.abs

/**
 * Voice message bubbles.
 *
 * ## Layout (✅ Design Draft "Screen 04" `b-voice`)
 *
 * ```
 * ┌─────────────────────────────────────┐ Height 48, rounded corners 20/20/4/20
 * │ ▶ ▃▂▅▇▃ ▂▅▇ 0:07 │ padding 0-12, gap 8
 * └───────────────────────────────────────┘
 *   32 wave post 2 wide / gap 4 12sp
 * ```
 *
 * The width **changes over time**, see [ChatMetrics.Media.audioWidth] for rules.
 *
 * ## Where does the wave column height come from?
 *
 * ⚠️ The design draft writes down the heights of the 35 columns one by one (`10,6,4,18,...`),
 * But that's because of the schematic picture. The amplitude of the real speech can only be obtained by decoding the audio.
 *
 * Audio is not parsed now (too expensive: decoding the entire PCM segment also takes up memory),
 * Use **stable pseudo-random** generation instead: the same `seed` (message id) will always get the same string of bar heights.
 *
 * Why it must be stable: If each reorganization is random, the waveform will keep jumping during playback.
 * Looks like signal confusion. Using the message id as the seed is fixed.
 *
 * When you need to connect the real waveform later, just change this function to "read the amplitude array in AudioContent".
 * The component itself does not need to be modified.
 *
 * ## How to get the number of bars?
 *
 * Determined by available width: `(width - play button - duration - gaps everywhere) / (column width + column spacing)`.
 * The width of 327 in the design draft is 35 strands, and the width of 278 is 26 strands. The actual measurement is consistent with this algorithm.
 */
@Composable
fun AudioBubble(
    durationMs: Long,
    /** Stable seed, using message key. The waveform of the same message must be the same every time*/
    seed: String,
    /** Who sent it: You → the play button is on the right; the other party → the play button is on the left*/
    isSelf: Boolean,
    modifier: Modifier = Modifier,
    /**
     * Whether it is playing.
     *
     * Driven by `playingAudioKey` of ViewModel: there is only one key in the whole page,
     * The bubble only determines "whether it's me". This eliminates the need for bubbles to listen to play events themselves.
     */
    isPlaying: Boolean = false,
    /** Click to play/stop; null means it cannot be clicked (if the audio source has not been obtained yet)*/
    onPlayClick: (() -> Unit)? = null,
    /** Current playback time (milliseconds), provided by the player progress stream; 0 if not played*/
    playbackMs: Long = 0L,
) {
    // Width uses fixed UI constants (AUDIO_MIN_WIDTH / AUDIO_MAX_WIDTH),
    // No more dynamic calculations based on screen width or ratio.
    val width = ChatMetrics.Media.audioWidth(durationMs)
    // Keep the same format as other duration subscripts in the message list: truncated to seconds, `m:ss`.
    val timeText = formatDurationClock(durationMs)
    val currentText = if (isPlaying) {
        // The playing time is based on the "played seconds rounded up". After clicking, it will immediately display 0:01 and advance by the second.
        val elapsedSeconds = ((playbackMs.coerceAtLeast(1L) + 999L) / 1000L)
        formatDurationClock((elapsedSeconds * 1000L).coerceAtMost(durationMs))
    } else null

    Row(
        modifier = modifier
            .width(width)
            .height(ChatMetrics.Media.AUDIO_HEIGHT)
            .padding(horizontal = ChatMetrics.Media.AUDIO_PADDING_H),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ChatMetrics.Media.AUDIO_GAP),
    ) {
        // ✅ The play button **is always on the far left** and the duration **is always on the far right** and does not flip with the sending direction.
        //
        // There are two voices on the design draft screen 16 (the other party's l=36, our side's l=112), verify them one by one:
        //
        // | | Bubbles | Play button | Waveform | Duration |
        // | --- | --- | --- | --- | --- |
        // | Opposite party | l=36 w=354 | l=48 → relative **12 (far left)** | l=92 → 56 | l=338 → 302 (far right) |
        // | Our side | l=112 w=278 | l=124 → relative **12 (far left)** | l=168 → 56 | l=338 → 226 (far right) |
        //
        // The playback buttons for both are on the far left. The previous implementation was
        // `if (!isSelf) play key; waveform; if (isSelf) play key`,
        // That is to say, the play button of our voice has moved to the right end - **opposite to the design draft**.
        //
        // (The original comment in the code actually says "put our play button to the left", but it's just written backwards.
        //  It is an old problem of inconsistency between comments and code. )
        PlayIcon(isSelf = isSelf, isPlaying = isPlaying)

        Waveform(
            seed = seed,
            width = width,
            timeText = currentText ?: timeText,
            isSelf = isSelf,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Waveform and duration text `m:ss` (the design draft is in the format of `0:07`)*/
@Composable
private fun Waveform(
    seed: String,
    width: Dp,
    timeText: String,
    isSelf: Boolean,
    modifier: Modifier = Modifier,
) {
    val timeWidth = estimateTimeWidth(timeText)

    // Available width of waveform = total width − padding on both sides − play button − two gaps − duration text
    val available = (
        width.value -
            ChatMetrics.Media.AUDIO_PADDING_H.value * 2 -
            ChatMetrics.Media.AUDIO_PLAY_SIZE.value -
            ChatMetrics.Media.AUDIO_GAP.value * 2 -
            timeWidth
        ).coerceAtLeast(0f)

    val barTotal = (
        ChatMetrics.Media.AUDIO_WAVE_BAR_WIDTH.value +
            ChatMetrics.Media.AUDIO_WAVE_GAP.value
        )
    val barCount = (available / barTotal).toInt().coerceAtLeast(1)

    // Waveform and play button, duration **same color** (requested by user 2026-12-07):
    // "The voice message buttons, waves and time are in white for sending, and black for receiving."
    //
    // Previously, the waveform used `audioWaveOn/Off` alone (green #4A7A62 / light green #9CC3B0),
    // The contrast ratio with the blue bubble is only 1.21:1, making it almost invisible.
    val waveColor = if (isSelf) {
        NIMTheme.colors.onBubbleSelf
    } else {
        NIMTheme.colors.onBubbleOther
    }

    // ## ⚠️ Draw with Canvas instead of Row + N Box (corrected on 2026-12-07)
    //
    // The original implementation is `Row(horizontalArrangement = spacedBy(WAVE_GAP)) { bars.forEach { Box(2dp) } }`.
    // There are two questions:
    //
    // 1. **The spacing is calculated twice**: `barCount = available / (2+4)` The spacing has been calculated,
    //    Row's `spacedBy(4)` adds N-1 4dp → the total width exceeds the available width,
    //    The last column is cut out.
    // 2. The width of Row is limited under the `weight(1f)` constraint, and the excess children will be **squeezed**,
    //    The column width is no longer exactly 2dp and looks uneven in thickness.
    //
    // Canvas draws directly step by step, without nodes or layout extrusion.
    // It is consistent with the method of recording state `RecordingBar.Waveform`.
    val bars = generateBars(seed, barCount)
    Canvas(modifier = modifier) {
        val barW = ChatMetrics.Media.AUDIO_WAVE_BAR_WIDTH.toPx()
        val step = ChatMetrics.Media.AUDIO_WAVE_GAP.toPx() + barW
        // The whole group is centered: the total number of bars accounts for (N-1)*step + barW, and the margin on both sides is half
        val totalW = (bars.size - 1) * step + barW
        val startX = (size.width - totalW) / 2f
        val centerY = size.height / 2f

        bars.forEachIndexed { index, hDp ->
            val h = hDp.toFloat()
            drawRoundRect(
                color = waveColor,
                topLeft = Offset(startX + index * step, centerY - h / 2f),
                size = Size(barW, h),
                cornerRadius = CornerRadius(1f, 1f),
            )
        }
    }

    Text(
        text = timeText,
        // ✅ Design draft screen 16/17: Voice duration `font-size: 14px`
        fontSize = ChatMetrics.Media.AUDIO_TIME_FONT_SIZE.sp,
        color = if (isSelf) {
            NIMTheme.colors.onBubbleSelf
        } else {
            NIMTheme.colors.onBubbleOther
        },
    )
}

/**
 * Play button: Double vertical bars for pause will be displayed during playback, otherwise a triangle will be displayed.
 *
 * Icons come from the `audio_message_play/pause.svg` pair of graphics provided by user 2026-12-07.
 */
@Composable
private fun PlayIcon(isSelf: Boolean, isPlaying: Boolean) {
    // The color is taken from the @Composable scope and then passed to Icon
    val tint = if (isSelf) {
        NIMTheme.colors.onBubbleSelf
    } else {
        NIMTheme.colors.onBubbleOther
    }

    // ✅ Use the paired icon (`audio_message_play/pause`) provided by user 2026-12-07,
    // No more using Canvas to draw triangles/squares by yourself.
    //
    // Two problems with the original implementation:
    // 1. Press isSelf to flip the self-drawn triangle left and right (our side faces left, the other side faces right)——
    //    The icon given by the user is a unified graphic that is fixed to the right and does not need to be flipped.
    // 2. What is drawn during playback is a square, and what the user gives is a standard pause double vertical bar.
    Icon(
        imageVector = if (isPlaying) {
            NIMTheme.icons.audioPause.resolve()
        } else {
            NIMTheme.icons.audioPlay.resolve()
        },
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(ChatMetrics.Media.AUDIO_PLAY_ICON_SIZE),
    )
}

/**
 * Estimated duration text width.
 *
 * Numbers for `12sp` are approximately 7pt per character, `m:ss` is 4 characters.
 * The reason why `TextMeasurer` is not used: this width is only used to calculate "how many waveform bars can be placed",
 * The difference of one or two pt only affects the number of columns and does not affect readability.
 * When using Measurer, you need to mention it in the Composable parameter, which increases the calling complexity.
 */
private fun estimateTimeWidth(text: String): Float = text.length * 7f

/**
 * Generate wave column height.
 *
 * ## Why use "deterministic hashing" instead of `Random()`
 *
 * `Random()` The result of each reorganization is different - play animation, switch topics, soft keyboard pop-up
 * will trigger reorganization, and the waveform will keep shaking, making it look like the signal is broken.
 *
 * Here, the hash of seed is used as the pseudo-random source, and the same message will always get the same string of values.
 *
 * ## Why does it look like there are ups and downs?
 *
 * Completely random image noise, congruent image barcode. So:
 * - base value 4 (minimum height)
 * - stack pseudo-random amplitude to 18 (maximum height)
 * - Do a little smoothing between adjacent columns, visually more like real sound waves
 */
private fun generateBars(seed: String, count: Int): List<Int> {
    val min = ChatMetrics.Media.AUDIO_WAVE_MIN_BAR.value.roundToInt()
    val max = ChatMetrics.Media.AUDIO_WAVE_MAX_BAR.value.roundToInt()
    val range = (max - min).coerceAtLeast(1)

    var state = seed.hashCode().let { if (it == 0) 1 else it }
    var previous = range / 2f
    return List(count) {
        // xorshift: faster than Random and completely deterministic
        state = state xor (state shl 13)
        state = state xor (state ushr 17)
        state = state xor (state shl 5)
        val raw = abs(state % 1000) / 1000f

        // Average with the previous one → Don’t jump too hard when adjacent
        val smoothed = (raw + previous) / 2f
        previous = smoothed
        min + (smoothed * range).roundToInt()
    }
}

/**
 * Duration formatting `m:ss`.
 *
 * Consistent with design draft `0:07`. Displays `h:mm:ss` after 60 minutes.
 *
 * Put it in a pure function instead of `@Composable` - according to the architectural specification
 * "Formatting is not done in Composable", although it is very light here,
 * But keep the rules consistent. If you add multi-language number formats in the future, you only need to change this point.
 */
/**
 * Duration formatting `m:ss`.
 *
 * ## Format: `0:07` (design draft screen 16/17 original text)
 *
 * This is the format written in the speech bubble of the design draft (`TEXT w=40 h=24 "0:07"`),
 * Display `h:mm:ss` only after 1 hour.
 *
 * ⚠️ The old project is `12s` (pure seconds), which is different from this project. Follow the design draft.
 *
 * ## Rounding: rounding, consistent with the width algorithm
 *
 * Old project `ChatAudioMessageViewHolder.updateTime`:
 * ```java
 * long seconds = Math.round((double) milliseconds / 1000);
 * if (seconds <= 0) seconds = 1; // minimum 1 second
 * ```
 *
 * Rounding must be followed here, otherwise it will fight with [ChatMetrics.Media.audioWidth]
 * ——The width algorithm uses `(durationMs + 500) / 1000` (also rounded),
 * If the display is truncated, there will be a self-contradiction that "0:04 is displayed, but the width is calculated as 5 seconds."
 *
 * The minimum value is 1 second instead of 0: the voice of 0 seconds does not exist (it takes hundreds of milliseconds to hold down and release),
 * Displaying `0:00` will make the user think the news is bad.
 *
 * Put it in a pure function instead of `@Composable` - according to the architectural specification
 * "Formatting is not done in Composable", which is also convenient for single testing.
 */
internal fun formatDuration(durationMs: Long): String {
    // Rounded to seconds, minimum 1 (consistent with old project updateTime)
    val totalSeconds = (((durationMs + 500) / 1000).coerceAtLeast(1))
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
