/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.composer

import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import com.netease.yunxin.kit.chatcore.message.AitDraft
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.TextLayoutResult
import com.netease.yunxin.kit.chatcore.message.MentionData
import com.netease.yunxin.kit.im.chat.ui.bubble.drawMentionBackgrounds
import androidx.compose.ui.text.input.TextFieldValue

/**
 * Input field.
 *
 * ## One component, three states (not three components)
 *
 * | Status | Trigger | Right |
 * | --- | --- | --- |
 * | [State.Empty] | No text | Three buttons (Attachment/Voice/Add) |
 * | [State.Typing] | With text, single line | Blue send key 48×32 |
 * | [State.Multiline] | Text exceeds 1 line | Blue send button, capsule height increases |
 *
 * **Why not make three independent components**: Keep the input focus, cursor position, and text when switching.
 * Three components means three rebuilds → focus lost → keyboard flickering → experience broken.
 *
 * ## Layout invariants (especially emphasized in the comments of the design draft)
 *
 * - Emoticon (left) **attached to the bottom**, not vertically centered
 * - Send button fixed **32 high** and close to the bottom
 * - capsule height = clamp(40, single line + (number of lines-1)×line height, 40 + (MAX_LINES-1)×line height)
 *
 * So use `Alignment.Bottom` instead of `CenterVertically` here.
 *
 * @param text current text
 * @param onTextChange text change
 * @param onSend Click to send (the text has been trimmed, callback only if it is not empty)
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun Composer(
    text: String,
    /**
     * Text changes.
     *
     * ## Why pass `TextFieldValue` instead of `String`
     *
     * @ The function must know "what was inserted this time and where it was inserted" - `AitDraft` relies on character offset
     * Maintain @ interval. And `String` only has the final text, no incremental information.
     *
     * There is `text` + `selection` in `TextFieldValue`, and the diff can be calculated by combining it with the last snapshot.
     * If the business party only cares about text, just use `it.text`.
     */
    onTextChange: (TextFieldValue) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * The valid @ interval in the input box is used to draw `@name` as a background color block.
     *
     * ## Why not directly connect `TextFieldValue`
     *
     * Changing to `TextFieldValue` will affect all upper callers (ChatComposerArea / ChatScreen),
     * And its `selection` is maintained by the text box itself - if you save another copy in the upper layer, it will appear
     * The double-writing problem of "who is the true value" causes the cursor to jump easily.
     *
     * Current approach: **The outer layer only transmits plain text + @range**, and the cursor is left to `BasicTextField` to take care of itself.
     * This way the existing caller line does not need to be changed (default empty = no highlighting).
     */
    mentions: List<AitDraft.Range> = emptyList(),
    /**
     * Cursor position changes.
     *
     * Only "Block Backspace" requires it: to determine whether the cursor is exactly at the end of a `@name`.
     * The default is empty implementation, it will not crash if not connected.
     */
    onCursorChange: (Int) -> Unit = {},
    onAttachClick: () -> Unit = {},
    /** Click the voice button: enter the recording state; ending recording is triggered by the send/cancel button on the recording strip.*/
    onVoiceClick: () -> Unit = {},
    onPlusClick: () -> Unit = {},
    /**
     * Whether the More (Attachments) panel is currently expanded.
     *
     * User 2026-12-10:
     * > "Click more + signs to expand more areas, and the plus icon changes to the cross in the attachment.
     * > When folding, switch to the + icon."
     *
     * Only affects the **+ key icon** (plus sign ↔ circle cross), the click behavior remains unchanged (both are toggle).
     */
    attachExpanded: Boolean = false,
    /**
     * Click the emoticon button on the left (2026-12-07 user requested "Click the pop-up emoji expression box").
     *
     * The panel is hung from the upper `ChatComposerArea` **below** the input capsule (same position as the accessory panel),
     * Don't draw here - Composer only cares about the capsule's own geometry.
     */
    onEmojiClick: () -> Unit = {},
    onFocusChange: (Boolean) -> Unit = {},
    /** Click on the input area: Even if the input box has the focus, the upper layer must be notified to collapse the Emoji/More panel.*/
    onTextTap: () -> Unit = {},
    /** Group ban: retain the visual structure of the input box and all buttons, but the overall appearance is gray and unclickable.*/
    muted: Boolean = false,
) {
    val colors = NIMTheme.colors
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val currentOnTextTap by rememberUpdatedState(onTextTap)

    // Use "whether it is empty" instead of the length threshold to determine the status: single row/multiple rows are handled by the layout itself
    val state = if (text.isEmpty()) ComposerState.Empty else ComposerState.Typing

    Row(
        modifier = modifier
            .fillMaxWidth()
            // ✅ User 2026-12-08: "The distance between the input box and the bottom is reduced by 10dp"
            //
            // Directly change the min height (72 → 62). **Don't** use "72 + padding(bottom)":
            // According to actual testing of that writing method, heightIn will be raised to 72 first, and padding will only push the entire block higher.
            // The distance from the capsule to the bottom of the screen has not changed at all.
            .heightIn(min = ChatMetrics.Composer.HEIGHT_COMPACT)
            .background(Color.Transparent)
            .padding(horizontal = ChatMetrics.Composer.PADDING_H),
        // Align the top + attach the bottom to the inside of the capsule: This way, when the capsule grows taller, it will grow downwards and the message above will not be squeezed away.
        verticalAlignment = Alignment.Top,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(
                    min = ChatMetrics.Composer.PILL_HEIGHT,
                    max = ChatMetrics.Composer.maxPillHeight(),
                )
                .clip(RoundedCornerShape(ChatMetrics.Composer.PILL_CORNER))
                .background(if (muted) colors.surfaceVariant else colors.inputBackground)
                .alpha(if (muted) 0.92f else 1f)
                // Left inner distance 4 (the emoticon button is from the left edge of the capsule)
                // Right padding 8 (icon group padding right edge of capsule)
                //
                // ✅ Design draft screen 01: expression container x=4..36; the right edge of the right group is relative to 374, and the inner width of the capsule is 378 → leaving 8 on the right.
                .padding(
                    start = ChatMetrics.Composer.PILL_PADDING_H,
                    end = ChatMetrics.Composer.ACTION_GROUP_END_PADDING,
                ),
            // ⚠️ Use CenterVertically instead of Bottom.
            //
            // The three icon containers in the design draft are all 24×24, 8 points above and below the capsule - **precisely centered**.
            // Previously, I used Bottom + container height 40, and the icon was actually attached to the bottom of the capsule.
            // The single-line state cannot be seen. Once the capsule grows into multiple lines (up to 136), the icon will fall to the bottom.
            // Completely misaligned with the text baseline.
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The emoticon button on the left is always retained and is not hidden when inputting content, ensuring that the starting point of input text is fixed.
            EmojiButton(onClick = onEmojiClick, enabled = !muted)

            // Middle: input area
            Box(
                modifier = Modifier
                    .weight(1f)
                    // Click anywhere in the input area (even if there is focus, onFocusChanged is not triggered):
                    // Immediately collapse the Emoji/More panel and pull up the keyboard.
                    .then(
                        if (muted) {
                            Modifier
                        } else {
                            Modifier.pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitFirstDown(requireUnconsumed = false)
                                        currentOnTextTap()
                                        focusRequester.requestFocus()
                                        keyboard?.show()
                                    }
                                }
                            }
                        },
                    )
                    // The placeholder uses the same starting point as the entered content: a fixed 4dp spacing after the emoticon button 32dp.
                    // The padding no longer changes with the input status to avoid the text position jumping when entering the first word.
                    .padding(
                        start = ChatMetrics.Composer.HINT_START_GAP,
                        // User 2026-12-15: The text is too close to the capsule border after line wrapping.
                        // When a single line is used, the min height is 40 and the natural white space is 8dp; after multiple lines, the capsule is covered by text.
                        // The support is high and the white space disappears. The same 8dp is explicitly restored here (see PILL_PADDING_V).
                        top = ChatMetrics.Composer.PILL_PADDING_V,
                        bottom = ChatMetrics.Composer.PILL_PADDING_V,
                    ),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (muted || text.isEmpty()) {
                    Text(
                        text = stringResource(
                            if (muted) R.string.chat_team_all_mute else R.string.chat_input_hint,
                        ),
                        fontSize = ChatMetrics.Composer.TEXT_FONT_SIZE.sp,
                        color = if (muted) colors.onSurfaceVariant else colors.inputHint,
                    )
                }
                // The input box directly displays and saves the complete Unicode; no tag replacement or image placeholder is performed.
                // Thus the cursor, copy, and backspace of the combined expressions all maintain the original string semantics.
                //
                // ══ Why does the cursor exist here instead of above ══
                //
                // The only reason to use `TextFieldValue` is: **to get the selection**,
                // Only then can we judge "whether the backspace stops exactly at the end of the @ block".
                //
                // But `TextFieldValue` **cannot** refer to ViewModel:
                // Once the upper layer also uses StateFlow to save the selection, it will be consistent with the state inside the text box.
                // Covering each other, the performance is "the cursor jumps randomly when typing".
                //
                // So here we use `remember` to hold it and align it with the `text` passed in from the outer layer:
                // - Change the outer text (clear it after sending, insert emoticons) → follow here
                // - The user inputs in the box → first through to onTextChange, and then follow back from the upstream
                val field = rememberTextFieldValue(text)

                // Rounded background blocks use TextLayoutResult to calculate the rectangle of each line.
                // Same as `MentionText` and `drawMentionBackgrounds`
                // ——There is only one implementation of the same capability (CODE_DESIGN 1.4).
                //
                // ⚠️ The key must contain text and interval: once the text changes, the old layout will be discarded.
                // Otherwise, before the `onTextLayout` callback in the new frame, `drawBehind`
                // I will take the previous layout to get the border and circle it on the next word.
                var mentionLayout by remember(text, mentions) {
                    mutableStateOf<TextLayoutResult?>(null)
                }

                BasicTextField(
                    value = field,
                    enabled = !muted,
                    readOnly = muted,
                    onValueChange = { new ->
                        // Pass the complete TextFieldValue to the upper layer:
                        // Plain text is used to update the UI, and selection is used to calculate the insertion position of @
                        if (new.text != text) onTextChange(new)
                        // Cursor changes are reported separately for backspace judgment as a whole.
                        if (new.selection.start != field.selection.start) {
                            onCursorChange(new.selection.start)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        // Keyboard/focus changes need to be notified to the upper layer: the panel (emoticons/more) must be collapsed.
                        // Align the OnGlobalLayoutListener of the old project `MessageBottomLayout`:
                        // "Keyboard is displayed and state != input → hideCurrentInput + updateState(input)"
                        .onFocusChanged { state -> onFocusChange(state.isFocused) }
                        .drawBehind {
                            val lr = mentionLayout ?: return@drawBehind
                            drawMentionBackgrounds(lr, mentions.toSpans())
                        }
                        .then(if (muted) Modifier.alpha(0f) else Modifier),
                    textStyle = TextStyle(
                        fontSize = ChatMetrics.Composer.TEXT_FONT_SIZE.sp,
                        lineHeight = ChatMetrics.Composer.TEXT_LINE_HEIGHT.sp,
                        color = if (muted) colors.onSurfaceVariant else colors.onSurface,
                    ),
                    // @ Highlight: Only the **display** is changed, but the text is not changed.
                    // Use the same set of color values ​​and rounded corners as `MentionText`, so the two places must be visually consistent.
                    visualTransformation = MentionVisualTransformation(
                        text = text,
                        mentions = mentions,
                        textColor = if (muted) colors.onSurfaceVariant else colors.onSurface,
                    ),
                    cursorBrush = SolidColor(if (muted) Color.Transparent else colors.onSurface),
                    maxLines = ChatMetrics.Composer.MAX_LINES,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (text.isNotBlank()) {
                                onSend()
                                keyboard?.hide()
                            }
                        },
                    ),
                    onTextLayout = { mentionLayout = it },
                )
            }

            // Right: Empty three buttons / send button when there is text
            if (state == ComposerState.Empty) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(
                        ChatMetrics.Composer.ACTION_ICON_GAP,
                    ),
                ) {
                    ActionIcon(
                        icon = NIMTheme.icons.attach.resolve(),
                        // The behavior is "turn on the camera and take a photo", and the accessibility description must be consistent with the behavior
                        // (Originally writing "Attachment" will cause screen readers to think that it means opening the attachments panel)
                        description = stringResource(R.string.chat_action_take_photo),
                        width = ChatMetrics.Composer.ATTACH_ICON_WIDTH,
                        height = ChatMetrics.Composer.ATTACH_ICON_HEIGHT,
                        onClick = onAttachClick,
                        enabled = !muted,
                    )
                    VoiceButton(
                        onClick = onVoiceClick,
                        enabled = !muted,
                    )
                    // When expanded, a "circle cross" is displayed, and when collapsed, a "plus sign" is displayed (user 2026-12-10)
                    //
                    // The graphic entities of both icons are 20×20. Only the graphics are changed but not the size.
                    // There won't be any displacement or zoom jumps when switching.
                    ActionIcon(
                        icon = if (attachExpanded) {
                            NIMTheme.icons.plusExpanded.resolve()
                        } else {
                            NIMTheme.icons.plus.resolve()
                        },
                        // The accessibility description also depends on the state: when expanded, the function of this key is "collapse"
                        description = stringResource(
                            if (attachExpanded) {
                                R.string.chat_action_close_panel
                            } else {
                                R.string.chat_action_add
                            },
                        ),
                        width = ChatMetrics.Composer.PLUS_ICON_SIZE,
                        height = ChatMetrics.Composer.PLUS_ICON_SIZE,
                        onClick = onPlusClick,
                        enabled = !muted,
                    )
                }
            } else {
                SendButton(onClick = onSend, enabled = !muted)
            }
        }
    }

    // ⚠️ Automatic focus does not occur when entering the page.
    //
    // Automatic `requestFocus()` will immediately pull up the keyboard, causing three problems (actual user feedback):
    // 1. When I enter a conversation and only want to read messages, half of the screen is covered by the keyboard flick;
    // 2. The layout is not yet stable during the keyboard animation, and the message list will be upvoted once and then dropped;
    // 3. The old project (ChatP2PFragment) does not play the keyboard when entering the page. This is a behavior aligned with the old project.
    //
    // focusRequester Reserved: When clicking on the empty area of ​​the capsule, let it focus (see outer clickable).
}

