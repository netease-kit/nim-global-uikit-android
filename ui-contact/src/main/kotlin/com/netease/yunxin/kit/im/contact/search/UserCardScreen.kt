/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import android.widget.Toast
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.ui.component.NIMConfirmDialog
import com.netease.yunxin.kit.chatcore.ui.component.NIMListEmpty
import com.netease.yunxin.kit.chatcore.ui.component.NIMListLoading
import com.netease.yunxin.kit.im.contact.R
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.offset
import com.netease.yunxin.kit.chatcore.ui.component.NIMSecondaryNavBar

/**
 * Friend card page (supports both "friends" and "non-friends").
 *
 * ## Design draft
 *
 * Ardot `341:9295`. Structure from top to bottom:
 * Blurred background → Navigation bar → Information area → Quick operations → Group list.
 *
 * ## Two forms (user decision on 2026-12-10)
 *
 * | | Friends | Not Friends |
 * | --- | --- | --- |
 * | Title | **Remarks > Username > id** | Username > id |
 * | "More" in the upper right corner | Yes (notes/delete friends) | **No** |
 * | Quick Operations | Message / Video / Audio / Search | **Only "Add Friend"** |
 * | Content Area | Shared Content | **None** |
 *
 * ## Why does the same page support two forms?
 *
 * User 2026-12-10: "This page supports both friends and non-friends.
 * If you are not a friend, just remove the friend-related functions and add a friend button at the bottom."
 * (User 2026-12-24: Add Friend has been mentioned below the information area, arranged in order of content, and the bottom is no longer fixed.)
 * One page is easier to maintain than two pages, and you don't have to judge "Is this person a friend or which page to enter" when jumping.
 *
 * ## The page changes with friends
 *
 * `UserCardViewModel` listened to `onFriendInfoChanged` / `onFriendDeleted` /
 * `onFriendAdded` / `onFriendAddRejected`, so the notes were changed elsewhere and friends were deleted.
 * Once the other party agrees to the application, this page will automatically change the form.
 *
 * @param accountId user account
 * @param onBack return
 * @param onSendMessage Click "Send Message"
 */
