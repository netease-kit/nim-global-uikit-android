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
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.message.UnicodeEmojiCatalog
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import com.netease.yunxin.kit.im.chat.ui.reaction.ReactionIcon
import androidx.compose.material3.Icon
import androidx.compose.ui.res.stringResource
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.chat.R

/**
 * What pops up after clicking the emoticon icon**Expression details panel**。
 *
 * ## Source
 *
 * Ardot `214:1478`（Panel node `214:1513`）：
 *
 * ```
 * ┌──────────────────────────────────────┐  378×240 rounded corners 28 White background
 * │  👍 ❤️ 😅 😊 ⭐ 😆            ＋     │  Quick line 354×40，6 expression + More
 * │ ──────────────────────────────────── │  divider 1px
 * │  😀 😀 😀 😀 😀 😀 😀                 │  grid 354×168，7 Column，scroll
 * └──────────────────────────────────────┘
 * ```
 *
 * ## with input field [EmojiPanel] relationship
 *
 * Both formats**almost the same**，But cannot be merged into one component：
 *
 * | | input field panel | This panel |
 * |---|---|---|
 * | data source | Commonly used Unicode encoding directory | stable wireId parse to Unicode |
 * | click results | will be complete Unicode Insert input box | Send one Unicode Reaction Request |
 * | Quick line | The panel only provides quick selection access | **Reserve**（Design draft `214:1606` Clearly drawn） |
 *
 * Hard merging will cause growth on both sides「This parameter is only useful in certain scenarios」branches，
 * More difficult to maintain than a copy。
 *
 * ## What shortcut behavior is reserved here?
 *
 * The user requested to remove**Input field**Panel shortcut（There it is repeated with the grid、Waste of height）。
 * This panel is from「An overdone expression」Coming in，Quick line to let people**Click the same emoticon quickly
 * Add one more vote**，This is the real high frequency path，Removing it will reduce efficiency。
 *
 * @param mine Collection of emoticons index that I clicked，Used to mark the selected state
 * @param onPick Click an emoticon（Add or cancel）
 * @param onCollapse Click on the rightmost bar of the shortcut bar「More」：Collapse this panel。
 *     There is no such space「More content」Expandable（This panel itself is a complete grid），
 *     So give it a real behavior instead of invalid click。
 */
