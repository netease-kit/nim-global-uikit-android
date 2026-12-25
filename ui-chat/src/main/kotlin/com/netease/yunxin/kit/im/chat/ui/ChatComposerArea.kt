/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.netease.yunxin.kit.chatcore.message.QuotedMediaPreview
import com.netease.yunxin.kit.chatcore.message.QuotedMessage
import com.netease.yunxin.kit.im.chat.ui.composer.AttachAction
import com.netease.yunxin.kit.im.chat.ui.composer.AttachPanel
import com.netease.yunxin.kit.im.chat.ui.composer.Composer
import com.netease.yunxin.kit.im.chat.ui.composer.RecordState
import com.netease.yunxin.kit.im.chat.ui.composer.RecordingBar
import com.netease.yunxin.kit.im.chat.ui.composer.ReplyPreview
import com.netease.yunxin.kit.im.chat.ui.media.ChatCaptureChoiceSheet
import com.netease.yunxin.kit.im.chat.ui.media.ChatMediaActions
import com.netease.yunxin.kit.im.chat.ui.composer.ComposerEmojiPanel
import com.netease.yunxin.kit.chatcore.message.AitDraft
import com.netease.yunxin.kit.chatcore.message.AitMember
import com.netease.yunxin.kit.im.chat.ui.composer.AitSelectorSheet
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.runtime.key
import com.netease.yunxin.kit.im.chat.ui.common.hideSoftKeyboard

/**
 * Input area: reply preview + (recording bar | input capsule + attachment panel / expression panel).
 *
 * ##Why extract it from here?
 *
 * This section is nested to the 5th to 6th levels in `ChatScreen`, and the form switching logic is independent:
 * Normal input/recording/attachment expansion/expression expansion, four states are mutually exclusive.
 * After extracting `ChatScreen`, there are only four topologies left: "Header Bar + List + Input Area + Floating Layer".
 *
 * ## Why is the reply bar outside Composer instead of inside?
 *
 * The reply strip in the design draft is "a piece affixed above the input capsule" and is highly independent of the capsule.
 * Inserting Composer will make the capsule's 72dp height no longer valid
 * (All geometry of `ChatMetrics.Composer` is based on this value).
 *
 * ## Why choose between recording state and input state?
 *
 * The recording capsule width of design draft screen 23 is 378, and the normal width is 351 - the widths are different.
 * Appearing at the same time will break the layout. So it's a complete replacement, not superposition.
 *
 * ## The attachment panel and the expression panel are mutually exclusive
 *
 * Both hang below the capsule, in the same position. If unfolded at the same time, they will cover each other.
 * Therefore, it is guaranteed by the upper layer that "turning one on will turn off the other" (see `onToggleAttach` of `ChatScreen`
 * with `onToggleEmoji`).
 *
 * @param reply The reference to be sent; when null, the reply bar will not be displayed
 * @param record recording status; display the recording bar during `Recording`
 * @param attachExpanded Whether the attachment panel is expanded
 * @param emojiExpanded Whether the emoticon panel is expanded
 * @param media media action collection (photo selection/photo/video/file)
 */
