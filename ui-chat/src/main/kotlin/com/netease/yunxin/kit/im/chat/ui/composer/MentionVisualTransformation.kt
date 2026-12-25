/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.composer

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.netease.yunxin.kit.chatcore.message.AitDraft
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics

/**
 * @ is highlighted in the input box.
 *
 * ## Relationship with `MentionText.buildMentionAnnotated` (important, do not merge)
 *
 * Both seem to do the same thing, but there is one irreconcilable difference:
 *
 * | | Message bubble `mentionAnnotated` | Input box [MentionVisualTransformation] |
 * |---|---|---|
 * | Change text length | **Will** insert thin space to separate @ from the text | **Absolutely not** |
 * | Purpose | Read-only display | Editable, cursor-dependent character number is consistent with the original text |
 *
 * **Why can’t spaces be inserted into the input box**:
 * The `TransformedText` returned by `VisualTransformation` must pass `OffsetMapping`
 * Map the "transformed position" back to the "original position". Once the length changes, the cursor position of each character
 * must be recalculated; if the calculation is wrong once, the user will jump to the next word by pressing the arrow keys.
 * The cursor, selection, and input method combination states of `BasicTextField` are all indexed according to the **original text**,
 * Once the length changes, everything will be misaligned.
 *
 * So here** only coloring is done, the structure is not moved**, `OffsetMapping.Identity` directly declares "position one-to-one correspondence".
 *
 * The visual difference between the two is only one thin space (about 2.5dp):
 * The gap in the message bubble is to distance @ from the text; in the input box, the user is typing.
 * The space originally followed by typing does not require additional support.
 *
 * ## Why use VisualTransformation instead of constructing AnnotatedString directly?
 *
 * Direct construction requires rebuilding the entire string after each input, and must be aligned with `TextFieldValue.selection`.
 * In the input method **combined state** (Pinyin is not displayed on the screen), doing this will treat the characters in the combination as submitted content.
 * The performance is "When typing Pinyin, the characters turn blue and then back to black, and the cursor jumps randomly."
 * `VisualTransformation` is the official extension point provided for this scenario - text, cursor,
 * The combined state is all managed by the framework, we only declare "which segment is displayed in what color".
 *
 * @param text The current plain text. **Must be consistent with the actual input box content**, otherwise the interval will be misaligned
 * @param mentions valid @ range (half-open)
 * @param textColor Normal text color. Use it when the interval is missed
 */
class MentionVisualTransformation(
    private val text: String,
    private val mentions: List<AitDraft.Range>,
    private val textColor: Color,
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        // The interval is empty: the original text is returned directly without generating any additional objects.
        if (mentions.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }

        // Use the passed `text` instead of `text.text`:
        // Theoretically, the two are consistent, but if the outer state update is slower,
        // Using the text in the parameter ensures that "range" and "text" are always the same snapshot.
        val source = this.text
        if (source != text.text) {
            // If the text doesn't match, give up highlighting - I'd rather have no color in this frame.
            // You also cannot use misplaced intervals to color (it will circle the words next door).
            return TransformedText(text, OffsetMapping.Identity)
        }

        val styled = buildAnnotatedString {
            append(source)
            // Basic color: If not set, the missed part will inherit the outer textStyle.
            // The explicit setting here is to form the same source as the mention color.
            addStyle(SpanStyle(color = textColor), 0, source.length)

            mentions.forEach { range ->
                val start = range.start.coerceIn(0, source.length)
                val end = range.endExclusive.coerceIn(start, source.length)
                if (start >= end) return@forEach
                // Only **text color**. The background block (8dp rounded corners) is not drawn here -
                // SpanStyle.background can only draw right-angled rectangles, but cannot create rounded corners in design drafts.
                //
                // The rounded corner block is changed to `drawBehind` + `TextLayoutResult` of `Composer`
                // Use `drawMentionBackgrounds`, the same drawing code as the message bubble.
                addStyle(
                    style = SpanStyle(color = ChatMetrics.Mention.TEXT_COLOR),
                    start = start,
                    end = end,
                )
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }

    /**
     * `equals` / `hashCode` must be implemented.
     *
     * `VisualTransformation` will be compared for each reorganization: if not equal,
     * `TextField` will think "the display mode has changed" and remeasure the layout.
     * If this is not implemented, each reorganization will be considered "unequal", and long text input will be obviously stuck.
     */
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MentionVisualTransformation) return false
        return text == other.text &&
            mentions == other.mentions &&
            textColor == other.textColor
    }

    override fun hashCode(): Int {
        var result = text.hashCode()
        result = 31 * result + mentions.hashCode()
        result = 31 * result + textColor.hashCode()
        return result
    }
}
