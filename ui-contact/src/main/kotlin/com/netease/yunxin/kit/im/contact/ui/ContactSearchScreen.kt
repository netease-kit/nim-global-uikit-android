/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.ui

import android.app.Application
import com.netease.yunxin.kit.im.contact.data.TeamSearchHit
import com.netease.yunxin.kit.im.contact.data.SearchResult
import com.netease.yunxin.kit.im.contact.data.HitRange
import com.netease.yunxin.kit.im.contact.data.FriendSearchHit
import com.netease.yunxin.kit.im.contact.model.TeamItem
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.im.contact.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.netease.yunxin.kit.chatcore.ui.component.NIMConfirmDialog

/**
 * globalsearch page（friend + group，local）。
 *
 * ## Three forms
 *
 * | Status | Interface |
 * | --- | --- |
 * | [SearchUiState.Idle] | Recent search list (display a prompt if there is no record) |
 * | [SearchUiState.Results] | 「contact」「group」twosection |
 * | [SearchUiState.Empty] | empty resultplaceholder |
 *
 * The header bar is "Back + Search Box" instead of "Title" - the input is focused when entering the page.
 * This is a standard interaction on a search page: the user is here just to type, and should not click on the input box again.
 *
 * @param onBack back
 * @param onOpenContact Click on friend → profile page
 * @param onOpenTeam clickgroup → group chat
 */
@Composable
fun ContactSearchScreen(
    onBack: () -> Unit,
    onOpenContact: (accountId: String) -> Unit,
    onOpenTeam: (team: TeamItem) -> Unit,
    modifier: Modifier = Modifier,
    /**
 * This parameter is retained for compatibility with existing UI callers; the page life cycle is provided by the host
 * ViewModelStoreOwner management, no longer relies on navigation state saving or session key isolation.
     */
    sessionKey: String = "",
) {
    // The ViewModel of the search page belongs to the current routing scope, and is cleaned up with the owner when leaving the page.
    val viewModel: ContactSearchViewModel = viewModel(
        factory = ContactSearchViewModel.factory(
            application = LocalContext.current.applicationContext as Application,
        ),
    )
    val query by viewModel.query.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val invalidTeam by viewModel.invalidTeam.collectAsStateWithLifecycle()

    val focusRequester = remember { FocusRequester() }

    // Automatic focus when entering the page: skip the step of "click the input box again"
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NIMTheme.colors.surface),
    ) {
        SearchTopBar(
            query = query,
            onQueryChange = viewModel::onQueryChange,
            onBack = onBack,
            onSubmit = { viewModel.submit() },
            focusRequester = focusRequester,
        )

        when (val s = state) {
            is SearchUiState.Idle -> IdleContent(
                history = s.history,
                onHistoryClick = viewModel::onHistoryClick,
                onRemoveHistory = viewModel::removeHistory,
                onClearHistory = viewModel::clearHistory,
            )

            SearchUiState.Searching -> Unit

            is SearchUiState.Results -> ResultContent(
                result = s.result,
                onOpenContact = onOpenContact,
                // The group cannot be jumped directly: first check whether it is still there (the local result is cached and may have expired)
                onOpenTeam = { hit -> viewModel.onTeamClick(hit) { onOpenTeam(hit.item) } },
            )

            SearchUiState.Empty -> EmptyResult()
        }
    }

    // ---- Prompt that the group has expired (align the old project contact_team_be_removed_*)----
    //
    // The user clicks on a group in the search results that can no longer be opened: tell the reason and remove it from the results after confirmation.
    // Instead of silently jumping to a blank session.
    if (invalidTeam != null) {
        // There is only one "got it" button here. When using the unified pop-up window, cancel has the same action as confirm:
        // No additional semantics other than message are passed, both buttons are just closed
        NIMConfirmDialog(
            title = stringResource(R.string.search_team_invalid_title),
            message = stringResource(R.string.search_team_invalid_content),
            confirmText = stringResource(R.string.search_team_invalid_ok),
            onConfirm = { viewModel.dismissInvalidTeam() },
            onDismiss = { viewModel.dismissInvalidTeam() },
        )
    }
}

/**
 * top bar：back button + search box。
 *
 * Specifications from design draft (CSS):
 * - Back button 44×44 round
 * - Search box 308×40, `#F0F2F5`, rounded corners 20, padding `10 15`, icon and text gap 12
 * - Enter text 13sp
 */
