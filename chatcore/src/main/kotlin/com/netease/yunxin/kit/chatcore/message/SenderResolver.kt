/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.team.V2NIMTeamService
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.nimlib.sdk.v2.user.V2NIMUserService
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.chatcore.team.NIMTeamMemberCache
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeamMember
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.netease.nimlib.sdk.v2.utils.V2NIMConversationIdUtil

/**
 * Parse "account id" into "display name + avatar".
 *
 * ## Why do we need a separate layer?
 *
 * The message itself only contains `senderId` (a string of numbers), and what is displayed on the interface is human speech.
 * But **query rules cannot be explained clearly in one sentence**:
 *
 * 1. Give priority to "group nickname" in group chats (users can give themselves different names in the group)
 * 2. Use "user nickname" only if there is no group nickname.
 * 3. Return the account if there is none
 *
 * This priority comes from the old project `ChatUserCache.getUserInfo(account, type, teamId)`:
 * Friend information is given priority, followed by group member information.If each page is implemented independently, the same person
 * Called "Lao Wang" in the message list and "wang123" on the chat page, users will think they are two people.
 *
 * ## Performance Agreement
 *
 * **All cached locally, no waiting for the network**.`getUserList` / `getTeamMemberListByIds`
 * The synchronous reload will first read the SDK local database, and return directly if it hits a hit;
 * Empty data is returned if there is no hit, and no network request is initiated here.
 *
 * The reason is that the message list needs to be scrolled and rendered. If each message triggers a network query,
 * A quick swipe will punch out dozens of requests.If it is not found, the account number will be displayed first.
 * It will be natural to re-enter the page after the data cache is updated.
 *
 * ## Thread
 *
 * These synchronization APIs read native SQLite and must be called on a background thread.
 * The caller is responsible (`ChatViewModel` is called in `viewModelScope + Dispatchers.IO`).
 */
object SenderResolver {

    private const val TAG = "SenderResolver"

    /** Timeout for cloud name replenishment.If it exceeds the limit, use the id to display it first, without blocking the list. */
    private const val CLOUD_TIMEOUT_MS = 5_000L
    private const val LIB_TAG = "chatcore"

    private val userService: V2NIMUserService
        get() = NIMClient.getService(V2NIMUserService::class.java)

    private val teamService: V2NIMTeamService
        get() = NIMClient.getService(V2NIMTeamService::class.java)

    /**
     * Parse senders in batches.
     *
     * @param accountIds The account that needs to be parsed (automatic deduplication, empty string will be ignored)
     * @param teamId group id; if you pass an empty string in a single chat, the group nickname query will be skipped.
     * @return account → display information.**Accounts not found will not appear in the return value**,
     *   The caller uses [SenderInfo.fallback] to hide the truth
     */
    fun resolve(accountIds: Collection<String>, teamId: String): Map<String, MessageMapper.SenderInfo> {
        val ids = accountIds.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return emptyMap()

        val result = HashMap<String, MessageMapper.SenderInfo>(ids.size)

        // 1) User nickname and avatar: batch query at one time to avoid N calls
        val users = runCatching { userService.getUserList(ids)?.data.orEmpty() }
            .onFailure { NIMLog.w(TAG, "getUserList failed: ${it.message}") }
            .getOrDefault(emptyList())
        val userMap = users.associateBy { it.accountId }

        // 2) Group nickname: **Read the group member cache first**, and only return the missing account to the source
        //
        // User 2026-12-09 decision: "The group member list and group chat share the same cache."
        // The group will be acquired when the group chat page is entered. The cached page 1 (150 people) usually covers
        // All speakers on the screen, so in most cases no SDK queries are needed here.
        //
        // A miss does not mean "not in the group" - the cache is paged and loaded lazily.
        // Therefore, the remaining accounts must be returned to the source, and the behavior will be exactly the same as before accessing the cache.
        val teamMemberMap = if (teamId.isNotBlank()) {
            val cached = NIMTeamMemberCache.membersOf(teamId, ids)
            val missing = ids.filter { it !in cached }
            // Talents not covered by the cache are returned to the source; missing is empty when all hits are made, **skip the entire SDK query**
            val fromSdk = if (missing.isEmpty()) {
                emptyMap()
            } else {
                queryTeamMembers(teamId, missing)
            }
            // The cached data is merged with the return-to-origin results, and the group nickname and group avatar are provided later.
            buildMap {
                putAll(cached)
                putAll(fromSdk)
            }
        } else {
            emptyMap()
        }

        ids.forEach { accountId ->
            val user = userMap[accountId]
            val member = teamMemberMap[accountId]
            // Priority: group nickname > user nickname > account; avatars are given priority to group member avatars, followed by user avatars.
            val displayName = member?.teamNick?.takeIf { it.isNotBlank() }
                ?: user?.name?.takeIf { it.isNotBlank() }
                ?: accountId
            result[accountId] = MessageMapper.SenderInfo(
                accountId = accountId,
                displayName = displayName,
                avatar = user?.avatar.orEmpty(),
            )
        }
        return result
    }