@Composable
fun UserCardScreen(
    accountId: String,
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    /**
     * Start a video call.
     *
     * The calling component is in the demo layer (`call-ui` registered `imkit://call/single.page`),
     * ui-contact does not rely on it, so it is injected externally - the same method as the chat page `onVideoCall`.
     */
    onVideoCall: (String) -> Unit = {},
    /** Initiate an audio call. Same as above. */
    onAudioCall: (String) -> Unit = {},
    /**
     * Open the "Mark" message list.
     *
     * User 2026-12-11: One of the Mark page entrances is on this page.
     * Injected by demo: ui-contact does not depend on ui-chat (Mark page is over there).
     */
    onOpenMark: (String) -> Unit = {},
    /** Open the current conversation message search page and switch to the Media Tab. */
    onOpenMediaSearch: (String) -> Unit = {},
    /** Open the current session message search page and switch to the Documents/Files Tab. */
    onOpenDocumentsSearch: (String) -> Unit = {},
    /** Open the current conversation message search page (default Text Tab). */
    onOpenSearch: (String) -> Unit = {},
    /**
     * Open the "Remarks" editing page (User 2026-12-23: Notes editing is an independent page, not a pop-up window at the bottom).
     *
     * Injected by the demo navigation layer: ui-contact is not aware of routing, and the navigation layer pushes `NIMRoute.UserCardRemark(accountId)`.
     */
    onOpenRemarkEditor: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: UserCardViewModel = viewModel(
        key = "user_card_$accountId",
        factory = userCardViewModelFactory(accountId),
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Online collection real-time subscription: the other party’s logout/login is immediately reflected to the green dot
    val onlineAccounts by viewModel.onlineAccounts.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showMoreMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showBlockConfirm by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NIMTheme.colors.sectionCardPageBackground),
    ) {
        when (val current = state) {
            UserCardState.Loading -> NIMListLoading()

            is UserCardState.Failed -> NIMListEmpty(
                message = stringResource(R.string.id_search_failed),
            )

            is UserCardState.Content -> {
                UserCardBody(
                    state = current,
                    isOnline = current.accountId in onlineAccounts,
                    onOpenMark = onOpenMark,
                    onOpenMediaSearch = onOpenMediaSearch,
                    onOpenDocumentsSearch = onOpenDocumentsSearch,
                    onOpenSearch = onOpenSearch,
                    onBack = onBack,
                    onMoreClick = { showMoreMenu = true },
                    onAddFriend = {
                        viewModel.addFriend { ok ->
                            toast(
                                context,
                                ok,
                                R.string.user_card_add_friend_sent,
                                R.string.user_card_add_friend_failed,
                            )
                        }
                    },
                    onSendMessage = { onSendMessage(current.accountId) },
                    onVideoCall = { onVideoCall(current.accountId) },
                    onAudioCall = { onAudioCall(current.accountId) },
                    onBlockClick = { showBlockConfirm = true },
                    // "Remove blacklist" at the bottom is executed directly without popping up for confirmation:
                    // Unblocking is a **recoverable** benign operation, and doing it again will only result in one more click.
                    onUnblock = {
                        viewModel.unblockUser { ok ->
                            toast(
                                context,
                                ok,
                                R.string.user_card_unblocked,
                                R.string.user_card_unblock_failed,
                            )
                        }
                    },
                )

                UserCardDialogs(
                    state = current,
                    showMoreMenu = showMoreMenu,
                    showDeleteConfirm = showDeleteConfirm,
                    showBlockConfirm = showBlockConfirm,
                    onDismissMenu = { showMoreMenu = false },
                    onEditAlias = {
                        showMoreMenu = false
                        onOpenRemarkEditor(current.accountId)
                    },
                    onDelete = {
                        showMoreMenu = false
                        showDeleteConfirm = true
                    },
                    onDismissDelete = { showDeleteConfirm = false },
                    onDismissBlockConfirm = { showBlockConfirm = false },
                    onConfirmDelete = {
                        showDeleteConfirm = false
                        viewModel.deleteFriend { ok ->
                            toast(context, ok, R.string.user_card_deleted, R.string.user_card_delete_failed)
                        }
                    },
                    onConfirmBlock = {
                        showBlockConfirm = false
                        viewModel.blockUser { ok ->
                            toast(context, ok, R.string.user_card_blocked, R.string.user_card_block_failed)
                        }
                    },
                )
            }
        }
    }
}

