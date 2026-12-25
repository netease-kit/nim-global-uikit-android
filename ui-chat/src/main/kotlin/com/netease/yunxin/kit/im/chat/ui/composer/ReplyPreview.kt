/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.composer

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.message.QuotedMediaPreview
import com.netease.yunxin.kit.chatcore.message.QuotedMessage
import com.netease.yunxin.kit.im.chat.ui.bubble.QuotedMediaPreviewRow
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import com.netease.yunxin.kit.im.chat.ui.quotedTextOf

/**
 * The "Replying" preview bar above the input field (Design Draft 413:195, rewritten on 2026-12-15).
 *
 * ## Structure (single-layer stroke, confirmed by user 2026-12-15)
 *
 * ```
 * ┌─ 1px stroke (divider color), padding 12/12/4/4, no background ─┐ ┌────┐
 * │ Replying to <sender> │ │ ✕ │ ← 32×32 hot zone
 * │ <Cited text, single line omitted> │ │ │ 14dp Union cross
 * │ (Bubble rounded corners 20/20/20/lower left 4, no background, text laid out directly) │ └────┘
 * └─────────────────────────────────────────────────────┘
 * ```
 *
 * Wait a minute - the stroke in the ASCII above only covers the left half. In fact, the outer frame Box draws the entire stroke**
 * (enclose text + close key), the close key is inside the stroke ** (413:195 stroke is on the outermost layer
 * On the Frame, after padding 12/12 are "bubble + Nav" two children).
 *
 * ## Why was the old version of the three-tier structure deleted?
 *
 * Old implementation (v4 early draft): gray bottom block + embedded white bubble + blue vertical bar on the left.
 * New draft 413:195 is **single layer**: only 1px light gray stroke is drawn on the outer frame, internal bubbles are **no background**,
 * No vertical bars. User 2026-12-15 Confirm item by item (delete vertical bar / stroke divider token /
 * The outer frame is transparent/the closing icon is unified (Union cross).
 *
 * The 4dp sharp corner of the lower left corner is pasted on the starting point of the input box, with the semantic meaning "this sentence is a reply to the content that will be posted in the input box below";
 * Compose’s `RoundedCornerShape(topStart/…/bottomStart)` parameter changes with
 * LayoutDirection mirror, RTL lower corners automatically appear on the right.
 *
 * ## Why is the title a template instead of a bare name?
 *
 * The text of the design draft "Replying to Lucas Reed" is in English. Go in five languages
 * `chat_replying_to` (=「Reply %1$s」) template, Arabic and other word order differences can also be sorted.
 *
 * ## The boundary with the quoted block (QuotedBlock) in the bubble
 *
 * This component only takes care of the preview bar above the input area; the quote block in the message bubble still uses the old Quote structure**.
 * The two do not affect each other.
 *
 * @param quote the message being replied to
 * @param onCancel click the close button
 */
@Composable
fun ReplyPreview(
    quote: QuotedMessage,
    onCancel: () -> Unit,
    onMediaClick: ((QuotedMediaPreview) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = NIMTheme.colors
    val m = ChatMetrics.ReplyBar

    // There is only one stroke on the top edge (user 2026-12-15: "Remove the left, right and bottom borders").
    //
    // To achieve a non-full frame border and then cover the three sides - `drawBehind` is the most direct way to draw a line on the top by hand:
    // Line width 1dp, color divider, span full width only at top.
    //
    // 0 spacing between the entire left and right edges of the screen (user: "Remove the spacing between the left and right borders and the screen"),
    // That is, the component is full in the horizontal direction.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = m.TOP_GAP, bottom = m.BOTTOM_GAP)
            .drawBehind {
                drawLine(
                    color = colors.divider,
                    start = Offset(x = 0f, y = 0f),
                    end = Offset(x = size.width, y = 0f),
                    strokeWidth = m.BORDER_WIDTH.toPx(),
                )
            }
            .padding(horizontal = m.PADDING_H, vertical = m.PADDING_V),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(m.CLOSE_GAP),
        ) {
            // ── Left: text bubble (no background)──
            //
            // Increased spacing between two lines (user 2026-12-15): Changed from line-height natural spacing to explicit 2dp.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 0.dp),
                verticalArrangement = Arrangement.spacedBy(m.LINE_SPACING),
            ) {
                Text(
                    text = stringResource(R.string.chat_replying_to, quote.senderName),
                    color = colors.onSurface,
                    fontSize = m.FONT_SIZE.sp,
                    lineHeight = m.LINE_HEIGHT.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val preview = quote.preview
                if (preview != null && !quote.deleted) {
                    QuotedMediaPreviewRow(
                        preview = preview,
                        onClick = onMediaClick?.let { click -> { click(preview) } },
                    )
                } else {
                    Text(
                        text = quotedTextOf(quote),
                        color = colors.onSurface,
                        fontSize = m.FONT_SIZE.sp,
                        lineHeight = m.LINE_HEIGHT.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // ── Right: Close button (Union cross, 32×32 hot zone/14dp icon, circular water ripple)──
            Box(
                modifier = Modifier
                    .size(m.CLOSE_SIZE)
                    .clip(RoundedCornerShape(m.CLOSE_SIZE / 2))
                    .clickable(onClick = onCancel),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = NIMTheme.icons.close.resolve(),
                    contentDescription = stringResource(R.string.chat_reply_cancel),
                    tint = colors.onSurface,
                    modifier = Modifier.size(m.CLOSE_ICON_SIZE),
                )
            }
        }
    }
}