    /**
     * For accounts that are not cached, go back to the source and check the group nickname.
     *
     * ⚠️ teamType **cannot be programmed to NORMAL**: Super large groups (SUPER) will not be found.
     * This reuses the cache's detection capability (it has already been checked once and recorded on the Scope).
     */
    private fun queryTeamMembers(
        teamId: String,
        accountIds: List<String>,
    ): Map<String, V2NIMTeamMember> {
        val types = listOfNotNull(
            NIMTeamMemberCache.cachedTeamType(teamId),
            V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL,
            V2NIMTeamType.V2NIM_TEAM_TYPE_SUPER,
        ).distinct()
        for (type in types) {
            val result = runCatching {
                teamService.getTeamMemberListByIds(teamId, type, accountIds)
                    ?.data.orEmpty()
                    .filter { !it.accountId.isNullOrBlank() }
                    .associateBy { it.accountId.orEmpty() }
            }.onFailure {
                NIMLog.w(TAG, "getTeamMemberListByIds type=$type failed: ${it.message}")
            }.getOrNull()
            if (!result.isNullOrEmpty()) return result
        }
        return emptyMap()
    }

    /**
     * Merge cache-hit group nicknames and origin-return results.
     *
     * Rules:
     * 1. The return-to-origin result is given priority (it has just been checked and will be updated more timely);
     * 2. The members in the cache must also be retained, otherwise people who "cache hits but the SDK does not return" will lose their names;
     * 3. Only the accounts within the [accountIds] range are output, and irrelevant members are not returned.
     *
     * The independent function is used for **single testing** - it cannot be tested by directly adjusting the SDK in `resolve`.
     */
    internal fun mergeTeamNicks(
        cached: Map<String, V2NIMTeamMember>,
        fromSdk: Map<String, String>,
        accountIds: Collection<String>,
    ): Map<String, String> {
        val result = HashMap<String, String>(accountIds.size)
        accountIds.forEach { id ->
            val sdkNick = fromSdk[id]?.takeIf { it.isNotBlank() }
            if (sdkNick != null) {
                result[id] = sdkNick
            } else {
                val cachedNick = cached[id]?.teamNick?.takeIf { it.isNotBlank() }
                if (cachedNick != null) result[id] = cachedNick
            }
        }
        return result
    }

    /**
     * Asynchronous version analysis: **Local cache takes priority, and if it misses, it will be pulled from the cloud**.
     *
     * The difference between ## and [resolve]
     *
     * [resolve] Read-only local (group member table synchronization interface + SDK local user library),
     * Accounts that do not have either of these will return the accountId - it will appear as "display id" in the group notification.
     *
     * This method does one extra thing: call the account that has not yet received its name**
     * `getUserListFromCloud` (network request), return after getting it.
     *
     * ## Align old projects
     *
     * The old project `TeamMemberCache.getNickname` is written as:
     * ```kotlin
     * if (member == null) {
     *     requestTeamMembers(teamId, listOf(accountId)) // Asynchronously pull members
     *     requestUserInfoIfNeeded(teamId, accountId) // Asynchronously pull information
     *     return getCachedUserInfo(teamId, accountId)?.name // Return what you can get first
     * }
     * ```
     * That is, "first display what can be obtained (maybe id), and then refresh it by the listener callback after asynchronous checking."
     * The new project does not have that set of global listeners, so it is changed to **The caller gets the result and refreshes it himself**
     * (See `ChatViewModel.withNotificationNames`), consistent semantics and fewer dependencies.
     *
     * ## Thread
     *
     * `getUserListFromCloud` is an asynchronous callback and does not block internally;
     * But `resolve` itself reads SQLite, and the caller still needs to be on the IO thread.
     *
     * @return account → display name.**There may still be missing items** (the person cannot be found in the cloud), the caller uses the id to find out
     */
    suspend fun resolveAsync(
        accountIds: Collection<String>,
        teamId: String,
    ): Map<String, String> {
        // ① Go local first (to read SQLite, you must switch to IO - see instructions below)
        //
        // ⚠️ `resolve` internally reads the SDK local database, even if the current caller happens to be in the IO thread,
        // Nor can it be relied upon: the `suspend` function is not guaranteed to thread execution.
        // Explicit `withContext(Dispatchers.IO)` is self-consistent.
        val local = withContext(Dispatchers.IO) { resolve(accountIds, teamId) }
        val result = HashMap<String, String>(local.size)
        local.forEach { (id, info) ->
            val name = info.displayName
            // If resolve cannot be found, the id will be used to fill in the displayName, which needs to be identified here.
            if (name.isNotBlank() && name != id) result[id] = name
        }

        // ② If you still need a name, go to the cloud and pull it up once.
        val missing = accountIds.filter { it.isNotBlank() && it !in result }
        if (missing.isEmpty()) return result

        val fromCloud = runCatching { fetchUsersFromCloud(missing) }
            .onFailure { NIMLog.w(TAG, "getUserListFromCloud failed: ${it.message}") }
            .getOrDefault(emptyMap())
        result.putAll(fromCloud)
        return result
    }

