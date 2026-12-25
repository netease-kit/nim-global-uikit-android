/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.conversation.V2NIMLocalConversationService
import com.netease.nimlib.sdk.v2.conversation.enums.V2NIMConversationType
import com.netease.nimlib.sdk.v2.team.V2NIMTeamService
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeam
import com.netease.nimlib.sdk.v2.user.V2NIMUser
import com.netease.nimlib.sdk.v2.user.V2NIMUserService
import com.netease.nimlib.sdk.v2.utils.V2NIMConversationIdUtil
import com.netease.yunxin.kit.chatcore.log.NIMLog
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType

/**
 * Display information for a session target.
 *
 * @param conversationId conversation id (`account|type|targetId`)
 * @param displayName display name; **must be non-empty**, if not found, it will degenerate into targetId.
 * @param avatarUrl avatar; if not found, it is an empty string
 */
data class ConversationTarget(
    val conversationId: String,
    val displayName: String,
    val avatarUrl: String,
)

/**
 * Restore conversationId to "name + avatar".
 *
 * ## Why is this needed?
 *
 * The forwarding selector returns a **pure conversationId list** (aligned with the old project
 * `KEY_FORWARD_SELECTED_CONVERSATIONS`), the confirmation pop-up window should display the avatar and name.
 *
 * ## Three-level downgrade (align with old project `ChatMessageForwardConfirmDialog.UserItemViewHolder.bind`)
 *
 * 1. **Local session**: `getConversationListByIds` One batch query, hit and use.
 *    This is the most common situation - most of what users select is what is in their conversation list.
 * 2. **Friends/Groups (local library)**: Not in the conversation list (for example, the friend you just added has not been chatted with yet),
 *    Check `getUserList` / `getTeamInfo` by type.
 * 3. **Back to bottom**: When `displayName` cannot be found, use the targetId and leave the avatar blank.
 *
 * The method of the old project is to "directly search friends/groups by type", without step 1.
 * Step 1 is added here because 10 targets need to be selected for forwarding, and checking friends/groups one by one requires more than 10 requests;
 * The conversation list already contains names and avatars, and one batch query is enough.
 *
 * ## Why not use the cloud interface?
 *
 * The targets that can appear in the selector must come from "my conversations/my friends/groups I have joined".
 * There are local libraries. Going to the cloud is slow and increases the possibility of network failure.
 */
class ConversationTargetResolver {

    private val conversationService: V2NIMLocalConversationService
        get() = NIMClient.getService(V2NIMLocalConversationService::class.java)

    private val userService: V2NIMUserService
        get() = NIMClient.getService(V2NIMUserService::class.java)

    private val teamService: V2NIMTeamService
        get() = NIMClient.getService(V2NIMTeamService::class.java)

    /**
     * Batch analysis.
     *
     * @param conversationIds target conversation id
     * @return A list with the same order and length as the input parameters - the UI can directly retrieve it by position, no need to search anymore
     */
    suspend fun resolve(conversationIds: List<String>): List<ConversationTarget> {
        if (conversationIds.isEmpty()) return emptyList()

        // Step 1: Local session batch query
        val fromConversation = queryConversations(conversationIds)

        // Step 2: Find the remaining groups by type
        val missing = conversationIds.filter { it !in fromConversation }
        val p2pIds = missing.filter { typeOf(it) == V2NIMConversationType.V2NIM_CONVERSATION_TYPE_P2P }
            .mapNotNull { V2NIMConversationIdUtil.conversationTargetId(it) }
        val teamIds = missing.filter { typeOf(it) == V2NIMConversationType.V2NIM_CONVERSATION_TYPE_TEAM }
            .mapNotNull { V2NIMConversationIdUtil.conversationTargetId(it) }

        val users = if (p2pIds.isEmpty()) emptyMap() else queryUsers(p2pIds)
        val teams = if (teamIds.isEmpty()) emptyMap() else queryTeams(teamIds)

        // Step 3: Put it back in the original order, and dig around if you can’t find it.
        return conversationIds.map { id ->
            fromConversation[id] ?: run {
                val targetId = V2NIMConversationIdUtil.conversationTargetId(id).orEmpty()
                when (typeOf(id)) {
                    V2NIMConversationType.V2NIM_CONVERSATION_TYPE_P2P -> {
                        val user = users[targetId]
                        ConversationTarget(
                            conversationId = id,
                            displayName = user?.name?.takeIf { it.isNotBlank() }
                                ?: targetId.ifBlank { id },
                            avatarUrl = user?.avatar.orEmpty(),
                        )
                    }
                    V2NIMConversationType.V2NIM_CONVERSATION_TYPE_TEAM -> {
                        val team = teams[targetId]
                        ConversationTarget(
                            conversationId = id,
                            displayName = team?.name?.takeIf { it.isNotBlank() }
                                ?: targetId.ifBlank { id },
                            avatarUrl = team?.avatar.orEmpty(),
                        )
                    }
                    else -> ConversationTarget(id, targetId.ifBlank { id }, "")
                }
            }
        }
    }

