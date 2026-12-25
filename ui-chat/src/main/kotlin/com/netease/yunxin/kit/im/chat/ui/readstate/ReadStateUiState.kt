/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.readstate

/**
 * A user entry for the read details page.
 *
 * Only retain the fields required for rendering, do not hold SDK objects or `NIMessage`:
 * The list may be very long (99 people) and there is no point in holding the entire message.
 *
 * @param accountId account id
 * @param displayName display name (group nickname > friend notes > nickname > account)
 * @param avatarUrl avatar address
 */
data class ReadStateUser(
    val accountId: String,
    val displayName: String,
    val avatarUrl: String,
)

/**
 * The status of the read details page.
 *
 * ##Why not separate "loading/success/failure" three-state enumeration
 *
 * The old project `ChatReadStateViewModel` uses LiveData to pass `IMTeamMsgAckInfo`,
 * When it fails, only Toast will be played and the interface will remain blank. The same trade-offs apply here:
 *
 * - Loading: both lists are empty + [loading] = true
 * - Success: fill in both lists as needed
 * - Failure: both lists are empty + [loading] = false (the interface displays an empty state)
 *
 * Use two independent lists instead of "one list + one isRead tag":
 * Each of the two Tabs has to judge "whether their list is empty or not" to decide to display the empty copy.
 * It is most straightforward to save them separately.
 */
data class ReadStateUiState(
    val loading: Boolean = true,
    val unreadUsers: List<ReadStateUser> = emptyList(),
    val readUsers: List<ReadStateUser> = emptyList(),
    /** Currently selected Tab: 0 = unread, 1 = read*/
    val selectedTab: Int = TAB_UNREAD,
) {
    /** Number of people who have not read*/
    val unreadCount: Int get() = unreadUsers.size

    /** Number of people who have read*/
    val readCount: Int get() = readUsers.size

    companion object {
        /**
         * Tab subscript constant.
         *
         * ## Why "Unread" is 0
         *
         * Old project `ChatReaderBaseActivity.bindView`:
         * ```java
         * fragments.add(readFragment); // index 0 = read
         * fragments.add(unreadFragment); // Index 1 = Unread
         * tabLayout.addTab(tabUnread); // Tab 0 = unread
         * tabLayout.addTab(tabRead); // Tab 1 = Read
         * ```
         * **Tab order and Fragment order are reverse** - Click "Unread" Tab to display the read list.
         * This is a bug in an old project.
         *
         * New projects are corrected according to the user perspective: Tab unread is on the left (0), read is on the right (1),
         * Fragment order is consistent with it.
         *
         * The default is **Unread**: users click in to see "who hasn't read yet" is the main request.
         */
        const val TAB_UNREAD = 0
        const val TAB_READ = 1
    }
}
