/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.team

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.message.enums.V2NIMQueryDirection
import com.netease.nimlib.sdk.v2.team.V2NIMTeamListener
import com.netease.nimlib.sdk.v2.team.V2NIMTeamService
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeamJoinActionInfo
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamMemberRoleQueryType
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeam
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeamMember
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamChatBannedMode
import com.netease.nimlib.sdk.v2.team.option.V2NIMTeamMemberQueryOption
import com.netease.nimlib.sdk.v2.team.result.V2NIMTeamMemberListResult
import com.netease.yunxin.kit.chatcore.log.NIMLog
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Group member memory cache (**single group**).
 *
 * ## User decision-making (2026-12-09)
 *
 * > "Cache only requires a single group, enter the chat page to start caching, and exit to clean up."
 *
 * So only the slots for **one group** are reserved here:
 * - When entering the group chat page/group member page, call [acquire] to create a cache;
 * - Adjust [release] cleanup when exiting.
 *
 * The old project (`chatkit.cache.TeamMemberCache`) is also a single group, but it is **uncontrollable**:
 * `ensureTeam(teamId)` Once it discovers that teamId has changed, it silently discards the old Scope and creates a new one.
 * Therefore, when "Group A chat page + Group B member page" are opened at the same time, they will crowd out each other.
 * The party that opened later will not clean up after exiting, and the party that opened first will miss everything if it reads again.
 *
 * This class uses **reference counting** to solve:
 * - [acquire] Count +1, repeated entry with the same teamId will only be created once;
 * - [release] count -1, reset to zero to truly clean;
 * - When entering with a different teamId, clear the old group first (the semantics of a single group remain unchanged, but the behavior is predictable and observable).
 *
 * ## Sharing with group chat page
 *
 * When the group chat page needs "a member's nickname/avatar", go to [memberOf] / [allMembers],
 * The **same data** is read as the group member list page, and no repeated requests are made.
 *
 * ## Not responsible for anything
 *
 * There is no merging of user data (avatar/nickname) - that belongs to the display logic of the `ui-*` layer.
 * The cache only saves the [V2NIMTeamMember] returned by the SDK as it is to avoid coupling the SDK type with the display model.
 */
object NIMTeamMemberCache {

    /** Number of items on a single page.The SDK upper limit is 150, and old projects also take 150. */
    const val PAGE_SIZE = 150

    private const val TAG = "NIMTeamMemberCache"

    /** Group type candidates: Advanced group first, then super large group (V2 SDK does not have a discussion group) */
    private val TEAM_TYPES = listOf(
        V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL,
        V2NIMTeamType.V2NIM_TEAM_TYPE_SUPER,
    )

    /** The request timed out.Group member paging may be slow under weak network, so take 15 seconds. */
    private const val TIMEOUT_MS = 15_000L

    /**
     * An "empty and ended" page.
     *
     * The SDK cannot return real results when it fails. Use this sentinel to allow the coroutine to recover normally.
     * Avoid nullable overloads of `suspendCancellableCoroutine<T?>` from involving `onCancellation` parameters.
     * When the caller gets it, it is equivalent to "there is no data on this page and there is no next page."
     */
    private val EmptyPage: V2NIMTeamMemberListResult = object : V2NIMTeamMemberListResult {
        override fun getNextToken(): String = ""

        override fun isFinished(): Boolean = true

        override fun getMemberList(): List<V2NIMTeamMember> = emptyList()
    }

    private val teamService: V2NIMTeamService
        get() = NIMClient.getService(V2NIMTeamService::class.java)

    private val lock = Any()
    private var listenerRegistered = false

