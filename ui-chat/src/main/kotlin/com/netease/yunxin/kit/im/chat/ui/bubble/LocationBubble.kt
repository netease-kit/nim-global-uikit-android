/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.bubble

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics

/**
 * Map (location) message bubble.
 *
 * ## Geometry (old engineering normal layout fact)
 *
 * ```
 * ┌───────────────────────────────┐ Width 260dp, rounded corners 12dp, 1dp stroke
 * │ Title (16sp, 1 line ellipsis) │ margin 16 / top 12
 * │ address (12sp, 1 line ellipsis) │ margin 16 / bottom 5
 * │ ┌───────────────────────────┐ │ High 88dp, centerCrop
 * │ │Default map image/map cover image │ │
 * │ │ [20dp center mark] │ │
 * │ └───────────────────────────┘ │
 * └────────────────────────────────┘
 * ```
 *
 * Unify the colors and follow the theme token:
 * - The bubble bottom/text color is consistent with the text message (`NIMTheme.colors.bubbleSelf/bubbleOther`,
 *   `onBubbleSelf/onBubbleOther`)
 * - Address secondary color = text color minus transparency
 * - stroke = `NIMTheme.colors.divider`
 *
 * Map cover image: The new project currently only produces static default images (`ic_chat_location_default`).
 * Currently does not connect to the map provider, and does not draw additional center markers.
 *
 * User confirmation: display only, not sending.
 */
@Composable
fun LocationBubble(
    content: Content.Location,
    isSelf: Boolean,
    tailCorner: Boolean = false,
    drawBackground: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val m = ChatMetrics.LocationBubble
    val colors = NIMTheme.colors
    val bodyColor = if (isSelf) colors.onBubbleSelf else colors.onBubbleOther
    val addressColor = bodyColor.copy(alpha = 0.6f)
    // The visual rounded corners of the bubble itself are 12dp according to the normal layout of the old project.
    // But when replying with an emoticon, MessageRow will use the unified `bubbleShape(isSelf, tailCorner)`
    // (20dp / 4dp sharp corners) Draw the background on the outer layer. At this time, the content must be cut according to the same shape.
    // Otherwise the map will have exposed corners at 20/4 rounded corners - the same as ChatBubble's `clip(shape)`.
    val ownShape = RoundedCornerShape(m.CORNER)
    val outerShape = bubbleShape(isSelf = isSelf, tailCorner = tailCorner)
    val clipShape = if (drawBackground) ownShape else outerShape

    Column(
        modifier = modifier
            .width(m.WIDTH)
            .clip(clipShape)
            .then(
                if (drawBackground) {
                    Modifier
                        .background(if (isSelf) colors.bubbleSelf else colors.bubbleOther)
                        .border(m.BORDER_WIDTH, colors.divider, ownShape)
                } else {
                    Modifier
                },
            ),
    ) {
        Spacer(Modifier.height(m.TITLE_TOP_GAP))

        Text(
            text = content.title,
            fontSize = m.TITLE_FONT_SIZE.sp,
            color = bodyColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = m.TEXT_PADDING_H),
        )

        Text(
            text = content.address,
            fontSize = m.ADDRESS_FONT_SIZE.sp,
            color = addressColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = m.TEXT_PADDING_H),
        )

        Spacer(Modifier.height(m.ADDRESS_BOTTOM_GAP))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(m.MAP_HEIGHT),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_chat_location_default),
                contentDescription = stringResource(R.string.chat_location_title),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
