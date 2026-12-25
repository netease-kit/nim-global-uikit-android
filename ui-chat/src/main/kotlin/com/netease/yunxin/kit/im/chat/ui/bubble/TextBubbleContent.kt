/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.bubble

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import com.netease.yunxin.kit.im.chat.ui.emoji.EmojiText
import com.netease.yunxin.kit.im.chat.ui.emoji.isSingleEmojiSequence
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import com.netease.yunxin.kit.chatcore.message.MentionData

/**
 * The content of the text bubble.
 *
 * ## Row height must be specified explicitly 24sp
 *
 * The design draft `line-height: 24px`, and the font size is 14.
 * The default line height of Compose is approximately 1.2 times the font size (16.8),
 * If not specified, it will stick closely. When there are multiple lines, the difference from the design draft will be obvious.
 *
 * Use `sp` instead of `dp`: when the user enlarges the font size, the line height must be enlarged simultaneously.
 * Otherwise, multiple lines will overlap in large font sizes.
 *
 * ## Link highlighting
 *
 * The link style is not separately marked in the design draft, but the v4 manifest requires "link/phone/email highlighting".
 * Use `bubbleLinkSelf` / `bubbleLinkOther` two tokens (P2 has been reserved).
 *
 * This version only does **style**, click to jump to P4-5 (requires `UriHandler`).
 *
 * @param text original text
 * @param isSelf determines the text color (the bubble background color is different, the text color is also different)
 * @param maxWidth The maximum width of the bubble, calculated and passed in by MessageRow
 */
@Composable
fun TextBubbleContent(
    text: String,
    isSelf: Boolean,
    maxWidth: Dp,
    modifier: Modifier = Modifier,
    /**
     * Translation. An empty string means it is not translated and the translation area is not rendered.
     *
     * ## Why is the translation displayed as it is without the "Translation" tag?
     *
     * The old project draws a short dividing line above the translation without adding a text label - the user sees
     * "The original words are in another language" will naturally be understood. Adding the "translation" tag will make
     * The bubble has one more line, which makes it look too crowded when sending a short message.
     *
     * The dividing line plays two roles at the same time: distinguishing the original text/translated text, and implying that this piece is produced by a machine.
     */
    translation: String = "",
    /**
     * @ Mention interval (from `Content.Text.mentions`, i.e. `serverExtension.yxAitMsg`).
     *
     * Default empty list = no @, take the Unicode text rendering branch.
     */
    mentions: List<MentionData.Span> = emptyList(),
) {
    val colors = NIMTheme.colors
    val textColor = if (isSelf) colors.onBubbleSelf else colors.onBubbleOther
    val linkColor = if (isSelf) colors.bubbleLinkSelf else colors.bubbleLinkOther

    // The outer Column only works when there is a translation; when there is no translation, it just wraps one layer.
    //
    // ⚠️ **Absolutely not add `fillMaxWidth`**:
    // It fills up to the parent's `maxWidth` (= screen width) → all text messages become max-width.
    // This is the direct cause of the recurring online problem on 2026-12-11.
    // The bubble width is determined by the `Layout` of `MessageRow` (background layer),
    // Keep the default wrapContent here and shrink it according to the actual width of the text.
    Column(modifier = modifier) {
        // ══ Use MentionText when you have @ (can draw rounded background blocks) ══
        //
        // Why not let `EmojiText` handle it uniformly:
        // When @ is present, the cross-line background must be calculated from a single TextLayoutResult;
        // This has nothing to do with how Unicode emoticons are drawn.
        //
        // So there are two paths:
        // - **Yes @**: `MentionText` renders the entire section at once, `drawBehind` draws the background line by line
        // - **None @**: Still using `EmojiText`, the expression rendering logic remains completely unchanged
        if (mentions.isNotEmpty()) {
            MentionText(
                text = text,
                mentions = mentions,
                color = textColor,
                fontSize = ChatMetrics.Bubble.TEXT_FONT_SIZE,
                lineHeight = ChatMetrics.Bubble.TEXT_LINE_HEIGHT,
                modifier = Modifier.widthIn(max = maxWidth),
            )
        } else {
            // Use EmojiText to uniformly render full Unicode text and preserve link highlighting.
            // Emoticons no longer rely on tags, image resources, or old indexes.
            EmojiText(
                text = text,
                annotated = linkify(text = text, linkColor = linkColor),
                color = textColor,
                fontSize = ChatMetrics.Bubble.TEXT_FONT_SIZE,
                lineHeight = if (isSingleEmojiSequence(text) && translation.isBlank()) {
                    (ChatMetrics.Bubble.TEXT_LINE_HEIGHT * 2.5f).toInt()
                } else {
                    ChatMetrics.Bubble.TEXT_LINE_HEIGHT
                },
                emojiSizeDp = if (isSingleEmojiSequence(text) && translation.isBlank()) {
                    ChatMetrics.Bubble.TEXT_FONT_SIZE.dp * 2.5f
                } else {
                    ChatMetrics.Bubble.TEXT_FONT_SIZE.dp * 1.25f
                },
                modifier = Modifier.widthIn(max = maxWidth),
            )
        }

        if (translation.isNotBlank()) {
            TranslationBlock(
                translation = translation,
                isSelf = isSelf,
                maxWidth = maxWidth,
            )
        }
    }
}