    private val teamListener = object : V2NIMTeamListener {
        override fun onSyncStarted() = Unit
        override fun onSyncFinished() = Unit
        override fun onSyncFailed(error: V2NIMError?) = Unit
        override fun onTeamCreated(team: V2NIMTeam?) = updateTeamInfo(team)
        override fun onTeamDismissed(team: V2NIMTeam?) {
            dispatchTeamLifecycle(team?.teamId, TeamCacheEvent.Type.DISMISSED)
        }
        override fun onTeamJoined(team: V2NIMTeam?) = updateTeamInfo(team)
        override fun onTeamLeft(team: V2NIMTeam?, isKicked: Boolean) {
            dispatchTeamLifecycle(
                team?.teamId,
                if (isKicked) TeamCacheEvent.Type.KICKED else TeamCacheEvent.Type.LEFT,
            )
        }
        override fun onTeamInfoUpdated(team: V2NIMTeam?) = updateTeamInfo(team)
        override fun onTeamMemberJoined(teamMembers: MutableList<V2NIMTeamMember>?) {
            applyMemberChanges(teamMembers.orEmpty(), changeType = MemberChangeType.ADDED)
        }
        override fun onTeamMemberKicked(
            operatorAccountId: String?,
            teamMembers: MutableList<V2NIMTeamMember>?,
        ) {
            applyMemberChanges(teamMembers.orEmpty(), changeType = MemberChangeType.REMOVED)
        }
        override fun onTeamMemberLeft(teamMembers: MutableList<V2NIMTeamMember>?) {
            applyMemberChanges(teamMembers.orEmpty(), changeType = MemberChangeType.REMOVED)
        }
        override fun onTeamMemberInfoUpdated(teamMembers: MutableList<V2NIMTeamMember>?) {
            applyMemberChanges(teamMembers.orEmpty(), changeType = MemberChangeType.UPDATED)
        }
        override fun onReceiveTeamJoinActionInfo(joinActionInfo: V2NIMTeamJoinActionInfo?) = Unit
    }

    /**
     * The currently cached group.null means no cache.
     *
     * ## Why is it single slot (confirmed by user on 2026-12-11)
     *
     * > "There will only be one group chat page"
     *
     * There are only two forms of real page stacks:
     * ```
     * Group A chat page → acquire(A) ref=1
     * Group A chat page → Group A member page → acquire(A) ref=2 (**same teamId**)
     * ```
     * The teamId of the member page comes from the current chat page (`TeamMemberListScreen(teamId = route.teamId)`),
     * So the two page teams are always the same - **no need for multiple groups to coexist**.
     *
     * Single slot + reference counting behavior:
     * - The second acquisition of the same group → reuse, refCount++
     * - Exit member page → refCount--, still > 0, no cleaning
     * - Exit the chat page → return refCount to 0 and clean it up
     */
    private var scope: Scope? = null

    /** Create a group or obtain the group information from the cloud first, and temporarily store it before acquire; it will be converted to regular information when entering team. */
    private var _preloadedTeamInfo: TeamInfoSnapshot? = null

    /**
     * A snapshot of the current group's members, for Compose to `collectAsState()` directly.
     *
     * After each write, emit a new **immutable** list (arranged according to sorting rules),
     * The caller no longer needs to sort or deduplicate themselves.
     */
    private val _members = MutableStateFlow<List<V2NIMTeamMember>>(emptyList())
    val members: StateFlow<List<V2NIMTeamMember>> = _members.asStateFlow()

    private val _changes = MutableSharedFlow<MemberCacheChange>(extraBufferCapacity = 16)
    val changes: SharedFlow<MemberCacheChange> = _changes.asSharedFlow()

    data class MemberCacheChange(
        val teamId: String,
        val addedAccountIds: List<String> = emptyList(),
        val removedAccountIds: List<String> = emptyList(),
        val updatedAccountIds: List<String> = emptyList(),
    )

    /**
     * Group-level lifecycle events.
     *
     * After the member cache is cleared, [teamInfo] will only become null, and the chat page cannot distinguish between "not loaded yet" and
     * "The group has been disbanded/I was kicked/I took the initiative to leave the group."One-time events are reserved here for page-level logic use.
     */
    data class TeamCacheEvent(
        val teamId: String,
        val type: Type,
    ) {
        enum class Type { DISMISSED, KICKED, LEFT }
    }

    private val _teamEvents = MutableSharedFlow<TeamCacheEvent>(extraBufferCapacity = 4)
    val teamEvents: SharedFlow<TeamCacheEvent> = _teamEvents.asSharedFlow()

    /**
     * A snapshot of the current group life cycle state.
     *
     * Coexists with one-time events: even if the page starts subscribing after the SDK callback, it can still read the latest
     * In the group failure state, the state required to close the page will not be lost due to SharedFlow replay=0.
     */
    private val _teamLifecycle = MutableStateFlow<TeamCacheEvent?>(null)
    val teamLifecycle: StateFlow<TeamCacheEvent?> = _teamLifecycle.asStateFlow()

    /** Whether the current cache has been fully loaded (deciding "whether to pull the next page"). */
    private val _allLoaded = MutableStateFlow(false)
    val allLoaded: StateFlow<Boolean> = _allLoaded.asStateFlow()

