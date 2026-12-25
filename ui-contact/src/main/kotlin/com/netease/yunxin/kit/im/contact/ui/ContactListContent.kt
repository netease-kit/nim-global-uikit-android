/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.ui

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.ui.component.NetworkErrorBar
import com.netease.yunxin.kit.chatcore.ui.component.NIMErrorState
import com.netease.yunxin.kit.chatcore.sdk.NIMConnectionState
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.contact.R
import com.netease.yunxin.kit.im.contact.model.ContactItem
import com.netease.yunxin.kit.im.contact.ui.component.ContactEmptyState
import com.netease.yunxin.kit.im.contact.ui.component.ContactIndexBar
import com.netease.yunxin.kit.im.contact.ui.component.ContactMetrics
import com.netease.yunxin.kit.im.contact.ui.component.ContactQuickEntryRow
import com.netease.yunxin.kit.im.contact.ui.component.ContactRow
import com.netease.yunxin.kit.im.contact.ui.component.ContactSectionHeader
import com.netease.yunxin.kit.im.contact.verify.ContactVerificationReadStore
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource

/**
 * Address book homepage.
 *
 * ## Layout (design draft `skin-default.html` screen 02)
 *
 * ```
 * ┌ Contacts [Add people] ┐ Header 56
 * ├ Search ───────────────────────────┤  searchrow 64
 * ├ ○ New Contacts                3   │  quick entry 64
 * ├ ○ Blocklist                       │  quick entry 64
 * ├ ○ My Groups                       │  quick entry 64
 * ├ A ─────────────────────────────────┤ Packet header 32
 * ├ (av) Alex Liu                     │  friendrow 64
 * ├ A ────────────────────────────────┤
 * ...
 * ```
 *
 * The right welt is an index column with 26 letters + #.
 *
 * ## Differences from the design draft (confirmed with the user)
 *
 * There are only 2 items drawn in the design draft quick entry (New Contacts/New Group).
 * The v4 feature list requires 3 items (verification message/blacklist/my group), **do 3 items according to the feature list**.
 *
 * ## top bar
 *
 * The header bar is provided by the host (RootNavBar of the demo). This component is only responsible for the content area.
 * In this way, ui-contact does not rely on the navigation implementation of the demo, nor does it create its own header bar style.
 */
@Composable
fun ContactListScreen(
    onOpenContact: (ContactItem) -> Unit = {},
    onOpenNewFriends: () -> Unit = {},
    onOpenVerificationMessages: ((() -> Unit) -> Unit) = {},
    onOpenBlocklist: () -> Unit = {},
    onOpenMyGroups: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ContactListViewModel = viewModel(),
) {
    ContactVerificationReadStore.initialize(LocalContext.current.applicationContext)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val verifyUnread by viewModel.verifyUnread.collectAsStateWithLifecycle()
    val onlineAccounts by viewModel.onlineAccounts.collectAsStateWithLifecycle()

    ContactListContent(
        state = state,
        verifyUnread = verifyUnread,
        onlineAccounts = onlineAccounts,
        onOpenContact = onOpenContact,
        onOpenNewFriends = onOpenNewFriends,
        onOpenVerificationMessages = {
            onOpenVerificationMessages(viewModel::refreshVerificationUnread)
        },
        onOpenBlocklist = onOpenBlocklist,
        onOpenMyGroups = onOpenMyGroups,
        onRetry = { viewModel.refresh() },
        onOpenSearch = onOpenSearch,
        modifier = modifier,
    )
}

/**
 * Content area (not dependent on ViewModel, convenient for preview and single test rendering).
 */
@Composable
fun ContactListContent(
    state: ContactListState,
    verifyUnread: Int,
    /**
 * Collection of online accounts.
     *
 * Parameterize instead of taking `OnlineStatusService` internally:
 * The positioning of this component is "not dependent on ViewModel, convenient for preview and single testing".
 * Reading the global singleton directly will destroy previewability.
     */
    onlineAccounts: Set<String> = emptySet(),
    onOpenContact: (ContactItem) -> Unit,
    onOpenNewFriends: () -> Unit,
    onOpenVerificationMessages: ((() -> Unit) -> Unit),
    onOpenBlocklist: () -> Unit,
    onOpenMyGroups: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSearch: () -> Unit = {},
) {
    val colors = NIMTheme.colors

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface),
    ) {
        // Click the search box → global search page (this page no longer has its own search, it will be a separate page)
        ContactSearchRow(onClick = onOpenSearch)

        // ---- Disconnection prompt bar: sandwiched between the search box and the list ----
        // Same position and caliber as the home page session list, see the comments of NetworkErrorBar
        val isConnected by NIMConnectionState.isConnected.collectAsStateWithLifecycle()
        if (!isConnected) {
            NetworkErrorBar()
        }

        when (state) {
            ContactListState.Loading -> CenteredBox {
                CircularProgressIndicator(color = colors.primary)
            }

            ContactListState.Empty -> ContactEmptyState()

            is ContactListState.Error -> NIMErrorState(
                onRetry = onRetry,
                title = stringResource(R.string.contact_load_failed),
            )

            is ContactListState.Content -> ContactSections(
                sections = state.sections,
                availableInitials = state.availableInitials,
                onlineAccounts = onlineAccounts,
                verifyUnread = verifyUnread,
                onOpenContact = onOpenContact,
                onOpenNewFriends = onOpenNewFriends,
                onOpenVerificationMessages = onOpenVerificationMessages,
                onOpenBlocklist = onOpenBlocklist,
                onOpenMyGroups = onOpenMyGroups,
                onOpenSearch = onOpenSearch,
            )
        }
    }
}

