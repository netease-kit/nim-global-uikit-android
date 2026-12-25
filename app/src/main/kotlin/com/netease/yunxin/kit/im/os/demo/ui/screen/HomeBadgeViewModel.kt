/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.ui.screen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.conversation.params.V2NIMLocalConversationFilter
import com.netease.nimlib.sdk.v2.conversation.V2NIMLocalConversationListener
import com.netease.nimlib.sdk.v2.conversation.V2NIMLocalConversationService
import com.netease.nimlib.sdk.v2.conversation.model.V2NIMLocalConversation
import com.netease.nimlib.sdk.v2.friend.V2NIMFriend
import com.netease.nimlib.sdk.v2.friend.V2NIMFriendAddApplication
import com.netease.nimlib.sdk.v2.friend.enums.V2NIMFriendDeletionType
import com.netease.nimlib.sdk.v2.friend.V2NIMFriendListener
import com.netease.nimlib.sdk.v2.friend.V2NIMFriendService
import com.netease.nimlib.sdk.v2.team.V2NIMTeamService
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.chatcore.sdk.LoginState
import com.netease.yunxin.kit.chatcore.sdk.NIMLoginService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The red dot status of the bottom tab.
 *
 * ## User needs (2026-12-10)
 *
 * - There are unread messages in the conversation list → "Conversation" Tab displays a red dot
 * - There is a verification message in the address book → The "Address Book" tab displays a red dot
 *
 * ## Why put it in demo instead of UI module?
 *
 * Tab Bar is the navigation shell of the demo, `ui-conversation` / `ui-contact`
 * Only the respective pages are exposed and the "bottom tab" is not recognized. There is no need to put a demo just for a corner mark
 * Add an external interface to the UI module.
 *
 * ## Why is it a boolean instead of a number?
 *
 * The bottom tab only draws a red dot and does not display unread numbers - the numbers are already on the conversation list item.
 *
 * ## Data source
 *
 * If the session is not read, use `V2NIMLocalConversationListener.onTotalUnreadCountChanged`:
 * The SDK **actively pushes** the changes in the total amount, without having to monitor each message and then add it up.
 * It will not be inconsistent with the server due to scenarios such as multi-end read and withdrawal.
 *
 * Verify messages with `getAddApplicationUnreadCount()` (unhandled + unread).
 *
 * ### ⚠️ A situation not covered by existing callbacks
 *
 * None of the three events of `V2NIMFriendListener` cover "**I click Agree/Ignore** on the verification page":
 * - `onFriendAddApplication`: Others apply to add me
 * - `onFriendAddRejected`: The application I sent was rejected
 * - `onFriendAdded`: has become a friend (triggered simultaneously by multiple terminals)
 *
 * If the user does not go to `onFriendAdded` after agreeing to the application (for example, the other party needs a second confirmation),
 * Red dots will remain. Therefore, [refreshVerificationBadge] must be adjusted after the verification message page is processed.
 */
class HomeBadgeViewModel : ViewModel() {

    private val _hasUnreadMessage = MutableStateFlow(false)

    /*Whether the "Conversation" Tab displays a red dot*/
    val hasUnreadMessage: StateFlow<Boolean> = _hasUnreadMessage.asStateFlow()

    private val _hasPendingVerification = MutableStateFlow(false)

    /*Does the "Contact Book" tab display a red dot?*/
    val hasPendingVerification: StateFlow<Boolean> = _hasPendingVerification.asStateFlow()

    /**
 * ⚠️ **Must be LocalConversationService, not ConversationService**.
     *
 * The SDK of this project is initialized with `enableV2CloudConversation = false`
 * (See `NIMSDKInitializer`), all sessions use local libraries.
     *
 * When the cloud session service is not activated, it will always return 0 and will not stop monitoring ——
 * This is the root cause of "There are unread conversations but the Tab has no red dot":
 * The `V2NIMConversationService.totalUnreadCount` used in the first version is always 0.
     */
    private val conversationService: V2NIMLocalConversationService
        get() = NIMClient.getService(V2NIMLocalConversationService::class.java)

    private val friendService: V2NIMFriendService
        get() = NIMClient.getService(V2NIMFriendService::class.java)

    private val teamService: V2NIMTeamService
        get() = NIMClient.getService(V2NIMTeamService::class.java)

