/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.ui

import com.netease.yunxin.kit.im.conversation.model.ConversationItem

/**
 * conversationliststate。
 *
 * Use sealed instead of the three booleans "isLoading + isEmpty + error":
 * Three booleans can be combined to produce 8 states, 5 of which are illegal (such as loading and empty at the same time),
 * There are only 4 types of sealed, and illegal combinations do not exist at the type level.
 */
sealed interface ConversationListState {
    /*Loading for the first time (no data yet)*/
    data object Loading : ConversationListState

    /*Loading complete but list is empty*/
    data object Empty : ConversationListState

    /**
 * There is data.
     *
     * @param items conversationlist
 * @param hasMore whether there are more pages
 * @param loadingMore whether the next page is loading (for bottom loading)
 * @param totalUnread total unread
     */
    data class Content(
        val items: List<ConversationItem>,
        val hasMore: Boolean = false,
        val loadingMore: Boolean = false,
        val totalUnread: Int = 0,
    ) : ConversationListState

    /**
     * loadingfailure。
     *
 * @param code SDK error code, -1 indicates local exception
 * @param message error description
     */
    data class Error(val code: Int, val message: String?) : ConversationListState
}

/**
 * Session list sorting rules.
 *
 * Consistent with the SDK's session ordering:
 * 1. Top priority
 * 2. Within the same group, order in descending order of the last message time
 * 3. When the time is the same, search by session id to ensure the order is stable.
 *
 * This sequence is the same as the top, time and conversationId of the old project `ConversationUtils.getConversationComparator()`
 * The rules are consistent; Android's List.sort is TimSort (stable sorting), and time items will not be disrupted.
 *
 * It is put out separately because it is used by both ViewModel and incremental merging.
 * And it is a **pure function** and can be tested independently.
 */
internal val SESSION_ORDER: Comparator<ConversationItem> =
    compareByDescending<ConversationItem> { it.pinned }
        .thenByDescending { it.timestamp }
        // When the time is the same, use the id to ensure that the order is stable (otherwise the same batch of data may be jittered each time it is merged)
        .thenBy { it.conversationId }
