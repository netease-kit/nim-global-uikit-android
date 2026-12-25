/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.chatcore.ui.component.NIMSecondaryNavBar
import com.netease.yunxin.kit.im.contact.R
import com.netease.yunxin.kit.im.contact.model.TeamItem
import com.netease.yunxin.kit.im.contact.ui.component.ContactMetrics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier

/**
 * My group page.
 *
 * ## Function (align old project `TeamListActivity`)
 *
 * - List: Group avatar + group name
 * - Click to enter the group chat
 * - empty state
 *
 * ## real-timerefresh
 *
 * See the note of [TeamListViewModel]: no group monitoring is registered this round.
 * When the P6 group setting module is implemented, TeamStore will be unified.
 */
@Composable
fun TeamListScreen(
    onBack: () -> Unit,
    onOpenTeam: (team: TeamItem) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TeamListViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    TeamListContent(
        state = state,
        onBack = onBack,
        onOpenTeam = { team -> onOpenTeam(team) },
        onRetry = { viewModel.load() },
        modifier = modifier,
    )
}

@Composable
fun TeamListContent(
    state: TeamListState,
    onBack: () -> Unit,
    onOpenTeam: (TeamItem) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NIMTheme.colors

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface),
    ) {
        NIMSecondaryNavBar(
            title = stringResource(R.string.groups_title),
            onBack = onBack,
        )

        when (state) {
            TeamListState.Loading -> CenterBox {
                CircularProgressIndicator(color = colors.primary)
            }

            TeamListState.Empty -> CenterBox {
                Text(
                    text = stringResource(R.string.groups_empty),
                    fontSize = 15.sp,
                    color = colors.onSurfaceVariant,
                )
            }

            is TeamListState.Error -> CenterBox {
                Text(
                    text = stringResource(R.string.groups_load_failed),
                    fontSize = 15.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.clickable(onClick = onRetry),
                )
            }

            is TeamListState.Content -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                items(state.teams, key = { it.teamId }) { team ->
                    TeamRow(team = team, onClick = { onOpenTeam(team) })
                }
            }
        }
    }
}

/**
 * The left and right padding of the group row.
 *
 * ## Why is it larger than the 12dp of the address book?
 *
 * The address book is a dense list of "letter grouping + index column", and the rows need to be further apart to fit more people on one screen;
 * The group list has no index column and few rows. It is more breathable to leave 20dp.
 * 20 is also the unified left and right margins (`.ci-body{padding:0 20px}`) of the content area in the design draft.
 */
private val TEAM_ROW_H_INSET = 20.dp

/**
 * Group row: group avatar + group name + number of members.
 *
 * The [ContactMetrics] of the grid reused address book is exactly the same as the friend row and blacklist row.
 *
 * The number of members is natural information that is not in the old project list (it can be distinguished when the group names are the same).
 * Only displayed if there is a value.
 */
@Composable
private fun TeamRow(team: TeamItem, onClick: () -> Unit) {
    val colors = NIMTheme.colors

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ContactMetrics.ROW_HEIGHT)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = TEAM_ROW_H_INSET),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ContactMetrics.AVATAR_GAP),
        ) {
            NIMAvatar(
                url = team.avatarUrl,
                name = team.name,
                // Use teamId to select the color of the group avatar, which does not interfere with the member accounts.
                colorKey = team.teamId,
                size = ContactMetrics.AVATAR_SIZE,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = team.name,
                    fontSize = 16.sp,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (team.memberCount > 0) {
                    Text(
                        text = pluralStringResource(R.plurals.groups_member_count, team.memberCount, team.memberCount),
                        fontSize = 13.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(start = TEAM_ROW_H_INSET + ContactMetrics.AVATAR_SIZE)
                .fillMaxWidth()
                .height(0.5.dp)
                .background(colors.divider),
        )
    }
}
