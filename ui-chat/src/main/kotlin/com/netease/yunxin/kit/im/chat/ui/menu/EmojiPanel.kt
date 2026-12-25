/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.message.UnicodeEmojiCatalog
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import com.netease.yunxin.kit.im.chat.ui.reaction.ReactionIcon

/**
 * The complete emoticon panel expanded by long pressing the menu。
 *
 * Keep what you have UI：7 Column scrolling grid + bottom tab。The content of the main library comes from UnicodeEmojiCatalog.entries，
 * Not introduced HTML Extra category column on preview page。
 */
@Composable
fun EmojiPanel(
    onPick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NIMTheme.colors
    val panel = ChatMetrics.EmojiPanel
    val allEntries = remember { UnicodeEmojiCatalog.entries }

    Column(
        modifier = modifier
            .width(panel.WIDTH)
            .height(panel.HEIGHT)
            .clip(RoundedCornerShape(panel.CORNER))
            .background(colors.surface)
            .padding(horizontal = panel.CONTENT_PADDING_H),
    ) {
        Spacer(modifier = Modifier.height(panel.GRID_TOP_PADDING))
        LazyVerticalGrid(
            columns = GridCells.Fixed(panel.COLUMNS),
            modifier = Modifier
                .fillMaxWidth()
                .height(panel.GRID_HEIGHT),
            horizontalArrangement = Arrangement.spacedBy(SLOT_GAP),
            verticalArrangement = Arrangement.spacedBy(SLOT_GAP),
        ) {
            items(allEntries) { entry ->
                EmojiSlot(index = entry.wireId, onPick = onPick)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(panel.DIVIDER_HEIGHT)
                .background(colors.divider),
        )

        EmojiTabBar()
    }
}

@Composable
internal fun EmojiTabBar() {
    val colors = NIMTheme.colors
    val panel = ChatMetrics.EmojiPanel
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(panel.TAB_BAR_HEIGHT)
            .padding(start = panel.TAB_FIRST_START),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(panel.TAB_STEP - panel.TAB_ICON_SIZE),
    ) {
        Box(
            modifier = Modifier.size(panel.TAB_ICON_SIZE),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = NIMTheme.icons.menu.emojiTab.resolve(),
                contentDescription = null,
                tint = colors.onSurface,
                modifier = Modifier.size(panel.TAB_ICON_SIZE),
            )
        }
    }
}

@Composable
private fun EmojiSlot(index: Long, onPick: (Long) -> Unit) {
    Box(
        modifier = Modifier
            .size(ChatMetrics.EmojiPanel.SLOT_SIZE)
            .clip(RoundedCornerShape(SLOT_CORNER))
            .clickable { onPick(index) },
        contentAlignment = Alignment.Center,
    ) {
        ReactionIcon(index = index, size = ChatMetrics.EmojiPanel.EMOJI_SIZE)
    }
}

private val SLOT_GAP = ChatMetrics.EmojiPanel.SLOT_STEP - ChatMetrics.EmojiPanel.SLOT_SIZE
private val SLOT_CORNER = 8.dp
