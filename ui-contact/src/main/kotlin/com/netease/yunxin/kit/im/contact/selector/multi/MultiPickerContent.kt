/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector.multi

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.chatcore.ui.component.NIMSearchClearButton
import com.netease.yunxin.kit.im.contact.R
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.netease.yunxin.kit.im.contact.selector.ConversationTargetResolver

/**
 * Multi-Tab people selector (Session/Friends/Group).
 *
 * ## Design draft
 *
 * Ardot `341:119` (session) / `341:1822` (friends) / `341:4835` (group).
 *
 * ## Form: bottom elastic layer
 *
 * height [MultiPickerMetrics.SHEET_HEIGHT] (700), top fillet 20,
 * `MultiPickerSheet` is wrapped in `ModalBottomSheet` by the caller.
 * This Composable only draws the content, regardless of the mask layer - so that it can be reused by different hosts.
 * (Elastic layer / whole page is fine).
 *
 * ## User decision-making (2026-12-10)
 *
 * - Tab order: Conversation/Friends/Group
 * - Maximum 10, three Tab sharing
 * - Cross-Tab sharing selected
 * - Return conversationId list
 *
 * @param config configuration (upper limit/exclusion)
 * @param onSend Click "Send" and return the conversationId list (in order of selection)
 * @param onDismiss close the pop-up layer
 */
