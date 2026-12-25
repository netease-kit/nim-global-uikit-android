/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.data

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.conversation.V2NIMLocalConversationListener
import com.netease.nimlib.sdk.v2.conversation.V2NIMLocalConversationService
import com.netease.nimlib.sdk.v2.conversation.params.V2NIMLocalConversationFilter
import com.netease.nimlib.sdk.v2.setting.V2NIMSettingService
import com.netease.nimlib.sdk.v2.setting.enums.V2NIMP2PMessageMuteMode
import com.netease.nimlib.sdk.v2.setting.enums.V2NIMTeamMessageMuteMode
import com.netease.nimlib.sdk.v2.team.V2NIMTeamListener
import com.netease.nimlib.sdk.v2.team.V2NIMTeamService
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeam
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeamJoinActionInfo
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeamMember
import com.netease.nimlib.sdk.v2.auth.V2NIMLoginDetailListener
import com.netease.nimlib.sdk.v2.auth.V2NIMLoginService
import com.netease.nimlib.sdk.v2.auth.enums.V2NIMConnectStatus
import com.netease.nimlib.sdk.v2.auth.enums.V2NIMDataSyncState
import com.netease.nimlib.sdk.v2.auth.enums.V2NIMDataSyncType
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.chatcore.message.MessageService
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.conversation.model.V2NIMLocalConversation

/**
 * Session data source (**Local Session**).
 *
 * ## Why use Local instead of Cloud
 *
 * The SDK is initialized with `enableV2CloudConversation = false` (see `NIMSDKInitializer`).
 * Cloud sessions require the server to activate the corresponding capabilities. If the capabilities are not activated, an error will be reported directly when calling.
 *
 * ⚠️ **The two sets of services cannot be mixed**:
 *
 * | | Cloud | Local (used in this category) |
 * |---|---|---|
 * | Services | `V2NIMConversationService` | `V2NIMLocalConversationService` |
 * | Model | `V2NIMConversation` | `V2NIMLocalConversation` |
 * | result | `V2NIMConversationResult` | `V2NIMLocalConversationResult` |
 * | Listening | `V2NIMConversationListener` | `V2NIMLocalConversationListener` |
 *
 * Mixed use will result in empty lists or parameter errors, and **no clear errors** will be reported, making it difficult to troubleshoot.
 *
 * ## Responsibility: Only bridge "Callback → Flow/Coroutine"
 *
 * According to S-D1 "Transparent transmission class SDK calls are not encapsulated", this class does not cache and does not serve as a second data source.
 *
 * ## Paging: offset is the cursor + isFinished determines the end
 *
 * The local results have one more `isFinished` than the cloud: **It is the authoritative basis for "whether there is a next page"**.
 * If you use "number of this page < limit" to judge, when the number of sessions is exactly an integer multiple of limit, one more request will be made.
 */
class ConversationDataSource {

    companion object {
        private const val TAG = "ConversationDataSource"
        private const val LIB_TAG = "conversation"

        /*Number of items per page: consistent with the old project ConversationViewModel.PAGE_LIMIT.*/
        const val PAGE_SIZE = 200

        /*Group @ can scan up to 100 messages each time (consistent with the message history page), and scan up to 20 pages.*/
        const val MENTION_SCAN_PAGE_SIZE = 100
        const val MAX_MENTION_SCAN_PAGES = 20

        /**
 * The conversation type value in conversationId (corresponding to `V2NIMConversationType.getValue()`).
         *
 * Format: `{account}|{type}|{targetId}`, for example `332103880306944|2|63120069516`
         */
        const val CONVERSATION_TYPE_P2P = 1
        const val CONVERSATION_TYPE_TEAM = 2
        const val CONVERSATION_TYPE_SUPER_TEAM = 3
    }

    private val service: V2NIMLocalConversationService
        get() = NIMClient.getService(V2NIMLocalConversationService::class.java)

    private val messageService = MessageService()

    /*Session change event stream. The list page subscribes to it to achieve "automatic refresh".*/
    private val _events = MutableSharedFlow<ConversationEvent>(
        // Keep the last event to cover the short window during page reconstruction or subscription switching;
        // The event processing itself is merged idempotently by session ID, and repeated postings will not produce duplicate rows.
        replay = 1,
        extraBufferCapacity = 16,
    )