/** Page body: background + navigation + scrollable content. */
@Composable
private fun UserCardBody(
    state: UserCardState.Content,
    /** Real-time online status, calculated by Screen from the global collection */
    isOnline: Boolean,
    /** Open the marked message list */
    onOpenMark: (String) -> Unit,
    onOpenMediaSearch: (String) -> Unit,
    onOpenDocumentsSearch: (String) -> Unit,
    onOpenSearch: (String) -> Unit,
    onBack: () -> Unit,
    onMoreClick: () -> Unit,
    onAddFriend: () -> Unit,
    onSendMessage: () -> Unit,
    onVideoCall: () -> Unit,
    onAudioCall: () -> Unit,
    onBlockClick: () -> Unit,
    onUnblock: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Top background (341:9400).
        //
        // ⚠️ User 2026-12-11: "The head background needs to extend to the status bar."
        //
        // Method: Use the reverse of `statusBarsPadding` for the background itself - that is, the background does not add padding,
        // Start drawing from the top of the screen; the content of the navigation bar moves downward to make way for the height of the status bar.
        // In this way, the image will be placed under the status bar (immersive), and the text will still avoid the status bar.
        UserCardHeroBackground()

        Column(modifier = Modifier.fillMaxSize()) {
            // Navigation bar. Fixed and not rolling – it should stay there when rolling.
            //
            // User 2026-12-11 Article 4: "The return button and title content adopt the same spacing rules as the settings page.
            // The title content is displayed in the center."
            //
            // So directly switch to the globally unified `NIMSecondaryNavBar` (`centerTitle = true`),
            // No longer maintain a set of navigation bars by yourself - the 12dp gap and 17sp font sizes in your own set are special cases.
            // Inconsistent with other secondary pages. After unification: left margin 20, title centered, return icon 24.
            NIMSecondaryNavBar(
                // User 2026-12-17: The titlebar no longer displays the name (the avatar/name area moves up 10dp).
                title = "",
                onBack = onBack,
                // Transparent background: The following is a picture of UserCardHeroBackground, which needs to show through.
                transparent = true,
                actions = {
                    // Only friends can have "More" (change notes/delete friends)
                    if (state.isFriend) {
                        UserCardNavMoreButton(onClick = onMoreClick)
                    }
                },
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    UserCardProfile(state = state, isOnline = isOnline)

                    if (state.isFriend) {
                        // Quick Actions: 4 shortcut buttons only for friends.
                        UserCardQuickActions(
                            onSendMessage = onSendMessage,
                            onVideoCall = onVideoCall,
                            onAudioCall = onAudioCall,
                            onSearch = { onOpenSearch(state.accountId) },
                        )
                        Spacer(Modifier.height(UserCardMetrics.CARD_GAP))
                        UserCardBasicInformation(state = state)
                        Spacer(Modifier.height(UserCardMetrics.CARD_GAP))
                        UserCardSections(
                            state = state,
                            onBlockClick = onBlockClick,
                            onUnblock = onUnblock,
                            // Business card page → Mark page. Need to convert accountId to session id,
                            // The conversion is done on the demo layer (where you can get the current login account).
                            onOpenMark = onOpenMark,
                            onOpenMediaSearch = onOpenMediaSearch,
                            onOpenDocumentsSearch = onOpenDocumentsSearch,
                        )
                    } else {
                        // User 2026-12-24: The Add button of non-friends is mentioned below the information area and arranged in order of content.
                        // The distance from the data area is 60dp, and it is no longer fixed at the bottom of the page.
                        Spacer(Modifier.height(UserCardMetrics.NON_FRIEND_SECTION_GAP))
                        UserCardAddFriendButton(
                            state = state,
                            onAddFriend = onAddFriend,
                            onUnblock = onUnblock,
                        )
                    }

                    Spacer(Modifier.height(UserCardMetrics.BOTTOM_BUTTON_BOTTOM_GAP))
                }
            }
        }
    }
}

/**
 * Top background (design draft `341:9400`).
 *
 * ## Use real pictures
 *
 * User 2026-12-10 provided `Frame 426.png` (402×364 light gray purple background image),
 * Corresponds to the `image 113` + `LAYER_BLUR 12` in the design draft.
 *
 * ## Why not add blur
 *
 * The blurring of the design draft was done on **photos** (the original pictures are real photos).
 * The image given by the user is already a soft gradient base image.
 * Stacking another 12px blur is just one more GPU sample in vain, and there is almost no visual difference.
 * So just do `ContentScale.Crop` overlay, no extra blur.
 *
 * ## size
 *
 * The picture is cropped according to `HERO_HEIGHT`, and horizontally `Crop` ensures that there is no white border in any screen width.
 * (The original image is 402 wide, which is narrower than most mobile phones. Without Crop, the background color will be exposed on both sides).
 */