@Composable
fun MultiPickerContent(
    config: MultiPickerConfig,
    /**
     * Click Send.
     *
     * @param conversationIds selected conversation
     * @param postscript PS, blank means the user did not fill it in
     */
    onSend: (conversationIds: List<String>, postscript: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * The only request key to open the pop-up layer each time.
     *
     * The ViewModel and remember states must be recreated following this request and cannot be reused from the previous one.
     * The selected target, search term and postscript of the bullet layer; when not uploaded (preview/test), it degrades to a fixed key.
     */
    requestKey: String = "preview",
    viewModel: MultiPickerViewModel = viewModel(
        key = "multi_picker_${config.maxSelectCount}",
        factory = multiPickerViewModelFactory(config),
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The pop-up layer must be in its initial state every time it is reopened: clear the last selection/search/tab, and do not reuse the cache.
    LaunchedEffect(requestKey) {
        viewModel.resetForNewEntry()
    }
    // The open state of the "Selected List" pop-up layer also belongs to this pop-up layer and is reset with the requestKey.
    // Avoid popping up the pop-up layer that was opened last time and popping up directly next time you enter it.
    var showSelectedSheet by remember(requestKey) { mutableStateOf(false) }
    // P.S. Design draft `341:1943`, the content does not participate in the selection logic, and is only handed over with Send.
    // P.S. It only belongs to this pop-up layer. There is no need to rememberSaveable, otherwise the old input will be restored after closing and opening again.
    var postscript by remember(requestKey) { mutableStateOf("") }

    // The forwarded person selector is a bottom-aligned floating layer in the full-page routing host:
    // The outer Box provides available height constraints, and the inner content is filled with 80% of the screen height and rendered from the bottom.
    // The top of the content is attached to the bottom by the outer layer align(Alignment.BottomCenter).
    Column(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(MultiPickerMetrics.SHEET_HEIGHT_RATIO)
            .background(
                color = NIMTheme.colors.surface,
                shape = RoundedCornerShape(
                    topStart = MultiPickerMetrics.SHEET_RADIUS,
                    topEnd = MultiPickerMetrics.SHEET_RADIUS,
                ),
            )
            .padding(
                start = MultiPickerMetrics.SHEET_INSET_H,
                end = MultiPickerMetrics.SHEET_INSET_H,
                top = MultiPickerMetrics.SHEET_INSET_TOP,
                bottom = MultiPickerMetrics.SHEET_INSET_BOTTOM,
            ),
    ) {
        MultiPickerSearchBar(
            query = (state as? MultiPickerState.Content)?.query.orEmpty(),
            onQueryChange = viewModel::onQueryChange,
        )

        // Recently forwarded (old projects have independent horizontal bars, do not change with the tab, and do not participate in search filtering).
        // Only displayed when there are no search terms - when searching, the user's intention is clear, and the horizontal bars are interference.
        val recentForwards by viewModel.recentForwards.collectAsStateWithLifecycle()
        val currentQuery = (state as? MultiPickerState.Content)?.query.orEmpty()
        if (currentQuery.isEmpty() && recentForwards.isNotEmpty()) {
            Spacer(Modifier.height(MultiPickerMetrics.SHEET_GAP))
            MultiPickerRecentForwards(
                items = recentForwards,
                isSelected = { item ->
                    (state as? MultiPickerState.Content)
                        ?.selected?.any { it.conversationId == item.conversationId } == true
                },
                isDisabled = { item -> MultiPickerRules.disabledReasonOf(item, viewModel.selectedCount(), config) != null },
                // Silent on rejection (full/excluded) - same behavior as list rows:
                // The reason for the disabled state has been visually explained, and there will be no additional prompts.
                onToggle = { item -> viewModel.toggle(item) },
            )
        }

        val content = state as? MultiPickerState.Content
        if (content != null) {
            Spacer(Modifier.height(MultiPickerMetrics.SHEET_GAP))

            MultiPickerTabBar(
                current = content.currentTab,
                onSelect = viewModel::switchTab,
            )

            // Selected bar: Appears only when selected
            if (content.selected.isNotEmpty()) {
                Spacer(Modifier.height(MultiPickerMetrics.SHEET_GAP))
                MultiPickerSelectedStrip(
                    selected = content.selected,
                    onClick = { showSelectedSheet = true },
                )
            }

            Spacer(Modifier.height(MultiPickerMetrics.SHEET_GAP))

            Box(modifier = Modifier.weight(1f)) {
                when {
                    content.tabLoading -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Text(
                            text = "",
                            modifier = Modifier.padding(top = 40.dp),
                        )
                    }

                    content.empty -> Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Text(
                            text = stringResource(R.string.multi_picker_empty),
                            fontSize = MultiPickerMetrics.NAME_SIZE,
                            color = NIMTheme.colors.onSurfaceVariant,
                            modifier = Modifier.padding(top = 40.dp),
                        )
                    }

                    else -> MultiPickerList(
                        rows = content.rows,
                        onToggle = { viewModel.toggle(it) },
                    )
                }
            }
        }

        // ══ "Postscript + Send" area at the bottom (design draft `341:241`) ══
        //
        // Placed separately outside Column (does not participate in the weight distribution above),
        // Make sure it is always at the bottom and no matter how long the list is, it will not be crowded out.
        //
        // A content branch with a height of 0 won't draw it (shouldn't be able to click send while still loading).
        val sendable = state as? MultiPickerState.Content
        if (sendable != null) {
            MultiPickerComposer(
                postscript = postscript,
                onPostscriptChange = { postscript = it },
                enabled = sendable.canSend,
                onSend = {
                    onSend(viewModel.selectedConversationIds(), postscript.trim())
                },
            )
        }
    }

    // Selected list popup
    val content = state as? MultiPickerState.Content
    if (showSelectedSheet && content != null) {
        MultiPickerSelectedSheet(
            selected = content.selected,
            onRemove = viewModel::remove,
            onDismiss = { showSelectedSheet = false },
        )
    }
}

