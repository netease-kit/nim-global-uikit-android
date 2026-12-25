/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector

import com.netease.yunxin.kit.im.contact.model.ContactItem

/**
 * Configuration of people selector.
 *
 * ## Correspondence to old project parameters
 *
 * The parameters of the old project are closed at `RouterConstant` (`corekit-im2/.../RouterConstant.kt`):
 *
 * | old project key | value | this type of field |
 * | --- | --- | --- |
 * | `KEY_CONTACT_SELECTOR_MAX_COUNT` | `"contact_maxCount"` | [maxSelectCount] |
 * | `SELECTOR_CONTACT_FILTER_KEY` | `"selector_filter"` | [excludedAccountIds] |
 * | `KEY_CONTACT_SELECTOR_FINAL_CHECK_COUNT_ENABLE` | — | Not provided, this project has fixed real-time interception |
 *
 * Parameter semantics remain consistent to facilitate future alignment.
 *
 * ## Why is there no "allow super selection, and finally report an error"
 *
 * The old project has the `selectFinalCheckCountEnable` switch (default false), which allows super selection and
 * When you click OK, you will be prompted with the message "Number of people exceeded."
 *
 * This project** only retains the default real-time interception** (the user decided on 2026-12-09 "real-time interception + gray prompt"),
 * Because "after choosing, I tell you that your choice was in vain" is a worse experience. Parameters are not provided to avoid the coexistence of the two modes.
 *
 * @param maxSelectCount The maximum number of options available. The business upper limit is determined by the caller (the upper limit of the number of people in the group, etc.).
 *   Must ≥ 1; use 1 for single selection.
 * @param singleSelect single selection mode.
 *   User 2026-12-09 decision: **Ringo selection also uses a circular control, but the selected state is a "solid dot"**,
 *   Distinguish it from the multi-select "empty circle + check".
 * @param excludedAccountIds Accounts that are not allowed to be selected.
 *
 *   ⚠️ Differences from the old project (intentional improvement): The `selector_filter` semantics of the old project are
 *   **Hide directly from the list**; This implementation is made according to the user’s decision on 2026-12-09
 *   **Still displayed, but grayed out and unselectable with reasons given**.
 *   Reason: Hiding will make users "cannot find someone" and do not know why, unable to check themselves.
 * @param excludedReasonRes gray reason copy resource; 0 means use the default "unselectable".
 *   Example: Group invite members send "Already in the group".
 */
data class MemberPickerConfig(
    val maxSelectCount: Int,
    val singleSelect: Boolean = false,
    val excludedAccountIds: Set<String> = emptySet(),
    val excludedReasonRes: Int = 0,
) {
    init {
        require(maxSelectCount >= 1) { "maxSelectCount must be >= 1, was $maxSelectCount" }
    }

    /** Whether the upper limit has been reached (used to gray out unused options). */
    fun isFull(selectedCount: Int): Boolean = selectedCount >= maxSelectCount
}

/**
 * The reason why a row is not selectable.
 *
 * Use sealed class instead of bare `Int` resource id: the latter is "status" and "copy" mixed together,
 * The UI cannot determine what to display when it gets `-1`, and it also violates the prohibition of using bare Int resource IDs as status.
 */
sealed interface DisabledReason {

    /**
     * Outside the upper limit (full selection).
     * Copywriting: The limit has been reached
     */
    data object LimitReached : DisabledReason

    /**
     * The banned account specified by the caller (such as "already in the group").
     *
     * @param reasonRes Custom reason copywriting resources; when null, the default "unselectable" is displayed
     */
    data class Excluded(val reasonRes: Int?) : DisabledReason
}

/**
 * A row in the selector.
 *
 * @param item friend data
 * @param selected Is it selected?
 * @param disabledReason The reason why it is not optional; null means it is optional.
 *   If it is not null, the row will be grayed out, and clicking it will not change the selected state.
 */
data class MemberPickerRow(
    val item: ContactItem,
    val selected: Boolean,
    val disabledReason: DisabledReason?,
)

/**
 * A group (by initial letter).
 *
 * **No grouping** in search mode - search results for old projects are also tiled
 * (`BaseTeamMemberListAdapter.filter` directly `updateDataAndNotify(filterResult)`),
 * This is consistent with the design draft (the search results page does not have group titles).
 */
data class MemberPickerSection(
    val initial: Char,
    val rows: List<MemberPickerRow>,
)

/** Selector page status. */
sealed interface MemberPickerState {

    data object Loading : MemberPickerState

    /** Loading failed. Use generic text when [message] is null. */
    data class Error(val message: String?) : MemberPickerState

    /**
     * Normal state.
     *
     * @param sections Grouped friends (there is only one `#` group in search mode, and the UI does not draw a title)
     * @param selected Selected (**arranged in selection order**, used for top bar and selected list).
     *   Use List instead of Set: Users expect the selected list to be displayed in "the order I selected", not in alphabetical order.
     * @param query current search term
     * @param totalFriends Total number of friends (not affected by search)
     */
    data class Content(
        val sections: List<MemberPickerSection>,
        val selected: List<ContactItem>,
        val query: String = "",
        val totalFriends: Int = 0,
    ) : MemberPickerState {

        /** Whether it is in search state */
        val searching: Boolean get() = query.isNotEmpty()

        /** The search results are empty */
        val showEmpty: Boolean get() = searching && sections.all { it.rows.isEmpty() }

        /** Whether you can click "Finish": at least one is selected */
        val canConfirm: Boolean get() = selected.isNotEmpty()
    }
}