/** Input field status*/
enum class ComposerState {
    /** Empty: three buttons on the right*/
    Empty,

    /** With text: send button on the right, capsules grow according to the number of lines*/
    Typing,
}

/**
 * Expression entrance: 32dp transparent click area, only icons are drawn (circular background is not drawn).
 *
 * The graphic is taken from `icon/emoji.svg` provided by user 2026-12-07 (smiley face: outer circle + two eyes + smile arc).
 * The round face that was borrowed from `addContact` (adding people to the address book) is inconsistent with the semantics of "expression".
 */
@Composable
private fun EmojiButton(onClick: () -> Unit, enabled: Boolean = true) {
    // ✅ Design draft screen 01: 32×32 white circle (radius 100%), embedded 20×20 icon (centered).
    Box(
        modifier = Modifier
            .size(ChatMetrics.Composer.EMOJI_BUTTON_SIZE)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = NIMTheme.icons.menu.emojiTab.resolve(),
            contentDescription = stringResource(R.string.chat_action_emoji),
            tint = if (enabled) NIMTheme.colors.onSurface else NIMTheme.colors.onSurfaceVariant,
            // Use the same icon and drawing size as the bottom tab of the expression panel.
            modifier = Modifier.size(ChatMetrics.EmojiPanel.TAB_ICON_SIZE),
        )
    }
}

