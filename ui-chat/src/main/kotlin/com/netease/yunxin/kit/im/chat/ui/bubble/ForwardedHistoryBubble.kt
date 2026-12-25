/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.bubble

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics

/**
 * Merge forwarded (chat history) message bubbles (Design Draft 413:2673).
 *
 * ## Structure (design draft fact, not speculation)
 *
 * ```
 * ┌──────────────────────────────────────┐
 * │ ┃ Group Chat Conversation │ ← Title 15sp Line height 150% #111111
 * │ ┃ Lucas Reed: Hello, I am the... │ ← Summary 12sp Line Height 16 #333333
 * │ ┃ Liam Carter: Hi, I'm in char… │ ← Maximum 3 lines (user confirmation)
 * └───────────────────────────────────────┘
 *    ↑ Vertical bar 2dp rounded corners 4, color = NIMTheme.colors.forwardedHistoryBar
 * ```
 *
 * The bubble background color and rounded corners (the sharp corner shape of TL4/TR20) are uniformly processed by the outer layer `ChatBubble`.
 * Only content blocks are rendered here: vertical bars + text columns.
 *
 * ## Data and loading (old project `MultiForwardAttachment` fact)
 *
 * The title and summary are delivered with the message attachment raw, and **rendering does not require any network requests**.
 * Real asynchronous (downloading chat record files) belongs to the subsequent "click to see details" and is not done at this stage.
 *
 * ## Why text color is derived from bubble token
 *
 * - Title = `onBubbleOther/OnBubbleSelf` (text level: Default skin #111111)
 * - Abstract = Downgrade the text color by one level (old project #333333 = slightly lighter gray than the title)
 * Hard-written text will be unreadable on dark skin and must be tokenized.
 *
 * @param content Merge and forward message content
 * @param isSelf Whether it is posted by yourself (determines the text color branch)
 */
@Composable
fun ForwardedHistoryBubble(
    content: Content.ForwardedHistory,
    isSelf: Boolean,
    modifier: Modifier = Modifier,
) {
    val m = ChatMetrics.ForwardedHistoryBubble
    val colors = NIMTheme.colors
    val titleColor = if (isSelf) colors.onBubbleSelf else colors.onBubbleOther
    // The abstract is one step shallower than the main text (old project fixed #333333 vs title #111111):
    // Compose has no alpha fusion API and directly approximates the text color with 60% opacity.
    val abstractColor = titleColor.copy(alpha = 0.73f)

    // Title: The sessionName is missing and the fallback "chat history" (the old project also covers when getSessionName is empty)
    val title = if (content.sessionName.isBlank()) {
        androidx.compose.ui.res.stringResource(R.string.chat_forward_history_name_fallback)
    } else {
        androidx.compose.ui.res.stringResource(
            R.string.chat_forward_history_title,
            content.sessionName,
        )
    }

    Row(
        modifier = modifier
            // The maximum width is unified with all messages to 288dp (Row.BUBBLE_MAX_WIDTH);
            // The original fixed width of 298dp for merged forwarding is greater than 288, and MIN_WIDTH has automatically converged to 288.
            // The horizontal padding is 12dp provided by the outer ChatBubble, where PADDING_H=0 avoids stacking into 24dp.
            .widthIn(min = m.MIN_WIDTH, max = m.MAX_WIDTH)
            .padding(
                start = m.PADDING_H,
                end = m.OUTER_RIGHT_COMPENSATE,
                top = m.PADDING_V,
                bottom = m.PADDING_V,
            ),
        horizontalArrangement = Arrangement.spacedBy(m.BAR_GAP),
    ) {
        // Left vertical bar: 2dp wide, full height with text column
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .width(m.BAR_WIDTH)
                .fillMaxHeight()
                .clip(RoundedCornerShape(m.BAR_CORNER))
                .background(colors.forwardedHistoryBar),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(m.TITLE_TO_ABSTRACT_GAP),
        ) {
            Text(
                text = title,
                color = titleColor,
                fontSize = m.TITLE_FONT_SIZE.sp,
                lineHeight = m.TITLE_LINE_HEIGHT.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            content.abstracts
                .take(m.ABSTRACT_MAX_LINES)
                .forEach { abstract ->
                    Text(
                        text = androidx.compose.ui.res.stringResource(
                            R.string.chat_forward_history_item,
                            abstract.senderNick,
                            abstract.content,
                        ),
                        color = abstractColor,
                        fontSize = m.ABSTRACT_FONT_SIZE.sp,
                        lineHeight = m.ABSTRACT_LINE_HEIGHT.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
        }
    }
}
