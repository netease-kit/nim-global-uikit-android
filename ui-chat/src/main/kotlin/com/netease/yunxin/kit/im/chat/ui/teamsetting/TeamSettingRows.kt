/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teamsetting

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.chatcore.ui.component.NIMConfirmDialog

/**
 * Setting block: Mark/History.
 *
 * Pin Chat and Notifications have been removed from the group settings page as requested by user 2026-12-22,
 * The corresponding status and data requests are no longer retained.
 */
@Composable
internal fun SettingSection(
    onOpenHistory: () -> Unit,
    onOpenMark: () -> Unit,
) {
    val inset = Modifier.padding(horizontal = TeamSettingMetrics.CARD_CONTENT_INSET)

    SectionTitle(stringResource(R.string.team_setting_section_setting), inset)
    TeamSettingDivider()
    ArrowRow(stringResource(R.string.team_setting_mark), onClick = onOpenMark)
    TeamSettingDivider()
    ArrowRow(stringResource(R.string.team_setting_history), onClick = onOpenHistory)
}

/** My Setting block: My nickname in the group + group ban (only advanced group owners).*/
@Composable
internal fun MySettingSection(
    state: TeamSettingState.Content,
    onOpenNickname: () -> Unit,
    onToggleChatBanned: () -> Unit,
) {
    val inset = Modifier.padding(horizontal = TeamSettingMetrics.CARD_CONTENT_INSET)
    SectionTitle(stringResource(R.string.team_setting_section_my_setting), inset)
    TeamSettingDivider()
    ValueRow(
        label = stringResource(R.string.team_setting_my_nickname),
        value = state.myNickname,
        onClick = onOpenNickname,
    )
    // Group ban is only visible to advanced groups + group owners (old project initForOwner; initForManager / initForAllUser hidden)
    if (canToggleGroupMute(state.team.isDiscussionGroup, state.selfRole)) {
        TeamSettingDivider()
        SwitchRow(
            label = stringResource(R.string.team_setting_group_mute),
            checked = state.team.chatBanned,
            onToggle = onToggleChatBanned,
        )
    }
}

/**
 * Permission block: Administrator / Invite others / Join needs approval /
 * Edit group info / Require invitee's consent?.
 *
 * These three group-level settings for old projects are on the "Group Management" page, and the entrance is only visible to the group owner/administrator.
 * (`BaseTeamSettingActivity:635/666`, ordinary members GONE); ordinary members are hidden together with the block title.
 * The Administrator line is only for group owners (old project `BaseTeamManagerActivity:221-223`)
 * `viewEditManager` is visible only to owner).
 */
@Composable
internal fun PermissionSection(
    state: TeamSettingState.Content,
    onOpenAdministrator: () -> Unit,
    onSetInviteAll: (Boolean) -> Unit,
    onSetJoinNeedsApproval: (Boolean) -> Unit,
    onSetUpdateInfoAll: (Boolean) -> Unit,
    onSetInviteeConsent: (Boolean) -> Unit,
) {
    val inset = Modifier.padding(horizontal = TeamSettingMetrics.CARD_CONTENT_INSET)
    var choosing by remember { mutableStateOf<PermissionChoiceField?>(null) }

    SectionTitle(stringResource(R.string.team_setting_section_permission), inset)
    TeamSettingDivider()
    if (canOpenAdministratorList(state.selfRole)) {
        ArrowRow(
            label = stringResource(R.string.team_setting_administrator),
            onClick = onOpenAdministrator,
        )
        TeamSettingDivider()
    }
    ChoiceRow(
        label = stringResource(R.string.team_setting_invite_permission),
        value = if (state.team.inviteAll) {
            stringResource(R.string.team_setting_everyone)
        } else {
            stringResource(R.string.team_setting_owner_admin)
        },
        onClick = { choosing = PermissionChoiceField.INVITE },
    )
    SwitchRow(
        label = stringResource(R.string.team_setting_join_needs_approval),
        checked = state.team.joinNeedsApproval,
        onToggle = { onSetJoinNeedsApproval(!state.team.joinNeedsApproval) },
    )
    TeamSettingDivider()
    ChoiceRow(
        label = stringResource(R.string.team_setting_edit_info_permission),
        value = if (state.team.updateInfoAll) {
            stringResource(R.string.team_setting_everyone)
        } else {
            stringResource(R.string.team_setting_owner_admin)
        },
        onClick = { choosing = PermissionChoiceField.EDIT_INFO },
    )
    TeamSettingDivider()
    SwitchRow(
        label = stringResource(R.string.team_setting_invitee_consent),
        checked = state.team.inviteeConsent,
        onToggle = { onSetInviteeConsent(!state.team.inviteeConsent) },
    )

    val field = choosing ?: return
    val isInvite = field == PermissionChoiceField.INVITE
    val currentAll = when {
        isInvite -> state.team.inviteAll
        else -> state.team.updateInfoAll
    }
    TeamSettingChoiceSheet(
        title = stringResource(
            when {
                isInvite -> R.string.team_setting_invite_permission
                else -> R.string.team_setting_edit_info_permission
            },
        ),
        options = listOf(
            TeamSettingChoiceOption(
                label = stringResource(R.string.team_setting_owner_admin),
                selected = !currentAll,
                isAllMembers = false,
            ),
            TeamSettingChoiceOption(
                label = stringResource(R.string.team_setting_everyone),
                selected = currentAll,
                isAllMembers = true,
            ),
        ),
        onSelect = { option ->
            choosing = null
            val all = option.isAllMembers
            if (all != currentAll) {
                when {
                    isInvite -> onSetInviteAll(all)
                    else -> onSetUpdateInfoAll(all)
                }
            }
        },
        onDismiss = { choosing = null },
    )
}