@Composable
fun ReactionDetailPanel(
    mine: Set<Long>,
    onPick: (Long) -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val m = ChatMetrics.ReactionPanel
    val colors = NIMTheme.colors
    val allIndexes = remember { UnicodeEmojiCatalog.entries.map { it.wireId } }
    val quickIndexes = remember { UnicodeEmojiCatalog.quickEntries.map { it.wireId } }

    // ══ Width adaptive（2026-12-09）══
    //
    // User：「The multi-line emoticon pop-up window has the same spacing between the left and right sides of the screen」→ Later clarified as 6dp。
    //
    // The old implementation was `width(m.WIDTH = 378.dp)` fixed width，And 360dp on screen
    // 378 > 360 —— **right beyond 30dp，A piece of the pop-up window has been cut off**。
    //
    // Now change to `fillMaxWidth` + Outer layer padding Control margins：
    // Actual width = screen width − 6×2（`ChatOverlays` inside padding responsible）。
    // Outer layer `Box` Already `.padding(start = HORIZONTAL_INSET)`，
    // Add here end and fill it up，Leave both sides naturally 6dp。
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(m.HEIGHT)
            // ══ rounded corners + border + shadow（User 2026-12-09 request）══
            //
            // > 「The emoticon pop-up window also adds borders and shadows」
            //
            // with operation panel（`ActionPanel`）Use the same visual language：
            // same shadow height、Same 1dp Stroke、The same rounded corners。
            // The two floating layers have the same appearance，Users will not feel that there are pop-ups from two different sources.。
            //
            // The order must shadow → clip → background → border：
            // shadow in clip I wouldn't have been laid off before；border Paint on top last。
            .shadow(
                elevation = ChatMetrics.LongPressMenu.ACTION_PANEL_SHADOW,
                shape = RoundedCornerShape(m.CORNER),
                clip = false,
                ambientColor = colors.shadow,
                spotColor = colors.shadow,
            )
            .clip(RoundedCornerShape(m.CORNER))
            .background(colors.surface)
            .border(
                width = ChatMetrics.LongPressMenu.ACTION_PANEL_BORDER_WIDTH,
                // Shallow（User 2026-12-09「Border color is too dark」）：divider @ 40%
                color = colors.divider.copy(alpha = ChatMetrics.LongPressMenu.BORDER_ALPHA),
                shape = RoundedCornerShape(m.CORNER),
            ),
    ) {
        // ── Quick line：6 A quick selection of emoticons + 「More」─────────────────────────
        Spacer(modifier = Modifier.height(m.QUICK_ROW_TOP))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(m.SLOT_SIZE)
                .padding(horizontal = m.CONTENT_PADDING_H),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            quickIndexes.forEach { index ->
                ReactionSlot(
                    index = index,
                    selected = index in mine,
                    onPick = onPick,
                    // The shortcut row at the top of the panel uses the same emoticon size as the full grid below。
                    emojiSize = m.EMOJI_SIZE,
                )
            }
            // No. 7 grid「More」。User 2026-12-08 Designated `Nav (3).svg`
            // （four-way arrow）：「The icon on the far right of the emoticon reply quick emoticon is this」。
            //
            // click behavior：This panel is already a complete grid，This grid actually does not have"More content"Expandable，
            // So it does a useful thing——**Collapse panel**，Return your sight to the message。
            // Do not leave ashes、No invalid clicks：Rather give it a real behavior。
            //
            // ## Increase icon size（User 2026-12-09「Close button in the upper right corner to enlarge」）
            //
            // It turned out to be `SLOT_SIZE * 0.45` = 14.4dp，than the expression next to（26dp）
            // A lot smaller，Looks like a decoration rather than a clickable button。
            //
            // Now it is directly equal to the emoticon size [m.EMOJI_SIZE]（26dp）：
            // - Align visual weight with expression，It can be seen at a glance that they are in the same row「No. 7 clickable items」
            // - Clicking on the hotspot is still the entire SLOT_SIZE（32dp），Far beyond M3 prescribed 24dp lower limit
            Box(
                modifier = Modifier
                    .size(m.SLOT_SIZE)
                    .clip(RoundedCornerShape(m.SLOT_CORNER))
                    .clickable(onClick = onCollapse),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = NIMTheme.icons.menu.navMore.resolve(),
                    contentDescription = stringResource(R.string.chat_emoji_more),
                    tint = colors.onSurface,
                    modifier = Modifier.size(m.MORE_ICON_SIZE),
                )
            }
        }

        // ── divider ────────────────────────────────────────────────
        Spacer(modifier = Modifier.height(m.DIVIDER_TOP_GAP))
        Box(
            modifier = Modifier
                .padding(horizontal = m.CONTENT_PADDING_H)
                .fillMaxWidth()
                .height(m.DIVIDER_HEIGHT)
                .background(colors.divider),
        )

        // ── grid：7 Column，vertical scroll ─────────────────────────────────
        Spacer(modifier = Modifier.height(m.GRID_TOP_GAP))
        LazyVerticalGrid(
            columns = GridCells.Fixed(m.COLUMNS),
            modifier = Modifier
                .padding(horizontal = m.CONTENT_PADDING_H)
                .fillMaxWidth()
                .height(m.GRID_HEIGHT),
            horizontalArrangement = Arrangement.spacedBy(m.COLUMN_GAP),
            verticalArrangement = Arrangement.spacedBy(m.ROW_GAP),
        ) {
            items(allIndexes) { index ->
                ReactionSlot(
                    index = index,
                    selected = index in mine,
                    onPick = onPick,
                    emojiSize = m.EMOJI_SIZE,
                )
            }
        }
    }
}

/**
 * an expression pattern。
 *
 * Selected state（I clicked）Marked with a light background in the theme color——This is the only thing the user has to judge in this panel：
 * 「Which one did I order?，Click again to cancel」。
 *
 * No check mark：40dp There is no room for the corner mark in the grid + expression，If you add more, it will be crowded.。
 * The background color is enough to differentiate。
 */
@Composable
private fun ReactionSlot(
    index: Long,
    selected: Boolean,
    onPick: (Long) -> Unit,
    emojiSize: androidx.compose.ui.unit.Dp,
) {
    val m = ChatMetrics.ReactionPanel
    val colors = NIMTheme.colors

    Box(
        modifier = Modifier
            .size(m.SLOT_SIZE)
            .clip(RoundedCornerShape(m.SLOT_CORNER))
            .background(if (selected) colors.primary.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent)
            .clickable { onPick(index) },
        contentAlignment = Alignment.Center,
    ) {
        ReactionIcon(index = index, size = emojiSize)
    }
}
