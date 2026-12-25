/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.composer

/**
 * Four mutually exclusive forms of input area.
 *
 * ## Align old project `InputState`
 *
 * Old project `chatkit-ui/.../view/input/InputState.java`:
 * ```java
 * public enum InputState { none, voice, input, emoji, more, aiHelper }
 * ```
 * `aiHelper` (AI assistant) does not perform the cropping list according to v4, `voice` is expressed separately with [RecordState]
 * (Recording is an independent state machine, with sub-states such as "cancellation pending" and "duration too short").
 *
 * So the mutually exclusive relationship of this project is **choose one of three + recording**:
 *
 * ```
 * Idle ←→ Emoji point emoticon key
 *   ↕ ↕
 * Input More click the plus sign key
 * ```
 *
 * ## Why it must be one state instead of two Boolean
 *
 * When using two `attachExpanded` / `emojiExpanded` boolean values,
 * Requires **manual maintenance of mutexes** at each switch point (`if (a) b = false`).
 * If there are too many switching points, there will inevitably be leakage - the manifestation of leakage is "two panels are expanded at the same time, squeezing out the message area".
 *
 * The sealed class excludes the illegal state of "simultaneous expansion" from the type perspective.
 *
 * ## Semantics of keyboard retraction
 *
 * The old project `MessageBottomLayout` uses `OnGlobalLayoutListener` to monitor the keyboard:
 * ```java
 * if (keyboard display && state != InputState.input) {
 *     hideCurrentInput(); // Hide the current panel
 *     updateState(InputState.input);
 * }
 * ```
 * That is to say: **When any panel is expanded, the user clicks on the input box to play the keyboard → the panel must be collapsed**.
 * [Input] is used here to express this status.
 */
enum class InputPanelState {
    /** will not be expanded, and the keyboard will not play*/
    Idle,

    /** Input box focus, keyboard pop-up*/
    Input,

    /** Expand the expression panel (retract the keyboard)*/
    Emoji,

    /** More panels expanded (keyboard collapsed)*/
    More,
}
