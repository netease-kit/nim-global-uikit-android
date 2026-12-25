/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.bubble

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.message.MessageStatus
import com.netease.yunxin.kit.chatcore.util.NIMFileUtils
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import androidx.compose.ui.Modifier

/**
 * File message bubble.
 *
 * ## Structure (align old project `chat_file_message`)
 *
 * ```
 * ┌────────────────────────────────┐
 * │ ┌────┐ file name.pdf │ type icon 44×44 + file name 14sp
 * │ │PDF │ 1.2 MB │ Size 11sp
 * │ └────┘ │
 * └────────────────────────────────┘
 *  Width = maximum width of text bubble, padding 12/8
 * ```
 *
 * The file name can be one line at most, and the middle is omitted when it exceeds the width; the file size is fixed below the file name.
 *
 * ## Why is the width no longer fixed at 200?
 *
 * Originally written to death `200dp` (same width as the picture group). But user 2026-12-07 requested
 * "The maximum length of file messages is the same as the maximum length of text messages"——
 * File bubbles now use `ChatMetrics.FileBubble.MIN_WIDTH` / `MAX_WIDTH`
 * Two fixed width constraints, no longer dynamic calculation at runtime based on screen width and ratio; the file name is between the two
 * Natural measured stretch.
 *
 * Images/videos remain at 200: that's the intrinsic size of the media, not the same as text.
 *
 * ## Three-state display (old project behavior, must be aligned)
 *
 * | Status | Second line | Icon area |
 * | --- | --- | --- |
 * | Sending | `45%` | File type icon (progress percentage is still on the second line) |
 * | Failure | "Failed to send" | Red exclamation point (drawn outside the MessageRow) |
 * | Success | `1.2 MB` | File type icon |
 *
 * Why does the send show percentage instead of size: files may be tens of MB,
 * What users are most concerned about is "how long", not "how big".
 *
 * @param content file content
 * @param isSelf determines the text color
 * @param status sending status, determines what is displayed in the second line
 * @param progress Upload progress 0..100
 */
@Composable
fun FileBubble(
    content: Content.File,
    isSelf: Boolean,
    status: MessageStatus,
    progress: Int,
    downloadProgress: Int = 0,
    modifier: Modifier = Modifier,
) {
    val m = ChatMetrics.FileBubble
    val colors = NIMTheme.colors
    val primaryInk = if (isSelf) colors.onBubbleSelf else colors.onBubbleOther
    val failedText = stringResource(R.string.chat_send_failed)

    Row(
        modifier = modifier
            // Clicks and long presses are handled uniformly by the outer layer of MessageRow to avoid nested clickables consuming long press events.
            // Uses fixed constant constraints and does not rely on screen width, scale, or caller dynamic calculations.
            // Row layouts may receive minWidth=0 when measured at the parent, wrapContentWidth must be declared,
            // Otherwise the result of widthIn(min = 210) may still be stretched by the parent to the available width of the page.
            .wrapContentWidth(Alignment.Start)
            .widthIn(
                min = m.MIN_WIDTH,
                max = m.MAX_WIDTH,
            )
            .padding(horizontal = m.PADDING_H, vertical = m.PADDING_V),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center) {
            FileTypeIcon(
                name = content.name,
                modifier = Modifier.size(m.ICON_SIZE),
            )
            if (downloadProgress in 1..99) {
                val progressColor = NIMTheme.colors.primary
                val stroke = with(LocalDensity.current) { 3.dp.toPx() }
                Canvas(Modifier.size(m.ICON_SIZE).padding(2.dp)) {
                    drawArc(
                        color = progressColor,
                        startAngle = -90f,
                        sweepAngle = downloadProgress * 3.6f,
                        useCenter = false,
                        style = Stroke(width = stroke),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(m.ICON_GAP))

        Column(
            // The file list uses its own width to participate in line measurement; only when the file name exceeds 330dp
            // The ellipsis is triggered by FileBubble's widthIn(max) after the cap.
            // weight(1f, fill = false) ensures that when the file name is too short, it only occupies the content width.
            // If Column does not exist, the remaining space will be allocated by Row, causing the bubble to be widened.
            modifier = Modifier.weight(1f, fill = false),
        ) {
            Text(
                text = content.name,
                fontSize = m.NAME_FONT_SIZE.sp,
                color = primaryInk,
                maxLines = 1,
                // Long file names keep the beginning and end, hide the middle, and have a maximum of one line (confirmed by user 2026-12-22).
                overflow = TextOverflow.MiddleEllipsis,
            )
            Spacer(modifier = Modifier.height(m.LINE_GAP))
            Text(
                text = if (downloadProgress in 1..99) "$downloadProgress%" else metaTextOf(content.size, status, progress, failedText),
                fontSize = m.META_FONT_SIZE.sp,
                // Reduce transparency of secondary information: the file name is the protagonist
                color = primaryInk.copy(alpha = META_ALPHA),
            )
        }
    }
}

/**
 * Second line of copy.
 *
 * The pure function is used to facilitate single testing - the rule "Display percentage during sending"
 * The old project was written in ViewHolder, mixed with the View life cycle, making it difficult to verify.
 *
 * @param failedText The text when failed. Obtained from resources by the UI layer (to support five languages),
 *   Pure functions themselves do not have hard-coded copywriting
 */
internal fun metaTextOf(
    size: Long,
    status: MessageStatus,
    progress: Int,
    failedText: String,
): String = when (status) {
    MessageStatus.SENDING -> "$progress%"
    MessageStatus.FAILED -> failedText
    MessageStatus.SUCCESS -> NIMFileUtils.formatSize(size)
}

/** The opacity of secondary information relative to the main text*/
private const val META_ALPHA = 0.6f
