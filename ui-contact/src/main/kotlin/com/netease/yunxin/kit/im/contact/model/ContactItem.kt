/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.model

import com.github.promeg.pinyinhelper.Pinyin

/**
 * A friend in the contact list.
 *
 * @param accountId Account ID, also used as the avatar color seed and the key for opening the profile page.
 * @param displayName Display name: alias first, then name, or the account ID if both are empty.
 * @param avatarUrl Avatar URL; an empty string means none is available.
 * @param alias The user's custom alias. The contact list only uses [displayName],
 *   but the **search page needs this**: the legacy project checks alias, name, and account ID in that order,
 *   using the matched field as the highlighted title. Merging them into displayName loses the matched field.
 * @param nickname The user's custom nickname; used as described above.
 */
data class ContactItem(
    val accountId: String,
    val displayName: String,
    val avatarUrl: String,
    val alias: String = "",
    val nickname: String = "",
)

/**
 * Alphabetical grouping for contacts.
 *
 * ## Sectioning rules
 *
 * 1. Use the first character of the display name.
 * 2. English → uppercase initial (A–Z).
 * 3. Chinese → pinyin initial (A–Z), using TinyPinyin.
 * 4. Other characters (numbers / symbols / Japanese kana / Arabic, etc.) → "#".
 * 5. Empty names → "#".
 *
 * ## Why TinyPinyin
 *
 * This matches the legacy project's `IndexBarDataHelperImpl.convert` (the same
 * `com.github.promeg.pinyinhelper.Pinyin` from the same JAR).
 *
 * ⛔ Do not hand-write a "Unicode range → initial" mapping: Chinese characters are
 * not ordered by pinyin, so range tables will misgroup characters and miss uncommon ones.
 */
object ContactGrouping {

    /** Group key for "other", sorted last. */
    const val OTHER = '#'

    /** Alphabet index order: A–Z + #. */
    val INDEX: List<Char> = ('A'..'Z').toList() + OTHER

    /**
     * Gets the grouping letter for a name.
     *
     * @return 'A'–'Z' or [OTHER]
     */
    fun initialOf(name: String): Char {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return OTHER

        val first = trimmed[0]

        // Pure ASCII letters: uppercase directly without invoking the pinyin engine.
        if (first in 'a'..'z') return first.uppercaseChar()
        if (first in 'A'..'Z') return first

        // Chinese character → pinyin initial.
        if (isChinese(first)) {
            val pinyin = Pinyin.toPinyin(first)
            val head = pinyin.firstOrNull()?.uppercaseChar()
            // TinyPinyin returns unknown characters unchanged, so head is not A–Z in that case.
            return if (head != null && head in 'A'..'Z') head else OTHER
        }

        return OTHER
    }

    /** Checks whether the character is a CJK unified ideograph (covering common Chinese characters and Extension A). */
    private fun isChinese(c: Char): Boolean =
        c.code in 0x4E00..0x9FFF || c.code in 0x3400..0x4DBF

    /**
     * Groups the friend list alphabetically.
     *
     * - Group order is fixed as A–Z, # (`#` is always last, matching the system contacts).
     * - Groups are sorted by [IN_GROUP_ORDER].
     * - Empty groups do not produce nodes (otherwise the list would contain blank rows).
     *
     * @return A list of `(letter, friends in the group)` in display order.
     */
    fun group(items: List<ContactItem>): List<Pair<Char, List<ContactItem>>> {
        if (items.isEmpty()) return emptyList()

        val buckets = items.groupBy { initialOf(it.displayName) }

        return INDEX.mapNotNull { letter ->
            val group = buckets[letter] ?: return@mapNotNull null
            letter to group.sortedWith(IN_GROUP_ORDER)
        }
    }

    /**
     * Sorts each group by display name, ignoring case, then by account ID as a fallback.
     *
     * The account ID fallback keeps **results stable**: without it, the relative order of two friends
     * with the same name would depend on the upstream response and could shift in the UI.
     */
    private val IN_GROUP_ORDER: Comparator<ContactItem> =
        compareBy<ContactItem> { it.displayName.lowercase() }
            .thenBy { it.accountId }
}
