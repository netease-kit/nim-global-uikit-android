/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.readstate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.chatcore.message.ConversationType
import com.netease.yunxin.kit.chatcore.message.ConversationTypeResolver
import com.netease.yunxin.kit.chatcore.message.ReadReceiptService
import com.netease.yunxin.kit.chatcore.message.SenderResolver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Read details page (who has read and who has not read).
 *
 * ## Four-layer alignment old project `ChatReadStateViewModel`
 *
 * | Layer | Old Project | This Category |
 * | --- | --- | --- |
 * | ① Data acquisition | `ChatRepo.getTeamMessageReceiptDetail(message, null, cb)` | [ReadReceiptService.loadTeamReadDetail] |
 * | ② Data refresh | `fetchTeamAckInfo` + `TeamMemberCache.addMemberChangedListener` | Pull only once (see below) |
 * | ③ Event response | Update the list when member information changes | **Do not do** (see below) |
 * | ④ UI refresh | `LiveData<IMTeamMsgAckInfo>` | `StateFlow<ReadStateUiState>` |
 *
 * ## Why not do "member information change monitoring"
 *
 * Old project listener `TeamMemberCache.addMemberChangedListener`, member nickname/avatar changed
 * Just update the list. The equivalent of this capability in this project is the StateFlow of `NIMTeamMemberCache.members`.
 *
 * **Not done in this issue**, reason: the read details page is a **short life cycle page** (just look at it and then exit),
 * The probability of your nickname changing during your stay is extremely low. Adding a subscription requires one more cache acquire/release.
 * We also need to deal with the life cycle problem of "the page has been destroyed but the callback is still there", and the benefits are far less than the costs.
 *
 * If there is feedback later that "the old name is still displayed after changing the nickname and entering the read page", please add this paragraph again.
 *
 * ## Why do I need to re-pull every time I come in without caching?
 *
 * The same reason as `MarkedListViewModel` (rules set by the user on 2026-12-11):
 * The read status will change elsewhere, and any cache will let the user see the expiration number.
 *
 * @param conversationId conversation id
 * @param clientId clientId of the target message
 */
class ReadStateViewModel(
    private val conversationId: String,
    private val clientId: String,
    private val receiptService: ReadReceiptService = ReadReceiptService(),
) : ViewModel() {

    private val _state = MutableStateFlow(ReadStateUiState())
    val state: StateFlow<ReadStateUiState> = _state.asStateFlow()

    init {
        load()
    }

    /**
     * Pull read details.
     *
     * Get the accountId list first, then fill in the nickname and avatar - the order cannot be reversed:
     * If you don’t get the accountId first, you won’t know whose information you want to check.
     *
     * Use `SenderResolver.resolve(accountIds, teamId)` to complete the nickname:
     * You can get the group nickname in the group, which is consistent with the name displayed elsewhere in the list.
     */
    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true)

            val detail = receiptService.loadTeamReadDetail(conversationId, clientId)
            if (detail == null) {
                // Failure or message does not exist: give an empty list and the interface will display an empty state.
                // No error message - the old project played Toast, but this page was originally
                // In the "take a look" scenario, it is cleaner to directly display an empty state than a pop-up window when it fails.
                NIMLog.w(TAG, "loadTeamReadDetail returned null: $clientId")
                _state.value = _state.value.copy(
                    loading = false,
                    unreadUsers = emptyList(),
                    readUsers = emptyList(),
                )
                return@launch
            }

            val teamId = resolveTeamId()
            // Check two batches of people at once: read + unread, combined into one mapping query
            val allIds = (detail.readAccountIds + detail.unreadAccountIds).distinct()
            val senders = if (allIds.isEmpty()) {
                emptyMap()
            } else {
                SenderResolver.resolve(allIds, teamId)
            }

            fun toUsers(ids: List<String>): List<ReadStateUser> = ids.map { id ->
                val info = senders[id]
                ReadStateUser(
                    accountId = id,
                    // Backpack chain: Use the name to resolve the name, but the account number cannot be displayed.
                    // Do not display empty strings - there is only one avatar per line and no name, so users cannot tell who is who.
                    displayName = info?.displayName?.takeIf { it.isNotBlank() } ?: id,
                    avatarUrl = info?.avatar.orEmpty(),
                )
            }

            _state.value = _state.value.copy(
                loading = false,
                unreadUsers = toUsers(detail.unreadAccountIds),
                readUsers = toUsers(detail.readAccountIds),
            )
            NIMLog.d(
                TAG,
                "loaded: read=${detail.readCount} unread=${detail.unReadCount}",
            )
        }
    }

    /** Switch tab.*/
    fun selectTab(index: Int) {
        if (index == _state.value.selectedTab) return
        _state.value = _state.value.copy(selectedTab = index)
    }

    /**
     * Get the group id, used to query the group nickname.
     *
     * Single chat passes empty string (`SenderResolver` will skip group nickname query).
     * Theoretically, only group chats can enter the read details page, but if the type cannot be obtained, it is safer to handle it by single chat——
     * It is better to check the group nickname less than once, rather than collapse because the type is unknown.
     */
    private fun resolveTeamId(): String {
        val type = ConversationTypeResolver.resolve(conversationId) ?: ConversationType.P2P
        return SenderResolver.teamIdOf(conversationId, type)
    }

    private companion object {
        const val TAG = "ReadStateViewModel"
    }
}