@Composable
private fun SearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onSubmit: () -> Unit,
    focusRequester: FocusRequester,
) {
    val colors = NIMTheme.colors
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // back：44 circular background
        Box(
            modifier = Modifier
                .size(SearchMetrics.BACK_SIZE)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = NIMTheme.icons.back.resolve(),
                contentDescription = null,
                tint = colors.onSurface,
                modifier = Modifier
                    .size(SearchMetrics.ICON)
                    // The return arrow has directional semantics and must be flipped under RTL.
                    .then(
                        if (isRtl) {
                            Modifier.rotate(180f)
                        } else {
                            Modifier
                        },
                    ),
            )
        }

        // search box
        Row(
            modifier = Modifier
                .weight(1f)
                .height(SearchMetrics.BOX_HEIGHT)
                .background(colors.surfaceVariant, RoundedCornerShape(percent = 50))
                .padding(horizontal = SearchMetrics.BOX_PADDING_H),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SearchMetrics.BOX_ICON_GAP),
        ) {
            Icon(
                imageVector = NIMTheme.icons.search.resolve(),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(SearchMetrics.ICON),
            )

            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 15.sp,
                    color = colors.onSurface,
                ),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                decorationBox = { inner ->
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_hint),
                            fontSize = 15.sp,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    inner()
                },
            )

            // Display and clear only if there is content
            if (query.isNotEmpty()) {
                Box(
                    // Hot zone 24dp, icon body 14dp (design draft circle diameter)——
                    // The icons are small and the hot spots are large, so your fingers can click accurately.
                    modifier = Modifier
                        .size(SearchMetrics.ICON)
                        .clickable { onQueryChange("") },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = NIMTheme.icons.clearInput.resolve(),
                        contentDescription = stringResource(R.string.search_clear_hint),
                        // ⚠️ No tint: This is a two-color icon (gray circle #AAAAAA + white cross),
                        // tint will dye the entire picture into a single color, and the white cross and the round bottom will be indistinguishable.
                        tint = Color.Unspecified,
                        modifier = Modifier.size(SearchMetrics.CLEAR_SIZE),
                    )
                }
            }
        }
    }
}

/**
 * empty state：recent searches。
 *
 * Design draft 1.svg: group title (12sp + bottom divider) + record row (64 height).
 */
@Composable
private fun IdleContent(
    history: List<String>,
    onHistoryClick: (String) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
) {
    val colors = NIMTheme.colors

    // ⚠️ Cannot be written as `if (...) { ...; return@Column }`:
    // Using `return@label` in Composable lambda will mess up Compose's combination stack.
    // Throw `IndexOutOfBoundsException: Index -1 out of bounds` directly on the real machine
    // (from ComposerImpl.exitGroup), which cannot be found at compile time.
    // Must be expressed using if / else branches.
    if (history.isEmpty()) {
        // Haven't searched: Give a prompt instead of a blank to avoid users thinking that the page is broken.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 80.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.search_no_history),
                fontSize = 14.sp,
                color = colors.onSurfaceVariant,
            )
        }
    } else {
        GroupHeader(
            title = stringResource(R.string.search_recent),
            trailing = {
                Text(
                    text = stringResource(R.string.search_clear_history),
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.clickable(onClick = onClearHistory),
                )
            },
        )

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            // key: When the keyword is an empty string, multiple strings will collide with "Key "" was already used" (2026-12-23).
            itemsIndexed(history, key = { index, keyword -> keyword.ifBlank { "hist_$index" } }) { _, keyword ->
                HistoryRow(
                    keyword = keyword,
                    onClick = { onHistoryClick(keyword) },
                    onRemove = { onRemoveHistory(keyword) },
                )
            }
        }
    }
}

/*A historical record: left "clock" + keyword + right delete*/
@Composable
private fun HistoryRow(
    keyword: String,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = NIMTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(SearchMetrics.ROW_HEIGHT)
            .clickable(onClick = onClick)
            // Left and right 12dp aligned padding of group title, row content not welted
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 40dp round bottom + clock icon (design draft `.ci-ico`)
        Box(
            modifier = Modifier
                .size(SearchMetrics.AVATAR)
                .background(colors.surfaceVariant, RoundedCornerShape(percent = 50)),
            contentAlignment = Alignment.Center,
        ) {
            // Clock: Design Draft 1.svg is "18dp ring + hands",
            // The viewport is 18, so size also uses 18 (see the comments of Icons.clock for details)
            Icon(
                imageVector = NIMTheme.icons.clock.resolve(),
                contentDescription = null,
                tint = colors.onSurface,
                modifier = Modifier.size(SearchMetrics.CLOCK_SIZE),
            )
        }

        Text(
            text = keyword,
            fontSize = 15.sp,
            // design draft 1.svg：keywordtext `fill="#333333"`
            // (Secondary in the project happens to be #333333, which can be reused directly without creating a new token)
            color = colors.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        // Delete a single item.
        //
        // 2026-12-15 User confirmation to change to unified Union closing fork ("all closing buttons use this"),
        // **The rendering size remains at the original 10dp** - only the shape remains unchanged.
        // (The gray circle + white cross clearInput in the search box is the "clear" composite icon and is clearly not included in this list)
        Box(
            modifier = Modifier
                .size(40.dp)
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = NIMTheme.icons.close.resolve(),
                contentDescription = stringResource(R.string.search_delete_history),
                tint = colors.searchHistoryAction,
                modifier = Modifier.size(SearchMetrics.HISTORY_DELETE_SIZE),
            )
        }
    }
}

