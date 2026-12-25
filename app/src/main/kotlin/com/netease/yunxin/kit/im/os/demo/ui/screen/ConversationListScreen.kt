/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.ui.screen

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.netease.yunxin.kit.im.conversation.ui.ConversationListState
import com.netease.yunxin.kit.chatcore.ui.component.NetworkErrorBar
import com.netease.yunxin.kit.chatcore.sdk.NIMConnectionState
import com.netease.yunxin.kit.im.conversation.ui.component.TitleBarMenuItem
import com.netease.yunxin.kit.im.conversation.ui.component.NIMTitleBarMenu
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.conversation.model.ConversationItem
import com.netease.yunxin.kit.im.conversation.ui.ConversationListContent
import com.netease.yunxin.kit.im.conversation.ui.ConversationListViewModel
import com.netease.yunxin.kit.im.conversation.ui.component.ConversationActionItem
import com.netease.yunxin.kit.im.conversation.ui.component.ConversationActionState
import com.netease.yunxin.kit.im.conversation.ui.component.LocalFullScreenOverlay
import com.netease.yunxin.kit.im.conversation.ui.component.NIMConversationActionHost
import com.netease.yunxin.kit.im.conversation.ui.component.NIMConversationDeleteSheet
import com.netease.yunxin.kit.im.os.demo.R
import com.netease.yunxin.kit.im.os.demo.ui.component.NavBarAction
import com.netease.yunxin.kit.im.os.demo.ui.component.RootNavBar
import com.netease.yunxin.kit.im.os.demo.ui.component.SearchRow
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import com.netease.yunxin.kit.chatcore.ui.component.NIMConfirmDialog

/**
 * Conversation list page (Chat Tab, Design Screen 01).
 *
 * ## Data source
 *
 * List content is provided by [ConversationListContent] of `:ui-conversation`,
 * Use the SDK real conversation (`V2NIMConversationService`), no longer hard-coded sample data.
 *
 * ## This page is only responsible for "head bar + search line + long press menu arrangement"
 *
 * The list itself (three states, paging, row rendering) is all in the UI module, and there is no need to rewrite it when changing access methods.
 * Structure: header bar + search row + list (row height 64).
 * The "group filter row" has been removed from the design draft, and the list is next to the search row.
 *
 * ## Long press menu
 *
 * Posted to `LocalFullScreenOverlay` (hanging in the navigation layer, not constrained by statusBarsPadding),
 * Long press to display a full-screen overlay and a vertical menu anchored next to the conversation row.
 *
 * All operations are connected to the ViewModel, keeping the SDK as the only data source.
 */
