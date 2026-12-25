/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.composed
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.abs
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.message.ConversationType
import com.netease.yunxin.kit.chatcore.message.NIMessage
import com.netease.yunxin.kit.chatcore.message.QuotedMediaPreview
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.ui.component.NIMConfirmDialog
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.attachment.openWithSystem
import com.netease.yunxin.kit.im.chat.ui.composer.ComposerPanelHost
import com.netease.yunxin.kit.im.chat.ui.list.MessageList
import com.netease.yunxin.kit.im.chat.ui.list.MultiSelectBar
import com.netease.yunxin.kit.im.chat.ui.media.ChatMediaActions
import com.netease.yunxin.kit.im.chat.ui.media.rememberChatMediaActions
import com.netease.yunxin.kit.im.chat.ui.viewer.ImageViewer
import com.netease.yunxin.kit.im.chat.ui.viewer.VideoPlayerScreen
import androidx.compose.runtime.rememberCoroutineScope
import com.netease.yunxin.kit.im.chat.ui.forward.MessageForwardService
import com.netease.yunxin.kit.im.chat.ui.forward.ForwardMode
import com.netease.yunxin.kit.im.chat.ui.forward.ForwardResult
import com.netease.yunxin.kit.im.chat.ui.forward.ForwardError
import kotlinx.coroutines.launch
import com.netease.yunxin.kit.im.chat.ui.common.hideSoftKeyboard

/**
 * Chat page.
 *
 * ## Structure
 *
 * ```
 * ┌───────────────────────┐
 * │ Header bar (return + avatar + title) │ ← 56dp, does not participate in scrolling (the edges of the design draft will be exposed)
 * ├────────────────────────┤
 * │ Message list (reverseLayout) │ ← Take up the rest
 * ├────────────────────────┤
 * │ Input field (P4-3 implementation) │ ← Now just a placeholder
 * └────────────────────────┘
 * ```
 *
 * ## Keyboard avoidance
 *
 * Combination of `imePadding()` + `navigationBarsPadding()`:
 * - `imePadding` makes the entire page push up when the keyboard pops up (the input field is pasted above the keyboard)
 * - `navigationBarsPadding` only takes effect when the keyboard is closed
 *
 * ⚠️ Must be under the premise of `setDecorFitsSystemWindows(false)`** of **Activity,
 * The demo has been set up in MainActivity.
 *
 * ## Why not use `TopAppBar` in the header bar?
 *
 * The header bar of the design draft is "Back Button + Avatar 36 + Title 14sp Bold",
 * Material3's `TopAppBar` has fixed height, fixed title position and navigationIcon rules,
 * Customization requires covering a bunch of things. It’s more straightforward to build Row yourself.
 */
