/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.data

import android.content.Context
import android.content.SharedPreferences
import com.netease.yunxin.kit.chatcore.sdk.NIMUserService
import com.netease.yunxin.kit.im.contact.model.ContactItem
import com.netease.yunxin.kit.im.contact.model.TeamItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.withContext

/**
 * Global search data source (friends + teams, **local only**).
 *
 * ## Why not use the SDK search APIs
 *
 * - `V2NIMFriendService.searchFriendByOption` / `V2NIMTeamService.searchTeamByKeyword`
 *   are **cloud** searches: they require network requests, add latency, and fail offline.
 * - The design calls for local filtering with results appearing as the user types.
 * - Friend and team counts are small (tens to hundreds), so fetching all data and filtering in memory
 *   is faster than making a network request for every keystroke and avoids flicker from network jitter.
 *
 * ## Caching strategy
 *
 * The full lists are **loaded only on the first search** and reused afterward.
 * The search page is a short-lived secondary page: enter → type → leave, with little chance for friends or teams to change.
 * Reloading on every input would increase result latency and worsen the experience.
 */
class ContactSearchDataSource {

    private val friendSource = ContactDataSource()
    private val teamSource = TeamListDataSource()

    val events: SharedFlow<ContactEvent> = friendSource.events

    init {
        friendSource.observeChanges()
    }

    fun release() {
        friendSource.release()
    }

    fun invalidateFriends() {
        allFriends = null
    }

    fun invalidateTeams() {
        allTeams = null
    }

    fun clearForAccountBoundary() {
        allFriends = null
        allTeams = null
        loadedAccount = null
    }

    /** Full friend cache; null means it has not been loaded yet. */
    private var allFriends: List<ContactItem>? = null

    /** Full team cache. */
    private var allTeams: List<TeamItem>? = null

    private var loadedAccount: String? = null

    private fun ensureAccountBoundary() {
        val account = NIMUserService.currentAccountId()
        if (loadedAccount != account) {
            allFriends = null
            allTeams = null
            loadedAccount = account
        }
    }

    /**
     * Preloads all data once on page entry so the first character immediately produces results.
     *
     * Does not throw on failure: the search page should not show an error page because preloading failed;
     * the next input will retry.
     */
    suspend fun preload() {
        ensureAccountBoundary()
        if (allFriends != null && allTeams != null) return

        coroutineScope {
            // Load friends and teams in parallel to halve the wait time.
            val friendsJob = async { friendSource.loadFriends() }
            val teamsJob = async { teamSource.loadJoinedTeams() }

            friendsJob.await().onSuccess { allFriends = it }
            teamsJob.await().onSuccess { allTeams = it }
        }
    }

    /**
     * Searches.
     *
     * @param keyword query keyword; the caller must ensure it is not blank
     * @return grouped results; the caller shows the empty state when both groups are empty
     */
    suspend fun search(keyword: String): SearchResult = withContext(Dispatchers.Default) {
        ensureAccountBoundary()
        preload()

        val q = keyword.trim()
        if (q.isEmpty()) return@withContext SearchResult()

        SearchResult(
            friends = allFriends.orEmpty().mapNotNull { it.toHit(q) },
            teams = allTeams.orEmpty().mapNotNull { it.toTeamHit(q) },
        )
    }

    companion object {
        /** Limit: more results than one screen can show are not useful and should not require long scrolling. */
        private const val RESULT_LIMIT = 50
    }
}

/**
 * Friend hit matching (strictly aligned with legacy `SearchRepo.searchFriend` + `FriendViewHolder`).
 *
 * ## Keep two things separate
 *
 * 1. **What matched** (determines which row is highlighted) — `SearchRepo`: alias → nickname → account, stopping at the first match.
 * 2. **What each row displays** (determines the text) — `FriendViewHolder.onBindData`.
 *
 * ## Legacy display rules (`tvNickName` = title, `tvName` = subtitle)
 *
 * | Hit type | Title `tvNickName` | Subtitle `tvName` |
 * | --- | --- | --- |
 * | **Alias** | Alias (highlighted) | **Hidden** |
 * | **Nickname** | With alias → alias<br>Without alias → nickname (highlighted) | With alias → nickname (highlighted)<br>Without alias → **Hidden** |
 * | **Account** | With alias → alias<br>Without alias but with nickname → nickname<br>Neither → account (highlighted) | With alias/with nickname → account (highlighted)<br>Neither → **Hidden** |
 *
 * ## Core rule (the first version got this wrong)
 *
 * **The title is always the display name in the order alias first, then nickname, then account;**
 * **the matched field always appears in the subtitle unless it is already the title.**
 *
 * It is tempting to “promote the matched field to the title”, but that is wrong:
 * the alias is the name the user recognizes, so the title must not change with the search.
 * A match determines only “where to highlight”, not “which field is the title”.
 */