/** Optional field in the Permission area.*/
private enum class PermissionChoiceField { INVITE, EDIT_INFO }

/** Danger zone: disband the group (group leader)/leave the group (others), double confirmation. Danger lines on the main page are red.*/
@Composable
internal fun DangerSection(
    disbandAllowed: Boolean,
    onDismiss: () -> Unit,
    onLeave: () -> Unit,
) {
    var showConfirm by remember { mutableStateOf(false) }
    val label = stringResource(
        if (disbandAllowed) R.string.team_setting_disband else R.string.team_setting_leave,
    )
    val confirmText = stringResource(
        if (disbandAllowed) {
            R.string.team_setting_disband_confirm
        } else {
            R.string.team_setting_leave_confirm
        },
    )

    TeamSettingCard(
        verticalPadding = TeamSettingMetrics.BOTTOM_BUTTON_VERTICAL_PADDING,
        onClick = { showConfirm = true },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(TeamSettingMetrics.BOTTOM_BUTTON_HEIGHT),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontSize = TeamSettingMetrics.BODY_SIZE,
                // Danger line on the main page of the design draft = red #F24957 (the group information page is dark, two different places)
                color = NIMTheme.colors.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showConfirm) {
        // Dismissing the group/exiting the group are irreversible operations. The OK button is in red.
        NIMConfirmDialog(
            title = label,
            message = confirmText,
            confirmText = stringResource(R.string.team_setting_confirm),
            cancelText = stringResource(R.string.team_setting_cancel),
            destructive = true,
            onConfirm = {
                showConfirm = false
                if (disbandAllowed) onDismiss() else onLeave()
            },
            onDismiss = { showConfirm = false },
        )
    }
}

@Composable
private fun SectionTitle(text: String, inset: Modifier) {
    Box(
        modifier = inset.fillMaxWidth().height(TeamSettingMetrics.SECTION_TITLE_HEIGHT),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = text,
            fontSize = TeamSettingMetrics.SECTION_TITLE_SIZE,
            fontWeight = FontWeight.Bold,
            color = NIMTheme.colors.onSurface,
        )
    }
}

@Composable
private fun ArrowRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TeamSettingMetrics.CARD_CONTENT_INSET)
            .height(TeamSettingMetrics.ROW_HEIGHT)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = TeamSettingMetrics.BODY_SIZE, color = NIMTheme.colors.onSurface)
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.width(TeamSettingMetrics.ROW_TRAILING_GAP))
        ChevronIcon()
    }
}

@Composable
private fun ValueRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TeamSettingMetrics.CARD_CONTENT_INSET)
            .height(TeamSettingMetrics.ROW_HEIGHT)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = TeamSettingMetrics.BODY_SIZE, color = NIMTheme.colors.onSurface)
        Spacer(Modifier.weight(1f))
        if (value.isNotBlank()) {
            Text(
                value,
                fontSize = TeamSettingMetrics.BODY_SIZE,
                color = NIMTheme.colors.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(TeamSettingMetrics.ROW_TRAILING_GAP))
        ChevronIcon()
    }
}

@Composable
private fun ChoiceRow(
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TeamSettingMetrics.CARD_CONTENT_INSET)
            .height(TeamSettingMetrics.ROW_HEIGHT)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = TeamSettingMetrics.BODY_SIZE, color = NIMTheme.colors.onSurface)
        Spacer(Modifier.weight(1f))
        Text(value, fontSize = TeamSettingMetrics.BODY_SIZE, color = NIMTheme.colors.onSurfaceVariant)
        Spacer(Modifier.width(TeamSettingMetrics.ROW_TRAILING_GAP))
        ChevronIcon()
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TeamSettingMetrics.CARD_CONTENT_INSET)
            .height(TeamSettingMetrics.ROW_HEIGHT)
            .clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = TeamSettingMetrics.BODY_SIZE, color = NIMTheme.colors.onSurface)
        Spacer(Modifier.weight(1f))
        SwitchCapsule(checked = checked)
    }
}

/** 44×24 capsule switch, the shape is strictly aligned with the design draft (not M3 Switch).*/
@Composable
private fun SwitchCapsule(checked: Boolean) {
    val trackColor = if (checked) {
        androidx.compose.ui.graphics.Color(0xFF5382F6)
    } else {
        NIMTheme.colors.surfaceVariant
    }
    Box(
        modifier = Modifier
            .size(
                width = TeamSettingMetrics.SWITCH_WIDTH,
                height = TeamSettingMetrics.SWITCH_HEIGHT,
            )
            .clip(RoundedCornerShape(TeamSettingMetrics.SWITCH_HEIGHT / 2))
            .background(trackColor),
    ) {
        Box(
            modifier = Modifier
                .size(TeamSettingMetrics.SWITCH_KNOB)
                .align(Alignment.CenterStart)
                .offset(x = if (checked) 22.dp else 2.dp)
                .clip(RoundedCornerShape(50))
                .background(androidx.compose.ui.graphics.Color.White),
        )
    }
}

@Composable
private fun ChevronIcon() {
    Icon(
        imageVector = NIMTheme.icons.arrowRight.resolve(),
        contentDescription = null,
        tint = NIMTheme.colors.onSurfaceVariant,
        modifier = Modifier.size(TeamSettingMetrics.CHEVRON),
    )
}
