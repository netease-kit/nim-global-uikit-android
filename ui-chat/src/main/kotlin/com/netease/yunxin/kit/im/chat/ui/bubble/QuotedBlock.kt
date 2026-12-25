/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.bubble

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.message.QuotedMessage
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import com.netease.yunxin.kit.im.chat.ui.quotedTextOf
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier

/**
 * Quote blocks embedded in bubbles (design draft screen 29/30/31).
 *
 * ## Three-layer structure (all from the original text of screen 29, not speculation)
 *
 * ```
 * ┌────────────────────────────────────────┐ Quotation block 310×40 r=8
 * │ ▏ ┌──────────────────────────────────┐ │
 * │ ▏ │ Lucas Reed: Hello, I am the... │ │ Inline bubbles 168×32 r=20/20/20/4 @ (12,4)
 * │ ▏ └──────────────────────────────────┘ │
 * └──────────────────────────────────────────┘
 *  ↑ vertical bar 2×28 r=4 @ (2,6)
 * ```
 *
 * ⚠️ **The layer of embedded bubbles is the easiest to leak**: it makes a reduced copy of the bubble shape of the original message.
 * With the same 20 rounded corners + 4 pointed corners. Without it, the quotation block will only consist of "one vertical line + two lines of gray text".
 * One layer of visual thickness difference from the design draft.
 *
 * ## Why are all colors derived from bubble color?
 *
 * The quote block sits inside the bubble, and the bubble background color is different in three sets of skins (green/grey/dark gray).
 * The gray color is dirty on the green background and cannot be read clearly on the dark background. So:
 *
 * - Built-in bubble bottom = Bubble bottom overlay 8% text color (slightly one step darker than the bubble, creating a "sunken" feeling)
 * - text = text color × 0.6
 *
 * ## Why `lineHeight` uses 20 instead of 26 in the design draft
 *
 * See the description of [ChatMetrics.Quote.LINE_HEIGHT]: Web's 26 is the line box height,
 * Compose's lineHeight directly calculates the line spacing. If copied, it will explode into a 40-high block.
 *
 * @param quote quote data
 * @param isSelf determines whether the color is taken from `onBubbleSelf` or `onBubbleOther`
 * @param maxWidth maximum width, calculated and passed in by MessageRow
 * @param onClick click to jump to the original message; null means not clickable
 */
