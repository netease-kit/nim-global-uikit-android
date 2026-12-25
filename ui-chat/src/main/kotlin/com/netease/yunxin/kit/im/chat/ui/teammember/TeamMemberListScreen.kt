/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teammember

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.chatcore.team.NIMTeamMemberCache
import com.netease.yunxin.kit.chatcore.ui.component.NIMSecondaryNavBar
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.teammember.TeamInviteInfo
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.netease.yunxin.kit.chatcore.ui.component.NIMListEmpty
import com.netease.yunxin.kit.chatcore.ui.component.NIMListError
import com.netease.yunxin.kit.chatcore.ui.component.NIMListLoading

/**
 * Group member list page.
 *
 * ## Source of demand
 *
 * - Design draft: Ardot `214:5611` (402×874, title "Members")
 * - User decision 2026-12-09:
 *   1. **Remove index**, sort according to old project rules (role → joining time), **tile without grouping**;
 *   2. Cache **single group**, enter creation, exit cleanup (shared with group chat page);
 *   3. **Bring out the character identity**, the UI is the same as the old project normal skin;
 *   4. **Lazy loading**, but **full loading** when clicking the search box (Option B: does not block input).
 *
 * ## Structure
 *
 * ```
 * Header 60 (return / title / add member)
 * Search box 40
 * ─ (When searching) Full load prompt bar
 * Member row 64 (role label) / 72 (with search subtitle)
 * ```
 */
@Composable
fun TeamMemberListScreen(
    teamId: String,
    onBack: () -> Unit,
    onAddMember: (TeamInviteInfo, () -> Unit) -> Unit = { _, _ -> },
    onOpenMember: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val operationFailedText = stringResource(R.string.team_setting_operation_failed)
    val viewModel: TeamMemberListViewModel = viewModel(
        key = "team_member_list_$teamId",
        factory = teamMemberListViewModelFactory(teamId),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    LaunchedEffect(teamId) {
        NIMTeamMemberCache.teamLifecycle
            .filter { it?.teamId == teamId }
            .filterNotNull()
            .collect { onBack() }
    }
    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is TeamMemberEffect.OperationFailed ->
                    Toast.makeText(context, operationFailedText, Toast.LENGTH_SHORT).show()
            }
        }
    }
    var memberToRemove by remember { mutableStateOf<TeamMemberRow?>(null) }
    var removing by remember { mutableStateOf(false) }

    // Lazy loading: Pulling the next page when scrolling near the bottom.
    // Use snapshotFlow instead of items to avoid checking every time it is reorganized.
    LaunchedEffect(listState, teamId) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible to info.totalItemsCount
        }
            .distinctUntilChanged()
            .filter { (last, total) -> total > 0 && last >= total - LOAD_MORE_THRESHOLD }
            .collect { viewModel.loadNextPageIfNeeded() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NIMTheme.colors.surface),
    ) {
        NIMSecondaryNavBar(
            title = stringResource(R.string.team_setting_members),
            onBack = onBack,
            actions = {
                // Use addContact in the upper right corner (the same icon as the upper right corner of the address book) - User 2026-12-09 Decision
                val inviteInfo = (state as? TeamMemberListState.Content)?.inviteInfo
                AddMemberAction(
                    onClick = {
                        inviteInfo?.takeIf { it.canInvite }?.let { info ->
                            // Member changes are refreshed driven by shared cache events and cannot be refreshed repeatedly in callbacks and events.
                            onAddMember(info) { }
                        }
                    },
                    enabled = inviteInfo?.canInvite == true,
                )
            },
        )

        when (val current = state) {
            TeamMemberListState.Loading -> NIMListLoading()

            is TeamMemberListState.Error -> NIMListError(
                message = stringResource(R.string.team_member_load_failed),
                onRetry = viewModel::refresh,
            )

            is TeamMemberListState.Content -> ContentBody(
                state = current,
                listState = listState,
                onQueryChange = viewModel::onQueryChange,
                onSearchFocus = viewModel::onSearchFocused,
                onOpenMember = onOpenMember,
                onLongClickMember = { memberToRemove = it },
            )
        }
    }

    memberToRemove?.let { member ->
        TeamMemberRemoveDialog(
            member = member,
            removing = removing,
            onDismiss = { if (!removing) memberToRemove = null },
            onRemove = {
                removing = true
                viewModel.removeMember(member.accountId) { result ->
                    removing = false
                    if (result.isSuccess) {
                        memberToRemove = null
                    }
                }
            },
        )
    }
}

