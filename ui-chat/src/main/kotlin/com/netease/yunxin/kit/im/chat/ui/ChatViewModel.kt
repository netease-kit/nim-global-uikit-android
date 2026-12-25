/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.chatcore.util.NIMStorageUtils
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.netease.nimlib.sdk.v2.message.V2NIMMessageQuickComment
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.chatcore.message.ReactionService
import com.netease.yunxin.kit.chatcore.message.ReactionLedgerStatus
import com.netease.yunxin.kit.chatcore.message.RawReactionContribution
import com.netease.yunxin.kit.chatcore.message.ReactionResolver
import com.netease.yunxin.kit.chatcore.message.ReactionLedgerProjector
import com.netease.yunxin.kit.chatcore.message.ReactionMessageRefer
import com.netease.yunxin.kit.chatcore.message.ReactionMutationCoordinator
import com.netease.yunxin.kit.chatcore.message.RawReactionKey
import com.netease.yunxin.kit.chatcore.message.UnicodeEmojiCatalog
import com.netease.nimlib.sdk.v2.message.V2NIMMessage
import com.netease.yunxin.kit.chatcore.message.ReadReceiptService
import com.netease.yunxin.kit.chatcore.message.SenderResolver
import com.netease.yunxin.kit.chatcore.i18n.LocaleController
import com.netease.yunxin.kit.chatcore.message.ConversationType
import com.netease.yunxin.kit.chatcore.message.QuoteResolver
import com.netease.yunxin.kit.chatcore.message.QuotedMessage
import com.netease.yunxin.kit.chatcore.message.QuotedMediaPreview
import com.netease.yunxin.kit.chatcore.message.plainTextOf
import com.netease.yunxin.kit.chatcore.message.summaryKindOf
import com.netease.yunxin.kit.chatcore.message.MessageEvent
import com.netease.yunxin.kit.chatcore.message.MessageEventBridge
import com.netease.yunxin.kit.chatcore.message.MessageGrouper
import com.netease.yunxin.kit.chatcore.message.MessageMapper
import com.netease.yunxin.kit.chatcore.message.MessageActionsService
import com.netease.yunxin.kit.chatcore.message.MarkedMessageService
import com.netease.yunxin.kit.chatcore.message.MessageAttachmentService
import com.netease.yunxin.kit.chatcore.message.MessageService
import com.netease.yunxin.kit.chatcore.message.MessageStore
import com.netease.yunxin.kit.chatcore.message.RevokeResult
import com.netease.yunxin.kit.chatcore.message.MessageTimeFormatter
import com.netease.yunxin.kit.im.chat.ui.common.NIMMessageTimeDisplay
import com.netease.yunxin.kit.chatcore.message.NIMessage
import com.netease.yunxin.kit.chatcore.sdk.LoginState
import com.netease.yunxin.kit.chatcore.sdk.NIMLoginService
import com.netease.yunxin.kit.chatcore.sdk.NIMUserService
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.message.ConversationTypeResolver
import com.netease.yunxin.kit.chatcore.message.MessageStatus
import com.netease.yunxin.kit.chatcore.audio.AudioPlayer
import com.netease.yunxin.kit.chatcore.audio.AudioRecorder
import com.netease.yunxin.kit.im.chat.ui.composer.RecordState
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.receiveAsFlow
import android.os.SystemClock
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.graphics.BitmapFactory
import java.io.File
import java.util.Collections
import androidx.compose.ui.geometry.Rect
import com.netease.yunxin.kit.chatcore.team.NIMTeamMemberCache
import com.netease.yunxin.kit.chatcore.sdk.NIMConnectionState
import com.netease.yunxin.kit.chatcore.conversation.ConversationTitleResolver
import com.netease.yunxin.kit.im.chat.ui.forward.ForwardResult
import com.netease.nimlib.sdk.v2.message.V2NIMMessageQuickCommentNotification
import com.netease.nimlib.sdk.v2.message.enums.V2NIMMessageQuickCommentType
import com.netease.nimlib.sdk.v2.message.V2NIMMessageRefer
import com.netease.yunxin.kit.chatcore.conversation.ConversationReadService
import com.netease.yunxin.kit.chatcore.conversation.OnlineStatusService
import com.netease.nimlib.sdk.v2.utils.V2NIMConversationIdUtil
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import com.netease.yunxin.kit.chatcore.message.AitDraft
import androidx.compose.ui.text.input.TextFieldValue
import com.netease.yunxin.kit.chatcore.message.AitMember

/**
 * ViewModel for chat page.
 *
 * ## Data flow
 *
 * ```
 * MessageService (SDK call)
 *        ↓ mapping
 * MessageStore (memory message table, StateFlow<List<NIMessage>>)
 *        ↓ Assembly (time separation + grouping)
 * ChatUiState.items(List<ListItem>)
 *        ↓
 * ChatScreen
 * ```
 *
 * ## Why are there two instances [store] / [service] in ViewModel?
 *
 * They are all stateless tool classes (Store's state is a static singleton table),
 * The overhead of creating each ViewModel instance is negligible.
 * The advantage is that **no injection is required** - there is no DI container in the demo, and injection will increase complexity.
 *
 * ⚠️ Only this file in the `:ui-chat` module is allowed to reference SDK related things (indirectly through chatcore).
 * According to architecture document rule 1, the SDK type is not allowed to appear in Composable.
 *
 * @param conversationId conversation id, the format is generated by demo (`xxx|type|yyy`)
 */
