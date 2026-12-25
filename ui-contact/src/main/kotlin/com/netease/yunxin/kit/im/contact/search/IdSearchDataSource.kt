/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.search

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.friend.V2NIMFriendService
import com.netease.nimlib.sdk.v2.friend.enums.V2NIMFriendAddMode
import com.netease.nimlib.sdk.v2.friend.param.V2NIMFriendAddParams
import com.netease.nimlib.sdk.v2.team.V2NIMTeamService
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeam
import com.netease.nimlib.sdk.v2.user.V2NIMUserService
import com.netease.nimlib.sdk.v2.user.V2NIMUser
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.chatcore.sdk.NIMUserService
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Accurately query groups/users by id.
 *
 * ## Why use synchronous interface?
 *
 * **Synchronous reload** of `getTeamInfo(teamId, teamType)` and `getUserInfo(accountId)`
 * The SDK local library will be read first: if it exists locally, it will be returned, if not, it will return empty - **No network request** will be made.
 *
 * But the user is searching for a group that he is not in or a person who is not a friend.
 * There must not be one locally. So here we must use a method that can pull the network:
 *
 * - Group: **Asynchronous Reload** of `getTeamInfo` (can use the server)
 * - User: `getUserListFromCloud` (explicitly pulled from the cloud)
 *
 * ⚠️ These are two **easy mistakes**: using the wrong overload will result in "never found".
 *
 * ## Group type
 *
 * The SDK requires `V2NIMTeamType`, but the user only knows the group number.
 * V2 only has NORMAL / SUPER, press "Advanced group first, then super large group" to try in order
 * (Same policy as `NIMTeamMemberCache.resolveTeamType`).
 */
open class IdSearchDataSource {

    private val teamService: V2NIMTeamService
        get() = NIMClient.getService(V2NIMTeamService::class.java)

    private val userService: V2NIMUserService
        get() = NIMClient.getService(V2NIMUserService::class.java)

    private val friendService: V2NIMFriendService
        get() = NIMClient.getService(V2NIMFriendService::class.java)

    private suspend fun isExistingFriend(accountId: String): Boolean {
        val friends = suspendCancellableCoroutine<List<com.netease.nimlib.sdk.v2.friend.V2NIMFriend>> { cont ->
            friendService.getFriendList(
                V2NIMSuccessCallback { list -> cont.resume(list.orEmpty()) },
                V2NIMFailureCallback { cont.resume(emptyList()) },
            )
        }
        return friends.any { it.accountId == accountId }
    }

    /**
     * Check the group by group id.
     *
     * @return Returns null if not found (the caller will display the empty state accordingly)
     */
    open suspend fun findGroup(teamId: String): IdSearchOutcome {
        if (teamId.isBlank()) return IdSearchOutcome.NotFound
        var lastFailed = false
        for (type in TEAM_TYPES) {
            when (val outcome = fetchTeam(teamId.trim(), type)) {
                is IdSearchOutcome.Hit -> {
                    NIMLog.d(TAG, "findGroup hit team=$teamId type=$type")
                    return outcome
                }
                // If the type is wrong, an error will be reported. Try another one and try again; record "failed"
                is IdSearchOutcome.Failed -> lastFailed = true
                IdSearchOutcome.NotFound -> Unit
            }
        }
        NIMLog.d(TAG, "findGroup miss team=$teamId failed=$lastFailed")
        // Query for both types fails → report failure; as long as any type explicitly returns "does not exist" → report does not exist
        return if (lastFailed) IdSearchOutcome.Failed(null) else IdSearchOutcome.NotFound
    }

    /**
     * Search users by account.
     *
     * Use `getUserListFromCloud` (**pull from cloud**),
     * Because the target users are usually not their friends and there is no information in the local library.
     */
    open suspend fun findUser(accountId: String): IdSearchOutcome {
        if (accountId.isBlank()) return IdSearchOutcome.NotFound
        return when (val outcome = fetchUserFromCloud(accountId.trim())) {
            is IdSearchOutcome.Hit -> {
                NIMLog.d(TAG, "findUser hit account=$accountId")
                outcome
            }
            else -> {
                NIMLog.d(TAG, "findUser miss account=$accountId")
                outcome
            }
        }
    }