@Composable
private fun TeamMemberRemoveDialog(
    member: TeamMemberRow,
    removing: Boolean,
    onDismiss: () -> Unit,
    onRemove: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnClickOutside = !removing,
            dismissOnBackPress = !removing,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NIMTheme.DialogScrim)
                .clickable(
                    enabled = !removing,
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(Color.White)
                    .padding(top = 20.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.team_member_remove_title, member.displayName),
                        fontSize = 17.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF111111),
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    RemoveDialogButton(
                        text = stringResource(R.string.team_member_remove_action),
                        color = Color(0xFFF24857),
                        enabled = !removing,
                        onClick = onRemove,
                    )
                    RemoveDialogButton(
                        text = stringResource(R.string.team_member_cancel_action),
                        color = Color(0xFF111111),
                        enabled = !removing,
                        onClick = onDismiss,
                    )
                }
            }
        }
    }
}

@Composable
private fun RemoveDialogButton(
    text: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(9999.dp))
            .background(Color(0xFFF0F2F5))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = color)
    }
}

@Composable
private fun ContentBody(
    state: TeamMemberListState.Content,
    listState: LazyListState,
    onQueryChange: (String) -> Unit,
    onSearchFocus: () -> Unit,
    onOpenMember: (String) -> Unit,
    onLongClickMember: (TeamMemberRow) -> Unit,
) {
    val colors = NIMTheme.colors

    Column(modifier = Modifier.fillMaxSize()) {
        TeamMemberSearchBar(
            query = state.query,
            onQueryChange = onQueryChange,
            onFocus = onSearchFocus,
        )

        // Option B: Display detailed prompts during full loading, **does not block input**
        if (state.loadingAll && state.query.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = TeamMemberMetrics.CONTENT_INSET + 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.5.dp,
                    color = colors.primary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.team_member_search_loading),
                    fontSize = TeamMemberMetrics.MEMBER_SUB_SIZE,
                    color = colors.onSurfaceVariant,
                )
            }
        }

        if (state.showEmpty) {
            NIMListEmpty(message = stringResource(R.string.team_member_search_empty))
            return@Column
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = TeamMemberMetrics.CONTENT_INSET),
        ) {
            items(
                items = state.rows,
                key = { it.accountId },
                contentType = { "member" },
            ) { row ->
                TeamMemberRowItem(
                    row = row,
                    onClick = { onOpenMember(row.accountId) },
                    onLongClick = { onLongClickMember(row) },
                )
            }

            if (state.loadingNextPage) {
                item(key = "footer_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = colors.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AddMemberAction(
    onClick: () -> Unit,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    val colors = NIMTheme.colors
    Box(
        modifier = Modifier
            .size(TeamMemberMetrics.NAV_ACTION_SIZE)
            .background(colors.surface, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = NIMTheme.icons.addContact.resolve(),
            contentDescription = contentDescription,
            tint = if (enabled) colors.onSurface else colors.onSurfaceVariant,
            modifier = Modifier.size(TeamMemberMetrics.NAV_ICON_SIZE),
        )
    }
}

/** Trigger loading of the next page when there are several items left from the bottom.*/
private const val LOAD_MORE_THRESHOLD = 5

@Composable
private fun teamMemberListViewModelFactory(teamId: String): ViewModelProvider.Factory =
    remember(teamId) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                TeamMemberListViewModel(teamId) as T
        }
    }
