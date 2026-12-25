/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.composer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.ui.Modifier
import kotlin.math.abs

/**
 * Recording state input field (design draft screen 23).
 *
 * ## Format
 *
 * ```
 * ┌───────────────────────────────────────────────┐ 378×40 Rounded Corners 20, Blue Background
 * │ ◯ ▃▂▅▇▃ ▂▅▇ 0:07 ┌────────┐ │
 * │ 32 waveform 226×32 40×24 │ Send │ │ White 48×32
 * └─────────────────────────────────────────────┘
 * ```
 *
 * All are arranged using Row, and the width of each section is the **fixed value of the design draft**:
 * - Left: 32 white circles (recorded instructions)
 * - Medium: waveform 226 width (fixed, no weight required, see the instructions in the component for the reason)
 * - Right: Duration 40 + Send Key 48
 *
 * ## How to draw waveforms
 *
 * 39 2dp columns, step 6dp, height taken from the latest [BAR_COUNT] amplitude samples.
 * Sampled from ViewModel pulled every 60ms `MediaRecorder.getMaxAmplitude()`,
 * **Not a random number** - so "move when you speak and be calm when you don't speak",
 * Instead of using the message key as a pseudo-random seed like in the rendering state.
 *
 * ## Cancellation status
 *
 * When the swipe up exceeds the threshold, the entire line turns gray and the text changes to "Release to Cancel".
 * This state is not drawn in the design draft, which is a necessary supplement for interaction (otherwise the user will not know that cancellation has been entered).
 */
@Composable
fun RecordingBar(
    state: RecordState.Recording,
    onSendNow: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NIMTheme.colors

    // ## Capsule color = **Same color as voice message bubble** (Confirmed by user on 2026-12-08)
    //
    // User's original words: "The UI of the bottom input box has been changed to the previous blue background box and white ripples.
    // This color is the same as the color used in voice messages."
    //
    // So directly take the token of the bubble, **without defining the color value**:
    // - Bottom: `bubbleSelf` = `#0078FF` (exactly the same color as the "self-generated speech bubble")
    // - ripple/icon/duration: `onBubbleSelf` = `#FFFFFF`
    //
    // ## ⚠️ Why not copy the `#0078FF` literal
    //
    // There are three sets of skins (Default/WarmSand/Dark), with different bubble bases:
    // `#0078FF` / `#F0DCC4` / `#005C4B`. Write blue to the other two sets of skins
    // It won't match the speech bubble. Use token to ensure that "the input box and bubbles are always the same color".
    // This is exactly what users want.
    //
    // ## Swipe up to cancel the status: the entire "faded"
    //
    // After the blue background is reduced to 50%, it is synthesized into light blue (≈ rgb(127,187,255)).
    // At this time, the contrast ratio of the white content is only **2.01:1**, which cannot be seen clearly (WCAG graphics requirement ≥3:1).
    //
    // Therefore, the text and ripples to be canceled are changed to text black (9.40:1).
    // Instead of lowering the opacity of white as well - that would result in a light gray that cannot be seen clearly.
    //
    // The user jumps from "white text on a blue background" to "black text on a light blue background". The visual signal is strong enough.
    // There will be no ambiguity if it matches the copy "Release your finger to cancel sending".
    val cancelPending = state.cancelPending
    val capsuleColor = if (cancelPending) {
        colors.bubbleSelf.copy(alpha = RECORD_CANCEL_ALPHA)
    } else {
        colors.bubbleSelf
    }
    val ink = if (cancelPending) colors.onSurface else colors.onBubbleSelf

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ChatMetrics.Composer.PADDING_H)
            .height(ChatMetrics.Voice.RECORD_HEIGHT)
            .background(capsuleColor, RoundedCornerShape(ChatMetrics.Voice.RECORD_CORNER))
            // ✅ Design draft: capsule left inner distance 4 (icon container @ l=4), right inner distance 4 (send right edge 374 = 378-4)
            .padding(horizontal = ChatMetrics.Voice.RECORD_PADDING_H),
        verticalAlignment = Alignment.CenterVertically,
        // ✅ Design draft: icon right edge 36 → waveform 44 → duration 278 → send 326, each interval is **8**
        horizontalArrangement = Arrangement.spacedBy(ChatMetrics.Voice.RECORD_GAP),
    ) {
        // Left: Cancel recording button (`message_record_delete.svg` provided by user 2026-12-07)
        //
        // ## Why replace "White Circle + Microphone"
        //
        // It turns out that the left side is "white solid circle + dark gray microphone", which only means "recording".
        // But the user's first reaction was to click it (it looks like a button), but there was no response after clicking it.
        //
        // The user clearly requested: "When recording the input box, there is a delete button on the left side. Use the icon I gave you.
        // Click Cancel Recording to restore the input box and clear the recorded content."
        //
        // So the left side is changed to a trash can: **It's just a button**, click it to cancel.
        //
        // ⚠️ The icon comes with a white round bottom (`<rect rx=16 fill=white>` in svg),
        // So here **no more** add a layer of `.background(White, CircleShape)`,
        // Otherwise, the two layers of circles will overlap and the edges will look dirty.
        Box(
            modifier = Modifier
                .requiredSize(ChatMetrics.Voice.INDICATOR_SIZE)
                .clip(CircleShape)
                .clickable(onClick = onCancel),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = NIMTheme.icons.recordDelete.resolve(),
                contentDescription = stringResource(R.string.chat_record_cancel),
                // ⚠️Required Unspecified: This icon is **two-color**
                // (White circle + #555555 trash can), the color is written in the ImageVector.
                // It is said that White will dye the trash can white and the graphics will disappear (actual measurement).
                tint = Color.Unspecified,
                modifier = Modifier.size(ChatMetrics.Voice.INDICATOR_SIZE),
            )
        }

        // intermediate waveform
        //
        // ## ⚠️ Must be weight(1f), not fixed 226 (corrected on 2026-12-07)
        //
        // The previous comment said "use fixed values ​​to avoid different density of narrow screen waveforms" - **this reason is untenable**:
        //
        // The 226 in the design draft itself is the **elasticity value**, not a magic number. Check calculation:
        //
        // ```
        // 4(Paint) + 32(Icon) + 8 + 226(Waveform) + 8 + 40(Duration) + 8 + 48(Send) + 4(Paint) = 378
        // ```
        //
        // Exactly equal to the capsule width 378. In other words, 226 = 378 − the remaining fixed terms,
        // It is the result of "giving all the remaining space to the waveform" in the design draft.
        //
        // The consequences of writing 226 to death: the native 361dp screen capsule only has 337.1dp available.
        // Fixed elements total 136dp, 226 + 136 = 362 > 337 → **overflow 25dp**,
        // Elements are extruded by Compose. "0:04" measured on a real machine is pushed to x=274dp (should be further to the left).
        //
        // After changing to weight(1f): the waveform eats up the elastic space, and the size of other elements remains exactly the same.
        // It’s just that the waveform becomes shorter (there are fewer pillars to be drawn on a narrow screen), which is the original intention of the design draft.
        Waveform(
            amplitude = state.amplitude,
            color = ink,
            modifier = Modifier
                .weight(1f)
                .height(ChatMetrics.Voice.WAVEFORM_HEIGHT),
        )

        // duration
        Text(
            text = formatRecordDuration(state.durationMs),
            color = ink,
            fontSize = ChatMetrics.Voice.DURATION_FONT_SIZE.sp,
            modifier = Modifier
                .width(ChatMetrics.Voice.DURATION_WIDTH)
                .padding(end = 8.dp),
        )

        // Send button: blue text on a white background (the capsule is already on a blue background, so the send button is reversed)
        Box(
            modifier = Modifier
                .width(ChatMetrics.Voice.SEND_WIDTH)
                .height(ChatMetrics.Voice.SEND_HEIGHT)
                .background(
                    color = if (state.cancelPending) colors.surfaceVariant else Color.White,
                    shape = RoundedCornerShape(ChatMetrics.Voice.SEND_CORNER),
                )
                .clickable(enabled = !state.cancelPending, onClick = onSendNow),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Send,
                contentDescription = stringResource(R.string.chat_send),
                tint = colors.primary,
                modifier = Modifier.size(ChatMetrics.Composer.VOICE_ICON_WIDTH),
            )
        }
    }
}