/**
 * result：contact + grouptwosection。
 *
 * The structure of the design draft 0.svg: group title + row within the group, **there is a dividing line between each row**
 * (`M72 170H382V234V...`, from x=72 onwards, not a banner).
 */
@Composable
private fun ResultContent(
    result: SearchResult,
    onOpenContact: (String) -> Unit,
    onOpenTeam: (TeamSearchHit) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        if (result.friends.isNotEmpty()) {
            item { GroupHeader(title = stringResource(R.string.search_group_friends)) }
            itemsIndexed(result.friends, key = { _, h -> "f_${h.item.accountId}" }) { idx, hit ->
                ContactResultRow(hit) { onOpenContact(hit.item.accountId) }
                // Inter-line dividing line: only the last line is not drawn (to avoid being crowded with the group title below)
                if (idx < result.friends.lastIndex) RowDivider()
            }
        }

        if (result.teams.isNotEmpty()) {
            item { GroupHeader(title = stringResource(R.string.search_group_teams)) }
            itemsIndexed(result.teams, key = { _, h -> "t_${h.item.teamId}" }) { idx, hit ->
                TeamResultRow(hit) { onOpenTeam(hit) }
                if (idx < result.teams.lastIndex) RowDivider()
            }
        }
    }
}

/**
 * The dividing line between result rows.
 *
 * Design draft `M72 170H382V234H72V170Z` → starting from x=**72**, not a banner.
 * 72 = line left margin 12 + avatar 40 + spacing 12 + … (aligned near the left edge of the text)
 *
 * The implementation uses 66dp left indentation approximation (12 + 40 + 14):
 * 72 in the design draft is the absolute coordinate relative to the screen, and our row content starts from 12dp.
 * So indent = 72 - 12 = 60dp. Take 60dp here to keep the same proportion.
 */
@Composable
private fun RowDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = SearchMetrics.ROW_DIVIDER_INSET)
            .height(1.dp)
            .background(NIMTheme.colors.divider),
    )
}

/**
 * Friend results row: avatar 40 + main title (highlighted hits) + optional subtitle.
 *
 * ## Highlight implementation (align the old project `HitHighlightTextView`)
 *
 * The old project dyed the text in the hit range into `color_contact_blue_primary` (`#337EFF`).
 * Corresponds to `AnnotatedString` + `SpanStyle(color=...)` in Compose.
 *
 * Only coloring, no bolding, no background:
 * The old project `setHitText(text, start, end, color)` also only contains `ForegroundColorSpan`.
 */
