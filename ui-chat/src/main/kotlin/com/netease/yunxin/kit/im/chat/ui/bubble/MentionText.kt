package com.netease.yunxin.kit.im.chat.ui.bubble

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.message.MentionData
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics

/**
 * Text with @ background block.
 *
 * ## Design draft (`341:4271` in Ardot `341:4270` bubble)
 *
 * | item | value |
 * |---|---|
 * | @ background color | `#D6E5F6` |
 * | @ text color | `#1861DF` |
 * | Background rounded corners | 8dp (same corners, not capsule) |
 * | Background padding | Left and right 4dp, **Top and bottom 0** (height is supported by line height) |
 *
 * ## Why use drawBehind + getPathForRange
 *
 * Compose's `SpanStyle` **can only change the text attributes, but cannot draw a rounded background**.
 * `TextLayoutResult.getPathForRange(start, end)` can get the area covered by this text,
 * Draw a rounded rectangle accordingly:
 * - @ In the middle of the text: circle only that paragraph
 * - @ Across lines: Split into several paragraphs according to the line, and draw one piece for each
 * - Font size change: automatically adapt with `TextLayoutResult`
 *
 * Use `ForegroundColorSpan` for old projects (only change color, no background);
 * The design draft requires a background block, so there is one more layer painted here than in the old project.
 *
 * ## ⚠️ Known limitations
 *
 * When taking the **with expressions** branch of `EmojiText` (split into FlowRow + multiple Texts),
 * A single `TextLayoutResult` cannot cover the entire message, @ only retains the text color and **no background block**.
 * "With expression + @people" is a low-frequency combination, which is accepted first; the expression is complete when there is no expression.
 */
@Composable
internal fun MentionText(
    text: String,
    mentions: List<MentionData.Span>,
    color: Color,
    fontSize: Int,
    lineHeight: Int,
    modifier: Modifier = Modifier,
) {
    if (mentions.isEmpty()) {
        // Use normal Text without @, no additional measurements are introduced
        Text(
            text = text,
            color = color,
            fontSize = fontSize.sp,
            lineHeight = lineHeight.sp,
            modifier = modifier,
        )
        return
    }

    // After inserting gap characters, the offset will change - the background must use the corrected span
    val render = remember(text, mentions) { buildMentionAnnotated(text, mentions) }
    // Use it in drawBehind to calculate each row of rectangles. Only updated in onTextLayout callback,
    // Completed within the same frame (`remember` will not flash an extra frame).
    //
    // ⚠️ The key must contain `render`: if the text/font size changes, you must **discard the old layout**.
    // Otherwise, before the `onTextLayout` callback in a new frame, `drawBehind` will get
    // The `TextLayoutResult` of the previous text goes to `getBoundingBox` - out of bounds or misaligned.
    var layout by remember(render) { mutableStateOf<TextLayoutResult?>(null) }

    Text(
        text = render.annotated,
        color = color,
        fontSize = fontSize.sp,
        lineHeight = lineHeight.sp,
        maxLines = Int.MAX_VALUE,
        overflow = TextOverflow.Clip,
        onTextLayout = { layout = it },
        modifier = modifier.drawBehind {
            val lr = layout ?: return@drawBehind
            drawMentionBackgrounds(lr, render.mentions)
        },
    )
}

/**
 * @ The space character between the preceding and following text.
 *
 * ## Why insert characters instead of padding?
 *
 * User 2026-12-11:
 * > "Add a space between the content of @ and other content"
 *
 * What is important is the distance between text and text, not the blank space left and right of the background block.
 * Compose does not have any API for "adding left/right margins to a certain text":
 * - `SpanStyle.letterSpacing` only affects the character spacing within the interval, not both ends of the interval.
 * - `ParagraphStyle` is paragraph level and will take effect on the entire paragraph
 *
 * So only whitespace characters can actually be inserted into the text stream.
 * Use `U+2009 THIN SPACE` (about 0.167em, narrower than ordinary spaces):
 * Ordinary space `U+0020` is about 4dp under 15sp, which is too wide; thin space is about 2.5dp,
 * Exactly to the point where "you can see the seam, but it doesn't look loose".
 */
private const val MENTION_GAP = "\u2009"

/**
 * Render text + offset @ interval.
 *
 * @param annotated Rich text with gap characters inserted
 * @param mentions The offset has been corrected according to the insertion amount (this part must be used for the background)
 */
internal data class MentionRender(
    val annotated: AnnotatedString,
    val mentions: List<MentionData.Span>,
)

/**
 * Apply text color to the @ interval and insert a gap between @ and adjacent text.
 *
 * ## Why return corrected mentions?
 *
 * After inserting characters, all the original offsets will be misaligned. The background is drawn according to the start/end of `mentions`,
 * Using the old offset will draw on the words next door - **This is another path to "the background covers the content behind"**.
 * Therefore, when inserting, the start/end of each span is translated by the corresponding amount.
 *
 * ⚠️ Out-of-bounds spans must be skipped: server data and actual text may be out of sync
 * (The message is truncated/edited), out of bounds `addStyle` will directly throw an exception.
 *
 * ## Boundary conditions for inserting spaces
 *
 * - The front of the range ** is the beginning of the line or a space ** → do not insert (avoid two spaces; there is a bubble padding at the beginning of the line)
 * - The interval is followed by the end of the line or a space** → do not insert
 * - The range has its own trailing spaces (design draft `"@Aisha Patel "`) → also counts as "already spaces"
 *
 * On the other hand: **Fill the gap only when it is close to other text** - this is the semantics of "between @ and the content".
 */
