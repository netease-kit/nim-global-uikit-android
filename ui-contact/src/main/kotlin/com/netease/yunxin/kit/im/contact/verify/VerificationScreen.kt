package com.netease.yunxin.kit.im.contact.verify

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.chatcore.ui.component.NIMConfirmDialog
import com.netease.yunxin.kit.chatcore.ui.component.NIMSecondaryNavBar
import com.netease.yunxin.kit.im.contact.R
import com.netease.yunxin.kit.im.contact.ui.component.ContactEmptyState
import com.netease.yunxin.kit.im.contact.ui.component.ContactMetrics
import com.netease.nimlib.sdk.v2.friend.enums.V2NIMFriendAddApplicationStatus
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamJoinActionStatus
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamJoinActionType

@Composable
fun VerificationMessagesScreen(
    onBack: () -> Unit,
    onVerificationChanged: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val appContext = LocalContext.current.applicationContext
    ContactVerificationReadStore.initialize(appContext)
    val viewModel: VerificationViewModel = viewModel(factory = VerificationViewModel.factory())
    var tab by remember { mutableStateOf(VerificationTab.FRIEND) }
    var clearTarget by remember { mutableStateOf<VerificationTab?>(null) }
    val friend by viewModel.friend.collectAsStateWithLifecycle()
    val team by viewModel.team.collectAsStateWithLifecycle()

    LaunchedEffect(tab) {
        if (tab == VerificationTab.FRIEND) {
            viewModel.markFriendRead(onVerificationChanged)
        } else {
            viewModel.markTeamRead(onVerificationChanged)
        }
    }

    Column(modifier.fillMaxSize().background(NIMTheme.colors.surface)) {
        NIMSecondaryNavBar(
            title = stringResource(R.string.verification_title),
            onBack = onBack,
            actions = {
                Text(
                    text = stringResource(R.string.verification_clear),
                    color = NIMTheme.colors.primary,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .clickable { clearTarget = tab }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
            },
        )
        VerificationTabs(
            tab = tab,
            friendUnread = friend.items.sumOf { it.unreadCount },
            teamUnread = team.items.sumOf { it.unreadCount },
            onTab = { tab = it },
        )
        if (tab == VerificationTab.FRIEND) {
            VerificationList(
                state = friend,
                onLoadMore = { viewModel.loadFriends(reset = false) },
                onAccept = { item -> viewModel.accept(item, onVerificationChanged) },
                onReject = { item -> viewModel.reject(item, onVerificationChanged) },
                onClear = { clearTarget = tab },
            )
        } else {
            VerificationList(
                state = team,
                onLoadMore = { viewModel.loadTeams(reset = false) },
                onAccept = { item -> viewModel.accept(item, onVerificationChanged) },
                onReject = { item -> viewModel.reject(item, onVerificationChanged) },
                onClear = { clearTarget = tab },
            )
        }
    }

    clearTarget?.let { target ->
        val messageRes = when (target) {
            VerificationTab.FRIEND -> R.string.verification_clear_friend_message
            VerificationTab.TEAM -> R.string.verification_clear_team_message
        }
        NIMConfirmDialog(
            title = stringResource(R.string.verification_clear_title),
            message = stringResource(messageRes),
            confirmText = stringResource(R.string.verification_clear),
            cancelText = stringResource(R.string.common_cancel),
            destructive = true,
            onConfirm = {
                clearTarget = null
                if (target == VerificationTab.FRIEND) {
                    viewModel.clearFriends(onVerificationChanged)
                } else {
                    viewModel.clearTeams(onVerificationChanged)
                }
            },
            onDismiss = { clearTarget = null },
        )
    }
}

private enum class VerificationTab { FRIEND, TEAM }

@Composable
private fun VerificationTabs(
    tab: VerificationTab,
    friendUnread: Int,
    teamUnread: Int,
    onTab: (VerificationTab) -> Unit,
) {
    val titleColor = NIMTheme.colors.onSurface
    val subtitleColor = NIMTheme.colors.onSurfaceVariant
    val unreadColor = NIMTheme.colors.error
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        Row(modifier = Modifier.fillMaxWidth().height(44.dp)) {
            listOf(
                VerificationTab.FRIEND to stringResource(R.string.verification_friend_tab),
                VerificationTab.TEAM to stringResource(R.string.verification_team_tab),
            ).forEach { (value, label) ->
                val selected = value == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onTab(value) }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        fontSize = 14.sp,
                        color = if (selected) titleColor else subtitleColor,
                    )
                    val hasUnread = when (value) {
                        VerificationTab.FRIEND -> friendUnread > 0
                        VerificationTab.TEAM -> teamUnread > 0
                    }
                    if (hasUnread) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(8.dp)
                                .background(unreadColor, CircleShape),
                        )
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth().height(1.dp)) {
            listOf(VerificationTab.FRIEND, VerificationTab.TEAM).forEach { value ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (value == tab) {
                                Modifier.fillMaxHeight()
                            } else {
                                Modifier.align(Alignment.Bottom).fillMaxWidth().height(0.5.dp)
                            },
                        )
                        .background(
                            if (value == tab) {
                                titleColor
                            } else {
                                NIMTheme.colors.divider.copy(alpha = 0.45f)
                            },
                        ),
                )
            }
        }
    }
}