    val events: Flow<ConversationEvent> = _events.asSharedFlow()

    @Volatile
    private var listenerRegistered = false

    private val sdkEventListener = SdkEventListener()
    private val mainDataSyncListener = MainDataSyncListener()
    private val teamLifecycleListener = TeamLifecycleListener()

    /**
 * Pull a page of local sessions.
     *
 * @param offset cursor, home page is passed 0
 * @param limit number of items, it is recommended not to exceed [PAGE_SIZE]
     */
    suspend fun loadPage(
        offset: Long,
        limit: Int = PAGE_SIZE,
    ): Result<Page> = suspendCancellableCoroutine { cont ->
        service.getConversationList(
            offset,
            limit,
            { result ->
                val conversations = result?.conversationList.orEmpty()
                NIMLog.d(
                    TAG,
                    "loadPage offset=$offset -> ${conversations.size} items, " +
                        "finished=${result?.isFinished}",
                )
                cont.resume(
                    Result.success(
                        Page(
                            conversations = conversations,
                            // isFinished = true means it has reached the end
                            nextOffset = if (result?.isFinished == true) null else result?.offset,
                        ),
                    ),
                )
            },
            { error ->
                NIMLog.e(TAG, "loadPage failed: ${error?.code} ${error?.desc}")
                cont.resume(
                    Result.failure(ConversationException(error?.code ?: -1, error?.desc)),
                )
            },
        )
    }

    /**
 * Register a local session listener (idempotent, safe for multiple calls).
     *
 * The callback occurs in the SDK thread. It is only converted into an event and no time-consuming operations are performed.
     */
    fun observeChanges() {
        if (listenerRegistered) return
        listenerRegistered = true
        service.addConversationListener(sdkEventListener)

        // Add the monitoring of "Master data synchronization completed".
        //
        // The old project `ConversationViewModel.loginDetailListener` is triggered by this signal
        // The first full page load (`onDataSync(MAIN, COMPLETED)`), than the session's own
        // `onSyncFinished` is later and more complete. Connect both signals and rely on the upper layer to remove duplication.
        runCatching {
            NIMClient.getService(V2NIMLoginService::class.java)
                ?.addLoginDetailListener(mainDataSyncListener)
        }.onFailure {
            NIMLog.e(TAG, "addLoginDetailListener failed: ${it.message}")
        }
        // When the group disbands/is kicked out/leaves the group voluntarily, the old ConversationViewModel will delete the group session.
        runCatching {
            NIMClient.getService(V2NIMTeamService::class.java)
                .addTeamListener(teamLifecycleListener)
        }.onFailure {
            NIMLog.e(TAG, "addTeamListener failed: ${it.message}")
        }
    }

    /*Log out all listeners when the ViewModel is destroyed to avoid accumulation of listeners when the page is rebuilt.*/
    fun release() {
        if (!listenerRegistered) return
        listenerRegistered = false
        runCatching { service.removeConversationListener(sdkEventListener) }
        runCatching {
            NIMClient.getService(V2NIMLoginService::class.java)
                ?.removeLoginDetailListener(mainDataSyncListener)
        }
        runCatching {
            NIMClient.getService(V2NIMTeamService::class.java)
                .removeTeamListener(teamLifecycleListener)
        }
    }

    /**
 * Only care about the signal "master data synchronization completed".
     *
 * The remaining callbacks (connection status, disconnection reasons) are handled uniformly by `NIMConnectionState`.
 * The implementation is not repeated here to avoid inconsistency between the two states.
     */
    // inner class instead of object: requires access to the instance's `_events`.
    // Using object will fail to compile (static classes cannot get instance fields).
    private inner class MainDataSyncListener : V2NIMLoginDetailListener {

        override fun onDataSync(
            type: V2NIMDataSyncType?,
            state: V2NIMDataSyncState?,
            error: V2NIMError?,
        ) {
            if (type == V2NIMDataSyncType.V2NIM_DATA_SYNC_MAIN &&
                state == V2NIMDataSyncState.V2NIM_DATA_SYNC_STATE_COMPLETED
            ) {
                NIMLog.d(TAG, "onDataSync MAIN COMPLETED")
                _events.tryEmit(ConversationEvent.MainDataSynced)
            }
        }

        override fun onConnectStatus(status: V2NIMConnectStatus?) = Unit

        override fun onDisconnected(error: V2NIMError?) = Unit

        override fun onConnectFailed(error: V2NIMError?) = Unit
    }