@Composable
fun ChatScreen(
    conversationId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * The key of ViewModel.
     *
     * The pitfalls encountered by the search page: `viewModel()` default scope is Activity,
     * The key must be changed when changing sessions, otherwise the ViewModel of the previous session will be obtained
     * (Performed by: entering session A, returning, entering session B, and seeing messages from A).
     */
    viewModelKey: String = conversationId,
    title: String = "",
    avatarUrl: String = "",
    /** The route has been clarified. This is used for group chat, covering the local conversation window that has just been created and has not yet been assigned to the group.*/
    teamHint: Boolean = false,
    /** Click the "More" button on the right (enter the group settings page in the group chat). Default is empty implementation.*/
    onMoreClick: () -> Unit = {},
    /** Check the read details of group messages (click the read icon next to the bubble). Same as [onMoreClick]: only exposes the intent, navigation is performed by demo*/
    onOpenReadState: (clientId: String) -> Unit = {},

    /**
     * Start a video call.
     *
     * ## Why is it implemented externally?
     *
     * The old project uses `XKitRouter.withKey(PATH_CALL_SINGLE_PAGE)`,
     * And that route is registered by the **callkit**.
     * The `ui-chat` module does not depend on `corekit-im2` nor does it understand the call UI.
     * So here only the intention is exposed and executed by the demo layer (with dependencies).
     */
    onVideoCall: () -> Unit = {},
    /**
     * Initiate an audio call.
     *
     * Same route as [onVideoCall] (`imkit://call/single.page`),
     * Just `callType` passes AUDIO. The UI layer also only exposes the intent.
     */
    onAudioCall: () -> Unit = {},
    /**
     * Click "Avatar + Name" on the title bar → Friend's business card page.
     *
     * ## Why is it implemented externally?
     *
     * The business card page is in `:ui-contact`, `:ui-chat` does not depend on it.
     * Here it is only declared that "the user wants to see this person", and the corresponding route is pushed by the demo layer.
     */
    onProfileClick: () -> Unit = {},
    /**
     * Click on the message bubble's avatar** → Friend's business card.
     *
     * and [onProfileClick] (title bar avatar) are two independent entries, but have the same behavior.
     *
     * ⚠️ The name is not `onAvatarClick`: it will be the same parameter as `MessageList`
     * When they obscure each other in the outer scope, the compiler reports `Unresolved reference`.
     */
    onOpenProfile: (accountId: String) -> Unit = {},
    /**
     * Pull up the "Forward Target Selector".
     *
     * ## Why is it implemented externally?
     *
     * The selector is in `:ui-contact`, while `:ui-chat` does not depend on it (two UI modules cannot depend on each other).
     * So here we only expose the intention of "Please select a batch of target sessions for me",
     * The demo layer (which relies on two modules at the same time) pulls up the selector.
     *
     * @param onResult Select the completed callback, the parameter is the conversationId list;
     *   Pass empty list when user cancels
     */
    onPickForwardTargets: (onResult: (RawForwardSelection) -> Unit) -> Unit = { onResult ->
        // Default: When there is no access selector, it is directly treated as "cancel" to avoid getting stuck in the process.
        onResult(RawForwardSelection(emptyList(), ""))
    },
    /**
     * After the forwarding is successful, the "recent forwarding" will be recorded.
     *
     * Implemented externally - the storage is in the same `:ui-contact` as the selector, this module does not depend on it.
     *
     * The timing is aligned with the old project `MessageHelper.sendForwardMessage`: **Remember it after it is actually sent**,
     * It’s not just about “selecting the target”.
     */
    onForwardCompleted: (conversationIds: List<String>) -> Unit = {},
    /**
     * Click the merge forwarding bubble → open the merge forwarding details page.
     *
     * Like other cross-module jumps, only the intent is exposed, and the corresponding route is pushed by the demo layer
     * (`ui-chat` does not recognize `NIMRoute`).
     */
    onOpenForwardDetail: (NIMessage, Content.ForwardedHistory) -> Unit = { _, _ -> },
    /**
     * Full screen floating layer host (optional).
     *
     * The chat page has its own `navigationBarsPadding`, and the navigation layer has added `statusBarsPadding`.
     * The floating layer drawn on the page cannot cover the status bar and bottom system area. demo passed
     * The ability of `NIMFullScreenOverlayHost` to cast it to **true full screen, no inset**
     * For that layer, long press the white mask layer to cover the full screen (requested by user 2026-12-17).
     *
     * Return to drawing on the page when null is passed (preview/single test environment).
     */
    fullScreenOverlay: ((@Composable () -> Unit) -> Unit)? = null,
    /**
     * Clean up the overlay registered by [fullScreenOverlay].
     *
     * When the chat page leaves the combination, the slot in the global full-screen host must be cleared, otherwise the old viewer callback
     * will remain; after re-entering the session, the return key/close button may still call the previous `ChatScreen` instance
     * `onDismiss`, manifested as "cannot exit the viewer occasionally".
     */
    clearFullScreenOverlay: (() -> Unit)? = null,
) {
    val vm: ChatViewModel = viewModel(
        key = "chat_$viewModelKey",
        factory = viewModelFactory(conversationId, title, avatarUrl, teamHint),
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val input by vm.input.collectAsStateWithLifecycle()
    val replying by vm.replying.collectAsStateWithLifecycle()
    val recordState by vm.record.collectAsStateWithLifecycle()
    val playingAudioKey by vm.playingAudioKey.collectAsStateWithLifecycle()
    val audioProgressMs by vm.audioProgressMs.collectAsStateWithLifecycle()
    val fileDownloadProgress by vm.fileDownloadProgress.collectAsStateWithLifecycle()

    val onlineAccounts by vm.onlineAccounts.collectAsStateWithLifecycle()

    BindChatUnreadLifecycle(vm)

    // Local UI status (not entering the VM: these only determine "how to display" and have nothing to do with business)
    var emojiExpanded by remember { mutableStateOf(false) }
    // Message to be withdrawn: Display confirmation pop-up window when non-null
    var pendingRevoke by remember { mutableStateOf<NIMessage?>(null) }
    // Single message to be deleted/multi-select deletion: delete after calling ViewModel after confirmation
    var pendingDelete by remember { mutableStateOf<NIMessage?>(null) }
    var pendingDeleteSelected by remember { mutableStateOf(false) }

    // Whether it is forwarding (to prevent repeated submissions)
    var forwarding by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val forwardService = remember { MessageForwardService() }
    var viewer by remember { mutableStateOf<ViewerRequest?>(null) }
    var playingVideo by remember { mutableStateOf<VideoRequest?>(null) }

    /**
     * Trigger count of "Collapse input area panel".
     *
     * User 2026-12-08: When popping up the keyboard / emoticons / more,
     * **Sliding list** or **long press on the message** will be automatically closed.
     *
     * Each time +1 is triggered, `ComposerPanelHost` observes the change and collapses the panel + keyboard.
     * Use count instead of Boolean to prevent leakage if triggered twice in a row (see Host parameter description for details).
     */
    var collapseSignal by remember { mutableIntStateOf(0) }

    val context = LocalContext.current
    // Note: Toast must delay reading resources. `rememberToastHint` is internal to `makeText`,
    // Therefore, the lambda obtained here can directly pass the resource ID and will not trigger resource reading during the combination period.
    val onHint = rememberToastHint(context)
    val media = rememberChatMediaActions(vm = vm, onHint = onHint)
    vm.CollectOneShotEvents(context)

    val forwardMessages: (List<NIMessage>, ForwardMode) -> Unit = { messages, mode ->
        if (messages.isNotEmpty()) {
            onPickForwardTargets { selection ->
            if (selection.conversationIds.isEmpty()) return@onPickForwardTargets
            if (forwarding) return@onPickForwardTargets
            forwarding = true
            scope.launch {
                val result = try {
                    when (mode) {
                        ForwardMode.SINGLE -> forwardService.forward(
                            message = messages.first(),
                            conversationIds = selection.conversationIds,
                            postscript = selection.postscript,
                        )
                        ForwardMode.MULTI_SINGLE -> forwardService.forwardMultiSingle(
                            messages = messages,
                            conversationIds = selection.conversationIds,
                            postscript = selection.postscript,
                        )
                        ForwardMode.MULTI_MERGE -> forwardService.forwardMultiMerge(
                            messages = messages,
                            conversationIds = selection.conversationIds,
                            postscript = selection.postscript,
                            conversationName = state.title,
                            previewContext = context.applicationContext,
                        )
                    }
                } catch (e: Exception) {
                    NIMLog.w("ChatScreen", "forward failed: ${e.message}")
                    ForwardResult(0, selection.conversationIds.size, ForwardError.UNSUPPORTED_TYPE)
                } finally {
                    // Regardless of success, failure or exception, it must be reset. Otherwise, once the exception occurs, forwarding will always be true.
                    // If you click Send later, the "Anti-Duplicate Submission" function will directly return the message, which means "It will never be sent."
                    forwarding = false
                }
                if (result.successCount > 0) {
                    onForwardCompleted(selection.conversationIds)
                }
                vm.notifyForwardResult(result)
                if (mode != ForwardMode.SINGLE && result.successCount > 0) vm.exitSelecting()
            }
        }
        }
    }

    val headerSubtitle = if (state.isSelecting) {
        ""
    } else if (state.conversationType == ConversationType.TEAM) {
        val memberCount = state.subtitle.toIntOrNull()
        if (memberCount != null && memberCount > 0) {
            pluralStringResource(R.plurals.team_setting_member_count, memberCount, memberCount)
        } else {
            state.subtitle
        }
    } else {
        state.subtitle
    }

    // The outermost layer must be Box: the long-press menu must cover the "message area + input field", and they are the brothers of Column.
    Box(modifier = modifier.chatPageRoot()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ⚠️ The header bar does not participate in keyboard avoidance: the keyboard must stay put when it pops up.
            ChatHeader(
                // When multiple-selecting, the header bar changes to "Selected N" + Cancel.
                // This is the only signal for the user to confirm "I am choosing something now" after switching modes.
                title = if (state.isSelecting) {
                    pluralStringResource(
                        R.plurals.chat_multiselect_selected,
                        state.selectedIds.size,
                        state.selectedIds.size,
                    )
                } else {
                    state.title
                },
                subtitle = headerSubtitle,
                avatarUrl = state.avatarUrl,
                isOnline = state.conversationType == ConversationType.P2P && vm.isPeerOnline(onlineAccounts),
                // When making multiple selections, the return key becomes "Exit Multiple Selection" instead of exiting the page——
                // Otherwise, the user will leave the chat directly by pressing return, and all the context of the selection will be lost.
                onBack = if (state.isSelecting) vm::exitSelecting else onBack,
                onMoreClick = onMoreClick,
                //
                // Group chat: Still "more" → Group settings
                showCallActions = state.conversationType == ConversationType.P2P &&
                    !state.isSelecting,
                onAudioCall = onAudioCall,
                onVideoCall = onVideoCall,
                // Nod picture/name: For single chat, enter the friend’s business card, for group chat, use the more button on the right to enter the group settings;
                // It will not respond in multi-select mode to avoid accidental touch.
                onProfileClick = {
                    if (!state.isSelecting) {
                        if (state.conversationType == ConversationType.P2P) {
                            onProfileClick()
                        } else {
                            onMoreClick()
                        }
                    }
                },
            )

            // The message area only uses `weight(1f)`, **does not add imePadding** (otherwise it will be different from the input area)
            // imePadding superimposes a large blank space, see the description of `chatPageLayout` for details).
            MessageArea(
                state = state,
                vm = vm,
                playingAudioKey = playingAudioKey,
                audioProgressMs = audioProgressMs,
                fileDownloadProgress = fileDownloadProgress,
                onScrollStart = {
                    // Sliding list: hide the keyboard + panel (originally only the keyboard is stored, the panel will remain on the screen)
                    collapseSignal++
                    hideSoftKeyboard(context)
                },
                onLongPress = { message, bounds, imageRun, pressedImage ->
                    collapseSignal++
                    vm.openMenu(
                        message,
                        bounds,
                        imageRun = imageRun,
                        pressedImage = pressedImage,
                    )
                },
                onReactionClick = { message, index ->
                    collapseSignal++
                    vm.toggleReaction(message, index)
                },
                onUnknownReactionClick = { message, rawIndex, extension ->
                    collapseSignal++
                    vm.removeUnknownReaction(message, rawIndex, extension)
                },
                onAddReactionClick = { message, bounds, imageRun ->
                    collapseSignal++
                    if (state.menuMessage?.messageClientId == message.messageClientId) {
                        emojiExpanded = false
                        vm.closeMenu()
                    } else {
                        // ⚠️ Bounds must be passed (user 2026-12-11: "When clicking on the shortcut emoticon
                        // The spacing between the pop-up window and the message is different from the long press, and must be consistent.")
                        // It turns out that passing `Rect.Zero` → `MenuLayout` goes "I don't know the position →
                        // "Display" branch in the center, the spacing is natural and different from long pressing.
                        vm.openMenu(message, bounds, emojiOnly = true, imageRun = imageRun)
                        emojiExpanded = true
                    }
                },
                onReeditClick = { message ->
                    if (!vm.reeditRevokedMessage(message)) {
                        Toast.makeText(context, R.string.chat_revoke_reedit_timeout, Toast.LENGTH_SHORT).show()
                    }
                },
                onImageClick = { messages, index ->
                    // messages is a list of NIMessages for the picture group (also a list for a single picture).
                    // The viewer only looks at the current single picture according to the user's request, and takes the clicked one.
                    messages.getOrNull(index)?.let { viewer = ViewerRequest(it) }
                },
                onVideoClick = { message ->
                    playingVideo = buildVideoRequest(message)
                },
                onQuoteMediaClick = { message, preview ->
                    val origin = vm.findMessageByClientId(message.quoted?.clientId.orEmpty())
                    when (preview) {
                        is QuotedMediaPreview.Image -> origin?.let { viewer = ViewerRequest(it) }
                        is QuotedMediaPreview.Video -> origin?.let { playingVideo = buildVideoRequest(it) }
                        is QuotedMediaPreview.File -> origin?.let { vm.openFile(it) }
                    }
                },
                onForwardedHistoryClick = { message, content -> onOpenForwardDetail(message, content) },
                // Message bubble avatar → Friend’s business card (multi-select state does not respond)
                onAvatarClick = { accountId ->
                    if (!state.isSelecting) onOpenProfile(accountId)
                },
                // Group message read icon → read details (multi-select state does not respond to avoid accidentally touching and interrupting the selection)
                onOpenReadState = { clientId ->
                    if (!state.isSelecting) onOpenReadState(clientId)
                },
            )
            // When making multiple selections, the entire input area gives way to the operation bar:
            // At this time, the user does not need to type, and the height of the input area is just enough to accommodate the operation bar.
            // The page height remains unchanged and the layout does not jump.
            if (state.isSelecting) {
                MultiSelectBar(
                    selectedCount = state.selectedIds.size,
                    onDelete = {
                        pendingDelete = null
                        pendingDeleteSelected = true
                    },
                    onMergeForward = {
                        forwardMessages(vm.selectedMessages(), ForwardMode.MULTI_MERGE)
                    },
                    onSingleForward = {
                        forwardMessages(vm.selectedMessages(), ForwardMode.MULTI_SINGLE)
                    },
                    // chatPageRoot has been uniformly responsible for navigationBarsPadding; it cannot be superimposed here.
                    // Otherwise, the operation bar at the bottom of the multi-select state will be moved up by an additional height of the system navigation bar.
                )
            } else if (state.teamInvalidReason == null) {
                ComposerPanelHost(
                    vm = vm,
                    media = media,
                    collapseSignal = collapseSignal,
                    muted = state.isTeamMuted,
                    text = input,
                    reply = replying,
                    record = recordState,
                    onPickAttach = { action ->
                        handleAttachAction(action, media, onHint)
                    },
                    onReplyMediaClick = { preview ->
                        val quote = replying
                        val origin = quote?.let { vm.findMessageByClientId(it.clientId) }
                        when (preview) {
                            is QuotedMediaPreview.Image -> origin?.let { viewer = ViewerRequest(it) }
                            is QuotedMediaPreview.Video -> origin?.let { playingVideo = buildVideoRequest(it) }
                            is QuotedMediaPreview.File -> origin?.let { vm.openFile(it) }
                        }
                    },
                    // The only way to avoid the keyboard is to attach the keyboard to the input area, and the message area will automatically become shorter by weight.
                    modifier = Modifier.imePadding(),
                )
            }
        }

        // Three full-screen floating layers (video/big picture/long press menu) are separated into one component.
        // Avoid ChatScreen main layouts being overwhelmed by their parameter lists
        //
        // Forwarding at the top of the viewer (picture/video) and forwarding by long pressing take the same link.
        // Share the same target selector with MessageForwardService.
        val forwardViewerMedia: (NIMessage) -> Unit = { message ->
            forwardMessages(listOf(message), ForwardMode.SINGLE)
        }
        val floatLayersComposable: @Composable () -> Unit = {
            ChatFloatLayers(
                vm = vm,
                state = state,
                media = media,
                playingVideo = playingVideo,
                onDismissVideo = { playingVideo = null },
                viewer = viewer,
                onDismissViewer = { viewer = null },
                emojiExpanded = emojiExpanded,
                emojiPanelShiftDownPx = state.menuEmojiPanelShiftDownPx,
                onEmojiPanelShiftDown = vm::syncEmojiPanelShiftDown,
                // Long pressing the 7th "More" in the shortcut emoticon row must actually open the full emoticon panel.
                // Previously, the default empty callback was used, and the status remained unchanged after clicking, showing "no response".
                onExpandEmoji = { emojiExpanded = true },
                onCollapseEmoji = { emojiExpanded = false },
                onRequestRevoke = { message -> pendingRevoke = message },
                onRequestDelete = { message ->
                    pendingDeleteSelected = false
                    pendingDelete = message
                },
                onRequestForward = { message ->
                // Process (confirmed by user 2026-12-10):
                // Long press → Forward → Selector (select target + write postscript) → **Direct forward**.
                //
                // No more confirmation boxes: the postscript input box has been moved from the confirmation pop-up window on the chat page to
                // At the bottom of the selector (design draft `341:1943`), playing it again is equivalent to asking the user to fill in twice.
                forwardViewerMedia(message)
            },
                onForwardViewerMedia = forwardViewerMedia,
            )
        }
        if (fullScreenOverlay == null) {
            floatLayersComposable()
        } else {
            // Long press the floating layer (white 0.7 mask + menu) to cover the status bar and bottom system area.
            // Cannot stay in chatPageRoot() (with navigationBarsPadding) and
            // Within the statusBarsPadding of the navigation layer - otherwise the masking layer will not cover the two system bars.
            //
            // ⚠️ Registration can only be done once in the effect: calling show() during the combination period will write to the host
            // status and trigger repeated combinations; and after returning to the session list, the old slot may still hold the previous
            // ChatScreen's viewer/onDismiss closure. Use rememberUpdatedState
            // Let the host dynamically read the latest floating layer content and dismiss when leaving the combination.
            val latestFloatLayers = rememberUpdatedState(floatLayersComposable)
            DisposableEffect(Unit) {
                fullScreenOverlay { latestFloatLayers.value() }
                onDispose { clearFullScreenOverlay?.invoke() }
            }
        }

        state.teamInvalidReason?.let { reason ->
            TeamInvalidDialog(reason = reason, onConfirm = onBack)
        }

        pendingRevoke?.let { message ->
            NIMConfirmDialog(
                title = stringResource(R.string.chat_revoke_confirm_title),
                message = stringResource(R.string.chat_revoke_confirm_message),
                confirmText = stringResource(R.string.chat_revoke_confirm_positive),
                onConfirm = {
                    pendingRevoke = null
                    vm.revokeMessage(message)
                },
                onDismiss = { pendingRevoke = null },
            )
        }

        // Long press to delete a single item or delete multiple selections will first go through the confirmation pop-up window at the bottom; canceling will not delete or change the status of the multiple selections.
        val deleteMessage = pendingDelete
        if (deleteMessage != null || pendingDeleteSelected) {
            NIMConfirmDialog(
                title = stringResource(R.string.chat_action_delete),
                message = stringResource(R.string.chat_delete_confirm_message),
                confirmText = stringResource(R.string.chat_action_delete),
                destructive = true,
                onConfirm = {
                    pendingDelete = null
                    pendingDeleteSelected = false
                    if (deleteMessage != null) {
                        vm.deleteMessage(deleteMessage)
                    } else {
                        vm.deleteSelected()
                    }
                },
                onDismiss = {
                    pendingDelete = null
                    pendingDeleteSelected = false
                },
            )
        }
    }
}

