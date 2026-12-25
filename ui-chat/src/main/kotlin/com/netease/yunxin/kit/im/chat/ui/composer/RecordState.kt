/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.composer

/**
 * UI status of voice recording.
 *
 * ## Why is it a sealed class instead of `isRecording: Boolean`
 *
 * There are four **mutually exclusive** states during the recording process, and the input fields in each state look different:
 *
 * | Status | Input field |
 * | --- | --- |
 * | [Idle] | Normal input capsule (gray background) |
 * | [Recording] | Blue capsule + waveform + duration + white send button |
 * | [CancelPending] | Same as above, but prompts "Release to cancel" |
 * | [TooShort] | Same as above, grayed out, prompting "Talk time is too short" |
 *
 * Using Boolean values, "cancel pending" and "recording too short" cannot be expressed——
 * You can only add two more Boolean, and then combine 8 states, 4 of which are illegal.
 */
sealed interface RecordState {

    /** Not recording*/
    data object Idle : RecordState

    /**
     * Recording in progress.
     *
     * @param durationMs Recorded duration (milliseconds)
     * @param amplitude current amplitude 0..1, driving waveform
     * @param cancelPending If the finger slides up to exceed the threshold, release it to cancel.
     */
    data class Recording(
        val durationMs: Long,
        val amplitude: Float = 0f,
        val cancelPending: Boolean = false,
    ) : RecordState

    /**
     * Recording is not available (microphone is occupied/permission denied).
     *
     * A separate state instead of directly returning to Idle: if the silence fails when the user presses and hold,
     * You may think "the button is broken" and you need to tell him clearly why.
     */
    data object Unavailable : RecordState
}

/** Duration display format: `0:07` / `1:23`. Consistent with `0:07` of Design Draft Screen 24*/
fun formatRecordDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
