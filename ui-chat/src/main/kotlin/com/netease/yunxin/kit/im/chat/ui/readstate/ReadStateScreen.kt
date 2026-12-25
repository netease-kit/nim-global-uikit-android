/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.readstate

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.im.chat.R

/**
 * Message read details page (who has read it and who has not read it).
 *
 * ## Align the old project, but corrected two things
 *
 * | Item | Old Project | This Page |
 * | --- | --- | --- |
 * | Structure | Two Tabs (unread/read) + user list | Same as |
 * | **Tab order** | Tab "Unread" comes first, but Fragment "Read" comes first → **Click Unread to show read** | Correction: Both are consistent |
 * | Empty state | Read empty → "all unread", unread empty → "all read" | Same as |
 * | **UI Style** | Old project XML + old theme color | **New project `NIMTheme` / `ChatMetrics` style** |
 *
 * User 2026-12-14: "It was implemented with reference to the old project, and the UI and theme color matching were changed to the style of the current project."
 *
 * ## Why not use Material3’s TabRow
 *
 * `TabRow` comes with indicator animation and 48dp height specification, which is inconsistent with the compact style of the message page.
 * And its underline is the same width as the entire paragraph. Here we use two self-drawn tabs of equal width.
 * The height is 44dp, and the bottom horizontal line and the dividing line shared with the list are used as required by 2026-12-16.
 *
 * ## Why the signature is `(conversationId, clientId, onBack)` instead of passing ViewModel
 *
 * Consistent with `MarkedListScreen`: the outgoing party (the routing layer of the demo) only cares
 * "To see which message has been read", the ViewModel construction details of this page should not be held.
 * Internally built using `viewModel()`, the life cycle follows the navigation stack.
 *
 * @param conversationId conversation id
 * @param clientId clientId of the target message
 * @param onBack return
 */
@Composable
fun ReadStateScreen(
    conversationId: String,
    clientId: String,
    onBack: () -> Unit,
) {
    // key takes two parameters: when reading the read values ​​of two messages in the same routing stack,
    // Different keys will rebuild the ViewModel to avoid seeing stale data from the previous message.
    val viewModel: ReadStateViewModel = viewModel(
        key = "read_state/$conversationId/$clientId",
    ) {
        ReadStateViewModel(conversationId = conversationId, clientId = clientId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NIMTheme.colors.background),
    ) {
        ReadStateTopBar(onBack = onBack)

        ReadStateTabs(
            selected = state.selectedTab,
            unreadCount = state.unreadCount,
            readCount = state.readCount,
            onSelect = viewModel::selectTab,
        )

        // Both Tabs are separate lists. Use when instead of combining two LazyColumns at the same time:
        // Existing at the same time will cause Lazy to maintain the scroll position separately and restore it after switching tabs.
        // The list here is usually very short, and there is no sense in rearranging it once.
        when (state.selectedTab) {
            ReadStateUiState.TAB_READ -> UserList(
                users = state.readUsers,
                // Empty read = no one has read it
                emptyTip = stringResource(R.string.chat_read_state_no_read),
            )

            else -> UserList(
                users = state.unreadUsers,
                // Unread is empty = everyone has read it
                emptyTip = stringResource(R.string.chat_read_state_all_read),
            )
        }
    }
}