internal fun buildMentionAnnotated(
    text: String,
    mentions: List<MentionData.Span>,
): MentionRender {
    val sb = StringBuilder(text.length + mentions.size * 2)
    val shifted = mutableListOf<MentionData.Span>()
    // The number of gaps inserted to correct the offset of subsequent spans
    var inserted = 0
    var cursor = 0

    // Sort by start to ensure insertion in text order (out of order will cause all offsets to be wrong)
    mentions.sortedBy { it.start }.forEach { m ->
        val start = m.start.coerceIn(cursor, text.length)
        val end = m.endExclusive.coerceIn(start, text.length)
        if (start >= end) return@forEach

        // @ original text before
        sb.append(text, cursor, start)

        // There is no "previous character" at the beginning of the line, so there is no need to fill in the gap (the bubble padding is enough)
        val needLeft = start > 0 && !text[start - 1].isWhitespace()
        if (needLeft) {
            sb.append(MENTION_GAP)
            inserted++
        }

        val newStart = start + inserted
        sb.append(text, start, end)
        // @ Ending position of the text (**excluding** the space on the right to be inserted)
        val newEnd = newStart + (end - start)

        // Same reason: no padding at the end of the line
        val needRight = end < text.length && !text[end].isWhitespace()
        if (needRight) {
            sb.append(MENTION_GAP)
            inserted++
        }

        // ⚠️ endExclusive must be newEnd, not `end + inserted`——
        // The latter will enclose the newly inserted right space into the span, leaving an extra blank space in the background.
        shifted += m.copy(start = newStart, endExclusive = newEnd)
        cursor = end
    }
    // remaining original text
    if (cursor < text.length) sb.append(text, cursor, text.length)

    val annotated = buildAnnotatedString {
        append(sb.toString())
        shifted.forEach { m ->
            addStyle(SpanStyle(color = ChatMetrics.Mention.TEXT_COLOR), m.start, m.endExclusive)
        }
    }
    return MentionRender(annotated, shifted)
}

/**
 * Draw rounded background in rows and @ intervals one by one.
 *
 * Why split by row: `getPathForRange` is a **composite path** when crossing rows,
 * Taking `bounds` directly will fill the entire middle block (the error is obvious when there are multiple lines).
 */
internal fun DrawScope.drawMentionBackgrounds(
    layout: TextLayoutResult,
    mentions: List<MentionData.Span>,
) {
    val padH = ChatMetrics.Mention.PADDING_H.toPx()
    val radius = CornerRadius(
        ChatMetrics.Mention.CORNER.toPx(),
        ChatMetrics.Mention.CORNER.toPx(),
    )
    val textLen = layout.layoutInput.text.length

    mentions.forEach { m ->
        val start = m.start.coerceAtLeast(0)
        val end = m.endExclusive.coerceAtMost(textLen)
        if (start >= end) return@forEach

        for (line in 0 until layout.lineCount) {
            val lineStart = layout.getLineStart(line)
            val lineEnd = layout.getLineEnd(line, visibleEnd = false)
            // This line has no intersection with @ range
            if (end <= lineStart || start >= lineEnd) continue

            val segStart = maxOf(start, lineStart)
            val segEnd = minOf(end, lineEnd)
            if (segEnd <= segStart) continue

            // ══ The left and right borders of the background must be "sandwiched between adjacent characters" ══
            //
            // ⚠️ User 2026-12-11: "@Message background and subsequent message content are overwritten again."
            //
            // The original implementation is directly `rect.right + padH`, when @ is followed by the text (such as
            // `@Aisha Patel Ok,fine`), the background will cover the left side of the following word.
            // In the design draft, @ is an independent Frame, separated from the main text by 10px, so I dare to expand it by 4dp;
            // We are drawing the background on the same line of text. How much we expand depends on how much our neighbors allow.
            //
            // rule:
            // - Right extension = min(4dp, the gap between the next word)
            // - Left extension = min(4dp, the gap between the previous word)
            // - There are no neighbors at the beginning/end of the line, so 4dp is given directly (that is the inner spacing of the bubble, no overlap)
            val firstBox = layout.getBoundingBox(segStart)
            val lastBox = layout.getBoundingBox(segEnd - 1)

            // The glyph box itself may be shorter than the line height. Here, the line top/bottom is used to make the background fill the line height.
            // But **use glyph boxes on the left and right** (the line box is the entire line width and will cover the entire back)
            val lineTop = layout.getLineTop(line)
            val lineBottom = layout.getLineBottom(line)

            val curLeft = minOf(firstBox.left, lastBox.left)
            val curRight = maxOf(firstBox.right, lastBox.right)

            // Left: Is there any content before the first character in the line?
            val leftGap = if (segStart > lineStart) {
                curLeft - layout.getBoundingBox(segStart - 1).right
            } else {
                Float.MAX_VALUE
            }
            // Right: Is there any content after the last character in the line?
            val rightGap = if (segEnd < lineEnd) {
                layout.getBoundingBox(segEnd).left - curRight
            } else {
                Float.MAX_VALUE
            }

            // Expand up to padH, but cannot eat neighbors; return half when negative value (kerning is negative)
            val padLeft = minOf(padH, leftGap.coerceAtLeast(0f))
            val padRight = minOf(padH, rightGap.coerceAtLeast(0f))

            val left = curLeft - padLeft
            val right = curRight + padRight
            if (right <= left || lineBottom <= lineTop) continue

            drawRoundRect(
                color = ChatMetrics.Mention.BG_COLOR,
                topLeft = Offset(left, lineTop),
                size = Size(right - left, lineBottom - lineTop),
                cornerRadius = radius,
            )
        }
    }
}