    /*Only care about group dissolution/exit, leave other group events blank.*/
    private inner class TeamLifecycleListener : V2NIMTeamListener {
        override fun onTeamDismissed(team: V2NIMTeam?) {
            val teamId = team?.teamId?.takeIf { it.isNotBlank() } ?: return
            _events.tryEmit(ConversationEvent.TeamEnded(teamId, team.teamType))
        }

        override fun onTeamLeft(team: V2NIMTeam?, isKicked: Boolean) {
            val teamId = team?.teamId?.takeIf { it.isNotBlank() } ?: return
            _events.tryEmit(ConversationEvent.TeamEnded(teamId, team.teamType))
        }

        override fun onSyncStarted() = Unit
        override fun onSyncFinished() = Unit
        override fun onSyncFailed(error: V2NIMError?) = Unit
        override fun onTeamCreated(team: V2NIMTeam?) = Unit
        override fun onTeamJoined(team: V2NIMTeam?) = Unit
        override fun onTeamInfoUpdated(team: V2NIMTeam?) = Unit
        override fun onTeamMemberJoined(teamMembers: MutableList<V2NIMTeamMember>?) = Unit
        override fun onTeamMemberKicked(
            operatorAccountId: String?,
            teamMembers: MutableList<V2NIMTeamMember>?,
        ) = Unit
        override fun onTeamMemberLeft(teamMembers: MutableList<V2NIMTeamMember>?) = Unit
        override fun onTeamMemberInfoUpdated(teamMembers: MutableList<V2NIMTeamMember>?) = Unit
        override fun onReceiveTeamJoinActionInfo(joinActionInfo: V2NIMTeamJoinActionInfo?) = Unit
    }

    /**
 * Translate SDK callbacks into [ConversationEvent].
     *
 * Making it an inner class instead of an anonymous object is to allow [observeChanges] to only leave the "registration" thing;
 * The repeated "logging + event sending" in each callback is also divided into two private methods to avoid 8 almost identical branches.
     */
    private inner class SdkEventListener : V2NIMLocalConversationListener {

        override fun onSyncStarted() = emitSync(ConversationEvent.SyncStarted, "onSyncStarted")

        override fun onSyncFinished() = emitSync(ConversationEvent.SyncFinished, "onSyncFinished")

        override fun onSyncFailed(error: V2NIMError?) {
            NIMLog.e(TAG, "onSyncFailed: ${error?.code} ${error?.desc}")
            _events.tryEmit(ConversationEvent.SyncFailed(error?.code ?: -1))
        }

        override fun onConversationCreated(conversation: V2NIMLocalConversation?) {
            NIMLog.d(TAG, "onConversationCreated: ${conversation?.conversationId}")
            // The newly created session is directly treated as a "change" and can be merged by the upper layer.
            emitChanged(listOfNotNull(conversation))
        }

        override fun onConversationDeleted(conversationIds: MutableList<String>?) {
            NIMLog.d(TAG, "onConversationDeleted: ${conversationIds?.size}")
            if (!conversationIds.isNullOrEmpty()) {
                _events.tryEmit(ConversationEvent.Deleted(conversationIds.toList()))
            }
        }

        override fun onConversationChanged(conversations: MutableList<V2NIMLocalConversation>?) {
            NIMLog.d(TAG, "onConversationChanged: ${conversations?.size}")
            emitChanged(conversations.orEmpty())
        }

        /**
 * Read time update (multi-end read synchronization).
         *
 * This callback **only gives conversationId** and does not have a session entity, so check it separately from the SDK
 * Then merge that one - checking only one item is much cheaper than re-pulling the entire table.
         */
        override fun onConversationReadTimeUpdated(conversationId: String?, time: Long) {
            NIMLog.d(TAG, "onConversationReadTimeUpdated: $conversationId")
            if (conversationId == null) return
            _events.tryEmit(ConversationEvent.ReadTimeUpdated(conversationId))
        }

        override fun onTotalUnreadCountChanged(count: Int) {
            _events.tryEmit(ConversationEvent.UnreadChanged(count))
        }

        /*Unread subscriptions by filter are not used yet (v4 cuts session grouping)*/
        override fun onUnreadCountChangedByFilter(
            filter: V2NIMLocalConversationFilter?,
            count: Int,
        ) = Unit

        /*Synchronize life cycle events: log + forward*/
        private fun emitSync(event: ConversationEvent, log: String) {
            NIMLog.d(TAG, log)
            _events.tryEmit(event)
        }

        /**
 * Session creation/change - Bring the changed session itself and let the upper layer do **incremental merge**.
         *
 * In the early days, a `Changed` without parameters was sent here, and the upper layer repulsed the first page after receiving it.
 * Question: As long as there is any session change (triggered when a message is received),
 * 100 entries in the entire page must be re-searched + re-mapped + replaced in the entire table.
 * Appears as the list "flashes" and the scroll position may be reset.
         */
        private fun emitChanged(conversations: List<V2NIMLocalConversation>) {
            if (!_events.tryEmit(ConversationEvent.Changed(conversations))) {
                NIMLog.w(TAG, "emitChanged dropped: ${conversations.size} conversations")
            }
        }
    }