class ChatViewModel(
    application: Application,
    private val conversationId: String,
    /** Header column title. Display the second half of the session id when empty (avoid blank header bar)*/
    private val titleHint: String = "",
    /** Header avatar*/
    private val avatarHint: String = "",
    /** When a new group has not yet established a local session, the group chat type is explicitly provided by the router.*/
    private val teamHint: Boolean = false,
) : AndroidViewModel(application) {

    private val service = MessageService()

    /**
     * Session read/unread operations.
     *
     * Separate from [service]: the one that manages **messages** (pull/send/withdraw),
     * This manages **session** (marks it as read, takes over the current session).
     */
    private val readService = ConversationReadService()

    /**
     * Online account collection (global). UI direct subscription.
     *
     * Separate from ConversationReadService: which tube has been read,
     * This read-only online state does not involve session writes.
     */
    val onlineAccounts: StateFlow<Set<String>> get() = OnlineStatusService.onlineAccounts

    /**
     * Single chat with the peer account. The group chat is an empty string.
     *
     * Use SDK's `conversationTargetId` instead of manually splitting the id string
     * (For the problem of manually disassembling the wrong section, see C1211-03).
     */
    /**
     * Whether the peer is online.
     *
     * The current online collection is passed in by the UI (the UI is subscribed from [onlineAccounts]),
     * In this way, the judgment logic is only written in one place in the VM, and the screen remains streamlined.
     */
    fun isPeerOnline(currentOnline: Set<String>): Boolean =
        peerAccountId.isNotBlank() && peerAccountId in currentOnline

    private val peerAccountId: String by lazy {
        if (conversationType != ConversationType.P2P) {
            ""
        } else {
            runCatching {
                V2NIMConversationIdUtil.conversationTargetId(conversationId)
            }.getOrNull().orEmpty()
        }
    }

    /**
     * Mark/translate this type of "lightweight action for a single message".
     *
     * Separated from [service] because of different responsibilities: the one that manages message flow (loading/sending/withdrawing),
     * Additional operations on messages already exist for this pipe. The data layer is also two classes.
     */
    private val actions = MessageActionsService()

    /**
     * Mark list query.
     *
     * Separate from [actions]: the one that controls "mark/cancel a message",
     * This tube "checks what has been marked in the entire session". The query path is completely different.
     */
    private val markedService = MarkedMessageService()

    /**
     * Read receipt query (single chat timestamp + group chat number).
     *
     * Separate from [service]: that one manages the message flow, and this one manages "where to read."
     */
    private val receiptService = ReadReceiptService()

    /**
     * The server confirms the clientId set in Mark state.
     *
     * ## Why should we leave a copy in ViewModel?
     *
     * [MessageStore.applyMarkedSet] only changes the mark for messages that **exist** at that time.
     * But this timing is not guaranteed:
     * ```
     * t1 syncMarkedMessages() makes a request
     * t2 New message arrives → handleReceived → insert into store (isMarked = false)
     * t3 request returns → applyMarkedSet changes the batch after t2
     * ```
     * The opposite is also true: if the request returns first and the message arrives later, that message will not be marked.
     *
     * Leave a collection, `rebuildItems` will add the message "not yet marked but in the collection" every time it is rebuilt.
     * Convergence the timing problem into an idempotent operation.
     *
     * Only in memory, destroyed with ViewModel - re-pulled by [syncMarkedMessages] after restart.
     */
    private var markedClientIds: Set<String> = emptySet()

    /**
     * Mark operator account: message clientId → `V2NIMMessagePin.operatorId`.
     *
     * Mark prompt line displays the marked person instead of the original message sender; the account number is only used to resolve the display name,
     * The display name shares the name priority of the [SenderResolver] with the message sender.
     */
    private var markedOperatorIds: Map<String, String> = emptyMap()

    /** Resolved marker display name: message clientId → displayName.*/
    private var markOperatorNames: Map<String, String> = emptyMap()

    /** Voice recording (MediaRecorder package)*/
    private val recorder = AudioRecorder()

    /** Voice playback (global single instance, only one is playing at the same time)*/
    private val player = AudioPlayer.shared
    private val attachmentService = MessageAttachmentService()
    /** File download progress (clientId → 0..100), used for message file bubbles to display download progress.*/
    private val _fileDownloadProgress = MutableStateFlow<Map<String, Int>>(emptyMap())
    val fileDownloadProgress: StateFlow<Map<String, Int>> = _fileDownloadProgress.asStateFlow()
    /** Prevent repeated triggering when a remote file with the same clientId is being opened/downloaded.*/
    private val openingFileIds = Collections.synchronizedSet(mutableSetOf<String>())

    /** The key of the currently playing message; null means it is not playing*/
    val playingAudioKey: StateFlow<String?> = player.playingId
    val audioProgressMs: StateFlow<Long> = player.playbackProgressMs

    /** Waveform sampling loop. Cancel it = stop sampling*/
    private var recordTickJob: Job? = null

    /** Supplementary checking of receipts after visible message changes; merged into a delayed task during scrolling to avoid sending queries one by one.*/
    private var teamReadCountRefreshJob: Job? = null

    /**
     * Group read count query being executed.
     *
     * First screen loading, successful sending, page recovery, and visible item anti-shake will trigger [syncTeamReadCounts] concurrently,
     * Each time is a full round of queries (one batch of 50 items). Do in-flight merge here: there are already queries running
     * Only mark "make up one round after running", no more concurrent requests, to avoid multiple rounds of repeated queries at the same time.
     */
    private var teamReadCountSyncJob: Job? = null

    /** The group read query was triggered again while it was in progress. After this time, another round is required.*/
    private var teamReadCountSyncPending = false

    /**
     * SDK authoritative read status of single chat messages (clientId → isPeerRead).
     *
     * Before 2026-12-22, only the timestamp of `createTime <= peerReadTime` was read in single chat;
     * Here is changed to align the old project `V2MessageProvider.isPeerRead(message)`:
     * SDK's `V2NIMMessageService.isPeerRead` is the authoritative judgment (internally, it is also based on the receipt time.
     * but native library queries and boundaries are handled by the SDK). If the message that cannot be found is not in the map, the timestamp will be used to judge.
     *
     * Only in memory, destroyed with ViewModel; recalculated when history is loaded/receipt updated/page restored.
     */
    private var peerReadStates: Map<String, Boolean> = emptyMap()

    /**
     * The clientId of the current ViewModel instance that has entered the receipt reporting process.
     *
     * Register before `reportReadReceipts` starts the coroutine to avoid first screen loading, visible item callback,
     * `onPageResumed` is reported repeatedly during the same round of asynchronous review. Cross-page deduplication after successful service
     * Still matched by the process-level collection of `ReadReceiptService`.
     */
    // Thread safety: reportReadReceipts / reportRawReadReceipts may be entered concurrently by coroutines on different schedulers.
    private val submittedReadReceiptIds: MutableSet<String> =
        Collections.synchronizedSet(mutableSetOf())

    /** Read receipt query (session level, and message sending and sending are two different things)*/
    private val readReceiptService = ReadReceiptService()

    /** Expression response (QuickComment)*/
    private val reactionService = ReactionService()

    /**
     * Atomic concurrent coordinator for new protocol shortcut comments.
     *
     * The identity of the operation lock is `messageRefer + operatorId + rawIndex`, not UI's
     * `clientId:index` string. A known alias deletion may occupy multiple raw keys and must
     * The overall acquisition is successful; the callback is only allowed to release the token it holds.
     */
    private val reactionMutations = ReactionMutationCoordinator()

    /** New protocol raw ledger: UI aggregation is only allowed to be derived from here, ordinary text is not entered.*/
    private val reactionLedger = mutableMapOf<String, List<RawReactionContribution>>()
    private val reactionLedgerStatus = mutableMapOf<String, ReactionLedgerStatus>()
    private var reactionGeneration = 0L

    /**
     * The number of items in each batch of emoticon batch query. Align old projects with `QUICK_COMMENT_QUERY_BATCH_SIZE = 20`.
     *
     * 20 is a value that has been verified online in old projects: if it is too small, the number of requests will be high, and if it is too large, it will easily time out in a single time.
     */
    private val REACTION_QUERY_BATCH_SIZE = 20

    /**
     * Messages that have checked emoticons (key = clientId).
     *
     * Align old projects `MessageReactionState.loaded`: skip the checked ones when refreshing without force.
     * Avoid high-frequency scenarios such as "new message arrival" where you have to recheck the entire screen every time.
     *
     * After offline synchronization, clear it and force recheck - there will be no real-time notification during that period.
     * What has been loaded may have changed.
     */
    private val loadedReactionKeys = mutableSetOf<String>()

    /** Quotation block parsing (reply to the original text + quoted person’s nickname)*/
    private val quoteResolver = QuoteResolver()

    /**
     * Title bar data analysis (nickname + avatar).
     *
     * Use the local library of the SDK to query synchronously: the first screen must have a title, and going asynchronously will make
     * "ID → Nickname" flashes once, which gives a bad impression.
     */
    private val titleResolver = ConversationTitleResolver()

    /**
     * Message memory table.
     *
     * Split table by conversationId, so this instance can be shared between multiple conversation pages -
     * When switching sessions, only one table is changed, and there will be no mutual contamination.
     */
    private val store = MessageStore()

    /** Group notification resolved name cache; must be initialized before init starts to avoid member Flow first frame being earlier than field declaration.*/
    private val resolvedNames = HashMap<String, String>()

    /** Notify accounts that failed to parse and allow retry after the member cache is updated.*/
    private val resolveFailed = HashSet<String>()

    /**
     * Session type.
     *
     * ## ⚠️ Cannot guess from conversationId
     *
     * The previous implementation was "the middle part of the id == "2" is the group chat", **this is wrong**:
     * Actual test conversation `332103880306944|2|10246047012` is **single chat**
     * (The third paragraph is the other party’s account), but it was judged to be a group chat.
     *
     * The consequences are very hidden: the read text is skipped according to the rule of "only display in single chat".
     * On the interface, the message is "sent but never shown as read". It is difficult to think that the type is judged wrong.
     *
     * The number in the middle is not the ordinal of `V2NIMConversationType`.
     * 1/2/3 in P3's `ConversationDataSource` is its own defined mapping.
     * Cannot be applied directly to the id string.
     *
     * ## Correct source: the message itself
     *
     * `NIMessage.conversationType` is the `MessageMapper` from the SDK
     * `V2NIMMessage.conversationType` is mapped and reflects the **real** type.
     *
     * So here it is made "changes with the message": when there is a message, the type of the first message shall prevail.
     * If there is no one, click chat first (chatting alone is the most common scenario, and the cost of making a mistake is the least).
     */
    private var conversationTypeResolved: ConversationType? = null

    private val conversationType: ConversationType
        get() = conversationTypeResolved ?: ConversationType.P2P

    /** When the group is banned or the group is disabled, the input field and sending portal will be unavailable.*/
    private val isTeamInputBlocked: Boolean
        get() = _state.value.isTeamMuted || _state.value.teamInvalidReason != null

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    /**
     * One-time reminder (for Toast/Snackbar).
     *
     * ## Why open a separate stream without inserting [ChatUiState]
     *
     * The prompt "Copy Successful" should only appear once. When inserted into a state, it becomes part of the state:
     * Screen rotation, reorganization, return and re-enter will all play again - users will feel that the software is sick.
     *
     * ## Why use `Channel` instead of `SharedFlow(replay=0)`
     *
     * `Channel` has clear "an event is only consumed once" semantics, and `receiveAsFlow()`
     * Suspend instead of discarding when no one is receiving it. `SharedFlow(replay=0, extraBufferCapacity=1)`
     * When the collector is started later, the first event will be **silently lost** - the copy success prompt
     * It happens to be the easiest one to lose (close the page immediately after clicking the menu).
     *
     * Copywriting resource id in @see Tip
     */
    private val _tips = Channel<Tip>(Channel.BUFFERED)
    val tips: Flow<Tip> = _tips.receiveAsFlow()

    /**
     * Report forwarding results.
     *
     * Called by the UI layer after the forwarding is completed - the forwarding itself requires reading dialog box input and selecting targets across modules.
     * Putting it in ViewModel will introduce dependence on UI state. Here we are only responsible for converting the results into prompts.
     */
    fun notifyForwardResult(result: ForwardResult) {
        val tip = when {
            result.allSuccess -> Tip.ForwardSuccess
            // There are successes and failures → partial failure; total failure or total error → failure
            result.successCount > 0 -> Tip.ForwardPartial
            else -> Tip.ForwardFailed
        }
        _tips.trySend(tip)
    }

    /**
     * The group id acquired on this page; the single chat is an empty string.
     *
     * Write it down so that when [onCleared] **only releases the one you occupy**——
     * The cache is a global singleton, and accidental release will clear the newly created cache on the member list page.
     */
    private var teamIdForCache: String = ""

    // These input states must be initialized before init: the first frame of the group cache may be triggered synchronously
    // markTeamInvalid -> clearRestrictedInput, cannot wait until the property declaration later in the file is initialized.
    private val _input = MutableStateFlow("")
    val input: StateFlow<String> = _input.asStateFlow()
    val ait = AitSession(conversationId, viewModelScope)
    private val _record = MutableStateFlow<RecordState>(RecordState.Idle)
    val record: StateFlow<RecordState> = _record.asStateFlow()

    init {
        viewModelScope.launch {
            NIMLoginService.state.collect { state ->
                if (state !is LoginState.LoggedIn) {
                    clearForAccountBoundary()
                }
            }
        }
        // As soon as the page is entered, the real type is read from the session object without waiting for the message.
        // There is no window period in this step: the session is in the local library and can be read synchronously.
        // If it cannot be read (the conversation has just been deleted / there is no local record), it will return to the default single chat.
        conversationTypeResolved = ConversationTypeResolver.resolve(conversationId)
            ?: if (teamHint) ConversationType.TEAM else null

        // ── Header information ──
        //
        // ⚠️ 2026-12-11 Repair: It turns out that title / avatarUrl are independent of each other.
        // "The title belongs to one person and the avatar belongs to another person" will appear.
        //
        // Old implementation:
        // ```kotlin
        // val resolved = if (titleHint.isNotBlank() && avatarHint.isNotBlank()) {...}
        //                  else resolveTitle()
        // title = titleHint.ifBlank { resolved.title } // Independent judgment
        // avatarUrl = avatarHint.ifBlank { resolved.avatarUrl } // Independent judgment
        // ```
        // When `titleHint` has a value and `avatarHint` is empty (this is the case when the other party does not set an avatar),
        // `resolved` comes from the real-time query of `resolveTitle()`, but the title still takes `titleHint`,
        // So "name" and "avatar" come from two data sources and may correspond to different people.
        //
        // Now it is changed to **Use the entire group together**: Only when both prompt values ​​exist, the prompt value is used, otherwise **The entire group** uses real-time query.
        // It is better to use a slightly older but **self-consistent** information than to spell out someone who is half new and half old.
        val hint = if (conversationType == ConversationType.TEAM && titleHint.isNotBlank()) {
            ConversationTitleResolver.Title(title = titleHint, avatarUrl = avatarHint)
        } else if (titleHint.isNotBlank() && avatarHint.isNotBlank()) {
            ConversationTitleResolver.Title(title = titleHint, avatarUrl = avatarHint)
        } else {
            null
        }
        val resolved = hint ?: resolveTitle()

        NIMLog.d(
            TAG,
            "titlebar conversationId=$conversationId " +
                "hint(title=${titleHint.take(24)}, avatar=${avatarHint.take(32)}, usable=${hint != null}) " +
                "-> title=${resolved.title.take(24)} avatar=${resolved.avatarUrl.take(32)} " +
                "placeholder=${resolved.isPlaceholder}",
        )

        _state.value = _state.value.copy(
            conversationType = conversationType,
            title = resolved.title,
            avatarUrl = resolved.avatarUrl,
            subtitle = if (conversationType == ConversationType.TEAM) resolved.subtitle else "",
        )

        // Group chat: Create a cache of group members upon entering (the user decided on 2026-12-09 "Single group, enter to create, exit to clean").
        //
        // The cache and the group member list page share the same instance, so it just "occupies a reference" here.
        // The actual pulling of data is still lazy loading: pull page 1 (150 people) first, and SenderResolver reads the group nickname from here.
        // When two pages are opened at the same time, they rely on reference counting and do not affect each other - whoever exits last will clean up.
        teamIdForCache = SenderResolver.teamIdOf(conversationId, conversationType)
        if (teamIdForCache.isNotBlank()) {
            NIMTeamMemberCache.acquire(teamIdForCache)
            // acquire only occupies space and does not pull data (the member list page also refreshes itself after acquire).
            // Here, page 1 is actively pulled: Otherwise, SenderResolver will always read the empty cache = equal to no connection.
            viewModelScope.launch(Dispatchers.IO) {
                // The cache detects the group type by itself, and the caller does not need to care about NORMAL / SUPER
                NIMTeamMemberCache.loadNextPage(teamIdForCache)
            }
            refreshTeamMuteState()
            // ⚠️ Monitor cache changes instead of "manually refresh once after pulling".
            //
            // "Change in the number of members" cannot be used to remove duplicates: the number of people remains unchanged when the group nickname, avatar, and role are updated.
            // Old projects will still notify page refreshes, and filtering out these updates will keep the message nickname and ban status at the old values.
            viewModelScope.launch {
                NIMTeamMemberCache.members.collect {
                    // Do not refresh the cache when it has been cleared (on the way out of the page/group failure) to avoid rebuilding with an empty list.
                    if (NIMTeamMemberCache.currentTeamId() == teamIdForCache) {
                        // Member cache update means that the account that failed to resolve before may already have data, giving you a chance to try again.
                        resolveFailed.clear()
                        refreshTeamMuteState()
                        if (markedOperatorIds.isNotEmpty()) {
                            markOperatorNames = resolveMarkOperatorNames(markedOperatorIds)
                        }
                        rebuildItems()
                    }
                }
            }
            viewModelScope.launch {
                NIMTeamMemberCache.teamInfo
                    .filterNotNull()
                    .filter { it.teamId == teamIdForCache }
                    .collect { team ->
                        if (!team.isValidTeam) {
                            markTeamInvalid(TeamInvalidReason.NO_LONGER_EXISTS)
                            return@collect
                        }
                        _state.value = _state.value.copy(
                            title = team.name.takeIf { it.isNotBlank() } ?: _state.value.title,
                            subtitle = if (team.memberCount > 0) team.memberCount.toString() else _state.value.subtitle,
                            avatarUrl = team.avatar.takeIf { it.isNotBlank() } ?: _state.value.avatarUrl,
                        )
                        refreshTeamMuteState(team)
                        rebuildItems()
                    }
            }
            viewModelScope.launch {
                NIMTeamMemberCache.teamLifecycle
                    .filter { it?.teamId == teamIdForCache }
                    .filterNotNull()
                    .collect { event ->
                        markTeamInvalid(
                            when (event.type) {
                                NIMTeamMemberCache.TeamCacheEvent.Type.DISMISSED ->
                                    TeamInvalidReason.DISMISSED
                                NIMTeamMemberCache.TeamCacheEvent.Type.KICKED ->
                                    TeamInvalidReason.KICKED
                                NIMTeamMemberCache.TeamCacheEvent.Type.LEFT ->
                                    TeamInvalidReason.LEFT
                            },
                        )
                    }
            }
            // After the old project network is restored, visible message receipts will be rechecked; you cannot rely solely on offline synchronization events.
            viewModelScope.launch {
                NIMConnectionState.isConnected
                    .drop(1)
                    .collect { connected ->
                        if (connected) syncTeamReadCounts()
                    }
            }
        }

        // ── Conversation unread: not cleared here ──
        //
        // All unread items are placed in `onPageResumed()` (driven by ChatScreen's `ON_START`).
        // Reason: Composable will inevitably trigger `ON_START` as soon as it is mounted. If init clears it again,
        // "Report read + clear mark" will be executed twice at the same time, which is pure duplication.
        //
        // The old project `prepareConversation()` is done in `onCreate`, which seems to be different from here.
        // But that's the Fragment lifecycle - `onCreate` is followed immediately by `onStart`.
        // The ViewModel creation and `ON_START` in Compose are also entered at the same time.
        // Semantic equivalence, just converge the execution points to one place.

        // Subscribe to peer online status. Align the old project `ChatP2PViewModel.subscribeOnlineStatus`:
        // When you enter the page, you subscribe. Once subscribed, the data layer is deduplicated.
        // There is no subscription for group chat - there is no concept of "online" in the group.
        if (peerAccountId.isNotBlank()) {
            OnlineStatusService.subscribe(listOf(peerAccountId))
        }

        loadInitial()
        observeEvents()
        syncMarkedMessages()
    }

    /**
     * Use the `chatBannedMode` of shared group information + your own role in the group to refresh the banned status.
     *
     * Two sources are indispensable: the group owner/administrator is not affected by the group ban, and the role is based on the member cache;
     * When the group mute switch changes, [NIMTeamMemberCache.teamInfo] triggers recalculation.
     */
    private fun refreshTeamMuteState(
        team: NIMTeamMemberCache.TeamInfoSnapshot? =
            NIMTeamMemberCache.currentTeamInfo(teamIdForCache),
    ) {
        if (conversationType != ConversationType.TEAM) return
        if (_state.value.teamInvalidReason != null) return
        val selfId = NIMUserService.currentAccountId().orEmpty()
        val selfRole = if (selfId.isBlank()) {
            null
        } else {
            NIMTeamMemberCache.memberOf(teamIdForCache, selfId)?.memberRole
        }
        val muted = isTeamChatMuted(team?.chatBannedMode, selfRole)
        if (_state.value.isTeamMuted == muted) return
        _state.value = _state.value.copy(isTeamMuted = muted)
        if (muted) clearRestrictedInput()
    }

    /**
     * Enter the state of group disbandment/being kicked/actively leaving the group.
     *
     * The old project will pop up and close when receiving a disbandment/kick message or the group information becomes invalid; the new project will be
     * [NIMTeamMemberCache.teamLifecycle] provides replayable lifecycle state that remains in UiState and is presented by the UI.
     */
    private fun markTeamInvalid(reason: TeamInvalidReason) {
        if (conversationType != ConversationType.TEAM) return
        if (_state.value.teamInvalidReason != null) return
        _state.value = _state.value.copy(
            teamInvalidReason = reason,
            isTeamMuted = false,
        )
        clearRestrictedInput()
    }

    /**
     * Clear the input content and cancel the voice being recorded when muted or the group is disabled.
     *
     * Align old projects `MessageBottomLayout.setMute(true)`: clear the input box and close the input panel.
     * The panel/keyboard is closed after observing the state from the Compose side; here only the input held by the ViewModel is processed.
     */
    private fun clearRestrictedInput() {
        if (_input.value.isNotEmpty()) setInput("")
        ait.dismissSheet()
        if (_record.value is RecordState.Recording) stopRecording(cancel = true)
    }

    /**
     * Pull the server Mark list and align it with local `isMarked`.
     *
     * ## Why is this step necessary (instead of just relying on toggleMark)
     *
     * `toggleMark` only changes the local image when the user **operates** locally. The client is completely unaware of the following three situations:
     *
     * 1. **Restart App** - the local image starts from scratch and all icons disappear
     * 2. **Other end mark/cancel** - without passing this end `toggleMark`
     * 3. **Message history is loaded first, Mark comes later** - Mark should be there but not
     *
     * Item 1 is the most easily overlooked: without this pull, `isMarked` will always be false,
     * Users will see "I clearly marked it, why is it gone?"
     * (Similar questions have been rejected once on the emoticon reply - only local status, no backfill.)
     *
     * ## Why after `loadInitial()`
     *
     * What is changed here is the message copy in `MessageStore`. If the local list is still empty,
     * If no message can be reflected after the modification, it means the modification was in vain. So load the message first and then align.
     *
     * Note: `loadInitial()` is internally `viewModelScope.launch`, which does not block.
     * So this method cannot assume that the message is in place. The real guarantee comes from `applyMarkedSet`:
     * It changes the mark for **existing** messages, and the messages loaded later will be read from the store through `rebuildItems`.
     *
     * If the message arrives later than this method, `isMarked` will be lost - so the result is cached here
     * In [markedClientIds], `rebuildItems` uses it every time it is rebuilt.
     *
     * ## Why use `loadMarkedClientIds` instead of `loadMarkedMessages`
     *
     * The latter will additionally press refer to batch check the complete message text. The text of the message on the chat page is already in the list.
     * You only need to know "which clientId belongs to Mark". Checking it more than once is a waste of a network round trip.
     */
    private fun syncMarkedMessages() {
        viewModelScope.launch {
            val operators = markedService.loadMarkedClientOperators(conversationId)
            // Cache: Subsequent new messages (such as the history loaded by sliding up) must also be marked with Mark
            markedClientIds = operators.keys
            markedOperatorIds = operators
            markOperatorNames = resolveMarkOperatorNames(operators)
            store.applyMarkedSet(conversationId, markedClientIds)
            rebuildItems()
            NIMLog.d(TAG, "syncMarked conversationId=$conversationId count=${markedClientIds.size}")
        }
    }

    /**
     * Use the same set of [SenderResolver] rules as the message sender to resolve the tagger display name.
     *
     * For group chats, the group nickname is given priority, followed by the user nickname, and finally the account number; there is no need to write a second set of name rules.
     * The SDK synchronization reading here and the message sender parsing must be placed in the IO thread.
     */
    private suspend fun resolveMarkOperatorNames(
        operators: Map<String, String>,
    ): Map<String, String> {
        if (operators.isEmpty()) return emptyMap()
        val resolved = withContext(Dispatchers.IO) {
            SenderResolver.resolve(
                accountIds = operators.values.filter { it.isNotBlank() }.distinct(),
                teamId = SenderResolver.teamIdOf(conversationId, conversationType),
            )
        }
        return operators.mapValues { (_, operatorId) ->
            resolved[operatorId]?.displayName?.takeIf { it.isNotBlank() } ?: operatorId
        }
    }

    /**
     * The display name and avatar you use when sending messages.
     *
     * ## Why can’t I use accountId directly as a nickname?
     *
     * What was passed here before was `selfId` (in the form of `332103880306944`),
     * The result is that **every message I send has a series of numbers on the avatar**——from the screenshot of the real phone
     * That's where those `44` and `15545` come from. Users will think it looks like a bug at first sight.
     *
     * The correct source is [NIMUserService.currentUser]: it is generated after successful login
     * `refreshCurrentUser()` populated, with nickname and avatar URL.
     *
     * ## Three layers of bottom pocket
     *
     * 1. Have a nickname → use a nickname
     * 2. No nickname → Use an account (at least you can tell who it is)
     * 3. Can’t even get the account → empty string (`NIMAvatar` will render it as a "?" placeholder)
     *
     * Note here **No caching**: The user may have changed his nickname on the settings page.
     * Please use your new name immediately next time you send a message.
     */
    private fun selfIdentity(): Pair<String, String> {
        val current = NIMUserService.currentUser.value
        val accountId = current?.accountId ?: NIMUserService.currentAccountId().orEmpty()
        val name = current?.displayName?.takeIf { it.isNotBlank() } ?: accountId
        return name to current?.avatar.orEmpty()
    }

    /**
     * The secret when the title is not uploaded.
     *
     * conversationId is in the form of `xxx|2|yyy`, and the last paragraph is used as the display name.
     * Just to avoid a completely blank header, **not a real nickname**——
     * The formal implementation should be carried in the route (see the comments of `NIMRoute.Chat`).
     */
    /**
     * Parse the title bar data (nickname + avatar + subtitle).
     *
     * ## 2026-12-10 Correction: It turns out that the ID is returned directly here
     *
     * ```kotlin
     * // old implementation
     * private fun fallbackTitle(): String =
     *     conversationId.split("|").lastOrNull() ?: conversationId
     * ```
     * User feedback: "The titlebar of the single chat page should display the latest user information and friend information.
     * The avatar and name are now both IDs" - the root cause is here.
     *
     * Now check the real information: group chat reads `team.name/avatar`, single chat reads `user.name/avatar`.
     * Fall back to the ID only if it cannot be found (and mark `isPlaceholder` to facilitate asynchronous completion in the future).
     */
    private fun resolveTitle(): ConversationTitleResolver.Title {
        val selfId = NIMUserService.currentAccountId().orEmpty()
        return titleResolver.resolve(
            conversationId = conversationId,
            isTeam = conversationType == ConversationType.TEAM,
            selfId = selfId,
        )
    }

    // ────────────────────────────────────────────────────────────
    // load
    // ────────────────────────────────────────────────────────────

    /** First load: pull the latest 30 items*/
    private fun loadInitial() {
        // ⚠️ Parse the session type first, **before pulling the history**.
        //
        // ## Why must it be parsed here?
        //
        // Turns out there is only one source `learnConversationType` (from the message's typology),
        // And it requires "at least one message". Empty group chat (just created the group, just joined, no one is talking yet)
        // You will never get the type → `conversationType` returns to the default P2P
        // → Type `@` in the group chat **no pop-ups** will occur.
        //
        // `ConversationTypeResolver.resolve` directly asks the SDK’s session object.
        // Don't rely on news, just fill this gap.
        //
        // Use `runCatching`: it is normal to return null when the session has not been established (no local records).
        // At that time, just return to "Wait for the message to learn", which should not affect the main process.
        ConversationTypeResolver.resolve(conversationId)?.let { learnConversationType(it) }

        viewModelScope.launch {
            if (conversationType == ConversationType.TEAM) {
                // loadInitial executes the first screen at the same time: when the title hint is missing or the cloud data is late,
                // First check the local/cloud group data and write it back to the state + shared cache, and then continue to load the history.
                refreshTeamTitleFromCloud()
                NIMTeamMemberCache.resolveTeamInfo(teamIdForCache)?.let { team ->
                    _state.value = _state.value.copy(
                        title = team.name?.takeIf { it.isNotBlank() } ?: _state.value.title,
                        subtitle = if (team.memberCount > 0) team.memberCount.toString() else _state.value.subtitle,
                        avatarUrl = team.avatar?.takeIf { it.isNotBlank() } ?: _state.value.avatarUrl,
                    )
                    NIMTeamMemberCache.applyCloudTeamInfo(
                        teamId = teamIdForCache,
                        title = team.name.orEmpty(),
                        avatar = team.avatar.orEmpty(),
                        memberCount = team.memberCount,
                    )
                    rebuildItems()
                }
            }
            _state.value = _state.value.copy(
                isLoading = true,
                loadFailed = false,
                historyPageCount = 0,
            )
            val page = service.loadHistory(conversationId, limit = PAGE_SIZE)
            if (page == null) {
                _state.value = _state.value.copy(isLoading = false, loadFailed = true)
                return@launch
            }
            mergeRaw(page.messages)

            // "Is there more?" Use hasMore() provided by the server, no longer rely on size >= PAGE_SIZE to guess.
            // Disadvantages of guessing: when a few local entries are filtered out, the size becomes smaller → it is judged as "no more" → the history can never be loaded.
            val hasMore = page.hasMore
            store.setHasMore(conversationId, hasMore)
            _state.value = _state.value.copy(
                isLoading = false,
                hasMore = hasMore,
                historyPageCount = 1,
            )
            rebuildItems()
            refreshPeerReadTime()
            // Pull the emoticon responses for this batch of messages (user 2026-12-09 "Load emoticon replies in the message list").
            // If you don't pull it, you can only check it when you long press the menu to open it, and you will never see the emoticons clicked by others in the list.
            refreshReactions()
            // The number of people who have read the group message. Must be placed after rebuildItems:
            // What it changes is the copy of the message in the store. If the message is not loaded, it will not be displayed.
            syncTeamReadCounts()
            // The receipts of first-screen messages are reported by MessageList when they enter the visible area; there is no additional batch reporting here.
            // Avoid the first-screen visible item callback + onPageResumed triggering multiple reports of the same message at the same time.
            // The history/recovery scenarios that need to be covered are handled by onPageResumed and visible item callbacks.
        }
    }

    /**
     * Refresh the "other party's read time".
     *
     * Only meaningful in single chat. The read status of the group chat is "how many people have read it". It depends on the receipt of each message. Do this on P4-6.
     *
     * Calling time:
     * - History loaded for the first time
     * - Receive single chat read receipt event
     * - Finish sending the message yourself (the other party may read it in seconds)
     */
    /**
     * Cloud completion of group chat title information.
     *
     * After the new group is created, the local SDK database may not be in place yet, so relying only on `getTeamInfo` will return the teamId;
     * Here, the NORMAL / SUPER + cloud fallback of the parser is unified, and the results are written to the shared group member cache.
     * Let the group settings, member page and title bar use the same latest information.
     */
    private suspend fun refreshTeamTitleFromCloud() {
        if (conversationType != ConversationType.TEAM) return
        val selfId = NIMUserService.currentAccountId().orEmpty()
        var cloudTitle = titleResolver.fetchTitleFromCloud(
            conversationId = conversationId,
            isTeam = true,
            selfId = selfId,
        )
        if (cloudTitle == null) {
            // After the new group is created, there is a short delay in data synchronization on the server, and a light retry is reserved.
            kotlinx.coroutines.delay(300)
            cloudTitle = titleResolver.fetchTitleFromCloud(
                conversationId = conversationId,
                isTeam = true,
                selfId = selfId,
            )
        }
        cloudTitle ?: return
        val hasUsableTitle = cloudTitle.title.isNotBlank() && !cloudTitle.isPlaceholder
        if (hasUsableTitle || cloudTitle.avatarUrl.isNotBlank()) {
            _state.value = _state.value.copy(
                title = if (hasUsableTitle) cloudTitle.title else _state.value.title,
                subtitle = cloudTitle.subtitle.ifBlank { _state.value.subtitle },
                avatarUrl = cloudTitle.avatarUrl.ifBlank { _state.value.avatarUrl },
            )
        }
        if (hasUsableTitle) {
            // Let the group data cache be saved synchronously, so that subsequent pages do not need to send cloud requests again.
            NIMTeamMemberCache.applyCloudTeamInfo(
                teamId = teamIdForCache,
                title = cloudTitle.title,
                avatar = cloudTitle.avatarUrl,
                memberCount = cloudTitle.subtitle.toIntOrNull() ?: 0,
            )
        }
        rebuildItems()
    }

    /** Replenish the group information and title when the page is restored/entered to avoid the first screen hint being empty or the remote information arriving late.*/
    fun refreshTeamContext() {
        if (conversationType != ConversationType.TEAM) return
        viewModelScope.launch {
            refreshTeamTitleFromCloud()
            NIMTeamMemberCache.teamInfo.value?.takeIf { it.teamId == teamIdForCache }?.let { team ->
                _state.value = _state.value.copy(
                    title = team.name.takeIf { it.isNotBlank() } ?: _state.value.title,
                    subtitle = if (team.memberCount > 0) team.memberCount.toString() else _state.value.subtitle,
                    avatarUrl = team.avatar.takeIf { it.isNotBlank() } ?: _state.value.avatarUrl,
                )
                rebuildItems()
            }
        }
    }

    private suspend fun refreshPeerReadTime() {
        if (conversationType != ConversationType.P2P) return
        val readTime = readReceiptService.loadPeerReadTime(conversationId)
        // Only increases, never decreases: the read time will only move forward. Overwriting the new value with an old value will make "read"
        // Change back to "Unread" - users will think the status is confusing.
        if (readTime > _state.value.peerReadTime) {
            _state.value = _state.value.copy(peerReadTime = readTime)
        }
        refreshPeerReadStates()
    }

    /**
     * Use SDK `isPeerRead` to calibrate the read status of single chat.
     *
     * Align old project `ChatBaseMessageViewHolder`
     * `V2MessageProvider.isPeerRead(message)`: Instead of just looking at the timestamp, it uses the SDK
     * The authoritative judgment shall prevail. Only calibrate messages that you have sent successfully to avoid sending other people’s messages.
     * is also included; messages that cannot be found are still judged by the timestamp.
     */
    private suspend fun refreshPeerReadStates() {
        if (conversationType != ConversationType.P2P) return
        val selfClientIds = store.snapshot(conversationId)
            .filter { it.isSelf && it.status == MessageStatus.SUCCESS }
            .map { it.messageClientId }
        if (selfClientIds.isEmpty()) return
        val states = readReceiptService.loadPeerReadStates(conversationId, selfClientIds)
        if (states.isNotEmpty()) {
            peerReadStates = states
            rebuildItems()
        }
    }

    /**
     * Load more: Pull forward with the current **earliest** message as the anchor point.
     *
     * The anchor point uses **clientId**: The documentation of SDK `getMessageListByIds` states "the message client ID list that needs to be queried",
     * And **only check the local database**.
     *
     * ⚠️ ServerId was used here before, causing `getMessageListByIds` to return 0 items →
     * The anchor point cannot be retrieved → `loadHistory` returns null → loading more will always fail without prompt.
     * The old project `ChatBaseViewModel.refreshAnchorMessage` also uses `getMessageClientId()`.
     */
    fun loadMore() {
        val current = _state.value
        if (current.isLoadingMore || !current.hasMore) return

        // Get the **earliest** item in the cache (the list is in ascending order of time, first is the earliest)
        val anchor = store.snapshot(conversationId).firstOrNull()?.messageClientId
        if (anchor.isNullOrBlank()) {
            store.setHasMore(conversationId, false)
            _state.value = current.copy(hasMore = false)
            return
        }

        viewModelScope.launch {
            _state.value = _state.value.copy(isLoadingMore = true)
            val page = service.loadHistory(
                conversationId = conversationId,
                anchorClientId = anchor,
                limit = PAGE_SIZE,
            )
            // **Cannot** set hasMore to false on failure (page == null)——
            // Otherwise, a network jitter will permanently lose the ability to "load more".
            // Leave it as is, and the user can swipe again and try again.
            val hasMore = page?.hasMore ?: _state.value.hasMore
            if (page != null) mergeRaw(page.messages)
            store.setHasMore(conversationId, hasMore)
            _state.value = _state.value.copy(
                isLoadingMore = false,
                hasMore = hasMore,
                historyPageCount = if (page != null) {
                    _state.value.historyPageCount + 1
                } else {
                    _state.value.historyPageCount
                },
            )
            rebuildItems()
            // Newly scrolled historical messages must also display emoticons, otherwise you won’t be able to see existing responses when scrolling upwards.
            if (page != null) refreshReactions()
            // Newly loaded historical messages may have never been checked for group read; old projects will make a supplementary check when the visible items change.
            if (page != null) syncTeamReadCounts()
        }
    }

    /** Try again (click retry after the first load fails)*/
    fun retry() = loadInitial()

    // ────────────────────────────────────────────────────────────
    // Input and send
    // ────────────────────────────────────────────────────────────

    /**
     * Session-level status of group chat @.
     *
     * The reason why `ChatViewModel` is separated into independent classes is that it has 2700+ lines.
     * And @ has its own complete state machine (draft/pop-up window/candidate/trigger position),
     * Tucked in will make the class harder to read. Only forwarding is done here.
     */
    /** The @ highlighted range in the input box is for `Composer` to render*/
    val aitRanges: StateFlow<List<AitDraft.Range>> = ait.rangesFlow()

    /** @ Whether the pop-up window is visible*/
    val aitSheetVisible: StateFlow<Boolean> = ait.sheetVisible

    /** @ Candidate members of the pop-up window*/
    val aitCandidates: StateFlow<List<AitMember>> = ait.members

    /** Whether @everyone (group owner/administrator) is currently allowed*/
    val aitCanAtAll: StateFlow<Boolean> = ait.canAtAllFlow()

    /** @ Whether the candidates are still loading (distinguish between "loading" and "really no one")*/
    val aitLoading: StateFlow<Boolean> = ait.candidatesLoading

    /**
     * The content of the input box changes.
     *
     * ## Why the parameter is `TextFieldValue` instead of `String`
     *
     * @ The function is maintained by **character offset** (`AitDraft`), you need to know "what was inserted this time and where".
     * If only the final text is given, `AitInputController` cannot calculate the diff.
     * Hitting `@` never triggers the popup (this was the previous bug: `ait.onInput` was never called).
     *
     * ## link
     *
     * ```
     * Composer.onValueChange(TextFieldValue)
     *   → ChatComposerArea.onTextChange
     *   → here
     *   → AitSession.onInput(old snapshot, new value, isGroup) ← diff + trigger judgment
     * ```
     *
     * @param value latest status of input box (text + cursor)
     */
    fun onInputChange(value: TextFieldValue) {
        if (isTeamInputBlocked) return
        // The last snapshot is taken from AitSession - it's the only place that holds "what was last time"
        val previous = ait.lastValue()

        // The text does not change (only the cursor moves) → does nothing.
        // Cursor movement is not editing, @ events should not be generated, and drafts should not be modified.
        if (value.text == previous.text) return

        _input.value = value.text

        // Leave it to @ session to do the diff: it will update the draft section, determine whether the pop-up window should pop up, and return the entire deleted section.
        val removal = ait.onInput(
            previous,
            value,
            _state.value.conversationType == ConversationType.TEAM,
        )

        // Entire backspace: The user only pressed backspace once, but the entire `@name` was deleted.
        // The text has been changed by a path outside AitSession, so delete it again.
        if (removal != null) {
            val text = _input.value
            val start = removal.start.coerceIn(0, text.length)
            val end = removal.endExclusive.coerceIn(start, text.length)
            _input.value = text.removeRange(start, end)
        }
    }

    /**
     * Change the input box by **non-typing** path (insert emoticon, delete emoticon, clear after sending, backfill when replying).
     *
     * ## Why is this entrance necessary?
     *
     * `AitSession` calculates diff based on "last snapshot vs this new value". any direct write
     * `_input.value = xxx` without notifying it, diff will take the **expired snapshot** the next time the user types
     * Compare and calculate the wrong insertion position - manifested as @ highlighting misplacement, backspace and deleting the wrong range.
     *
     * So: **Except for [onInputChange], all changes to the input box must go here**.
     *
     * ## Why is the cursor at the end?
     *
     * After external text modification, the old cursor is likely to cross the boundary, and the end is the only safe landing point.
     */
    private fun setInput(text: String) {
        if (_input.value == text) return
        _input.value = text
        ait.syncExternal(text)
    }

    // ── Group chat @ ──

    /**
     * @ A member is selected in the pop-up window.
     *
     * @param candidate null = "@Everyone" is selected
     * @param allName Display name of "@everyone" (taken from resources by UI, VM does not touch R)
     */
    fun onAitSelected(candidate: AitMember?, allName: String) {
        val current = ait.lastValue()
        val newValue = ait.select(candidate, current, allName) ?: return
        // Use newValue.text directly: `AitSession.select` has internally changed lastValue
        // Update to newValue. If you use setInput again here, the diff will be done again.
        _input.value = newValue.text
    }

    /** Close @ pop-up window. `@` in the input box is reserved (Q5: used as a normal character)*/
    fun dismissAitSheet() = ait.dismissSheet()

    /**
     * @ Scroll to the bottom of the list and load the next page.
     *
     * Align the `onScrollStateChanged` of the old project `NormalAitContactSelectorDialog`:
     * Call `onLoadMore()` when `adapter.itemCount < lastVisiblePosition + 5`.
     */
    fun loadAitMore() = ait.loadMore()

    /**
     * @ The search box gets focus → the remaining pages are pulled in the background.
     *
     * If you do not add it, users will not be able to find people in a page that has not been loaded yet.
     * Old projects have this problem (only loaded ones are searched), we will fix it.
     */
    fun loadAitAllForSearch() = ait.loadAllForSearch()

    /**
     * Insert the Unicode code selected in the panel into the text of the input box.
     *
     * The panel is just a quick selection portal; the input box itself also accepts any Unicode input from the system keyboard.
     * Including expression combinations not yet included in the catalog. The product is responsible for being stored, sent and displayed as it is and cannot be
     * catalog is treated as input whitelist.
     */
    fun insertEmoji(emoji: String) {
        if (isTeamInputBlocked) return
        if (emoji.isEmpty()) return
        setInput(_input.value + emoji)
    }

    /**
     * Delete **an expression** at the end of the input box (if there is one), otherwise delete one character.
     *
     * ## Why not simple dropLast(1)
     *
     * Unicode combined expressions may be composed of multiple code points. The user clicked the backspace key,
     * Expect to remove a complete visible emote, rather than unpack the skin tone, ZWJ, variant or flag sequence.
     *
     * The algorithm is in [EmojiDeleteText] (pure function, single testable), only forwarding is done here.
     */
    fun deleteEmoji() {
        if (isTeamInputBlocked) return
        setInput(EmojiDeleteText.apply(_input.value))
    }

    /**
     * The message currently being replied to (null means not replying).
     *
     * ##Why exists in ViewModel instead of Composable?
     *
     * After clicking "Reply", the user may switch out, rotate the screen, or even receive new messages.
     * The status of Composable will be lost with reorganization, and the reply bar will be gone when it comes back——
     * The user just thought about what he wanted to reply to, but the reference was gone, and his thought was in vain.
     */
    private val _replying = MutableStateFlow<QuotedMessage?>(null)
    val replying: StateFlow<QuotedMessage?> = _replying.asStateFlow()

    /**
     * Start replying to a message.
     *
     * Directly reuse [NIMessage.quoted]: If the message itself is someone else's reply,
     * We are replying to **it**, not the one it quotes - the quote block should display this message
     * Own content, otherwise users will think they are replying to someone earlier.
     */
    fun startReply(message: NIMessage) {
        // The judgment caliber of summary is exactly the same as that of reference block (summaryKindOf is used in both cases).
        // The only difference is: there is no rendering here, so the text class stores the original text first, and the non-text class stores the original text first.
        // ReplyPreview Press summaryKind to change the text when rendering.
        _replying.value = QuotedMessage(
            clientId = message.messageClientId,
            senderName = message.senderName,
            summary = plainTextOf(message.content),
            summaryKind = summaryKindOf(message.content),
            fileName = (message.content as? Content.File)?.name.orEmpty(),
            preview = quotedMediaPreviewOf(message.content),
        )
    }

    /** Cancel reply (click the close button on the right side of the reply bar)*/
    fun cancelReply() {
        _replying.value = null
    }

    private fun quotedMediaPreviewOf(content: Content): QuotedMediaPreview? = when (content) {
        is Content.Image -> QuotedMediaPreview.Image(content.url, content.path, content.width, content.height)
        is Content.Video -> QuotedMediaPreview.Video(content.url, content.path, content.width, content.height)
        is Content.File -> QuotedMediaPreview.File(content.url, content.path, content.name, content.size)
        else -> null
    }

    // ────────────────────────────────────────────────────────────
    // Voice recording
    // ────────────────────────────────────────────────────────────

    /**
     * One-time prompt event when recording is unavailable.
     *
     * ## Why use SharedFlow instead of stuffing into StateFlow
     *
     * "Recording failed" is a **instantaneous event**, not a status: play the toast once and it will end.
     * If put into StateFlow, the prompt will be triggered again when the configuration changes (rotating the screen) and is reorganized.
     * Users will see the game play again inexplicably.
     *
     * `replay = 0` ensures that subscribers only receive new events after subscribing.
     */
    private val _voiceError = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val voiceError: SharedFlow<Unit> = _voiceError.asSharedFlow()

    /**
     * Start recording (tune when pressing the voice key).
     *
     * ## Three steps
     *
     * 1. Start the recorder; if failed, enter [RecordState.Unavailable] and throw an error event
     * 2. Immediately set the status to Recording (duration 0), and the interface will turn blue immediately
     * 3. Start the sampling loop: pull the amplitude + calculation time every 60ms
     *
     * ## The sampling loop is placed in viewModelScope
     *
     * `recordTickJob` belongs to VM; the coroutine is automatically canceled when the VM is destroyed.
     * The ghost recording "the page is closed but still recording" will not appear.
     */
    fun startRecording(): Boolean {
        if (isTeamInputBlocked) return false
        if (_record.value is RecordState.Recording) return false

        // Align the first interception of the old project ChatBaseFragment.startCaptureVideo():
        // When there is insufficient space, it returns directly without starting recording.
        // The performance of missing this step is "no response when clicking on recording" - the user has no idea that it is a space problem.
        if (!NIMStorageUtils.hasEnoughSpaceForWrite()) {
            _voiceError.tryEmit(Unit)
            return false
        }

        val context = getApplication<Application>()
        val ok = recorder.start(context)
        if (!ok) {
            _record.value = RecordState.Unavailable
            _voiceError.tryEmit(Unit)
            return false
        }

        // Stop playback when recording starts: otherwise, you can play someone else’s voice while talking.
        // What is recorded is a mixed sound, and it will be very confusing when the other party hears it.
        player.stop()

        _record.value = RecordState.Recording(durationMs = 0L)
        recordTickJob = viewModelScope.launch {
            val startAt = SystemClock.elapsedRealtime()
            while (isActive) {
                delay(ChatMetrics.Voice.WAVE_TICK_MS)
                val elapsed = SystemClock.elapsedRealtime() - startAt
                val current = _record.value as? RecordState.Recording ?: break
                _record.value = current.copy(
                    durationMs = elapsed,
                    amplitude = recorder.amplitude(),
                )
                // Automatically ends and sends when the upper limit is reached: the user has finished speaking and should not be discarded.
                if (elapsed >= ChatMetrics.Voice.MAX_DURATION_MS) {
                    finishRecording(send = true)
                    break
                }
            }
        }
        return true
    }

    /**
     * Switch to "Cancel Pending" when the finger slides up beyond the threshold.
     *
     * @param pending true = Cancel if you let go
     */
    fun setCancelPending(pending: Boolean) {
        val current = _record.value as? RecordState.Recording ?: return
        if (current.cancelPending == pending) return
        _record.value = current.copy(cancelPending = pending)
    }

    /**
     * let go.
     *
     * ## Three endings
     *
     * | Situation | Result |
     * | --- | --- |
     * | Swipe up to cancel the status | Discard the file and do not send it |
     * | Duration < [ChatMetrics.Voice.MIN_DURATION_MS] | Discard, **Do not prompt** |
     * | Conditions met | Send |
     *
     * ## Why not prompt if it is too short (tentative, to be confirmed)
     *
     * Judgment basis: The recording is less than 1 second, which is usually caused by **hand slipping**.
     * Playing a toast will interrupt the person typing.
     *
     * ⚠️ I wrote in the comments before that "the old project will play "Talk Time is Too Short"",
     * But that sentence **has no source code basis** - the `AudioRecorder` of the old project is not in this warehouse.
     * I can’t find out whether it has any pop-up prompts. Do not rely on unsubstantiated claims.
     *
     * If you later confirm that the old project will indeed prompt, just change this (add an onHint callback).
     *
     * @param cancel Whether to cancel due to sliding up
     */
    fun stopRecording(cancel: Boolean = false) {
        val current = _record.value as? RecordState.Recording ?: return
        finishRecording(send = !cancel && current.durationMs >= ChatMetrics.Voice.MIN_DURATION_MS)
    }

    /**
     * End recording: stop sampling, stop recorder, send on demand.
     *
     * @param send true to send; false to discard
     */
    private fun finishRecording(send: Boolean) {
        recordTickJob?.cancel()
        recordTickJob = null
        _record.value = RecordState.Idle

        if (!send) {
            recorder.cancel()
            return
        }
        // Stop() has internally processed "stop failure due to insufficient data" and deleted empty files
        val clip = recorder.stop() ?: return
        sendAudio(clip.path, clip.durationMs)
    }

    /**
     * Send the recording.
     *
     * with text/Picture isomorphism：Screen first（SENDING），Adjust again SDK，Successfully replaced、Failure marked red。
     * In this way, users can see their voice bubbles immediately after recording.，No need to wait for upload。
     */
    private fun sendAudio(path: String, durationMs: Long) {
        if (isTeamInputBlocked) return
        val selfId = NIMUserService.currentAccountId().orEmpty()
        if (selfId.isBlank()) return

        val replyTo = _replying.value
        val (selfName, selfAvatar) = selfIdentity()
        val (local, sdkMessage) = service.createLocalAudio(
            path = path,
            durationMs = durationMs,
            conversationId = conversationId,
            selfAccountId = selfId,
            senderName = selfName,
            senderAvatar = selfAvatar,
        )
        val outgoing = if (replyTo == null) {
            local
        } else {
            local.copy(replyToId = replyTo.clientId, quoted = replyTo)
        }

        _replying.value = null
        store.insertLocal(conversationId, outgoing)
        rebuildItems()

        viewModelScope.launch {
            val sent = if (replyTo == null) {
                service.sendLocal(outgoing, sdkMessage)
            } else {
                service.sendLocalReply(outgoing, sdkMessage)
            }
            if (sent != null) {
                store.replaceLocal(conversationId, outgoing.messageClientId, sent)
            } else {
                store.updateStatus(
                    conversationId = conversationId,
                    clientId = outgoing.messageClientId,
                    status = MessageStatus.FAILED,
                    progress = 0,
                )
            }
            rebuildItems()
            refreshTeamReadCountsAfterSend()
        }
    }

    /**
     * Play/stop a voice.
     *
     * For local messages, path is preferred (only path is used when the recording has just been completed and the upload has not been completed).
     * Use url for remote messages.
     */
    fun playAudio(message: NIMessage) {
        val audio = message.content as? Content.Audio ?: return
        val source = audio.path.takeIf { it.isNotBlank() } ?: audio.url
        player.play(id = message.key, pathOrUrl = source)
    }

    /**
     * The page enters the foreground (`ON_START` / `ON_RESUME`).
     *
     * Retake the current session: The user switches back from the background, and subsequent messages received should continue to be unread.
     *
     * ## Why do we need to clear unread here too?
     *
     * When switching back from the background, there may have been a backlog of several new messages (received during the background period),
     * At this time, unread items have been accumulated. You should clear it when you re-enter the page——
     * This is consistent with the semantics of the old project's "Enter page to clear unread", except that "Enter page" includes "Switch back to the front desk".
     *
     * ## Difference from first entry
     *
     * `init` has already been cleared once when entering for the first time. Clearing it again here is **idempotent**
     * (Unread is already 0, clearing it once is also 0), no additional judgment is required.
     */
    fun onPageResumed() {
        refreshTeamContext()
        viewModelScope.launch {
            readService.markConversationAsRead(conversationId)
            // Page recovery is the time when "the user did see the message".
            // You cannot just rely on the first loadInitial / message callback:
            // - loadInitial may be earlier than the ViewModel life cycle callback when the page is opened;
            // - Messages that are already local will not trigger Received again;
            // - After the previous report fails, users must have a chance to try again when they return to the page.
            reportReadReceipts(store.snapshot(conversationId))
            // The number of people who have read may also change when you return to the front desk (during disconnection/during background).
            if (conversationType == ConversationType.P2P) {
                refreshPeerReadTime()
            } else {
                syncTeamReadCounts()
            }
        }
    }

    /**
     * The page leaves the foreground (`ON_STOP`).
     *
     * Release the current session takeover. **This step cannot be omitted**:
     * After the user presses the Home button or jumps to another page, the received messages must be accumulated as unread normally.
     * Otherwise, when you return to the list, you will see "There are new messages but no red dots".
     *
     * Use `ON_STOP` instead of `ON_PAUSE`: `ON_PAUSE` will also be triggered when popping up a dialog box or split screen.
     * In this way, if the focus is temporarily out of focus, the takeover will be released, and the user will have to wait again when he returns.
     */
    fun onPageStopped() {
        readService.clearCurrentConversation()
    }

    /** Clean up the surviving chat VM when the account logs out, and cannot rely on Activity to be destroyed.*/
    private fun clearForAccountBoundary() {
        recordTickJob?.cancel()
        teamReadCountRefreshJob?.cancel()
        teamReadCountSyncJob?.cancel()
        teamReadCountSyncJob = null
        teamReadCountSyncPending = false
        recorder.cancel()
        player.stop()
        readService.clearCurrentConversation()
        store.clearAll()
        markedClientIds = emptySet()
        markedOperatorIds = emptyMap()
        markOperatorNames = emptyMap()
        loadedReactionKeys.clear()
        resolvedNames.clear()
        resolveFailed.clear()
        conversationTypeResolved = null
        // Account boundary cleanup receipt deduplication/status caching: The clientId of the old account cannot pollute the session of the new account.
        submittedReadReceiptIds.clear()
        peerReadStates = emptyMap()
        _input.value = ""
        _state.value = ChatUiState()
        if (teamIdForCache.isNotBlank()) {
            NIMTeamMemberCache.release(teamIdForCache)
            teamIdForCache = ""
        }
    }

    /** Stop recording and playback when the VM is destroyed to avoid occupying the microphone in the background*/
    override fun onCleared() {
        super.onCleared()

        // Unmark "current session".
        //
        // setCurrentConversation is a process-level state. If it is not released, the user will return to the list.
        // New messages are still not accumulated as unread (shown as "message received in the list but no red dot").
        readService.clearCurrentConversation()
        store.clearAll()

        recordTickJob?.cancel()
        teamReadCountRefreshJob?.cancel()
        teamReadCountSyncJob?.cancel()
        teamReadCountSyncJob = null
        teamReadCountSyncPending = false
        recorder.cancel()
        player.stop()
        submittedReadReceiptIds.clear()
        peerReadStates = emptyMap()

        // Group member cache reference count -1; reset to zero to truly clean up.
        // Only release the group that you have acquired to avoid accidentally clearing the newly created cache of the member list page.
        if (teamIdForCache.isNotBlank()) {
            NIMTeamMemberCache.release(teamIdForCache)
            teamIdForCache = ""
        }
    }

    /**
     * Send text.
     *
     * ## Three steps (if you miss one step, the experience will be terminated)
     *
     * 1. **Insert temporary message immediately** → Users will see the content they posted immediately
     * 2. **Clear the input box** → You can type the next sentence immediately
     * 3. **Adjust SDK to send** → After success, replace the temporary message with the server message
     *
     * If you wait for the SDK to return before inserting a message, the user will see the input box stuck for several hundred milliseconds.
     * It is easy to think that something has not been clicked and click repeatedly.
     *
     * ## Reply
     *
     * When [replying] is available, use `sendLocalReply` (replyMessage of SDK, establish Thread relationship),
     * Otherwise, send it normally. The two paths only differ in "which API to send", and the rest are completely the same.
     *
     * ## Failure handling
     *
     * Mark temporary messages as `FAILED` when failed, and display a red exclamation mark next to the bubble (`MessageRow` has been implemented).
     * **Do not remove** Temporary messages - removal is equivalent to losing the user's typing.
     */
    fun sendText() {
        if (isTeamInputBlocked) return
        // The body text must be sent as-is: without trim, Unicode normalization, or emoticon replacement.
        // Only intercept empty strings and all-whitespace strings to avoid sending messages with no visible content.
        val text = _input.value
        if (text.isEmpty() || text.all { it.isWhitespace() }) return

        val selfId = NIMUserService.currentAccountId().orEmpty()
        if (selfId.isBlank()) return // Not logged in, shouldn't happen

        val replyTo = _replying.value
        val (selfName, selfAvatar) = selfIdentity()
        val (local, sdkMessage) = service.createLocalText(
            text = text,
            conversationId = conversationId,
            selfAccountId = selfId,
            senderName = selfName,
            senderAvatar = selfAvatar,
        )
        // Temporary messages also need to have references: in the few hundred milliseconds before they are sent successfully,
        // The reference block should already be displayed on the bubble, otherwise it will "not appear at first, and then suddenly grow"
        val outgoing = if (replyTo == null) {
            local
        } else {
            local.copy(replyToId = replyTo.clientId, quoted = replyTo)
        }

        // Get @ data before sending: **must be done before resetting the draft**, otherwise the payload will be empty
        val mention = ait.payload()

        _input.value = ""
        _replying.value = null
        // The draft must be cleared: if it is not clear, the next message will inherit the @ of the previous one.
        // `aitManager.reset()` in the old project `ChatBaseFragment` has this function.
        //
        // ⚠️ The order cannot be reversed: `mention` must be taken before reset **, otherwise it will be empty.
        // reset will also reset lastValue to an empty string, aligned with `_input.value = ""`.
        ait.reset()
        store.insertLocal(conversationId, outgoing)
        rebuildItems()

        viewModelScope.launch {
            val sent = if (replyTo == null) {
                service.sendLocal(outgoing, sdkMessage, mention = mention)
            } else {
                service.sendLocalReply(outgoing, sdkMessage, mention = mention)
            }
            if (sent != null) {
                store.replaceLocal(conversationId, outgoing.messageClientId, sent)
            } else {
                store.updateStatus(
                    conversationId = conversationId,
                    clientId = outgoing.messageClientId,
                    status = MessageStatus.FAILED,
                    progress = 0,
                )
            }
            rebuildItems()
            refreshTeamReadCountsAfterSend()
        }
    }

    /**
     * Send a set of pictures.
     *
     * ## Why send multiple pictures at one time instead of calling them one by one?
     *
     * When the user selects 3 pictures at a time, the interface should appear as a group (vertical stacking of design drafts).
     * If you call sendImage one by one, a temporary message will be inserted into each image, and a temporary message will be inserted in the middle.
     * A UI reorganization - the group may be split into two (the first one is on the screen before the latter one is inserted).
     *
     * So here, N temporary messages are inserted into the Store at once and then sent concurrently.
     *
     * ## Failure handling
     *
     * If a certain card fails, only that card will be marked red, and the others will succeed as usual - it cannot be because the second card failed.
     * Just throw away the 1st and 3rd sheets.
     */
    fun sendImages(paths: List<String>) {
        if (isTeamInputBlocked) return
        if (paths.isEmpty()) return
        val selfId = NIMUserService.currentAccountId().orEmpty()
        if (selfId.isBlank()) return
        val (selfName, selfAvatar) = selfIdentity()

        // First create all temporary messages and insert them at once - ensure that they are "a group" on the interface.
        //
        // RunCatching for each picture individually: The path of a certain picture is broken (the file has been cleaned and the format is not supported)
        // The remaining pictures cannot be affected - the user has selected 3 pictures, and it is good to be able to send out 2 pictures.
        val locals = paths.map { path ->
            val size = readImageSize(path)
            runCatching {
            service.createLocalImage(
                path = path,
                width = size.first,
                height = size.second,
                conversationId = conversationId,
                selfAccountId = selfId,
                senderName = selfName,
                senderAvatar = selfAvatar,
            )
            }.getOrNull()
        }.filterNotNull()

        if (locals.isEmpty()) return
        locals.forEach { (local, _) -> store.insertLocal(conversationId, local) }
        rebuildItems()

        locals.forEach { (local, sdkMessage) ->
            viewModelScope.launch {
                val sent = service.sendLocal(
                    local = local,
                    sdkMessage = sdkMessage,
                    onProgress = { percent -> onUploadProgress(local, percent) },
                )
                if (sent != null) {
                    store.replaceLocal(conversationId, local.messageClientId, sent)
                } else {
                    store.updateStatus(
                        conversationId = conversationId,
                        clientId = local.messageClientId,
                        status = MessageStatus.FAILED,
                        progress = 0,
                    )
                }
                rebuildItems()
                refreshTeamReadCountsAfterSend()
            }
        }
    }

    /**
     * Send a file.
     *
     * @param path The absolute path of the local file (copied from SAF to the cache directory)
     * @param fileName The original file name used for display
     */
    fun sendFile(path: String, fileName: String) {
        if (isTeamInputBlocked) return
        val selfId = NIMUserService.currentAccountId().orEmpty()
        if (selfId.isBlank()) return

        val file = File(path)
        if (!file.exists()) return

        val (selfName, selfAvatar) = selfIdentity()
        val (local, sdkMessage) = service.createLocalFile(
            path = path,
            fileName = fileName,
            size = file.length(),
            conversationId = conversationId,
            selfAccountId = selfId,
            senderName = selfName,
            senderAvatar = selfAvatar,
        )
        sendWithProgress(local, sdkMessage)
    }

    /**
     * Send a video.
     *
     * ## Where do width, height and duration come from?
     *
     * Use `MediaMetadataRetriever` to read it from the UI layer and then pass it in.
     * Not reading in VM because reading metadata requires IO and Context.
     * The VM should only manage state orchestration. When the UI layer fails to read, 0 is passed.
     * Bubbles will take up space according to the default ratio (see `VideoBubble`).
     */
    fun sendVideo(path: String, durationMs: Long, width: Int, height: Int) {
        if (isTeamInputBlocked) return
        val selfId = NIMUserService.currentAccountId().orEmpty()
        if (selfId.isBlank()) return
        if (!File(path).exists()) return

        val (selfName, selfAvatar) = selfIdentity()
        val (local, sdkMessage) = service.createLocalVideo(
            path = path,
            durationMs = durationMs,
            width = width,
            height = height,
            conversationId = conversationId,
            selfAccountId = selfId,
            senderName = selfName,
            senderAvatar = selfAvatar,
        )
        sendWithProgress(local, sdkMessage)
    }

    /**
     * Unified arrangement of "on screen first, then sending, and marking red on demand".
     *
     * ## Why take it out?
     *
     * The three sending links for pictures, files and videos are exactly the same except for "how to create temporary messages".
     * The consequences of writing each one are: changing failure handling or progress throttling, only one of them has been changed.
     * The interface shows "failed pictures will be marked in red, failed files will not be marked in red" - it is difficult to find.
     */
    private fun sendWithProgress(local: NIMessage, sdkMessage: V2NIMMessage) {
        val replyTo = _replying.value
        val outgoing = if (replyTo == null) {
            local
        } else {
            local.copy(replyToId = replyTo.clientId, quoted = replyTo)
        }
        _replying.value = null
        store.insertLocal(conversationId, outgoing)
        rebuildItems()

        viewModelScope.launch {
            val sent = if (replyTo == null) {
                service.sendLocal(
                    local = outgoing,
                    sdkMessage = sdkMessage,
                    onProgress = { percent -> onUploadProgress(outgoing, percent) },
                )
            } else {
                service.sendLocalReply(
                    local = outgoing,
                    sdkMessage = sdkMessage,
                    onProgress = { percent -> onUploadProgress(outgoing, percent) },
                )
            }
            if (sent != null) {
                store.replaceLocal(conversationId, outgoing.messageClientId, sent)
            } else {
                store.updateStatus(
                    conversationId = conversationId,
                    clientId = outgoing.messageClientId,
                    status = MessageStatus.FAILED,
                    progress = 0,
                )
            }
            rebuildItems()
            refreshTeamReadCountsAfterSend()
        }
    }

    /**
     * Click the file bubble: download/open.
     *
     * ## Why use system Intent instead of opening within the application?
     *
     * The file types cannot be exhausted (pdf/doc/zip/mp4/…), and each type must be opened in the application.
     * Viewer. Leave it to the system to "open with other applications" is the most stable method, and it is also the method of old projects.
     *
     * If a local file already exists, it will be opened directly; if there is only a URL and it has not been downloaded, you will be prompted to download it first.
     * (The downloader belongs to the P5 "attachment download" scope and will not be implemented again here).
     */
    /** Find the original message loaded in the current session, used to reference the media and click back to the existing viewer.*/
    fun findMessageByClientId(clientId: String): NIMessage? =
        store.snapshot(conversationId).firstOrNull { it.messageClientId == clientId }

    fun openFile(message: NIMessage) {
        val file = message.content as? Content.File ?: run {
            NIMLog.w("FileOpenDebug", "openFile ignored: not file content, clientId=${message.messageClientId}")
            return
        }
        NIMLog.i(
            "FileOpenDebug",
            "openFile start clientId=${message.messageClientId} name=${file.name} path=${file.path} url=${file.url} status=${message.status}",
        )
        // Align old projects ChatUtils.openFile: already exists locally (SDK path or cached downloaded file)
        // Call the system viewer directly without re-downloading.
        val target = File(cacheDirForFile(message.messageClientId, file.name), file.name ?: message.messageClientId)
        val localPath = sequenceOf(file.path, target.absolutePath)
            .firstOrNull { it.isNotBlank() && File(it).isFile }
        if (localPath != null) {
            NIMLog.i("FileOpenDebug", "openFile local hit clientId=${message.messageClientId} path=$localPath")
            _fileToOpen.tryEmit(localPath)
            return
        }
        if (file.url.isBlank()) {
            NIMLog.w("FileOpenDebug", "openFile no url clientId=${message.messageClientId}")
            return
        }
        if (!openingFileIds.add(message.messageClientId)) {
            NIMLog.i("FileOpenDebug", "openFile already downloading clientId=${message.messageClientId}")
            return
        }
        NIMLog.i("FileOpenDebug", "openFile downloading clientId=${message.messageClientId} target=${target.absolutePath}")
        target.parentFile?.mkdirs()
        _fileDownloadProgress.value = _fileDownloadProgress.value + (message.messageClientId to 0)
        attachmentService.download(
            url = file.url,
            path = target.absolutePath,
            onProgress = { progress ->
                val clamped = progress.coerceIn(0, 100)
                _fileDownloadProgress.value = _fileDownloadProgress.value + (message.messageClientId to clamped)
                NIMLog.d("FileOpenDebug", "openFile progress clientId=${message.messageClientId} progress=$clamped")
            },
            onSuccess = { path ->
                openingFileIds.remove(message.messageClientId)
                _fileDownloadProgress.value = _fileDownloadProgress.value - message.messageClientId
                val finalPath = path.ifBlank { target.absolutePath }
                NIMLog.i("FileOpenDebug", "openFile download success clientId=${message.messageClientId} path=$finalPath")
                _fileToOpen.tryEmit(finalPath)
            },
            onFailure = { error ->
                openingFileIds.remove(message.messageClientId)
                _fileDownloadProgress.value = _fileDownloadProgress.value - message.messageClientId
                NIMLog.e("FileOpenDebug", "openFile download failed clientId=${message.messageClientId} error=$error")
                _tips.trySend(Tip.FileOpenFailed)
            },
        )
    }

    private fun cacheDirForFile(clientId: String, name: String): String =
        File(getApplication<Application>().cacheDir, "message_files").apply { mkdirs() }.absolutePath


    /*
     * Video playback has been changed to **in-app full screen playback** (see `VideoPlayerScreen`),
     * No longer take the path of "leaving it to the system player".
     *
     * The original `openVideo()` had three flaws and has been removed:
     * 1. Bounce out of the app and the user cannot return to the chat
     * 2. Only the local path is recognized, and the video sent by the other party (only the URL) cannot be clicked at all.
     * 3. No progress bar, no replay after playback
     */

    /**
     * One-time event of "Please use system application to open this file".
     *
     * ## Why use events instead of startActivity directly here?
     *
     * VM should not hold Context for interface jumps (architectural constraints: VM only cares about status and orchestration).
     * The `Intent` is called by ChatScreen after receiving the event, and the VM remains single-testable.
     */
    private val _fileToOpen = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val fileToOpen: SharedFlow<String> = _fileToOpen.asSharedFlow()
    /**
     * Upload progress callback (with throttling).
     *
     * ## Why should we reduce expenditure?
     *
     * The SDK will call back the progress every time it completes transmitting a fragment. A 5MB image may call back dozens of times.
     * Each callback `rebuildItems()` will regroup the entire message list and recalculate the time separation.
     * The longer the list, the more stuck it gets - and the progress bar only needs to "look like it's moving", it doesn't need to be accurate every frame.
     *
     * So it only updates when the **percentage integer changes**, and **2% first level**:
     * 50 callbacks trigger a maximum of 50 UI updates instead of hundreds.
     *
     * ## Why use updateStatus instead of rebuilding the list
     *
     * `MessageStore.updateStatus` only changes the `progress` field of a message,
     * Does not change the list structure (the order, grouping, and time separation remain unchanged).
     * But a reorganization will still be triggered because the value of `StateFlow` has changed.
     *
     * There is no further optimization of "updating only a single row" here: the progress only changes within a few seconds of sending,
     * At that time, the list will generally not exceed one or two hundred items, and the overall recalculation cost is acceptable.
     * If you really encounter lag, split `StateFlow` according to the row.
     */
    private fun onUploadProgress(local: NIMessage, percent: Int) {
        // 2% first level + first and last must be updated (0 and 100 are each meaningful)
        val stepped = (percent / PROGRESS_STEP) * PROGRESS_STEP
        if (stepped != 0 && stepped != 100 && stepped == lastProgress[local.messageClientId]) {
            return
        }
        lastProgress[local.messageClientId] = stepped

        store.updateStatus(
            conversationId = conversationId,
            clientId = local.messageClientId,
            status = MessageStatus.SENDING,
            progress = stepped.coerceIn(0, 100),
        )
        rebuildItems()
    }

    /** Record the last reported progress level of each message for throttling*/
    private val lastProgress = HashMap<String, Int>()

    /**
     * Read the pixel size of the image.
     *
     * ## Why do we need to pass the size to SDK?
     *
     * The width and height of the picture message will be sent to the peer along with the message body. If it is not transmitted, the peer will not know how big the picture is when it receives it.
     * There is no way to occupy the image in proportion before the image is downloaded, and "draw a square first, then jump" will appear.
     *
     * Use `inJustDecodeBounds = true` to read only header information, **not decode pixels**,
     * So it is very fast and does not occupy memory.
     *
     * Returns (0, 0) if reading fails and leaves it to the SDK to handle.
     */
    private fun readImageSize(path: String): Pair<Int, Int> {
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(path, options)
        return options.outWidth to options.outHeight
    }

    /**
     * Resend failed messages.
     *
     * It is necessary to re-create an SDK message (the clientId of the original message has been rejected by the server once.
     * Multiplexes may be discarded as duplicate messages).
     */
    fun resend(local: NIMessage) {
        val text = (local.content as? Content.Text)?.text ?: return
        store.remove(conversationId, local.messageClientId)
        setInput(text)
        sendText()
    }

    /** Report "whether at the bottom" by MessageList.*/
    fun onAtBottomChange(atBottom: Boolean) {
        val current = _state.value
        if (current.isAtBottom == atBottom) return
        _state.value = current.copy(isAtBottom = atBottom)
    }

    // ────────────────────────────────────────────────────────────
    // Long press menu
    // ────────────────────────────────────────────────────────────

    /**
     * Long press a message to open the menu.
     *
     * At the same time, check the emoticon response of this message - the response is not displayed in the menu.
     * However, the user may want to check “who has clicked” immediately, so check it in advance to save yourself a wait.
     */
    /**
     * Turn on the long press overlay.
     *
     * @param emojiOnly true = Only emoticons are displayed, no action items are displayed.
     *
     * Align the two entries of the old project:
     * - Long press on message → `showMessagePopMenu` (full menu) → false
     * - Click "+" below the bubble → `showEmojiOnlyPopMenu` (only emoticons) → **true**
     */
    fun openMenu(
        message: NIMessage,
        anchor: Rect,
        emojiOnly: Boolean = false,
        imageRun: List<NIMessage> = emptyList(),
        pressedImage: NIMessage? = null,
    ) {
        _state.value = _state.value.copy(
            menuMessage = message,
            menuAnchor = anchor,
            menuImageRun = imageRun,
            menuPressedImage = pressedImage,
            // Start from the first-level menu every time: it has been cleared when closing the menu, so write it explicitly again here.
            // Prevent "long-pressing again on the same message" from retaining the last expanded state
            menuMoreExpanded = false,
            menuEmojiOnly = emojiOnly,
            menuEmojiPanelShiftDownPx = 0,
        )
        loadReactionsFor(message)
    }

    /** Close the menu (click on the blank space of the mask or select the operation)*/
    fun closeMenu() {
        _state.value = _state.value.copy(
            menuMessage = null,
            menuAnchor = Rect.Zero,
            menuImageRun = emptyList(),
            menuPressedImage = null,
            menuMoreExpanded = false,
            menuEmojiPanelShiftDownPx = 0,
        )
    }

    /**
     * Expand/collapse the "More" secondary menu.
     *
     * ## Why switch instead of "can only expand"
     *
     * The second-level menu will cover the first-level "reply/forward" and other commonly used items. After the user mistakenly clicks more
     * If you want to go back to one level, you can only close the entire menu without "folding" and press and hold again——
     * That is equivalent to amplifying one accidental touch into three operations.
     */
    fun toggleMenuMore() {
        _state.value = _state.value.copy(
            menuMoreExpanded = !_state.value.menuMoreExpanded,
        )
    }

    /**
     * Update the cumulative overall downward movement of the expression reply panel when it is expanded.
     *
     * Only increase but not decrease: keep the current position after closing the expression panel to avoid the floating layer jumping back; reopen or close it
     * Cleared by [openMenu] / [closeMenu] when using menu.
     */
    fun syncEmojiPanelShiftDown(shiftPx: Int) {
        val positiveShift = shiftPx.coerceAtLeast(0)
        if (positiveShift <= _state.value.menuEmojiPanelShiftDownPx) return
        _state.value = _state.value.copy(
            menuEmojiPanelShiftDownPx = positiveShift,
        )
    }

    /**
     * Add/cancel an emoticon response.
     *
     * ## Why is it "switch" instead of "can only add"
     *
     * When a user clicks on an emoticon that he has already clicked, the expected result is "cancel" rather than "click again."
     * This is a common behavior for all IMs (the same for WeChat, Slack, and Discord).
     *
     * ## Why change the local first and then send the request?
     *
     * Click on the expression to get **immediate feedback**. If the network changes again after the network comes back, the user will think that the click has not been made.
     * Then click several times.
     *
     * Roll back after failure - but there must be a prompt when rolling back, otherwise the user will see the emoticon flash and disappear.
     * Would think it was a bug. Here, the log is written after the rollback, and the interface will be naturally corrected by the next query.
     */
    fun toggleReaction(message: NIMessage, index: Long) {
        // ══ ① Operability judgment (align with old project MessageReactionSupport.canOperate)══
        //
        // The old project has four levels: type whitelist / not withdrawn / not sent failed / sent successfully.
        // Before the new project, there was only one serverId, so the withdrawal message could also be clicked with an emoticon.
        // Now use MessageReactionSupport in a unified manner and share the same set of conditions with the pull side.
        if (!MessageReactionSupport.canOperate(message)) {
            // Give a prompt instead of returning silently - otherwise nothing happens when the user clicks on the emoticon.
            // You will think that the function is broken
            _tips.trySend(Tip.ReactionFailed)
            return
        }
        if (!UnicodeEmojiCatalog.isValidWireId(index)) return
        // Before obtaining a complete raw snapshot, you are not allowed to judge "my" status and modify the agreement out of thin air.
        if (reactionLedgerStatus[message.messageClientId] != ReactionLedgerStatus.READY_COMPLETE) {
            _tips.trySend(Tip.ReactionFailed)
            return
        }

        // ══ ② Press the raw key atom to occupy the mutation token ══
        //
        // Add a new one and occupy "current message reference + current account + wireId"; cancel it and occupy this
        // Under canonical semantics, all my raw contributions are avoided, so only one is deleted when aliases coexist.
        val msgKey = message.messageClientId
        val selfId = NIMUserService.currentAccountId().orEmpty()
        if (selfId.isBlank()) return
        val ledger = reactionLedger[msgKey].orEmpty()
        val entry = UnicodeEmojiCatalog.byWireId(index) ?: return
        val selfContributions = ledger.filter { raw ->
            raw.operatorId == selfId &&
                (ReactionResolver.resolve(raw) as? com.netease.yunxin.kit.chatcore.message.ReactionResolution.Known)
                    ?.entry?.canonicalKey == entry.canonicalKey
        }
        val existing = _state.value.reactions[msgKey].orEmpty().firstOrNull { it.index == index }
        val wasMine = selfContributions.isNotEmpty() || existing?.mine == true
        val refer = ReactionMessageRefer(
            clientId = msgKey,
            serverId = message.messageServerId,
        )
        val rawKeys = if (wasMine) {
            selfContributions.map { it.rawKey }.toSet().ifEmpty {
                setOf(RawReactionKey(refer, selfId, index))
            }
        } else {
            setOf(RawReactionKey(refer, selfId, index))
        }
        val mutationToken = reactionMutations.tryAcquire(rawKeys) ?: return
        val accountAtStart = selfId

        val current = _state.value.reactions[msgKey].orEmpty()

        // ══ ③ Optimistic update: add/remove your vote first ══
        //
        // selfId has been confirmed to be non-null during the token calculation phase, and optimistic updates and protocol writes use the same account.
        val optimistic = applyReactionDelta(current, index, selfId, added = !wasMine)
        _state.value = _state.value.copy(
            reactions = _state.value.reactions + (msgKey to optimistic),
        )

        viewModelScope.launch {
            val ok = if (wasMine) {
                // Canonical semantics may correspond to multiple alias/raw indexes and must be canceled accurately one by one.
                val indexes = selfContributions.map { it.rawIndex }.distinct()
                indexes.isNotEmpty() && indexes.all { rawIndex ->
                    reactionService.remove(conversationId, message.messageClientId, rawIndex)
                }
            } else {
                reactionService.add(conversationId, message.messageClientId, index)
            }
            // Only the token for this operation is released; the old callback cannot release the lock for the new operation.
            reactionMutations.release(mutationToken)
            if (accountAtStart != NIMUserService.currentAccountId().orEmpty()) return@launch
            if (!ok) {
                // Roll back to the way it was before the operation
                _state.value = _state.value.copy(
                    reactions = _state.value.reactions + (msgKey to current),
                )
                NIMLog.w(TAG, "toggleReaction failed, index=$index")
                _tips.trySend(Tip.ReactionFailed)
            }
        }
    }

    /**
     * Cancel the original contribution of the current account to an unknown quick comment.
     *
     * Only allow you to accurately cancel your own records by pressing rawIndex + serverExtension, and do not try to reverse Unicode;
     * If unknown records are contributed or text displayed by others, they will not participate in known aggregation.
     */
    fun removeUnknownReaction(
        message: NIMessage,
        rawIndex: Long,
        serverExtension: String?,
    ) {
        if (!MessageReactionSupport.canOperate(message)) {
            _tips.trySend(Tip.ReactionFailed)
            return
        }
        val msgKey = message.messageClientId
        if (reactionLedgerStatus[msgKey] != ReactionLedgerStatus.READY_COMPLETE) {
            _tips.trySend(Tip.ReactionFailed)
            return
        }
        val selfId = NIMUserService.currentAccountId().orEmpty()
        if (selfId.isBlank()) return
        val raw = reactionLedger[msgKey].orEmpty().firstOrNull {
            it.operatorId == selfId &&
                it.rawIndex == rawIndex &&
                it.serverExtension == serverExtension
        } ?: return
        val token = reactionMutations.tryAcquire(setOf(raw.rawKey)) ?: return
        // Unknown records only retain raw identities; cancel the precise rawIndex and do not map it to a known wireId.
        val current = _state.value.unknownReactions[msgKey].orEmpty()
        val optimistic = current.mapNotNull { item ->
            if (item.rawIndex != rawIndex || item.serverExtension != serverExtension) {
                item
            } else {
                val operators = item.operators - selfId
                if (operators.isEmpty()) null
                else item.copy(operators = operators, selfId = selfId)
            }
        }
        _state.value = _state.value.copy(
            unknownReactions = _state.value.unknownReactions + (msgKey to optimistic),
        )
        viewModelScope.launch {
            val ok = reactionService.remove(conversationId, msgKey, rawIndex)
            reactionMutations.release(token)
            if (!ok) {
                _state.value = _state.value.copy(
                    unknownReactions = _state.value.unknownReactions + (msgKey to current),
                )
                _tips.trySend(Tip.ReactionFailed)
            }
        }
    }

    /**
     * Notification compensation: Recheck the expression of a certain message as a whole (aligned with the old project `loadQuickCommentsForNotification`).
     *
     * ## Why is it "check all" instead of "incremental addition and subtraction"
     *
     * When the message is not in the local list, there is no local expression baseline for this message.
     * If you do `+1` / `-1` on a single comment in the notification, you will get the wrong number
     * (Really 8 people have clicked, but 1 is displayed).
     *
     * Therefore, it must be rechecked as a whole, and the local value **replaced** with the server-side result.
     *
     * ##Why is it unlocked easily?
     *
     * If the operation clicked by the local terminal happens to encounter this message and is not local,
     * Currently only used as transitional protection: the complete solution should be changed to raw contribution key + mutation token
     * Management, this collection cannot be regarded as protocol status before the raw ledger is implemented.
     * The old key added in `toggleReaction` will remain forever, causing this emoticon to no longer be clickable.
     * Clear all here.
     */
    private fun refreshOneMessageReactions(
        clientId: String,
        refer: V2NIMMessageRefer,
        index: Long,
    ) {
        viewModelScope.launch {
            // ⚠️ You must use queryByClientId, you cannot find the serverId from the store yourself.
            //
            // The premise for this method to be called is that "the message is not in the store"——
            // Go to the store to find the serverId and you will never find it (target is always null).
            // The result is map[null] = empty, and the compensation becomes "clear the local expressions".
            // queryByClientId internally uses queryMessageByClientId from the SDK native library
            // Get the message and solve the serverId yourself, without the caller knowing this layer.
            val comments = reactionService.queryByClientId(conversationId, clientId, refer)
            val projection = aggregateProjection(comments)
            val list = projection.known
            // Even if it is found empty, it must be written: empty means "no one clicked it", overwriting any dirty values ​​that may exist locally.
            _state.value = _state.value.copy(
                reactions = _state.value.reactions + (clientId to list),
                unknownReactions = _state.value.unknownReactions + (clientId to projection.unknown),
            )
            // Compensation queries do not hold local mutation tokens; query results only update the complete ledger.
            NIMLog.d(TAG, "reaction compensation refreshed: " + clientId + ", " + list.size + " kinds")
        }
    }

    /** Check the emoticon response to a message*/
    /**
     * Check the emoticon of a message (used when opening the long press menu).
     *
     * ## ⚠️ Must have in-transit protection, otherwise optimistic updates will be overwritten
     *
     * 2026-12-11 User feedback "Clicking two emoticons together only displays one, as if it has been replaced":
     * ```
     * t0 point A → optimistic [A] → issue add(A)
     * t1 Open the menu → loadReactionsFor → Check the server (only A) → Cover to [A]
     * t2 point B → optimistic [A, B] → issue add(B)
     * Open the menu again in t3 → loadReactionsFor → Check the server (maybe only A) → **cover to [A], B is gone**
     * ```
     *
     * `openMenu` will call this method every time, so when clicking the second emoticon from the menu,
     * It must be checked and covered first.
     */
    private fun loadReactionsFor(message: NIMessage) {
        if (message.messageServerId.isBlank()) return
        val clientId = message.messageClientId
        viewModelScope.launch {
            // There are still requests for this message in progress → Don’t check, wait for notification to come back
            if (hasReactionInFlight(clientId)) return@launch
            val accountAtStart = NIMUserService.currentAccountId().orEmpty()
            val generation = ++reactionGeneration
            reactionLedgerStatus[clientId] = ReactionLedgerStatus.LOADING
            val result = reactionService.queryWithStatus(conversationId, listOf(clientId))
            // The query must still belong to the current account/session/generation when returned; the old callback must not overwrite the new state.
            if (generation != reactionGeneration ||
                accountAtStart != NIMUserService.currentAccountId().orEmpty() ||
                hasReactionInFlight(clientId)
            ) {
                reactionLedgerStatus[clientId] = ReactionLedgerStatus.STALE
                return@launch
            }

            val comments = result.commentsByClientId[clientId].orEmpty()
            if (clientId in result.completeClientIds) {
                reactionLedger[clientId] = comments.mapNotNull { comment ->
                    ReactionResolver.fromSdk(
                        comment = comment,
                        accountId = accountAtStart,
                        visitId = conversationId,
                        queryGeneration = generation,
                    )
                }
                reactionLedgerStatus[clientId] = ReactionLedgerStatus.READY_COMPLETE
            } else {
                reactionLedgerStatus[clientId] = if (result.success) {
                    ReactionLedgerStatus.STALE
                } else {
                    ReactionLedgerStatus.FAILED
                }
            }

            // query has been normalized into clientId index (see ReactionService.queryWithStatus)
            val serverProjection = aggregateProjection(comments)
            _state.value = _state.value.copy(
                reactions = _state.value.reactions + (
                    clientId to mergeServerResult(clientId, serverProjection.known)
                ),
                unknownReactions = _state.value.unknownReactions + (
                    clientId to serverProjection.unknown
                ),
            )
            if (clientId in result.completeClientIds) loadedReactionKeys.add(clientId)
        }
    }

    /**
     * Batch refresh the emoticon responses of all messages in the current list.
     *
     * ## Why not check it item by item?
     *
     * There are 30 items on one screen, and checking each item means 30 calls. SDK's `getQuickCommentList`
     * Support batch processing and get it done in one go.
     *
     * ##Why only refresh those with serverId?
     *
     * The message just sent locally has not been uploaded to the server yet, so it is impossible for anyone to click on it.
     */
    internal fun refreshReactions(force: Boolean = false) {
        // Pass clientId (the query entry only recognizes the client ID); only messages that have been uploaded to the server will receive a response.
        //
        // ⚠️ Use canQuery to filter and share the same set of conditions with the click side (old projects are also shared):
        // The withdrawn and sending messages should not have expressions in the first place, so checking them would be in vain.
        val snapshot = store.snapshot(conversationId)
        val targets = snapshot.filter { MessageReactionSupport.canQuery(it) }
        if (targets.isEmpty()) return

        // If it is not mandatory, only check "not yet checked" (aligned with old projects)
        // `!isLoaded()` judgment of `loadQuickComments`).
        //
        // When to force: After offline synchronization. During that period, there was no real-time notification of changes in other people’s expressions.
        // Those that have been loaded must also be rechecked, otherwise they will never be made up.
        val clientIds = targets
            .map { it.messageClientId }
            .filter { force || it !in loadedReactionKeys }
        if (clientIds.isEmpty()) return

        viewModelScope.launch {
            val accountAtStart = NIMUserService.currentAccountId().orEmpty()
            val generation = ++reactionGeneration
            clientIds.forEach { reactionLedgerStatus[it] = ReactionLedgerStatus.LOADING }
            // ══ Batch query (new protocol batch raw snapshot) ══
            //
            // Consequences of not batching: When there are many messages (for example, 200 messages), the single request body is too large.
            // Hitting QUERY_TIMEOUT_MS = 5000 timeout → returns empty map →
            // All emoticons on the interface disappeared at once, and the user thought the data was lost.
            val merged = HashMap<String, List<V2NIMMessageQuickComment>>()
            // This "query successful" message (regardless of whether there is an emoticon or not) - only these can be marked as loaded
            val confirmed = mutableSetOf<String>()
            clientIds.chunked(REACTION_QUERY_BATCH_SIZE).forEach { batch ->
                val result = reactionService.queryWithStatus(conversationId, batch)
                if (generation != reactionGeneration ||
                    accountAtStart != NIMUserService.currentAccountId().orEmpty()
                ) {
                    batch.forEach { reactionLedgerStatus[it] = ReactionLedgerStatus.STALE }
                    return@launch
                }
                val r = result.commentsByClientId
                // ⚠️ Only merge the part that is "returned successfully and has a complete snapshot".
                //
                // It turns out that `store.snapshot().associate { ... }` is used to fully rebuild.
                // Once a batch times out (query returns an empty map), the keys of those messages will be written as
                // Empty list → **The loaded emoticons are cleared**, and the user sees that all emoticons disappear.
                merged += r
                result.completeClientIds.forEach { clientId ->
                    val rawContributions = r[clientId].orEmpty().mapNotNull { comment ->
                        ReactionResolver.fromSdk(
                            comment = comment,
                            accountId = NIMUserService.currentAccountId().orEmpty(),
                            visitId = conversationId,
                            queryGeneration = generation,
                        )
                    }
                    reactionLedger[clientId] = rawContributions
                    reactionLedgerStatus[clientId] = ReactionLedgerStatus.READY_COMPLETE
                }
                batch.filter { it !in result.completeClientIds }.forEach { clientId ->
                    if (result.success) {
                        reactionLedgerStatus[clientId] = ReactionLedgerStatus.STALE
                    } else {
                        reactionLedgerStatus[clientId] = ReactionLedgerStatus.FAILED
                    }
                }
                confirmed += result.completeClientIds
            }
            if (merged.isEmpty() && confirmed.isEmpty()) return@launch

            val current = store.snapshot(conversationId)
            val updated = HashMap<String, List<ReactionItem>>()
            val updatedUnknown = HashMap<String, List<UnknownReactionItem>>()
            current.forEach { msg ->
                val clientId = msg.messageClientId
                // Only the messages "This query is successful" will be updated/marked
                if (clientId !in confirmed) return@forEach
                // Messages with operations in progress cannot be overwritten (see mergeServerResult description)
                if (hasReactionInFlight(clientId)) return@forEach

                val serverProjection = aggregateProjection(merged[clientId].orEmpty())
                updated[clientId] = mergeServerResult(
                    clientId = clientId,
                    // queryWithStatus has been normalized into clientId index
                    server = serverProjection.known,
                )
                updatedUnknown[clientId] = serverProjection.unknown
                // ⚠️ The mark loaded is "checked successfully", not "has expression".
                //
                // The SDK **does not return key** for messages without expressions. If only judged by merged,
                // This type of message will never enter the cache → recheck every time it is refreshed (30 messages per screen)
                // If there is no expression in 25 items, just check 25 more items each time, which is a waste).
                loadedReactionKeys.add(clientId)
            }
            if (updated.isEmpty()) return@launch
            _state.value = _state.value.copy(
                reactions = _state.value.reactions + updated,
                unknownReactions = _state.value.unknownReactions + updatedUnknown,
            )
        }
    }

    /**
     * Whether this message has an emoticon or not mutation is still on the way.
     *
     * Based on the messageRefer in the raw key, it does not rely on the string spelling key on the UI side.
     */
    private fun hasReactionInFlight(clientId: String): Boolean =
        reactionMutations.activeRawKeys().any { it.messageRefer.clientId == clientId }

    /**
     * Merge server results into local state.
     *
     * ## ⚠️ The local cannot be cleared when the server is empty (2026-12-11 online issue)
     *
     * One of the root causes of user feedback that "clicking two emoticons only displays one, as if it has been replaced":
     * ```
     * t0 point A → optimistic [A] → issue add(A)
     * t1 Open the menu → Check the server (not yet in the library) → Return empty
     *                → The whole cover is [] ← A flashes and disappears
     * ```
     *
     * The eventual consistency of the SDK means that "the server is empty" ≠ "no one really clicks".
     * When the local value is available but the server is empty, keep the local value and wait for notification/next refresh to converge naturally.
     */
    private fun mergeServerResult(
        clientId: String,
        server: List<ReactionItem>,
    ): List<ReactionItem> {
        if (server.isNotEmpty()) return server
        return _state.value.reactions[clientId].orEmpty()
    }

    /**
     * Handle real-time notification of expression responses (aligned with the old project `ChatBaseFragment.onReactionNotification`).
     *
     * ## Why is it "increment" instead of "recheck this message"
     *
     * The notification itself brings all the information (operatorId / index / ADD or REMOVE),
     * Just change the local aggregation results directly. Rechecking requires a network round trip, and the emoticon will be significantly delayed in appearing.
     *
     * ## Why do nothing when the message is not found?
     *
     * The old project will use `loadQuickCommentsForNotification` to pull back the message.
     * The new project is currently simplified: the message is not in the list, indicating that the user is not looking at it.
     * Wait for the next `refreshReactions()` (page turning/offline synchronization/re-enter session) to be added naturally.
     *
     * The cost of this simplification: If the user happens to be reading that message, but it is not yet available in the local store
     * (For example, if it has just been deleted and restored by another terminal), the emoticon will appear one beat later. Acceptable.
     *
     * ⚠️ Cooperation with optimistic updates: Optimism has been added once when I clicked on it myself.
     * The SDK will push an ADD notification back later. If there is an unconditional `+1` here, it will become 2 copies.
     * So first judge "whether this is what I just ordered" based on the identity of the current account and operatorId.
     * But it still needs to be processed - because the notification contains the **facts confirmed by the server**,
     * Using this to override local guessing is more reliable than not handling it (see implementation below).
     */
    private fun handleReactionChanged(notification: V2NIMMessageQuickCommentNotification) {
        val comment = notification.quickComment ?: return
        val refer = comment.messageRefer ?: return
        val clientId = refer.messageClientId
        if (clientId.isBlank()) return
        // Expression changes in other conversations have nothing to do with the current page
        if (refer.conversationId != null && refer.conversationId != conversationId) return

        // Is this message in the current list?
        val exists = store.snapshot(conversationId).any { it.messageClientId == clientId }
        if (!exists) {
            // ══ Compensation path (aligned with old project `loadQuickCommentsForNotification`)══
            //
            // When the message is not in the local list, you cannot increment a single comment in the notification:
            // There is no local baseline. Adding "+1" to the empty list can only get "1".
            // The reality may be "8". This error number will hang until the next full refresh.
            //
            // The old project method is: pull the message back → recheck **all** emoticons of this article
            // → Whole replacement. Here is the equivalent implementation: only check emoticons (the message itself is not in the list,
            // After checking, there are no rows to display, so there is no need to pull it).
            refreshOneMessageReactions(clientId, refer, comment.index)
            return
        }

        val current = _state.value.reactions[clientId].orEmpty()
        // Pass the operatorId in the notification (the same as the old project `reactionState.remove(operatorId, index)`):
        // Click "Who" to add or delete accurately, no more using bySelf Boolean guessing.
        val operatorId = comment.operatorId.orEmpty()
        if (operatorId.isBlank()) return
        val updated = when (notification.operationType) {
            V2NIMMessageQuickCommentType.V2NIM_MESSAGE_QUICK_COMMENT_TYPE_ADD ->
                ReactionMerge.apply(current, comment.index, operatorId, added = true)

            V2NIMMessageQuickCommentType.V2NIM_MESSAGE_QUICK_COMMENT_TYPE_REMOVE ->
                ReactionMerge.apply(current, comment.index, operatorId, added = false)

            else -> return
        }
        // Notifications do not hold mutation tokens; operation callbacks are responsible for releasing their own tokens.
        _state.value = _state.value.copy(
            reactions = _state.value.reactions + (clientId to updated),
        )
        NIMLog.d(TAG, "reaction notification applied: ${notification.operationType}")
    }

    /**
     * Handle Mark status changes.
     *
     * ## Who generated this event
     *
     * `MessageEventBridge.onMessagePinNotification`, from SDK
     * `V2NIMMessagePinNotification`. The following situations will be promoted:
     * - Long press on the local side to mark/cancel (the SDK will also push it once after `toggleMark` is successful)
     * - Other terminal (another device with the same account)
     * - Someone else in the group marked a message
     *
     * ## Why can’t we just look at the results of `toggleMark`
     *
     * `toggleMark` only covers "active operation on this side". Others Mark, other terminals cancel, this terminal
     * Only known through this notification. If not processed:
     * - Someone else marked it → I can’t see the mark here
     * - Canceled on other terminals → My icon remains hanging until restarted
     *
     * ## Why use `marked` in the event directly instead of repulsing?
     *
     * The event itself has a final state (`pinState`), and we only need to change "a Boolean for a message".
     * Repulling the Mark list requires two more network round-trips (checking Mark + checking message text),
     * Just to change a local Boolean is not cost-effective.
     *
     * Note that `toggleMark` will also go here on success - it's **idempotent**:
     * The local value is already the target value. If `setMarked` internally determines the same, it will be skipped.
     * Reorganization will not be triggered repeatedly.
     */
    private suspend fun handleMarkChanged(event: MessageEvent.MarkChanged) {
        if (event.conversationId != conversationId) return
        if (event.clientId.isBlank()) return

        // Synchronously maintain the collection cache to ensure that "late-arriving messages" can also be marked by rebuildItems
        applyMarkedState(event.clientId, event.marked, event.operatorId)

        store.setMarked(conversationId, event.clientId, event.marked)
        rebuildItems()
        NIMLog.d(TAG, "mark changed: ${event.clientId} -> ${event.marked}")
    }

    /**
     * Synchronize Mark status cache and operator information.
     *
     * The caller is responsible for synchronizing [MessageStore]'s `isMarked` and `rebuildItems()`;
     * This method only updates the reconstruction inputs of "collection + operator account + display name".
     */
    private suspend fun applyMarkedState(clientId: String, marked: Boolean, operatorId: String) {
        if (!marked) {
            markedClientIds = markedClientIds - clientId
            markedOperatorIds = markedOperatorIds - clientId
            markOperatorNames = markOperatorNames - clientId
            return
        }

        markedClientIds = markedClientIds + clientId
        if (operatorId.isBlank()) {
            NIMLog.w(TAG, "mark changed without operatorId: $clientId")
            // The old event lacks the operator: re-pulse the pin list to fill in the operator to avoid displaying the wrong name.
            syncMarkedMessages()
            return
        }
        markedOperatorIds = markedOperatorIds + (clientId to operatorId)
        markOperatorNames = markOperatorNames + resolveMarkOperatorNames(
            mapOf(clientId to operatorId),
        )
    }

    /**
     * Handle group read receipt changes.
     *
     * ## Data is taken directly from the event without re-pulling.
     *
     * The event has been brought with `receipts` (`MessageEvent.TeamReadReceipt`).
     * The old project `ChatTeamViewModel.onTeamMessageReadReceipts` also uses
     * The entire batch of receipts given by the SDK is directly sent to the UI without sending additional requests.
     *
     * If you don't do this, every time someone in the group reads an article, the entire network will be re-pulled.
     * Also batch by 50 - 100 people can make hundreds of requests in one session.
     */
    private fun handleP2PReadReceipt(event: MessageEvent.ReadReceipt) {
        if (event.conversationId != conversationId) return
        if (event.timestamp > _state.value.peerReadTime) {
            _state.value = _state.value.copy(peerReadTime = event.timestamp)
            rebuildItems()
        }
        viewModelScope.launch { refreshPeerReadTime() }
    }

    private fun handleTeamReadReceipt(event: MessageEvent.TeamReadReceipt) {
        if (event.conversationId != conversationId) return
        if (event.receipts.isEmpty()) return

        store.applyReadCounts(conversationId, event.receipts.associateBy { it.messageClientId })
        rebuildItems()
    }

    /**
     * Get the number of people who have read the group message and write it back.
     *
     * ## When to pull
     *
     * After the message is loaded (after [loadInitial]). Align old projects
     * `ChatRepo.fillMessageExtras`: Messages and receipts are completed in parallel and refreshed once.
     *
     * ## Concurrent merge
     *
     * First screen loading, successful sending, page recovery, and visible item stabilization may all trigger this method at the same time;
     * Each time, all your messages will be rechecked in batches of 50. Here we use in-flight merging:
     * Existing queries are only marked as pending when running, and another round will be added after the current round ends.
     * No longer initiate a second set of the same batch query concurrently.
     *
     * ## The number of people in the group is not used as a query/display condition
     *
     * 2026-12-23 Remove large group protection according to user requirements: no longer use `_state.subtitle` to parse the number of group members.
     * No more skipping queries with 100 people threshold either. Whether to display and the progress are all based on SDK
     * The `readCount/unreadCount` returned by `V2NIMTeamMessageReadReceipt` shall prevail.
     */
    private fun syncTeamReadCounts() {
        if (conversationType != ConversationType.TEAM) {
            NIMLog.d(TAG, "syncTeamReadCounts skipped: type=$conversationType conversationId=$conversationId")
            return
        }
        // There is already a query running: only register "replenish one round after the end" to avoid concurrent and repeated queries.
        if (teamReadCountSyncJob?.isActive == true) {
            teamReadCountSyncPending = true
            NIMLog.d(TAG, "syncTeamReadCounts in-flight, mark pending")
            return
        }
        teamReadCountSyncPending = false
        teamReadCountSyncJob = viewModelScope.launch {
            do {
                teamReadCountSyncPending = false
                syncTeamReadCountsOnce()
            } while (teamReadCountSyncPending && isActive)
        }
    }

    private suspend fun syncTeamReadCountsOnce() {
        // Only check my own posts: other people's messages do not exist "I read a few people"
        val snapshot = store.snapshot(conversationId)
        val selfClientIds = snapshot
            .filter { it.isSelf && it.status != MessageStatus.SENDING }
            .map { it.messageClientId }
        NIMLog.d(
            TAG,
            "syncTeamReadCounts candidates=${snapshot.size} self=${selfClientIds.size} " +
                "ids=${selfClientIds.take(3).joinToString(",") { it.take(8) }}",
        )
        if (selfClientIds.isEmpty()) {
            // This log is very important: you will come here when the group is full of other people’s messages.
            // Users will think that "the function is not effective", but in fact there is no target to display.
            NIMLog.d(TAG, "syncTeamReadCounts: no self messages to query")
            return
        }

        val counts = receiptService.loadTeamReadCounts(conversationId, selfClientIds)
        if (counts.isEmpty()) {
            // There are usually two reasons for not being found, which must be distinguished from the logs:
            // ① The message is not enabled readReceiptEnabled (historical message/sent before upgrade)
            // ② SDK returns failure
            NIMLog.w(
                TAG,
                "syncTeamReadCounts: empty result for ${selfClientIds.size} messages " +
                    "(check readReceiptEnabled on these messages)",
            )
            return
        }

        store.applyReadCounts(conversationId, counts)
        rebuildItems()
        NIMLog.d(TAG, "syncTeamReadCounts done: ${counts.size}/${selfClientIds.size}")
    }

    /**
     * Report "I read" to the server.
     *
     * ## Why must it be sent?
     *
     * If you don't post it, **0 people have read it will always be displayed next to other people's bubbles** - the badge is useless.
     * Align old project `ChatTeamViewModel.sendReceipt` (lines 234–246).
     *
     * ## Three conditions are indispensable.
     *
     * 1. Group chat (single chat uses session-level read time, do not use this set)
     * 2. It is a message sent by someone else (your own message does not need to be reported)
     * 3. It has not been reported yet (`readReceiptSent` is judged by the data layer)
     *
     * Article 3 is judged internally in [ReadReceiptService.sendTeamReceipts]:
     * Every time the list is reorganized, it will reach this point, and the same message will be reported repeatedly regardless of whether it is "sent".
     */
    /**
     * Called when the message line enters the visible combination area of Compose.
     * Align old project MessageReader: Even if the user reads it if it is not "History loading completed",
     * Instead, after the message actually enters the visible list, the original message will be reported one by one/in batches.
     */
    fun markMessageVisible(message: NIMessage) {
        reportReadReceipts(listOf(message))
        // The old project will recheck the number of people who have read these messages when the visible items change; each time Composable
        // It can be seen that the callbacks are triggered one by one, and are combined into one delayed query to avoid request storms during scrolling.
        if (message.isSelf && conversationType == ConversationType.TEAM) {
            scheduleTeamReadCountRefresh()
        }
    }

    /**
     * The group read count is refreshed after successful sending.
     *
     * 2026-12-23 Repair: All sending entrances (text/picture/file/video/voice) are
     * After `store.replaceLocal` falls into the success message and `rebuildItems`, go here uniformly,
     * No longer relies solely on the arrival order of `MessageEvent.Sent`; voice sending is no longer independently called for undetermined types.
     */
    private fun refreshTeamReadCountsAfterSend() {
        if (conversationType == ConversationType.TEAM) {
            syncTeamReadCounts()
        }
    }

    private fun scheduleTeamReadCountRefresh() {
        teamReadCountRefreshJob?.cancel()
        teamReadCountRefreshJob = viewModelScope.launch {
            delay(VISIBLE_READ_RECEIPT_DEBOUNCE_MS)
            syncTeamReadCounts()
        }
    }

    private fun reportReadReceipts(messages: List<NIMessage>) {
        if (conversationType != ConversationType.TEAM && conversationType != ConversationType.P2P) return

        val clientIds = messages
            .filter {
                !it.isSelf &&
                    it.status != MessageStatus.SENDING &&
                    it.readReceiptEnabled &&
                    it.messageClientId !in submittedReadReceiptIds
            }
            .map { it.messageClientId }
        if (clientIds.isEmpty()) return
        // Register clientId before asynchronous review to prevent onPageResumed / visible items / first screen loading
        // The same message enters reportReadReceipts again during review, resulting in repeated reporting.
        submittedReadReceiptIds += clientIds

        viewModelScope.launch {
            // First, the visible message is checked back to the original SDK object by clientId, and then the original object is directly passed to the sending interface.
            // This is the actual path of the old project: ChatViewModel is only responsible for determining "which messages the user has seen".
            // ReadReceiptService is responsible for sending receipts using original SDK messages without losing messageConfig in the middle.
            val rawMessages = service.queryMessagesByClientIds(conversationId, clientIds)
            val selfId = NIMUserService.currentAccountId().orEmpty()
            val visible = rawMessages.filter { it.senderId != selfId }
            if (visible.isEmpty()) {
                // Release the registration when no valid message is found to avoid being mistakenly blocked in subsequent retries.
                submittedReadReceiptIds -= clientIds.toSet()
                return@launch
            }
            if (conversationType == ConversationType.P2P) {
                // Single chat receipt: Align the old project ChatP2PViewModel.sendReceipt,
                // Only the latest one with showRead and createTime > local receiptTime is reported.
                val latest = visible.maxByOrNull { it.createTime } ?: return@launch
                val sent = receiptService.sendP2PReceipt(latest)
                if (!sent) {
                    // Failure allows subsequent page recovery/visible items to be retried.
                    submittedReadReceiptIds -= clientIds.toSet()
                }
                NIMLog.d(
                    TAG,
                    "reportReadReceipts(p2p): conversation=$conversationId requested=${clientIds.size} " +
                        "raw=${rawMessages.size} visible=${visible.size} sent=$sent",
                )
                return@launch
            }
            var sent = true
            visible.forEachIndexed { index, message ->
                if (sent) {
                    val result = receiptService.sendTeamReceipts(listOf(message))
                    if (!result) {
                        // The failed one and subsequent unprocessed ones will be released to allow subsequent retries;
                        // Deduplication has been successfully retained.
                        visible.subList(index, visible.size).forEach { pending ->
                            pending.messageClientId?.let { submittedReadReceiptIds -= it }
                        }
                        sent = false
                    }
                }
            }
            NIMLog.d(
                TAG,
                "reportReadReceipts: conversation=$conversationId requested=${clientIds.size} " +
                    "raw=${rawMessages.size} visible=${visible.size} sent=$sent",
            )
        }
    }

    /**
     * Aggregate the SDK's one-by-one QuickComments into "index + number of people + whether I clicked or not".
     *
     * ## Why aggregation is needed
     *
     * The SDK returns one record per person. Three people order 😂 It’s three pieces,
     * But the interface should only display "😂 3". Without aggregation, there will be three identical icons on the interface.
     *
     * ## Sort (align old project MessageReactionState.sortComments)
     *
     * First sort by `createTime → operatorId → index` three levels, and then aggregate in the order of first appearance.
     *
     * Consequences of not sorting: SDK return order is not guaranteed to be stable (different requests may be different),
     * When the user refreshes the emoticon, he may see the ** position jumping ** and cannot find the one he just clicked on.
     *
     * Arrange by time instead of quantity: the position will jump when the quantity changes, which will also make people unable to find it.
     */
    private data class ReactionProjectionView(
        val known: List<ReactionItem>,
        val unknown: List<UnknownReactionItem>,
    )

    private fun aggregate(comments: List<V2NIMMessageQuickComment>): List<ReactionItem> =
        aggregateProjection(comments).known

    private fun aggregateProjection(comments: List<V2NIMMessageQuickComment>): ReactionProjectionView {
        if (comments.isEmpty()) return ReactionProjectionView(emptyList(), emptyList())
        val selfId = NIMUserService.currentAccountId().orEmpty()
        val generation = reactionGeneration
        val raw = comments.mapNotNull { comment ->
            ReactionResolver.fromSdk(
                comment = comment,
                accountId = selfId,
                visitId = conversationId,
                queryGeneration = generation,
            )
        }
        val projected = ReactionLedgerProjector.project(raw)

        // Strict separation of known and unknown: unknown does not guess Unicode and does not pollute the known count,
        // However, it must be retained as the original protocol projection for display and cancellation by pressing the raw key.
        return ReactionProjectionView(
            known = projected.known.map { projection ->
                ReactionItem(
                    index = projection.entry.wireId,
                    operators = projection.operators,
                    selfId = selfId,
                )
            },
            unknown = projected.unknown.map { projection ->
                UnknownReactionItem(
                    rawIndex = projection.rawIndex,
                    serverExtension = projection.serverExtension,
                    operators = projection.operators,
                    selfId = selfId,
                )
            },
        )
    }

    /**
     * Optimistic update: Add/remove yourself from the operatorId set of an emoticon.
     *
     * ##Why use set instead of count±1
     *
     * The same reason as [ReactionMerge]: just changing the numbers will miscalculate other people's votes.
     * Only the "own" seat is touched here, others' seats will not be affected.
     *
     * Remove the collection from the list when it is empty - "😂 0" should not appear on the interface.
     * Insert to the end when adding: the expression that the user just clicked is placed at the end, and the existing position is not moved.
     */
    private fun applyReactionDelta(
        current: List<ReactionItem>,
        index: Long,
        selfId: String,
        added: Boolean,
    ): List<ReactionItem> {
        if (selfId.isBlank()) return current
        val existing = current.firstOrNull { it.index == index }

        if (added) {
            if (existing == null) {
                return current + ReactionItem(index = index, operators = setOf(selfId), selfId = selfId)
            }
            if (selfId in existing.operators) return current
            return current.map {
                if (it.index == index) it.copy(operators = it.operators + selfId, selfId = selfId) else it
            }
        }

        if (existing == null || selfId !in existing.operators) return current
        val next = existing.operators - selfId
        return if (next.isEmpty()) {
            current.filterNot { it.index == index }
        } else {
            current.map {
                if (it.index == index) it.copy(operators = next, selfId = selfId) else it
            }
        }
    }

    // ────────────────────────────────────────────────────────────
    // Message operations (delete/withdraw)
    // ────────────────────────────────────────────────────────────

    /**
     * Delete a message (local deletion).
     *
     * ## The difference between "delete" and "withdraw"
     *
     * - Delete: Only delete my records, the other party can also see them (SDK's deleteFromLocal)
     * - Withdraw: Neither party can see it, replace it with a prompt (revoke of SDK)
     *
     * Both remain in the menu because the semantics are indeed different -
     * Use "Delete" when the user wants to clear the content on his or her screen.
     * Use "Withdraw" when you want to take back what you sent in error.
     */
    fun deleteMessage(message: NIMessage) {
        if (message.messageServerId.isBlank()) {
            // For local messages that have not been uploaded to the server, just delete the record.
            store.remove(conversationId, message.messageClientId)
            rebuildItems()
            closeMenu()
            return
        }
        viewModelScope.launch {
            val ok = service.delete(
                clientId = message.messageClientId,
                conversationId = conversationId,
                // "Delete" in a private chat will only delete it locally; the other party's records will not be affected.
                deleteFromServer = false,
            )
            if (ok) {
                store.remove(conversationId, message.messageClientId)
                rebuildItems()
            }
            closeMenu()
        }
    }

    /**
     * Withdraw a message.
     *
     * ## Why can only the ones I posted can be withdrawn?
     *
     * This is a server-side rule, not a front-end courtesy. Block the front end first,
     * Prevent the user from clicking "No permission to operate" after clicking - that would be a worse experience.
     */
    fun revokeMessage(message: NIMessage) {
        if (!message.isSelf) return
        viewModelScope.launch {
            val result = service.revoke(
                clientId = message.messageClientId,
                conversationId = conversationId,
            )
            when (result) {
                RevokeResult.SUCCESS -> {
                    // Record the withdrawal time for the 2-minute aging judgment of the "Re-edit" button
                    store.markRevoked(
                        conversationId = conversationId,
                        clientId = message.messageClientId,
                        revokedAtMs = SystemClock.elapsedRealtime(),
                    )
                    rebuildItems()
                }
                // If you fail, you should be prompted and cannot be silent (the old project distinguishes between timeout and failure).
                RevokeResult.TIMEOUT -> _tips.trySend(Tip.RevokeOverTime)
                RevokeResult.FAILED -> _tips.trySend(Tip.RevokeFailed)
            }
            closeMenu()
        }
    }

    /**
     * "Re-edit": Fill the original text of the withdrawal message back into the input box.
     *
     * ## Align old projects `ChatBaseFragment.onReeditRevokeMessage`
     *
     * Trigger path:
     * ```
     * Undo the "Re-edit" button in the prompt onClick
     *   → UI adjustment method
     *   → Verification timeliness
     *   → If passed, fill in the input box, otherwise it will prompt "Time Out"
     * ```
     *
     * ## Differences from the previous version (revised on 2026-12-10)
     *
     * The previous version automatically filled in the original text into the input box when the withdrawal was successful. That is not an old engineering behavior:
     * The old project is "After withdrawing, a blue "Re-Edit" button appears on the prompt bar.
     * **Fill in after the user clicks**." Autofill will make users think that the withdrawal was not successful.
     *
     * ## Three verifications (old project `MessageHelper.revokeMsgIsEdit`)
     *
     * ```java
     * !isReceivedMessage(data) // ① Sent by myself
     * && canRevokeEdit(message) // ② text or rich text
     * && (elapsedRealtime() - data.revokeMsgTime < gapTime) // ③ Within 2 minutes
     * && data.revokeMsgEdit // ④ mark bit
     * ```
     * ① Guaranteed by the button display conditions of the UI (buttons will only be displayed if you send them yourself);
     * ②③ Determine here; ④ This project does not have the concept of "mark bit", which is equivalent to `revoked = true`.
     *
     * @return true = the input box has been filled in; false = timed out or cannot be edited (UI prompts "Time Out")
     */
    fun reeditRevokedMessage(message: NIMessage): Boolean {
        // ② Only supports text (old project `canRevokeEdit`: TEXT or rich text; this project does not have rich text)
        val text = (message.content as? Content.Text)?.text
        if (text.isNullOrBlank()) return false

        // ③ 2 minutes aging. revokedAtMs = 0 means not recorded → strictly judged as uneditable
        if (message.revokedAtMs <= 0L) return false
        val elapsed = SystemClock.elapsedRealtime() - message.revokedAtMs
        if (elapsed >= ChatMetrics.Revoke.REEDIT_WINDOW_MS) return false

        setInput(text)
        return true
    }

    /**
     * Copy a text message.
     *
     * ## Why not write to the clipboard here
     *
     * ViewModel cannot get `Context` (nor **should** get it - Android's `ClipboardManager`
     * Context is required, and holding Activity Context in ViewModel will leak).
     *
     * So here we are only responsible for "judging whether it can be copied + handing over the text",
     * The real `ClipboardManager.setPrimaryClip` is done by the UI layer.
     *
     * ##Why non-text messages are returned directly
     *
     * The menu has been filtered with [LongPressAction.isAllowedFor] (only text appears
     * "Copy"), here is the second insurance: in case the caller bypasses the filter,
     * You cannot also write placeholder strings such as "[image]" into the clipboard.
     *
     * @return the text to be copied; returns null if copying is not possible
     */
    fun textToCopy(message: NIMessage): String? {
        val text = (message.content as? Content.Text)?.text
        return text?.takeIf { it.isNotBlank() }
    }

    /** After successful copying, the UI will call back, pop up a prompt and close the menu*/
    fun onCopied() {
        closeMenu()
        _tips.trySend(Tip.Copied)
    }

    /**
     * Translate a text message.
     *
     * ## The target language takes the current interface language
     *
     * When users switch the App to English, they should see the English translation - this is not "translated into Chinese".
     * But "translated into a language I can understand." So use
     * `.language` of [LocaleController.currentLocale],
     * instead of fixed `zh`.
     *
     * ## No repeated request when translation already exists
     *
     * The menu now displays "Hide Translation/Forward Translation" instead of "Translate"
     * (See `ChatMetrics.LongPressMenu.actionsFor`), so you can't get here normally.
     * But add a layer of judgment to avoid repeated network attempts after UI changes in the future.
     */
    fun translateMessage(message: NIMessage) {
        val text = (message.content as? Content.Text)?.text
        if (text.isNullOrBlank()) {
            closeMenu()
            return
        }
        if (message.translation.isNotBlank()) {
            closeMenu()
            return
        }
        val target = LocaleController.currentLocale().language
        viewModelScope.launch {
            val result = actions.translate(text, target)
            if (result.isNullOrBlank()) {
                _tips.trySend(Tip.TranslateFailed)
            } else {
                store.markTranslation(conversationId, message.messageClientId, result)
                rebuildItems()
            }
            closeMenu()
        }
    }

    /**
     * Hide translation (keep original text).
     *
     * Paired with [translateMessage]: "Translate" reappears in the menu after hiding,
     * If the user clicks again, the request will be made again - because the translation has been cleared.
     *
     * ⚠️ If you need to "open immediately after hiding" (without re-requesting), you have to combine the translation with
     * "Is it visible" is split into two fields. Not worth it at the current stage: translation is a low-frequency operation,
     * Waiting for 1~2 seconds more is far safer than maintaining one more state.
     */
    fun hideTranslation(message: NIMessage) {
        store.markTranslation(conversationId, message.messageClientId, "")
        rebuildItems()
        closeMenu()
    }

    // ────────────────────────────────────────────────────────────
    // Multiple choice
    // ────────────────────────────────────────────────────────────

    /**
     * Enter multi-selection mode, and **the one you just long-pressed is selected by default**.
     *
     * ## Why is it selected by default?
     *
     * The user clicks "Multiple Select" from the long-press menu of a message, and the intention is very clear:
     * "Choose from this one." After entering, you have to click on the same item again to check it.
     * is a redundant repetitive action.
     *
     * ## Types that cannot be selected
     *
     * Tip/notification messages have no meaning of "being forwarded/deleted" (they are not content),
     * So even if you press and hold it, it will only enter the mode and not pre-select.
     */
    fun startSelecting(message: NIMessage?) {
        val content = message?.content
        val selectable = content != null &&
            content !is Content.Tip &&
            content !is Content.Notification
        _state.value = _state.value.copy(
            isSelecting = true,
            selectedIds = if (selectable && message != null) {
                setOf(message.messageClientId)
            } else {
                emptySet()
            },
        )
        closeMenu()
    }

    /** Exit multiple selection and clear selection*/
    fun exitSelecting() {
        _state.value = _state.value.copy(isSelecting = false, selectedIds = emptySet())
    }

    /**
     * Toggle the selected state of a message.
     *
     * Only takes effect in multi-select mode - clicking the bubble when not multi-selecting will "do nothing"
     * (Avoid accidentally touching to change selection).
     */
    fun toggleSelection(message: NIMessage) {
        if (!_state.value.isSelecting) return
        val current = _state.value.selectedIds
        val next = if (message.messageClientId in current) {
            current - message.messageClientId
        } else {
            current + message.messageClientId
        }
        _state.value = _state.value.copy(selectedIds = next)
    }

    /**
     * Delete the selected message.
     *
     * ## Why delete items one by one instead of batch interface?
     *
     * There is no batch deletion interface (`V2NIMMessageService.deleteMessage` only accepts single messages).
     * Delete items serially one by one, and then refresh the list at once - without refreshing in the middle.
     * Otherwise, you will see messages disappearing one by one and visual jitter.
     *
     * Partial failures do not roll back successful ones: deletion is an idempotent operation.
     * Rolling back will cause "it will jump back after it was deleted".
     */
    fun deleteSelected() {
        val ids = _state.value.selectedIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { clientId ->
                service.delete(clientId = clientId, conversationId = conversationId)
            }
            ids.forEach { store.remove(conversationId, it) }
            rebuildItems()
            exitSelecting()
            _tips.trySend(Tip.Deleted)
        }
    }

    /**
     * The selected message object (for forwarding).
     *
     * Get it out by clientId from the current list - in the order of the list,
     * The content forwarded in this way is consistent with what is seen on the interface.
     */
    fun selectedMessages(): List<NIMessage> {
        val ids = _state.value.selectedIds
        if (ids.isEmpty()) return emptyList()
        return store.snapshot(conversationId).filter { it.messageClientId in ids }
    }

    /**
     * Save a message.
     *
     * ## The difference between collection and "Mark"
     *
     * - Mark: This message is marked in **this conversation**, follow the conversation
     * - Favorites: Enter **Global Favorites**, which can be checked across sessions and can be resent.
     *
     * So the two are not mutually exclusive, and users can mark and collect both.
     *
     * ## Why is the session name spelled in ViewModel?
     *
     * Collection items should show "from which session", and the data layer should not know the title of the UI
     * (The title comes from `titleHint` or hidden logic, which is a UI concept).
     */
    fun collectMessage(message: NIMessage) {
        viewModelScope.launch {
            val ok = actions.collect(
                clientId = message.messageClientId,
                conversationId = conversationId,
                senderName = message.senderName,
                conversationName = _state.value.title,
            )
            _tips.trySend(if (ok) Tip.Collected else Tip.CollectFailed)
            closeMenu()
        }
    }

    /**
     * Mark/Unmark a message.
     *
     * ## Why request first and then update the list after success?
     *
     * On the other hand (optimistic update), when the network is slow, users will see "marked" stay for a few seconds and then disappear.
     * More confusing than just spinning in circles. Mark is a low-frequency operation, so wait this time.
     *
     * ## Tips for failure
     *
     * The old project has clear prompts for Mark failure (`chat_remove_pin_error_tips` /
     * Maximum number of Marks `chat_pin_limit_tips`). This is unified into a failure prompt.
     * Because the mapping table from SDK error code to copywriting has not yet been established.
     * (P4 will be subdivided after adding the SDK signature channel later).
     */
    fun toggleMark(message: NIMessage) {
        if (message.messageServerId.isBlank()) {
            // Messages that have not been sent locally cannot be marked, and the SDK will return "Message does not exist"
            closeMenu()
            _tips.trySend(Tip.MarkFailed)
            return
        }
        viewModelScope.launch {
            val target = !message.isMarked
            val ok = if (target) {
                actions.mark(message.messageClientId, conversationId)
            } else {
                actions.unmark(message.messageClientId, conversationId)
            }
            if (ok) {
                applyMarkedState(
                    clientId = message.messageClientId,
                    marked = target,
                    operatorId = if (target) NIMUserService.currentAccountId().orEmpty() else "",
                )
                store.setMarked(conversationId, message.messageClientId, target)
                rebuildItems()
            } else {
                _tips.trySend(Tip.MarkFailed)
            }
            closeMenu()
        }
    }

    // ────────────────────────────────────────────────────────────
    // event
    // ────────────────────────────────────────────────────────────

    /**
     * Subscribe to global message events.
     *
     * **Only handle events for the current session** - the event bridge is global,
     * Messages from other conversations should not affect this page.
     */
    private fun observeEvents() {
        viewModelScope.launch {
            MessageEventBridge.events.collect { event ->
                when (event) {
                    is MessageEvent.Received -> handleReceived(event.messages)
                    is MessageEvent.Sent -> handleSent(event.message)
                    is MessageEvent.Revoked -> handleRevoked(event)
                    is MessageEvent.Deleted -> handleDeleted(event)
                    MessageEvent.OfflineSynced -> handleOfflineSynced()
                    // Single chat read receipt: SDK callback has timestamp, update immediately first,
                    // Align the old project ChatP2PViewModel.onP2PMessageReadReceipts to directly consume receipt data.
                    // Recalibrate isPeerRead status asynchronously.
                    is MessageEvent.ReadReceipt -> handleP2PReadReceipt(event)
                    is MessageEvent.TeamReadReceipt -> handleTeamReadReceipt(event)
                    // Real-time notification of expression response (aligned with old project onReactionNotification)
                    is MessageEvent.ReactionChanged -> handleReactionChanged(event.notification)
                    // Mark status changes (mark or cancel by yourself/others/others)
                    is MessageEvent.MarkChanged -> handleMarkChanged(event)
                    else -> Unit
                }
            }
        }
    }

    private suspend fun handleReceived(messages: List<NIMessage>) {
        val forThisConversation = messages.filter { it.conversationId == conversationId }
        if (forThisConversation.isEmpty()) return

        // The callback thread only provides the accountId, and the nickname and avatar are added here.
        // Real-time messages and historical messages are unified through the reference completion link of cache priority and batch query after missing.
        // Avoid media replies received in real time that can only display quote previews after exiting the session and reloading.
        val mapped = resolveSenders(forThisConversation.map { it.withSelfFlag() })
        val mappedWithQuotes = withContext(Dispatchers.IO) {
            attachQuotes(mapped)
        }
        store.merge(conversationId, mappedWithQuotes)
        rebuildItems()
        // New messages may also come with their own emoticons (the peer sends the message first, then clicks an emoticon immediately, and the two notifications arrive one after the other).
        //
        // ⚠️ Prerequisites for aligning the old project `onReceiveMessage`:
        // ```java
        // if (!chatView.getMessageListView().hasMoreNewerMessages()) {
        //     chatView.appendMessageList(...)
        //     loadQuickComments(...) // ← Only refresh when "no more new messages"
        // }
        // ```
        // The old project uses `hasMoreNewerMessages` to express "the user is not at the bottom, and there is something below that he has not read yet".
        // The new project does not have the function of pull-down loading and updating. The equivalent judgment is `isAtBottom`:
        // **Don’t swipe the emoticon when it’s not at the bottom** - Users can’t see it anyway, so it’s a waste of a batch query.
        // It will be retriggered when it slides back to the bottom (`onAtBottomChange` → the next message received will be refreshed).
        if (_state.value.isAtBottom) refreshReactions()

        // Group chat: Report "I read these new messages" to the server (aligned with the old project sendReceipt).
        //
        // Internally, we only select those that are "sent by others + have not been reported before"; private chats are returned directly without making additional requests.
        reportReadReceipts(mapped)
    }

    private suspend fun handleSent(message: NIMessage) {
        if (message.conversationId != conversationId) return
        store.merge(conversationId, resolveSenders(listOf(message.withSelfFlag())))
        rebuildItems()
        // This message will only enter the Store of the current session after it is successfully sent. The query on first load has ended,
        // If the list is only rebuilt without additional checking, the message will always maintain readCount=-1, and the group chat icon will never be displayed.
        // Re-take the unified query path to avoid making two sets of logic "after sending" and "when entering the page".
        if (conversationType == ConversationType.TEAM) {
            syncTeamReadCounts()
        } else if (conversationType == ConversationType.P2P && message.isSelf) {
            // Private chat: New messages sent by yourself are unread by default, and are recalibrated based on SDK read receipts (the other party may have read them).
            refreshPeerReadStates()
        }
    }

    /**
     * Replenish messages after offline synchronization is completed.
     *
     * ## Why can’t we just rely on `onReceiveMessages`
     *
     * The real-time message callback of the SDK is only pushed when the connection is online. The user switches to the background,
     * The other party's messages during the period of disconnection and screen lock will not go through the callback, but will only be sent after reconnection.
     * "Offline data synchronization" is included in the local database.
     *
     * Therefore, after the synchronization is completed, you must actively pull a page and add the messages during this period to `MessageStore`.
     *
     * ## Why pull "latest page" instead of "increment"
     *
     * Increment needs to know "which item was synchronized last time", and also needs to process the withdrawn/deleted items.
     * There are many edge cases. And pull 30 items on a page and rely on `MessageStore.merge` to remove duplicates.
     * Simple to implement and **results must be correct** - at the cost of a few more network requests occasionally.
     *
     * If the user is already scrolling through the history (not at the bottom), it will only be merged and not scrolled.
     * Prevent the content you are watching from being pushed away.
     */
    private suspend fun handleOfflineSynced() {
        if (_state.value.isLoading || _state.value.isLoadingMore) return

        // ══ Align the two branches of the old project `onDataSync(MAIN, COMPLETED)` ══
        //
        // Old projects:
        // ```java
        // if (adapter != null && adapter.getItemCount() > 0) {
        //     reloadQuickComments(...); // There is data: only recheck expressions
        //     return; // ← Do not rebuild the list
        // }
        // clearMessageList(); // No data: clear
        // initData(); // Reinitialize
        // ```
        //
        // Corresponding to new projects: When the list is empty, clear the store first (old sessions/half data may remain),
        // Go to `loadInitial` again and pull it again. If unclear, incremental merge of `loadHistory`
        // Will be mixed with residual data.
        val existing = store.snapshot(conversationId)
        if (existing.isEmpty()) {
            store.clear(conversationId)
            loadedReactionKeys.clear()
            loadInitial()
            return
        }

        val page = service.loadHistory(conversationId, limit = PAGE_SIZE) ?: return
        if (page.messages.isEmpty()) return
        mergeRaw(page.messages)
        rebuildItems()
        // During the offline period, the emoticons clicked by others will not be displayed in real time (the client is not online during that time).
        // Therefore, after the synchronization is completed, it must be **forced** to recheck - even those that have been loaded must be rechecked.
        //
        // Align `reloadQuickComments(...)` of old project `ChatBaseFragment:273`
        // （forceReload = true）。
        loadedReactionKeys.clear()
        refreshReactions(force = true)
        // Group members may have read the message during the disconnection; after recovery, the number of people who have read the message will be rechecked, and the message cannot be waited for the next time it is sent.
        syncTeamReadCounts()
    }

    private fun handleRevoked(event: MessageEvent.Revoked) {
        if (event.conversationId != conversationId) return
        // The copy is generated by language by the UI layer, and the placeholder is written here first (P4-4 is connected to the formal copy)
        store.markRevoked(conversationId, event.clientId, event.tip)
        rebuildItems()
    }

    private fun handleDeleted(event: MessageEvent.Deleted) {
        if (event.conversationId != conversationId) return
        store.removeAll(conversationId, event.clientIds.toSet())
        // Easily clear the loaded tags and cache to avoid deleting the message and leaving the key
        // (Otherwise, when the same clientId is reused, it will be misjudged as "already checked" and refresh will be skipped)
        loadedReactionKeys.removeAll(event.clientIds.toSet())
        val ids = event.clientIds.toSet()
        _state.value = _state.value.copy(
            reactions = _state.value.reactions.filterKeys { it !in ids },
            unknownReactions = _state.value.unknownReactions.filterKeys { it !in ids },
        )
        rebuildItems()
    }

    // ────────────────────────────────────────────────────────────
    // Assemble
    // ────────────────────────────────────────────────────────────

    /**
     * Add sender information (nickname + avatar) to a batch of [NIMessage].
     *
     * ## Why both historical and real-time paths need to use it?
     *
     * - Historical messages: `MessageMapper` directly brings sender in `mergeRaw`
     * - Real-time message: `MessageEventBridge` cannot get data in the callback thread and can only give accountId
     *
     * If you only edit the history item, the user will see "The nickname is correct after re-entering the session, but the message just received
     * Or a number" - this kind of inconsistency is more difficult to troubleshoot than a unified error.
     *
     * So pass here both ways.
     */
    private suspend fun resolveSenders(messages: List<NIMessage>): List<NIMessage> {
        if (messages.isEmpty()) return messages
        val senders = withContext(Dispatchers.IO) {
            SenderResolver.resolve(
                accountIds = messages.map { it.senderId },
                teamId = SenderResolver.teamIdOf(conversationId, conversationType),
            )
        }
        return messages.map { message ->
            val sender = senders[message.senderId] ?: return@map message
            // If it is already correct, the object will not be copied.
            if (message.senderName == sender.displayName && message.senderAvatar == sender.avatar) {
                message
            } else {
                message.copy(senderName = sender.displayName, senderAvatar = sender.avatar)
            }
        }
    }

    /**
     * Map the original SDK messages and merge them into the Store.
     *
     * The SDK type only appears in the parameter position of this function and does not flow out of this file——
     * Comply with the exception clause of "`:ui-chat` does not appear in niimlib import" in the architecture document
     * (ViewModel is the only exception).
     */
    /**
     * Map the original SDK messages and merge them into the Store.
     *
     * ## Why do we need to parse the sender?
     *
     * The message only carries `senderId` (a string of numbers). Previously, `sender` was passed directly to null.
     * `MessageMapper` has degenerated into "account as nickname, no avatar" - in the result list
     * Everyone's avatar is a number like `44` or `15545`, and users will think it is a bug.
     *
     * Now parsed according to the priority of old projects: group nickname > user nickname > account.
     *
     * ## Why is suspend and in the IO thread?
     *
     * `SenderResolver` uses the SDK's **synchronous** library reading interface internally.
     * Calling is stuck in the main thread (30 messages on a page may require checking dozens of accounts).
     * So the whole thing is placed in `Dispatchers.IO`.
     *
     * The SDK type only appears in the parameter position of this function and does not flow out of this file——
     * Comply with the exception clause of "`:ui-chat` does not appear in nimlib import" in the architecture document
     * (ViewModel is the only exception).
     */
    private suspend fun mergeRaw(raw: List<V2NIMMessage>) {
        val selfId = NIMUserService.currentAccountId().orEmpty()
        // Pure mapping first (without sender), and then unified data filling.
        // Follow the same completion path as real-time messages, and the behavior will not diverge.
        val mapped = raw.map { m ->
            // The session type must be read from the SDK original message here, and the default value of the current ViewModel cannot be passed.
            // When the local session object cannot be read temporarily, the getter of conversationType defaults to P2P;
            // If you use it to map group history messages, the subsequent learnConversationType can only learn P2P.
            // The result is that state.conversationType is never TEAM, and the entire link will be skipped.
            MessageMapper.map(
                raw = m,
                selfAccountId = selfId,
                conversationType = MessageMapper.mapConversationType(m.conversationType),
            )
        }
        // Learn the actual conversation type from the message (see comments on conversationType:
        // Guessing based on conversationId is unreliable)
        mapped.firstOrNull()?.let { learnConversationType(it.conversationType) }

        val mappedWithSenders = resolveSenders(mapped)
        val mappedWithQuotes = withContext(Dispatchers.IO) {
            attachQuotes(mappedWithSenders)
        }
        store.merge(conversationId, mappedWithQuotes)
        // Align old projects ChatBaseFragment.setMessageReader: After historical messages actually enter the visible list,
        // Directly use this batch of original SDK messages to send receipts without going through NIMessage -> clientId -> local review.
        // This will not lose messageConfig / messageStatus, and is the only way the current project can guarantee
        // The path of "the server receives the sending list".
        reportRawReadReceipts(raw)
    }

    /**
     * Use the original SDK message to send read receipts and strictly align the old project sendReceipt.
     *
     * Share VM-level [submittedReadReceiptIds] with [reportReadReceipts] for deduplication:
     * The triggering timing of the two paths is different (history loading is sent directly vs visible items/page recovery and review),
     * As long as one of the same messages has entered the sending process, the other will not be reviewed repeatedly.
     */
    private fun reportRawReadReceipts(rawMessages: List<V2NIMMessage>) {
        if (conversationType != ConversationType.TEAM && conversationType != ConversationType.P2P) return
        if (rawMessages.isEmpty()) return
        val selfId = NIMUserService.currentAccountId().orEmpty()
        if (conversationType == ConversationType.P2P) {
            val latest = rawMessages
                .filter {
                    it.senderId != selfId &&
                        it.messageClientId.orEmpty().let { id ->
                            id.isNotBlank() && id !in submittedReadReceiptIds
                        }
                }
                .maxByOrNull { it.createTime }
                ?: return
            latest.messageClientId?.let { submittedReadReceiptIds += it }
            viewModelScope.launch {
                val sent = receiptService.sendP2PReceipt(latest)
                if (!sent) latest.messageClientId?.let { submittedReadReceiptIds -= it }
                NIMLog.d(
                    TAG,
                    "reportRawReadReceipts(p2p): requested=${rawMessages.size} sent=$sent",
                )
            }
            return
        }
        // Preconditions for sendReceipt in the old project: the receipt configuration must be explicitly enabled, and the message status must be unsent.
        // History objects with null messageConfig cannot be submitted directly to the SDK, otherwise the SDK will return
        // illegal state; this type of message will be processed by subsequent checkback paths based on clientId.
        val visible = rawMessages.filter { message ->
            message.senderId != selfId &&
                message.messageConfig?.isReadReceiptEnabled == true &&
                message.messageStatus?.readReceiptSent != true &&
                message.messageClientId.orEmpty().let {
                    it.isNotBlank() && it !in submittedReadReceiptIds
                }
        }
        if (visible.isEmpty()) return
        // Register before asynchronous sending to avoid concurrent reportReadReceipts checking the same batch of messages at this time.
        visible.forEach { it.messageClientId?.let { id -> submittedReadReceiptIds += id } }
        viewModelScope.launch {
            var sent = true
            visible.forEachIndexed { index, message ->
                if (sent) {
                    val result = receiptService.sendTeamReceipts(listOf(message))
                    if (!result) {
                        // Failed and subsequent unprocessed release registrations are allowed to be retried later.
                        visible.subList(index, visible.size).forEach { pending ->
                            pending.messageClientId?.let { submittedReadReceiptIds -= it }
                        }
                        sent = false
                    }
                }
            }
            NIMLog.d(
                TAG,
                "reportRawReadReceipts: requested=${rawMessages.size} " +
                    "visible=${visible.size} sent=$sent",
            )
        }
    }

    /**
     * Add reference block data to the reply message.
     *
     * Only do "cache hit + missing batch query" for a batch of messages:
     * 1. Extract all threadReply target clientIds from the current batch;
     * 2. First match in the current message cache of MessageStore;
     * 3. Only call the SDK batch query once for the missing ID;
     * 4. Construct all reference blocks using a unified index, and then write back mapped in one go.
     *
     * MessageStore only saves NIMessage, so the original SDK object is no longer queried when the cache hits.
     * Directly reference the display data from the NIMessage construct. Only missing items retain the SDK original message query path.
     * This method must be called in the IO thread: SenderResolver and SDK batch reading library are both synchronous operations.
     */
    private fun attachQuotes(
        mapped: List<NIMessage>,
    ): List<NIMessage> {
        val replyTargets = mapped.mapNotNull { message ->
            val replyId = message.replyToId.takeIf { it.isNotBlank() }
            if (replyId == null || message.messageClientId.isBlank()) {
                null
            } else {
                message.messageClientId to replyId
            }
        }
        if (replyTargets.isEmpty()) return mapped

        val targetIds = replyTargets.map { it.second }.distinct()
        val cachedById = (store.snapshot(conversationId) + mapped)
            .asSequence()
            .filter { it.messageClientId in targetIds }
            .associateBy { it.messageClientId }
        val missingIds = targetIds.filterNot { it in cachedById }
        val queriedById = if (missingIds.isEmpty()) {
            emptyMap()
        } else {
            service.queryMessagesByClientIds(
                conversationId = conversationId,
                clientIds = missingIds,
            ).mapNotNull { origin ->
                origin.messageClientId?.takeIf { it.isNotBlank() }?.let { it to origin }
            }.toMap()
        }

        val quotes = replyTargets.associate { (messageId, replyId) ->
            val cachedOrigin = cachedById[replyId]
            val quote = if (cachedOrigin != null) {
                quoteResolver.resolve(
                    clientId = replyId,
                    origin = cachedOrigin,
                    conversationId = conversationId,
                    conversationType = conversationType,
                )
            } else {
                quoteResolver.resolve(
                    clientId = replyId,
                    origin = queriedById[replyId],
                    conversationId = conversationId,
                    conversationType = conversationType,
                )
            }
            messageId to quote
        }

        return mapped.map { message ->
            if (message.replyToId.isBlank()) return@map message
            val quote = quotes[message.messageClientId] ?: return@map message
            message.copy(quoted = quote)
        }
    }

    /**
     * Learn the session type from the message (**Path to the bottom**).
     *
     * ## Current positioning: full coverage, not the main source
     *
     * The main source is `ConversationTypeResolver.resolve` in [init] - enter the page to get the conclusion.
     * This only works when "the session object cannot be read":
     *
     * - The session was deleted by the other party and there is no local record
     * - Come in directly via deep link/search results, the session has not been established yet
     *
     * In these cases, you only have the message, and the type in the message is the only evidence available.
     *
     * ## Why not overwrite existing conclusions?
     *
     * Once the conversation object has given a clear answer, no longer allow the message to overwrite it:
     * The type field of a certain message is abnormal (such as historical data, old data synchronized across terminals)
     * will cause the title bar and read status to jump back and forth, which is more confusing than using it incorrectly all the time.
     */
    private fun learnConversationType(observed: ConversationType) {
        if (conversationTypeResolved != null) return
        conversationTypeResolved = observed
        _state.value = _state.value.copy(conversationType = observed)
    }

    /**
     * Reassemble [ChatUiState.items] from the original message in the Store.
     *
     * The entire message is recalculated every time the message changes. Seems "wasteful" but:
     * - The complexity of assembly is O(n), n is the number of currently cached messages (tens to hundreds)
     * - Switching to incremental updates will introduce a lot of boundary bugs (insertion position, group boundary recalculation)
     *
     * If it is subsequently discovered that n is very large and causes lag, then the optimization will be made to "only recalculate the affected interval".
     */
    /**
     * The "Account → Display Name" cache of group notifications.
     *
     * ## Why cache in ViewModel
     *
     * For analysis, you need to look up group members/user information (read SQLite, maybe go online), which is **very expensive**.
     * `rebuildItems` will be run every time a new message comes, without caching
     * The full account number must be rechecked every time, and the lag is visible to the naked eye when scrolling.
     *
     * The cache only increases but never decreases: the group nickname/nickname will almost never change, and it is harmless for people who leave the group to keep it.
     */
    /** Accounts being checked asynchronously to prevent the same account from being checked multiple times concurrently*/
    private val resolvingNames = HashSet<String>()

    /**
     * The account has been checked but **no name** was found.
     *
     * ## Why is it needed?
     *
     * If the person who cannot be found in the cloud (has logged out or has an abnormal account) is rechecked in each round of rebuild,
     * Each new message will make a network request - getting slower and slower.
     *
     * Only record "empty after checking", not "find" (that one is in [resolvedNames]).
     * When the page is re-entered and the ViewModel is rebuilt, these will be cleared, which is equivalent to giving a chance to retry.
     */
    /**
     * Add "Account → Display Name" to the group notification message.
     *
     * ## Overall strategy (aligning old projects `TeamMemberCache.getNickname`)
     *
     * The writing method of the old project is "**Return what you can get first, and refresh it by the listener callback** after asynchronous checking":
     * ```kotlin
     * val member = getCachedMember(teamId, accountId)
     * if (member == null) {
     *     requestTeamMembers(teamId, listOf(accountId)) // asynchronous
     *     requestUserInfoIfNeeded(teamId, accountId) // asynchronous
     *     return getCachedUserInfo(teamId, accountId)?.name
     * }
     * ```
     *
     * The new project does not have a global listener and is implemented using three layers of equivalents:
     *
     * | Layers | Timing | What to do |
     * |---|---|---|
     * | ① | Synchronization (each rebuild) | Check [resolvedNames] cache, **Pure memory** |
     * | ② | Synchronization (first time) | Read `NIMTeamMemberCache` (also pure memory, main thread safe) |
     * | ③ | Asynchronous (IO) | `SenderResolver.resolveAsync` → Write back cache → Re-emit |
     *
     * Didn't get the three levels → UI displays accountId (the user wants "display the id if you can't get it").
     *
     * ## Name priority
     *
     * `SenderResolver` Internal: **Group Nickname > User Nickname > Account**
     * (Align old project `TeamMemberWithUserInfo.getName`:
     * Friend's Notes > Group Nickname > User Nickname > Account).
     *
     * ## ⚠️ Former bug
     *
     * Use `store.snapshot()` to merge the previous version after asynchronous completion——
     * But `snapshot()` returns the **original message** (`notificationNames` is always empty),
     * `copy(notificationNames = ...)` will never take effect.
     * Now change to: write the asynchronous results into [resolvedNames], and go through the main path of [rebuildItems] again.
     */
    private fun withNotificationNames(messages: List<NIMessage>): List<NIMessage> {
        // Collect the accountId (operator + operated person) appearing in all notification messages
        val accounts = LinkedHashSet<String>()
        messages.forEach { m ->
            val n = m.content as? Content.Notification ?: return@forEach
            if (n.operatorId.isNotBlank()) accounts += n.operatorId
            accounts += n.targetIds
        }
        if (accounts.isEmpty()) return messages

        val selfId = NIMUserService.currentAccountId().orEmpty()
        val displayAccounts = if (selfId.isBlank()) accounts else accounts.filter { it != selfId }
        if (displayAccounts.isEmpty()) return messages

        // ① Parsed (pure memory)
        val names = HashMap<String, String>(displayAccounts.size)
        displayAccounts.forEach { id -> resolvedNames[id]?.let { names[id] = it } }

        // ② For those that have not been parsed, first look at the group member cache (also pure memory, main thread safe)
        val teamId = teamIdForCache
        val stillMissing = displayAccounts.filter { it !in names }
        if (teamId.isNotBlank() && stillMissing.isNotEmpty()) {
            NIMTeamMemberCache.membersOf(teamId, stillMissing).forEach { (id, member) ->
                val nick = member.teamNick?.takeIf { it.isNotBlank() }
                if (nick != null) {
                    names[id] = nick
                    resolvedNames[id] = nick
                }
            }
        }

        // ③ If it is still bad, check it asynchronously (including cloud return to the source), check the write cache and refresh it
        val toResolve = displayAccounts.filter {
            it !in names && it !in resolvingNames && it !in resolveFailed
        }
        if (toResolve.isNotEmpty() && teamId.isNotBlank()) {
            resolvingNames += toResolve
            viewModelScope.launch(Dispatchers.IO) {
                // Reuse SenderResolver: local group nickname > local user nickname > cloud user information (old project
                //
                // No longer wrap a layer of getUserList synchronous query: that step only has the local library and cannot get the cloud nickname.
                // This will cause members who are not synchronized locally to always display their accountId in group notifications.
                val resolved = runCatching {
                    SenderResolver.resolveAsync(toResolve, teamId)
                }.onFailure {
                    NIMLog.w(TAG, "notification name resolve failed: ${it.message}")
                }.getOrDefault(emptyMap())
                withContext(Dispatchers.Main) {
                    resolvingNames -= toResolve
                    // Only items that "really got the name" will be accepted
                    val add = resolved.filterValues { it.isNotBlank() }
                    // If there is still nothing after checking, write it down and don’t check again (see resolveFailed)
                    (toResolve - add.keys).forEach { resolveFailed += it }
                    if (add.isEmpty()) return@withContext
                    resolvedNames.putAll(add)
                    // Rearrange via the main path: re-read the snapshot + re-name
                    rebuildItems()
                }
            }
        }

        return messages.map { m ->
            val n = m.content as? Content.Notification ?: return@map m
            val need = (listOf(n.operatorId) + n.targetIds)
                .filter { it.isNotBlank() && it != selfId && it in names }
            if (need.isEmpty()) {
                m
            } else {
                m.copy(notificationNames = need.associateWith { names.getValue(it) })
            }
        }
    }

    private fun rebuildItems() {
        val messages = withMarkFlags(withNotificationNames(store.snapshot(conversationId)))
        val locale = LocaleController.currentLocale()
        val items = MessageGrouper.group(
            messages = messages,
            now = System.currentTimeMillis(),
            locale = locale,
            patterns = timePatterns(),
        )
        _state.value = _state.value.copy(
            items = items,
            hasMore = store.hasMore(conversationId),
            peerReadStates = peerReadStates,
        )
    }

    /**
     * Use [markedClientIds] to wrap around [NIMessage.isMarked].
     *
     * ## What timing problem should be solved?
     *
     * `syncMarkedMessages()` and "Message Arrival" are two independent asynchronous links, which one comes first is uncertain:
     *
     * | Order | Result (without this method) |
     * | --- | --- |
     * | Message arrives first → Mark arrives later | `applyMarkedSet` can be changed, normal |
     * | Mark comes first → message comes later | `isMarked = false` when message is inserted, **mark is lost permanently** |
     *
     * The typical trigger scenario for the second line is **Swipe up to load history immediately after entering the session**:
     * Historical messages are inserted later, and the server-side Mark results have been returned long ago.
     *
     * With this method, each reconstruction is corrected once by set, and the results of the two sequences are consistent.
     * Only copies messages with "inconsistent tags". Under normal circumstances, it is a pure traversal and no new objects are generated.
     *
     * ## Why not simply delete `isMarked` from NIMessage and leave only the set judgment?
     *
     * Because the long press menu uses `message.isMarked` to decide whether to display "mark" or "unmark"
     * (`LongPressMenu.kt`), it is more natural for the UI layer to get the value according to the message object.
     * The collection is "the mirror of the server-side fact", `isMarked` is the "display status of this message",
     * The latter is corrected by the former and has clear responsibilities.
     */
    private fun withMarkFlags(messages: List<NIMessage>): List<NIMessage> {
        return messages.map { msg ->
            val shouldMark = msg.messageClientId in markedClientIds
            val operatorName = if (shouldMark) {
                // When the analysis is not completed, use the operator account to find out, and follow the last level of the message display name to fallback;
                // Never fall back to the original sender of the message.
                markOperatorNames[msg.messageClientId]
                    ?: markedOperatorIds[msg.messageClientId].orEmpty()
            } else {
                ""
            }
            if (msg.isMarked == shouldMark && msg.markOperatorName == operatorName) {
                msg
            } else {
                msg.copy(isMarked = shouldMark, markOperatorName = operatorName)
            }
        }
    }

    /**
     * Time format string.
     *
     * Take it from resources (change with the language) instead of hard-coding.
     * The `R` here is the ui-chat module’s own resource.
     */
    private fun timePatterns(): MessageTimeFormatter.Patterns =
        NIMMessageTimeDisplay.patterns(getApplication())

    /**
     * The message [NIMessage.isSelf] given by the event bridge is always false (the callback thread cannot check the current account).
     *
     * This is recalculated based on the current account number.
     */
    private fun NIMessage.withSelfFlag(): NIMessage {
        val selfId = NIMUserService.currentAccountId().orEmpty()
        // If the value is already correct, it will not be copied to reduce unnecessary object creation.
        if (isSelf == (senderId == selfId)) return this
        return copy(isSelf = senderId == selfId)
    }

    private companion object {
        /** Number of items per page, align v4 list "first 30 items"*/
        const val PAGE_SIZE = 30

        /** Reporting granularity (percentage) of upload progress. See `onUploadProgress`*/
        const val PROGRESS_STEP = 2

        /** Tips for displaying the bubble position after withdrawal. True multilingual copywriting at the UI layer*/
        const val REVOKED_TIP = "revoked"

        const val TAG = "ChatViewModel"
        const val LIB_TAG = "ui-chat"

        /** Visible message triggers anti-shake time for group receipt supplementary check*/
        const val VISIBLE_READ_RECEIPT_DEBOUNCE_MS = 300L
    }
}

