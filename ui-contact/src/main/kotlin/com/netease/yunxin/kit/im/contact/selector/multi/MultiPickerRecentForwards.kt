/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector.multi

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.im.contact.R
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.chatcore.theme.NIMTheme

/**
 * "Recently forwarded" sliding area.
 *
 * ## Location comes from old project
 *
 * The order of `forward_contact_selector_layout.xml`:
 * Search box → Selected → Separator → **Recently forwarded** → Tab → List.
 *
 * This is placed below the search box; the selected bar is still below it (the selected bar only appears when there is a selection,
 * If the horizontal bar is placed below the selected bar, the horizontal bar will move down as a whole when it is selected for the first time, and the movement will be obvious).
 *
 * ## Why is it an independent data source?
 *
 * Recently forwarded **does not change with tab switching**, nor does it participate in search filtering——
 * In the old project, it was an independent horizontal bar, and the user could see it in any Tab.
 *
 * @param items Recently retweeted conversations (in reverse chronological order, up to 5)
 * @param isSelected determines whether a session is selected
 * @param isDisabled Determines whether a session is not selectable (such as "forward to yourself")
 * @param onToggle click on an item
 */
@Composable
fun MultiPickerRecentForwards(
    items: List<MultiPickerItem>,
    isSelected: (MultiPickerItem) -> Boolean,
    isDisabled: (MultiPickerItem) -> Boolean,
    onToggle: (MultiPickerItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    // When there is no record, the entire block does not occupy space - do not leave a blank
    if (items.isEmpty()) return

    // Recently forwarded blocks no longer set top/bottom margins.
    // The vertical spacing between the search box and recent forwarding, recent forwarding and Tab is uniformly used by the outer layer SHEET_GAP
    // Control to prevent the actual spacing from being too large due to overlapping of sub-components (parent/child margins are accumulated).
    Column(
        modifier = modifier
            .fillMaxWidth(),
    ) {
        Text(
            text = stringResource(R.string.multi_picker_recent_forward),
            fontSize = MultiPickerMetrics.RECENT_TITLE_SIZE,
            color = NIMTheme.colors.onSurfaceVariant,
            modifier = Modifier.padding(
                start = MultiPickerMetrics.RECENT_INSET_H +
                    MultiPickerMetrics.RECENT_TITLE_INSET_START,
            ),
        )

        Spacer(Modifier.height(MultiPickerMetrics.RECENT_TITLE_GAP))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(MultiPickerMetrics.RECENT_ITEM_INSET_H),
            // Leave the same margins on the left and right, and the first and last items will not fit.
            contentPadding = PaddingValues(
                start = MultiPickerMetrics.RECENT_INSET_H +
                    MultiPickerMetrics.RECENT_ITEM_INSET_H,
                end = MultiPickerMetrics.RECENT_INSET_H +
                    MultiPickerMetrics.RECENT_ITEM_INSET_H,
            ),
        ) {
            items(items, key = { it.conversationId }) { item ->
                RecentForwardItem(
                    item = item,
                    selected = isSelected(item),
                    disabled = isDisabled(item),
                    onClick = { onToggle(item) },
                )
            }
        }
    }
}

/** Single recently forwarded item: avatar + name. When selected, the avatar will have a main color stroke. */
@Composable
private fun RecentForwardItem(
    item: MultiPickerItem,
    selected: Boolean,
    disabled: Boolean,
    onClick: () -> Unit,
) {
    // Grayed out instead of hidden: users can see "this cannot be selected" instead of "never forwarded"
    val contentAlpha = if (disabled) RECENT_DISABLED_ALPHA else 1f
    val borderColor = NIMTheme.colors.primary

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .widthIn(max = MultiPickerMetrics.RECENT_ITEM_MAX_WIDTH)
            .alpha(contentAlpha)
            // ⚠️ The clip is used to round off the entire item; the entire item contains the avatar + the name below.
            // Previously, CircleShape was used here to cut super-wide names into "arc gaps".
            // The round shape of the avatar is processed by NIMAvatar itself, and the outer layer of the item is not cut into a round shape.
            .clickable(enabled = !disabled, onClick = onClick),
    ) {
        NIMAvatar(
            url = item.avatarUrl,
            name = item.displayName,
            colorKey = item.conversationId,
            size = MultiPickerMetrics.RECENT_AVATAR,
            modifier = if (selected) {
                // The selected state is indicated by a stroke. There is no check box for recently forwarded items (the old project was
                // RadioButton, but the horizontal bar is too small to see clearly), the stroke is more intuitive
                Modifier
                    .clip(CircleShape)
                    .border(RECENT_SELECTED_BORDER, borderColor, CircleShape)
                    .padding(RECENT_SELECTED_BORDER)
            } else {
                Modifier
            },
        )

        Spacer(Modifier.height(MultiPickerMetrics.RECENT_AVATAR_GAP))

        Text(
            text = item.displayName,
            fontSize = MultiPickerMetrics.RECENT_NAME_SIZE,
            color = NIMTheme.colors.onSurface,
            maxLines = 1,
            // The copy is displayed in a single line horizontally, and the maximum width is constrained by the widthIn(max) of the outer item.
            // Beyond just regular ellipsis truncation, arcs will no longer be cut out by the entire circular clip.
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Check Stroke Width. The old project uses RadioButton without stroke; here 2dp is enough to see clearly but not eye-catching. */
private val RECENT_SELECTED_BORDER = 2.dp

/** Gray out transparency. */
private const val RECENT_DISABLED_ALPHA = 0.4f
