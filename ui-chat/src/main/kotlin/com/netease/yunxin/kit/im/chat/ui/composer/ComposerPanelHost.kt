/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.composer

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.netease.yunxin.kit.im.chat.ui.media.ChatMediaActions
import com.netease.yunxin.kit.im.chat.ui.ChatComposerArea
import com.netease.yunxin.kit.im.chat.ui.ChatViewModel
import com.netease.yunxin.kit.chatcore.message.QuotedMediaPreview
import com.netease.yunxin.kit.chatcore.message.QuotedMessage
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.AitUiState
import com.netease.yunxin.kit.im.chat.ui.common.hideSoftKeyboard

/**
 * Input area host: manages the four states of "expression / more / input / neither expansion".
 *
 * ## Why extract it separately?
 *
 * "Panel status + keyboard linkage + switching rules" is one thing, which was previously scattered in `ChatScreen`.
 * Let the function grow to 237 lines and 8 levels of nesting (codeGuard reports FunctionTooLong + DeepNesting).
 *
 * ## Switching rules (align old projects `MessageBottomLayout` / `InputState`)
 *
 * | Actions | Old Projects | Here |
 * | --- | --- | --- |
 * | Click the emoticon key (already emoji) | `emojiShow(false)` + `none` | → Idle |
 * | Click the emoticon key (yes more) | Cut emoji directly | → Emoji |
 * | Click the emoticon key (others) | Show emoji + `hideCurrentInput()` | → Emoji (close the keyboard first) |
 * | Click the plus sign | `switchMore()` Mirror | → More (close the keyboard first) |
 * | Keyboard popup | `state != input → hideCurrentInput + input` | → Input |
 * | Sliding list | `hideCurrentInput()` + `none` | → Idle |
 */