@Composable
private fun VerificationList(
    state: VerificationUiState,
    onLoadMore: () -> Unit,
    onAccept: (VerificationItem) -> Unit,
    onReject: (VerificationItem) -> Unit,
    onClear: () -> Unit,
) {
    when {
        state.loading && state.items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = NIMTheme.colors.primary) }
        state.error != null && state.items.isEmpty() -> ContactEmptyState(Modifier.fillMaxSize())
        state.items.isEmpty() -> ContactEmptyState(Modifier.fillMaxSize())
        else -> {
            val listState = rememberLazyListState()
            LaunchedEffect(listState, state.hasMore, state.loadingMore, state.items.size) {
                snapshotFlow {
                    val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                    lastVisible >= listState.layoutInfo.totalItemsCount - 2
                }.distinctUntilChanged().collect { nearEnd ->
                    if (nearEnd && state.hasMore && !state.loadingMore) onLoadMore()
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                // Key: `id` takes serverId.orEmpty(), the serverId of some SDK application/group joining events may be empty;
                // Multiple empty items at the same time will trigger the crash of LazyColumn "Key "" was already used" (2026-12-23).
                itemsIndexed(
                    state.items,
                    key = { index, item -> item.id.ifBlank { "verify_$index" } },
                ) { _, item ->
                    VerificationRow(item, item.id in state.submittingIds, onAccept, onReject)
                }
                if (state.hasMore) {
                    item {
                        Text(
                            stringResource(R.string.verification_load_more),
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            color = NIMTheme.colors.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VerificationRow(
    item: VerificationItem,
    submitting: Boolean,
    onAccept: (VerificationItem) -> Unit,
    onReject: (VerificationItem) -> Unit,
) {
    val displayName: String
    val avatar: String
    val avatarKey: String
    val subtitle: String
    when (item) {
        is FriendVerificationItem -> {
            displayName = item.displayName
            avatar = item.avatarUrl
            avatarKey = item.application.applicantAccountId.orEmpty().ifBlank { item.application.recipientAccountId.orEmpty() }
            subtitle = when (item.status) {
                V2NIMFriendAddApplicationStatus.V2NIM_FRIEND_ADD_APPLICATION_STATUS_INIT -> stringResource(R.string.verification_friend_request)
                V2NIMFriendAddApplicationStatus.V2NIM_FRIEND_ADD_APPLICATION_STATUS_AGREED -> stringResource(R.string.verification_friend_agreed_description)
                V2NIMFriendAddApplicationStatus.V2NIM_FRIEND_ADD_APPLICATION_STATUS_REJECTED -> stringResource(R.string.verification_friend_rejected_description)
                V2NIMFriendAddApplicationStatus.V2NIM_FRIEND_ADD_APPLICATION_STATUS_DIRECT_ADD -> stringResource(R.string.verification_friend_direct_added_description)
                else -> stringResource(R.string.verification_friend_expired_description)
            }
        }
        is TeamVerificationItem -> {
            displayName = item.operatorName
            avatar = item.operatorAvatarUrl
            avatarKey = item.action.operatorAccountId.orEmpty().ifBlank { item.action.teamId.orEmpty() }
            subtitle = when (item.actionType) {
                V2NIMTeamJoinActionType.V2NIM_TEAM_JOIN_ACTION_TYPE_APPLICATION -> stringResource(R.string.verification_team_application, item.teamName)
                V2NIMTeamJoinActionType.V2NIM_TEAM_JOIN_ACTION_TYPE_REJECT_APPLICATION -> stringResource(R.string.verification_team_rejected_application, item.teamName)
                V2NIMTeamJoinActionType.V2NIM_TEAM_JOIN_ACTION_TYPE_INVITATION -> stringResource(R.string.verification_team_invitation, item.teamName)
                V2NIMTeamJoinActionType.V2NIM_TEAM_JOIN_ACTION_TYPE_REJECT_INVITATION -> stringResource(R.string.verification_team_rejected_invitation, item.teamName)
                V2NIMTeamJoinActionType.V2NIM_TEAM_JOIN_ACTION_TYPE_ACCEPT_APPLICATION -> stringResource(R.string.verification_team_accepted_application, item.teamName)
                V2NIMTeamJoinActionType.V2NIM_TEAM_JOIN_ACTION_TYPE_ACCEPT_INVITATION -> stringResource(R.string.verification_team_accepted_invitation, item.teamName)
                else -> stringResource(R.string.verification_team_request, item.teamName)
            }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (item.unreadCount > 0) NIMTheme.colors.surfaceVariant else NIMTheme.colors.surface)
            .padding(horizontal = ContactMetrics.H_INSET, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NIMAvatar(
            url = avatar,
            name = displayName,
            colorKey = avatarKey,
            size = ContactMetrics.AVATAR_SIZE,
        )
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(displayName, fontSize = 16.sp, color = NIMTheme.colors.onSurface)
            Text(subtitle, fontSize = 13.sp, color = NIMTheme.colors.onSurfaceVariant)
        }
        if (item.canOperate) {
            Button(
                enabled = !submitting,
                onClick = { onAccept(item) },
                shape = RoundedCornerShape(percent = 50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NIMTheme.colors.primary,
                    contentColor = NIMTheme.colors.onPrimary,
                    disabledContainerColor = NIMTheme.colors.primary.copy(alpha = 0.38f),
                    disabledContentColor = NIMTheme.colors.onPrimary.copy(alpha = 0.6f),
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier.height(32.dp),
            ) {
                Text(stringResource(R.string.verification_confirm))
            }
        } else {
            VerificationStatusTag(item)
        }
    }
}

@Composable
private fun VerificationStatusTag(item: VerificationItem) {
    val status = when (item) {
        is FriendVerificationItem -> when (item.status) {
            V2NIMFriendAddApplicationStatus.V2NIM_FRIEND_ADD_APPLICATION_STATUS_AGREED -> R.string.verification_agreed
            V2NIMFriendAddApplicationStatus.V2NIM_FRIEND_ADD_APPLICATION_STATUS_REJECTED -> R.string.verification_rejected
            V2NIMFriendAddApplicationStatus.V2NIM_FRIEND_ADD_APPLICATION_STATUS_EXPIRED -> R.string.verification_expired
            else -> null
        }
        is TeamVerificationItem -> when (item.status) {
            V2NIMTeamJoinActionStatus.V2NIM_TEAM_JOIN_ACTION_STATUS_AGREED -> R.string.verification_agreed
            V2NIMTeamJoinActionStatus.V2NIM_TEAM_JOIN_ACTION_STATUS_REJECTED -> R.string.verification_rejected
            V2NIMTeamJoinActionStatus.V2NIM_TEAM_JOIN_ACTION_STATUS_EXPIRED -> R.string.verification_expired
            else -> null
        }
    } ?: return
    Text(
        text = stringResource(status),
        fontSize = 12.sp,
        color = NIMTheme.colors.onSurfaceVariant,
        modifier = Modifier
            .padding(start = 8.dp)
            .background(NIMTheme.colors.surfaceVariant, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}
