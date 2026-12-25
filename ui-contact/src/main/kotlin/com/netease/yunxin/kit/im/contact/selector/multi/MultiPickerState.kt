/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector.multi

/**
 * The three tabs of the selector.
 *
 * ## The order comes from the design draft
 *
 * The Tab order of Ardot `341:191` is **Recent Chats / Friends / Groups**,
 * Different from the old project interface order (group/friends/session).
 *
 * ## Why use enum instead of Int?
 *
 * The `ViewPager` set is distinguished by subscripts, and the wrong Tab type can only be discovered at runtime.
 * The enumeration makes `when` exhaustive. If a branch is missed, an error will be reported during compilation.
 */
enum class MultiPickerTab {
    /** Recent conversations */
    CONVERSATION,

    /**Friends*/
    FRIEND,

    /** group */
    GROUP,
}

/**
 * A row in the selector.
 *
 * ## Why not use three types?
 *
 * The lines of the three Tabs are exactly the same (tick + avatar + name),
 * The only difference lies in "which session id corresponds to the selected one".
 * So the conversationId is calculated in the data layer, and the UI only recognizes this field.
 *
 * @param id business id: conversation Tab is conversationId, friend is accountId, group is teamId
 * @param conversationId **Conversation id to be returned after selection**.
 *
 *   Reposting requires a session, not an account - friends need `p2pConversationId`,
 *   The group wants `teamConversationId`. Calculate it here in advance,
 *   Avoid the UI layer or the caller from spelling it out again (if you spell it wrong, you will enter an empty session).
 * @param displayName display name
 * @param avatarUrl avatar, empty string means none
 */
data class MultiPickerItem(
    val id: String,
    val conversationId: String,
    val displayName: String,
    val avatarUrl: String,
)

/**
 * Selector state.
 *
 * ## Why is there only one copy selected?
 *
 * The user may first select a person in "Friends" and then switch to "Conversation" to select a group.
 * Selected list **Cross-Tab sharing** (old project `ContactSelectorViewModel` is also single
 * `selectedList`), so put it on the top level of Content instead of saving one copy for each Tab.
 *
 * ## Why does each Tab need to store its own query?
 *
 * The user may have searched for "Zhang" in "Friends", and there is no need to bring "Zhang" when switching to "Group".
 * But in the old project, the search term follows Tab (`setSearchType` searches again with the same keyword).
 *
 * This project is based on the old project: **Shared one query**, use the same keyword to search again in the new data source when switching tabs.
 */
sealed interface MultiPickerState {

    data object Loading : MultiPickerState

    data class Failed(val message: String?) : MultiPickerState

    /**
     * Normal state.
     *
     * @param currentTab current Tab
     * @param rows The rows of the current Tab (filtered by query, marked selected/disabled)
     * @param selected Selected (**in selection order**, shared across tabs)
     * @param query search term (shared across tabs)
     * @param loadingTabs Tabs being loaded (loading is displayed when switching to an unloaded Tab)
     */
    data class Content(
        val currentTab: MultiPickerTab,
        val rows: List<MultiPickerRow>,
        val selected: List<MultiPickerItem>,
        val query: String = "",
        val loadingTabs: Set<MultiPickerTab> = emptySet(),
    ) : MultiPickerState {

        val searching: Boolean get() = query.isNotEmpty()

        /** The current Tab has no content (cannot be found, or there is no data in the first place) */
        val empty: Boolean get() = rows.isEmpty()

        /** Can it be sent: at least one selected */
        val canSend: Boolean get() = selected.isNotEmpty()

        /** Whether the current Tab is loading */
        val tabLoading: Boolean get() = currentTab in loadingTabs
    }
}

/**
 * One line.
 *
 * @param item data
 * @param selected Is it selected?
 * @param disabledReason The reason why it is not optional; null means it is optional
 */
data class MultiPickerRow(
    val item: MultiPickerItem,
    val selected: Boolean,
    val disabledReason: MultiPickerDisabledReason?,
)

/** Reason not optional. */
sealed interface MultiPickerDisabledReason {

    /** The selection limit has been reached ([MultiPickerConfig.maxSelectCount]) */
    data object LimitReached : MultiPickerDisabledReason

    /**
     * Caller-specified exclusions.
     *
     * @param reasonRes Custom copywriting resources; null uses the default "unselectable"
     */
    data class Excluded(val reasonRes: Int?) : MultiPickerDisabledReason
}

/**
 * configuration.
 *
 * ## The default value comes from the old project
 *
 * User 2026-12-10: "If I don't say anything about the new rules, they will be based on the rules in the old project by default."
 *
 * - [maxSelectCount] = 10 (old project `BaseContactSelectorActivity.DEFAULT_MAX_SELECT_COUNT`)
 * - [excludeConversationIds] corresponds to the old project `SELECTOR_CONTACT_FILTER_KEY`;
 *   The forwarding scenario currently transmits an empty set, and the current session is allowed to be selected (confirmed by user 2026-12-22).
 *
 * @param maxSelectCount Maximum number of options available. **Three Tabs share this limit**.
 * @param excludeConversationIds Conversation ids that are not allowed to be selected (still shown, but grayed out).
 *   Differences from the old project: The old project is **hide from the list**, which is made according to the established practice of this project.
 *   **Display + Gray out + Explain the reason** (User ordered this on 2026-12-09).
 * @param excludedReasonRes Grayed out reason copy; 0 means use the default copy
 */
data class MultiPickerConfig(
    val maxSelectCount: Int = DEFAULT_MAX_SELECT,
    val excludeConversationIds: Set<String> = emptySet(),
    val excludedReasonRes: Int = 0,
) {
    init {
        require(maxSelectCount >= 1) { "maxSelectCount must be >= 1, was $maxSelectCount" }
    }

    fun isFull(selectedCount: Int): Boolean = selectedCount >= maxSelectCount

    companion object {
        /**Old project `BaseContactSelectorActivity.DEFAULT_MAX_SELECT_COUNT = 10` */
        const val DEFAULT_MAX_SELECT = 10
    }
}
