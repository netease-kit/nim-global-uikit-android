/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.list

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics

/**
 * below the bubble Mark mark：「📌 Aisha Patel Marked」。
 *
 * ## location（User 2026-12-14 determined）
 *
 * > 「Mark The logo and copy are below the bubble，If you have an emoticon reply，Then under the emoticon reply」
 *
 * vertical order：**Bubbles → Emoticon bar → Bank of China**。by `MessageRow` of `Column` guarantee。
 *
 * ## Width（User 2026-12-14 determined）
 *
 * > 「The two widths do not affect each other，But the maximum width cannot be exceeded」
 *
 * Two meanings：
 * 1. **Does not participate in bubble width calculation** —— so it's not there `MessageRow` of `Layout` inside，
 *       Rather `Column` independent child of。How wide should the bubble be?。
 * 2. **You can't exceed the limit yourself** —— by [maxWidth] Give a hard upper limit，Omit the excess text。
 *
 * Used in implementation `widthIn(max = maxWidth)` instead of `width(maxWidth)`：
 * The latter will stretch the lines of short copy to full width.，cause「our news Mark The row cannot be pasted to the right」——
 * Because the container is full，`Alignment.End` There is no movable margin。
 *
 * ## Align（User 2026-12-14 determined，2026-12-23 adjust）
 *
 * > 「Our news Mark Keep right，The opponent is on the left」
 *
 * Keep left/Right by outer layer `Column(horizontalAlignment)` Complete，This component is only responsible for internal arrangement。
 * User 2026-12-23 clear：**The messages sent by yourself are also from left to right:
 * icon → Operator name → Marked copywriting**，No longer reverses internal order by message direction。
 *
 * ## Pure display，Not to be clicked
 *
 * User 2026-12-14 clear「Pure display，Not to be clicked」。So here**do not receive any onClick**，
 * Don't add it either clickable / ripple —— From the signature, it will be ruled out that it will be mistakenly connected in the future.。
 *
 * ## Accessibility
 *
 * Thumbtacks are purely decorative，`contentDescription = null`；Whole row merge semantics，
 * screen reading「Aisha Patel Marked」instead of「pictures Aisha Patel Marked」。
 *
 * ## left aligned（2026-12-23）
 *
 * No additional horizontal padding：Mark lines and bubbles、Nicknames share the same content column left edge，
 * with the entire message item Keep the spacing consistent on the left side of。
 *
 * @param operatorName Display name of the tag operator（Parse according to the same set of name rules of the message sender's name）。
 *     If empty, only show pins；Will not fall back to the original message sender name
 * @param maxWidth Maximum width limit（Follow the maximum width of the bubble，Not the actual width of the bubble）
 */
@Composable
internal fun MarkBadge(
    operatorName: String,
    maxWidth: Dp,
    modifier: Modifier = Modifier,
) {
    // When the tagged person's name is not parsed, only the thumbtack is displayed.：Cannot be replaced with the original message sender's name，
    // Otherwise, the wrong person will be prompted.。
    val text = if (operatorName.isBlank()) {
        ""
    } else {
        stringResource(R.string.chat_msg_marked, operatorName)
    }

    Row(
        modifier = modifier
            .widthIn(max = maxWidth)
            .height(ChatMetrics.MarkBadge.ROW_HEIGHT)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // All messages in the same order：icon → Operator name → Marked。
        MarkIcon()
        if (text.isNotEmpty()) {
            Spacer(modifier = Modifier.width(ChatMetrics.MarkBadge.ICON_TEXT_GAP))
            MarkText(text = text)
        }
    }
}

/** Thumbtack body。Pure decoration，Not participating in screen reading。*/
@Composable
private fun MarkIcon() {
    Icon(
        imageVector = NIMTheme.icons.mark.resolve(),
        contentDescription = null,
        tint = NIMTheme.colors.markAccent,
        modifier = Modifier
            .size(ChatMetrics.MarkBadge.ICON_SIZE)
            .clearAndSetSemantics {},
    )
}

/**
 * copywriting。
 *
 * Single line trailing omitted：name may be long（especially arabic/French translation），
 * If not cut off, it will break. [MarkBadge] of `widthIn` upper limit、Make the entire row full width。
 */
@Composable
private fun MarkText(text: String) {
    Text(
        text = text,
        fontSize = ChatMetrics.MarkBadge.FONT_SIZE.sp,
        lineHeight = (ChatMetrics.MarkBadge.FONT_SIZE * ChatMetrics.MarkBadge.LINE_HEIGHT_RATIO).sp,
        color = NIMTheme.colors.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.semantics {
            // Explicitly read the full text to the screen：Visually truncated by ellipsis，Semantics should not follow truncation
            contentDescription = text
        },
    )
}
