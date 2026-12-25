/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.search

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.chatcore.ui.component.NIMListEmpty
import com.netease.yunxin.kit.chatcore.ui.component.NIMListLoading
import com.netease.yunxin.kit.chatcore.ui.component.NIMSecondaryNavBar
import com.netease.yunxin.kit.im.contact.R

/**
 * Group business card page.
 *
 * ## Design source
 *
 * "Designed based on the group settings page, only keep the group information at the top, and add a button below to apply to join."
 * (user 2026-12-09). So the top spec of the reuse group settings home page:
 * Group avatar 80, group name 22sp Semibold, introduction 28dp spacing.
 *
 * ## button (user decision 2026-12-09)
 *
 * - Not yet joined: **Apply to join**
 * - Already in the group: **Enter the group chat**
 * - Applied: Apply to join (disabled) + prompt "Application has been sent"
 *
 * @param teamId group id
 * @param onBack return
 * @param onEnterGroup Enter the group chat (already click "Enter group chat" in the group/join the group directly after applying)
 */
@Composable
fun GroupCardScreen(
    teamId: String,
    onBack: () -> Unit,
    onEnterGroup: (teamId: String, name: String, avatarUrl: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GroupCardViewModel = viewModel(
        key = "group_card_$teamId",
        factory = groupCardViewModelFactory(teamId),
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // The application is successful and does not require the consent of the other party (join the group directly): automatically enter the group chat page.
    // If the other party's consent is required (needApproval=true), it will stay on the current page and prompt that the application has been sent.
    // navigated prevents automatic jumping again after returning to this page from the group chat (forming a loop that cannot be returned).
    var navigated by rememberSaveable { mutableStateOf(false) }
    val content = state as? GroupCardState.Content
    if (content != null && content.applied && content.joined &&
        !content.needApproval && !navigated
    ) {
        LaunchedEffect(content.teamId) {
            navigated = true
            onEnterGroup(content.teamId, content.name, content.avatarUrl)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NIMTheme.colors.surface),
    ) {
        NIMSecondaryNavBar(
            title = stringResource(R.string.group_card_title),
            onBack = onBack,
        )

        when (val current = state) {
            GroupCardState.Loading -> NIMListLoading()

            is GroupCardState.Failed -> NIMListEmpty(
                message = stringResource(R.string.id_search_failed),
            )

            is GroupCardState.Content -> GroupCardBody(
                state = current,
                onApply = viewModel::applyJoin,
                onEnter = { onEnterGroup(current.teamId, current.name, current.avatarUrl) },
            )
        }
    }
}

@Composable
private fun GroupCardBody(
    state: GroupCardState.Content,
    onApply: () -> Unit,
    onEnter: () -> Unit,
) {
    val colors = NIMTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        // Hero area: padding 20 (consistent with UI draft ⑤ group business card)
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(24.dp))

            // Group avatar 80 (consistent with the group settings home page)
            Row(verticalAlignment = Alignment.CenterVertically) {
                NIMAvatar(
                    url = state.avatarUrl,
                    name = state.name,
                    colorKey = state.teamId,
                    size = 80.dp,
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = state.name,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Group Introduction (User 2026-12-09 Decision: Retain)
            if (state.intro.isNotBlank()) {
                Spacer(Modifier.height(28.dp))
                Text(
                    text = state.intro,
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    color = colors.onSurface,
                )
            }
            Spacer(Modifier.height(20.dp))
        }

        // UI Draft ⑤ Group business card: 8dp gray separator + 16/20 padding “Group ID/Group Members” line
        GroupCardDivider()
        InfoRow(label = stringResource(R.string.group_card_id), value = state.teamId.ifBlank { "-" })
        GroupCardDivider()
        InfoRow(
            label = stringResource(R.string.group_card_member_count),
            value = state.memberCount.toString(),
        )
        GroupCardDivider()

        // Main button area at the bottom: padding top 24, left and right 20
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(24.dp))

            CardPrimaryButton(
                text = buttonText(state),
                enabled = !state.applying && !state.applied,
                onClick = if (state.joined) onEnter else onApply,
            )

            // The application has been submitted: Give an explanation to prevent users from thinking that the button is broken.
            if (state.applied) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.group_card_apply_sent),
                    fontSize = 13.sp,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun buttonText(state: GroupCardState.Content): String = when {
    state.joined -> stringResource(R.string.group_card_enter)
    state.applied -> stringResource(R.string.group_card_apply_sent)
    else -> stringResource(R.string.group_card_apply_join)
}

/**
 * Group separation zone for group information page (UI draft ⑤ Group business card: height 8, background #F7F8FA).
 *
 * Use the theme page background color (`sectionCardPageBackground`) to approximate, and the three sets of skins will automatically adapt.
 */
@Composable
private fun GroupCardDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .background(NIMTheme.colors.sectionCardPageBackground),
    )
}

/** label + value. UI draft ⑤: padding 16/20, 15sp, space-between. */
@Composable
private fun InfoRow(label: String, value: String) {
    val colors = NIMTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, fontSize = 15.sp, color = colors.onSurfaceVariant)
        Text(text = value, fontSize = 15.sp, color = colors.onSurface)
    }
}

/**
 * Main action button (capsule).
 *
 * Size 48 height, rounded corner 24: The same size as the main button on the friend profile page to avoid different button heights on each page.
 */
@Composable
internal fun CardPrimaryButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = NIMTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (enabled) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.35f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.surface,
        )
    }
}

@Composable
private fun groupCardViewModelFactory(teamId: String): ViewModelProvider.Factory =
    remember(teamId) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                GroupCardViewModel(teamId) as T
        }
    }
