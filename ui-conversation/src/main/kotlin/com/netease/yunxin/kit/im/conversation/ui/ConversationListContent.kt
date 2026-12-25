/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.ui.component.NIMErrorState
import com.netease.yunxin.kit.chatcore.ui.component.NIMLoadingState
import com.netease.yunxin.kit.chatcore.ui.component.NIMStateView
import com.netease.yunxin.kit.im.conversation.R
import com.netease.yunxin.kit.im.conversation.model.ConversationItem
import com.netease.yunxin.kit.im.conversation.ui.component.NIMConversationRow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect

/**
 * Conversation list content (data-driven version).
 *
 * ## The difference between ## and demo
 *
 * The previous `ConversationListScreen` used 8 hard-coded data in the demo.
 * This version interfaces with [ConversationListViewModel], and the data comes from the SDK real session.
 *
 * ## Only responsible for the list itself
 *
 * The header bar and search line are provided by the host page - because of different access parties (demo/future host app)
 * The header bar style may be different, but the list content is the same.
 *
 * @param onOpenChat Click on the conversation to enter the chat page
 * @param onLongPress Long press session, hand over to external popup menu (including anchor point coordinates)
 */
@Composable
fun ConversationListContent(
    onOpenChat: (conversationId: String) -> Unit,
    onLongPress: (ConversationItem, Rect) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ConversationListViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsState()

    // Collection of online accounts. When the collection changes, the list is automatically reorganized and the green dots are refreshed.
    // There is no need to "manually refresh once after subscribing" - that is the way of old projects.
    // The reason is that there is no reactive data source; StateFlow is the natural driver here.
    val onlineAccounts by viewModel.onlineAccounts.collectAsState()

    Box(modifier = modifier.fillMaxSize()) {
        when (val s = state) {
            ConversationListState.Loading -> NIMLoadingState()
            ConversationListState.Empty -> EmptyView()
            is ConversationListState.Error -> NIMErrorState(
                onRetry = viewModel::refresh,
            )
            is ConversationListState.Content -> ConversationListView(
                items = s.items,
                onlineAccounts = onlineAccounts,
                hasMore = s.hasMore,
                loadingMore = s.loadingMore,
                onOpenChat = onOpenChat,
                onLongPress = onLongPress,
                onLoadMore = viewModel::loadMore,
            )
        }
    }
}

/**
 * List when data is available.
 *
 * ## Pagination trigger
 *
 * Listen for the "index of the last visible item" and request the next page when it's near the end.
 * Wrap it with `derivedStateOf` to avoid triggering every frame.
 *
 * ## Long press
 *
 * `NIMConversationRow` will report the root coordinates of the row, which will be transparently passed to the host as it is.
 * Used for mask layer digging and menu positioning.
 */
@Composable
private fun ConversationListView(
    items: List<ConversationItem>,
    onlineAccounts: Set<String>,
    hasMore: Boolean,
    loadingMore: Boolean,
    onOpenChat: (String) -> Unit,
    onLongPress: (ConversationItem, Rect) -> Unit,
    onLoadMore: () -> Unit,
) {
    val listState = rememberLazyListState()

    // Preload when scrolling to the 5th item from the bottom to prevent users from waiting until they reach the bottom before turning around.
    val shouldLoadMore by remember(items.size, hasMore) {
        derivedStateOf {
            if (!hasMore) return@derivedStateOf false
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= items.size - 5
        }
    }

    LaunchedEffect(listState, items.size, hasMore) {
        snapshotFlow { shouldLoadMore }
            .distinctUntilChanged()
            .filter { it }
            .collect { onLoadMore() }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(NIMTheme.colors.surface),
    ) {
        itemsIndexed(items, key = { _, it -> it.conversationId }) { index, item ->
            NIMConversationRow(
                item = item,
                // Only obtain online status for single chat; this value will be ignored internally in group chat Row
                isOnline = item.peerAccountId in onlineAccounts,
                showDivider = index != items.lastIndex,
                onClick = { onOpenChat(item.conversationId) },
                onLongClick = { bounds -> onLongPress(item, bounds) },
            )
        }

        if (loadingMore) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = NIMTheme.colors.primary,
                        strokeWidth = 2.dp,
                    )
                }
            }
        }
    }
}

/*Empty state (general state components: icon + title + description)*/
@Composable
private fun EmptyView() {
    NIMStateView(
        title = stringResource(R.string.conv_empty_title),
        subtitle = stringResource(R.string.conv_empty_hint),
    )
}