    /**
     * Pull user data in batches from the cloud.
     *
     * Use `suspendCancellableCoroutine` to wrap the callback into a suspend function,
     * An empty map will be returned in case of timeout/failure - the entire list should not be stuck if the name cannot be obtained.
     */
    private suspend fun fetchUsersFromCloud(accountIds: List<String>): Map<String, String> {
        if (accountIds.isEmpty()) return emptyMap()
        return withTimeoutOrNull(CLOUD_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                userService.getUserListFromCloud(
                    accountIds,
                    { users ->
                        val m = users.orEmpty()
                            .mapNotNull { u ->
                                val id = u.accountId
                                val name = u.name
                                if (id.isNullOrBlank() || name.isNullOrBlank()) null else id to name
                            }
                            .toMap()
                        if (cont.isActive) cont.resume(m)
                    },
                    { error ->
                        NIMLog.w(TAG, "getUserListFromCloud error: ${error?.desc}")
                        if (cont.isActive) cont.resume(emptyMap())
                    },
                )
            }
        } ?: emptyMap()
    }

    /**
     * Get group id from session id.
     *
     * ## ⚠️ Cannot use `split("|").first()` (2026-12-14 real machine correction)
     *
     * The conversationId of V2 is **`selfAccountId|type|targetId`**,
     * **The first paragraph is your account number, not the group ID**.
     *
     * Real machine evidence:
     * ```
     * conversationId = 332103880306944|2|63120069516
     * split("|").first() = 332103880306944 ← Your own account!
     * Real teamId = 63120069516 ← Third paragraph
     * ```
     *
     * Consequences of getting it wrong: Use your own account as teamId to check group members.
     * SDK returns `108404 team not exist` → The group nickname, group members, and @ candidates are all empty**.
     * Due to the failure being swallowed by `runCatching`, the performance is just "function has no data", which is extremely difficult to locate.
     *
     * Correct approach: Use `V2NIMConversationIdUtil.conversationTargetId` of SDK,
     * It cuts into 3 segments according to `|` and returns to the third segment after verification, which is more reliable than splitting by itself.
     *
     * An empty string is returned for single chat or when the format does not match, and [resolve] will skip the group nickname query.
     */
    fun teamIdOf(conversationId: String, conversationType: ConversationType): String {
        if (conversationType != ConversationType.TEAM) return ""
        return runCatching {
            V2NIMConversationIdUtil.conversationTargetId(conversationId)
        }.getOrNull().orEmpty()
    }

    /**
     * Parse the display name of a single account.
     *
     * A single wrapper for the batch interface [resolve].Used in scenarios where "only one name is needed"
     * (Currently a quote block: each quote message should show who the quoter is).
     *
     * The reason why we use the batch interface instead of writing another set of queries is to prioritize the group nickname.
     * **Only one implementation** - sooner or later the two sets of rules will not agree.
     *
     * @param accountId account
     * @param teamId group id; single chat empty string
     * @return display name.If it cannot be found, return the account itself (do not return an empty string, an empty name is worse than an account)
     */
    fun displayNameOf(accountId: String, teamId: String): String {
        if (accountId.isBlank()) return ""
        return resolve(listOf(accountId), teamId)[accountId]?.displayName
            ?.takeIf { it.isNotBlank() }
            ?: accountId
    }
}