    /** The most recently obtained current group information (from SDK group events or cloud queries); for title bar/settings page sharing. */
    private val _teamInfo = MutableStateFlow<TeamInfoSnapshot?>(null)
    val teamInfo: StateFlow<TeamInfoSnapshot?> = _teamInfo.asStateFlow()

    data class TeamInfoSnapshot(
        val teamId: String,
        val name: String = "",
        val avatar: String = "",
        val memberCount: Int = 0,
        /** Group mute mode; the group chat page deduce whether the input field is muted based on this and the current member role. */
        val chatBannedMode: V2NIMTeamChatBannedMode? = null,
        /** Whether the group information is valid; when the old project `isValidTeam()` is false, the chat page is closed. */
        val isValidTeam: Boolean = true,
    ) {
        companion object {
            fun from(team: V2NIMTeam): TeamInfoSnapshot = TeamInfoSnapshot(
                teamId = team.teamId.orEmpty(),
                name = team.name.orEmpty(),
                avatar = team.avatar.orEmpty(),
                memberCount = team.memberCount,
                chatBannedMode = team.chatBannedMode,
                isValidTeam = team.isValidTeam,
            )
        }
    }

    /** The id of the current group, null if not cached. */
    fun currentTeamId(): String? = synchronized(lock) { scope?.teamId }

    /**
     * Called when entering the group chat page/group member page to create (or reuse) the group's cache.
     *
     * @param teamId group id
     * @return true indicates that the current cache is indeed this group
     */
    fun acquire(teamId: String): Boolean {
        if (teamId.isEmpty()) return false
        ensureListener()
        // Allow the group information that has been created/received from the cloud to be written first, and then the member cache is established;
        // In this way, when the new group enters the chat page, it will not be displayed as teamId because the local database has not been saved.
        synchronized(lock) {
            val existing = scope
            if (existing?.teamId == teamId) {
                existing.refCount++
                if (_teamInfo.value == null) {
                    _teamInfo.value = _preloadedTeamInfo?.takeIf { it.teamId == teamId }
                    if (_teamInfo.value != null) _preloadedTeamInfo = null
                }
                NIMLog.d(TAG, "acquire reuse team=$teamId ref=${existing.refCount}")
                return true
            }
            // Change group: throw away the old scope.
            //
            // ⚠️ The old refCount is not checked here - because of the constraints confirmed by the user
            // "There will only be one group chat page." The normal process cannot reach this branch.
            // (The same group will hit the reuse above).
            // If you really get here, it means there is an unexpected route (for example, in the future, you will be able to jump directly to another group from the session list).
            // Losing old data at this time is an "acceptable loss of information", but a warn will be displayed for easy discovery.
            //
            // Log in English: `chatcore` does not depend on `R.string`, and spec_selfcheck
            // The Chinese in the source code will be treated as "hard-coded copy" and an error will be reported.
            if (existing != null && existing.refCount > 0) {
                NIMLog.w(
                    TAG,
                    "acquire switch ${existing.teamId}(ref=${existing.refCount}) -> $teamId, " +
                        "dropping old scope. Check if two teams are really open at once.",
                )
            }
            scope = Scope(teamId)
            // When entering the same group for a new time, the page should not be accidentally closed by the invalid snapshot that has been processed last time.
            _teamLifecycle.value = null
            _members.value = emptyList()
            _allLoaded.value = false
            val preloaded = _preloadedTeamInfo?.takeIf { it.teamId == teamId }
            _teamInfo.value = preloaded
            _preloadedTeamInfo = null
            // Members who are pre-pulled after the group is created will be turned positive when acquired to avoid emptying the member cache on the first screen of the group.
            if (preloadedMembers.isNotEmpty()) {
                val incoming = preloadedMembers.filter { it.teamId == teamId }
                if (incoming.isNotEmpty()) {
                    incoming.forEach { member ->
                        val accountId = member.accountId
                        if (!accountId.isNullOrBlank()) {
                            scope?.byAccount?.put(accountId, member)
                        }
                    }
                    _members.value = sortMembers(scope?.byAccount?.values?.toList().orEmpty())
                }
                preloadedMembers = preloadedMembers.filter { it.teamId != teamId }
            }
            NIMLog.d(TAG, "acquire new team=$teamId")
            return true
        }
    }