/**Search box. Design draft `341:124`: height 40, rounded corner 20, bottom `#F0F2F5`, inner distance 15. */
@Composable
private fun MultiPickerSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val colors = NIMTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MultiPickerMetrics.SEARCH_WRAP_PADDING),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(MultiPickerMetrics.SEARCH_HEIGHT)
                .clip(RoundedCornerShape(MultiPickerMetrics.SEARCH_RADIUS))
                .background(colors.surfaceVariant)
                .padding(horizontal = MultiPickerMetrics.SEARCH_INNER_INSET),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = NIMTheme.icons.search.resolve(),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(MultiPickerMetrics.SEARCH_ICON_SIZE),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = MultiPickerMetrics.SEARCH_ICON_GAP),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.multi_picker_search_hint),
                        fontSize = MultiPickerMetrics.SEARCH_TEXT_SIZE,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    textStyle = TextStyle(
                        fontSize = MultiPickerMetrics.SEARCH_TEXT_SIZE,
                        color = colors.onSurface,
                    ),
                    singleLine = true,
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Search,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                NIMSearchClearButton(onClick = { onQueryChange("") })
            }
        }
    }
}

/**
 * Tab bar.
 *
 * 2026-12-16 User requirements:
 * - The selected state no longer uses a circular frame, but a horizontal line at the bottom;
 * - Add a dividing line between the tab and the list, and make the selected horizontal line coincide with the dividing line;
 * - The text of the selected tab uses the title color, and the text of the unselected tab uses the subtitle color;
 * - The dividing line switches with the selected item: the corresponding position of the selected item is the title color, and the rest is the subtitle color.
 */
@Composable
private fun MultiPickerTabBar(
    current: MultiPickerTab,
    onSelect: (MultiPickerTab) -> Unit,
) {
    val colors = NIMTheme.colors
    val titleColor = colors.onSurface
    val subtitleColor = colors.onSurfaceVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MultiPickerMetrics.TAB_BAR_INSET),
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            MultiPickerTab.entries.forEach { tab ->
                val selected = tab == current
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelect(tab) }
                        .padding(
                            horizontal = MultiPickerMetrics.TAB_PADDING_H,
                            vertical = MultiPickerMetrics.TAB_PADDING_V,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(tab.labelRes),
                        fontSize = MultiPickerMetrics.TAB_TEXT_SIZE,
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                        color = if (selected) titleColor else subtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // The bottom line is shared as a dividing line and a selection indicator line: a section at the bottom of each tab,
        // The selected segment uses the title color, and the remaining segments use the subtitle color, so the selection horizontal line coincides with the dividing line.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(MultiPickerMetrics.TAB_INDICATOR_HEIGHT),
        ) {
            MultiPickerTab.entries.forEach { tab ->
                val selected = tab == current
                Box(
                    modifier = Modifier
                        .weight(1f)
                        // The selected section maintains its original width; the width of the unselected section is halved, and the bottom edge still coincides with the dividing line.
                        .then(
                            if (selected) {
                                Modifier.fillMaxHeight()
                            } else {
                                Modifier.align(Alignment.Bottom).fillMaxWidth()
                                    .height(MultiPickerMetrics.TAB_INDICATOR_UNSELECTED_HEIGHT)
                            },
                        )
                        .background(
                            if (selected) titleColor else subtitleColor,
                        ),
                )
            }
        }
    }
}

/** list. Line height 64, padding 12, gap 12 (design draft `341:175`). */
@Composable
private fun MultiPickerList(
    rows: List<MultiPickerRow>,
    onToggle: (MultiPickerItem) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(items = rows, key = { it.item.conversationId }) { row ->
            MultiPickerRowItem(
                row = row,
                onClick = { onToggle(row.item) },
            )
        }
    }
}

