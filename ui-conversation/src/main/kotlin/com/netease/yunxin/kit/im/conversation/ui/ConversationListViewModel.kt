/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.message.ConversationType
import com.netease.yunxin.kit.chatcore.message.MentionPayload
import com.netease.yunxin.kit.chatcore.message.MessageEvent
import com.netease.yunxin.kit.chatcore.message.MessageEventBridge
import com.netease.yunxin.kit.chatcore.message.NIMessage
import com.netease.yunxin.kit.chatcore.sdk.LoginState
import com.netease.yunxin.kit.chatcore.sdk.NIMLoginService
import com.netease.yunxin.kit.chatcore.sdk.NIMUserService
import com.netease.yunxin.kit.im.conversation.data.ConversationDataSource
import com.netease.yunxin.kit.im.conversation.data.ConversationEvent
import com.netease.yunxin.kit.im.conversation.data.ConversationException
import com.netease.yunxin.kit.im.conversation.data.ConversationMapper
import com.netease.yunxin.kit.im.conversation.model.ConversationItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import com.netease.nimlib.sdk.v2.conversation.model.V2NIMLocalConversation
import com.netease.nimlib.sdk.v2.conversation.enums.V2NIMConversationType
import com.netease.nimlib.sdk.v2.message.attachment.V2NIMMessageNotificationAttachment
import com.netease.nimlib.sdk.v2.message.enums.V2NIMMessageNotificationType
import com.netease.nimlib.sdk.v2.message.enums.V2NIMMessageType
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.nimlib.sdk.v2.utils.V2NIMConversationIdUtil
import com.netease.yunxin.kit.chatcore.conversation.OnlineStatusService
import com.netease.yunxin.kit.chatcore.sdk.NIMConnectionState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * conversationlist ViewModel。
 *
 * ## Data flow
 *
 * ```
 * ConversationDataSource.loadPage()  ──┐
 * ConversationDataSource.events ──┴──► This ViewModel
 *                                              │ mapping + pagination merge
 *                                              ▼
 *                                      StateFlow<ConversationListState>
 * ```
 *
 * ## Automatic refresh strategy
 *
 * The SDK's session change notifications may be intensive (for example, dozens of messages are synchronized at a time), so:
 *
 * - **First Load**: Go to Loading → Content
 * - **Receive [ConversationEvent.Changed]**: **incremental merge** and then rearrange those items,
 * Do not repulse the entire page (see [applyChanges])
 * - **Received [ConversationEvent.Deleted]**: Remove by id only
 * - **[ConversationEvent.SyncFinished]** received: **First time only** Full page repulse (see onSyncFinished)
 * - **Paging**: only triggered when the user scrolls to the bottom to prevent repeated requests
 */