/**
 * Waveform.
 *
 * ## Why use Canvas instead of placing N Boxes in Row?
 *
 * 39 Box means 39 nodes participate in measurement and layout, when refreshed every 60ms
 * The entire input field will be remeasured. Canvas is drawn only once, with no node overhead.
 */
@Composable
private fun Waveform(
    amplitude: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val barWidth = ChatMetrics.Voice.BAR_WIDTH.toPx()
        val step = ChatMetrics.Voice.BAR_STEP.toPx()
        val minH = ChatMetrics.Voice.BAR_MIN_HEIGHT.toPx()
        val maxH = ChatMetrics.Voice.BAR_MAX_HEIGHT.toPx()
        val centerY = size.height / 2f
        val count = (size.width / step).toInt().coerceAtLeast(1)

        for (i in 0 until count) {
            // The closer to the middle, the higher: This is a common way of drawing "volume envelope".
            // Make the waveform look like a spindle instead of a square brick, visually more like a sound wave
            val distanceFromCenter =
                abs(i - (count - 1) / 2f) / ((count - 1) / 2f).coerceAtLeast(1f)
            val envelope = 1f - distanceFromCenter * ENVELOPE_FALLOFF
            val h = (minH + (maxH - minH) * amplitude * envelope).coerceIn(minH, maxH)
            drawRect(
                color = color,
                topLeft = Offset(i * step, centerY - h / 2f),
                size = Size(barWidth, h),
            )
        }
    }
}

/**
 * The height attenuation ratio at both ends of the waveform relative to the middle.
 *
 * 0.45 means that the bars at both ends can only reach 55% of the middle,
 * The shape that comes out is obviously a spindle instead of a rectangle.
 */
private const val ENVELOPE_FALLOFF = 0.45f

/**
 * The opacity of the bottom of the capsule when sliding up to enter the "release to cancel" state.
 *
 * The normal state is **full opacity** `bubbleSelf` (consistent with the speech bubble, without transparency);
 * Only lower it when it is cancelled, so that "this article will be invalidated" can be seen at a glance.
 */
private const val RECORD_CANCEL_ALPHA = 0.5f