/**
 * Invalid prompts for group disbandment/being kicked/leaving the group.
 *
 * Old project `ChatTeamFragment.showDialogToFinish`: Click OK to end the chat page.
 * Here, use the shared bottom to confirm the pop-up layer, and then go to `onBack` after confirmation; mask/return also exits through the same path.
 * Because the session has expired at this time, you will only see old messages that cannot be sent if you stay on the chat page.
 */
@Composable
private fun TeamInvalidDialog(
    reason: TeamInvalidReason,
    onConfirm: () -> Unit,
) {
    val messageRes = when (reason) {
        TeamInvalidReason.DISMISSED -> R.string.chat_team_be_removed_content
        TeamInvalidReason.KICKED -> R.string.chat_team_be_kick_content
        TeamInvalidReason.LEFT, TeamInvalidReason.NO_LONGER_EXISTS ->
            R.string.chat_team_invalid_content
    }
    NIMConfirmDialog(
        title = stringResource(R.string.chat_team_be_removed_title),
        message = stringResource(messageRes),
        confirmText = stringResource(R.string.team_setting_confirm),
        cancelText = stringResource(R.string.team_setting_cancel),
        showCancel = false,
        onConfirm = onConfirm,
        onDismiss = onConfirm,
    )
}

/**
 * Create a factory for ViewModel.
 *
 * `ChatViewModel` requires `conversationId` and `Application`,
 * Cannot be constructed with no parameters. Using `viewModelFactory` + `initializer` is the most direct way to write it.
 * No need to introduce Hilt/DI.
 */
