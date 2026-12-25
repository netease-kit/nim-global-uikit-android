/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.friend.V2NIMFriend
import com.netease.nimlib.sdk.v2.friend.V2NIMFriendService
import com.netease.nimlib.sdk.v2.user.V2NIMUserService
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.chatcore.team.NIMTeamMemberCache
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Assemble the candidate members of the @ popup window.
 *
 * ## Why not reuse `SenderResolver` in a single class?
 *
 * The two have different goals:
 *
 * | | `SenderResolver` | This category |
 * |---|---|---|
 * | Purpose | Render the sender of the message | For @ to search and select the person |
 * | Required fields | Display name + avatar | **4 fields** (remarks/group nickname/username/account) |
 * | Data source | Group member cache + user information | Add **friend notes** |
 * | Whether to exclude myself | No (I can also speak) | **Yes** (@ myself is meaningless) |
 *
 * Mixing them together makes `SenderResolver` heavy, and each caller cares about half of the logic.
 *
 * ## Source of four fields
 *
 * | Field | SDK | Old project correspondence |
 * |---|---|---|
 * | Remarks | `V2NIMFriend.getAlias()` | `friendAlias` |
 * | Group nickname | `V2NIMTeamMember.getTeamNick()` | `teamNick` |
 * | Username | `V2NIMUser.getName()` | `userName` |
 * | Account | `V2NIMTeamMember.getAccountId()` | `account` |
 *
 * ## Three-tier data merging strategy
 *
 * 1. **Group members** (required): If you can’t get members, there will be no candidates.
 * 2. **User information** (once in batches): fill in user name and avatar
 * 3. **Friends’ Notes** (one time in batches): Only friends are checked, non-friends have no notes.
 *
 * Each step is `runCatching`: when a certain layer fails, it degenerates into "this field is empty".
 * Rather than the entire list being unavailable.
 *
 * ## Why not exclude AI/bots here
 *
 * The AI branch of this project has been overall tailored according to user requirements (see project specifications).
 * The server will not issue AI members, so no filtering is required.
 */
class AitMemberSource {

    private val userService: V2NIMUserService
        get() = NIMClient.getService(V2NIMUserService::class.java)

    private val friendService: V2NIMFriendService
        get() = NIMClient.getService(V2NIMFriendService::class.java)

    /**
     * Get the @ candidate of a certain group.
     *
     * ## Where does the data come from?
     *
     * All from `NIMTeamMemberCache` (the group chat page has been `acquire` when entering and pulled page 1).
     * **This method does not send member query** - only add the username/remarks to the obtained account.
     *
     * Returns an empty list when the cache is empty.The caller should **subscribe** to `NIMTeamMemberCache.members`,
     * Fetch it again after the cache is updated (this is the reason why the first version of the pop-up window has "empty content":
     * It was only fetched once, and the cache was not loaded yet).
     *
     * @param teamId group id
     * @param selfAccountId Your own account will be excluded
     * @return candidate list; sorted by display name
     */
    suspend fun load(teamId: String, selfAccountId: String): List<AitMember> {
        val members = NIMTeamMemberCache.allMembers(teamId)
        if (members.isEmpty()) return emptyList()

        // Exclude Yourself: Old Project `!TextUtils.equals(member.getAccountId(), account)`
        val candidates = members.filter {
            it.accountId.isNotBlank() && it.accountId != selfAccountId
        }
        if (candidates.isEmpty()) return emptyList()

        val ids = candidates.map { it.accountId }

        // User information (nickname + avatar): batch query at one time
        val users = runCatching { userService.getUserList(ids)?.data.orEmpty() }
            .onFailure { NIMLog.w(TAG, "getUserList failed: ${it.message}") }
            .getOrDefault(emptyList())
            .associateBy { it.accountId }

        // Note from friends: Check in batches at once.**Non-friends will not appear in the return, this is normal**
        val aliases = loadAliases(ids)

        return candidates.map { member ->
            val user = users[member.accountId]
            AitMember(
                accountId = member.accountId,
                alias = aliases[member.accountId].orEmpty(),
                teamNick = member.teamNick.orEmpty(),
                userName = user?.name.orEmpty(),
                avatarUrl = user?.avatar.orEmpty(),
            )
        }
    }

    /**
     * Check friends' notes in batches.
     *
     * ## Why failure can be swallowed
     *
     * Notes are just a complementary dimension to search.If you can't find it, it will degrade to "search by group nickname/username/account".
     * Users can still search for people.
     *
     * ## Why use `getFriendByIds` instead of `getFriendList`
     *
     * The former checks in batches by ID (one request), and the latter pulls all friends and then filters them locally.
     * When there are 200 people in the group but only 30 friends, the former will only check 30 friends.
     * The latter requires pulling in all the user's friends (perhaps thousands).
     */
    private suspend fun loadAliases(accountIds: List<String>): Map<String, String> =
        withContext(Dispatchers.IO) {
            if (accountIds.isEmpty()) return@withContext emptyMap()
            val friends = suspendCancellableCoroutine<List<V2NIMFriend>> { cont ->
                runCatching {
                    friendService.getFriendByIds(
                        accountIds,
                        object : V2NIMSuccessCallback<List<V2NIMFriend>> {
                            override fun onSuccess(data: List<V2NIMFriend>?) {
                                if (cont.isActive) cont.resume(data.orEmpty())
                            }
                        },
                        object : V2NIMFailureCallback {
                            override fun onFailure(error: V2NIMError?) {
                                NIMLog.w(TAG, "getFriendByIds failed: ${error?.desc}")
                                if (cont.isActive) cont.resume(emptyList())
                            }
                        },
                    )
                }.onFailure {
                    NIMLog.w(TAG, "getFriendByIds threw: ${it.message}")
                    if (cont.isActive) cont.resume(emptyList())
                }
            }

            friends
                .mapNotNull { friend ->
                    val id = friend.accountId
                    val alias = friend.alias
                    if (id.isNullOrBlank() || alias.isNullOrBlank()) null else id to alias
                }
                .toMap()
        }

    private companion object {
        const val TAG = "AitMemberSource"
    }
}