/** Top bar: return + title.*/
@Composable
private fun ReadStateTopBar(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ReadStateMetrics.TOP_BAR_HEIGHT)
            .padding(horizontal = ReadStateMetrics.PAGE_PADDING_H),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = NIMTheme.icons.back.resolve(),
            contentDescription = stringResource(R.string.chat_read_state_back),
            tint = NIMTheme.colors.onSurface,
            modifier = Modifier
                .size(ReadStateMetrics.BACK_ICON_SIZE)
                .clip(RoundedCornerShape(ReadStateMetrics.BACK_CORNER))
                .clickable(onClick = onBack)
                .padding(ReadStateMetrics.BACK_ICON_PADDING),
        )
        Spacer(modifier = Modifier.width(ReadStateMetrics.TITLE_GAP))
        Text(
            text = stringResource(R.string.chat_read_state_title),
            fontSize = ReadStateMetrics.TITLE_FONT_SIZE.sp,
            color = NIMTheme.colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Two equal-width tabs: Unread (N) / Read (M).
 *
 * Numbers are placed in the Tab title instead of a separate line: what users are most concerned about is "how many people haven't read it".
 * Put it on Tab and you can see two numbers without cutting.
 */
@Composable
private fun ReadStateTabs(
    selected: Int,
    unreadCount: Int,
    readCount: Int,
    onSelect: (Int) -> Unit,
) {
    val titleColor = NIMTheme.colors.onSurface
    val subtitleColor = NIMTheme.colors.onSurfaceVariant
    val tabs = listOf(
        stringResource(R.string.chat_read_state_unread_tab, unreadCount),
        stringResource(R.string.chat_read_state_read_tab, readCount),
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ReadStateMetrics.PAGE_PADDING_H),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ReadStateMetrics.TAB_HEIGHT),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, label ->
                val isSelected = index == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable { onSelect(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = ReadStateMetrics.TAB_FONT_SIZE.sp,
                        color = if (isSelected) titleColor else subtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // The selected horizontal line is the dividing line between the tab and the list; the unselected section uses a half-height line.
        // Consistent with the tab style of the forward selector.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ReadStateMetrics.TAB_INDICATOR_HEIGHT),
        ) {
            tabs.forEachIndexed { index, _ ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (index == selected) {
                                Modifier.fillMaxHeight()
                            } else {
                                Modifier.align(Alignment.Bottom).fillMaxWidth()
                                    .height(ReadStateMetrics.TAB_INDICATOR_UNSELECTED_HEIGHT)
                            },
                        )
                        .background(if (index == selected) titleColor else subtitleColor),
                )
            }
        }
    }
}

/**
 * User list.
 *
 * @param emptyTip Centered tip when the list is empty
 */
@Composable
private fun UserList(
    users: List<ReadStateUser>,
    emptyTip: String,
) {
    if (users.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = emptyTip,
                fontSize = ReadStateMetrics.EMPTY_FONT_SIZE.sp,
                color = NIMTheme.colors.onSurfaceVariant,
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = ReadStateMetrics.PAGE_PADDING_H),
    ) {
        items(users, key = { it.accountId }) { user ->
            ReadStateUserRow(user = user)
        }
    }
}

/** One row of users: avatar + name.*/
@Composable
private fun ReadStateUserRow(user: ReadStateUser) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ReadStateMetrics.ROW_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        NIMAvatar(
            url = user.avatarUrl,
            name = user.displayName,
            colorKey = user.accountId,
            size = ReadStateMetrics.AVATAR_SIZE,
        )
        Spacer(modifier = Modifier.width(ReadStateMetrics.AVATAR_GAP))
        Text(
            text = user.displayName,
            fontSize = ReadStateMetrics.NAME_FONT_SIZE.sp,
            color = NIMTheme.colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Dimensions of this page.
 *
 * Put an object alone instead of stuffing it into `ChatMetrics`: this page is an independent second-level page,
 * The size is not linked to the message bubble. Putting them together will cause `ChatMetrics` to continue to expand.
 * The values ​​follow the caliber of the group member page (`TeamMemberMetrics`) to ensure a consistent look and feel between the second-level pages.
 */
private object ReadStateMetrics {
    val TOP_BAR_HEIGHT = 52.dp
    val PAGE_PADDING_H = 16.dp

    val BACK_ICON_SIZE = 40.dp
    val BACK_ICON_PADDING = 8.dp
    val BACK_CORNER = 20.dp
    val TITLE_GAP = 4.dp
    val TITLE_FONT_SIZE = 17

    val TAB_HEIGHT = 44.dp
    val TAB_CORNER = 8.dp
    val TAB_INDICATOR_HEIGHT = 1.dp
    val TAB_INDICATOR_UNSELECTED_HEIGHT = 0.5.dp
    val TAB_FONT_SIZE = 14

    val ROW_HEIGHT = 64.dp
    val AVATAR_SIZE = 40.dp
    val AVATAR_GAP = 12.dp
    val NAME_FONT_SIZE = 16

    val EMPTY_FONT_SIZE = 14
}