    /**
     * Called when exiting the page and cleared when the reference count reaches zero.
     *
     * Only clear the copy that matches teamId to avoid "clearing the newly created cache of page B when page A exits".
     */
    fun release(teamId: String) {
        synchronized(lock) {
            val current = scope ?: return
            if (current.teamId != teamId) {
                NIMLog.d(TAG, "release ignore: cached=${current.teamId} release=$teamId")
                return
            }
            current.refCount--
            if (current.refCount > 0) {
                NIMLog.d(TAG, "release keep team=$teamId ref=${current.refCount}")
                return
            }
            scope = null
            _members.value = emptyList()
            _allLoaded.value = false
            _teamInfo.value = null
            NIMLog.d(TAG, "release clear team=$teamId")
        }
    }

    /** For testing only: current reference count */
    internal fun debugRefCount(): Int = synchronized(lock) { scope?.refCount ?: 0 }

    /** Forced clearing (for global events such as logging out, being kicked out, etc.). */
    fun clear() {
        synchronized(lock) {
            val teamId = scope?.teamId
            scope = null
            _members.value = emptyList()
            _allLoaded.value = false
            _teamInfo.value = null
            _teamLifecycle.value = null
            preloadedMembers = emptyList()
            _preloadedTeamInfo = null
            if (teamId != null) NIMLog.d(TAG, "clear team=$teamId")
        }
    }

    private fun ensureListener() {
        synchronized(lock) {
            if (listenerRegistered) return
            runCatching {
                teamService.addTeamListener(teamListener)
                listenerRegistered = true
            }.onFailure {
                // Allow pure cache single test and SDK to continue working during the initialization stage; after the login is completed, the next acquire will be retried.
                NIMLog.w(TAG, "register team listener skipped: ${it.message}")
            }
        }
    }

    /** The latest data synchronized by the current group; null is returned when there is no cache or the teamId does not match. */
    fun currentTeamInfo(teamId: String): TeamInfoSnapshot? = synchronized(lock) {
        scope?.takeIf { it.teamId == teamId }?.let {
            _teamInfo.value?.takeIf { snapshot -> snapshot.teamId == teamId }
        }
    }

    /**
     * Check the group information before entering the first screen of the group chat (only if there is no name/avatar in the current cache).
     *
     * The teamId returned by creating a group may be earlier than the local SDK database, `ConversationTitleResolver`
     * The synchronized local query will return the teamId; the first screen of the chat page must provide local + cloud information again.
     */
    suspend fun resolveTeamInfo(teamId: String): V2NIMTeam? {
        for (type in TEAM_TYPES) {
            val local = runCatching { teamService.getTeamInfo(teamId, type)?.data }.getOrNull()
            if (local != null) return local
        }
        for (type in TEAM_TYPES) {
            val cloud = fetchTeamInfoFromCloud(teamId, type)
            if (cloud != null) return cloud
        }
        return null
    }

    /**
     * Write the group information found in the cloud/title bar back to the current group cache.
     *
     * Only the currently acquired group is updated, no new scope is created; if it does not exist, it is silently ignored.
     * When the caller cannot get the complete V2NIMTeam, it can use this lightweight structure to synchronize name/avatar/memberCount.
     */
    fun applyCloudTeamInfo(
        teamId: String,
        title: String,
        avatar: String,
        memberCount: Int,
    ) {
        if (teamId.isBlank()) return
        synchronized(lock) {
            val current = scope?.takeIf { it.teamId == teamId }
            if (current == null) {
                // When the new group is successfully created, the chat page has not yet been acquired, so it will be temporarily saved for the next acquisition.
                val existing = _preloadedTeamInfo?.takeIf { it.teamId == teamId } ?: TeamInfoSnapshot(teamId = teamId)
                _preloadedTeamInfo = existing.copy(
                    name = title.ifBlank { existing.name },
                    avatar = avatar.ifBlank { existing.avatar },
                    memberCount = if (memberCount > 0) memberCount else existing.memberCount,
                )
                return
            }
            val existing = _teamInfo.value?.takeIf { it.teamId == teamId } ?: TeamInfoSnapshot(teamId = teamId)
            _teamInfo.value = existing.copy(
                name = title.ifBlank { existing.name },
                avatar = avatar.ifBlank { existing.avatar },
                memberCount = if (memberCount > 0) memberCount else existing.memberCount,
            )
        }
    }