@Composable
private fun ContactResultRow(hit: FriendSearchHit, onClick: () -> Unit) {
    val colors = NIMTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(SearchMetrics.ROW_HEIGHT)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NIMAvatar(
            url = hit.item.avatarUrl,
            name = hit.item.displayName,
            colorKey = hit.item.accountId,
            size = SearchMetrics.AVATAR,
        )

        Column(modifier = Modifier.weight(1f)) {
            HighlightText(
                text = hit.title,
                hit = hit.titleHit,
                fontSize = 15.sp,
                color = colors.onSurface,
            )
            if (hit.hasSubtitle) {
                // Subtitles may also carry hit highlighting:
                // When a nickname or account is hit, the title is still a note, and the hit field falls on the subtitle.
                HighlightText(
                    text = hit.subtitle,
                    hit = hit.subtitleHit,
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

/*Group result row: group avatar 40 + group name (highlighted) + number of members*/
@Composable
private fun TeamResultRow(hit: TeamSearchHit, onClick: () -> Unit) {
    val colors = NIMTheme.colors
    val item = hit.item

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(SearchMetrics.ROW_HEIGHT)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NIMAvatar(
            url = item.avatarUrl,
            name = item.name,
            colorKey = item.teamId,
            size = SearchMetrics.AVATAR,
        )

        Column(modifier = Modifier.weight(1f)) {
            HighlightText(
                text = hit.title,
                hit = hit.titleHit,
                fontSize = 15.sp,
                color = colors.onSurface,
            )
            if (item.memberCount > 0) {
                Text(
                    text = pluralStringResource(R.plurals.search_member_count, item.memberCount, item.memberCount),
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Single line of text with hit highlighting.
 *
 * ## Why not use `buildAnnotatedString { withStyle { } }`
 *
 * The effect is the same, but that requires writing 6 lines at the call site. After extracting the components
 * Friend rows/group rows/future history rows can all use the same highlighting method.
 *
 * ⚠️ **The highlight color follows the skin**: The old project was written to death `#337EFF` (dialogue background 3.77:1, not up to standard),
 * Use `colors.searchHighlight` here: light skin `#2563EB`(5.17:1),
 * Warm sand `#2563EB`(4.80:1), dark color `#5B9BFF`(6.71:1), all three sets passed WCAG 4.5:1.
 */
@Composable
private fun HighlightText(
    text: String,
    hit: HitRange?,
    fontSize: TextUnit,
    color: Color,
    maxLines: Int = 1,
) {
    // ⚠️ Must use searchHighlight, cannot use primary:
    // The primary of the three sets of skins in this project are all black/white neutral colors (#111111 / #2A211A / #E9EDEF).
    // Using it as a highlight color means no highlighting (I stepped on this pit when I first implemented it).
    val highlight = NIMTheme.colors.searchHighlight

    val annotated = remember(text, hit, highlight) {
        if (hit == null || hit.endExclusive <= hit.start || hit.endExclusive > text.length) {
            AnnotatedString(text)
        } else {
            buildAnnotatedString {
                append(text)
                addStyle(
                    style = SpanStyle(color = highlight),
                    start = hit.start,
                    end = hit.endExclusive,
                )
            }
        }
    }

    Text(
        text = annotated,
        fontSize = fontSize,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** empty resultplaceholder */
@Composable
private fun EmptyResult() {
    val colors = NIMTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.search_empty_hint),
            fontSize = 16.sp,
            color = colors.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.search_empty_tip),
            fontSize = 14.sp,
            color = colors.onSurfaceVariant,
        )
    }
}

/**
 * Group header (12sp + right optional action + bottom divider).
 *
 * Specifications come from design draft `Section A`:
 * `padding: 8px 0` / `border-bottom: 1px solid #EEF0F6`，
 * Add `padding: 0 12px` to the outer layer to align the title and separator with the row content.
 */
@Composable
private fun GroupHeader(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = NIMTheme.colors

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                fontSize = 12.sp,
                color = colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            trailing?.invoke()
        }
        // Group title line: Design draft `M20 137H382` → Left indent **20dp** (interline is 72dp).
        // The two types of lines have different indentations, which correspond to the level difference of "the title line is further to the left than the interline line".
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = SearchMetrics.GROUP_DIVIDER_INSET)
                .height(1.dp)
                .background(colors.divider),
        )
    }
}

/**
 * search pagesize metrics。
 *
 * All come from the design draft (px in CSS is consistent with the actual visual, and can be used directly as dp).
 */
private object SearchMetrics {
    /** back buttoncircular backgrounddiameter */
    val BACK_SIZE = 44.dp

    /*Universal icon size (back/search box magnifying glass)*/
    val ICON = 24.dp

    /** search boxheight（design draft height:40） */
    val BOX_HEIGHT = 40.dp

    /** search boxhorizontalpadding（design draft padding: 10px 15px） */
    val BOX_PADDING_H = 15.dp

    /*Icon ↔ text spacing in the search box (design draft gap: 12)*/
    val BOX_ICON_GAP = 12.dp

    /*List row height (design draft 64)*/
    val ROW_HEIGHT = 64.dp

    /*In-line avatar diameter (design draft 40)*/
    val AVATAR = 40.dp

    /*Icon diameter of recent search row delete button (design draft 10×10)*/
    val HISTORY_DELETE_SIZE = 10.dp

    /**
 * Clock icon diameter for recent search lines.
     *
 * Design draft 1.svg: outer circle `M40 193 → r=9`, diameter **18dp**.
     */
    val CLOCK_SIZE = 18.dp

    /**
 * Left indent of group title line.
     *
 * Design draft `M20 137H382` → **20dp** (further to the left than the 72 of the interline).
 * Title lines manage "blocks", interline lines manage "lines", and the indentation difference itself is a hierarchy signal.
     */
    val GROUP_DIVIDER_INSET = 20.dp

    /**
 * The left indent of the search result line dividing line.
     *
 * Design draft `M72 170H382...`: The line starts from screen x=72.
 * And our row content starts at x=12 (row padding),
     * thereforeinset = 72 − 12 = **60dp**。
     */
    val ROW_DIVIDER_INSET = 60.dp

    /**
     * clearbuttonicondiameter。
     *
     * design draft `<circle r="7">` → diameter **14dp**。
 * I used a 16dp plain fork before, which was the wrong size and shape.
     */
    val CLEAR_SIZE = 14.dp
}
