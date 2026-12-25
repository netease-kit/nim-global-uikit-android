/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

/**
 * @ A candidate member of the pop-up window.
 *
 * ##Why are there four name fields?
 *
 * Align old project `AitUserInfo` field by field:
 *
 * | Field | Source SDK | Old Project |
 * |---|---|---|
 * | [alias] | `V2NIMFriend.getAlias()` | `friendAlias` |
 * | [teamNick] | `V2NIMTeamMember.getTeamNick()` | `teamNick` |
 * | [userName] | `V2NIMUser.getName()` | `userName` |
 * | [accountId] | `V2NIMTeamMember.getAccountId()` | `account` |
 *
 * **Search must be able to match any one of the four** - users may search by notes, search by group nickname,
 * Search by real name or even by account number.Using only one `displayName` will invalidate all three searches.
 * This is the direct reason for the first version of the pop-up window "No one found".
 *
 * ## Display priority (old project `firstNonEmpty`)
 *
 * `alias > teamNick > userName > accountId`
 *
 * It has nothing to do with search hits - **displays are always in this order**, which field is hit only affects the highlighted position.
 */
data class AitMember(
    val accountId: String,
    val alias: String = "",
    val teamNick: String = "",
    val userName: String = "",
    val avatarUrl: String = "",
) {
    /** Display name: Notes > Group Nickname > Username > Account */
    val displayName: String
        get() = firstNonEmpty(alias, teamNick, userName, accountId)

    /** The name written into the text when @.The old project uses `aitName`, which has the same origin as the display name. */
    val mentionName: String
        get() = displayName

    private fun firstNonEmpty(vararg values: String): String =
        values.firstOrNull { it.isNotBlank() }.orEmpty()
}

/**
 * The search hits on **which field**.
 *
 * It was decided:
 * 1. Which paragraph of text should be highlighted?
 * 2. Do you need to display the second line (subtitle)?
 *
 * Align old project `HitType`.
 */
enum class AitHitType {
    /** Missed (unsearched status) */
    None,

    /** Hit friend notes */
    Alias,

    /** Hit group nickname */
    TeamNick,

    /** hit username */
    UserName,

    /** hit account */
    Account,
}

/**
 * The results of a search hit.
 *
 * @param member hit member
 * @param hitType which field the hit is in
 * @param hitStart The start of the hit interval (in the string of the hit field)
 * @param hitEnd The end of the hit interval (exclusive)
 * @param primary The first line displays text
 * @param secondary The second line displays text; an empty string means the second line is not displayed
 * @param primaryHit The range to be highlighted in the first line; null means no highlighting
 * @param secondaryHit The range to be highlighted in the second line
 */
data class AitSearchHit(
    val member: AitMember,
    val hitType: AitHitType,
    val hitStart: Int,
    val hitEnd: Int,
    val primary: String,
    val secondary: String,
    val primaryHit: IntRange?,
    val secondaryHit: IntRange?,
)

/**
 * @ Candidate member search in pop-up window.
 *
 * ## Align old projects line by line `NormalAitContactAdapter.filter`
 *
 * Matching order (short circuit, **first hit, first effective**):
 * ```
 * Notes (alias) → group nickname (teamNick) → username (userName) → account (account)
 * ```
 * Note that the old project uses `||`, so the group nickname is no longer checked after the remark is hit——
 * This determines "which paragraph is highlighted."
 *
 * ## Why the matching order is "remarks first" instead of display order
 *
 * The two are exactly the same, but have different semantics:
 * - The order of display is to "show which person is the most suitable"
 * - The matching order is for "which field is the most likely to be the word the user is searching for?"
 *
 * When a user searches for "Lao Wang", if this is both a comment and part of the group nickname,
 * Highlighting should be drawn on notes (notes have higher priority).
 *
 * ## Case insensitive
 *
 * Old project `searchTextIgnoreCase`.Account numbers and English names may be mixed in upper and lower case.
 */
object AitSearch {

    /**
     * Filter the candidate list.
     *
     * @param candidates full number of candidates
     * @param query search term.Empty string/pure blank returns **all** (without any highlighting)
     * @return hit list.When `query` is empty, each item `hitType = None`, no highlighting
     */
    fun filter(candidates: List<AitMember>, query: String): List<AitSearchHit> {
        val keyword = query.trim()
        if (keyword.isEmpty()) {
            return candidates.map { member ->
                AitSearchHit(
                    member = member,
                    hitType = AitHitType.None,
                    hitStart = 0,
                    hitEnd = 0,
                    primary = member.displayName,
                    secondary = "",
                    primaryHit = null,
                    secondaryHit = null,
                )
            }
        }

        return candidates.mapNotNull { match(it, keyword) }
    }

    /**
     * Matching of individual members.
     *
     * @return If hit, return result; if no hit, return null (will be filtered out)
     */
    internal fun match(member: AitMember, keyword: String): AitSearchHit? {
        // Try in sequence according to the `||` short circuit sequence of the old project.
        matchField(member.alias, keyword)?.let { range ->
            return buildHit(member, AitHitType.Alias, range)
        }
        matchField(member.teamNick, keyword)?.let { range ->
            return buildHit(member, AitHitType.TeamNick, range)
        }
        matchField(member.userName, keyword)?.let { range ->
            return buildHit(member, AitHitType.UserName, range)
        }
        matchField(member.accountId, keyword)?.let { range ->
            return buildHit(member, AitHitType.Account, range)
        }
        return null
    }