    /**
     * Write the complete group data just successfully read by the business layer back to the shared cache.
     * Only the same group that has been acquired is updated, no cache scope is created.
     */
    fun applyTeamInfo(team: V2NIMTeam?) {
        updateTeamInfo(team)
    }

    private fun updateTeamInfo(team: V2NIMTeam?) {
        if (team == null || team.teamId.isNullOrBlank()) return
        synchronized(lock) {
            val current = scope ?: return
            if (current.teamId != team.teamId) return
            _teamInfo.value = TeamInfoSnapshot.from(team)
        }
    }

    private fun clearIfTeam(teamId: String?): Boolean {
        if (teamId.isNullOrBlank()) return false
        synchronized(lock) {
            if (scope?.teamId != teamId) return false
            scope = null
            _members.value = emptyList()
            _allLoaded.value = false
            _teamInfo.value = null
        }
        return true
    }

    private fun dispatchTeamLifecycle(teamId: String?, type: TeamCacheEvent.Type) {
        val id = teamId ?: currentTeamId() ?: return
        if (clearIfTeam(id)) {
            val event = TeamCacheEvent(id, type)
            _teamLifecycle.value = event
            _teamEvents.tryEmit(event)
        }
    }

    private enum class MemberChangeType {
        ADDED,
        REMOVED,
        UPDATED,
    }

    private fun applyMemberChanges(
        members: List<V2NIMTeamMember>,
        changeType: MemberChangeType,
    ) {
        if (members.isEmpty()) return
        synchronized(lock) {
            val current = scope ?: return
            val changed = members.filter { it.teamId == current.teamId && !it.accountId.isNullOrBlank() }
            if (changed.isEmpty()) return
            val accountIds = changed.mapNotNull { it.accountId }
            when (changeType) {
                MemberChangeType.REMOVED -> accountIds.forEach { current.byAccount.remove(it) }
                MemberChangeType.ADDED,
                MemberChangeType.UPDATED,
                -> changed.forEach { current.byAccount[it.accountId.orEmpty()] = it }
            }
            _members.value = sortMembers(current.byAccount.values.toList())
            _changes.tryEmit(
                when (changeType) {
                    MemberChangeType.ADDED ->
                        MemberCacheChange(current.teamId, addedAccountIds = accountIds)
                    MemberChangeType.REMOVED ->
                        MemberCacheChange(current.teamId, removedAccountIds = accountIds)
                    MemberChangeType.UPDATED ->
                        MemberCacheChange(current.teamId, updatedAccountIds = accountIds)
                },
            )
        }
    }

    /** Gets a single member from the cache; returns null if it is not cached or does not exist. */
    fun memberOf(teamId: String, accountId: String): V2NIMTeamMember? = synchronized(lock) {
        val current = scope?.takeIf { it.teamId == teamId } ?: return null
        current.byAccount[accountId]
    }

    /** Get all members (sorted) from cache. */
    fun allMembers(teamId: String): List<V2NIMTeamMember> = synchronized(lock) {
        val current = scope?.takeIf { it.teamId == teamId } ?: return emptyList()
        sortMembers(current.byAccount.values.toList())
    }

    /**
     * After the group is successfully created, the members are pre-written so that the chat page can get the member nicknames before the first acquisition.
     *
     * The chat page acquire will only open a new Scope and will not automatically write members; here it is allowed to acquire existing Scope
     * Merge directly and temporarily store in the preload table when there is no Scope.
     */
    private var preloadedMembers: List<V2NIMTeamMember> = emptyList()

    fun putMembers(teamId: String, members: List<V2NIMTeamMember>) {
        val incoming = members.filter { it.teamId == teamId && !it.accountId.isNullOrBlank() }
        if (incoming.isEmpty()) return
        synchronized(lock) {
            val current = scope?.takeIf { it.teamId == teamId }
            if (current == null) {
                // Single group semantics: Only retain the preloaded members of the group created this time to avoid the residue of historical group members.
                preloadedMembers = incoming
                return
            }
            incoming.forEach { current.byAccount[it.accountId.orEmpty()] = it }
            _members.value = sortMembers(current.byAccount.values.toList())
        }
    }

