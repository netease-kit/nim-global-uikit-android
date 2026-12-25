/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector

import com.netease.yunxin.kit.im.contact.model.ContactGrouping
import com.netease.yunxin.kit.im.contact.model.ContactItem

/**
 * Core rules for selectors (pure functions).
 *
 * ## Why extract it separately?
 *
 * "Whether it can be selected" is subject to three conditions at the same time: the number of selected items, the upper limit, and whether it is disabled.
 * The old project scattered this logic in the click monitoring of Activity, and the **selected state has two sources**
 * (list item `RadioButton.isChecked()` + `selectedFriends` collection),
 * When rolling back beyond the limit, you need to manually synchronize the two places, which is easy to be inconsistent.
 * （`BaseContactSelectorActivity.java:101-102`）。
 *
 * Here, the "selected list" is used as the **only source of truth**, and whether the row is checked or not is derived from it.
 * Structurally eliminate double source problems.
 */
object MemberPickerRules {

    /**
     * Sentinel initials for search state grouping.
     *
     * Use `\u0000` instead of `'#'`: `#` is the real value of `ContactGrouping.OTHER`,
     * If you use it, the UI will treat it as a normal group and draw a "#" title.
     */
    const val SEARCH_SENTINEL = '\u0000'

    /**
     * Click on a row of results.
     *
     * @param selected The selected list after clicking (the same as the input parameter if unchanged)
     * @param rejected `true` means the click is rejected (full/disabled), the caller can prompt
     */
    data class ToggleResult(
        val selected: List<ContactItem>,
        val rejected: Boolean = false,
    )

    /**
     * Click to process a row.
     *
     * ## rule
     *
     * 1. **Disabled row**: Clicking is invalid (`rejected = true`) and does not affect the selection.
     * 2. **Selected rows**: Click Cancel to always allow (even if full).
     * 3. **Unselected rows**:
     *    - Single selection mode: **Replace** the selected one (directly change it to only it), not reject.
     *    - Multiple selection and full: reject (`rejected = true`), do not roll back - because there is no change at all.
     *    - Multiple selection and not full: Append to the end.
     *
     * ## Why is the radio selection not "Reject when full"?
     *
     * The semantics of radio selection is "change one". If after selecting one, the others cannot be clicked.
     * The user must first cancel and then select, which is one more step. Old projects use `maxCount=1` to simulate radio selection.
     * This problem exists (`BaseContactSelectorActivity.java:93-99` directly rejects it).
     *
     * @param current currently selected (ordered, in selection order)
     * @param picked the clicked friend
     * @param config configuration
     * @param pickerEnabled Whether the row is available (determined by [disabledReasonOf])
     */
    fun toggle(
        current: List<ContactItem>,
        picked: ContactItem,
        config: MemberPickerConfig,
        pickerEnabled: Boolean,
    ): ToggleResult {
        if (!pickerEnabled) return ToggleResult(current, rejected = true)

        val alreadySelected = current.any { it.accountId == picked.accountId }
        if (alreadySelected) {
            return ToggleResult(
                current.filterNot { it.accountId == picked.accountId },
                rejected = false,
            )
        }

        // Radio selection: direct replacement without going through "cancel first and then select"
        if (config.singleSelect) {
            return ToggleResult(listOf(picked))
        }

        if (config.isFull(current.size)) {
            // Full: Reject, and do not change the selection (naturally "no need to roll back")
            return ToggleResult(current, rejected = true)
        }

        return ToggleResult(current + picked)
    }

    /**
     * Calculate whether a row is selectable.
     *
     * Return null to indicate optional.
     *
     * Priority: **Banned List > Full**.
     * The more fundamental reason is that "this person cannot be elected in the first place";
     * Saying "the limit has been reached" will make users think that they can choose when the quantity is enough.
     */
    fun disabledReasonOf(
        accountId: String,
        selectedCount: Int,
        config: MemberPickerConfig,
    ): DisabledReason? {
        if (accountId in config.excludedAccountIds) {
            return DisabledReason.Excluded(config.excludedReasonRes.takeIf { it != 0 })
        }
        if (!config.singleSelect && config.isFull(selectedCount)) {
            return DisabledReason.LimitReached
        }
        return null
    }

    /**
     * Construct groups for display.
     *
     * - Non-search state: group by first letter (reuse [ContactGrouping], including pinyin)
     * - Search status: **No grouping**, put all into one `#` group, UI does not draw group titles
     *
     * @param friends All friends (before filtering/sorting according to business needs)
     * @param query search term, empty string indicates non-search state
     * @param selected selected list (used to derive `selected` tag)
     * @param config configuration
     */
    fun buildSections(
        friends: List<ContactItem>,
        query: String,
        selected: List<ContactItem>,
        config: MemberPickerConfig,
    ): List<MemberPickerSection> {
        val selectedIds = selected.mapTo(HashSet()) { it.accountId }

        val filtered = if (query.isEmpty()) {
            friends
        } else {
            friends.filter { matches(it, query) }
        }

        val rows = filtered.map { item ->
            MemberPickerRow(
                item = item,
                selected = item.accountId in selectedIds,
                disabledReason = disabledReasonOf(item.accountId, selected.size, config),
            )
        }

        if (query.isNotEmpty()) {
            // Search status is not grouped: old project search results are also tiled
            return if (rows.isEmpty()) {
                emptyList()
            } else {
                // Use the sentinel character instead of '#': '#' is the real "other" grouping,
                // Using this will trick the UI into thinking a group title is being drawn.
                listOf(MemberPickerSection(initial = SEARCH_SENTINEL, rows = rows))
            }
        }

        return ContactGrouping.group(friends).map { (initial, items) ->
            val byId = rows.associateBy { it.item.accountId }
            MemberPickerSection(
                initial = initial,
                rows = items.mapNotNull { byId[it.accountId] },
            )
        }
    }

    /**
     * Search for matches.
     *
     * Field and priority alignment old project `BaseTeamMemberListAdapter.findSearchResult`:
     * Remarks → Nickname → Account number, case-insensitive substring.
     *
     * ⚠️Old projects **do not support Pinyin search** (Pinyin is only used for A-Z grouping). Keep it consistent here,
     * Without the additional introduction of pinyin matching - that would make the expectation of "Wang Xiaoming appears when searching for wxm" so unexplainable.
     */
    fun matches(item: ContactItem, query: String): Boolean {
        if (query.isEmpty()) return true
        return item.alias.contains(query, ignoreCase = true) ||
            item.nickname.contains(query, ignoreCase = true) ||
            item.displayName.contains(query, ignoreCase = true) ||
            item.accountId.contains(query, ignoreCase = true)
    }
}