/**
 * searchrow。
 *
 * Design draft `.searchrow`: height 64, internal search box height 40 full circle.
 *
 * ## Currently it’s just the entrance space.
 *
 * The global search page is an independent function (v4 list "Global search page" line), this round is only the home page.
 * Therefore, clicking here will not cause a jump for the time being, and we will not create jump logic by ourselves.
 */
@Composable
private fun ContactSearchRow(onClick: () -> Unit) {
    val colors = NIMTheme.colors

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            // The entire search box area is clickable, not just the text
            .clickable(onClick = onClick)
            .padding(horizontal = ContactMetrics.H_INSET, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.surfaceVariant, RoundedCornerShape(percent = 50))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = NIMTheme.icons.search.resolve(),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = stringResource(R.string.contact_search_hint),
                fontSize = 15.sp,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

/**
 * quick entry + letter groupslist。
 *
 * ## Why use the same LazyColumn
 *
 * The quick entry area should be rolled together with the list (the design draft is rolled with the entire content).
 * Dividing into two scrolling containers will result in "the entrance area is fixed and the alphabet list is scrolled separately".
 * If it does not match the design draft, it will also waste screen height.
 */
@Composable
private fun ContactSections(
    sections: List<ContactSection>,
    availableInitials: Set<Char>,
    onlineAccounts: Set<String>,
    verifyUnread: Int,
    onOpenContact: (ContactItem) -> Unit,
    onOpenNewFriends: () -> Unit,
    onOpenVerificationMessages: ((() -> Unit) -> Unit),
    onOpenBlocklist: () -> Unit,
    onOpenMyGroups: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    val multiSkinColors = NIMTheme.colors
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // Letter → item subscript in LazyColumn.
    // Calculating once is enough: recalculation is required only when sections change.
    val letterToIndex = remember(sections) {
        val map = mutableMapOf<Char, Int>()
        // The first 4 items are quick entries, in order: New Contacts / My Groups / Verify Messages / Blocklist.
        var index = QUICK_ENTRY_COUNT
        sections.forEach { section ->
            map[section.initial] = index
            index += 1 + section.contacts.size
        }
        map
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            // ----Quick entry area (4 items)----
            item(key = "quick_new_contacts") {
                ContactQuickEntryRow(
                    icon = NIMTheme.icons.addContact.resolve(),
                    title = stringResource(R.string.contact_new_contacts),
                    iconBackground = multiSkinColors.primary,
                    fullBleedPainter = painterResource(R.drawable.ic_contact_new_contacts),
                    onClick = onOpenNewFriends,
                )
            }
            item(key = "quick_groups") {
                ContactQuickEntryRow(
                    icon = NIMTheme.icons.tabContacts.resolve(),
                    title = stringResource(R.string.contact_my_groups),
                    iconBackground = NIMTheme.colors.success,
                    fullBleedPainter = painterResource(R.drawable.ic_contact_group),
                    onClick = onOpenMyGroups,
                )
            }
            item(key = "quick_verification") {
                ContactQuickEntryRow(
                    icon = NIMTheme.icons.messageRead.resolve(),
                    title = stringResource(R.string.contact_verification_message),
                    iconBackground = multiSkinColors.primary,
                    fullBleedPainter = painterResource(R.drawable.ic_contact_verify_message),
                    badgeCount = verifyUnread,
                    onClick = { onOpenVerificationMessages {} },
                )
            }
            item(key = "quick_blocked") {
                ContactQuickEntryRow(
                    icon = NIMTheme.icons.shieldCheck.resolve(),
                    title = stringResource(R.string.contact_blocklist),
                    iconBackground = NIMTheme.colors.error,
                    fullBleedPainter = painterResource(R.drawable.ic_contact_blocklist),
                    onClick = onOpenBlocklist,
                )
            }

            // ---- letter groups ----
            sections.forEach { section ->
                item(key = "header_${section.initial}") {
                    ContactSectionHeader(initial = section.initial)
                }
                items(
                    items = section.contacts,
                    key = { "contact_${it.accountId}" },
                ) { contact ->
                    val isLast = contact === section.contacts.last()
                    ContactRow(
                        item = contact,
                        isOnline = contact.accountId in onlineAccounts,
                        // The last line of the group does not draw a dividing line: the next line is borne by the next group header.
                        showDivider = !isLast,
                        onClick = { onOpenContact(contact) },
                    )
                }
            }
        }

        // ---- Alphabetical index column on the right ----
        ContactIndexBar(
            available = availableInitials,
            onSelect = { letter ->
                val target = letterToIndex[letter] ?: return@ContactIndexBar
                scope.launch { listState.scrollToItem(target) }
            },
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

/*The number of shortcut entries, used to calculate the subscript of the letter group in the list*/
private const val QUICK_ENTRY_COUNT = 4

/** blocklistentryiconbackground color（design draft `#537FE4`） */
// Blacken the bottom of the icon: there is no such page in the design draft, and the diluted state of the error color is temporarily used (read NIMTheme.colors.error)

/*My group entrance icon background color*/
// My group icon bottom: ✅ #60CFA7 of the design draft screen 31/32, use colors.success instead

/*Centered container: loaded / empty / error shared by three states*/
@Composable
private fun CenteredBox(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
        content = content,
    )
}