@Composable
internal fun ChatComposerArea(
    text: String,
    reply: QuotedMessage?,
    record: RecordState,
    attachExpanded: Boolean,
    emojiExpanded: Boolean,
    media: ChatMediaActions,
    onTextChange: (TextFieldValue) -> Unit,
    onSend: () -> Unit,
    onCancelRecording: () -> Unit,
    onSendNow: () -> Unit,
    onCancelReply: () -> Unit,
    onReplyMediaClick: (QuotedMediaPreview) -> Unit = {},
    onToggleAttach: () -> Unit,
    onPickAttach: (AttachAction) -> Unit,
    onToggleEmoji: () -> Unit,
    onPickEmoji: (String) -> Unit,
    onDeleteEmoji: () -> Unit,
    modifier: Modifier = Modifier,
    /** Group ban: Both input and attachment entrances are disabled, and only the ban prompt is displayed.*/
    muted: Boolean = false,
    /** The input box gains/loses focus (keyboard pops up/retracts)*/
    onFocusChange: (Boolean) -> Unit = {},
    onTextTap: () -> Unit = {},
    /**
     * A set of status and callbacks for group chat @.
     *
     * ##Why gather into one object
     *
     * This function already has 19 parameters. Add `mentions` / `sheetVisible` /
     * `candidates` / `canAtAll` / `onSelect` / `onDismiss` six to 25,
     * The caller simply cannot remember the order.
     *
     * After being aggregated into [AitUiState], there is only one more parameter, and these fields **naturally belong to a group**
     * (all describing the same @ pop-up window), it would be meaningless to disassemble it.
     */
    ait: AitUiState = AitUiState(),
) {
    val context = LocalContext.current
    var captureChoiceVisible by remember { mutableStateOf(false) }
    // ⚠️ FillMaxSize is not allowed here: This component is the last child of Column.
    // The message list above uses weight(1f) to allocate remaining space. Once the input area fillMaxSize,
    // The entire column will be filled and the list will be squeezed to 0 height - it will appear as "the input box is directly pasted under the header column".
    // Just wrap content in the input area.
    Column(modifier = modifier) {
        reply?.let { quote ->
            ReplyPreview(
                quote = quote,
                onCancel = onCancelReply,
                onMediaClick = onReplyMediaClick,
            )
        }

        // ⚠️ Must use if/else, **cannot** use `if (recording) { ...; return@Column }`.
        //
        // 2026-12-07 Real device crash evidence: press and hold to record → let go → crash
        // `ComposerImpl.exitGroup` → `Stack.pop()`
        // `IndexOutOfBoundsException: Index -1 out of bounds for length 0`。
        //
        // Reason: **Conditional early return** is done in the content lambda of Compose.
        // Will make Composer's group stack unbalanced between two reorganizations——
        // If the recording state is returned and the recording is completed but not returned, the stack will be misaligned.
        // Compose 1.5.4 has a flaw in handling this form and directly throws IndexOutOfBounds.
        //
        // Using two complete branches if/else does not have this problem: each path completes the lambda.
        if (muted) {
            Composer(
                text = text,
                onTextChange = {},
                onSend = {},
                attachExpanded = false,
                onEmojiClick = {},
                onFocusChange = {},
                onTextTap = {},
                mentions = ait.mentions,
                muted = true,
            )
        } else if (record is RecordState.Recording) {
            RecordingBar(
                state = record,
                onSendNow = onSendNow,
                // Delete key on the left: discard recorded content, return to Idle, and restore the input box.
                onCancel = onCancelRecording,
            )
        } else {
            Composer(
                text = text,
                onTextChange = onTextChange,
                onSend = onSend,
                // "Accessories" icon → Photo/video selection pop-up window (User 2026-12-24 Plan A)
                //
                // Cannot takePhoto directly: that will only call TakePicture, the system camera cannot
                // Back to video via this pact. After selecting, go to TakePicture / CaptureVideo respectively.
                onAttachClick = {
                    hideSoftKeyboard(context)
                    captureChoiceVisible = true
                },
                onVoiceClick = {
                    hideSoftKeyboard(context)
                    media.startVoice()
                },
                onPlusClick = onToggleAttach,
                // The icon changes to a cross when "+" is expanded (user 2026-12-10)
                attachExpanded = attachExpanded,
                onEmojiClick = onToggleEmoji,
                onFocusChange = onFocusChange,
                onTextTap = onTextTap,
                // @ Highlight: The interval is maintained by the VM side, and only transparent transmission is done here.
                mentions = ait.mentions,
                muted = false,
            )

            if (attachExpanded) {
                AttachPanel(onPick = onPickAttach)
            }

            // Expression panel: in the same position as the accessory panel (below the capsule), and the Unicode catalog also serves as
            // The only data source for input panels and quick comments. The quantity/order can only be changed in the catalog.
            //
            // The "pop-up window" mentioned by the user here refers to "pop-up from the bottom after clicking the icon", which is consistent with QQ/WeChat.
            // Instead of a floating dialog: a floating dialog will block the message just sent.
            // And the keyboard retract/pop-up transition will flash once after the input box is out of focus.
            if (emojiExpanded) {
                ComposerEmojiPanel(
                    onPick = onPickEmoji,
                    onDelete = onDeleteEmoji,
                )
            }
        }
    }

    if (captureChoiceVisible) {
        ChatCaptureChoiceSheet(
            onDismiss = { captureChoiceVisible = false },
            onTakePhoto = {
                captureChoiceVisible = false
                media.takePhoto()
            },
            onRecordVideo = {
                captureChoiceVisible = false
                media.recordVideo()
            },
        )
    }

    // ── @ Member selection pop-up window ──
    //
    // Hanging **outside** of Column: ModalBottomSheet itself is a full-screen mask container,
    // Stuffing into a Column will be clipped by its height constraint.
    //
    // `sheetVisible` is true only when the user is in a group chat and actually typed `@`.
    // When the default value is passed in single chat, it will never be rendered here.
    if (ait.sheetVisible) {
        // `key`: Each time it is opened, it is a **new instance**, and the search terms and scroll position are all reset.
        //
        // Why is it needed: `ModalBottomSheet` has a closing animation (hundreds of milliseconds),
        // The component has not been destroyed during this period. If the key is not changed, the user will "turn it off and type @ immediately"
        // You will see that the last search term is still there (explicit `setText("")` in the old project `show()`).
        key("ait-sheet") {
            AitSelectorSheet(
                members = ait.candidates,
                canAtAll = ait.canAtAll,
                loading = ait.loading,
                onSelect = ait.onSelect,
                onDismiss = ait.onDismiss,
                onLoadMore = ait.onLoadMore,
                onSearchFocused = ait.onSearchFocused,
            )
        }
    }
}

/**
 * UI status + callback of group chat @.
 *
 * The default values ​​are all empty - single chat, or the host who has not answered @ can just pass the default value.
 * Behavior is exactly the same as before @.
 *
 * @param mentions the highlighted interval in the input box
 * @param sheetVisible whether the pop-up window is visible
 * @param candidates Pop-up candidate members
 * @param canAtAll whether to allow @everyone
 * @param onSelect selected member; null means @everyone
 * @param onDismiss close the pop-up window
 */
internal data class AitUiState(
    val mentions: List<AitDraft.Range> = emptyList(),
    val sheetVisible: Boolean = false,
    val candidates: List<AitMember> = emptyList(),
    /** Whether the candidate is still loading*/
    val loading: Boolean = false,
    val canAtAll: Boolean = false,
    val onSelect: (AitMember?) -> Unit = {},
    val onDismiss: () -> Unit = {},
    /** Load next page when scrolling near bottom*/
    val onLoadMore: () -> Unit = {},
    /** The search box gets focus (triggers full loading, so that people who have not loaded the page can also be searched)*/
    val onSearchFocused: () -> Unit = {},
)
