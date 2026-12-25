/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.ui.component.NIMListLoading
import com.netease.yunxin.kit.chatcore.ui.component.NIMSecondaryNavBar
import com.netease.yunxin.kit.im.contact.R

/**
 * Comment name editing page (requested by user 2026-12-23).
 *
 * Enter from the business card page "More → Remark", **independent page** (replaces the original bottom pop-up window).
 *
 * - Title: `Remark`
 * - Input box: pre-fill the current remarks; display the placeholder copy `Remark` if not set
 * - Upper right corner: `Done` Save
 *
 * Save [UserCardViewModel.updateAlias]. After success, a prompt will pop up and return.
 */
@Composable
fun UserCardRemarkScreen(
    accountId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: UserCardViewModel = viewModel(
        key = "user_card_remark_$accountId",
        factory = userCardViewModelFactory(accountId),
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NIMTheme.colors.surface),
    ) {
        val content = state as? UserCardState.Content
        var text by remember(content?.alias) { mutableStateOf(content?.alias.orEmpty()) }

        NIMSecondaryNavBar(
            title = stringResource(R.string.user_card_remark_title),
            onBack = onBack,
            actions = {
                val canSave = content != null && !content.operating
                Text(
                    text = stringResource(R.string.user_card_remark_done),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (canSave) NIMTheme.colors.primary else NIMTheme.colors.onSurfaceVariant,
                    modifier = Modifier.clickable(enabled = canSave) {
                        viewModel.updateAlias(text) { ok ->
                            toast(
                                context,
                                ok,
                                R.string.user_card_alias_saved,
                                R.string.user_card_alias_failed,
                            )
                            if (ok) onBack()
                        }
                    },
                )
            },
        )

        when (state) {
            UserCardState.Loading -> NIMListLoading()

            is UserCardState.Failed -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.id_search_failed),
                    color = NIMTheme.colors.onSurfaceVariant,
                )
            }

            is UserCardState.Content -> RemarkInput(
                value = text,
                onValueChange = { text = it },
            )
        }
    }
}

/** Remarks input box: Pre-fill the current remarks, and when it is empty, the placeholder Remark will be displayed. */
@Composable
private fun RemarkInput(
    value: String,
    onValueChange: (String) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(NIMTheme.colors.surfaceVariant)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = stringResource(R.string.user_card_remark_hint),
                fontSize = 16.sp,
                color = NIMTheme.colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = TextStyle(
                fontSize = 16.sp,
                color = NIMTheme.colors.onSurface,
            ),
            singleLine = true,
            cursorBrush = SolidColor(NIMTheme.colors.primary),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