/**
 * Type of one-time reminder.
 *
 * ## Why not pass the string directly?
 *
 * ViewModel should not touch `R.string` (that is a UI layer resource, and chatcore does not depend on R).
 * Use enumeration to separate "what happened" and "what words are displayed":
 * ViewModel only talks about events, and the UI layer checks its own five-language copywriting.
 *
 * When adding a prompt like this, the compiler will report an error in `when` on the UI layer to remind you to add text.
 */
enum class Tip {
    /** Copied to clipboard. Old project copy: `chat_message_action_copy_success` = "Copied!"*/
    Copied,

    /** Mark/unmark failed*/
    MarkFailed,

    /** Translation failed*/
    TranslateFailed,

    /** Expression reply failed*/
    ReactionFailed,

    /** Favorite*/
    Collected,

    /** Collection failed*/
    CollectFailed,

    /** File download/open failed*/
    FileOpenFailed,

    /** Deleted*/
    Deleted,

    /** Failed to withdraw (network, no permission, etc.)*/
    RevokeFailed,

    /** The recall time has expired (align the old project `chat_message_revoke_over_time`)*/
    RevokeOverTime,

    /** forwarded successfully*/
    ForwardSuccess,

    /** Partial forwarding failed (some were successful and some failed when there were multiple targets)*/
    ForwardPartial,

    /** Forwarding failed*/
    ForwardFailed,
}