class ConversationListViewModel(
    private val dataSource: ConversationDataSource = ConversationDataSource(),
) : ViewModel() {

    private companion object {
        const val TAG = "ConversationListVM"
        const val LIB_TAG = "conversation"

        /**
 * Timeout for first load waiting for SDK synchronization.
         *
 * Value consideration: under normal network, the first synchronization is completed within a few hundred milliseconds;
 * Allow 5s for weak network; still try to load after timeout (maybe no synchronization is needed).
 * During this period, the user sees Loading, which is a much better experience than the flash error page.
         */
        const val INITIAL_LOAD_TIMEOUT_MS = 5_000L
    }

    private val _state = MutableStateFlow<ConversationListState>(ConversationListState.Loading)
    val state: StateFlow<ConversationListState> = _state.asStateFlow()

    /*One-time prompt for operation failure/internet disconnection.*/
    private val _operationFailures = Channel<Unit>(Channel.BUFFERED)
    val operationFailures: Flow<Unit> = _operationFailures.receiveAsFlow()

    /**
 * Online status collection. The UI subscribes to it directly to render the green dot.
     *
 * Directly expose the `StateFlow` of the data layer without making a copy:
 * The online status is global, and the four pages must be the same.
     */
    val onlineAccounts: StateFlow<Set<String>> get() = OnlineStatusService.onlineAccounts

    /**
 * Online status of all single chat peers in the subscription list.
     *
 * Group chat is skipped - there is no concept of "online" in the group, and it cannot be displayed even if you subscribe to it.
     */
    private fun subscribeOnlineStatus(items: List<ConversationItem>) {
        val peers = items.mapNotNull { it.peerAccountId.takeIf { id -> id.isNotBlank() } }
        if (peers.isEmpty()) return
        OnlineStatusService.subscribe(peers)
    }

    /*Next page cursor; null means there are no more*/
    private var nextOffset: Long? = 0L

    /*The ongoing homepage loading task is used to cancel repeated requests.*/
    private var loadJob: Job? = null

    /*Ongoing paging tasks; refresh, account switching, and logout must be canceled.*/
    private var pageJob: Job? = null

    /*Generations are requested; asynchronous results from any old generations cannot be written back to the current list.*/
    private var requestGeneration = 0L

    /*The group conversation id of "@me in unread messages" has been confirmed.*/
    private val mentionedConversationIds = mutableSetOf<String>()

    /*Ongoing @ scanning tasks for each group session, canceling old tasks when changes occur.*/
    private val mentionJobs = mutableMapOf<String, Job>()

    /*Whether it has been loaded successfully once (deciding whether to display an error page or keep the old data when an error occurs)*/
    private var hasLoadedOnce = false

    /*Load the task for the first time (waiting for the SDK to be synchronized and ready), only start once*/
    private var initialLoadJob: Job? = null

    /*Whether the first load has already started to prevent duplication*/
    @Volatile
    private var initialLoadTriggered = false

    /**
 * Whether the first synchronization has been consumed.
     *
 * Used to distinguish "full synchronization for the first login" and "incremental synchronization after the App returns to the foreground":
 * The former requires re-pulling the entire page (the local library has just been filled), while the latter's local library has been incrementally updated.
 * Pulling it again will only cause the list to flash in vain.
     */
    @Volatile
    private var firstSyncConsumed = false

    init {
        dataSource.observeChanges()
        observeLoginState()
        observeConnectionRecovery()
        observeEvents()
        observeMentionEvents()
        // ⚠️ You cannot send a request immediately when loading for the first time.
        //
        // Actual test phenomenon: When entering the session page, "Loading failed / code=190001 internal error / Click to try again" flashes.
        // It will take a few seconds to restore itself to the list.
        //
        // Root cause: `refresh()` is executed immediately when the ViewModel is constructed, in the local session of the SDK
        // **Synchronization is not completed yet**, `getConversationList()` will return internal error.
        // Later, the `SyncFinished` event triggers `silentRefresh()` to actually get the data.
        //
        // Correct approach: Wait for the first SDK synchronization to complete before sending the first request.
        // Keep the Loading state until synchronization is complete - this is what the user should see as "Loading".
        // At the same time, set a timeout: in case the synchronization event is not received (for example, if you are logged in and do not need to synchronize),
        // It also needs to be able to be loaded.
        startInitialLoad()
    }

    /**
 * First loading: Wait for the SDK to be synchronized before pulling it, and keep Loading during this period.
     *
 * There are two trigger paths, whoever comes first will go:
 * 1. Receive `SyncFinished` → Load immediately
 * 2. Timeout [INITIAL_LOAD_TIMEOUT_MS] → Back-loading
     *
 * Both are executed only once (use [initialLoadTriggered] to prevent duplicates).
     */
    private fun startInitialLoad() {
        if (initialLoadTriggered) return
        initialLoadTriggered = true
        initialLoadJob = viewModelScope.launch {
            val synced = withTimeoutOrNull(INITIAL_LOAD_TIMEOUT_MS) {
                // Wait for the first SyncFinished
                dataSource.events
                    .filterIsInstance<ConversationEvent.SyncFinished>()
                    .first()
            }
            if (synced == null) {
                NIMLog.w(
                    TAG, "initial load: no SyncFinished within ${INITIAL_LOAD_TIMEOUT_MS}ms, load anyway",
                )
            } else {
                NIMLog.d(TAG, "initial load: SyncFinished received, loading")
            }
            // The status is still Loading (initialization value), data is pulled directly here
            loadFirstPage(showLoading = false)
        }
    }

    /*Clear the page status when the account logs out to prevent the ViewModel reused by Activity from continuing to display the old account session.*/
    private fun observeLoginState() {
        var loggedInAccount: String? = null
        viewModelScope.launch {
            NIMLoginService.state.collect { state ->
                if (state is LoginState.LoggedIn) {
                    if (loggedInAccount != state.account) {
                        loggedInAccount = state.account
                        resetForAccountSwitch()
                        startInitialLoad()
                    }
                    return@collect
                }
                loggedInAccount = null
                resetForAccountSwitch()
                mentionJobs.values.forEach { it.cancel() }
                mentionJobs.clear()
                mentionedConversationIds.clear()
                nextOffset = 0L
                hasLoadedOnce = false
                initialLoadTriggered = false
                firstSyncConsumed = false
                initialLoadJob = null
                _state.value = ConversationListState.Loading
            }
        }
    }

    /*Reset account-related loading tasks, paging status, and asynchronous result generation.*/
    private fun resetForAccountSwitch() {
        requestGeneration += 1
        loadJob?.cancel()
        pageJob?.cancel()
        initialLoadJob?.cancel()
        loadJob = null
        pageJob = null
        initialLoadJob = null
        nextOffset = 0L
        hasLoadedOnce = false
        initialLoadTriggered = false
        firstSyncConsumed = false
        _state.value = ConversationListState.Loading
    }

    /**
 * Silently and asynchronously refresh the session list after the network is disconnected and restored.
     *
 * The page itself is not destroyed, normal SDK Changed events continue to incrementally update; only when the connection is restored from disconnection
 * Just make up one local session database query. The current list is retained during the query, and replaced after success. If it fails, the old data will be retained.
     */
    private fun observeConnectionRecovery() {
        var wasConnected = NIMConnectionState.isConnected.value
        viewModelScope.launch {
            NIMConnectionState.isConnected.collect { connected ->
                val recovered = !wasConnected && connected
                wasConnected = connected
                if (recovered && currentLoggedInAccount() != null) {
                    if (hasLoadedOnce) {
                        silentRefresh()
                    } else {
                        loadFirstPage(showLoading = false)
                    }
                }
            }
        }
    }

    /**
 * Subscribe to session changes.
     *
 * ## Why no longer "repulse the entire page when receiving an event"
     *
 * In the early days, `Changed` always used `silentRefresh()`, that is, reloadPage(offset=0)`.
 * Problem: `onConversationChanged` will be triggered when receiving any message, so there are 100 messages in the whole page
 * It is necessary to re-check the database + re-map + replace the entire table. The manifestation is that the list frequently "flashes".
 * The scroll position may also be interrupted.
     *
 * Now follow the idea of ​​the old project `ConversationViewModel.onConversationChanged`:
 * **Events with changed sessions, only replace these items and then rearrange**.
 * Only [ConversationEvent.SyncFinished] (the first login pulls the full amount) will the entire page be repulsed.
     */
    private fun observeEvents() {
        viewModelScope.launch {
            dataSource.events.collect { event ->
                when (event) {
                    is ConversationEvent.Changed -> applyChanges(event.conversations)

                    is ConversationEvent.Deleted -> removeConversations(event.conversationIds)

                    is ConversationEvent.ReadTimeUpdated -> onReadTimeUpdated(event.conversationId)

                    // ⚠️ After synchronization is completed, the entire page will be repulsed only for the first time**.
                    //
                    // The SDK will do another incremental synchronization and concurrent onSyncFinished when the app returns to the foreground.
                    // In the early days, there was unconditional silentRefresh(), which resulted in "the front and back lists are refreshed once".
                    // The display shows that the list flashes white and the scroll position is lost.
                    //
                    // Current caliber (aligned with old projects + user requirements):
                    // - First synchronization → full page re-pull (the local library has just been filled)
                    // - Subsequent syncs → do nothing. Incremental changes have been changed by Changed / Deleted
                    // The events have been updated one by one, and the local database is accurate.
                    // - Disconnect and reconnect/log in again → the new ViewModel will be used or resynchronized.
                    // By then firstSyncConsumed has been reset and will still be refreshed
                    // Both synchronization completion signals are connected (the caliber is aligned with the old project):
                    // - SyncFinished：conversationdatasynchronization completed
                    // - MainDataSynced: Main data synchronization completed (old project loginDetailListener)
                    // Whoever arrives first will trigger the first load, and those who arrive later will be deduplicated.
                    is ConversationEvent.SyncFinished -> onSyncCompleted()
                    is ConversationEvent.MainDataSynced -> onSyncCompleted()

                    is ConversationEvent.UnreadChanged -> updateTotalUnread(event.total)

                    is ConversationEvent.TeamEnded -> onTeamEnded(event.teamId, event.teamType)

                    // Sync start/failure does not require interface response: keep old data on failure
                    else -> Unit
                }
            }
        }
    }

    /**
 * The processing is completed synchronously (the caliber is aligned with the old project).
     *
 * ## How to do old projects
     *
 * `ConversationViewModel` has two trigger points, and the behavior is full page reload:
     * 1. `loginDetailListener.onDataSync(MAIN, COMPLETED)` → `getConversationData()`
     * 2. `conversationListener.onSyncFinished()` → `getConversationData()`
     *
 * And `getConversationData()` → `getConversationByPage(0)` contains `hasStart`
 * Do **concurrent deduplication** (if it is being pulled, it will not be sent a second time). The old project does not have additional front and back refresh logic.
     *
 * So the strategy here is the same as the old project: **Both signals are received, and whoever arrives first triggers it**,
 * The last one relies on [firstSyncConsumed] to remove duplicates (equivalent to the effect of `hasStart` in the old project).
     *
 * ## How to ensure that "the front and backends are not refreshed"?
     *
 * The old project will not be re-pulled just because it switches to front-end and back-end because of its `getConversationData()`
 * Only called in synchronization completion callback. The SDK will not go through the complete process again when the app returns to the foreground.
 * Master data sync** (that's just incremental), so `onSyncFinished` doesn't fire repeatedly.
     *
 * Previously, this project saw "white flashing of front and backend lists" because of `onSyncFinished`
 * It is unconditionally regarded as "the whole page should be repulsed"; after adding [firstSyncConsumed] to judge,
 * Any subsequent synchronization completion will not clear the rebuild list.
     *
 * It will still be refreshed after disconnecting and reconnecting / logging in again: it is the new ViewModel or the real master data synchronization at that time.
 * [firstSyncConsumed] has been reset.
     */
    private fun onSyncCompleted() {
        if (!firstSyncConsumed) {
            firstSyncConsumed = true
            silentRefresh()
            return
        }
        // Subsequent synchronization (foreground recovery/disconnection and reconnection) may cause offline messages to be dropped into the library and not go through onReceiveMessages.
        // Full refresh will not occur (scrolling will be interrupted), and an @ scan will be performed at this time.
        (state.value as? ConversationListState.Content)?.items?.let { items ->
            syncMentions(items, pruneStale = true)
        }
    }

    /**
 * Incremental merging: Replace only the changed items and then rearrange them as a whole.
     *
 * ## Why rearrange?
     *
 * Conversations that receive new messages are pinned to the top of the list; pinning/unpinning will also change the position.
 * Without rearrangement, new messages will remain in their original location and will not be visible to users.
     *
 * The reordering rules are consistent with the SDK's session ordering:
 * 1. Top priority
 * 2. Within the same group, order in descending order of the last message time
     */
    private fun applyChanges(conversations: List<V2NIMLocalConversation>) {
        if (conversations.isEmpty()) return

        val current = _state.value as? ConversationListState.Content
        if (current == null) {
            // When the first query result is empty, the status is Empty, but the SDK will continue to call back to create a new session.
            // Returning directly will swallow this event, causing new sessions to appear only after manual refresh.
            // When the first load is not completed, it is converged by loadFirstPage; when it is completed and empty, a home page query is added.
            if (hasLoadedOnce) {
                silentRefresh()
            }
            return
        }
        val account = NIMUserService.currentAccountId()

        // Replace by id with LinkedHashMap order preserving + O(1)
        val merged = LinkedHashMap<String, ConversationItem>(current.items.size + conversations.size)
        current.items.forEach { merged[it.conversationId] = it }
        conversations.forEach { conv ->
            val isDismissTeamMessage = isDismissTeamMessage(conv)
            if (isDismissTeamMessage) {
                // The old project first deletes the group disbandment/active group withdrawal session in the session change callback, and then submits the remaining changes.
                merged.remove(conv.conversationId.orEmpty())
                clearMention(conv.conversationId.orEmpty())
                viewModelScope.launch { dataSource.delete(conv.conversationId.orEmpty()) }
                return@forEach
            }
            val item = ConversationMapper.toItem(conv, account).copy(
                hasUnreadMention = conv.conversationId.orEmpty() in mentionedConversationIds,
            )
            merged[item.conversationId] = item
        }

        val items = merged.values.sortedWith(SESSION_ORDER)
        _state.value = current.copy(
            items = items,
            totalUnread = items.sumOf { it.unreadCount },
        )
        subscribeOnlineStatus(items)
        val changedIds = conversations.mapNotNull { it.conversationId }.toSet()
        items.filter { it.conversationId in changedIds && it.unreadCount <= 0 }
            .forEach { clearMention(it.conversationId) }
    }

    /**
 * The equivalent judgment of `ConversationUtils.isDismissTeamMsg()` in the old project:
 * The group notification is disbanded, or the current account is someone who has actively left the group. After the hit, the session changes and the session is deleted directly.
     */
    private fun isDismissTeamMessage(conversation: V2NIMLocalConversation): Boolean {
        val lastMessage = conversation.lastMessage ?: return false
        if (lastMessage.messageType != V2NIMMessageType.V2NIM_MESSAGE_TYPE_NOTIFICATION) {
            return false
        }
        val attachment = lastMessage.attachment as? V2NIMMessageNotificationAttachment
            ?: return false
        return when (attachment.type) {
            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_TEAM_DISMISS,
            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_SUPER_TEAM_DISMISS,
            -> true
            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_TEAM_LAVE,
            V2NIMMessageNotificationType.V2NIM_MESSAGE_NOTIFICATION_TYPE_SUPER_TEAM_LAVE,
            -> lastMessage.messageRefer?.senderId == NIMUserService.currentAccountId()
            else -> false
        }
    }

    private fun removeConversations(conversationIds: List<String>) {
        if (conversationIds.isEmpty()) return
        conversationIds.forEach(::clearMention)

        val current = _state.value as? ConversationListState.Content ?: return
        val removed = conversationIds.toSet()
        val items = current.items.filterNot { it.conversationId in removed }

        _state.value = if (items.isEmpty()) {
            ConversationListState.Empty
        } else {
            current.copy(
                items = items,
                totalUnread = items.sumOf { it.unreadCount },
            )
        }
    }

    /**
 * Read time update: SDK only gives ID, check which one and then merge.
     *
 * If it can't be found (the session has been deleted), just pretend it didn't happen.
     */
    private fun onReadTimeUpdated(conversationId: String) {
        clearMention(conversationId)
        val conversation = dataSource.getConversation(conversationId) ?: return
        applyChanges(listOf(conversation))
    }

    /**
 * Group disbanded/kicked/actively exited: Delete the corresponding group session and old projects
 * `ConversationViewModel.teamListener` behaves consistently.
     */
    private fun onTeamEnded(teamId: String, teamType: V2NIMTeamType?) {
        val conversationType = when (teamType) {
            V2NIMTeamType.V2NIM_TEAM_TYPE_SUPER -> V2NIMConversationType.V2NIM_CONVERSATION_TYPE_SUPER_TEAM
            else -> V2NIMConversationType.V2NIM_CONVERSATION_TYPE_TEAM
        }
        val conversationId = runCatching {
            V2NIMConversationIdUtil.conversationId(teamId, conversationType)
        }.getOrNull() ?: return
        clearMention(conversationId)
        viewModelScope.launch {
            if (dataSource.delete(conversationId).isSuccess) {
                removeConversations(listOf(conversationId))
            }
        }
    }

    /**
 * First load/manual refresh.
     *
 * The status will be set to Loading first (except when there is already data), and then the first page will be pulled.
     */
    fun refresh() {
        loadFirstPage(showLoading = true)
    }

    /**
 * Pull the first page.
     *
 * @param showLoading Whether to switch to Loading state before requesting.
 * There is no need to flash Loading again when loading for the first time (waiting for synchronization to be completed); switching it when manually clicking "Retry" is more in line with expectations.
     */
    private fun loadFirstPage(showLoading: Boolean) {
        loadJob?.cancel()
        pageJob?.cancel()
        clearPagingLoading()
        val accountAtStart = currentLoggedInAccount() ?: return
        val generationAtStart = ++requestGeneration
        loadJob = viewModelScope.launch {
            val current = _state.value
            if (showLoading && current !is ConversationListState.Content) {
                _state.value = ConversationListState.Loading
            }

            nextOffset = 0L
            val result = dataSource.loadPage(offset = 0L)

            if (!isCurrentRequest(accountAtStart, generationAtStart)) return@launch
            result.fold(
                onSuccess = { page ->
                    if (!isCurrentRequest(accountAtStart, generationAtStart)) return@fold
                    hasLoadedOnce = true
                    nextOffset = page.nextOffset
                    val items = mapItems(page.conversations)

                    // Subscribe to the online status of these single chat peers.
                    //
                    // Align the old project `ConversationViewModel.subscribeConversationStatus()`:
                    // After the list is loaded, subscribe the targetId of all **P2P** sessions at once.
                    //
                    // Why put it in "loading complete" instead of "when each row is rendered":
                    // Subscription is a network request, and row-by-row subscription will generate N requests;
                    // Subscribing in batches once (in batches of 100 within the SDK) is much cheaper.
                    subscribeOnlineStatus(items)

                    _state.value = if (items.isEmpty()) {
                        ConversationListState.Empty
                    } else {
                        ConversationListState.Content(
                            items = items,
                            hasMore = page.nextOffset != null,
                            totalUnread = items.sumOf { it.unreadCount },
                        )
                    }
                    syncMentions(items, pruneStale = true)
                },
                onFailure = { e ->
                    // First failure → error page; fail if data already exists → keep old data
                    if (!hasLoadedOnce) {
                        val code = (e as? ConversationException)?.code ?: -1
                        NIMLog.e(TAG, "loadFirstPage failed: code=$code, desc=${e.message}")
                        _state.value = ConversationListState.Error(
                            code = code,
                            message = e.message,
                        )
                    }
                },
            )
        }
    }

    private fun currentLoggedInAccount(): String? =
        (NIMLoginService.state.value as? LoginState.LoggedIn)?.account

    private fun isCurrentRequest(account: String, generation: Long): Boolean =
        generation == requestGeneration && account == currentLoggedInAccount()

    private fun clearPagingLoading() {
        val current = _state.value as? ConversationListState.Content ?: return
        if (current.loadingMore) {
            _state.value = current.copy(loadingMore = false)
        }
    }

    /**
 * Silent refresh: Do not display Loading, and replace it as a whole after success.
     *
 * Used for automatic refresh of "session changes".
     */
    private fun silentRefresh() {
        // Don't intervene before the first load is completed: `loadJob` is shared by both.
        // Here cancel will interrupt the first loading, making the "waiting for synchronization" strategy useless.
        // And it will overwrite the state with the first load (the phenomenon is that the list appears first and then jumps again).
        // The first load itself will pull the latest data, no need to refresh again.
        if (!hasLoadedOnce) return

        loadJob?.cancel()
        pageJob?.cancel()
        clearPagingLoading()
        val accountAtStart = currentLoggedInAccount() ?: return
        val generationAtStart = ++requestGeneration
        loadJob = viewModelScope.launch {
            val result = dataSource.loadPage(offset = 0L)
            if (!isCurrentRequest(accountAtStart, generationAtStart)) return@launch
            result.onSuccess { page ->
                if (!isCurrentRequest(accountAtStart, generationAtStart)) return@onSuccess
                hasLoadedOnce = true
                nextOffset = page.nextOffset
                val items = mapItems(page.conversations)
                _state.value = if (items.isEmpty()) {
                    ConversationListState.Empty
                } else {
                    ConversationListState.Content(
                        items = items,
                        hasMore = page.nextOffset != null,
                        totalUnread = items.sumOf { it.unreadCount },
                    )
                }
                subscribeOnlineStatus(items)
                syncMentions(items, pruneStale = true)
            }
            // Do nothing on failure - keep the current list
        }
    }

    /**
 * Load next page.
     *
 * Only really requested when [ConversationListState.Content] and `hasMore && !loadingMore`,
 * Prevent repeated triggering when scrolling to the bottom.
     */
    fun loadMore() {
        val current = _state.value
        if (current !is ConversationListState.Content) return
        if (!current.hasMore || current.loadingMore || pageJob?.isActive == true) return

        val offset = nextOffset ?: return
        val accountAtStart = currentLoggedInAccount() ?: return
        val generationAtStart = requestGeneration
        _state.value = current.copy(loadingMore = true)
        pageJob = viewModelScope.launch {
            val result = dataSource.loadPage(offset = offset)
            if (!isCurrentRequest(accountAtStart, generationAtStart)) return@launch
            result.fold(
                onSuccess = { page ->
                    if (!isCurrentRequest(accountAtStart, generationAtStart)) return@fold
                    nextOffset = page.nextOffset
                    val more = mapItems(page.conversations)
                    val merged = _state.value
                    if (merged is ConversationListState.Content) {
                        val byId = LinkedHashMap<String, ConversationItem>(merged.items.size + more.size)
                        merged.items.forEach { byId[it.conversationId] = it }
                        more.forEach { byId[it.conversationId] = it }
                        val items = byId.values.sortedWith(SESSION_ORDER)
                        _state.value = merged.copy(
                            items = items,
                            hasMore = page.nextOffset != null,
                            loadingMore = false,
                            totalUnread = items.sumOf { it.unreadCount },
                        )
                        subscribeOnlineStatus(more)
                        syncMentions(more)
                    }
                },
                onFailure = {
                    if (!isCurrentRequest(accountAtStart, generationAtStart)) return@fold
                    // Pagination failed: Stop loading but keep hasMore, user can try again
                    val cur = _state.value
                    if (cur is ConversationListState.Content) {
                        _state.value = cur.copy(loadingMore = false)
                    }
                },
            )
        }
    }

    /*Update total unreads (from SDK notification, more accurate than local accumulation)*/
    private fun updateTotalUnread(total: Int) {
        val cur = _state.value
        if (cur is ConversationListState.Content) {
            _state.value = cur.copy(totalUnread = total)
        }
    }

    /**
 * SDK Model → UI Model.
     *
 * Re-read the current account every time: the account may change due to re-login, and the cache will be lost.
     */
    private fun mapItems(
        conversations: List<V2NIMLocalConversation>,
    ): List<ConversationItem> {
        val account = NIMUserService.currentAccountId()
        return conversations.map {
            ConversationMapper.toItem(it, account).copy(
                hasUnreadMention = it.conversationId.orEmpty() in mentionedConversationIds,
            )
        }
    }

    // ----Session operation (next step to menu button)----

    /*Pin/unpin*/
    fun stickTop(conversationId: String, stick: Boolean) {
        if (!NIMConnectionState.isConnected.value) {
            _operationFailures.trySend(Unit)
            return
        }
        viewModelScope.launch {
            if (dataSource.stickTop(conversationId, stick).isFailure) {
                _operationFailures.trySend(Unit)
            }
            // Do not manually change local data: the SDK will notify you through onConversationChanged and refresh silently
        }
    }

    /** deleteconversation */
    fun delete(conversationId: String) {
        if (!NIMConnectionState.isConnected.value) {
            _operationFailures.trySend(Unit)
            return
        }
        viewModelScope.launch {
            if (dataSource.delete(conversationId).isFailure) {
                _operationFailures.trySend(Unit)
            }
        }
    }

    /**
 * Mark read (clear unread).
     *
 * ## Why should we actively update here?
     *
 * Pin/Do Not Disturb/Delete will cause the SDK to push `onConversationChanged`, and the listener will automatically connect.
 * But `clearUnreadCountByIds` only changes the unread count, and is not guaranteed to trigger session change notification.
 * According to the actual test, "it has been cleared but the corner mark is still there" will appear when pushing.
 * Therefore, after success here, we will actively retrieve this item and merge it into the list to ensure that the UI is consistent with the data.
     *
 * Be careful not to use `silentRefresh()` - that will reload the entire page and flash when the user is viewing the list.
     */
    fun markRead(conversationId: String) {
        viewModelScope.launch {
            dataSource.markRead(conversationId).onSuccess {
                onReadTimeUpdated(conversationId)
            }
        }
    }

    /**
 * Do not disturb switch.
     *
 * The same does not change the data locally: `V2NIMSettingService` is set successfully.
 * The SDK will push `onConversationChanged` and refresh silently.
     */
    fun setMute(conversationId: String, mute: Boolean) {
        if (!NIMConnectionState.isConnected.value) {
            _operationFailures.trySend(Unit)
            return
        }
        viewModelScope.launch {
            if (dataSource.setMute(conversationId, mute).isFailure) {
                _operationFailures.trySend(Unit)
            }
        }
    }

    /*After refreshing the entire page: clear the inactive @ status and rescan all current group conversations.*/
    private fun syncMentions(
        items: List<ConversationItem>,
        pruneStale: Boolean = false,
    ) {
        if (pruneStale) {
            val activeIds = items
                .filter { !it.isP2P && it.unreadCount > 0 }
                .map { it.conversationId }
                .toSet()
            mentionedConversationIds.filterNot { it in activeIds }.forEach(::clearMention)
        }
        items.forEach(::refreshMentionFor)
    }

    /*Recalculate the @ status when the group session changes; cancel the last unfinished scan of the session.*/
    private fun refreshMentionFor(item: ConversationItem) {
        mentionJobs.remove(item.conversationId)?.cancel()
        if (item.isP2P || item.unreadCount <= 0) {
            clearMention(item.conversationId)
            return
        }
        val selfId = NIMUserService.currentAccountId().orEmpty()
        if (selfId.isBlank()) return
        val expectedUnread = item.unreadCount
        mentionJobs[item.conversationId] = viewModelScope.launch {
            val has = dataSource.hasUnreadMention(item.conversationId, selfId, expectedUnread)
            val current = (_state.value as? ConversationListState.Content)
                ?.items
                ?.firstOrNull { it.conversationId == item.conversationId }
                ?: return@launch
            if (current.unreadCount != expectedUnread) return@launch
            setMention(item.conversationId, has)
        }
    }

    /**
 * The @ status event of real-time messages is no longer scanned back to the database for every session change.
     *
 * The old project AitService also monitors messages and parses yxAitMsg; only first load/full refresh
 * You only need to scan the unread messages from history. In this way, every new message in the active group will not be triggered.
 * The expensive link of "checking read time + checking unread history".
     */
    private fun observeMentionEvents() {
        viewModelScope.launch {
            MessageEventBridge.events.collect { event ->
                when (event) {
                    is MessageEvent.Received -> onMentionMessages(event.messages)
                    is MessageEvent.Revoked -> clearMention(event.conversationId)
                    is MessageEvent.Deleted -> clearMention(event.conversationId)
                    else -> Unit
                }
            }
        }
    }

    private fun onMentionMessages(messages: List<NIMessage>) {
        val selfId = NIMUserService.currentAccountId().orEmpty()
        if (selfId.isBlank()) return
        messages.forEach { message ->
            if (message.isSelf || message.conversationType != ConversationType.TEAM) return@forEach
            val text = message.content as? Content.Text ?: return@forEach
            if (text.mentions.any {
                    it.accountId == selfId || it.accountId == MentionPayload.ACCOUNT_ALL
                }
            ) {
                setMention(message.conversationId, true)
            }
        }
    }

    private fun clearMention(conversationId: String) {
        mentionJobs.remove(conversationId)?.cancel()
        setMention(conversationId, false)
    }

    private fun setMention(conversationId: String, has: Boolean) {
        if (has) {
            mentionedConversationIds.add(conversationId)
        } else {
            mentionedConversationIds.remove(conversationId)
        }
        val current = _state.value as? ConversationListState.Content ?: return
        val target = current.items.firstOrNull { it.conversationId == conversationId } ?: return
        if (target.hasUnreadMention == has) return
        _state.value = current.copy(
            items = current.items.map {
                if (it.conversationId == conversationId) it.copy(hasUnreadMention = has) else it
            },
        )
    }

    override fun onCleared() {
        mentionJobs.values.forEach { it.cancel() }
        mentionJobs.clear()
        dataSource.release()
        super.onCleared()
    }
}