@Composable
private fun viewModelFactory(
    conversationId: String,
    title: String,
    avatarUrl: String,
    teamHint: Boolean,
): ViewModelProvider.Factory {
    val application = LocalContext.current
        .applicationContext as Application
    // Implement Factory directly instead of using initializer DSL:
    // The latter API has been named (create/initializer) between different lifecycle versions.
    // Direct implementation is the most stable and does not depend on the specific version.
    return object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ChatViewModel(application, conversationId, title, avatarUrl, teamHint) as T
    }
}

/**
 * Header column.
 *
 * Design draft: height 56, left and right padding 16, return key + avatar 36 + title 14sp/600.
 *
 * Notes on the design draft specifically mention: "Opacity bottom + level higher than the message area = messages rolling off the screen are naturally covered,
 * Instead of relying on overflow hard cutting (hard cutting will expose the straight edge at 117, the actual measured difference is 6px)."
 * So here we use **opaque surface background color** without setting any transparency.
 */
/**
 * Distribution after selecting an item in the attachment panel.
 *
 * Extracted to prevent the main layout of `ChatScreen` from being interrupted by the `when` branch
 * (It already has a header bar/list/input area/three floating layers, and it will be too long if you add branches).
 *
 * @param onHint Pop prompt. Video calling is not implemented in this issue. A prompt is used to tell the user that "the button is not broken."
 */

