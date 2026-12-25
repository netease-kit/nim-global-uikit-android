package com.netease.yunxin.kit.im.contact.selector

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.ui.component.NIMSecondaryNavBar
import com.netease.yunxin.kit.im.contact.R
import com.netease.yunxin.kit.im.contact.model.ContactItem
import com.netease.yunxin.kit.chatcore.ui.component.NIMListEmpty
import com.netease.yunxin.kit.chatcore.ui.component.NIMListError
import com.netease.yunxin.kit.chatcore.ui.component.NIMListLoading

/**
 * Universal friend selector. Only data is taken from the real friends list, and the search is always filtered locally on the full list of loaded friends.
 * [onConfirm] Returns the friend account IDs in the order selected by the user.
 */
@Composable
fun NIMFriendPicker(
    config: NIMFriendPickerConfig,
    onConfirm: (List<String>) -> Unit,
    onBack: () -> Unit,
    onSelectedItems: (List<ContactItem>) -> Unit = {},
    onSelectionChanged: (List<ContactItem>) -> Unit = {},
    modifier: Modifier = Modifier,
    requestKey: String = "friend_picker",
    viewModel: NIMFriendPickerViewModel = viewModel(
        key = "nim_friend_picker_${config.maxSelectCount}_${config.excludedAccountIds.hashCode()}",
        factory = nimFriendPickerViewModelFactory(config),
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showSelected by remember(requestKey) { mutableStateOf(false) }

    LaunchedEffect(requestKey) {
        if (requestKey != "friend_picker") viewModel.load()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NIMTheme.colors.surface),
    ) {
        when (val current = state) {
            NIMFriendPickerState.Loading -> NIMListLoading()
            is NIMFriendPickerState.Error -> NIMListError(
                message = stringResource(R.string.member_picker_load_failed),
                onRetry = viewModel::load,
            )
            is NIMFriendPickerState.Content -> FriendPickerContent(
                config = config,
                state = current,
                onBack = onBack,
                onQueryChange = viewModel::onQueryChange,
                onToggle = viewModel::toggle,
                onOpenSelected = { showSelected = true },
                onSelectionChanged = onSelectionChanged,
                onConfirm = {
                    onSelectedItems(current.selected)
                    onConfirm(current.selected.map { it.accountId })
                },
            )
        }
    }

    val content = state as? NIMFriendPickerState.Content
    if (showSelected && content != null) {
        MemberPickerSelectedSheet(
            selected = content.selected,
            onRemove = viewModel::remove,
            onDismiss = { showSelected = false },
        )
    }
}

@Composable
private fun FriendPickerContent(
    config: NIMFriendPickerConfig,
    state: NIMFriendPickerState.Content,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
            onToggle: (ContactItem) -> Unit,
    onOpenSelected: () -> Unit,
    onSelectionChanged: (List<ContactItem>) -> Unit,
    onConfirm: () -> Unit,
) {
    LaunchedEffect(state.selected) {
        onSelectionChanged(state.selected)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        FriendPickerHeader(
            config = config,
            selectedCount = state.selected.size,
            canConfirm = state.canConfirm,
            onBack = onBack,
            onConfirm = onConfirm,
        )
        MemberPickerSearchBar(query = state.query, onQueryChange = onQueryChange)
        MemberPickerSelectedStrip(selected = state.selected, onClick = onOpenSelected)
        when {
            state.showEmpty -> NIMListEmpty(
                modifier = Modifier.weight(1f),
                message = stringResource(R.string.member_picker_empty),
                fontSize = MemberPickerMetrics.NAME_SIZE,
            )
            state.sections.isEmpty() && state.totalFriends == 0 -> NIMListEmpty(
                modifier = Modifier.weight(1f),
                message = stringResource(R.string.member_picker_no_friend),
                fontSize = MemberPickerMetrics.NAME_SIZE,
            )
            else -> LazyColumn(modifier = Modifier.weight(1f)) {
                state.sections.forEach { section ->
                    item(key = "friend_header_${section.initial}") { SectionHeader(section.initial) }
                    items(section.rows, key = { it.item.accountId }) { row ->
                        MemberPickerRowItem(
                            row = row,
                            singleSelect = false,
                            onClick = { onToggle(row.item) },
                        )
                    }
                }
            }
        }
        if (config.actionStyle == NIMFriendPickerActionStyle.BottomBar) {
            FriendPickerBottomBar(
                text = config.confirmText.ifBlank { stringResource(R.string.member_picker_done) },
                enabled = state.canConfirm,
                onClick = onConfirm,
            )
        }
    }
}

@Composable
private fun FriendPickerHeader(
    config: NIMFriendPickerConfig,
    selectedCount: Int,
    canConfirm: Boolean,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
) {
    val title = config.title.ifBlank {
        stringResource(R.string.friend_picker_default_title)
    } + " ($selectedCount)"
    val confirmText = config.confirmText.ifBlank { stringResource(R.string.member_picker_done) }
    if (config.actionStyle == NIMFriendPickerActionStyle.TopBar) {
        NIMSecondaryNavBar(
            title = title,
            onBack = onBack,
            actions = {
                Text(
                    text = confirmText,
                    color = if (canConfirm) NIMTheme.colors.primary else NIMTheme.colors.onSurfaceVariant,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(26.dp))
                        .clickable(enabled = canConfirm, onClick = onConfirm)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            },
        )
    } else {
        NIMSecondaryNavBar(title = title, onBack = onBack)
    }
}

@Composable
private fun FriendPickerBottomBar(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 40.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(9999.dp))
                .background(NIMTheme.colors.primary)
                .clickable(enabled = enabled, onClick = onClick)
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun SectionHeader(initial: Char) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(text = initial.toString(), fontSize = 12.sp, color = NIMTheme.colors.onSurface)
    }
}

private fun nimFriendPickerViewModelFactory(config: NIMFriendPickerConfig) =
    object : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
            NIMFriendPickerViewModel(config) as T
    }