    /**
 * Session monitoring: only care about "total unread changes" and "synchronization completed".
     *
 * The interface is Java, and the Kotlin implementation class must override all 9 methods.
 * The rest can be skipped by pressing empty.
     */
    private val conversationListener = object : V2NIMLocalConversationListener {
        override fun onTotalUnreadCountChanged(unreadCount: Int) {
            _hasUnreadMessage.value = unreadCount > 0
        }

        override fun onSyncFinished() {
            // The local session is only available after the first synchronization is completed. Please make a query.
            refreshMessageBadge()
            refreshVerificationBadge()
        }

        override fun onSyncStarted() = Unit

        /**
 * Synchronization failed.
         *
 * The local database may contain old data when it fails, but **old data is better than no refresh**——
 * At least reflect the "unread status from the last successful synchronization".
 * Not refreshing will cause the red dot to stop in an earlier state, making the user more confused.
         */
        override fun onSyncFailed(error: V2NIMError?) {
            NIMLog.w(TAG, "conversation sync failed: ${error?.code} ${error?.desc}")
            refreshMessageBadge()
        }

        override fun onConversationCreated(conversation: V2NIMLocalConversation?) = Unit

        /**
         * deleteconversation。
         *
 * Even though the SDK usually calls `onTotalUnreadCountChanged` when the total unread count changes,
 * Here is another query: if the deleted one is "there are unread conversations", the total amount will inevitably change.
 * However, the order and number of the two callbacks are not guaranteed. The cost of checking more times is to read the local library synchronously.
 * It’s more cost-effective than leaving the red dot on for a whole session.
         */
        override fun onConversationDeleted(conversationIds: List<String>?) {
            refreshMessageBadge()
        }

        /**
 * Conversation changes (new message / read / pinned, etc.).
         *
 * Theoretically the SDK will push `onTotalUnreadCountChanged` at the same time, but there is no guarantee.
 * Here is a synchronous query, the cost is extremely low (reading the local library),
 * Replace the certainty that "the red dot will disappear after reading the message."
         */
        override fun onConversationChanged(conversationList: List<V2NIMLocalConversation>?) {
            refreshMessageBadge()
        }

        override fun onUnreadCountChangedByFilter(
            filter: V2NIMLocalConversationFilter?,
            unreadCount: Int,
        ) = Unit

        override fun onConversationReadTimeUpdated(conversationId: String?, readTime: Long) = Unit
    }

    /*Friend monitoring: Refresh the verification red dot when the application is added/processed.*/
    private val friendListener = object : V2NIMFriendListener {
        override fun onFriendAddApplication(applicationInfo: V2NIMFriendAddApplication?) {
            refreshVerificationBadge()
        }

        override fun onFriendAddRejected(rejectionInfo: V2NIMFriendAddApplication?) {
            refreshVerificationBadge()
        }

        override fun onFriendAdded(friendInfo: V2NIMFriend?) = Unit

        override fun onFriendDeleted(
            accountId: String?,
            deletionType: V2NIMFriendDeletionType?,
        ) = Unit

        override fun onFriendInfoChanged(friendInfo: V2NIMFriend?) = Unit
    }

    init {
        conversationService.addConversationListener(conversationListener)
        friendService.addFriendListener(friendListener)
        viewModelScope.launch {
            NIMLoginService.state.collect { state ->
                if (state is LoginState.LoggedIn) {
                    refreshMessageBadge()
                    refreshVerificationBadge(state.account)
                } else {
                    _hasUnreadMessage.value = false
                    _hasPendingVerification.value = false
                }
            }
        }
    }

    override fun onCleared() {
        conversationService.removeConversationListener(conversationListener)
        friendService.removeFriendListener(friendListener)
        super.onCleared()
    }

    /**
 * Query sessions are always unread.
     *
 * ## Why **not open coroutine**
     *
 * `getTotalUnreadCount()` reads the local library synchronously (microsecond level), `launch` will not make it faster.
 * It will only bring two disadvantages:
 * 1. If ViewModel is destroyed at exactly this moment, `viewModelScope` is canceled → **refresh lost**;
 * 2. The status update is delayed by one frame, and the UI looks "half a beat slow".
     *
 * So execute it directly and synchronously. StateFlow assignment itself is thread-safe.
     */
    fun refreshMessageBadge() {
        val count = runCatching { conversationService.totalUnreadCount }.getOrDefault(0)
        _hasUnreadMessage.value = count > 0
    }

    /*The query verifies that the message is not read (unprocessed + unread).*/
    fun refreshVerificationBadge(account: String? = null) {
        val accountAtStart = account ?: NIMClient.getCurrentAccount().orEmpty()
        viewModelScope.launch {
            val hasPending = fetchPendingVerificationCount() > 0
            if (NIMClient.getCurrentAccount().orEmpty() == accountAtStart &&
                NIMLoginService.state.value is LoginState.LoggedIn
            ) {
                _hasPendingVerification.value = hasPending
            }
        }
    }

    /*Friend application + group membership application; the corner mark of the old address book entry is the sum of the two.*/
    private suspend fun fetchPendingVerificationCount(): Int =
        fetchFriendApplicationUnreadCount() + fetchTeamJoinUnreadCount()

    private suspend fun fetchFriendApplicationUnreadCount(): Int = withTimeoutOrNull(TIMEOUT_MS) {
        suspendCancellableCoroutine { cont ->
            friendService.getAddApplicationUnreadCount(
                V2NIMSuccessCallback { count ->
                    if (cont.isActive) cont.resume(count ?: 0, null)
                },
                V2NIMFailureCallback { error ->
                    // If the check fails, press "No": It would be better to have one less red dot than to have it hanging all the time.
                    NIMLog.w(TAG, "getAddApplicationUnreadCount failed: ${error?.code} ${error?.desc}")
                    if (cont.isActive) cont.resume(0, null)
                },
            )
        }
    } ?: 0

    private suspend fun fetchTeamJoinUnreadCount(): Int = withTimeoutOrNull(TIMEOUT_MS) {
        suspendCancellableCoroutine { cont ->
            teamService.getTeamJoinActionInfoUnreadCount(
                V2NIMSuccessCallback { count ->
                    if (cont.isActive) cont.resume(count ?: 0, null)
                },
                V2NIMFailureCallback { error ->
                    NIMLog.w(TAG, "getTeamJoinActionInfoUnreadCount failed: ${error?.code} ${error?.desc}")
                    if (cont.isActive) cont.resume(0, null)
                },
            )
        }
    } ?: 0

    private companion object {
        const val TAG = "HomeBadgeVM"
        const val TIMEOUT_MS = 5_000L
    }
}