    /**
     * To retrieve members in batches, only the ones already in the cache will be returned.
     *
     * ## For whom to use
     *
     * The group chat page needs to parse the `senderId` of the message into a nickname: come here first to get it in batches,
     * Those not caught are returned to the source (see `SenderResolver`).In this way, the first [PAGE_SIZE] members of the group
     * Message **No need to initiate SDK query** at all.
     *
     * ##Why return Map instead of List
     *
     * The caller gets a batch of accountIds and needs to check them by id.
     * Directly give `Map<accountId, member>` to omit the caller's secondary index.
     *
     * ## Missing a hit does not mean "people are not in the group"
     *
     * The cache is paged and lazy loaded, and the missed members just haven't been loaded yet.
     * The caller must continue to return to the source, and cannot judge that the member has left the group based on this.
     */
    fun membersOf(teamId: String, accountIds: Collection<String>): Map<String, V2NIMTeamMember> {
        if (accountIds.isEmpty()) return emptyMap()
        synchronized(lock) {
            val current = scope?.takeIf { it.teamId == teamId } ?: return emptyMap()
            val result = HashMap<String, V2NIMTeamMember>(accountIds.size)
            accountIds.forEach { id ->
                current.byAccount[id]?.let { result[id] = it }
            }
            return result
        }
    }

    /**
     * Load members.
     *
     * ## Two entrances
     *
     * - [loadNextPage]: used for lazy loading.The first call is to pull page 1, and then press token to continue pulling;
     * - [loadAll]: for search (user decision 2026-12-09 "load all when clicking the search box").
     *   Loop until [allLoaded] is true.
     *
     * ## Boundary
     *
     * - Already loading: return directly to avoid repeated requests;
     * - All loaded: no return to source;
     * - The token does not advance (SDK exception): forced termination to prevent an infinite loop.Old projects also did this step.
     */
    suspend fun loadNextPage(teamId: String): Result<Int> {
        val type = resolveTeamType(teamId)
            ?: return Result.failure(IllegalStateException("cannot resolve teamType for $teamId"))
        return loadNextPage(teamId, type)
    }

    suspend fun loadNextPage(teamId: String, teamType: V2NIMTeamType): Result<Int> {
        val current = synchronized(lock) {
            val s = scope?.takeIf { it.teamId == teamId }
                ?: return Result.failure(IllegalStateException("no cache for $teamId"))
            if (s.teamId != teamId) return Result.failure(IllegalStateException("cache is ${s.teamId}"))
            if (s.allLoaded) return Result.success(0)
            if (s.loading) return Result.success(0)
            s.loading = true
            s
        }
        return try {
            fetchPage(teamId, teamType, current)
        } finally {
            synchronized(lock) { current.loading = false }
        }
    }

    /**
     * Pull all pages (search preconditions).
     *
     * User decision 2026-12-09: Fully load when clicking the search box, otherwise unloaded members will not be retrieved.
     * The search can produce results first during the loading process (Option B). This method is responsible for pulling out the remaining pages.
     */
    suspend fun loadAll(teamId: String): Result<Unit> {
        val type = resolveTeamType(teamId)
            ?: return Result.failure(IllegalStateException("cannot resolve teamType for $teamId"))
        return loadAll(teamId, type)
    }

    suspend fun loadAll(teamId: String, teamType: V2NIMTeamType): Result<Unit> {
        while (true) {
            val done = synchronized(lock) {
                scope?.takeIf { it.teamId == teamId }?.allLoaded == true
            }
            if (done) return Result.success(Unit)

            // The cache has been cleared or the group has been changed: clear failure, don’t let the outer layer idle
            val cacheMatches = synchronized(lock) {
                scope?.teamId == teamId
            }
            if (!cacheMatches) {
                return Result.failure(IllegalStateException("cache is not $teamId"))
            }

            val result = loadNextPage(teamId, teamType)
            if (result.isFailure) return Result.failure(result.exceptionOrNull()!!)
            // loadNextPage returns 0 and is not yet completed -> indicating that it is occupied by concurrent loading or the token does not advance.
            // If it is still 0 in the loop again, exit to avoid idling.
            if (result.getOrDefault(0) == 0 && !isAllLoaded(teamId)) {
                return Result.failure(IllegalStateException("stalled for $teamId"))
            }
        }
    }

    /**
     * Get the detected group type and do not initiate a query.
     *
     * Used for callers who are "already in the cache process and just want to know the type" (such as `SenderResolver` return to origin).
     * If it is not detected, null is returned, and the caller will know the truth himself.
     */
    fun cachedTeamType(teamId: String): V2NIMTeamType? = synchronized(lock) {
        scope?.takeIf { it.teamId == teamId }?.teamType
    }