@Composable
fun ConversationListScreen(
    accountId: String? = null,
    /**
 * Open a session.
     *
 * Passing `title` / `avatarUrl` is so that the chat header bar can immediately display the other party's nickname.
 * Instead of checking the conversation yourself (that would make `:ui-chat` depend on `:ui-conversation`).
     */
    onOpenChat: (conversationId: String, title: String, avatarUrl: String) -> Unit = { _, _, _ -> },
    onNewChat: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    /*Plus menu → "Add friend": Enter the user page search by account*/
    onAddFriend: () -> Unit = {},
    /*Plus menu → "Join Group": Press the group number to search for the group page*/
    onJoinGroup: () -> Unit = {},
    onCreateGroup: (Boolean) -> Unit = {},
) {
    val colors = NIMTheme.colors
    val overlay = LocalFullScreenOverlay.current

    // Only when the menu action shares the same ViewModel with the list can it affect the same data.
    val viewModel: ConversationListViewModel = viewModel()

    // Menu copy must be selected in a Composable context - onLongPress is not Composable
    val pinLabel = stringResource(R.string.conv_action_pin)
    val unpinLabel = stringResource(R.string.conv_action_unpin)
    // Plus sign button position + pop-up window visible and hidden
    var addButtonBounds by remember { mutableStateOf(Rect.Zero) }
    var showAddMenu by remember { mutableStateOf(false) }

    // TitleBar plus menu copywriting
    val addFriendLabel = stringResource(R.string.conv_menu_add_friend)
    val joinTeamLabel = stringResource(R.string.conv_menu_join_team)
    val discussionGroupLabel = stringResource(R.string.conv_menu_discussion_group)
    val advancedGroupLabel = stringResource(R.string.conv_menu_advanced_group)
    val notReadyHint = stringResource(R.string.conv_menu_not_ready)

    val context = LocalContext.current

    val operationFailedText = stringResource(R.string.conv_operation_failed)
    LaunchedEffect(Unit) {
        viewModel.operationFailures.collect {
            Toast.makeText(context, operationFailedText, Toast.LENGTH_SHORT).show()
        }
    }

    val muteLabel = stringResource(R.string.conv_action_mute)
    val unmuteLabel = stringResource(R.string.conv_action_unmute)
    val deleteLabel = stringResource(R.string.conv_action_delete)
    val actionText = ConversationActionText(
        pin = pinLabel,
        unpin = unpinLabel,
        mute = muteLabel,
        unmute = unmuteLabel,
        delete = deleteLabel,
    )
    val showDeleteConfirmation: (ConversationItem) -> Unit = { item ->
        overlay.show { dismiss ->
            NIMConversationDeleteSheet(
                conversationTitle = item.title,
                onConfirm = {
                    dismiss()
                    viewModel.delete(item.conversationId)
                },
                onDismiss = dismiss,
            )
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface),
    ) {
        // ---- Header bar: Big title + New session ----
        RootNavBar(title = stringResource(R.string.tab_chat)) {
            NavBarAction(
                icon = NIMTheme.icons.newChat.resolve(),
                contentDescription = stringResource(R.string.conv_new_chat),
                onClick = { showAddMenu = true },
                onBoundsChanged = { addButtonBounds = it },
            )
        }

        // ---- searchrow ----
        // Click the search box → Global search page (shares the same independent search page with the conversation list)
        SearchRow(
            placeholder = stringResource(R.string.conv_search_hint),
            onClick = onOpenSearch,
        )

        // ---- Disconnection prompt bar: sandwiched between the search box and the list ----
        //
        // Put it here rather than at the top of the entire homepage: the prompt description is "The list content may not be the latest",
        // Sticking to the list will have a causal relationship; pressing it below the header bar will make people think that the entire app is unavailable.
        // The old project also placed errorTv above the ConversationView and below the search line.
        val isConnected by NIMConnectionState.isConnected.collectAsStateWithLifecycle()
        if (!isConnected) {
            NetworkErrorBar()
        }

        // ---- List (real data)----
        ConversationListContent(
            onOpenChat = { conversationId ->
                // Find this item from the current list and bring the title and avatar with it.
                // If it cannot be found (almost impossible), an empty string is passed, and the chat page will return to display the session id.
                val content = viewModel.state.value as? ConversationListState.Content
                val item = content?.items?.firstOrNull { it.conversationId == conversationId }
                onOpenChat(conversationId, item?.title.orEmpty(), item?.avatarUrl.orEmpty())
            },
            viewModel = viewModel,
            onLongPress = { item, bounds ->
                overlay.show { dismiss ->
                    NIMConversationActionHost(
                        state = buildActionState(
                            item = item,
                            bounds = bounds,
                            text = actionText,
                            callbacks = ConversationActionCallbacks(
                                onStickTop = { pinned ->
                                    viewModel.stickTop(item.conversationId, pinned)
                                },
                                onMute = { mute ->
                                    viewModel.setMute(item.conversationId, mute)
                                },
                                onDelete = { showDeleteConfirmation(item) },
                            ),
                        ),
                        onDismiss = dismiss,
                    )
                }
            },
        )
    }
    // ---- TitleBar plus pop-up window ----
    //
    // Place it after the Column and use the overlay full-screen layer → the mask layer can cover the bottom TabBar.
    if (showAddMenu) {
        overlay.show { dismiss ->
            AddMenuOverlay(
                anchorBounds = addButtonBounds,
                items = listOf(
                    TitleBarMenuItem(
                        label = addFriendLabel,
                        icon = NIMTheme.icons.addFriend.resolve(),
                        onClick = {
                            // Close the pop-up window before jumping, otherwise you will see that the menu is still open when you return.
                            showAddMenu = false
                            dismiss()
                            onAddFriend()
                        },
                    ),
                    TitleBarMenuItem(
                        label = joinTeamLabel,
                        icon = NIMTheme.icons.joinGroup.resolve(),
                        onClick = {
                            showAddMenu = false
                            dismiss()
                            onJoinGroup()
                        },
                    ),
                    TitleBarMenuItem(
                        label = discussionGroupLabel,
                        icon = NIMTheme.icons.discussionGroup.resolve(),
                        onClick = {
                            showAddMenu = false
                            dismiss()
                            onCreateGroup(true)
                        },
                    ),
                    TitleBarMenuItem(
                        label = advancedGroupLabel,
                        icon = NIMTheme.icons.advancedGroup.resolve(),
                        onClick = {
                            showAddMenu = false
                            dismiss()
                            onCreateGroup(false)
                        },
                    ),
                ),
                onDismiss = {
                    showAddMenu = false
                    dismiss()
                },
            )
        }
    }
}

/**
 * The mask + menu of the plus sign pop-up window.
 *
 * Unlike the long press menu, there is no digging here - the anchor is the header button,
 * The menu is pasted below it, and the mask layer covers the entire screen.
 */
@Composable
private fun AddMenuOverlay(
    anchorBounds: Rect,
    items: List<TitleBarMenuItem>,
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        NIMTitleBarMenu(
            anchorBounds = anchorBounds,
            items = items,
            onDismiss = onDismiss,
        )
    }
}

/*Light prompt (used when the menu item has not been implemented yet)*/
private fun toast(context: Context, text: String) {
    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
}

/**
 * Assemble long press menu state.
 *
 * The menu copy is fetched from the string resource by the caller and passed in; all actions are received from the ViewModel.
 * The SDK notifies the driver list back to avoid inconsistency between the local state and the SDK.
 *
 * Operation sequence: Pin → Do Not Disturb → Delete.
 */
private fun buildActionState(
    item: ConversationItem,
    bounds: Rect,
    text: ConversationActionText,
    callbacks: ConversationActionCallbacks,
): ConversationActionState {
    return ConversationActionState(
        anchorBounds = bounds,
        items = listOf(
            ConversationActionItem(
                label = if (item.pinned) text.unpin else text.pin,
                onClick = { callbacks.onStickTop(!item.pinned) },
            ),
            ConversationActionItem(
                label = if (item.muted) text.unmute else text.mute,
                onClick = { callbacks.onMute(!item.muted) },
            ),
            ConversationActionItem(
                label = text.delete,
                isDestructive = true,
                onClick = callbacks.onDelete,
            ),
        ),
    )
}

/*Long press menu copy (localized).*/
private data class ConversationActionText(
    val pin: String,
    val unpin: String,
    val mute: String,
    val unmute: String,
    val delete: String,
)

/*Long press menu service callback.*/
private data class ConversationActionCallbacks(
    val onStickTop: (Boolean) -> Unit,
    val onMute: (Boolean) -> Unit,
    val onDelete: () -> Unit,
)