    /**
     * The "Add Friend" button on the right side of the search results line: Send a friend request directly.
     *
     * Same as UserCardViewModel.addFriend: use APPLY mode (the other party needs to authenticate), leave the postscript blank.
     * The caller is responsible for Toast success/failure prompts.
     */
    open suspend fun addFriend(accountId: String): Boolean {
        if (accountId.isBlank()) return false
        val params = V2NIMFriendAddParams.V2NIMFriendAddParamsBuilder
            .builder(V2NIMFriendAddMode.V2NIM_FRIEND_MODE_TYPE_APPLY)
            .withPostscript("")
            .build()
        val result = awaitSdk<Void?> { onSuccess, onFailure ->
            friendService.addFriend(
                accountId,
                params,
                V2NIMSuccessCallback { onSuccess(null) },
                V2NIMFailureCallback { error -> onFailure(error) },
            )
        }
        val ok = result.isSuccess
        NIMLog.d(TAG, "addFriend account=$accountId ok=$ok")
        return ok
    }

    /**
     * Check the group.
     *
     * ## ⚠️ Must use `getTeamInfoFromCloud`, cannot use `getTeamInfo`
     *
     * After verifying the sources jar, we found that the semantics of the three are different (`V2NIMTeamService`):
     *
     * | Method | Data Source |
     * | --- | --- |
     * | `getTeamInfo(teamId, type)` synchronized version | **Local database** (the document states "there is a database query operation") |
     * | `getTeamInfo(teamId, type, ...)` callback version | The document only says "get group information" and does not specify whether to use the network |
     * | `getTeamInfoFromCloud(...)` | **The document clearly states "Get group information from the cloud"** |
     *
     * The goal of searching for groups is "groups I haven't joined yet" - the local library must not have them.
     * It can only be found through the interface that clearly uses the cloud. The first version using the callback version is a bet that it will request the server internally.
     * This is an unfounded assumption.
     */
    private suspend fun fetchTeam(teamId: String, type: V2NIMTeamType): IdSearchOutcome {
        val result = awaitSdk<V2NIMTeam?> { onSuccess: (V2NIMTeam?) -> Unit, onFailure ->
            teamService.getTeamInfoFromCloud(
                teamId,
                type,
                V2NIMSuccessCallback { team -> onSuccess(team) },
                V2NIMFailureCallback { error -> onFailure(error) },
            )
        }
        return result.fold(
            onSuccess = { team ->
                if (team == null) {
                    IdSearchOutcome.NotFound
                } else {
                    val teamId = team.teamId.orEmpty()
                    IdSearchOutcome.Hit(
                        IdSearchResult(
                            id = teamId,
                            displayName = team.name.orEmpty().ifBlank { teamId },
                            avatarUrl = team.avatar.orEmpty(),
                            joined = isJoinedTeam(teamId),
                        ),
                    )
                }
            },
            onFailure = { error ->
                // Timeout / network error / server error → query failed, not "does not exist"
                IdSearchOutcome.Failed(error.message)
            },
        )
    }

    /**
     * Whether the current account is already in the group (used in search results to determine whether to display a Request or enter the group chat directly).
     *
     * ⚠️ Cannot use `getTeamMemberListByIds(teamId, type, [self])`:
     * After leaving the group and being removed from the group chat, the local member cache may still have itself (`onTeamMemberLeft` has a delay in cleaning).
     * As a result, the search results are still processed as "already in the group" and the Request button is not displayed (user feedback on 2026-12-23).
     *
     * Use `getJoinedTeamList(types)` instead (list of groups I joined, authoritative source): the group will be removed from the list after leaving the group.
     * When the query fails, press "Not in the group" to handle it (it would be better to give an additional application button so that no one can enter the group).
     */
    private suspend fun isJoinedTeam(teamId: String): Boolean {
        if (teamId.isBlank()) return false
        val result = awaitSdk<List<V2NIMTeam>> { onSuccess, onFailure ->
            teamService.getJoinedTeamList(
                TEAM_TYPES,
                V2NIMSuccessCallback { list -> onSuccess(list.orEmpty()) },
                V2NIMFailureCallback { error -> onFailure(error) },
            )
        }
        return result.getOrNull()?.any { it.teamId == teamId } == true
    }