    /**
 * Check a single conversation by id.
     *
 * For "read time update": the SDK callback only gives the id and not the session entity.
 * A follow-up check is required to get the latest unread readings. It is much cheaper to check one item than to check the entire list again.
     *
 * Use the synchronous version `getConversation(id)`, which reads the local library and does not use the network.
     *
 * @return Returns null if the session does not exist (such as just deleted)
     */
    fun getConversation(conversationId: String): V2NIMLocalConversation? =
        runCatching { service.getConversation(conversationId).data }.getOrNull()

    /**
 * Is there anyone @ current account (including @everyone) in the unread messages of this group conversation?
     *
 * Align old projects `AitService.parseMessage` / `buildUnreadAitInfo`:
 * Only read unread messages and judge based on the structured accountId of `serverExtension.yxAitMsg`.
 * Scroll forward from the latest page, and stop when you encounter a read message (in reverse order, the latter will only be older).
     *
 * The unread boundary is taken first with `getConversationReadTime` (requires SDKOptions.sessionReadAck = true,
 * Align the old project; otherwise the API returns 191001 misuse). When the query is abnormal, return to unreadCount
 * Take the same number of screenshots from the latest news forward and continue scanning. Failure cannot be directly regarded as "no unread @".
     */
    suspend fun hasUnreadMention(
        conversationId: String,
        selfAccountId: String,
        unreadCount: Int,
    ): Boolean {
        if (selfAccountId.isBlank() || unreadCount <= 0) return false
        val readTime = getConversationReadTime(conversationId)
        if (readTime == null) {
            NIMLog.d(TAG, "read time unavailable, fallback to unreadCount scan: $conversationId")
        }

        // When there is readTime, you can no longer use unreadCount to limit the number of scanned items:
        // Group notifications are not counted in unread messages, but will be inserted after unread messages; when unreadCount=1
        // The latest one may be a notification, and the real @ message will be cut off.
        // Like the old project buildUnreadAitInfo, the boundary only looks at createTime > readTime.
        var remaining = unreadCount
        var anchor = ""
        repeat(MAX_MENTION_SCAN_PAGES) {
            val page = messageService.loadHistory(
                conversationId = conversationId,
                anchorClientId = anchor,
                limit = if (readTime != null) {
                    MENTION_SCAN_PAGE_SIZE
                } else {
                    minOf(MENTION_SCAN_PAGE_SIZE, remaining)
                },
            ) ?: return false
            if (page.messages.isEmpty()) return false
            for (message in page.messages) {
                if (readTime != null && message.createTime <= readTime) return false
                if (message.senderId != selfAccountId &&
                    messageMentionsAccount(message.serverExtension, selfAccountId)
                ) {
                    return true
                }
            }
            if (readTime == null) remaining -= page.messages.size
            if (!page.hasMore || (readTime == null && remaining <= 0)) return false
            val oldest = page.messages.lastOrNull()?.messageClientId ?: return false
            if (oldest == anchor) return false
            anchor = oldest
        }
        return false
    }