/**
 * Construct a request for "open video".
 *
 * The viewer only maintains the current single video (user confirmation: multi-video switching is not supported yet),
 * So no longer collect all videos in the session.
 *
 * @return null means it is not a video message
 */
private fun buildVideoRequest(
    message: NIMessage,
): VideoRequest? {
    // Play within the app without skipping the system player:
    // After jumping out, the user cannot return to the chat, and the remote video (only the URL) cannot be clicked.
    if (message.content !is Content.Video) return null
    return VideoRequest(message)
}

/**
 * Prompt callback: change the resource ID to Toast.
 *
 * `remember(context)` makes lambda stable between reorganizations and avoids downstream Composable issues
 * Function reference changes and invalid reorganization.
 */
@Composable
private fun rememberToastHint(context: Context): (Int) -> Unit {
    val hint: (Int) -> Unit = { resId ->
        Toast.makeText(context, resId, Toast.LENGTH_SHORT).show()
    }
    return remember(context) { hint }
}

/**
 * Consume ViewModel's one-time events.
 *
 * ## Why subscribe in Composable instead of playing Toast directly in VM?
 *
 * VM does not support `Context` (hard constraint of `chatcore` layer). Whenever you need to read resources,
 * The action of jumping to the system page is converted into actual behavior by the UI layer here.
 *
 * Current events:
 * - `fileToOpen`: Open file with system application
 * - `voiceError`: recording failed (microphone is occupied, etc.)
 * - `tips`: Operation result tips (copying successfully, marking failure...)
 */
