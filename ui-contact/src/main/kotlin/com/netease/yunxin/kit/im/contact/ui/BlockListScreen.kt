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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.contact.selector.NIMFriendPicker
import com.netease.yunxin.kit.im.contact.selector.NIMFriendPickerConfig
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.chatcore.ui.component.NIMSecondaryNavBar
import com.netease.yunxin.kit.im.contact.R
import com.netease.yunxin.kit.im.contact.model.BlockItem
import com.netease.yunxin.kit.im.contact.ui.component.ContactMetrics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier

/**
 * Blacklist page.
 *
 * ## Function (align old project `BlackListActivity`)
 *
 * - List: Avatar + Nickname + "Dismiss" button
 * - Unblocking: **Second confirmation** (destructive operations do not take effect directly)
 * - empty state
 *
 * ## Add blacklist
 *
 * Open the friend selector in the upper right corner, confirm and add to the blacklist in batches and reload the list.
 */
@Composable
fun BlockListScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BlockListViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showPicker by remember { mutableStateOf(false) }

    if (showPicker) {
        NIMFriendPicker(
            config = NIMFriendPickerConfig(maxSelectCount = 200, title = stringResource(R.string.blocklist_add)),
            onConfirm = { accountIds ->
                viewModel.block(accountIds)
                showPicker = false
            },
            onBack = { showPicker = false },
        )
        return
    }

    BlockListContent(
        state = state,
        onBack = onBack,
        onOpenPicker = { showPicker = true },
        onUnblock = { viewModel.unblock(it) },
        onRetry = { viewModel.load() },
        modifier = modifier,
    )
}

@Composable
fun BlockListContent(
    state: BlockListState,
    onBack: () -> Unit,
    onOpenPicker: () -> Unit = {},
    onUnblock: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NIMTheme.colors
    val addLabel = stringResource(R.string.blocklist_add)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface),
    ) {
        NIMSecondaryNavBar(
            title = stringResource(R.string.blocklist_title),
            onBack = onBack,
            actions = {
                Box(
                    modifier = Modifier
                        .size(NIMTheme.spacing.touchTargetSize)
                        .clickable(onClick = onOpenPicker)
                        .semantics {
                            contentDescription = addLabel
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = NIMTheme.icons.addContact.resolve(),
                        contentDescription = null,
                        tint = colors.onSurface,
                        modifier = Modifier.size(NIMTheme.spacing.iconSize),
                    )
                }
            },
        )

        when (state) {
            BlockListState.Loading -> CenterBox {
                CircularProgressIndicator(color = colors.primary)
            }

            BlockListState.Empty -> CenterBox {
                Text(
                    text = stringResource(R.string.blocklist_empty),
                    fontSize = 15.sp,
                    color = colors.onSurfaceVariant,
                )
            }

            is BlockListState.Error -> CenterBox {
                Text(
                    text = stringResource(R.string.blocklist_load_failed),
                    fontSize = 15.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.clickable(onClick = onRetry),
                )
            }

            is BlockListState.Content -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                items(state.items, key = { it.accountId }) { item ->
                    BlockRow(
                        item = item,
                        // User 2026-12-14: "#6 No secondary confirmation is required to unblock"
                        onUnblock = { onUnblock(item.accountId) },
                    )
                }
            }
        }
    }

    // There is no longer a second confirmation to unblock someone (user 2026-12-14: "#6 No need for a second confirmation").
    //
    // Unlocking is reversible - you can block it again after unblocking, and the cost of accidentally triggering it is very small.
    // It is different from "blocking": blocking will interrupt the communication between the other party and me, so it is worth confirming.
}

/**
 * Blacklist row: avatar + name + "Remove" button.
 *
 * [ContactMetrics] for raster reuse address book (row height 64 / avatar 40 / left and right 12),
 * Ensure that "the same person looks the same on different pages."
 */
@Composable
private fun BlockRow(
    item: BlockItem,
    onUnblock: () -> Unit,
) {
    val colors = NIMTheme.colors

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ContactMetrics.ROW_HEIGHT),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = ContactMetrics.H_INSET),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ContactMetrics.AVATAR_GAP),
        ) {
            NIMAvatar(
                url = item.avatarUrl,
                name = item.displayName,
                colorKey = item.accountId,
                size = ContactMetrics.AVATAR_SIZE,
            )
            Text(
                text = item.displayName,
                fontSize = 16.sp,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            // "Release" is a small stroked button: it is the reverse of a dangerous operation (restoring the relationship).
            // Use text buttons to be lighter instead of solid red
            Text(
                text = stringResource(R.string.blocklist_unblock),
                fontSize = 14.sp,
                color = colors.primary,
                modifier = Modifier
                    .clickable(onClick = onUnblock)
                    .background(colors.surfaceVariant, RoundedCornerShape(percent = 50))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }

        // Bottom hairline (starting from the right edge of the avatar, consistent with the address book)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(start = ContactMetrics.H_INSET + ContactMetrics.AVATAR_SIZE)
                .fillMaxWidth()
                .height(0.5.dp)
                .background(colors.divider),
        )
    }
}

/**
 * Centered container: shared by loading/empty/error state.
 *
 * The three states are all "put a sentence or a circle in the center of an area",
 * Writing Box(Modifier.fillMaxSize(), contentAlignment=Center) once each is pure repetition.
 */
@Composable
internal fun CenterBox(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
        content = content,
    )
}