@Composable
private fun MultiPickerRowItem(
    row: MultiPickerRow,
    onClick: () -> Unit,
) {
    val colors = NIMTheme.colors
    val enabled = row.disabledReason == null
    val hasSub = row.disabledReason != null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(
                min = if (hasSub) {
                    MultiPickerMetrics.ROW_HEIGHT_WITH_SUB
                } else {
                    MultiPickerMetrics.ROW_HEIGHT
                },
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = MultiPickerMetrics.ROW_INSET),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MultiPickerCheck(checked = row.selected, enabled = enabled)

        Spacer(Modifier.width(MultiPickerMetrics.ROW_GAP))

        NIMAvatar(
            url = row.item.avatarUrl,
            name = row.item.displayName,
            colorKey = row.item.conversationId,
            size = MultiPickerMetrics.AVATAR_SIZE,
            modifier = if (enabled) Modifier else Modifier.alpha(DISABLED_ALPHA),
        )

        Spacer(Modifier.width(MultiPickerMetrics.ROW_GAP))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.item.displayName,
                fontSize = MultiPickerMetrics.NAME_SIZE,
                color = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = DISABLED_ALPHA),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (row.disabledReason != null) {
                Spacer(Modifier.height(MultiPickerMetrics.NAME_SUB_GAP))
                Text(
                    text = disabledText(row.disabledReason),
                    fontSize = MultiPickerMetrics.SUB_SIZE,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Round hook. Design draft `341:189`: 20×20, no stroke selected `#C6CAD0`. */
@Composable
private fun MultiPickerCheck(
    checked: Boolean,
    enabled: Boolean,
) {
    val alpha = if (enabled) 1f else DISABLED_ALPHA
    // Pick color in advance: Canvas's DrawScope is not a Composable context.
    // Accessing NIMTheme.colors inside will compile and report an error.
    val checkColor = NIMTheme.colors.onPrimary
    Box(
        modifier = Modifier
            .size(MultiPickerMetrics.CHECK_SIZE)
            .clip(CircleShape)
            .then(
                if (checked) {
                    Modifier.background(NIMTheme.colors.primary.copy(alpha = alpha))
                } else {
                    Modifier.border(
                        width = MultiPickerMetrics.CHECK_BORDER_WIDTH,
                        color = NIMTheme.colors.divider.copy(alpha = alpha),
                        shape = CircleShape,
                    )
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            // White check mark. Use Canvas instead of Text("✓"):
            // The shapes of characters vary greatly in different fonts, and the design draft provides fixed vectors.
            Canvas(modifier = Modifier.size(MultiPickerMetrics.CHECK_SIZE)) {
                val w = size.width
                val h = size.height
                val path = Path().apply {
                    moveTo(w * 0.30f, h * 0.52f)
                    lineTo(w * 0.45f, h * 0.67f)
                    lineTo(w * 0.72f, h * 0.36f)
                }
                drawPath(
                    path = path,
                    color = checkColor.copy(alpha = alpha),
                    style = Stroke(
                        width = w * 0.11f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
        }
    }
}

@Composable
private fun disabledText(reason: MultiPickerDisabledReason): String = when (reason) {
    MultiPickerDisabledReason.LimitReached ->
        stringResource(R.string.multi_picker_limit_reached)

    is MultiPickerDisabledReason.Excluded ->
        reason.reasonRes?.let { stringResource(it) }
            ?: stringResource(R.string.multi_picker_excluded)
}

/**Tab copywriting resources. */
private val MultiPickerTab.labelRes: Int
    get() = when (this) {
        MultiPickerTab.CONVERSATION -> R.string.multi_picker_tab_conversation
        MultiPickerTab.FRIEND -> R.string.multi_picker_tab_friend
        MultiPickerTab.GROUP -> R.string.multi_picker_tab_group
    }

/** No stroke selected. Design draft `341:189` stroke = `#C6CAD0` */
/** Disable opacity */
private const val DISABLED_ALPHA = 0.45f

@Composable
private fun multiPickerViewModelFactory(
    config: MultiPickerConfig,
): ViewModelProvider.Factory {
    // A Context is required to read and write SharedPreferences (recently forwarded).
    // Put it here instead of letting the VM get it by itself - chatcore does not depend on Context.
    // VM should not hold it either.
    val context = LocalContext.current.applicationContext
    return remember(config, context) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                MultiPickerViewModel(
                    config = config,
                    recentForwardStore = RecentForwardStore(context),
                    resolver = ConversationTargetResolver(),
                ) as T
        }
    }
}
