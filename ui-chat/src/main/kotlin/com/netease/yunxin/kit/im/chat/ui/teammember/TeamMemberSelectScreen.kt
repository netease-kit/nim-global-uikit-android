/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teammember

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.chatcore.ui.component.NIMListEmpty
import com.netease.yunxin.kit.chatcore.ui.component.NIMListError
import com.netease.yunxin.kit.chatcore.ui.component.NIMListLoading
import com.netease.yunxin.kit.chatcore.ui.component.NIMSecondaryNavBar
import com.netease.yunxin.kit.im.chat.R
import kotlinx.coroutines.launch

/** Disable transparency for project-wide selectors.*/
internal val TEAM_SELECT_DISABLED_ALPHA = TeamMemberSelectViewModel.DISABLED_ALPHA

@Composable
fun TeamMemberSelectScreen(
    teamId: String,
    excludedAccountIds: Set<String>,
    requestKey: String = "team_member_select_$teamId",
    onConfirm: (List<String>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: TeamMemberSelectViewModel = viewModel(
        // Page-level reuse must be isolated: when requestKey changes, replace it with a new ViewModel.
        // Does not retain last search terms, selected options, or scroll state.
        // The grouping is consistent with the address book: A-Z alphabetical index, Chinese is TinyPinyin, other characters are classified into #.
        key = "team_member_select_${teamId}_$requestKey",
        factory = teamMemberSelectViewModelFactory(teamId, excludedAccountIds),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(teamId, requestKey) { viewModel.load() }
    LaunchedEffect(excludedAccountIds) { viewModel.updateExcludedAccounts(excludedAccountIds) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NIMTheme.colors.surface),
    ) {
        NIMSecondaryNavBar(
            title = stringResource(R.string.team_member_select_title),
            onBack = onBack,
            actions = {
                val content = state as? TeamMemberSelectState.Content
                val canConfirm = content?.canConfirm == true
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(enabled = canConfirm) {
                            content?.let { onConfirm(it.selected.map { row -> row.accountId }) }
                        }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.team_member_select_done),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (canConfirm) NIMTheme.colors.primary else NIMTheme.colors.onSurfaceVariant,
                    )
                }
            },
        )

        when (val current = state) {
            TeamMemberSelectState.Loading -> NIMListLoading()
            is TeamMemberSelectState.Error -> NIMListError(
                message = stringResource(R.string.team_member_load_failed),
                onRetry = viewModel::load,
            )
            is TeamMemberSelectState.Content -> ContentBody(
                state = current,
                onQueryChange = viewModel::onQueryChange,
                onToggle = viewModel::toggle,
            )
        }
    }
}

@Composable
private fun ContentBody(
    state: TeamMemberSelectState.Content,
    onQueryChange: (String) -> Unit,
    onToggle: (TeamMemberSelectRow) -> Unit,
) {
    TeamMemberSearchBar(
        query = state.query,
        onQueryChange = onQueryChange,
        onFocus = {},
    )
    if (state.selected.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start,
        ) {
            state.selected.take(3).forEach { row ->
                NIMAvatar(
                    url = row.avatarUrl,
                    name = row.displayName,
                    colorKey = row.accountId,
                    size = 40.dp,
                )
                Spacer(Modifier.width(8.dp))
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = "›",
                fontSize = 22.sp,
                color = NIMTheme.colors.onSurfaceVariant,
            )
        }
    }
    if (state.loadingAll) {
        Text(
            text = stringResource(R.string.team_member_search_loading),
            color = NIMTheme.colors.onSurfaceVariant,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
    }
    when {
        state.totalMembers == 0 || state.showEmpty -> NIMListEmpty(
            message = stringResource(R.string.team_member_search_empty),
        )
        else -> MemberSelectList(
            state = state,
            onToggle = onToggle,
        )
    }
}

@Composable
private fun MemberSelectList(
    state: TeamMemberSelectState.Content,
    onToggle: (TeamMemberSelectRow) -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val letterToIndex = remember(state.sections) {
        val map = mutableMapOf<Char, Int>()
        var index = 0
        state.sections.forEach { section ->
            map[section.initial] = index
            index += 1 + section.rows.size
        }
        map
    }
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = TeamMemberMetrics.CONTENT_INSET),
        ) {
            state.sections.forEach { section ->
                item(key = "select_header_${section.initial}") {
                    Text(
                        text = section.initial.toString(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = NIMTheme.colors.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
                items(section.rows, key = { it.accountId }) { row ->
                    SelectRowItem(row = row, onClick = { onToggle(row) })
                }
            }
        }
        LetterIndexBar(
            available = state.sections.map { it.initial }.toSet(),
            onSelect = { letter ->
                val target = letterToIndex[letter] ?: return@LetterIndexBar
                scope.launch { listState.scrollToItem(target) }
            },
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

@Composable
private fun LetterIndexBar(
    available: Set<Char>,
    onSelect: (Char) -> Unit,
    modifier: Modifier = Modifier,
) {
    val letters = remember { ('A'..'Z').toList() + '#' }
    Column(
        modifier = modifier
            .width(16.dp)
            .padding(end = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        letters.forEach { letter ->
            Text(
                text = letter.toString(),
                fontSize = 9.sp,
                lineHeight = (9 * 1.55f).sp,
                color = NIMTheme.colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = letter in available) { onSelect(letter) },
            )
        }
    }
}

@Composable
private fun SelectRowItem(
    row: TeamMemberSelectRow,
    onClick: () -> Unit,
) {
    val colors = NIMTheme.colors
    val enabled = !row.excluded
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(TeamMemberMetrics.MEMBER_ROW_HEIGHT)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = TeamMemberMetrics.MEMBER_ROW_INSET),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SelectCheck(selected = row.selected, enabled = enabled)
        Spacer(Modifier.width(12.dp))
        NIMAvatar(
            url = row.avatarUrl,
            name = row.displayName,
            colorKey = row.accountId,
            size = TeamMemberMetrics.MEMBER_AVATAR,
            modifier = if (enabled) Modifier else Modifier.alpha(TEAM_SELECT_DISABLED_ALPHA),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                text = row.displayName,
                fontSize = 15.sp,
                color = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = TEAM_SELECT_DISABLED_ALPHA),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!enabled) {
                Text(
                    text = stringResource(R.string.team_member_select_excluded),
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SelectCheck(selected: Boolean, enabled: Boolean) {
    val colors = NIMTheme.colors
    val shape = RoundedCornerShape(50)
    // The same set of graying styles is used in the disabled state: the text, avatar, and check circle are all reduced in transparency.
    Box(
        modifier = Modifier
            .size(20.dp)
            .alpha(if (enabled) 1f else TEAM_SELECT_DISABLED_ALPHA)
            .clip(shape)
            .background(
                when {
                    !enabled -> colors.surfaceVariant
                    selected -> colors.primary
                    else -> colors.surface
                },
            )
            .border(
                width = 1.dp,
                color = if (selected || !enabled) colors.onSurfaceVariant
                else colors.onSurfaceVariant,
                shape = shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                imageVector = NIMTheme.icons.check.resolve(),
                contentDescription = null,
                tint = colors.onPrimary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

private fun teamMemberSelectViewModelFactory(
    teamId: String,
    excludedAccountIds: Set<String>,
) = object : androidx.lifecycle.ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
        TeamMemberSelectViewModel(teamId, excludedAccountIds) as T
}
