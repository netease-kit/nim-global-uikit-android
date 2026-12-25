/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector.multi

/**
 * Core rules for multi-tab selectors (pure functions).
 *
 * ## Why smoke alone?
 *
 * There are three error-prone rules involved:
 * 1. **Cross-Tab Duplication**: Friends and conversations may be the same person.
 *    Judge by conversationId instead of by id - the same person's p2p session id is the same.
 * 2. **Maximum sharing**: The sum of three Tabs does not exceed maxSelectCount.
 * 3. **Selected order**: In the order of user clicks, not in tab order.
 *
 * It is difficult to cover all of these using UI clicks, and pure functions can be directly tested.
 */
object MultiPickerRules {

    /**
     * Click on a row of results.
     *
     * @param selected Selected after click (in selection order)
     * @param rejected Whether it was rejected (full/excluded), the caller can prompt accordingly
     */
    data class ToggleResult(
        val selected: List<MultiPickerItem>,
        val rejected: Boolean = false,
    )

    /**
     * Click on a row.
     *
     * ## rule
     *
     * 1. Excluded: Invalid click
     * 2. Selected: Cancel (always allowed, even if full)
     * 3. Not selected and full: Reject
     * 4. Not selected and not full: append to the end
     *
     * ## Why remove duplicates by conversationId
     *
     * Click on Wang Xiaoming in the "Friends" tab → `p2pConversationId(wang)`
     * There is also a conversation with Wang Xiaoming in the "Conversation" tab → **Same conversationId**
     *
     * If you press `item.id` to judge the weight, it will be selected twice at the same time.
     * Send him two identical messages when forwarding.
     */
    fun toggle(
        current: List<MultiPickerItem>,
        picked: MultiPickerItem,
        config: MultiPickerConfig,
    ): ToggleResult {
        val already = current.any { it.conversationId == picked.conversationId }
        if (already) {
            return ToggleResult(
                current.filterNot { it.conversationId == picked.conversationId },
            )
        }

        if (picked.conversationId in config.excludeConversationIds) {
            return ToggleResult(current, rejected = true)
        }
        if (config.isFull(current.size)) {
            return ToggleResult(current, rejected = true)
        }
        return ToggleResult(current + picked)
    }

    /**
     * Whether a row is optional.
     *
     * Priority: **Excluded > Full**.
     * Judgment and elimination first: "This cannot be chosen in the first place" is more fundamental than "you can choose it when the quantity is enough".
     */
    fun disabledReasonOf(
        item: MultiPickerItem,
        selectedCount: Int,
        config: MultiPickerConfig,
    ): MultiPickerDisabledReason? {
        if (item.conversationId in config.excludeConversationIds) {
            return MultiPickerDisabledReason.Excluded(
                config.excludedReasonRes.takeIf { it != 0 },
            )
        }
        if (config.isFull(selectedCount)) {
            return MultiPickerDisabledReason.LimitReached
        }
        return null
    }

    /**
     * Build the row of the current Tab.
     *
     * @param items The original data of the Tab
     * @param selected Selected (shared across tabs)
     * @param query search term (shared by three Tabs)
     * @param config configuration
     */
    fun buildRows(
        items: List<MultiPickerItem>,
        selected: List<MultiPickerItem>,
        query: String,
        config: MultiPickerConfig,
    ): List<MultiPickerRow> {
        val selectedIds = selected.mapTo(HashSet()) { it.conversationId }
        return items
            .asSequence()
            .filter { matches(it, query) }
            .map { item ->
                MultiPickerRow(
                    item = item,
                    selected = item.conversationId in selectedIds,
                    disabledReason = disabledReasonOf(item, selected.size, config),
                )
            }
            .toList()
    }

    /**
     * Search matching: Case-insensitive substring matching based on display name.
     *
     * ⚠️ Differences from "Personnel Selector": alias/nickname/account are also matched there.
     * Because the data source is a friend (has these fields). The data structures of the three Tabs here are different
     * (Session does not have alias), unified matching only by display name to avoid inconsistent behavior of each Tab.
     */
    fun matches(item: MultiPickerItem, query: String): Boolean {
        if (query.isEmpty()) return true
        return item.displayName.contains(query, ignoreCase = true)
    }

    /**
     * Convert selected to return result.
     *
     * The forwarding scenario returns a **conversationId list** (old project
     * `KEY_FORWARD_SELECTED_CONVERSATIONS`), not accountId.
     */
    fun toConversationIds(selected: List<MultiPickerItem>): List<String> =
        selected.map { it.conversationId }
}
