/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.emoji

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp

/**
 * Unicode text renderer.
 *
 * The emoticon is the complete Unicode encoding in the message body, which is directly handed over to the system font rendering; no longer parsed
 * Tags, PNGs are no longer loaded, and combined emoticons are not split into UTF-16 units. Ordinary text display does not depend on
 * UnicodeEmojiCatalog, catalog only serves the quick selection of commonly used emoticons and quick comment protocol parsing.
 */
@Composable
fun EmojiText(
    text: String,
    color: Color,
    fontSize: Int,
    lineHeight: Int,
    modifier: Modifier = Modifier,
    annotated: AnnotatedString? = null,
    // Optional: Only enlarge the Emoji in the message body; normal text still uses fontSize.
    emojiSizeDp: Dp? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign = TextAlign.Start,
) {
    val renderedText = if (emojiSizeDp == null) {
        annotated ?: AnnotatedString(text)
    } else {
        enlargeEmojiRuns(
            source = annotated ?: AnnotatedString(text),
            emojiSizeDp = emojiSizeDp,
        )
    }
    Text(
        text = renderedText,
        color = color,
        fontSize = fontSize.sp,
        lineHeight = lineHeight.sp,
        modifier = modifier,
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign,
    )
}


/**
 * Only enlarge the Emoji fragment in the message body, retaining the normal text font size, link style and combination sequence integrity.
 *
 * This is not to increase the fontSize of the entire text, but to increase the fontSize of each complete Unicode Emoji grapheme.
 * Add local font size to prevent text and Emoji from becoming larger together, causing bubble layout to get out of control.
 */
internal fun enlargeEmojiRuns(
    source: AnnotatedString,
    emojiSizeDp: Dp,
): AnnotatedString {
    if (source.isEmpty()) return source
    val out = buildAnnotatedString {
        append(source)
        var cursor = 0
        while (cursor < source.length) {
            val end = nextEmojiBoundary(source.text, cursor)
            if (end <= cursor) break
            val textSlice = source.text.substring(cursor, end)
            if (isEmojiSequence(textSlice)) {
                addStyle(
                    SpanStyle(fontSize = emojiSizeDp.value.sp),
                    cursor,
                    end,
                )
            }
            cursor = end
        }
    }
    return out
}

internal fun isSingleEmojiSequence(text: String): Boolean {
    if (text.isEmpty()) return false
    var cursor = 0
    var count = 0
    while (cursor < text.length) {
        val end = nextEmojiBoundary(text, cursor)
        if (end <= cursor) return false
        if (!isEmojiSequence(text.substring(cursor, end))) return false
        cursor = end
        count++
        if (count > 1) return false
    }
    return count == 1
}

private fun isEmojiSequence(value: String): Boolean {
    val codePoints = value.codePoints().toArray()
    return codePoints.any { codePoint ->
        (codePoint in 0x1F000..0x1FAFF) ||
            (codePoint in 0x2600..0x27BF) ||
            (codePoint in 0x2190..0x21FF) ||
            (codePoint in 0x2B00..0x2BFF) ||
            codePoint == 0x20E3
    }
}

private fun nextEmojiBoundary(text: String, start: Int): Int {
    if (start >= text.length) return text.length
    var index = start + Character.charCount(text.codePointAt(start))
    // Combining variants, skin tones, ZWJs, keycaps, and region designators are all considered the same emoji sequence.
    while (index < text.length) {
        val cp = text.codePointAt(index)
        val next = index + Character.charCount(cp)
        when {
            cp == 0xFE0F || cp == 0xFE0E -> index = next
            cp == 0x200D -> {
                index = next
                if (index < text.length) index += Character.charCount(text.codePointAt(index))
            }
            cp in 0x1F3FB..0x1F3FF -> index = next
            cp in 0xE0020..0xE007F -> index = next
            cp == 0x20E3 -> index = next
            cp in 0x1F1E6..0x1F1FF -> index = next
            else -> break
        }
    }
    return index
}