    /** Parse the type from the session id; it cannot be parsed when processed by P2P (the query below will naturally not find it). */
    private fun typeOf(conversationId: String): V2NIMConversationType? =
        runCatching { V2NIMConversationIdUtil.conversationType(conversationId) }.getOrNull()

    /** Check local sessions in batches and return `conversationId -> Target`. If it fails, an empty map will be returned (followed by subsequent downgrade). */
    private suspend fun queryConversations(
        conversationIds: List<String>,
    ): Map<String, ConversationTarget> {
        val result = runCatching {
            conversationService.getConversationListByIds(conversationIds)
        }.getOrNull() ?: return emptyMap()
        // The synchronization interface returns V2NIMSyncResult to get data; it degrades when it fails.
        val list = result.data ?: return emptyMap()
        return list.mapNotNull { conversation ->
            val id = conversation.conversationId ?: return@mapNotNull null
            val name = conversation.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            id to ConversationTarget(
                conversationId = id,
                displayName = name,
                avatarUrl = conversation.avatar.orEmpty(),
            )
        }.toMap()
    }

    /** Check users in batches (local database). Returns an empty map on failure. */
    private suspend fun queryUsers(accountIds: List<String>): Map<String, V2NIMUser> {
        val list = awaitOrNull<List<V2NIMUser>> { onSuccess, onFailure ->
            userService.getUserList(accountIds, V2NIMSuccessCallback { onSuccess(it.orEmpty()) }, onFailure)
        }.orEmpty()
        return list.mapNotNull { user ->
            val id = user.accountId ?: return@mapNotNull null
            id to user
        }.toMap()
    }

    /** Batch group checking. Returns an empty map on failure. */
    private suspend fun queryTeams(teamIds: List<String>): Map<String, V2NIMTeam> {
        val result = mutableMapOf<String, V2NIMTeam>()
        // The group does not have a batch interface, check one by one; skip if failed (follow up to find out)
        for (teamId in teamIds) {
            val team = awaitOrNull<V2NIMTeam> { onSuccess, onFailure ->
                teamService.getTeamInfo(
                    teamId,
                    TEAM_TYPE_DEFAULT,
                    V2NIMSuccessCallback { team -> team?.let(onSuccess) },
                    onFailure,
                )
            } ?: continue
            result[teamId] = team
        }
        return result
    }

    /**
     * Convert callback interfaces to nullable return values.
     *
     * The same approach as `IdSearchDataSource.awaitSdk`: null will be returned if timeout or failure occurs.
     * Let the caller downgrade in a unified manner - **There is no need to distinguish between "not found" and "failed"**.
     * Because the pop-up window only cares about "whether there is a name to display."
     */
    private suspend fun <T> awaitOrNull(
        block: (onSuccess: (T) -> Unit, onFailure: V2NIMFailureCallback) -> Unit,
    ): T? = withTimeoutOrNull(QUERY_TIMEOUT_MS) {
        suspendCancellableCoroutine<T?> { continuation ->
            block(
                { value -> if (continuation.isActive) continuation.resumeWith(Result.success(value)) },
                V2NIMFailureCallback { error ->
                    NIMLog.w(TAG, "resolve failed: ${error.code} ${error.desc}")
                    if (continuation.isActive) continuation.resumeWith(Result.success(null))
                },
            )
        }
    }

    private companion object {
        const val TAG = "ConvTargetResolver"

        /** Local query timed out. The native library reads quickly, giving 3 seconds is enough and will not make the UI wait for a long time. */
        const val QUERY_TIMEOUT_MS = 3000L

        /** To check the group, you need to specify the type; V2 only has ordinary groups and super groups. To check the display information, just use ordinary groups. */
        val TEAM_TYPE_DEFAULT = V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL
    }
}