@Composable
private fun UserCardHeroBackground() {
    // ⚠️ User 2026-12-11: "The head background needs to extend to the status bar."
    //
    // The navigation layer `AppNavHost` has been uniformly added with `statusBarsPadding()`.
    // Therefore, the content of the page starts from **bottom** of the status bar (this is a project rule and no additional content is allowed within the page).
    //
    // To make the background push to the top edge of the screen, you can only push the background upward out of the status bar:
    // Use `height(status bar height + HERO_HEIGHT)` then `offset(y = -status bar height)`,
    // Visually, the picture is drawn from y=0, and its layout occupancy is still below the status bar, which does not affect subsequent content.
    val statusBarHeight = WindowInsets.statusBars.getTop(LocalDensity.current)
    val modifier = Modifier
        .fillMaxWidth()
        .height(UserCardMetrics.HERO_HEIGHT + with(LocalDensity.current) { statusBarHeight.toDp() })
        .offset(y = with(LocalDensity.current) { (-statusBarHeight).toDp() })
    // User 2026-12-17: In dark mode, the head background and titlebar background are changed to a pure black background, and the header image is not displayed.
    if (NIMTheme.isDark) {
        Box(modifier = modifier.background(NIMTheme.colors.sectionCardPageBackground))
        return
    }
    Box(
        modifier = modifier,
    ) {
        Image(
            painter = painterResource(R.drawable.user_card_hero_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // The bottom fades towards the background color of the page: there cannot be a hard edge between the bottom edge of the image and the white content area
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.6f to Color.Transparent,
                        1f to NIMTheme.colors.sectionCardPageBackground,
                    ),
                ),
        )
    }
}

/**
 * The "More" button on the right side of the header bar (shown only for friends).
 *
 * The size is consistent with the return button of `NIMSecondaryNavBar` (`spacing.iconSize` = 24),
 * In this way, the two hot spots on the left and right side of the header column look the same size.
 */
@Composable
private fun UserCardNavMoreButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(NIMTheme.spacing.iconSize)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        UserCardNavMoreIcon()
    }
}

/** Unified "success/failure" prompts. */
internal fun toast(
    context: Context,
    ok: Boolean,
    okRes: Int,
    failRes: Int,
) {
    Toast.makeText(context, if (ok) okRes else failRes, Toast.LENGTH_SHORT).show()
}

/**
 * Assembly of three floating layers on the page: More menu/Delete confirmation/Block confirmation.
 *
 * It was extracted to reduce the number of nesting levels of [UserCardScreen] to less than 5 levels.
 * (`DeepNesting` of `code_guard`), and at the same time, the switching status of the floating layer is concentrated in one place.
 *
 * The remark editor was originally a pop-up window at the bottom, and has been changed to an independent page according to user 2026-12-23
 * ([UserCardRemarkScreen], opened by the navigation layer via [onOpenRemarkEditor]).
 */
@Composable
private fun UserCardDialogs(
    state: UserCardState.Content,
    showMoreMenu: Boolean,
    showDeleteConfirm: Boolean,
    showBlockConfirm: Boolean,
    onDismissMenu: () -> Unit,
    onEditAlias: () -> Unit,
    onDelete: () -> Unit,
    onDismissDelete: () -> Unit,
    onDismissBlockConfirm: () -> Unit,
    onConfirmDelete: () -> Unit,
    onConfirmBlock: () -> Unit,
) {
    if (showMoreMenu) {
        UserCardMoreMenu(
            onEditAlias = onEditAlias,
            onDelete = onDelete,
            onDismiss = onDismissMenu,
        )
    }

    if (showDeleteConfirm) {
        NIMConfirmDialog(
            title = stringResource(R.string.user_card_delete_title),
            message = stringResource(R.string.user_card_delete_message, state.displayName),
            confirmText = stringResource(R.string.user_card_delete_confirm),
            // Deleting friends is irreversible, the OK button is in red
            destructive = true,
            onConfirm = onConfirmDelete,
            onDismiss = onDismissDelete,
        )
    }

    if (showBlockConfirm) {
        UserCardBlockConfirmSheet(
            state = state,
            onConfirm = onConfirmBlock,
            onDismiss = onDismissBlockConfirm,
        )
    }
}

/** Factory of `UserCardViewModel`. */
internal fun userCardViewModelFactory(accountId: String): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            UserCardViewModel(accountId) as T
    }
