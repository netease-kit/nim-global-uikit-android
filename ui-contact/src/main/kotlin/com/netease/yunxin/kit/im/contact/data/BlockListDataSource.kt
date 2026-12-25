/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.data

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.friend.V2NIMFriend
import com.netease.nimlib.sdk.v2.friend.V2NIMFriendService
import com.netease.nimlib.sdk.v2.user.V2NIMUser
import com.netease.nimlib.sdk.v2.user.V2NIMUserService
import com.netease.yunxin.kit.im.contact.model.BlockItem
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback

/**
 * Block list data source.
 *
 * ## An SDK pitfall
 *
 * `getBlockList()` returns only an **accountId string list**, without nicknames or avatars.
 * To display avatars and names, call `getUserList(ids)` to fetch the profiles.
 *
 * This differs from `getFriendList`, which returns complete objects directly, so two steps are required here.
 */
class BlockListDataSource {

    private val userService: V2NIMUserService
        get() = NIMClient.getService(V2NIMUserService::class.java)

    private val friendService: V2NIMFriendService
        get() = NIMClient.getService(V2NIMFriendService::class.java)

    /**
     * Loads the block list.
     *
     * @return list items with avatars and nicknames filled in
     */
    suspend fun loadBlocked(): Result<List<BlockItem>> {
        val fetch: FetchResult<List<String>> = suspendCancellableCoroutine { cont ->
            userService.getBlockList(
                V2NIMSuccessCallback { list -> cont.resume(FetchResult.Success(list.orEmpty())) },
                V2NIMFailureCallback { error: V2NIMError? ->
                    cont.resume(FetchResult.Failure(error?.code ?: -1, error?.desc))
                },
            )
        }

        val blockedIds = when (fetch) {
            is FetchResult.Success -> fetch.value
            is FetchResult.Failure -> return Result.failure(
                ContactException(fetch.code, fetch.desc),
            )
        }
        if (blockedIds.isEmpty()) return Result.success(emptyList())

        // Fetch profiles: blocked users are not necessarily friends, so aliases must be queried separately
        val users = loadUsers(blockedIds)
        val aliasById = loadAliases(blockedIds)

        return Result.success(
            blockedIds.map { id ->
                val user = users[id]
                BlockItem(
                    accountId = id,
                    // Use the same priority as the contact list: alias > nickname > account
                    displayName = aliasById[id]?.takeIf { it.isNotBlank() }
                        ?: user?.name?.takeIf { it.isNotBlank() }
                        ?: id,
                    avatarUrl = user?.avatar.orEmpty(),
                )
            },
        )
    }

    /**
     * Removes a user from the block list.
     *
     * @return a success/failure Result; on failure, the caller shows an error and keeps the list item
     */
    suspend fun block(accountId: String): Result<Unit> {
        val fetch: FetchResult<Unit> = suspendCancellableCoroutine { cont ->
            userService.addUserToBlockList(
                accountId,
                V2NIMSuccessCallback { cont.resume(FetchResult.Success(Unit)) },
                V2NIMFailureCallback { error: V2NIMError? ->
                    cont.resume(FetchResult.Failure(error?.code ?: -1, error?.desc))
                },
            )
        }
        return when (fetch) {
            is FetchResult.Success -> Result.success(Unit)
            is FetchResult.Failure -> Result.failure(ContactException(fetch.code, fetch.desc))
        }
    }

    suspend fun unblock(accountId: String): Result<Unit> {
        val fetch: FetchResult<Unit> = suspendCancellableCoroutine { cont ->
            userService.removeUserFromBlockList(
                accountId,
                V2NIMSuccessCallback { cont.resume(FetchResult.Success(Unit)) },
                V2NIMFailureCallback { error: V2NIMError? ->
                    cont.resume(FetchResult.Failure(error?.code ?: -1, error?.desc))
                },
            )
        }
        return when (fetch) {
            is FetchResult.Success -> Result.success(Unit)
            is FetchResult.Failure -> Result.failure(ContactException(fetch.code, fetch.desc))
        }
    }

    /** Fetches user profiles by id in batches and returns an id → user mapping */
    private suspend fun loadUsers(ids: List<String>): Map<String, V2NIMUser> {
        // Specify the type explicitly; otherwise resume(emptyList()) cannot infer the element type
        val list: List<V2NIMUser> = suspendCancellableCoroutine { cont ->
            userService.getUserList(
                ids,
                V2NIMSuccessCallback { users -> cont.resume(users.orEmpty()) },
                // A profile fetch failure should not fail the entire page: display at least the account
                V2NIMFailureCallback { cont.resume(emptyList<V2NIMUser>()) },
            )
        }
        return list.associateBy { it.accountId }
    }

    /** Queries aliases by id (blocked users may also be friends) */
    private suspend fun loadAliases(ids: List<String>): Map<String, String> {
        val wanted = ids.toSet()
        // Specify the type explicitly; otherwise `emptyList()` cannot infer the element type in resume
        val friends: List<V2NIMFriend> = suspendCancellableCoroutine { cont ->
            friendService.getFriendList(
                V2NIMSuccessCallback { list -> cont.resume(list.orEmpty()) },
                V2NIMFailureCallback { cont.resume(emptyList<V2NIMFriend>()) },
            )
        }
        return friends
            .filter { it.accountId in wanted }
            .associate { it.accountId to it.alias.orEmpty() }
    }
}

/**
 * Callback result wrapper.
 *
 * Why not call `resume(Result.success(...))` directly inside `suspendCancellableCoroutine`:
 * `suspendCancellableCoroutine` requires an explicit generic argument,
 * while `Result<T>` is a value class + inline, so type inference fails after inlining
 * (with `Not enough information to infer type variable T`).
 * Using a regular sealed class avoids the issue.
 */
internal sealed interface FetchResult<out T> {
    data class Success<T>(val value: T) : FetchResult<T>

    data class Failure(val code: Int, val desc: String?) : FetchResult<Nothing>
}
