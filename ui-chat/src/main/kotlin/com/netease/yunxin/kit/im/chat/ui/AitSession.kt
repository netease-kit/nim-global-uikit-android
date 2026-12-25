/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.netease.yunxin.kit.chatcore.message.AitDraft
import com.netease.yunxin.kit.chatcore.message.MentionPayload
import com.netease.yunxin.kit.chatcore.team.NIMTeamMemberCache
import com.netease.yunxin.kit.im.chat.ui.composer.AitInputController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.chatcore.message.AitMember
import com.netease.yunxin.kit.chatcore.message.AitMemberSource
import com.netease.yunxin.kit.chatcore.message.ConversationType
import com.netease.yunxin.kit.chatcore.message.SenderResolver
import com.netease.yunxin.kit.chatcore.sdk.NIMUserService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.netease.yunxin.kit.chatcore.message.AitAtAllPolicy
import com.netease.nimlib.sdk.v2.conversation.enums.V2NIMConversationType
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.nimlib.sdk.v2.utils.V2NIMConversationIdUtil

/**
 * Session-level state machine for group chat @.
 *
 * ## Why extracted from `ChatViewModel`
 *
 * `ChatViewModel` is already 2700+ lines long. @ This piece has its own complete status (draft, pop-up window,
 * Candidate list, cursor), stuffing it in will make that class harder to read. After taking it out:
 * - The reading and writing of status are all internal, ViewModel only forwards
 * - You can think about "@'s state transition" independently
 *
 * ## Status
 *
 * ```
 * Enter "@" → sheetVisible = true, the candidate list is populated
 * Select the member → replace the text with "@name", sheetVisible = false
 * Close the pop-up window → sheetVisible = false, @ remains in the text (Q5: used as a normal character)
 * Sent successfully → draft.reset(), sheetVisible = false
 * Switch session → Overall reset
 * ```
 *
 * ## Why is the cursor here?
 *
 * `AitInputController` determines "whole block backspace" and needs to delete the boundary of the interval.
 * The deletion boundary is pushed out by text diff and does not require a cursor.
 * But **triggering the pop-up window** requires knowing where `@` is inserted - this can be obtained from `start` of diff.
 *
 * So this class ** does not hold the cursor ** and only receives `TextFieldValue` for diff.
 * The cursor is always managed by `BasicTextField` itself (see comments on `rememberTextFieldValue`).
 */