@Composable
fun ComposerPanelHost(
    vm: ChatViewModel,
    media: ChatMediaActions,
    text: String,
    reply: QuotedMessage?,
    onReplyMediaClick: (QuotedMediaPreview) -> Unit = {},
    record: RecordState,
    /** Disposal after selecting an item in more panels (determined by the caller, this component does not care about what to do)*/
    onPickAttach: (AttachAction) -> Unit,
    /**
     * External signal requiring the panel to be retracted.
     *
     * ## Why use count instead of Boolean (2026-12-08)
     *
     * Users requested that "when long pressing a message or sliding a list, the keyboard/emoticons/more are hidden".
     * These events come from **outside this component** (ChatScreen), but the panel state is inside the component.
     *
     * Using `Boolean` will degenerate into a "set true/set false" handshake protocol.
     * It will not take effect the second time when it is retracted twice in a row (long press and then slide).
     * Use **auto-increment counting**: add 1 to the number each time the external object wants to be closed, and `LaunchedEffect` will be closed when it observes the change.
     * Event semantics are naturally idempotent and will not leak.
     */
    modifier: Modifier = Modifier,
    collapseSignal: Int = 0,
    /** Group ban: Collapse the panel and display the ban input field.*/
    muted: Boolean = false,
) {
    val context = LocalContext.current

    // Panel status: Choose one of four, exclude "two panels expanded at the same time" from the type
    var panel by remember { mutableStateOf(InputPanelState.Idle) }

    // ── Group chat @ ──
    //
    // The state all comes from `ChatViewModel.ait` (AitSession).
    // Here we only do "reading UI parameters + receiving callbacks", without any business judgment.
    val aitMentions by vm.aitRanges.collectAsStateWithLifecycle()
    val aitSheetVisible by vm.aitSheetVisible.collectAsStateWithLifecycle()
    val aitCandidates by vm.aitCandidates.collectAsStateWithLifecycle()
    val aitCanAtAll by vm.aitCanAtAll.collectAsStateWithLifecycle()
    val aitLoading by vm.aitLoading.collectAsStateWithLifecycle()
    // The display name of "@everyone" must use resources (five languages). VM does not touch R, so pick it up here and pass it on.
    val atAllName = stringResource(R.string.ait_picker_all)

    // External requirements to retract: retract the panel + retract the keyboard (if the keyboard is not retracted, the panel is retracted and the keyboard is still there, which means it is confiscated)
    LaunchedEffect(collapseSignal) {
        if (collapseSignal > 0) {
            panel = InputPanelState.Idle
            hideSoftKeyboard(context)
        }
    }

    LaunchedEffect(muted) {
        if (muted) {
            panel = InputPanelState.Idle
            hideSoftKeyboard(context)
        }
    }

    // ── @ You must close the keyboard when the pop-up window appears ──
    //
    // ## Why must we explicitly collect
    //
    // The moment the user types `@`, the input box is focused and the keyboard is open.
    // The pop-up window occupies 90% of the screen (787dp), the keyboard is about 300dp, and the sum of the two is 1087dp
    // -- A full 213dp beyond the screen's 874dp.
    //
    // `ModalBottomSheet` is a floating layer covering the window. It will not grab the focus by itself, nor will it close the keyboard.
    // If you do not close it, the pop-up window will be pushed up by the keyboard, and the top 213dp (title + search box) will be pushed out of the screen.
    // The user can only see half of the member list and has no idea what kind of pop-up window this is.
    //
    // ## Why does **not** automatically pop back to the keyboard after closing the pop-up window?
    //
    // After the user selects a person, his next step is to "continue typing", but:
    // - If he wants to select another person (consecutive @), the automatic keyboard will cover the pop-up window and flash back and forth.
    // - If he just clicks on and off (gives up), automatically playing the keyboard is an imposed interruption
    //
    // Simply click on the input box manually and it will pop back, which is very cost-effective. So here we only do "collection" and not "bounce".
    LaunchedEffect(aitSheetVisible) {
        if (aitSheetVisible) {
            panel = InputPanelState.Idle
            hideSoftKeyboard(context)
        }
    }

    Column(modifier = modifier) {
        ChatComposerArea(
            text = text,
            reply = reply,
            record = record,
            media = media,
            muted = muted,
            attachExpanded = panel == InputPanelState.More,
            emojiExpanded = panel == InputPanelState.Emoji,
            onTextChange = vm::onInputChange,
            onSend = vm::sendText,
            onCancelRecording = { vm.stopRecording(cancel = true) },
            onSendNow = { vm.stopRecording() },
            onCancelReply = vm::cancelReply,
            onReplyMediaClick = onReplyMediaClick,
            onToggleAttach = {
                panel = if (panel == InputPanelState.More) {
                    InputPanelState.Idle
                } else {
                    InputPanelState.More
                }
                hideSoftKeyboard(context)
            },
            onPickAttach = { action ->
                panel = InputPanelState.Idle
                onPickAttach(action)
            },
            onToggleEmoji = {
                panel = if (panel == InputPanelState.Emoji) {
                    InputPanelState.Idle
                } else {
                    InputPanelState.Emoji
                }
                hideSoftKeyboard(context)
            },
            onPickEmoji = vm::insertEmoji,
            onDeleteEmoji = vm::deleteEmoji,
            onFocusChange = { focused ->
                // Keyboard input state and panel are mutually exclusive; do not write Input as a persistent state source to avoid
                // LaunchedEffect reversely clears the focus state causing a loop.
                if (focused) {
                    panel = InputPanelState.Idle
                }
            },
            onTextTap = {
                // If you click again when the input box is focused, onFocusChanged will not be called back.
                panel = InputPanelState.Idle
            },
            ait = AitUiState(
                mentions = aitMentions,
                sheetVisible = aitSheetVisible,
                candidates = aitCandidates,
                canAtAll = aitCanAtAll,
                loading = aitLoading,
                onSelect = { candidate -> vm.onAitSelected(candidate, atAllName) },
                onDismiss = vm::dismissAitSheet,
                onLoadMore = vm::loadAitMore,
                onSearchFocused = vm::loadAitAllForSearch,
            ),
        )
    }
}