/**
 * Icon button on the right.
 *
 * Width/height are uploaded separately because the three icons in the design draft have different **proportions**
 * (19×18.19 / 16.15×19 / 20×20), forcing the square will stretch.
 */
@Composable
private fun ActionIcon(
    icon: ImageVector,
    description: String,
    width: Dp,
    height: Dp,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    // ✅ Design Screen 01: Container 24×24 (not 32×40).
    //
    // Previously 32 width + 40 height: the width moved the three icons on the right to the left by 8.
    // The height again pins the icon to the bottom of the capsule. The design draft is 24×24 with 8 on top and bottom (centered).
    Box(
        modifier = Modifier
            .size(ChatMetrics.Composer.ACTION_ICON_BOX)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) NIMTheme.colors.onSurface else NIMTheme.colors.onSurfaceVariant,
            modifier = Modifier.size(width = width, height = height),
        )
    }
}

/** Voice key: Click to enter the recording state, and the input box switches to a recording bar.*/
@Composable
private fun VoiceButton(onClick: () -> Unit, enabled: Boolean = true) {
    // ✅ Design draft screen 01: 24×24 container (same as [ActionIcon])
    Box(
        modifier = Modifier
            .size(ChatMetrics.Composer.ACTION_ICON_BOX)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = NIMTheme.icons.voice.resolve(),
            contentDescription = stringResource(R.string.chat_action_voice),
            tint = if (enabled) NIMTheme.colors.onSurface else NIMTheme.colors.onSurfaceVariant,
            modifier = Modifier.size(
                width = ChatMetrics.Composer.VOICE_ICON_WIDTH,
                height = ChatMetrics.Composer.VOICE_ICON_HEIGHT,
            ),
        )
    }
}