    /**
     * Check user information from the cloud (without reading the local library).
     *
     * `getUserListFromCloud` documentation: **Only returns users whose ID exists, and does not return incorrect IDs**
     * ——So "returning an empty list" is equivalent to "this account does not exist",
     * Be separated from "query failed".
     */
    private suspend fun fetchUserFromCloud(accountId: String): IdSearchOutcome {
        val result = awaitSdk<List<V2NIMUser>> { onSuccess: (List<V2NIMUser>) -> Unit, onFailure ->
            userService.getUserListFromCloud(
                listOf(accountId),
                V2NIMSuccessCallback { list -> onSuccess(list.orEmpty()) },
                V2NIMFailureCallback { error -> onFailure(error) },
            )
        }
        return result.fold(
            onSuccess = { list ->
                val user = list.firstOrNull()
                if (user == null) {
                    IdSearchOutcome.NotFound
                } else {
                    val accountId = user.accountId.orEmpty()
                    val isSelf = accountId == NIMUserService.currentAccountId()
                    val isFriend = isExistingFriend(accountId)
                    IdSearchOutcome.Hit(
                        IdSearchResult(
                            id = accountId,
                            displayName = user.name.orEmpty().ifBlank { accountId },
                            avatarUrl = user.avatar.orEmpty(),
                            canAddFriend = !isSelf && !isFriend,
                            mobile = user.mobile.orEmpty(),
                        ),
                    )
                }
            },
            onFailure = { error ->
                // Network error/timeout/server error → query failed
                IdSearchOutcome.Failed(error.message)
            },
        )
    }

    /**
     * SDK callback → coroutine, **with timeout**.
     *
     * ## Why timeout is necessary
     *
     * `suspendCancellableCoroutine` will **permanently hang** as long as one callback branch is not triggered.
     * The search page will always stop at Searching, and the user thinks it is stuck.
     *
     * The timeout is classified as **failure** (`IdSearchOutcome.Failed`), not "not found"——
     * Saying "No relevant results found" when disconnecting will mislead users to check the spelling of their account.
     */
    private suspend fun <T> awaitSdk(
        block: ((T) -> Unit, (V2NIMError?) -> Unit) -> Unit,
    ): Result<T> = withTimeoutOrNull(TIMEOUT_MS) {
        suspendCancellableCoroutine { cont ->
            block(
                // Explicitly pass onCancellation: The resume overload of kotlinx 1.7.3 requires this parameter
                { value -> if (cont.isActive) cont.resume(Result.success(value), null) },
                { error ->
                    if (cont.isActive) {
                        cont.resume(
                            Result.failure(IdSearchException(error?.code ?: -1, error?.desc)),
                            null,
                        )
                    }
                },
            )
        }
    } ?: Result.failure(IdSearchException(-1, "timeout"))

    private companion object {
        const val TAG = "IdSearchDS"

        /** Query timeout. The search is a single request triggered by the user, and 5 seconds is enough. */
        const val TIMEOUT_MS = 5_000L

        /** Candidates for group types: advanced groups first, then super groups (V2 has no discussion group). */
        val TEAM_TYPES = listOf(
            V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL,
            V2NIMTeamType.V2NIM_TEAM_TYPE_SUPER,
        )
    }
}

/** Query failed.
 *
 * @param code SDK error code; -1 indicates timeout or unknown
 */
class IdSearchException(val code: Int, message: String?) : Exception(message)