    /*Local read time; if the query fails, null is returned to avoid guessing "read or not" as read.*/
    private suspend fun getConversationReadTime(conversationId: String): Long? =
        withTimeoutOrNull(5_000) {
            suspendCancellableCoroutine { cont ->
                service.getConversationReadTime(
                    conversationId,
                    V2NIMSuccessCallback { time ->
                        if (cont.isActive) cont.resume(time ?: 0L)
                    },
                    V2NIMFailureCallback { error ->
                        NIMLog.w(TAG, "getConversationReadTime failed: cid=$conversationId code=${error?.code} desc=${error?.desc}")
                        if (cont.isActive) cont.resume(null)
                    },
                )
            }
        }

    /**
 * Pin/unpin.
     *
 * @param stick true to stick, false to cancel
     */
    suspend fun stickTop(conversationId: String, stick: Boolean): Result<Unit> =
        suspendCancellableCoroutine { cont ->
            service.stickTopConversation(
                conversationId,
                stick,
                { cont.resume(Result.success(Unit)) },
                { error ->
                    cont.resume(
                        Result.failure(ConversationException(error?.code ?: -1, error?.desc)),
                    )
                },
            )
        }

    /**
     * deleteconversation。
     *
 * @param clearMessage true Also clear local messages
     */
    suspend fun delete(conversationId: String, clearMessage: Boolean = true): Result<Unit> =
        suspendCancellableCoroutine { cont ->
            service.deleteConversation(
                conversationId,
                clearMessage,
                { cont.resume(Result.success(Unit)) },
                { error ->
                    cont.resume(
                        Result.failure(ConversationException(error?.code ?: -1, error?.desc)),
                    )
                },
            )
        }

    /** */
    /**
 * Mark the session as read (clear unread).
     *
 * ## Why use `clearUnreadCountByIds` instead of `markConversationRead`
     *
 * Both interfaces in the SDK look like "read", but their semantics are completely different:
     *
 * - `markConversationRead(id, ...)`: Report **read timestamp** (callback returns `Long`),
 * Used for multi-end read synchronization, **will not clear unread reads**
 * - `clearUnreadCountByIds(ids, ...)`: Really clear the unread count, and the list subscript will disappear.
     *
 * I used the former before, so after clicking "Mark Read", the corner mark didn't move at all - the function actually didn't take effect.
 * Here, the read time is first reported (to keep the multi-terminal consistency), and then the unread time is cleared (so that the corner mark disappears).
     */
    suspend fun markRead(conversationId: String): Result<Unit> {
        // The read time is reported first; when the report fails, a failure is returned, and the local unread is not clear, so as to avoid pretending to be a multi-end read success.
        val markResult = suspendCancellableCoroutine<Result<Unit>> { cont ->
            service.markConversationRead(
                conversationId,
                { cont.resume(Result.success(Unit)) },
                { error ->
                    cont.resume(Result.failure(ConversationException(error?.code ?: -1, error?.desc)))
                },
            )
        }
        if (markResult.isFailure) return markResult

        return suspendCancellableCoroutine { cont ->
            service.clearUnreadCountByIds(
                listOf(conversationId),
                { cont.resume(Result.success(Unit)) },
                { error ->
                    cont.resume(
                        Result.failure(ConversationException(error?.code ?: -1, error?.desc)),
                    )
                },
            )
        }
    }

