/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.ui.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.netease.yunxin.kit.chatcore.i18n.LocaleController
import com.netease.yunxin.kit.chatcore.NIMKit
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.os.demo.R
import com.netease.yunxin.kit.im.os.demo.ui.appearanceSummary
import com.netease.yunxin.kit.im.os.demo.ui.languageLabel
import com.netease.yunxin.kit.im.os.demo.ui.component.RootTabBar
import com.netease.yunxin.kit.im.os.demo.ui.component.TabItem
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.LaunchedEffect

/**
 * Home scaffolding: three root Tabs (Conversation List/Contacts/Settings).
 *
 * ## Structure
 *
 * ```
 * ┌────────────────────┐
 * │ Status Bar (System) │
 * ├────────────────────┤
 * │ Sub-page content (including header bar) │ ← Three Screens each with RootNavBar
 * │                    │
 * ├────────────────────┤
 * │ Tab Bar 102         │
 * └────────────────────┘
 * ```
 *
 * **Tab state is saved by the `HomeTabViewModel` of the Home route** - When returning from the secondary page, the Tab before the user left is retained and does not automatically reset to the session list.
 *
 * ## Red dot at the bottom (2026-12-10 user added)
 *
 * - Conversation Tab: There are unread messages
 * - Address Book Tab: There is a verification message
 *
 * Data is provided by [HomeBadgeViewModel] and automatically updated with SDK events.
 */