    /**
     * Detection group type.
     *
     * SDK's `getTeamMemberList` must pass teamType, but the caller (route only carries teamId)
     * Often don't know.The detection is unified here to avoid having to write it again for each page.
     *
     * V2 SDK only has two types: NORMAL / SUPER (the discussion group of V1 has been removed),
     * Just try one after another; the found results will be recorded on the Scope, and subsequent paging will not require repeated requests.
     */
    suspend fun resolveTeamType(teamId: String): V2NIMTeamType? {
        synchronized(lock) {
            scope?.takeIf { it.teamId == teamId }?.teamType?.let { return it }
        }

        // ① Local: `getTeamInfo` reads the local library.
        //
        // ⚠️ It **only checks local**. When the group information is not synchronized, null will be returned for both types.
        // 2026-12-14 Real machine verification: @ The pop-up window candidate is always empty, and the log is
        // `cannot resolve teamType for 332103880306944`。
        // The chat page was also affected by this (the group nickname was never displayed), but no one noticed it.
        for (type in TEAM_TYPES) {
            val team = runCatching { teamService.getTeamInfo(teamId, type)?.data }.getOrNull()
            if (team != null) {
                cacheType(teamId, type, team)
                return type
            }
        }

        // ② Cloud security: If you don’t have it locally, just ask the server.
        //
        // Why it must be done: Empty group chat / When you first join the group, the local library may not have this group at all.
        // But the members list makes sense (the user is the one who wants to @ people).
        // Without this layer, "cannot be found locally → return null → do not pull members → the list will be empty".
        for (type in TEAM_TYPES) {
            val team = fetchTeamInfoFromCloud(teamId, type)
            if (team != null) {
                cacheType(teamId, type, team)
                return type
            }
        }
        return null
    }

    /**
     * Get group information from the cloud (`getTeamInfoFromCloud`).
     *
     * ## Why wrap a separate layer?
     *
     * The SDK only provides an asynchronous callback version, which is converted to `suspend` to facilitate sequential attempts in `resolveTeamType`.
     * In case of failure/timeout, null will be returned, and the caller will decide the next step (not thrown in exception scenarios).
     */
    private suspend fun fetchTeamInfoFromCloud(
        teamId: String,
        type: V2NIMTeamType,
    ): V2NIMTeam? = withTimeoutOrNull(TIMEOUT_MS) {
        suspendCancellableCoroutine<V2NIMTeam?> { cont ->
            runCatching {
                teamService.getTeamInfoFromCloud(
                    teamId,
                    type,
                    object : V2NIMSuccessCallback<V2NIMTeam> {
                        override fun onSuccess(result: V2NIMTeam?) {
                            if (cont.isActive) cont.resume(result, null)
                        }
                    },
                    object : V2NIMFailureCallback {
                        override fun onFailure(error: V2NIMError?) {
                            NIMLog.d(
                                TAG,
                                "getTeamInfoFromCloud($type) failed: ${error?.desc}",
                            )
                            if (cont.isActive) cont.resume(null, null)
                        }
                    },
                )
            }.onFailure {
                if (cont.isActive) cont.resume(null, null)
            }
        }
    }

    /** Record the detected type to the current Scope, and no repeated requests will be made for subsequent paging. */
    private fun cacheType(teamId: String, type: V2NIMTeamType, team: V2NIMTeam? = null) {
        synchronized(lock) {
            val current = scope?.takeIf { it.teamId == teamId } ?: return
            current.teamType = type
            if (team != null) _teamInfo.value = TeamInfoSnapshot.from(team)
        }
    }

    private fun isAllLoaded(teamId: String): Boolean = synchronized(lock) {
        scope?.takeIf { it.teamId == teamId }?.allLoaded == true
    }