    /**
 * Do not disturb switch.
     *
 * ## Why not use session service?
     *
 * Do not disturb is not a session attribute, it is in `V2NIMSettingService`,
 * Moreover, group chat/individual chat are two sets of interfaces:
     * - group chat：`setTeamMessageMuteMode(teamId, teamType, mode, ...)`
 * - Single chat: `setP2PMessageMuteMode(accountId, mode, ...)`
     *
 * The format of `conversationId` is `p2p|accountId` or `team|teamId`,
 * So here the type and target are separated according to the prefix, and then assigned to the corresponding interface.
     *
 * After success, the SDK will notify you through `onConversationChanged`.
 * The list is refreshed silently accordingly, without the need to change the status locally.
     *
 * @param mute true do not disturb, false cancel
     */
    suspend fun setMute(conversationId: String, mute: Boolean): Result<Unit> {
        // ⚠️ The real format of conversationId is `{account}|{type}|{targetId}`
        // For example `332103880306944|2|63120069516`
        // The format I guessed by pressing `p2p|account` before was completely wrong, causing the prefix to get the account number.
        // All fall into the else branch and fail silently (no response when clicking "Do Not Disturb").
        val (typeValue, targetId) = parseConversationId(conversationId)
            ?: return Result.failure(
                ConversationException(-1, "invalid conversationId: $conversationId"),
            )

        return suspendCancellableCoroutine { cont ->
            val success = V2NIMSuccessCallback<Void> {
                cont.resume(Result.success(Unit))
            }
            val failure = V2NIMFailureCallback { error ->
                cont.resume(
                    Result.failure(ConversationException(error?.code ?: -1, error?.desc)),
                )
            }
            cont.dispatchMute(typeValue, targetId, mute, success, failure)
        }
    }

    /**
 * Dispatch DND requests to corresponding interfaces according to session type.
     *
 * It was extracted because `setMute` is close to the upper limit of the number of lines; the three types of branches only have different parameters.
 * Putting the main logic together makes it more difficult to see clearly "who uses which interface".
     *
 * For the value of type, see `V2NIMConversationType`: 1=P2P / 2=TEAM / 3=SUPER_TEAM
     */
    private fun kotlinx.coroutines.CancellableContinuation<Result<Unit>>.dispatchMute(
        typeValue: Int,
        targetId: String,
        mute: Boolean,
        success: V2NIMSuccessCallback<Void>,
        failure: V2NIMFailureCallback,
    ) {
        val settingService = NIMClient.getService(V2NIMSettingService::class.java)

        when (typeValue) {
            CONVERSATION_TYPE_P2P -> settingService.setP2PMessageMuteMode(
                targetId,
                p2pMuteMode(mute),
                success,
                failure,
            )

            CONVERSATION_TYPE_TEAM -> settingService.setTeamMessageMuteMode(
                targetId,
                V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL,
                teamMuteMode(mute),
                success,
                failure,
            )

            CONVERSATION_TYPE_SUPER_TEAM -> settingService.setTeamMessageMuteMode(
                targetId,
                V2NIMTeamType.V2NIM_TEAM_TYPE_SUPER,
                teamMuteMode(mute),
                success,
                failure,
            )

            else -> resume(
                Result.failure(ConversationException(-1, "unknown conversation type: $typeValue")),
            )
        }
    }

    /**
 * Parse conversationId: `{account}|{type}|{targetId}`.
     *
 * @return null means the format is illegal
     */
    private fun parseConversationId(conversationId: String): Pair<Int, String>? {
        val parts = conversationId.split('|')
        if (parts.size < 3) return null
        val type = parts[1].toIntOrNull() ?: return null
        val targetId = parts[2]
        if (targetId.isEmpty()) return null
        return type to targetId
    }

    /*Boolean → Single chat do not disturb mode*/
    private fun p2pMuteMode(mute: Boolean): V2NIMP2PMessageMuteMode = if (mute) {
        V2NIMP2PMessageMuteMode.V2NIM_P2P_MESSAGE_MUTE_MODE_ON
    } else {
        V2NIMP2PMessageMuteMode.V2NIM_P2P_MESSAGE_MUTE_MODE_OFF
    }

    /*Boolean → Group chat do not disturb mode*/
    private fun teamMuteMode(mute: Boolean): V2NIMTeamMessageMuteMode = if (mute) {
        V2NIMTeamMessageMuteMode.V2NIM_TEAM_MESSAGE_MUTE_MODE_ON
    } else {
        V2NIMTeamMessageMuteMode.V2NIM_TEAM_MESSAGE_MUTE_MODE_OFF
    }

    /*one page of data*/
    data class Page(
        val conversations: List<V2NIMLocalConversation>,
        /*null means no more*/
        val nextOffset: Long?,
    )
}