@Composable
fun QuotedBlock(
    quote: QuotedMessage,
    isSelf: Boolean,
    maxWidth: Dp,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    /**
     * Extra left offset of vertical bar relative to content area after bubble padding (2026-12-15 unified spacing).
     *
     * For value rules, see the table in the `BubbleWithQuote.contentInsetsStart` comment:
     * The type of content-controlled horizontal padding (voice 12 / file 12) is passed in this value.
     * Vertical bars must be aligned with the actual left edge of this type of text; default 0 = aligned with bubble padding.
     */
    stripeOffset: Dp = 0.dp,
) {
    // ## Color (2026-12-15 user specified, distinguishes sending/receiving)
    //
    // - In our bubble: both name and text = text color in the bubble 70% transparency, 12sp
    // - In the opponent's bubble: name = text color in the bubble (black), text = #555555, 12sp
    val isSend = isSelf
    val nameColor = if (isSend) {
        quoteContentColor(isSelf).copy(alpha = SELF_QUOTE_ALPHA)
    } else {
        quoteContentColor(isSelf)
    }
    val bodyColor = if (isSend) {
        quoteContentColor(isSelf).copy(alpha = SELF_QUOTE_ALPHA)
    } else {
        QUOTE_BODY_DARK
    }
    // Vertical bar color (2026-12-15 user specified): receiver = engineering blue (primary token),
    // The sender remains unchanged (the text color inside the bubble is solid).
    val stripeColor = if (isSelf) quoteColorSolid(isSelf) else NIMTheme.colors.primary
    val fontSize = ChatMetrics.Quote.FONT_SIZE.sp

    // ## The width is adaptive according to the content, not full (2026-12-08 user request)
    //
    // User's original words: "The length of the entire message is determined based on the longest part of the text content, rather than directly displaying the longest length."
    //
    // Before using `fillMaxWidth()`, the reference block always occupied the bubble width——
    // Short quotes (such as "OK") will also pull up a long gray bar and look empty.
    //
    // Now the outer layer `wrapContentWidth()` + `widthIn(max)`:
    // - The content is short → the block is short (follow the longest Text)
    // - Long content → capped at `maxWidth` (without overflowing bubbles)
    //
    // Use `heightIn(min = BLOCK_HEIGHT)` instead of fixed `height` for height (2026-12-08):
    // The user requires that the top and bottom of the inner background be 8, and the height of the inner content must be 28 → 44 to accommodate it.
    // Fixing 40 will squeeze the inner layer to 24, and the two lines of text will overflow the rounded bottom.
    // Use min to keep it from collapsing when the content is short, and allow it to be lifted up by the content.
    Box(
        modifier = modifier
            .widthIn(max = maxWidth)
            .wrapContentWidth(Alignment.Start)
            // 2026-12-15 User requested "Set the bottom spacing of the reply content to 0":
            // The height of min is completely cancelled. The height is completely determined by the content naturally. The quotation block and the main text
            // Leave only BubbleWithQuote in between and explicit BLOCK_TO_TEXT_GAP.
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.CenterStart,
    ) {
        // ── Spacing and cutting protection (unified structure after three revisions on 2026-12-15)──
        //
        // ## Why must 4dp be left at the top and bottom (fix for vertical bars being cut off)
        //
        // Speech bubble paddingV=0 (waveform welt design), if the reference block Row itself is no longer
        // Leave a top margin, and the content is arranged from the top edge of the bubble; and ChatBubble has clip (rounded corner 20)——
        // **The arc in the upper left corner is closed within the height range of 0~20dp**, and the top of the vertical bar (on the far left) is exactly
        // Falling into the arc scimitar area, a piece was cut off by the bubble - this is the "vertical bar when replying to text with voice"
        // "Truncated" root cause. When text bubble paddingV=8, the arc does not invade the content area.
        // Therefore, the same vertical bar displays normally in the text bubble, but is cropped in the speech bubble, and appears
        // The phenomenon of "different message types are different".
        //
        // Fix: Leave QUOTE_ROW_V(4dp) above and below the Row to absorb its own height. so
        // ① Any reference content of bubble type will not enter the arc scimitar area;
        // ②"Bottom spacing 0" is obtained by removing the outer layer heightIn(min=40) + BubbleWithQuote
        //   Explicit gap implementation - the user refers to "the relationship of the quoted block as a whole to the text below",
        //   Row internal visual padding does not belong to that "lower spacing".
        //
        // ## Horizontal (maintain the unified coordinate system rules of the previous wheel)
        // - The vertical bar offsets itself by 0 → the left edge is flush with the text (bubble padding is the only source)
        // - Vertical bar → text 6dp (STRIPE_TO_TEXT_GAP)
        Row(
            modifier = Modifier
                .padding(
                    // Vertical bar left offset: The caller passes in the message according to the type (voice/file=12dp content padding,
                    // Text/image=0 bubble padding). See the coordinate system table for parameter annotations.
                    start = stripeOffset,
                    end = ChatMetrics.Quote.INNER_INSET,
                    top = ChatMetrics.Quote.QUOTE_ROW_V,
                    bottom = ChatMetrics.Quote.QUOTE_ROW_V,
                )
                .wrapContentWidth(Alignment.Start),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ChatMetrics.Quote.STRIPE_TO_TEXT_GAP),
        ) {
            // Vertical bars: 2×28 r4; receiver=engineering blue primary, sender=text color solid color
            Box(
                modifier = Modifier
                    .width(ChatMetrics.Quote.BAR_WIDTH)
                    .height(ChatMetrics.Quote.STRIPE_HEIGHT)
                    .background(
                        color = stripeColor,
                        shape = RoundedCornerShape(ChatMetrics.Quote.STRIPE_CORNER),
                    ),
            )

            Column(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.Center,
            ) {
                // Name line: sender = white 70%, receiver = dark color consistent with the text
                Text(
                    text = "${quote.senderName}：",
                    color = nameColor,
                    fontSize = fontSize,
                    lineHeight = ChatMetrics.Quote.LINE_HEIGHT.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val preview = quote.preview
                if (!quote.deleted && preview != null) {
                    QuotedMediaPreviewRow(
                        preview = preview,
                        modifier = Modifier.widthIn(max = maxWidth),
                        onClick = onClick,
                    )
                } else {
                    Text(
                        text = if (quote.deleted) {
                            stringResource(R.string.chat_quote_deleted)
                        } else {
                            quotedTextOf(quote)
                        },
                        color = bodyColor,
                        fontSize = fontSize,
                        lineHeight = ChatMetrics.Quote.LINE_HEIGHT.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Quote text color (baseline).
 *
 * Our side = `onBubbleSelf`, the other party = `onBubbleOther`;
 * The specific display will be processed at the call location according to the 2026-12-15 user rules:
 * Sender 70% transparency, receiver name in original color.
 */
@Composable
private fun quoteContentColor(isSelf: Boolean): Color =
    if (isSelf) NIMTheme.colors.onBubbleSelf else NIMTheme.colors.onBubbleOther

/**
 * Transparency of quote text in sender bubble (user 2026-12-15: "White 70% transparency").
 *
 * Colored bubbles with a white background (default skin green/blue bubbles) are "white 70%";
 * `onBubbleSelf` itself is a token. When dark skin is replaced with a light token, it will also be attenuated by 30%.
 * Maintain the hierarchical relationship of "the reference is one level weaker than the text but still of the same color".
 */
private const val SELF_QUOTE_ALPHA = 0.7f

/** Sender vertical bar color: solid color of the text in the bubble (historical behavior, the user has not requested changes)*/
@Composable
private fun quoteColorSolid(isSelf: Boolean): Color = quoteContentColor(isSelf)

/**
 * The color of the reply **text** in the receiver's bubble (user 2026-12-15: "#555555").
 *
 * Fixed color value, no token will be removed as specified by the user. The name color is another `quoteContentColor(false)`
 * (black consistent with message body).
 *
 * ⚠️ Items to be confirmed (not decided for the user): Dark-skinned opponents have dark bubble bottoms (#1F2C34),
 * #555555 has a contrast ratio of about 2.1:1 on it (lower than WCAG AA 4.5:1). Currently, it is strictly executed according to the specified color value;
 * If it needs to be readable in the dark, it will be changed to the dark branch later and use the `onBubbleOther` token.
 */
private val QUOTE_BODY_DARK = Color(0xFF555555)