/** Send key: 48×32 solid blue, rounded corners 20 (design draft `comp-send2`)*/
@Composable
private fun SendButton(onClick: () -> Unit, enabled: Boolean = true) {
    val colors = NIMTheme.colors
    Box(
        modifier = Modifier
            .width(ChatMetrics.Composer.SEND_BUTTON_WIDTH)
            .height(ChatMetrics.Composer.SEND_BUTTON_HEIGHT)
            .clip(RoundedCornerShape(ChatMetrics.Composer.SEND_BUTTON_CORNER))
            .background(if (enabled) colors.sendButton else colors.sendButtonDisabled)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = NIMTheme.icons.send.resolve(),
            contentDescription = stringResource(R.string.chat_send),
            tint = if (enabled) colors.onSendButton else colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Convert draft range into @ range for rendering.
 *
 * ## Why transfer?
 *
 * `AitDraft.Range` (input draft, variable, inclusive end)
 * Different from `MentionData.Span` (message parsing result, read-only, half-open range) field.
 *
 * But ** the drawing methods of background blocks must share one ** (`drawMentionBackgrounds` receives Span),
 * Otherwise, the input box and message bubble's rounded corners, padding, and cross-line splitting logic will be written separately.
 * Changing one part and forgetting another is visual inconsistency.
 *
 * @param text Empty string placeholder - it is not used for background drawing, only required in `MentionData.Span`
 */
private fun List<AitDraft.Range>.toSpans(): List<MentionData.Span> =
    map { range ->
        MentionData.Span(
            start = range.start,
            endExclusive = range.endExclusive,
            accountId = range.accountId,
            text = "",
        )
    }