private fun ContactItem.toHit(query: String): FriendSearchHit? {
    // ---- 1. What matched (same priority as the legacy project) ----
    val aliasHit = alias.takeIf { it.isNotBlank() }?.let { findHit(it, query) }
    val nameHit = nickname.takeIf { it.isNotBlank() }?.let { findHit(it, query) }
    val accountHit = findHit(accountId, query)

    val hitType = when {
        aliasHit != null -> HitType.Alias
        nameHit != null -> HitType.UserName
        accountHit != null -> HitType.Account
        else -> return null
    }

    // ---- 2. Assign title / subtitle according to the legacy table ----
    return when (hitType) {
        HitType.Alias -> FriendSearchHit(
            item = this,
            title = alias,
            titleHit = aliasHit,
            subtitle = "",
            hitType = hitType,
        )

        HitType.UserName -> if (alias.isNotBlank()) {
            // With an alias: title = alias (not highlighted), subtitle = nickname (highlighted).
            FriendSearchHit(this, title = alias, titleHit = null, subtitle = nickname, hitType = hitType)
                .copy(subtitleHit = nameHit)
        } else {
            // Without an alias: use and highlight the nickname as the title, with no subtitle.
            FriendSearchHit(this, title = nickname, titleHit = nameHit, subtitle = "", hitType = hitType)
        }

        HitType.Account -> when {
            alias.isNotBlank() ->
                FriendSearchHit(this, title = alias, titleHit = null, subtitle = accountId, hitType = hitType)
                    .copy(subtitleHit = accountHit)

            nickname.isNotBlank() ->
                FriendSearchHit(this, title = nickname, titleHit = null, subtitle = accountId, hitType = hitType)
                    .copy(subtitleHit = accountHit)

            // Without an alias or nickname: use and highlight the account as the title.
            else ->
                FriendSearchHit(this, title = accountId, titleHit = accountHit, subtitle = "", hitType = hitType)
        }

        else -> null
    }
}

/** Team hit: match only the team name (legacy `searchTeam` also does not match teamId). */
private fun TeamItem.toTeamHit(query: String): TeamSearchHit? {
    val hit = findHit(name, query) ?: return null
    return TeamSearchHit(item = this, title = name, titleHit = hit)
}

/**
 * Results from one search.
 *
 * Split into friends and teams instead of one mixed list:
 * design 0.svg uses a “group title + rows in the group” structure,
 * and finding a person is a different mental task from finding a team, so mixing them makes scanning dozens of rows harder.
 */
data class SearchResult(
    val friends: List<FriendSearchHit> = emptyList(),
    val teams: List<TeamSearchHit> = emptyList(),
) {
    val isEmpty: Boolean get() = friends.isEmpty() && teams.isEmpty()
    val totalCount: Int get() = friends.size + teams.size
}

/**
 * Recent search history (locally persisted).
 *
 * ## Data structure
 *
 * Store entries as one string using `\\u0001` as the separator instead of JSON:
 * each entry has only one field, the keyword, so JSON serialization is unnecessary.
 * A keyword cannot contain `\\u0001` (it cannot be typed in the input field), making the separator safe.
 *
 * ## Why the limit is 10
 *
 * More entries do not fit on one screen and older entries are less useful.
 * New searches are inserted at the front (most recent first), and excess entries are truncated.
 */
class SearchHistoryStore(context: Context) {

    private val appContext = context.applicationContext

    private fun prefs(): SharedPreferences? {
        val account = com.netease.yunxin.kit.chatcore.sdk.NIMUserService.currentAccountId()
            ?.takeIf { it.isNotBlank() }
            ?: return null
        return appContext.getSharedPreferences(PREFS_NAME + account, Context.MODE_PRIVATE)
    }

    /** Current history (most recent first). */
    fun load(): List<String> {
        val raw = prefs()?.getString(KEY_HISTORY, null).orEmpty()
        if (raw.isEmpty()) return emptyList()
        return raw.split(SEPARATOR).filter { it.isNotBlank() }
    }

    /**
     * Records a search.
     *
     * An existing keyword is **moved to the front** instead of duplicated,
     * so repeatedly searching for the same person does not fill the list with one keyword.
     */
    fun record(keyword: String) {
        val k = keyword.trim()
        if (k.isEmpty()) return

        val current = load().toMutableList()
        current.remove(k)
        current.add(0, k)

        write(current.take(MAX_ITEMS))
    }

    /** Removes one entry. */
    fun remove(keyword: String) {
        write(load().filterNot { it == keyword })
    }

    /** Clears all entries. */
    fun clear() {
        write(emptyList())
    }

    private fun write(list: List<String>) {
        // Use the native SharedPreferences API instead of depending on androidx.core:core-ktx.
        // The ui-contact module does not import it directly, so the `edit {}` extension would not compile.
        prefs()?.edit()
            ?.putString(KEY_HISTORY, list.joinToString(SEPARATOR))
            ?.apply()
    }

    private companion object {
        const val PREFS_NAME = "nim_search_history"
        const val KEY_HISTORY = "recent_keywords"

        /**
         * Use a non-printable separator that cannot occur in a keyword,
         * preventing a search such as “a,b” from being incorrectly split into two entries.
         */
        const val SEPARATOR = "\u0001"
        const val MAX_ITEMS = 10
    }
}