@Composable
private fun ChatViewModel.CollectOneShotEvents(context: Context) {
    // "Open the file with system application": only throw the path, jump here
    LaunchedEffect(Unit) {
        fileToOpen.collect { path -> openWithSystem(context, path) }
    }
    val micDeniedText = stringResource(R.string.chat_voice_permission_denied)
    LaunchedEffect(Unit) {
        voiceError.collect {
            Toast.makeText(context, micDeniedText, Toast.LENGTH_SHORT).show()
        }
    }

    // Operation result prompt: Check the copy at the UI layer (ViewModel only throws event types)
    val copiedText = stringResource(R.string.chat_action_copied)
    val markFailedText = stringResource(R.string.chat_action_mark_failed)
    val translateFailedText = stringResource(R.string.chat_action_translate_failed)
    val reactionFailedText = stringResource(R.string.chat_action_reaction_failed)
    val collectedText = stringResource(R.string.chat_action_collected)
    val collectFailedText = stringResource(R.string.chat_action_collect_failed)
    val fileOpenFailedText = stringResource(R.string.chat_search_download_failed)
    val deletedText = stringResource(R.string.chat_action_deleted)
    // Withdrawal failure/timeout: The old project distinguishes two types of copywriting and does not merge them into one sentence of "failure"
    val revokeFailedText = stringResource(R.string.chat_revoke_error)
    val revokeOverTimeText = stringResource(R.string.chat_revoke_over_time)
    val forwardSuccessText = stringResource(R.string.forward_success)
    val forwardPartialText = stringResource(R.string.forward_partial)
    val forwardFailedText = stringResource(R.string.forward_failed)
    LaunchedEffect(Unit) {
        tips.collect { tip ->
            val text = when (tip) {
                Tip.Copied -> copiedText
                Tip.MarkFailed -> markFailedText
                Tip.TranslateFailed -> translateFailedText
                Tip.ReactionFailed -> reactionFailedText
                Tip.Collected -> collectedText
                Tip.CollectFailed -> collectFailedText
                Tip.FileOpenFailed -> fileOpenFailedText
                Tip.Deleted -> deletedText
                Tip.RevokeFailed -> revokeFailedText
                Tip.RevokeOverTime -> revokeOverTimeText
                Tip.ForwardSuccess -> forwardSuccessText
                Tip.ForwardPartial -> forwardPartialText
                Tip.ForwardFailed -> forwardFailedText
            }
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        }
    }
}

/**
 * The modifier chain of the chat page root container. The three constraints are all determined by going through pitfalls, and they are scattered in the main layout and can easily be deleted by mistake:
 *
 * | Modifiers | Rules | Consequences of violation |
 * | --- | --- | --- |
 * | `statusBarsPadding` | **cannot be added** | The navigation layer has been added, plus an extra blank space at the top |
 * | `navigationBarsPadding` | **Must be added** | If the navigation layer is not added, the input field will be covered by the three-key navigation |
 * | `imePadding` | **Cannot be added here** | When the keyboard is popped up, the entire page will be pushed up, leaving no space for the floating layer |
 *
 * `imePadding` is added to the inner Column.
 */
private fun Modifier.chatPageRoot(): Modifier = composed {
    this
        .fillMaxSize()
        .background(NIMTheme.colors.background)
        .navigationBarsPadding()
}

/** Collapse the panel when sliding beyond this pixel (about 8dp @ 3.5 density, enough to distinguish clicks and sliding)*/
private const val SCROLL_HIDE_THRESHOLD_PX = 28f

// The soft keyboard has been drawn to `ui/common/KeyboardUtils.kt` (there can only be one implementation of the same capability).
// The original implementation uses `context as? Activity` here, which will almost certainly return null in Compose.
// This causes the "sliding list to collect keyboard" to be silently disabled for a long time - see the comments of that file for details.

/**
 * Write text to the system clipboard.
 *
 * ## Why use `ClipData.newPlainText` instead of `setText`
 *
 * `setText` only stores plain text, and some applications (especially under Android 10) will get it when reading
 * Null value. `newPlainText(label, text)` with a label is the officially recommended writing method.
 * Better compatibility.
 *
 * ## label why write "message"
 *
 * It is the source tag displayed for system clipboard management interfaces (such as Android 13's Clipboard Preview).
 * Use English constants instead of multilingual copy: this text only appears in the system UI,
 * It doesn’t make much sense as the App language changes, and some systems will treat label as a type identifier.
 */
private fun copyToClipboard(context: Context, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        ?: return
    manager.setPrimaryClip(ClipData.newPlainText("message", text))
}

