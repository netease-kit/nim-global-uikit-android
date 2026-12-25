/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.data

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.user.V2NIMUser
import com.netease.nimlib.sdk.v2.user.V2NIMUserService
import com.netease.yunxin.kit.im.contact.model.FriendProfile
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.friend.V2NIMFriend
import com.netease.nimlib.sdk.v2.friend.V2NIMFriendService

/**
 * Friend profile data source.
 *
 * ## “Refresh from the cloud on entry”
 *
 * The v4 checklist explicitly requires “friend profile page → refresh profile from the cloud on entry”:
 * after a user changes their nickname or avatar, the local cache may still be stale.
 *
 * Therefore, **render the local cache first** (fast and without a blank state), then issue a cloud request
 * and replace the data when it returns. Do not wait for the cloud response, which would leave the page blank for hundreds of milliseconds.
 */
class FriendProfileDataSource {

    private val friendService: V2NIMFriendService
        get() = NIMClient.getService(V2NIMFriendService::class.java)

    private val userService: V2NIMUserService
        get() = NIMClient.getService(V2NIMUserService::class.java)

    /**
     * Loads a friend profile.
     *
     * Two steps in parallel:
     * 1. `getFriendList` gets the alias and friend status.
     * 2. `getUserList` gets the nickname, avatar, signature, and other local-cache data.
     *
     * @return the profile; null if the account does not exist or both requests fail
     */
    suspend fun loadProfile(accountId: String): Result<FriendProfile> {
        // Load the local cache first so there is always something to display.
        val localUser = runCatching { userService.getUserInfo(accountId).data }.getOrNull()

        // Check whether this account is in my friend list (determines “Send message” vs. “Add friend”).
        val friend = loadFriend(accountId)

        // Block status is independent of friendship, so query it separately; a friend may also be blocked.
        val blocked = isBlocked(accountId)

        return if (localUser == null && friend == null) {
            Result.failure(ContactException(-1, "profile not found: $accountId"))
        } else {
            Result.success(
                FriendProfile(
                    accountId = accountId,
                    alias = friend?.alias.orEmpty(),
                    nickname = localUser?.name.orEmpty(),
                    avatarUrl = localUser?.avatar.orEmpty(),
                    sign = localUser?.sign.orEmpty(),
                    mobile = localUser?.mobile.orEmpty(),
                    email = localUser?.email.orEmpty(),
                    birthday = localUser?.birthday.orEmpty(),
                    isFriend = friend != null,
                    isBlocked = blocked,
                ),
            )
        }
    }

    /**
     * Refreshes the profile from the cloud.
     *
     * Use `getUserListFromCloud` instead of `getUserList`: the latter prioritizes the local cache
     * and may miss a recently changed nickname. This costs one network request per page entry,
     * which is acceptable for a profile page that is not called frequently like a list.
     *
     * @return the refreshed profile; null on failure so the caller can retain the old data
     */
    suspend fun refreshFromCloud(accountId: String): Result<FriendProfile> {
        val users = suspendCancellableCoroutine { cont ->
            userService.getUserListFromCloud(
                listOf(accountId),
                V2NIMSuccessCallback { list -> cont.resume(list.orEmpty()) },
                V2NIMFailureCallback { error: V2NIMError? ->
                    cont.resume(emptyList<V2NIMUser>())
                },
            )
        }

        val user = users.firstOrNull() ?: return Result.failure(
            ContactException(-2, "cloud refresh returned nothing"),
        )

        // Do not use cloud profile data for the alias or friendship status; those are friendship data, not user profile data.
        val friend = loadFriend(accountId)
        val blocked = isBlocked(accountId)

        return Result.success(
            FriendProfile(
                accountId = accountId,
                alias = friend?.alias.orEmpty(),
                nickname = user.name.orEmpty(),
                avatarUrl = user.avatar.orEmpty(),
                sign = user.sign.orEmpty(),
                mobile = user.mobile.orEmpty(),
                email = user.email.orEmpty(),
                birthday = user.birthday.orEmpty(),
                isFriend = friend != null,
                isBlocked = blocked,
            ),
        )
    }

    /**
     * Checks whether this account has been blocked by me.
     *
     * Use `checkBlock` instead of `getBlockList().contains(id)`:
     * it checks one account and returns a Map, avoiding a full fetch when the block list is large.
     *
     * @return false when the query fails (**treat as not blocked**).
     *   The user should see an actionable “Block” option rather than a misleading
     *   “Blocked” state that cannot be changed.
     */
    suspend fun isBlocked(accountId: String): Boolean {
        val fetch: FetchResult<Map<String, Boolean>> = suspendCancellableCoroutine { cont ->
            userService.checkBlock(
                listOf(accountId),
                V2NIMSuccessCallback { map -> cont.resume(FetchResult.Success(map.orEmpty())) },
                V2NIMFailureCallback { error: V2NIMError? ->
                    cont.resume(FetchResult.Failure(error?.code ?: -1, error?.desc))
                },
            )
        }
        return when (fetch) {
            is FetchResult.Success -> fetch.value[accountId] == true
            is FetchResult.Failure -> false
        }
    }

    /**
     * Blocks an account.
     *
     * ⚠️ Blocking **does not** remove the friendship: the account remains in the friend list but cannot send me messages.
     * This is why the profile page can show both the “Block” row and the “Send message” pill.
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
        return fetch.toResult()
    }

    /**
     * Unblocks an account.
     *
     * This uses the same SDK call as `unblock` on the block list page, but does not reuse
     * [BlockListDataSource]—that class handles “list + avatar completion” and has a different responsibility;
     * adding a cross-class dependency for one method would be more complicated.
     */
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
        return fetch.toResult()
    }

    /** Converts [FetchResult] to standard `Result` so the three methods do not duplicate the when expression. */
    private fun FetchResult<Unit>.toResult(): Result<Unit> = when (this) {
        is FetchResult.Success -> Result.success(Unit)
        is FetchResult.Failure -> Result.failure(ContactException(code, desc))
    }

    /**
     * Checks whether this account is a friend and retrieves the alias.
     *
     * Use the full `getFriendList` instead of `getFriendByIds`:
     * the latter fails for non-friends, while “not a friend” is a normal profile-page state that should show an add button,
     * not an error. Friend lists usually contain only dozens of entries, so one full fetch is acceptable.
     */
    private suspend fun loadFriend(accountId: String): V2NIMFriend? =
        suspendCancellableCoroutine { cont ->
            friendService.getFriendList(
                V2NIMSuccessCallback { friends ->
                    cont.resume(friends.orEmpty().firstOrNull { it.accountId == accountId })
                },
                V2NIMFailureCallback {
                    // Treat a failed friend-list fetch as “not a friend” instead of an error,
                    // so the other person's public profile remains visible.
                    cont.resume(null)
                },
            )
        }
}
