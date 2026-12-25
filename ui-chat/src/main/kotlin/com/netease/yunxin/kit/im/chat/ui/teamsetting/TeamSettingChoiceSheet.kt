/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teamsetting

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve

/** A row of options in the bottom options pop-up window.*/
internal data class TeamSettingChoiceOption(
    val label: String,
    val selected: Boolean,
    /** Whether this option represents "everyone" permission; decoupled from the order of copywriting to avoid selecting the wrong value when changing the order.*/
    val isAllMembers: Boolean,
)

/**
 * The pop-up window at the bottom of the permission value option.
 *
 * The old project `BaseTeamIdentifyDialog` is a bottom pop-up window with two options:
 * Group owners and managers (TYPE_TEAM_OWNER_AND_MANAGER=0)/Everyone (TYPE_TEAM_ALL_MEMBER=1).
 * The same semantics are maintained here: the selected state is marked with a check mark, and click is a callback; whether to send a request is judged by the caller
 * (Select the current value and do not send a request).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TeamSettingChoiceSheet(
    title: String,
    options: List<TeamSettingChoiceOption>,
    onSelect: (TeamSettingChoiceOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = NIMTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
            Spacer(Modifier.height(12.dp))
            options.forEach { option ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clickable { onSelect(option) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = option.label,
                        fontSize = 16.sp,
                        color = colors.onSurface,
                    )
                    Spacer(Modifier.weight(1f))
                    if (option.selected) {
                        Icon(
                            imageVector = NIMTheme.icons.check.resolve(),
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