/**
 * Three full-screen floating layers on the chat page: video playback, large picture viewing, and long-press menu.
 *
 * ## Why extract it separately?
 *
 * They are a total of 40 lines of parameter-intensive calls, stuffed in `ChatScreen` will make the main layout
 * Difficult to read (codeGuard reports FunctionTooLong). After extracting `ChatScreen`
 * There are only four steps left: "Headbar → Message List → Input Area → Floating Layer".
 *
 * Hierarchical order: video → large picture → long press menu, the later ones cover the previous ones.
 */
@Composable
private fun BoxScope.ChatFloatLayers(
    vm: ChatViewModel,
    state: com.netease.yunxin.kit.im.chat.ui.ChatUiState,
    media: com.netease.yunxin.kit.im.chat.ui.media.ChatMediaActions,
    playingVideo: VideoRequest?,
    onDismissVideo: () -> Unit,
    viewer: ViewerRequest?,
    onDismissViewer: () -> Unit,
    emojiExpanded: Boolean,
    emojiPanelShiftDownPx: Int = 0,
    onEmojiPanelShiftDown: (Int) -> Unit = {},
    onExpandEmoji: () -> Unit = {},
    onCollapseEmoji: () -> Unit,
    /** Pop up the confirmation box before withdrawing: only register the "message to be withdrawn", and the outer layer determines the pop-up window*/
    onRequestRevoke: (NIMessage) -> Unit = {},
    /** Pop up a confirmation box before deleting: only register "messages to be deleted", and the outer layer determines the pop-up window*/
    onRequestDelete: (NIMessage) -> Unit = {},
    /** Forwarding: Pull up the target selector and wait for confirmation, implemented by the outer layer*/
    onRequestForward: (NIMessage) -> Unit = {},
    /** Forwarding at the top of the viewer (picture/video): also use the outer forwarding link*/
    onForwardViewerMedia: (NIMessage) -> Unit = {},
) {
    // The clipboard requires a Context. Use LocalContext instead of adding new parameters:
    // This layer already has 10 parameters, adding another "context" will drown out the real business parameters.
    val context = LocalContext.current

    // In-app video playback page: full-screen floating layer, covering everything (design draft 413:5087 white background).
    playingVideo?.let { request ->
        VideoPlayerScreen(
            video = request.message.content as Content.Video,
            onDismiss = onDismissVideo,
            onForward = { onForwardViewerMedia(request.message) },
            onSave = { video -> media.saveMedia(video.path.ifBlank { video.url }, isVideo = true) },
        )
    }

    // Large image viewer: full-screen floating layer, covering everything (including header bar and input field; design draft 413:4849 white background).
    viewer?.let { request ->
        ImageViewer(
            image = request.message.content as Content.Image,
            onDismiss = onDismissViewer,
            onForward = { onForwardViewerMedia(request.message) },
            onSave = { image -> media.saveMedia(image.path.ifBlank { image.url }, isVideo = false) },
        )
    }

    // Long press the menu + emoticon panel: cover the message area and input field (the lay of the design draft is spread from y=58 to the bottom of the screen),
    // Only the header bar is visible - users can also see "Who they are chatting with."
    ChatOverlays(
        message = state.menuMessage,
        anchor = state.menuAnchor,
        emojiExpanded = emojiExpanded,
        emojiPanelShiftDownPx = emojiPanelShiftDownPx,
        onEmojiPanelShiftDown = onEmojiPanelShiftDown,
        moreExpanded = state.menuMoreExpanded,
        emojiOnly = state.menuEmojiOnly,
        imageRun = state.menuImageRun,
        pressedImage = state.menuPressedImage,
        reactions = state.menuMessage?.let { state.reactions[it.messageClientId] }.orEmpty(),
        unknownReactions = state.menuMessage?.let { state.unknownReactions[it.messageClientId] }.orEmpty(),
        // Close the pop-up window after clicking on the emoticon (optimistic update, local status changes immediately, no need to wait for the server)
        onReaction = { index ->
            state.menuMessage?.let { vm.toggleReaction(it, index) }
            vm.closeMenu()
            onCollapseEmoji()
        },
        onUnknownReaction = { rawIndex, extension ->
            state.menuMessage?.let { vm.removeUnknownReaction(it, rawIndex, extension) }
            vm.closeMenu()
            onCollapseEmoji()
        },
        onExpandEmoji = onExpandEmoji,
        onCollapseEmoji = onCollapseEmoji,
        onAction = { action ->
            handleMenuAction(
                vm = vm,
                message = state.menuMessage,
                action = action,
                onCopy = { text ->
                    copyToClipboard(context, text)
                    vm.onCopied()
                },
                onCloseMenu = onCollapseEmoji,
                pendingRevoke = onRequestRevoke,
                pendingDelete = onRequestDelete,
                onForward = onRequestForward,
            )
        },
        onDismiss = {
            // Close the emoticon panel when closing the menu, otherwise you will directly see the expanded state next time you press and hold
            onCollapseEmoji()
            vm.closeMenu()
        },
    )
}

/**
 * [onScroll] is triggered when sliding.
 *
 * ## Why the commission Modifier extension
 *
 * `pointerInput { awaitPointerEventScope { while { when { ... } } } }`
 * If written directly in the layout, there will be 5 levels of nesting, plus the outer Box/Column, it will exceed 8 levels.
 * (codeGuard reports DeepNesting). After the commission expansion, the main layout only sees one line of modifiers.
 *
 * ## Why not detectScrollGestures
 *
 * You have to wait for LazyColumn to consume the gesture first before calling back. The panel will move first and then close, which looks sluggish.
 * Here we directly look at "whether the longitudinal displacement exceeds the threshold after pressing".
 */
