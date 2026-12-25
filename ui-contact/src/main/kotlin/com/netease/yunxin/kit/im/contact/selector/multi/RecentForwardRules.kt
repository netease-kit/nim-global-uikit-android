/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector.multi

/**
 * "Recently forwarded" merging rules (pure function, single testable).
 *
 * ## Why extract it separately?
 *
 * Storage ontology depends on `SharedPreferences` (requires Context),
 * The project currently does not have Robolectric and cannot write unit tests.
 *
 * But what is really easy to make mistakes is **merging logic** - deduplication, sorting, and truncation.
 * Extracting these three things into pure functions can be directly tested without introducing new test dependencies for them.
 * (Same as the previous method: `IdSearchRules`, `MultiPickerRules`)
 */
object RecentForwardRules {

    /**
     * Merge old and new records.
     *
     * ## rule
     *
     * 1. **This record is ranked first** (the most recently forwarded one is first)
     * 2. **Press `(sessionId, sessionType)` to remove duplicates**: The existing records will be deleted from the old records.
     *    If duplicates are not removed, two identical avatars will appear if the same group is forwarded twice.
     * 3. **Truncate to [maxCount]** (old project `maxRecentForward = 5`)
     *
     * @param incoming The target of this forwarding (from the selector, the order is the order selected by the user)
     * @param existing existing records (read from storage, may be in reverse chronological order)
     * @param maxCount upper limit
     */
    fun merge(
        incoming: List<RecentForwardEntry>,
        existing: List<RecentForwardEntry>,
        maxCount: Int,
    ): List<RecentForwardEntry> {
        if (incoming.isEmpty()) return existing.take(maxCount)
        // There may also be duplications within this session (the same session is selected twice, theoretically not, but it is not assumed)
        val dedupedIncoming = incoming.distinctBy { it.sessionId to it.sessionType }
        val incomingKeys = dedupedIncoming.mapTo(HashSet()) { it.sessionId to it.sessionType }
        val keptExisting = existing.filter { (it.sessionId to it.sessionType) !in incomingKeys }
        return (dedupedIncoming + keptExisting).take(maxCount)
    }
}