@Composable
fun HomeScaffold(
    /*Open a conversation: bring a title and avatar for direct use in the chat header bar*/
    onOpenChat: (conversationId: String, title: String, avatarUrl: String) -> Unit =
        { _, _, _ -> },
    onOpenAppearance: () -> Unit = {},
    onOpenLanguage: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    /*Click on the friend in the address book → open the profile page (pass accountId)*/
    onOpenContactProfile: (String) -> Unit = {},
    /** contacts → blocklist */
    onOpenBlocklist: () -> Unit = {},
    /*Address Book → My Groups*/
    onOpenMyGroups: () -> Unit = {},
    /** contacts / conversationlist → globalsearch page */
    onOpenSearch: () -> Unit = {},
    /*Conversation list plus sign → "Add friend"*/
    onAddFriend: () -> Unit = {},
    /*Conversation list plus sign → "Join group"*/
    onJoinGroup: () -> Unit = {},
    /*Conversation List Plus → Create Discussion Group or Advanced Group*/
    onCreateGroup: (Boolean) -> Unit = {},
    /*"Add" in the address book header → Search for users by account*/
    onAddContact: () -> Unit = {},
    /*Address book → Verification message; callback parameter is used to refresh the red dot on the homepage after successful processing*/
    onOpenVerificationMessages: ((() -> Unit) -> Unit) = {},
    onLogout: () -> Unit = {},
) {
    val colors = NIMTheme.colors
    val tabViewModel: HomeTabViewModel = viewModel()
    val selectedTab by tabViewModel.selectedTab.collectAsStateWithLifecycle()

    // Bottom tab red dot: session unread/verification messages.
    // It is placed here (rather than in each Tab page) because the Tab Bar belongs to the shell.
    // None of the contents of the three Tabs recognize it.
    val badgeViewModel: HomeBadgeViewModel = viewModel()
    val hasUnreadMessage by badgeViewModel.hasUnreadMessage.collectAsStateWithLifecycle()
    val hasPendingVerification by
        badgeViewModel.hasPendingVerification.collectAsStateWithLifecycle()

    // Check again when returning to the front desk: the user may have read the message in the system notification or processed the application on another device.
    // These do not necessarily trigger the listening callbacks of this process.
    LifecycleResumeEffect(Unit) {
        badgeViewModel.refreshMessageBadge()
        badgeViewModel.refreshVerificationBadge()
        onPauseOrDispose { }
    }

    // ⚠️ **Also check when cutting Tab**.
    //
    // Previously, I only relied on LifecycleResumeEffect, but it was only triggered when "Activity life cycle resume".
    // And tab switching does not change the Activity life cycle - so
    // "Read the message on the conversation page → switch back to the homepage" This path **cannot get updates**.
    //
    // Rely on [selectedTab] as key, check it every time.
    LaunchedEffect(selectedTab) {
        badgeViewModel.refreshMessageBadge()
        badgeViewModel.refreshVerificationBadge()
    }

    // Tab labels use stringResource, which automatically follows any language.
    val tabs = listOf(
        TabItem(
            label = stringResource(R.string.tab_chat),
            icon = NIMTheme.icons.tabChat.resolve(),
            showDot = hasUnreadMessage,
        ),
        TabItem(
            label = stringResource(R.string.tab_contacts),
            icon = NIMTheme.icons.tabContacts.resolve(),
            showDot = hasPendingVerification,
        ),
        TabItem(
            label = stringResource(R.string.tab_settings),
            icon = NIMTheme.icons.tabSettings.resolve(),
        ),
    )

    val language by LocaleController.current.collectAsState()
    val skin by NIMKit.instance.skin.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface),
        // Status bar avoidance has been handled uniformly in AppNavHost and cannot be added here, otherwise it will be avoided twice.
    ) {
        // ---- content area ----
        //
        // ⚠️ The disconnection prompt is not here. It should be sandwiched "between the search box and the list",
        // The search box is inside each Tab page, so the prompt bar also sinks to each page for rendering.
        //
        // `SaveableStateHolder` remembers the interface state of each Tab (list scroll position, etc.).
        //
        // If not added: `when(selectedTab)` will lose the entire combination of the previous Tab.
        // `rememberLazyListState` of `LazyColumn` is reinitialized when switching back.
        // **The list will jump back to the top** - the data is not repulsed (ViewModel is the Activity scope),
        // But it visually looks like "reloading once".
        val tabStateHolder = rememberSaveableStateHolder()
        Box(modifier = Modifier.weight(1f)) {
            tabStateHolder.SaveableStateProvider(key = selectedTab) {
                when (selectedTab) {
                    0 -> ConversationListScreen(
                        onOpenChat = onOpenChat,
                        onOpenSearch = onOpenSearch,
                        onNewChat = {}, // guard:allow P4 conversation implementation (translated note)
                        onAddFriend = onAddFriend,
                        onJoinGroup = onJoinGroup,
                        onCreateGroup = onCreateGroup,
                    )
                    1 -> ContactListScreen(
                        onOpenContactDetail = onOpenContactProfile,
                        onOpenBlocklist = onOpenBlocklist,
                        onOpenMyGroups = onOpenMyGroups,
                        onOpenSearch = onOpenSearch,
                        onAddContact = onAddContact,
                        onOpenNewFriends = onAddContact,
                        onOpenVerificationMessages = { refreshContactUnread ->
                            onOpenVerificationMessages {
                                badgeViewModel.refreshVerificationBadge()
                                refreshContactUnread()
                            }
                        },
                    )
                    2 -> SettingsScreen(
                        onOpenAppearance = onOpenAppearance,
                        onOpenLanguage = onOpenLanguage,
                        onOpenProfile = onOpenProfile,
                        currentLanguageName = languageLabel(language),
                        // Returns the current skin name. After switching the skin, return to the settings page to directly see whether it has taken effect.
                        currentAppearanceSummary = appearanceSummary(skin),
                        onLogout = onLogout,
                    )
                }
            }
        }

        // ---- Tab Bar ----
        RootTabBar(
            items = tabs,
            selectedIndex = selectedTab,
            onSelect = tabViewModel::select,
        )
    }
}

/*Placeholder page: used for unimplemented secondary pages during P3~P7*/
@Composable
fun PlaceholderPage(title: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NIMTheme.colors.surface),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            style = NIMTheme.typography.body,
            color = NIMTheme.colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(NIMTheme.spacing.xl),
        )
    }
}
