/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme

/**
 * Session long press menu item.
 *
 * @param label display copy (localized)
 * @param isDestructive Dangerous operation (deletion), use wrong color
 * @param onClick clickcallback
 */
data class ConversationActionItem(
    val label: String,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * Session long press menu floating layer.
 *
 * Arrange text actions vertically, 44dp each, and use the wrong color for dangerous actions.
 */
@Composable
fun NIMConversationActionMenu(
    items: List<ConversationActionItem>,
    modifier: Modifier = Modifier,
) {
    val colors = NIMTheme.colors
    val typography = NIMTheme.typography

    Column(
        modifier = modifier
            .width(MENU_WIDTH)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface),
    ) {
        items.forEachIndexed { index, item ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clickable { item.onClick() },
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = item.label,
                    style = typography.body,
                    color = if (item.isDestructive) colors.error else colors.onSurface,
                    maxLines = 1,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )

                if (index != items.lastIndex) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp)
                            .height(0.5.dp)
                            .background(colors.divider),
                    )
                }
            }
        }
    }
}

private val MENU_WIDTH = 166.dp
