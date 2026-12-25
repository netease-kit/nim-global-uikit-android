/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teammember

/**
 * Group member search matches.
 *
 * ## Rules (align old project `BaseTeamMemberListAdapter`)
 *
 * Evidence: `android/teamkit-ui/.../adapter/BaseTeamMemberListAdapter.java:246-283`
 *
 * 1. **Match in order of priority, stop when hit**:
 *    Friend notes alias → group nickname teamNick → user nickname name → accountId;
 * 2. **Case-insensitive substring matching** (`TextSearcher.searchIgnoreCase`);
 * 3. **Does not support pinyin/initial letter search** - the old project does not have it, and the user did not request it on 2026-12-09;
 * 4. The search term is empty → no filtering.
 *
 * ## Why not make it Comparator
 *
 * Matching needs to return "which field was hit + hit position" for UI highlighting. Comparator cannot express this level of information.
 */
object TeamMemberSearch {

    /**
     * Matches a member.
     *
     * @return hit information; if not hit, return null
     */
    fun match(
        query: String,
        alias: String?,
        teamNick: String?,
        userName: String?,
        accountId: String,
    ): SearchHit? {
        if (query.isEmpty()) return null

        // The order is the priority: the old project findSearchResult matches four fields in sequence and stops when it hits.
        return matchField(alias, query, SearchHitType.ALIAS)
            ?: matchField(teamNick, query, SearchHitType.TEAM_NICK)
            ?: matchField(userName, query, SearchHitType.USER_NAME)
            ?: matchField(accountId, query, SearchHitType.ACCOUNT)
    }

    /**
     * Do case-insensitive substring searches on a single field.
     *
     * Consistent with the behavior of the old project `TextSearcher.searchIgnoreCase`:
     * Find the first match from front to back and return `[start, end)`.
     */
    private fun matchField(value: String?, query: String, type: SearchHitType): SearchHit? {
        if (value.isNullOrEmpty()) return null
        if (query.length > value.length) return null

        val index = value.indexOf(query, ignoreCase = true)
        if (index < 0) return null
        return SearchHit(
            type = type,
            matchedText = value,
            start = index,
            end = index + query.length,
        )
    }
}
