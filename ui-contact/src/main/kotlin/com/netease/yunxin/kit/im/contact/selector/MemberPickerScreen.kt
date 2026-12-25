/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.ui.component.NIMSecondaryNavBar
import com.netease.yunxin.kit.im.contact.R
import com.netease.yunxin.kit.im.contact.model.ContactItem
import com.netease.yunxin.kit.chatcore.ui.component.NIMListEmpty
import com.netease.yunxin.kit.chatcore.ui.component.NIMListError
import com.netease.yunxin.kit.chatcore.ui.component.NIMListLoading
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * People Selector (Friends List).
 *
 * ## Design draft
 *
 * Ardot `214:6084` (default) / `214:6207` (search) / `214:5838` (selected) / `214:5973` (selected).
 *
 * ## User decision-making (2026-12-09)
 *
 * 1. Data source: **Friend List**
 * 2. Radio selection: circular control + **solid dot**
 * 3. Exceeding the upper limit: **No options are grayed out + subtitle description**
 * 4. Selected list: Click the top bar (or the arrow to the right) to open it
 *
 * ## Relationship with the caller
 *
 * This Composable **only exposes callbacks** and does not rely on demo's `NIMRoute`.
 * The caller (demo route) is responsible for receiving the result of [onConfirm] back.
 *
 * @param config selection rules (upper limit/single selection/banned list)
 * @param onConfirm click "Done". Return selected friends, **in order**.
 * @param onBack return
 */
@Composable
fun MemberPickerScreen(
    config: MemberPickerConfig,
    onConfirm: (List<ContactItem>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** The only request key for each entry into the selector to avoid reusing the selected state of the last pop-up layer. */
    requestKey: String = "preview",
    viewModel: MemberPickerViewModel = viewModel(
        key = "member_picker_${config.maxSelectCount}_${config.singleSelect}",
        factory = memberPickerViewModelFactory(config),
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(requestKey) {
        viewModel.resetForNewEntry()
    }
    var showSelectedSheet by remember(requestKey) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NIMTheme.colors.surface),
    ) {
        when (val current = state) {
            MemberPickerState.Loading -> NIMListLoading()

            is MemberPickerState.Error -> NIMListError(
                message = stringResource(R.string.member_picker_load_failed),
                onRetry = viewModel::load,
            )

            is MemberPickerState.Content -> PickerBody(
                state = current,
                singleSelect = config.singleSelect,
                onBack = onBack,
                onQueryChange = viewModel::onQueryChange,
                onToggle = { viewModel.toggle(it) },
                onOpenSelected = { showSelectedSheet = true },
                onConfirm = { onConfirm(current.selected) },
            )
        }
    }

    // Selected list pop-up window
    val content = state as? MemberPickerState.Content
    if (showSelectedSheet && content != null) {
        MemberPickerSelectedSheet(
            selected = content.selected,
            onRemove = viewModel::remove,
            onDismiss = { showSelectedSheet = false },
        )
    }
}

@Composable
private fun PickerBody(
    state: MemberPickerState.Content,
    singleSelect: Boolean,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onToggle: (ContactItem) -> Unit,
    onOpenSelected: () -> Unit,
    onConfirm: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        PickerNavBar(
                title = pluralStringResource(
                    R.plurals.member_picker_title_with_count,
                    state.selected.size,
                    state.selected.size,
                ),
            canConfirm = state.canConfirm,
            onBack = onBack,
            onConfirm = onConfirm,
        )

        MemberPickerSearchBar(
            query = state.query,
            onQueryChange = onQueryChange,
        )

        // Selected bar at the top (appears when there are multiple selections)
        if (!singleSelect) {
            MemberPickerSelectedStrip(
                selected = state.selected,
                onClick = onOpenSelected,
            )
        }

        when {
            state.showEmpty -> NIMListEmpty(
                message = stringResource(R.string.member_picker_empty),
                fontSize = MemberPickerMetrics.NAME_SIZE,
            )
            state.sections.isEmpty() && state.totalFriends == 0 -> NIMListEmpty(
                message = stringResource(R.string.member_picker_no_friend),
                fontSize = MemberPickerMetrics.NAME_SIZE,
            )
            else -> MemberList(
                sections = state.sections,
                singleSelect = singleSelect,
                onToggle = onToggle,
            )
        }
    }
}

@Composable
private fun PickerNavBar(
    title: String,
    canConfirm: Boolean,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = NIMTheme.colors
    NIMSecondaryNavBar(
        title = title,
        onBack = onBack,
        actions = {
            Box(
                modifier = Modifier
                    .size(
                        width = MemberPickerMetrics.DONE_BUTTON_WIDTH,
                        height = MemberPickerMetrics.DONE_BUTTON_HEIGHT,
                    )
                    .clip(RoundedCornerShape(MemberPickerMetrics.DONE_BUTTON_RADIUS))
                    .clickable(enabled = canConfirm, onClick = onConfirm),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.member_picker_done),
                    fontSize = MemberPickerMetrics.DONE_BUTTON_TEXT_SIZE,
                    // Design draft `214:6185` Done Use the main color; if it cannot be clicked, it will be grayed out.
                    color = if (canConfirm) colors.primary else colors.onSurfaceVariant,
                )
            }
        },
    )
}

@Composable
private fun MemberList(
    sections: List<MemberPickerSection>,
    singleSelect: Boolean,
    onToggle: (ContactItem) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = MemberPickerMetrics.CONTENT_INSET),
    ) {
        sections.forEach { section ->
            // There is no group title in the search state (the design draft search page has no title, and there is only one group here)
            if (section.initial != MemberPickerRules.SEARCH_SENTINEL) {
                item(key = "header_${section.initial}") {
                    SectionHeader(section.initial)
                }
            }
            items(
                items = section.rows,
                key = { it.item.accountId },
                contentType = { "member" },
            ) { row ->
                MemberPickerRowItem(
                    row = row,
                    singleSelect = singleSelect,
                    onClick = { onToggle(row.item) },
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(initial: Char) {
    val colors = NIMTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = MemberPickerMetrics.SECTION_PADDING_H,
                vertical = MemberPickerMetrics.SECTION_PADDING_V,
            )
            .background(colors.surface),
    ) {
        Text(
            text = initial.toString(),
            fontSize = MemberPickerMetrics.SECTION_TEXT_SIZE,
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun memberPickerViewModelFactory(config: MemberPickerConfig): androidx.lifecycle.ViewModelProvider.Factory =
    remember(config) {
        object : androidx.lifecycle.ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
                MemberPickerViewModel(config) as T
        }
    }
