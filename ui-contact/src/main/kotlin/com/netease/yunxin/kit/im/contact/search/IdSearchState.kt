/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.search

/**
 * What to search for on the search page.
 *
 * The two pages (group/user) **structure is exactly the same**, only:
 * - Title copywriting
 * - Search box placeholder copy
 * - Query SDK interface
 * - Jump to the details page
 *
 * Therefore, use the same [IdSearchScreen] bearer and rely on this enumeration to distinguish.
 * Instead of making two nearly identical copies of the Composable.
 */
enum class IdSearchKind {
    /** Search by group id */
    GROUP,

    /** Search by user id */
    USER,
}

/**
 * Search page status.
 *
 * ## Why does Idle have a separate state?
 *
 * "I just came in and haven't searched yet" and "I searched but there are no results" are completely different in UI:
 * - Idle: nothing is displayed (the user has not entered yet)
 * - Empty: Displays "No relevant results found" (user's decision on 2026-12-09)
 *
 * If combined into one "result is empty", the user will see a "not found" prompt without input.
 * Like something went wrong.
 *
 * ## Why search needs to be triggered explicitly
 *
 * User 2026-12-09 decision: **Click the keyboard search key to search**, without input anti-shake.
 * Reason: This is an exact query by id. Querying while doing so will generate a large number of meaningless requests.
 * (Check every character typed, and most of them are half ids).
 */
sealed interface IdSearchState {

    /** Not searched: Just entered the page / cleared the input */
    data object Idle : IdSearchState

    /** Searching */
    data object Searching : IdSearchState

    /** Found results */
    data class Found(val result: IdSearchResult) : IdSearchState

    /** Searched but no results (user 2026-12-09: empty prompt displayed) */
    data object Empty : IdSearchState

    /** Query failed (network/permissions, etc.) */
    data class Failed(val message: String?) : IdSearchState
}

/**
 * The result of an id query.
 *
 * ## Why not use `IdSearchResult?`
 *
 * It is impossible to distinguish between "checked and confirmed that it does not exist" and "query failed (timeout/network error)" using nullable types.
 * The two have completely different meanings to users:
 * - Does not exist → "No relevant results found" (user input for this check)
 * - Failure → "Search failed, please try again later" (the user should try again)
 *
 * The first version uses `null` to indicate all failure conditions, which causes "Not Found" to be displayed even when the network is disconnected**.
 * The user will think that the account number is wrong.
 */
sealed interface IdSearchOutcome {

    /** Found it */
    data class Hit(val result: IdSearchResult) : IdSearchOutcome

    /** Checked, indeed there is no such id */
    data object NotFound : IdSearchOutcome

    /** The query itself failed (timeout/network/permissions). [message] can be null */
    data class Failed(val message: String?) : IdSearchOutcome
}

/**
 * One search result.
 *
 * Use a flat structure instead of two types of "group/user":
 * The list rows display exactly the same thing (avatar + name),
 * After clicking in, you can use the ID to check the details page, without bringing the complete object.
 *
 * @param id group id or user account
 * @param displayName display name
 * @param avatarUrl avatar, empty string means none
 */
data class IdSearchResult(
    val id: String,
    val displayName: String,
    val avatarUrl: String,
    /** Whether search results are allowed to display Add Friend; I and existing friends cannot add. */
    val canAddFriend: Boolean = true,
    /**
     * User search results: mobile phone number (`V2NIMUser.mobile`), displayed below the nickname.
     * Empty string = not set or group search result. 2026-12-23 User request.
     */
    val mobile: String = "",
    /**
     * Group search results: Whether the current account is already in the group.
     *
     * 2026-12-23 User requirements: Already in the group → Click on the result to enter the group chat page directly;
     * Not in the group → The Request button is displayed on the right side of the results (click to enter the group information page).
     */
    val joined: Boolean = false,
)

/**
 * Search state decisions (pure functions).
 *
 * ## Why take it out?
 *
 * `viewModelScope` in ViewModel depends on `Dispatchers.Main`,
 * A single test requires an additional reference to `kotlinx-coroutines-test` (currently not available in the project).
 *
 * What is really prone to errors is only these **judgment rules**, not the coroutine scheduling itself.
 * Extracting the rules into pure functions can be directly tested without introducing new dependencies for it.
 */
object IdSearchRules {

    /**
     * When the user presses the search key, should the request actually be sent?
     *
     * Empty strings / pure spaces are not checked: this is a waste of requests and will cause users to see "not found"——
     * But in fact he entered nothing.
     */
    fun shouldSearch(keyword: String): Boolean = keyword.trim().isNotEmpty()

    /**
     * Query results → Page status.
     *
     * **Three results must be mapped to three states**, and failure cannot be counted as "not found".
     */
    fun stateOf(outcome: IdSearchOutcome): IdSearchState = when (outcome) {
        is IdSearchOutcome.Hit -> IdSearchState.Found(outcome.result)
        IdSearchOutcome.NotFound -> IdSearchState.Empty
        is IdSearchOutcome.Failed -> IdSearchState.Failed(outcome.message)
    }
}
