/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector.multi

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.conversation.V2NIMLocalConversationService
import com.netease.nimlib.sdk.v2.conversation.model.V2NIMLocalConversation
import com.netease.nimlib.sdk.v2.conversation.result.V2NIMLocalConversationResult
import com.netease.nimlib.sdk.v2.utils.V2NIMConversationIdUtil
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.im.contact.data.ContactDataSource
import com.netease.yunxin.kit.im.contact.data.ContactEvent
import com.netease.yunxin.kit.im.contact.data.TeamListDataSource
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Data source for multi-tab selector.
 *
 * ## Three data sources (according to the corresponding relationship of the old project)
 *
 * | Tab | Old projects | This project |
 * | --- | --- | --- |
 * | Session | `ConversationRepo.getConversationList` | `V2NIMLocalConversationService` (**Local Session**) |
 * | Friends | `ContactRepo.getContactList` | Reuse [ContactDataSource.loadFriends] |
 * | Group | `TeamRepo.getTeamList` | Reuse [TeamListDataSource.loadJoinedTeams] |
 *
 * ## ⚠️ The session must use Local service
 *
 * This project `enableV2CloudConversation = false` (`NIMSDKInitializer`),
 * The cloud session service does not return a value. This point has been stepped on once with the Tab red dot function.
 * (Ledger `C1210-01`), local service is used directly here.
 *
 * ## Why not reuse the ConversationDataSource of ui-conversation
 *
 * It's in the `:ui-conversation` module, and the selector is in `:ui-contact`.
 * The two UI modules cannot depend on each other (a loop will form), so the SDK is adjusted directly here.
 */
class MultiPickerDataSource(
    private val contactDataSource: ContactDataSource = ContactDataSource(),
    private val teamDataSource: TeamListDataSource = TeamListDataSource(),
) {

    private val conversationService: V2NIMLocalConversationService
        get() = NIMClient.getService(V2NIMLocalConversationService::class.java)

    val events: SharedFlow<ContactEvent> = contactDataSource.events

    fun observeChanges() {
        contactDataSource.observeChanges()
    }

    fun release() {
        contactDataSource.release()
    }

    /**
     * Conversation Tab.
     *
     * Press `sortOrder` to sort and return from the SDK. Only "filtering + conversion" is done here.
     *
     * ## Why filter out empty sessions?
     *
     * There may be an empty shell of `lastMessage == null` remaining in the local session (the session was created but no messages were sent).
     * There's no point in forwarding it, and it would be confusing to have an unfamiliar name on the list.
     */
    suspend fun loadConversations(): Result<List<MultiPickerItem>> = runCatching {
        val conversations = fetchConversations()
        conversations
            .filter { it.name?.isNotBlank() == true }
            .mapNotNull { conversation ->
                val id = conversation.conversationId ?: return@mapNotNull null
                MultiPickerItem(
                    id = id,
                    // The id of the conversation Tab itself is conversationId
                    conversationId = id,
                    displayName = conversation.name.orEmpty(),
                    avatarUrl = conversation.avatar.orEmpty(),
                )
            }
    }

    /** Friends Tab. Friends want to convert to p2p session id. */
    suspend fun loadFriends(): Result<List<MultiPickerItem>> =
        contactDataSource.loadFriends().map { list ->
            list.map { friend ->
                MultiPickerItem(
                    id = friend.accountId,
                    // To transfer a conversation from a friend: the forwarding requires the session ID, not the account number.
                    conversationId = V2NIMConversationIdUtil
                        .p2pConversationId(friend.accountId)
                        .orEmpty(),
                    displayName = friend.displayName,
                    avatarUrl = friend.avatarUrl,
                )
            }
        }

    /** Group Tab. The group needs to be converted into a team session id. */
    suspend fun loadGroups(): Result<List<MultiPickerItem>> =
        teamDataSource.loadJoinedTeams().map { list ->
            list.map { team ->
                MultiPickerItem(
                    id = team.teamId,
                    conversationId = V2NIMConversationIdUtil
                        .teamConversationId(team.teamId),
                    displayName = team.name,
                    avatarUrl = team.avatarUrl,
                )
            }
        }

    /**
     * Pull local sessions in pages.
     *
     * ## Why loop?
     *
     * `getConversationList(offset, limit)` gives at most one page at a time.
     * In the forwarding scenario, the user will turn to a conversation that was a long time ago, and if only the first page is retrieved, it will be "not found".
     *
     * Upper limit [MAX_CONVERSATION_PAGES] to prevent infinite loops under abnormal circumstances
     * (`isFinished` is always false, or offset is not advanced).
     */
    private suspend fun fetchConversations(): List<V2NIMLocalConversation> {
        val all = mutableListOf<V2NIMLocalConversation>()
        var offset = 0L
        var page = 0
        while (page < MAX_CONVERSATION_PAGES) {
            val result = fetchConversationPage(offset) ?: break
            all.addAll(result.conversationList.orEmpty())
            if (result.isFinished) break
            offset += result.conversationList.orEmpty().size
            page++
        }
        NIMLog.d(TAG, "loadConversations total=${all.size} pages=${page + 1}")
        return all
    }

    private suspend fun fetchConversationPage(
        offset: Long,
    ): V2NIMLocalConversationResult? = withTimeoutOrNull(TIMEOUT_MS) {
        suspendCancellableCoroutine { cont ->
            conversationService.getConversationList(
                offset,
                PAGE_SIZE,
                V2NIMSuccessCallback { result ->
                    if (cont.isActive) cont.resume(result, null)
                },
                V2NIMFailureCallback { error: V2NIMError? ->
                    NIMLog.w(TAG, "getConversationList failed offset=$offset code=${error?.code}")
                    if (cont.isActive) cont.resume(null, null)
                },
            )
        }
    }

    private companion object {
        const val TAG = "MultiPickerDS"

        /** Sessions per page. The same level as the old project `CONVERSATION_PAGE_LIMIT` */
        const val PAGE_SIZE = 50

        /** Maximum number of pages turned to prevent endless loops under abnormal circumstances */
        const val MAX_CONVERSATION_PAGES = 10

        const val TIMEOUT_MS = 8_000L
    }
}