    /**
     * Find hit intervals in a single field.
     *
     * @return Hit character range (half-open); empty field or no hit returns null
     */
    internal fun matchField(value: String, keyword: String): IntRange? {
        if (value.isBlank() || keyword.isEmpty()) return null
        val index = value.indexOf(keyword, ignoreCase = true)
        if (index < 0) return null
        return index until (index + keyword.length)
    }

    /**
     * Assemble the "main row/subrow/highlight position" required for display.
     *
     * ## Why is a subline needed?
     *
     * Rules for the old project `bindMemberName`: If the **hit field is not the main display field**,
     * Just display the hit field as the second line, otherwise the user will not be able to see "why this person was found."
     *
     * For example: Search for "Li Si", someone's remark is "Lao Wang" and his real name is "Li Si".
     * The main line displays "Lao Wang" (remarks take priority), the subline displays "Li Si" and highlights——
     * Only then did the user know that the search result was based on their real name.
     *
     * ## Align old projects branch by branch
     *
     * | hitType | primary | secondary |
     * |---|---|---|
     * | Alias | Remarks | None |
     * | TeamNick | Notes (use if available) / Group Nickname | Group Nickname (only if notes exist) |
     * | UserName | Notes / Group Nickname / Username | Username field (only if the previous one exists) |
     * | Account | Display name | Account number (when different from display name) |
     */
    private fun buildHit(
        member: AitMember,
        hitType: AitHitType,
        range: IntRange,
    ): AitSearchHit = when (hitType) {
        AitHitType.None -> buildNoneHit(member, range)
        AitHitType.Alias -> buildAliasHit(member, range)
        AitHitType.TeamNick -> buildTeamNickHit(member, range)
        AitHitType.UserName -> buildUserNameHit(member, range)
        AitHitType.Account -> buildAccountHit(member, range)
    }

    /** Unsearched status: Main line display name, no highlighting, no sub-line */
    private fun buildNoneHit(member: AitMember, range: IntRange) = AitSearchHit(
        member = member,
        hitType = AitHitType.None,
        hitStart = range.first,
        hitEnd = range.last + 1,
        primary = member.displayName,
        secondary = "",
        primaryHit = null,
        secondaryHit = null,
    )

    /** Hit notes: Notes are the main display field and no sub-line is needed. */
    private fun buildAliasHit(member: AitMember, range: IntRange) = AitSearchHit(
        member = member,
        hitType = AitHitType.Alias,
        hitStart = range.first,
        hitEnd = range.last + 1,
        primary = member.alias,
        secondary = "",
        primaryHit = range,
        secondaryHit = null,
    )

    /**
     * Hit group nickname.
     *
     * When there are remarks: the main line is the remarks, and the subline is the (highlighted) group nickname;
     * When there is no note: the group nickname is directly used as the main line and highlighted.
     */
    private fun buildTeamNickHit(member: AitMember, range: IntRange): AitSearchHit {
        if (member.alias.isNotBlank()) {
            return AitSearchHit(
                member = member,
                hitType = AitHitType.TeamNick,
                hitStart = range.first,
                hitEnd = range.last + 1,
                primary = member.alias,
                secondary = member.teamNick,
                primaryHit = null,
                secondaryHit = range,
            )
        }
        return AitSearchHit(
            member = member,
            hitType = AitHitType.TeamNick,
            hitStart = range.first,
            hitEnd = range.last + 1,
            primary = member.teamNick,
            secondary = "",
            primaryHit = range,
            secondaryHit = null,
        )
    }

    /**
     * Hit username.
     *
     * In the main line, take "Remarks>Group Nickname>Username"; only if a previous level exists, then
     * Put the user name in the sub-line (otherwise "main line = user name, sub-line = user name" will be repeated).
     */
    private fun buildUserNameHit(member: AitMember, range: IntRange): AitSearchHit {
        val primary = firstNonEmpty(member.alias, member.teamNick, member.userName)
        val hasSecondary = member.alias.isNotBlank() || member.teamNick.isNotBlank()
        return AitSearchHit(
            member = member,
            hitType = AitHitType.UserName,
            hitStart = range.first,
            hitEnd = range.last + 1,
            primary = primary,
            secondary = if (hasSecondary) member.userName else "",
            primaryHit = if (primary == member.userName) range else null,
            secondaryHit = if (hasSecondary) range else null,
        )
    }

    /** Hit account number: display name of the main row, only if the account number is different from the display name, put the sub row */
    private fun buildAccountHit(member: AitMember, range: IntRange): AitSearchHit {
        val display = member.displayName
        val showSecondary = display != member.accountId
        return AitSearchHit(
            member = member,
            hitType = AitHitType.Account,
            hitStart = range.first,
            hitEnd = range.last + 1,
            primary = display,
            secondary = if (showSecondary) member.accountId else "",
            primaryHit = if (display == member.accountId) range else null,
            secondaryHit = if (showSecondary) range else null,
        )
    }

    private fun firstNonEmpty(vararg values: String): String =
        values.firstOrNull { it.isNotBlank() }.orEmpty()
}