private fun Modifier.hidePanelsOnScroll(onScroll: () -> Unit): Modifier = this.pointerInput(Unit) {
    var downY = 0f
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull() ?: continue
            if (!change.pressed) continue
            if (!change.previousPressed) {
                downY = change.position.y
                continue
            }
            if (abs(change.position.y - downY) > SCROLL_HIDE_THRESHOLD_PX) onScroll()
        }
    }
}

/**
 * Message list area.
 *
 * ## Why take it out?
 *
 * These 40 lines are a dense call with 12 parameters. Sandwiched in the middle of `ChatScreen` will make it difficult to see clearly.
 * Main structure (head bar → message area → input area → floating layer). After extracting `ChatScreen`
 * Restored to four steps that can be read at a glance.
 *
 * ## Why is the parameter a callback instead of a direct connection to the entire vm?
 *
 * Only "what the user did" is transparently transmitted here, and the specific actions are assembled by `ChatScreen`
 * (For example, to click on an emoticon, you need to press the keyboard, open the menu, and expand the panel at the same time - that is page-level arrangement.
 * does not belong to the message area).
 */
@Composable
private fun ColumnScope.MessageArea(
    state: ChatUiState,
    vm: ChatViewModel,
    playingAudioKey: String?,
    audioProgressMs: Long,
    fileDownloadProgress: Map<String, Int>,
    onScrollStart: () -> Unit,
    onLongPress: (NIMessage, Rect, List<NIMessage>, NIMessage?) -> Unit,
    /** Click the emoticon chip below the bubble (must bring index, otherwise you will not know which one you clicked)*/
    onReactionClick: (NIMessage, Long) -> Unit,
    onUnknownReactionClick: (NIMessage, Long, String?) -> Unit,
    /** Click the "+" icon → only play the emoticon panel (different from [onReactionClick] responsibilities)*/
    /** Click "+" → only open the expression panel; with bubble rectangle and complete picture group, the positioning is consistent with long pressing*/
    onAddReactionClick: (NIMessage, Rect, List<NIMessage>) -> Unit,
    onReeditClick: (NIMessage) -> Unit,
    onImageClick: (List<NIMessage>, Int) -> Unit,
    onVideoClick: (NIMessage) -> Unit,
    onQuoteMediaClick: (NIMessage, QuotedMediaPreview) -> Unit,
    onForwardedHistoryClick: (NIMessage, Content.ForwardedHistory) -> Unit,
    onAvatarClick: (accountId: String) -> Unit,
    onOpenReadState: (clientId: String) -> Unit,
) {
    Box(
        modifier = Modifier
            .weight(1f)
            // The bottom edge of the list visible area → the top edge of the input area 16dp (2026-12-07 user request).
            // Use padding instead of contentPadding: the latter only takes effect when the scroll reaches the end, and it is easy to reverse the direction of reverseLayout.
            .padding(bottom = ChatMetrics.Screen.LIST_TO_COMPOSER_GAP)
            .hidePanelsOnScroll(onScrollStart),
    ) {
        MessageList(
            listItems = state.items,
            isLoadingMore = state.isLoadingMore,
            hasMore = state.hasMore,
            historyPageCount = state.historyPageCount,
            onLoadMore = vm::loadMore,
            onResend = vm::resend,
            onAtBottomChange = vm::onAtBottomChange,
            // Both single chat and group chat are displayed as read, in different forms (see ReadStatusIcon).
            // Before 2026-12-14, only P2P was allowed here, and group chats were strictly excluded.
            showReadStatus = state.conversationType == ConversationType.P2P ||
                state.conversationType == ConversationType.TEAM,
            isTeam = state.conversationType == ConversationType.TEAM,
            onReadStatusClick = onOpenReadState,
            onMessageVisible = vm::markMessageVisible,
            peerReadTime = state.peerReadTime,
            peerReadStates = state.peerReadStates,
            onLongPress = onLongPress,
            reactions = state.reactions,
            unknownReactions = state.unknownReactions,
            selecting = state.isSelecting,
            selectedIds = state.selectedIds,
            onToggleSelect = vm::toggleSelection,
            onReactionClick = { message, index -> onReactionClick(message, index) },
            onUnknownReactionClick = onUnknownReactionClick,
            onAddReactionClick = onAddReactionClick,
            onReeditClick = onReeditClick,
            playingAudioKey = playingAudioKey,
            audioProgressMs = audioProgressMs,
            fileDownloadProgress = fileDownloadProgress,
            onAudioClick = vm::playAudio,
            onImageClick = onImageClick,
            onVideoClick = onVideoClick,
            onFileClick = vm::openFile,
            onQuoteMediaClick = onQuoteMediaClick,
            onForwardedHistoryClick = onForwardedHistoryClick,
            // Click the message bubble's avatar → Friend's business card (the same behavior as the title bar avatar)
            // ⚠️ Cannot be omitted: `MessageList.onAvatarClick` is empty by default.
            // If it is not uploaded, it means "no response when nodding the image" - the same type of bug as C1210-18.
            // It does not respond in multi-select mode to avoid accidentally jumping the page when selecting messages.
            onAvatarClick = { message ->
                if (!state.isSelecting) onAvatarClick(message.senderId)
            },
        )
    }
}

/**
 * Forward the original selection returned by the selector.
 *
 * @param conversationIds target conversation
 * @param postscript The postscript that the user fills in the input box at the bottom of the selector (design draft `341:1943`)
 */
data class RawForwardSelection(
    val conversationIds: List<String>,
    val postscript: String,
)