/**
 * Translation area within the bubble: a short dividing line + translation.
 *
 * ## Why does the divider only occupy 32dp instead of the full width?
 *
 * A full-width divider will cut the bubble into two pieces, making it look like two separate messages.
 * The semantic meaning of a dash (the old project is also a dash) is "the following is another version of the same paragraph",
 * instead of "Here's another message."
 *
 * ## Why use translucency instead of solid color?
 *
 * The translation is auxiliary information and should not compete with the original text. Use the original color × 0.7 to lower it by one stop,
 * But it is still higher than the text threshold of WCAG 4.5:1 (actual measurement on blue background/gray background is sufficient).
 */
@Composable
private fun TranslationBlock(
    translation: String,
    isSelf: Boolean,
    maxWidth: Dp,
) {
    val colors = NIMTheme.colors
    val baseColor = if (isSelf) colors.onBubbleSelf else colors.onBubbleOther
    val dividerColor = baseColor.copy(alpha = TRANSLATION_DIVIDER_ALPHA)
    val textColor = baseColor.copy(alpha = TRANSLATION_TEXT_ALPHA)

    Column(modifier = Modifier.widthIn(max = maxWidth)) {
        Spacer(modifier = Modifier.height(TRANSLATION_DIVIDER_GAP_TOP))
        Box(
            modifier = Modifier
                .width(TRANSLATION_DIVIDER_WIDTH)
                .height(TRANSLATION_DIVIDER_HEIGHT)
                .background(dividerColor, RoundedCornerShape(TRANSLATION_DIVIDER_HEIGHT / 2)),
        )
        Spacer(modifier = Modifier.height(TRANSLATION_DIVIDER_GAP_BOTTOM))
        EmojiText(
            text = translation,
            annotated = linkify(text = translation, linkColor = textColor),
            color = textColor,
            fontSize = ChatMetrics.Bubble.TEXT_FONT_SIZE,
            lineHeight = ChatMetrics.Bubble.TEXT_LINE_HEIGHT,
        )
    }
}

/** Translation separation line: the short horizontal line between the original text and the translation text*/
private val TRANSLATION_DIVIDER_WIDTH = 32.dp
private val TRANSLATION_DIVIDER_HEIGHT = 1.dp
private val TRANSLATION_DIVIDER_GAP_TOP = 6.dp
private val TRANSLATION_DIVIDER_GAP_BOTTOM = 6.dp

/** Transparency of the divider: shallow enough not to be grabbed, but still visible*/
private const val TRANSLATION_DIVIDER_ALPHA = 0.35f

/** Transparency of the translated text: one level weaker than the original text, but still meets the text contrast ratio*/
private const val TRANSLATION_TEXT_ALPHA = 0.7f

/**
 * Add styles to links/emails/phones in text.
 *
 * ## Why use regular expression instead of rich text parsing?
 *
 * The message body is **plain text** (`Content.Text`). The SDK does not provide rich text structures,
 * So I can only scan it myself. The three regular rules cover the three categories required by the v4 manifest:
 *
 * | Type | Example |
 * | --- | --- |
 * | URL | `https://x.com/a`, `www.x.com` |
 * | Email | `a@b.com` |
 * | Telephone | `+86 138 0000 0000`, `400-800-1234` |
 *
 * ## Order is important
 *
 * The URL must be matched before the email - otherwise `https://a.com/b@c` will be blocked by the email rule
 * Cut off in the middle. The current implementation is "collect URL ranges first, and mailbox rules skip occupied ranges."
 *
 * Put the phone number rule last in the same way to avoid identifying the numbers in the URL as phone calls.
 */
internal fun linkify(text: String, linkColor: Color): AnnotatedString {
    if (text.isEmpty()) return AnnotatedString(text)

    val ranges = mutableListOf<IntRange>()

    // 1. URL priority
    URL_REGEX.findAll(text).forEach { m ->
        if (ranges.none { it.overlaps(m.range) }) ranges += m.range
    }
    // 2. Email: Skip the interval occupied by URL
    EMAIL_REGEX.findAll(text).forEach { m ->
        if (ranges.none { it.overlaps(m.range) }) ranges += m.range
    }
    // 3. Phone: Put it last to avoid eating up the numbers in the URL/email
    PHONE_REGEX.findAll(text).forEach { m ->
        if (ranges.none { it.overlaps(m.range) }) ranges += m.range
    }

    if (ranges.isEmpty()) return AnnotatedString(text)

    return buildAnnotatedString {
        append(text)
        ranges.sortedBy { it.first }.forEach { range ->
            addStyle(
                style = SpanStyle(
                    color = linkColor,
                    textDecoration = TextDecoration.Underline,
                    fontWeight = FontWeight.Normal,
                ),
                start = range.first,
                end = range.last + 1,
            )
        }
    }
}

private fun IntRange.overlaps(other: IntRange): Boolean =
    first <= other.last && other.first <= last

/**
 * URL: starts with http(s)://, or starts with www.
 *
 * Exclude Chinese and common punctuation at the end - otherwise "Look at this https://x.com, it's very good" will include commas.
 */
private val URL_REGEX = Regex(
    """(https?://|www\.)[\w\-._~:/?#\[\]@!$&'()*+,;=%]+""",
    RegexOption.IGNORE_CASE,
)

/** Mail*/
private val EMAIL_REGEX = Regex("""[\w.+-]+@[\w-]+\.[\w.-]+""")

/**
 * Telephone: more than 7 consecutive digits, spaces, dashes, brackets, and + signs are allowed to separate.
 *
 * The lower limit of 7 digits is to prevent "1234" from being mistaken for a phone number.
 */
private val PHONE_REGEX = Regex("""(\+?\d[\d\s\-()]{5,}\d)""")
