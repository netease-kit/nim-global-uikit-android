/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.ui.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.contact.ui.ContactListScreen
import com.netease.yunxin.kit.im.os.demo.R
import com.netease.yunxin.kit.im.os.demo.ui.component.NavBarAction
import com.netease.yunxin.kit.im.os.demo.ui.component.RootNavBar
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier

/**
 * contacts tab。
 *
 * Here we only assemble the "header bar + content area":
 * - The header bar (`Contacts` title + the add icon in the upper right corner) remains in the demo because it is the navigation style of the shell,
 * ui-contact should not rely on the navigation implementation of the demo in turn
 * - Content area (search line / 3 shortcuts / letter group / index column) from `:ui-contact`
 *
 * Design draft: `skin-default.html` Screen 02.
 */
@Composable
fun ContactListScreen(
    onOpenContactDetail: (accountId: String) -> Unit = {},
    onOpenNewFriends: () -> Unit = {},
    onOpenVerificationMessages: ((() -> Unit) -> Unit) = {},
    onOpenBlocklist: () -> Unit = {},
    onOpenMyGroups: () -> Unit = {},
    onAddContact: () -> Unit = {},
    /*Click the search box → Global search page*/
    onOpenSearch: () -> Unit = {},
) {
    val colors = NIMTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface),
    ) {
        RootNavBar(title = stringResource(R.string.tab_contacts)) {
            // Design draft address book header: humanoid + plus sign
            NavBarAction(
                icon = NIMTheme.icons.addContact.resolve(),
                contentDescription = stringResource(R.string.contact_add),
                // Adding a friend page is an independent function (v4 list "Add a friend page"). In this round, only the entrance
                // The callback is exposed and the host decides where to jump.
                onClick = onAddContact,
            )
        }

        ContactListScreen(
            onOpenContact = { onOpenContactDetail(it.accountId) },
            onOpenNewFriends = onOpenNewFriends,
            onOpenVerificationMessages = onOpenVerificationMessages,
            onOpenBlocklist = onOpenBlocklist,
            onOpenMyGroups = onOpenMyGroups,
            onOpenSearch = onOpenSearch,
            modifier = Modifier.weight(1f),
        )
    }
}