    // resume(value, onCancellation) is marked deprecated in kotlinx 1.7.3,
    // However, single-parameter overloading requires the new coroutine context API (only available in 1.9+).Project Lock 1.7.3, only this overload can be used.
    @Suppress("DEPRECATION")
    private suspend fun fetchPage(
        teamId: String,
        teamType: V2NIMTeamType,
        current: Scope,
    ): Result<Int> {
        val option = V2NIMTeamMemberQueryOption().apply {
            roleQueryType = V2NIMTeamMemberRoleQueryType.V2NIM_TEAM_MEMBER_ROLE_QUERY_TYPE_ALL
            direction = V2NIMQueryDirection.V2NIM_QUERY_DIRECTION_ASC
            limit = PAGE_SIZE
            nextToken = current.nextToken
        }

        // Failure and success share a recovery path, but must be distinguishable:
        // If it fails and returns EmptyPage (isFinished=true), applyPage will set allLoaded to true.
        // After that, the user will no longer go back to the source when clicking search, and unloaded members will never be found (real bug, fixed).
        // So it is marked with failed here. If it fails, it will go to an independent return and not applyPage.
        var failed: Throwable? = null

        val page: V2NIMTeamMemberListResult? = withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine<V2NIMTeamMemberListResult> { cont ->
                teamService.getTeamMemberList(
                    teamId,
                    teamType,
                    option,
                    object : V2NIMSuccessCallback<V2NIMTeamMemberListResult> {
                        override fun onSuccess(result: V2NIMTeamMemberListResult?) {
                            if (cont.isActive) cont.resume(result ?: EmptyPage, null)
                        }
                    },
                    object : V2NIMFailureCallback {
                        override fun onFailure(error: V2NIMError?) {
                            NIMLog.w(
                                TAG,
                                "getTeamMemberList failed team=$teamId code=${error?.code} ${error?.desc}",
                            )
                            failed = IllegalStateException(
                                "getTeamMemberList failed: ${error?.code} ${error?.desc}",
                            )
                            if (cont.isActive) cont.resume(EmptyPage, null)
                        }
                    },
                )
            }
        }

        failed?.let { return Result.failure(it) }

        if (page == null) {
            NIMLog.w(TAG, "getTeamMemberList timeout team=$teamId")
            return Result.failure(IllegalStateException("getTeamMemberList timeout for $teamId"))
        }
        return applyPage(current, page)
    }

    private fun applyPage(current: Scope, page: V2NIMTeamMemberListResult): Result<Int> {
        val incoming = page.memberList.orEmpty()
            .filter { it.teamId == current.teamId && it.isInTeam }

        synchronized(lock) {
            // Verify again before writing: it may have exited during loading (release)
            // ⚠️ Use "instance equality" instead of "teamId equality":
            // If released and then acquired, a **new** Scope will be created. At this time, the old requested page data
            // New Scope should not be written (token/members may have changed).
            if (scope !== current) {
                return Result.failure(IllegalStateException("cache released during load"))
            }
            val addedAccountIds = mutableListOf<String>()
            incoming.forEach { member ->
                val accountId = member.accountId ?: return@forEach
                if (current.byAccount.put(accountId, member) == null) {
                    addedAccountIds += accountId
                }
            }

            val previousToken = current.nextToken
            current.nextToken = page.nextToken.orEmpty()
            val tokenStalled = !page.isFinished &&
                current.nextToken.isNotEmpty() &&
                current.nextToken == previousToken

            current.allLoaded = page.isFinished ||
                current.nextToken.isEmpty() ||
                tokenStalled

            _members.value = sortMembers(current.byAccount.values.toList())
            _allLoaded.value = current.allLoaded

            NIMLog.d(
                TAG,
                "page team=${current.teamId} added=${addedAccountIds.size} total=${current.byAccount.size} " +
                    "finished=${current.allLoaded} stalled=$tokenStalled",
            )
            if (addedAccountIds.isNotEmpty()) {
                _changes.tryEmit(
                    MemberCacheChange(current.teamId, addedAccountIds = addedAccountIds),
                )
            }
            return Result.success(addedAccountIds.size)
        }
    }

    /** Sort by [NIMTeamMemberComparator] (role → join time), no grouping, no indexing. */
    private fun sortMembers(list: List<V2NIMTeamMember>): List<V2NIMTeamMember> =
        list.sortedWith(NIMTeamMemberComparator)

    /** Cached data for a single group. */
    private class Scope(val teamId: String) {
        /** Reference counting: When multiple pages use it at the same time, they will not clear each other. */
        var refCount: Int = 1

        /** accountId -> member.Use LinkedHashMap to preserve the first write order for easy troubleshooting. */
        val byAccount: LinkedHashMap<String, V2NIMTeamMember> = LinkedHashMap()

        var nextToken: String = ""
        var allLoaded: Boolean = false

        /** Detected group type to avoid re-checking every paging */
        var teamType: V2NIMTeamType? = null

        /** Whether there are already requests in flight to avoid the same page being pulled twice concurrently. */
        var loading: Boolean = false

    }
}
