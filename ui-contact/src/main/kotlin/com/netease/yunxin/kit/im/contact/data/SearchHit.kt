/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.data

import com.netease.yunxin.kit.im.contact.model.ContactItem
import com.netease.yunxin.kit.im.contact.model.TeamItem

/**
 * Search hit type.
 *
 * Corresponds one-to-one with the legacy `com.netease.yunxin.kit.chatkit.model.HitType`,
 * retaining only the types used by contact search.
 *
 * ## Why distinguish hit types
 *
 * A friend has three fields: alias, nickname, and account. The query may match any of them.
 * If only the display name is shown, an account search hides the matched digits and looks incorrect.
 *
 * Legacy behavior (`FriendViewHolder.onBindData`):
 * **promote the matched field to the title and highlight it, with the other field as the subtitle**.
 */
enum class HitType {
    /** No match; should not occur in theory, but used as a fallback. */
    None,

    /** Friend alias matched. */
    Alias,

    /** User nickname matched. */
    UserName,

    /** Account matched. */
    Account,

    /** Team name matched. */
    TeamName,
}

/**
 * The range of one match: `[start, endExclusive)`.
 *
 * Uses Kotlin string index semantics directly (`end` is exclusive),
 * consistent with Compose's `AnnotatedString.Builder.addStyle(start, end)`.
 *
 * ⚠️ The legacy project uses the SDK's `RecordHitInfo(start, end)`,
 * which is also an exclusive range and maps directly.
 */
data class HitRange(val start: Int, val endExclusive: Int)

/**
 * Finds the **first** case-insensitive match of [query] in [text].
 *
 * Why not implement KMP: the legacy `TextSearcher` uses KMP to maintain linear complexity
 * when repeatedly searching long text (chat history, potentially tens of thousands of characters).
 * Here we search **nicknames/aliases/accounts**, typically tens of characters,
 * so the straightforward `indexOf(ignoreCase = true)` is sufficient and easier to read.
 *
 * @return the matching range, or null if there is no match
 */
fun findHit(text: String, query: String): HitRange? {
    if (query.isEmpty() || text.isEmpty()) return null
    // Try a direct case-insensitive match first.
    val idx = text.indexOf(query, ignoreCase = true)
    if (idx >= 0) return HitRange(idx, idx + query.length)
    return null
}

/**
 * Friend search result: match information and the two display lines.
 *
 * ## Display rules (strictly aligned with legacy `FriendViewHolder.onBindData`)
 *
 * The legacy project has two TextViews: `tvNickName` (title) and `tvName` (subtitle).
 *
 * | Hit type | title | subtitle |
 * | --- | --- | --- |
 * | Alias | Alias (highlighted) | Empty → hidden |
 * | Nickname + alias | Alias | Nickname (**highlighted here**) |
 * | Nickname without alias | Nickname (highlighted) | Empty |
 * | Account + alias | Alias | Account (**highlighted here**) |
 * | Account + nickname without alias | Nickname | Account (**highlighted here**) |
 * | Account without either | Account (highlighted) | Empty |
 *
 * ## Key point: the highlight may be in the title or subtitle
 *
 * Therefore, each field has its own hit:
 * - [titleHit]: the highlight is in the title
 * - [subtitleHit]: the highlight is in the subtitle
 *
 * They are **mutually exclusive**; one person's match occurs in only one field.
 *
 * @property title title text: always the display name in the order alias > nickname > account
 * @property titleHit matching range in the title; null means the title is not highlighted
 * @property subtitle subtitle text; an empty string means it is hidden
 * @property subtitleHit matching range in the subtitle; null means the subtitle is not highlighted
 */
data class FriendSearchHit(
    val item: ContactItem,
    /** Title text (display name, unchanged by the match). */
    val title: String,
    /** Matching range in the title. */
    val titleHit: HitRange?,
    /** Subtitle text; an empty string means it is hidden. */
    val subtitle: String,
    val hitType: HitType,
    /** Matching range in the subtitle; mutually exclusive with [titleHit]. */
    val subtitleHit: HitRange? = null,
) {
    val hasSubtitle: Boolean get() = subtitle.isNotBlank()
}

/**
 * Team search result: included only when the team name matches.
 *
 * The legacy `SearchRepo.searchTeam` matches only `team.name` and **not `teamId`**.
 * This remains consistent here—even though the v4 checklist's “team search → enter team ID”
 * is a requirement for another page, which uses cloud `searchTeamByKeyword` rather than this page's local search.
 */
data class TeamSearchHit(
    val item: TeamItem,
    val title: String,
    val titleHit: HitRange?,
)