class AitSession(
    private val conversationId: String,
    /**
     * Coroutine scope. Passed by ViewModel `viewModelScope` - `AitSession` itself
     * Does not hold a life cycle and must be automatically canceled when leaving the page.
     */
    private val scope: CoroutineScope,
) {

    private val controller = AitInputController()

    /** Candidate data assembler (group members + user information + friend notes)*/
    private val source = AitMemberSource()

    /** Whether the pop-up window is visible*/
    private val _sheetVisible = MutableStateFlow(false)
    val sheetVisible: StateFlow<Boolean> = _sheetVisible.asStateFlow()

    /** Full list of candidate members for the pop-up window (including 4 searchable fields)*/
    private val _members = MutableStateFlow<List<AitMember>>(emptyList())
    val members: StateFlow<List<AitMember>> = _members.asStateFlow()

    /**
     * Whether the candidate is still loading.
     *
     * Used to distinguish "loading" from "really no one" - both show that the list is empty,
     * But the copywriting is completely different ("Loading..." vs "No relevant members found").
     */
    private val _candidatesLoading = MutableStateFlow(false)
    val candidatesLoading: StateFlow<Boolean> = _candidatesLoading.asStateFlow()

    /** The position where the "@" character is inserted, used to replace when a member is selected in the pop-up window*/
    private var atIndex: Int = -1

    /** Old text snapshot for next diff*/
    private var lastValue: TextFieldValue = TextFieldValue("")

    /** Whether to allow @everyone (group owner/administrator)*/
    private var canAtAll: Boolean = false

    /** New text after the last input change (for the caller to write back to the input of the VM)*/
    var pendingText: String? = null
        private set

    /**
     * The input changes.
     *
     * @param old before change
     * @param new after change
     * @param isGroup Whether to chat in a group. Single chat is not triggered @ (Q4: Don’t do it)
     * @return The entire deletion interval that requires additional processing by the caller; if not, null
     */
    fun onInput(old: TextFieldValue, new: TextFieldValue, isGroup: Boolean): Removal? {
        val wasSheetVisible = _sheetVisible.value
        val result = controller.onInputChanged(old, new)
        lastValue = new

        return when (result) {
            AitInputController.EditResult.None -> null

            AitInputController.EditResult.TextChanged -> {
                publishRanges()
                // After @, continue typing (for example, `@Zhang` and continue typing "three") → close the pop-up window.
                // The old project was "the pop-up window remains open until it is selected or clicked to close".
                // But then the pop-up window will still be there when the user is typing outside the search box, which will block the view.
                //
                // ⚠️ This behavior is different from the old project** and is a known deviation.
                // Noted in `docs/longpress-alignment.md` sibling diff list.
                if (wasSheetVisible) _sheetVisible.value = false
                null
            }

            is AitInputController.EditResult.AtTyped -> {
                if (isGroup) {
                    atIndex = result.atIndex
                    _sheetVisible.value = true
                    loadCandidates()
                }
                null
            }

            is AitInputController.EditResult.RemoveSegment -> {
                _sheetVisible.value = false
                publishRanges()
                Removal(result.start, result.end)
            }
        }
    }

    /**
     * Select members (or @everyone).
     *
     * @param candidate null means "@Everyone" is selected
     * @param current current input box state
     * @param allName The display name of "@everyone" (for resources, see the caller)
     * @return the new input box state; the caller updates the text accordingly
     */
    fun select(candidate: AitMember?, current: TextFieldValue, allName: String): TextFieldValue? {
        if (atIndex < 0 || atIndex > current.text.length) {
            _sheetVisible.value = false
            return null
        }

        val accountId = candidate?.accountId ?: MentionPayload.ACCOUNT_ALL
        val displayName = candidate?.mentionName ?: allName

        val newValue = controller.selectMember(
            accountId = accountId,
            displayName = displayName,
            atIndex = atIndex,
            current = current,
        )
        lastValue = newValue
        _sheetVisible.value = false
        atIndex = -1
        publishRanges()
        return newValue
    }

    /** Close the pop-up window (@ remains in the text as a normal character - Q5)*/
    fun dismissSheet() {
        _sheetVisible.value = false
        atIndex = -1
    }

    /** Reset after sending*/
    fun reset() {
        searchLoadJob?.cancel()
        controller.reset()
        _sheetVisible.value = false
        atIndex = -1
        lastValue = TextFieldValue("")
        publishRanges()
    }

    /** Is there a valid @*/
    fun hasActive(): Boolean = controller.hasActive()

    /** Assemble the send payload; return null if there is no valid @*/
    fun payload(): MentionPayload? = MentionPayload.from(controller.draft())

    /** Highlight interval for input box rendering*/
    fun ranges(): List<AitDraft.Range> = controller.activeRanges()

    /**
     * Flow version of highlighted interval.
     *
     * `AitDraft` is a mutable object and has no change notification. Each time the input is entered, the interval is recalculated and pushed to the UI——
     * The number of intervals is very small (usually 0~3), the cost can be ignored, and the result is "always synchronized with the text".
     */
    private val _ranges = MutableStateFlow<List<AitDraft.Range>>(emptyList())
    fun rangesFlow(): StateFlow<List<AitDraft.Range>> = _ranges.asStateFlow()

    /** Refresh interval snapshot. It must be called after any operation that will change the draft.*/
    private fun publishRanges() {
        _ranges.value = controller.activeRanges()
    }

    private val _canAtAll = MutableStateFlow(false)
    fun canAtAllFlow(): StateFlow<Boolean> = _canAtAll.asStateFlow()

    /**
     * The state of the last input box, used for diff.
     *
     * ## Read only, **Do not** synchronize the current text here
     *
     * Previously this method was called `snapshot(text)`, which would "conveniently" change lastValue to the incoming text.
     * As a result, the `old` and `new` obtained by diff are always the same, **always calculate "no change"**——
     * One of the reasons why the pop-up window will not pop up when you hit `@`.
     *
     * Snapshots are only updated at two times:
     * - inside [onInput] (user type, after diff)
     * - [syncExternal] (external clear/insert expression)
     */
    fun lastValue(): TextFieldValue = lastValue

    /**
     * The text has been changed externally (cleared after sending, emoticon inserted).
     *
     * ## Why can't I go [onInput]
     *
     * `onInput` will determine "whether @ is hit" and "whether a pop-up window is required".
     * Clearing and inserting emoticons are not the user typing characters, so they should not trigger pop-ups.
     * But the range in the draft must be moved accordingly, otherwise the misplaced @ will be included in the next send.
     *
     * ## Why is the cursor at the end?
     *
     * After external text modification, the old cursor is likely to go out of bounds (length is 0 after clearing).
     * Putting it at the end is the only position that doesn't cross the line.
     */
    fun syncExternal(text: String) {
        if (lastValue.text == text) return
        val next = TextFieldValue(text, TextRange(text.length))
        controller.onInputChanged(lastValue, next)
        lastValue = next
        publishRanges()
    }

    // ────────────────────────────────────────────────────────────
    // candidate list
    // ────────────────────────────────────────────────────────────

    /**
     * Get the group id.
     *
     * conversationId is in the form of `teamId|type|targetId`, and the first paragraph is the group id.
     * Use `SenderResolver.teamIdOf` instead of bare `substringBefore("|")`,
     * In case the session type is not a group, it can return an empty string (to avoid looking up the p2p id as a group).
     */
    /**
     * Parse the group type directly from `conversationId`.
     *
     * ## Why not check the SDK
     *
     * `NIMTeamMemberCache.resolveTeamType` To ask for the group information of NORMAL / SUPER in sequence,
     * When the local device is not synchronized, all returns null (verified on a real machine).
     * And `V2NIMConversationIdUtil.conversationType(id)` is parsed directly from the id string,
     * Zero requests and no dependence on local libraries are the correct sources here.
     *
     * @return Group type; if it cannot be parsed (non-group chat/id format exception), null will be returned, and the caller will fall back
     */
    private fun conversationTeamType(): V2NIMTeamType? = runCatching {
        when (V2NIMConversationIdUtil.conversationType(conversationId)) {
            V2NIMConversationType.V2NIM_CONVERSATION_TYPE_TEAM ->
                V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL
            V2NIMConversationType.V2NIM_CONVERSATION_TYPE_SUPER_TEAM ->
                V2NIMTeamType.V2NIM_TEAM_TYPE_SUPER
            else -> null
        }
    }.getOrNull()

    private fun teamId(): String =
        SenderResolver.teamIdOf(conversationId, ConversationType.TEAM)

    /**
     * Load candidate members and **subscribe to cache changes**.
     *
     * ## Why it is necessary to subscribe (this is the root cause of "empty content")
     *
     * The group member cache is **asynchronous lazy loading**: in the chat page `loadInitial`
     * After `acquire` `launch { loadNextPage }`, it takes several hundred milliseconds for page 1 to arrive.
     *
     * The first version of the implementation only fetched `allMembers()` once **synchronously** at the moment of hitting `@`.
     * If a user enters the group, type `@` immediately (it is normal, often it is the person you want to @),
     * The cache has not been filled yet → **Get the empty list → The content of the pop-up window is empty**.
     *
     * The old project is `TeamMemberCache.addMemberChangedListener` + paging callback,
     * `refreshDialog` as soon as the data arrives. Use `NIMTeamMemberCache.members` here
     * This `StateFlow` achieves the same effect: candidates are reassembled as soon as the cache changes.
     *
     * ## Why should the teamId be empty?
     *
     * If there is no group ID for single chat, `load` will check for an empty group and send the request in vain.
     */
    private fun loadCandidates() {
        val tid = teamId()
        if (tid.isBlank()) {
            _candidatesLoading.value = false
            return
        }

        _candidatesLoading.value = true

        // Subscribe to cache changes (cancel the last one first to avoid repeated subscriptions).
        //
        // ⚠️ **Cannot** return directly when `members.isEmpty()` ——
        // In this way, when "the cache is always empty" (for example, loading fails), the pop-up window will always be blank.
        // Users only see the search box and think the functionality is broken.
        // The empty list must also be pushed in so that the UI can display "No members yet" instead of being infinitely blank.
        candidateJob?.cancel()
        candidateJob = scope.launch {
            NIMTeamMemberCache.members.collect { members ->
                if (members.isNotEmpty()) {
                    refreshCandidates(tid)
                } else {
                    // The cache is empty: first give an empty list (the UI displays an empty state), and make sure that someone is pulling it
                    _members.value = emptyList()
                    _candidatesLoading.value = true
                }
            }
        }

        // Assemble it once immediately + pull out the data.
        //
        // ## Why do you need to tell the truth loadNextPage
        //
        // The normal path is chat page `loadInitial` or `acquire + loadNextPage`.
        // But if the user enters the group and immediately type @** (very common), the asynchronous loading may not be completed yet;
        // What's worse is that if it is not sent for any reason, the cache will always be empty.
        //
        // Here’s a quick tip: if the cache is empty, pull it out automatically. `loadNextPage` has internal
        // `allLoaded` / Concurrency protection, repeated calls will not repeat requests.
        scope.launch {
            val current = NIMTeamMemberCache.allMembers(tid)
            if (current.isEmpty()) {
                val acquired = NIMTeamMemberCache.acquire(tid)
                val r = runCatching {
                    // Use the type in the session id, **do not use probe**.
                    //
                    // Why: `resolveTeamType` asks for SDK group information when there is no local synchronization
                    // Will fail (2026-12-14 real machine: `cannot resolve teamType`).
                    // And conversationId itself encodes the type, so you shouldn’t check the information again for nothing.
                    val type = conversationTeamType()
                    if (type != null) {
                        NIMTeamMemberCache.loadNextPage(tid, type)
                    } else {
                        NIMTeamMemberCache.loadNextPage(tid)
                    }
                }
            }
            refreshCandidates(tid)
            _candidatesLoading.value = false
        }
    }

    private var candidateJob: Job? = null

    /**
     * Load the next page of members (called when the list scrolls near the bottom).
     *
     * ## Why paging is needed
     *
     * The old project is 150/page, scroll to the 5th item from the bottom to trigger the next page
     * (`onScrollStateChanged` of `NormalAitContactSelectorDialog`).
     *
     * Our first edition is "full quantity at once". When the group gets bigger, there will be two problems:
     * 1. When you open it for the first time, you have to wait for the full volume to return, and the pop-up window will have a white screen for a long time.
     * 2. `SenderResolver` checks user information page by page, and the concurrency is very high in full volume
     *
     * So make up for pagination——`NIMTeamMemberCache.loadNextPage` has internal
     * `allLoaded` / Protection during loading, safe for repeated calls.
     */
    fun loadMore() {
        val tid = teamId()
        if (tid.isBlank()) return
        scope.launch {
            runCatching { NIMTeamMemberCache.loadNextPage(tid) }
                .onFailure { NIMLog.w(TAG, "loadMore failed: ${it.message}") }
            refreshCandidates(tid)
        }
    }

    /** Whether there are more members that have not been loaded (for the UI to determine whether to continue to trigger loadMore)*/
    fun hasMore(): Boolean = !NIMTeamMemberCache.allLoaded.value

    /**
     * Pull out all remaining pages (called when the search box is focused).
     *
     * ## Why search must be full
     *
     * The list is paginated, and only the loaded pages are in the cache. If the user searches for a person on page 3,
     * And the 3rd page has not been loaded yet, **cannot be found** - the user will feel that "this person is not in the group".
     *
     * ## There are defects in the old project here
     *
     * `NormalAitContactSelectorDialog` only filters loaded `members`,
     * Never trigger paging (see the "data acquisition" layer of `knowledge/legacy/group-ait.md`).
     * When the group has more than 150 people, the people behind it cannot be searched.
     *
     * ## Why not use `loadMore` loop
     *
     * `NIMTeamMemberCache.loadAll` already does this (2026-12-09 decision:
     * "Full load when clicking the search box"), internal processing `allLoaded` / cache group swap / token does not advance
     * and other boundaries. Direct reuse here without writing the loop yourself.
     *
     * ## Idempotent
     *
     * `loadAll` returns immediately when everything has been loaded. Repeated focus on the search box will not repeat the request.
     *
     * ## Why not use candidateJob
     *
     * `candidateJob` is a long-lived job that "subscribes to cache changes".
     * This is a one-time task, which can be canceled individually by using an independent job.
     * And the subscription will not be canceled just because the pop-up window is closed (subscription has its own life).
     */
    fun loadAllForSearch() {
        val tid = teamId()
        if (tid.isBlank()) return
        if (NIMTeamMemberCache.allLoaded.value) return

        // It was still being pulled last time and will not be initiated again.
        if (searchLoadJob?.isActive == true) return

        _candidatesLoading.value = true
        searchLoadJob = scope.launch {
            runCatching { NIMTeamMemberCache.loadAll(tid) }
                .onFailure { NIMLog.w(TAG, "loadAll for search failed: ${it.message}") }
            refreshCandidates(tid)
            _candidatesLoading.value = false
        }
    }

    /** The full load task triggered by search can be canceled individually*/
    private var searchLoadJob: Job? = null

    /**
     * Assemble candidates from the current cache and re-filter by existing search terms.
     *
     * ##Why retain search terms
     *
     * The user may be "searching and waiting" - the cache is loaded just as the keyword is being entered.
     * At this time, you need to add new members to the existing search results instead of clearing out the search terms and starting over.
     * The `query` in `AitSelectorSheet` is held by the UI and is only responsible here
     * Update "Full Candidates", filtering is done by UI using `AitSearch.filter`.
     */
    private suspend fun refreshCandidates(teamId: String) {
        val selfId = NIMUserService.currentAccountId().orEmpty()
        val loaded = runCatching { source.load(teamId, selfId) }
            .onFailure { NIMLog.w(TAG, "load candidates failed: ${it.message}") }
            .getOrDefault(emptyList())

        // @Everyone Is it available: **Read the group configuration**, not your own role.
        //
        // Old project `ChatUtils.teamAllowAllMemberAt(team)`:
        // It is only allowed if `yxAllowAt == "all"` is set in the group serverExtension. If not configured, it is allowed by default.
        // See the comments of `AitAtAllPolicy` for details (I wrote "group owner/administrator" wrong before).
        _canAtAll.value = AitAtAllPolicy.resolve(
            teamId = teamId,
            teamType = NIMTeamMemberCache.cachedTeamType(teamId),
        )
        _members.value = loaded
        if (loaded.isNotEmpty()) _candidatesLoading.value = false
    }

    private companion object {
        const val TAG = "AitSession"
    }
}

/** Additional intervals that need to be deleted from the input box (backspace the entire block)*/
data class Removal(val start: Int, val endExclusive: Int)
