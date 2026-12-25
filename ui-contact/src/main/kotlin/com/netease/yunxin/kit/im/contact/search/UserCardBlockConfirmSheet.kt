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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.chatcore.ui.component.NIMConfirmDialogDefaults
import com.netease.yunxin.kit.im.contact.R

/**
 * The pop-up window at the bottom confirming the blocking of a friend's business card.
 *
 * The title area displays the current friend's avatar and "Block Friend" copy, allowing users to clearly know who they are before confirming.
 * Who is being blocked; canceling the block is a recovery operation and will not be processed in this pop-up window.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UserCardBlockConfirmSheet(
    state: UserCardState.Content,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = NIMTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        scrimColor = NIMTheme.DialogScrim,
        containerColor = colors.surface,
        dragHandle = null,
        shape = RoundedCornerShape(
            topStart = UserCardBlockConfirmMetrics.RADIUS,
            topEnd = UserCardBlockConfirmMetrics.RADIUS,
        ),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = UserCardBlockConfirmMetrics.PADDING_H,
                    end = UserCardBlockConfirmMetrics.PADDING_H,
                    top = UserCardBlockConfirmMetrics.PADDING_TOP,
                    bottom = UserCardBlockConfirmMetrics.PADDING_BOTTOM,
                )
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(UserCardBlockConfirmMetrics.SECTION_GAP),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(UserCardBlockConfirmMetrics.TITLE_GAP),
            ) {
                NIMAvatar(
                    url = state.avatarUrl,
                    name = state.displayName,
                    colorKey = state.accountId,
                    size = UserCardBlockConfirmMetrics.AVATAR_SIZE,
                )
                Text(
                    text = stringResource(R.string.user_card_block_title),
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = UserCardBlockConfirmMetrics.TITLE_SIZE,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(UserCardBlockConfirmMetrics.BUTTON_GAP),
            ) {
                BlockConfirmButton(
                    text = stringResource(R.string.user_card_block_confirm),
                    textColor = colors.error,
                    onClick = onConfirm,
                )
                BlockConfirmButton(
                    text = NIMConfirmDialogDefaults.cancelText(),
                    textColor = colors.onSurface,
                    onClick = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun BlockConfirmButton(
    text: String,
    textColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(UserCardBlockConfirmMetrics.BUTTON_HEIGHT)
            .clip(RoundedCornerShape(UserCardBlockConfirmMetrics.BUTTON_RADIUS))
            .background(NIMTheme.colors.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = UserCardBlockConfirmMetrics.BUTTON_PADDING_H),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = UserCardBlockConfirmMetrics.BUTTON_TEXT_SIZE,
            fontWeight = FontWeight.Medium,
            color = textColor,
            textAlign = TextAlign.Center,
        )
    }
}

private object UserCardBlockConfirmMetrics {
    val RADIUS = 20.dp
    val PADDING_H = 20.dp
    val PADDING_TOP = 20.dp
    val PADDING_BOTTOM = 40.dp
    val AVATAR_SIZE = 32.dp
    val TITLE_GAP = 10.dp
    val TITLE_SIZE = 17.sp
    val SECTION_GAP = 16.dp
    val BUTTON_HEIGHT = 40.dp
    val BUTTON_GAP = 16.dp
    val BUTTON_RADIUS = 9999.dp
    val BUTTON_PADDING_H = 16.dp
    val BUTTON_TEXT_SIZE = 17.sp
}
