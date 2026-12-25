/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.ui.component

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.R as ChatCoreR
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.conversation.R

/**
 * Delete the second confirmation bottom pop-up layer before the session.
 *
 * All copywriting comes from resources, and [conversationTitle] is replaced by `%1$s` in all five languages.
 */
@Composable
fun NIMConversationDeleteSheet(
    conversationTitle: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NIMTheme.colors
    val navigationBarBottom = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
    // The bottom margin is 40dp (including home indicator); Android three-button navigation may be higher.
    // Take the larger value of the system navigation bar inset and 40dp to prevent the button from being blocked by the system bar.
    val bottomPadding = maxOf(NIMConversationDeleteSheetMetrics.BOTTOM_PADDING, navigationBarBottom)

    BackHandler(onBack = onDismiss)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.scrim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(
                    RoundedCornerShape(
                        topStart = NIMConversationDeleteSheetMetrics.TOP_RADIUS,
                        topEnd = NIMConversationDeleteSheetMetrics.TOP_RADIUS,
                    ),
                )
                .background(colors.surface)
                // The panel itself consumes clicks to prevent clicks on blank areas from penetrating into the mask and closing the pop-up window.
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}, // guard:allow click，avoid (translated note)
                )
                .padding(top = NIMConversationDeleteSheetMetrics.TOP_PADDING),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = NIMConversationDeleteSheetMetrics.CONTENT_PADDING_H,
                        end = NIMConversationDeleteSheetMetrics.CONTENT_PADDING_H,
                        top = NIMConversationDeleteSheetMetrics.CONTENT_PADDING_V,
                        bottom = NIMConversationDeleteSheetMetrics.CONTENT_PADDING_V,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(
                    NIMConversationDeleteSheetMetrics.TITLE_MESSAGE_GAP,
                ),
            ) {
                Text(
                    text = stringResource(R.string.conv_delete_title),
                    fontSize = NIMConversationDeleteSheetMetrics.TITLE_SIZE,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = NIMConversationDeleteSheetMetrics.TITLE_LINE_HEIGHT,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(
                        R.string.conv_delete_confirmation,
                        conversationTitle,
                    ),
                    fontSize = NIMConversationDeleteSheetMetrics.MESSAGE_SIZE,
                    lineHeight = NIMConversationDeleteSheetMetrics.MESSAGE_LINE_HEIGHT,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = NIMConversationDeleteSheetMetrics.ACTION_PADDING_H,
                        end = NIMConversationDeleteSheetMetrics.ACTION_PADDING_H,
                        bottom = bottomPadding,
                    ),
                verticalArrangement = Arrangement.spacedBy(
                    NIMConversationDeleteSheetMetrics.ACTION_GAP,
                ),
            ) {
                DeleteSheetButton(
                    text = stringResource(R.string.conv_action_delete),
                    textColor = colors.error,
                    onClick = onConfirm,
                )
                DeleteSheetButton(
                    text = stringResource(ChatCoreR.string.nim_common_cancel),
                    textColor = colors.onSurface,
                    onClick = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun DeleteSheetButton(
    text: String,
    textColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            // The minimum height of the button is 40dp; use heightIn to allow the button to adaptively increase in height when the system has large fonts to avoid text cropping.
            .heightIn(min = NIMConversationDeleteSheetMetrics.BUTTON_HEIGHT)
            .clip(CircleShape)
            .background(NIMTheme.colors.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = NIMConversationDeleteSheetMetrics.BUTTON_TEXT_SIZE,
            fontWeight = FontWeight.Medium,
            lineHeight = NIMConversationDeleteSheetMetrics.BUTTON_LINE_HEIGHT,
            color = textColor,
            textAlign = TextAlign.Center,
        )
    }
}

private object NIMConversationDeleteSheetMetrics {
    /** deleteconfirmbottom sheetsizeparameter。 */
    val TOP_RADIUS = 20.dp
    val TOP_PADDING = 20.dp
    val CONTENT_PADDING_H = 20.dp
    val CONTENT_PADDING_V = 20.dp
    val TITLE_SIZE = 17.sp
    val TITLE_LINE_HEIGHT = 25.5.sp
    val MESSAGE_SIZE = 15.sp
    val MESSAGE_LINE_HEIGHT = 22.5.sp
    val TITLE_MESSAGE_GAP = 8.dp
    val ACTION_PADDING_H = 20.dp
    val ACTION_GAP = 16.dp
    val BUTTON_HEIGHT = 40.dp
    val BUTTON_TEXT_SIZE = 17.sp
    val BUTTON_LINE_HEIGHT = 25.5.sp
    val BOTTOM_PADDING = 40.dp
}
