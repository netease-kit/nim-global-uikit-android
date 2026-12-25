/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teamsetting

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.team.NIMTeamMemberCache
import com.netease.yunxin.kit.chatcore.ui.component.NIMConfirmDialog
import com.netease.yunxin.kit.chatcore.ui.component.NIMListEmpty
import com.netease.yunxin.kit.chatcore.ui.component.NIMListError
import com.netease.yunxin.kit.chatcore.ui.component.NIMListLoading
import com.netease.yunxin.kit.chatcore.ui.component.NIMSecondaryNavBar
import com.netease.yunxin.kit.im.chat.R
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import com.netease.yunxin.kit.im.chat.ui.common.SheetButton
import com.netease.yunxin.kit.im.chat.ui.teammember.TeamMemberMetrics
import com.netease.yunxin.kit.im.chat.ui.teammember.TeamMemberRow
import com.netease.yunxin.kit.im.chat.ui.teammember.TeamMemberRowItem

/**
 * Group administrator list page (Group Settings → Permission → Administrator).
 *
 * The member rows, role labels and removal actions of the list maintain the existing design; only permission control is added at the top of the list
 * Fixed add item and removed the add button in the upper right corner of the title bar.
 */
@Composable
fun TeamManagerListScreen(
    teamId: String,
    onBack: () -> Unit,
    onOpenMember: (String) -> Unit = {},
    onAddManagers: (teamId: String, excludedAccountIds: Set<String>, onSelected: (List<String>) -> Unit) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    val viewModel: TeamManagerListViewModel = viewModel(
        key = "team_manager_list_$teamId",
        factory = teamManagerListViewModelFactory(teamId),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(teamId) {
        NIMTeamMemberCache.teamLifecycle
            .filter { it?.teamId == teamId }
            .filterNotNull()
            .collect { onBack() }
    }
    var removalTarget by remember { mutableStateOf<TeamManagerRow?>(null) }
    var addRequestToken by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            if (effect is TeamSettingEffect.Message) {
                val base = context.getString(effect.resId)
                Toast.makeText(
                    context,
                    if (effect.withCode) "$base(${effect.code})" else base,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NIMTheme.colors.surface),
    ) {
        NIMSecondaryNavBar(
            title = stringResource(R.string.team_setting_administrator),
            onBack = onBack,
        )
        when (val current = state) {
            TeamManagerListState.Loading -> NIMListLoading()
            is TeamManagerListState.Error -> NIMListError(
                message = stringResource(R.string.team_member_load_failed),
                onRetry = viewModel::load,
            )
            is TeamManagerListState.Content -> ManagerListBody(
                state = current,
                onOpenMember = onOpenMember,
                onRequestRemove = { removalTarget = it },
                onAddManagers = {
                    val excluded = current.rows.map { it.accountId }.toSet()
                    addRequestToken++
                    onAddManagers(teamId, excluded) { selected ->
                        viewModel.addSelectedMembers(selected)
                    }
                },
            )
        }
    }

    val picker = (state as? TeamManagerListState.Content)?.picker
    if (picker != null) {
        TeamManagerPickerSheet(
            picker = picker,
            onToggle = viewModel::toggleCandidate,
            onConfirm = viewModel::confirmAdd,
            onRetry = {
                viewModel.closePicker()
                viewModel.openPicker()
            },
            onDismiss = viewModel::closePicker,
        )
    }

    removalTarget?.let { row ->
        NIMConfirmDialog(
            title = stringResource(R.string.team_setting_remove_manager),
            message = stringResource(R.string.team_setting_remove_manager_confirm, row.displayName),
            confirmText = stringResource(R.string.team_setting_remove_action),
            cancelText = stringResource(R.string.team_setting_cancel),
            destructive = true,
            onConfirm = {
                removalTarget = null
                viewModel.removeManager(row.accountId)
            },
            onDismiss = { removalTarget = null },
        )
    }
}

@Composable
private fun ManagerListBody(
    state: TeamManagerListState.Content,
    onOpenMember: (String) -> Unit,
    onRequestRemove: (TeamManagerRow) -> Unit,
    onAddManagers: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (state.canManage) {
            ManagerAddItem(onClick = onAddManagers)
        }
        when {
            state.rows.isEmpty() -> NIMListEmpty(message = stringResource(R.string.team_member_search_empty))
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = TeamMemberMetrics.CONTENT_INSET),
            ) {
                items(state.rows, key = { it.accountId }, contentType = { "manager" }) { row ->
                    if (state.canManage && !row.isOwner) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.weight(1f)) {
                                TeamMemberRowItem(
                                    row = row.toMemberRow(),
                                    onClick = { onOpenMember(row.accountId) },
                                    showRoleTag = row.isOwner,
                                )
                            }
                            Text(
                                text = stringResource(R.string.team_setting_remove_action),
                                fontSize = 13.sp,
                                color = NIMTheme.colors.onSurfaceVariant,
                                modifier = Modifier
                                    .clickable { onRequestRemove(row) }
                                    .padding(horizontal = 8.dp, vertical = 16.dp),
                            )
                        }
                    } else {
                        TeamMemberRowItem(
                            row = row.toMemberRow(),
                            onClick = { onOpenMember(row.accountId) },
                            showRoleTag = row.isOwner,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManagerAddItem(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color(0xFFF0F2F5)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_team_manager_add),
                contentDescription = stringResource(R.string.team_setting_add_manager),
                tint = Color.Unspecified,
                modifier = Modifier.size(40.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.team_setting_add_manager),
            fontSize = 15.sp,
            color = NIMTheme.colors.onSurface,
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .padding(horizontal = 12.dp)
            .background(NIMTheme.colors.surfaceVariant),
    )
}

private fun TeamManagerRow.toMemberRow(): TeamMemberRow = TeamMemberRow(
    accountId = accountId,
    displayName = displayName,
    avatarUrl = avatarUrl,
    role = role,
    joinTime = 0L,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TeamManagerPickerSheet(
    picker: TeamManagerPicker,
    onToggle: (String) -> Unit,
    onConfirm: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = NIMTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        scrimColor = NIMTheme.DialogScrim,
        containerColor = colors.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
        ) {
            Text(
                text = stringResource(R.string.team_setting_add_manager),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
            Spacer(Modifier.height(12.dp))
            when {
                picker.loading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = colors.primary)
                }
                picker.failed -> NIMListError(
                    message = stringResource(R.string.team_member_load_failed),
                    onRetry = onRetry,
                )
                picker.candidates.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.team_member_search_empty),
                        color = colors.onSurfaceVariant,
                    )
                }
                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                ) {
                    items(picker.candidates, key = { it.accountId }) { candidate ->
                        TeamMemberRowItem(
                            row = candidate.toMemberRow(),
                            onClick = { onToggle(candidate.accountId) },
                            selection = candidate.accountId in picker.selected,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            SheetButton(
                text = stringResource(R.string.team_setting_confirm),
                filled = true,
                enabled = picker.canSubmit,
                modifier = Modifier.fillMaxWidth(),
                onClick = onConfirm,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}
