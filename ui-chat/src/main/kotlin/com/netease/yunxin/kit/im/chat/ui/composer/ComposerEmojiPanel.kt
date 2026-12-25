/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.composer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.message.UnicodeEmojiCatalog
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics

/**
 * Input area expression panel.
 *
 * Keep the existing input field layout of the project: 7-column scrolling grid + bottom tab, without introducing HTML preview page
 * Category column or picture expression placeholder. Emoji content comes from UnicodeEmojiCatalog.entries.
 */
@Composable
fun ComposerEmojiPanel(
    onPick: (String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val m = ChatMetrics.EmojiPanel
    val colors = NIMTheme.colors
    val entries = remember { UnicodeEmojiCatalog.entries }

    Column(
        modifier = modifier
            .width(m.WIDTH)
            .height(m.HEIGHT)
            .clip(RoundedCornerShape(m.CORNER))
            .background(colors.surface),
    ) {
        Spacer(modifier = Modifier.height(m.GRID_TOP_PADDING))
        LazyVerticalGrid(
            columns = GridCells.Fixed(m.COLUMNS),
            modifier = Modifier
                .padding(horizontal = m.CONTENT_PADDING_H)
                .fillMaxWidth()
                .height(m.GRID_HEIGHT),
            horizontalArrangement = Arrangement.spacedBy(m.COLUMN_GAP),
            verticalArrangement = Arrangement.spacedBy(m.ROW_GAP),
        ) {
            items(entries) { entry ->
                EmojiSlot(emoji = entry.unicode, onClick = { onPick(entry.unicode) })
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(m.DIVIDER_HEIGHT)
                .background(colors.divider),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(m.TAB_BAR_HEIGHT)
                .padding(horizontal = m.CONTENT_PADDING_H),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = NIMTheme.icons.menu.emojiTab.resolve(),
                contentDescription = null,
                tint = colors.onSurface,
                modifier = Modifier.size(m.TAB_ICON_SIZE),
            )
            EmojiDeleteSlot(onClick = onDelete)
        }
    }
}

@Composable
private fun EmojiSlot(emoji: String, onClick: () -> Unit) {
    val m = ChatMetrics.EmojiPanel
    Box(
        modifier = Modifier
            .size(m.SLOT_SIZE)
            .clip(RoundedCornerShape(m.SLOT_CORNER))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = emoji,
            color = NIMTheme.colors.onSurface,
            fontSize = m.EMOJI_FONT_SIZE.sp,
            lineHeight = m.EMOJI_FONT_SIZE.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.wrapContentSize(unbounded = true),
        )
    }
}

@Composable
private fun EmojiDeleteSlot(onClick: () -> Unit) {
    val m = ChatMetrics.EmojiPanel
    val colors = NIMTheme.colors
    Box(
        modifier = Modifier
            .size(m.TAB_BAR_HEIGHT)
            .clip(RoundedCornerShape(m.SLOT_CORNER))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "⌫",
            color = colors.onSurfaceVariant,
            fontSize = m.DELETE_FONT_SIZE.sp,
            textAlign = TextAlign.Center,
        )
    }
}
