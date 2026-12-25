/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.composer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.message.AitMember
import com.netease.yunxin.kit.chatcore.message.AitSearch
import com.netease.yunxin.kit.chatcore.message.AitSearchHit
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.im.chat.R
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.platform.LocalContext
import com.netease.yunxin.kit.im.chat.ui.common.hideSoftKeyboard
import androidx.compose.ui.focus.onFocusChanged

/**
 * Group member selector, used for input box @.
 *
 * ## Source of specifications (compare old projects one by one)
 *
 * | item | value | source |
 * |---|---|---|
 * | Height | **Screen 80%**, bottom aligned | User 2026-12-14 explicit request |
 * | Title bar | 48 height, 16sp bold center, left drop-down arrow | `..._selector_dialog.xml` |
 * | Search box | 32 height, left and right margin 20, 14sp, padding 15 | Same as above |
 * | Member row | Top and bottom padding 10, avatar 42, left margin 20, name space 15 avatar | `..._contact_view_holder.xml` |
 * | Main row | 16sp `#333333` | Same as above |
 * | Subline | 12sp `#999999`, 2dp from main line | Same as above |
 * | Search Highlight | `#337EFF` | `NormalAitContactAdapter.setText` |
 * | @Everyone | Only group owners/admins, hidden when searching | `getItemViewType` |
 *
 * ## Search (line-by-line alignment `NormalAitContactAdapter.filter`)
 *
 * Matches **4 fields**: Remarks → Group Nickname → Username → Account (short circuit, first hit first takes effect).
 * Press `HitType` after hitting to determine the main line/subline and highlight position, see [AitSearch].
 *
 * **"@Everyone" is not displayed when searching** (Old project `showAll && !searching`)——
 * It is a fixed item and should not appear and disappear after being filtered by keywords.
 *
 * ## data
 *
 * `members` is a **full candidate**, loaded from `AitMemberSource` by `ChatViewModel`
 * (excluded self). This component only does filtering and rendering, **does not send requests** (CODE_DESIGN 1.1).
 *
 * @param members full candidates
 * @param onSelect selects members; null means "@Everyone" is selected
 * @param onDismiss close
 * @param canAtAll whether to allow "@everyone"
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AitSelectorSheet(
    members: List<AitMember>,
    onSelect: (AitMember?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    canAtAll: Boolean = false,
    /** Whether the candidate is still loading. Used to distinguish "loading" from "really no one"*/
    loading: Boolean = false,
    /**
     * Scroll to near the bottom and the next page needs to be loaded.
     *
     * Align old project `onScrollStateChanged`: `adapter.itemCount < position + 5`
     * Triggered when `listener.onLoadMore()`.
     */
    onLoadMore: () -> Unit = {},
    /**
     * The search box gets focus.
     *
     * Used to trigger **full load** - the list is paginated, and the user searches for a person on a page that has not yet been loaded.
     * will not be found. Focusing means pulling in the background and producing results while pulling.
     *
     * The old project did not do this (see `knowledge/legacy/group-ait.md`), which is its defect.
     */
    onSearchFocused: () -> Unit = {},
) {
    val colors = NIMTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var keyword by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val context = LocalContext.current

    // ── Scroll to near bottom → Load next page ──
    //
    // Old projects are only judged when `SCROLL_STATE_IDLE` (stop scrolling) to avoid rapid sliding.
    // Trigger multiple requests in a row. The equivalent expression here is "last visible item + 5 >= total number".
    val shouldLoadMore by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && last >= total - 5
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }

    // ── Hide the keyboard when sliding the list ──
    //
    // `if (dx != 0 || dy != 0) hideKeyboard()` in the old project `onScrolled`:
    // The user's swipe indicates that he no longer wants to type, and the keyboard blocking half of the screen is in the way.
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) hideSoftKeyboard(context)
    }

    // Filtering + Highlighting Range: Calculate once to avoid calculating each member row once
    val hits = remember(members, keyword) { AitSearch.filter(members, keyword) }
    val searching = keyword.isNotBlank()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        scrimColor = NIMTheme.DialogScrim,
        modifier = modifier,
        containerColor = colors.background,
        // The old project does not have a drag handle, and there is a drop-down arrow on the left side of the title bar → Remove the default handle
        dragHandle = null,
    ) {
        // ⚠️ The height must be added to the **Content Column** and cannot be added to `ModalBottomSheet(modifier=)`.
        //
        // Reason: The `modifier` of `ModalBottomSheet` acts on the **mask layer Box** inside it,
        // The height of the sheet itself is determined by the anchor point (`SheetValue`) of `sheetState`——
        // `fillMaxHeight` does not participate in sheet measurement at that level and has no effect at all**.
        // The phenomenon is that "it is set to 80%, but the pop-up window is still attached to the bottom according to the height of the content, and it looks like it has not been done."
        //
        // Correct approach: Give the content a fixed height, and the wrapContent of the sheet will increase accordingly.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // 80% screen height (requested by user 2026-12-14)
                .fillMaxHeight(AitSheet.HEIGHT_RATIO),
        ) {
            SheetHeader(onDismiss = onDismiss)

            SearchField(
                keyword = keyword,
                onKeywordChange = { keyword = it },
                onFocused = onSearchFocused,
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
            ) {
                // "@Everyone": Only group owners/admins, and **not displayed when searching**
                if (canAtAll && !searching) {
                    item(key = "__at_all__") {
                        AtAllRow(onClick = { onSelect(null) })
                    }
                }

                items(hits, key = { it.member.accountId }) { hit ->
                    MemberRow(hit = hit, onClick = { onSelect(hit.member) })
                }

                // Empty state: distinguish between "loading" and "really no one"
                //
                // If there is no distinction, users will type @ as soon as they join the group (the cache is still pulling),
                // You will see "No relevant members found" - this is wrong, the person is obviously in the group.
                if (hits.isEmpty() && !loading && (searching || members.isNotEmpty())) {
                    item(key = "__empty__") { EmptyState(searching) }
                }
                if (hits.isEmpty() && loading) {
                    item(key = "__loading__") { LoadingState() }
                }
            }
        }
    }
}

/**
 * Title bar: 48 height, left drop-down arrow, center title.
 *
 * The arrows in the old project layout do not have gravity and are attached to the left by default;
 * Use `gravity=center` to fill the entire line and center the title.
 */
@Composable
private fun SheetHeader(onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(AitSheet.HEADER_HEIGHT),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.ait_picker_title),
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = NIMTheme.colors.onSurface,
        )
        // Use `arrowRight` to rotate 90° downwards. The existing icon set does not have a down arrow,
        // Rotating and reusing is more cost-effective than adding a new icon that is only used once.
        Icon(
            imageVector = NIMTheme.icons.arrowRight.resolve(),
            contentDescription = stringResource(R.string.ait_picker_close),
            tint = NIMTheme.colors.onSurface,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = AitSheet.HEADER_ARROW_INSET)
                .size(AitSheet.HEADER_ARROW_SIZE)
                .rotate(90f)
                .clip(CircleShape)
                .clickable(onClick = onDismiss),
        )
    }
}

/** Search box: 32 height, left and right 20, 14sp, padding 15*/
@Composable
private fun SearchField(
    keyword: String,
    onKeywordChange: (String) -> Unit,
    onFocused: () -> Unit = {},
) {
    val colors = NIMTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AitSheet.SEARCH_MARGIN_H)
            .height(AitSheet.SEARCH_HEIGHT)
            .clip(RoundedCornerShape(AitSheet.SEARCH_CORNER))
            .background(colors.surfaceVariant)
            .padding(horizontal = AitSheet.SEARCH_PADDING_H),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = NIMTheme.icons.search.resolve(),
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(AitSheet.SEARCH_ICON_SIZE),
        )
        Spacer(Modifier.width(AitSheet.SEARCH_ICON_GAP))
        Box(modifier = Modifier.weight(1f)) {
            if (keyword.isEmpty()) {
                Text(
                    text = stringResource(R.string.ait_picker_search_hint),
                    fontSize = 14.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = keyword,
                onValueChange = onKeywordChange,
                textStyle = TextStyle(fontSize = 14.sp, color = colors.onSurface),
                maxLines = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    // Focusing triggers full loading (only triggered once, guaranteed by the upper layer to be idempotent)
                    .onFocusChanged { state ->
                        if (state.isFocused) onFocused()
                    },
            )
        }
        // Display the clear key when there is content (old project `ivClear`)
        if (keyword.isNotEmpty()) {
            Icon(
                imageVector = NIMTheme.icons.clearInput.resolve(),
                contentDescription = stringResource(R.string.ait_picker_clear),
                tint = colors.onSurfaceVariant,
                modifier = Modifier
                    .size(AitSheet.SEARCH_ICON_SIZE)
                    .clickable { onKeywordChange("") },
            )
        }
    }
}

/**
 * "@Everyone" OK.
 *
 * The icon uses the old project `ic_team_all` (42dp blue background and white image),
 * The same size as the member row avatars, visually arranged in a neat row.
 */
@Composable
private fun AtAllRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(
                start = AitSheet.ROW_PADDING_START,
                end = AitSheet.ROW_PADDING_END,
                top = AitSheet.ROW_PADDING_V,
                bottom = AitSheet.ROW_PADDING_V,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.nim_ic_at_all),
            contentDescription = null,
            // Unspecified = Use the fill color that comes with the vector image (white on blue background), do not color it
            tint = Color.Unspecified,
            modifier = Modifier
                .size(AitSheet.AVATAR_SIZE)
                .clip(CircleShape),
        )
        Spacer(Modifier.width(AitSheet.ROW_NAME_GAP))
        Text(
            text = stringResource(R.string.ait_picker_all_label),
            fontSize = AitSheet.ROW_TITLE_SIZE,
            color = NIMTheme.colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Member row: avatar 42 + main row 16sp + (optional) secondary row 12sp.
 *
 * The subline only appears when "the hit field is not the main display field".
 * For example, if you search for a person with notes by real name: the main line displays the notes, and the sub-line displays the real name and highlights it.
 */
@Composable
private fun MemberRow(hit: AitSearchHit, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(
                start = AitSheet.ROW_PADDING_START,
                end = AitSheet.ROW_PADDING_END,
                top = AitSheet.ROW_PADDING_V,
                bottom = AitSheet.ROW_PADDING_V,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NIMAvatar(
            url = hit.member.avatarUrl,
            name = hit.member.displayName,
            colorKey = hit.member.accountId,
            size = AitSheet.AVATAR_SIZE,
            modifier = Modifier.clip(CircleShape),
        )
        Spacer(Modifier.width(AitSheet.ROW_NAME_GAP))
        Column(modifier = Modifier.weight(1f)) {
            HighlightedText(
                text = hit.primary,
                hit = hit.primaryHit,
                fontSize = AitSheet.ROW_TITLE_SIZE,
                color = NIMTheme.colors.onSurface,
            )
            if (hit.secondary.isNotBlank()) {
                Spacer(Modifier.height(AitSheet.ROW_SUB_GAP))
                HighlightedText(
                    text = hit.secondary,
                    hit = hit.secondaryHit,
                    fontSize = AitSheet.ROW_SUB_SIZE,
                    color = NIMTheme.colors.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * A piece of text where the [hit] interval is highlighted in brand blue.
 *
 * Align old project `HitHighlightTextView.setHitText(text, start, end, color_337eff)`.
 *
 * ## Why use `AnnotatedString` instead of splicing multiple Texts
 *
 * Splicing will destroy typesetting (kerning and line breaks between two paragraphs of text are calculated as independent Text).
 * `AnnotatedString` changes the style in the same text flow, and the layout is exactly the same as that of ordinary Text.
 */
@Composable
private fun HighlightedText(
    text: String,
    hit: IntRange?,
    fontSize: TextUnit,
    color: Color,
) {
    val annotated: AnnotatedString = remember(text, hit) {
        if (hit == null) {
            AnnotatedString(text)
        } else {
            buildAnnotatedString {
                append(text)
                // Cross-border protection: data may be out of sync, and `addStyle` will directly throw an exception if it crosses the boundary.
                val start = hit.first.coerceIn(0, text.length)
                val end = (hit.last + 1).coerceIn(start, text.length)
                if (start < end) {
                    addStyle(SpanStyle(color = AitSheet.HIGHLIGHT_COLOR), start, end)
                }
            }
        }
    }
    Text(
        text = annotated,
        fontSize = fontSize,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** loading*/
@Composable
private fun LoadingState() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = AitSheet.EMPTY_TOP),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.ait_picker_loading),
            fontSize = 14.sp,
            color = NIMTheme.colors.onSurfaceVariant,
        )
    }
}

/**
 * Empty state.
 *
 * @param searching true = No results found; false = The group member list is empty (abnormal situation)
 */
@Composable
private fun EmptyState(searching: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = AitSheet.EMPTY_TOP),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = NIMTheme.icons.search.resolve(),
            contentDescription = null,
            tint = NIMTheme.colors.onSurfaceVariant,
            modifier = Modifier.size(AitSheet.EMPTY_ICON_SIZE),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(
                if (searching) R.string.ait_picker_empty else R.string.ait_picker_no_member,
            ),
            fontSize = 14.sp,
            color = NIMTheme.colors.onSurfaceVariant,
        )
    }
}

/**
 * Pop-up window size.
 *
 * Except for the height ratio specified by the user, all are from old projects
 * `normal_chat_message_ait_selector_dialog.xml`
 * With `normal_chat_message_ait_contact_view_holder.xml`.
 */
private object AitSheet {
    /**
     * **80%** of screen height (requested by user 2026-12-14).
     *
     * Bottom alignment is the inherent behavior of `ModalBottomSheet` and does not require additional settings.
     */
    const val HEIGHT_RATIO = 0.8f

    val HEADER_HEIGHT = 48.dp
    val HEADER_ARROW_INSET = 20.dp
    val HEADER_ARROW_SIZE = 24.dp

    val SEARCH_MARGIN_H = 20.dp
    val SEARCH_HEIGHT = 32.dp
    val SEARCH_CORNER = 16.dp
    val SEARCH_PADDING_H = 15.dp
    val SEARCH_ICON_SIZE = 16.dp
    val SEARCH_ICON_GAP = 5.dp

    val ROW_PADDING_START = 20.dp
    val ROW_PADDING_END = 20.dp
    val ROW_PADDING_V = 10.dp
    val ROW_NAME_GAP = 15.dp

    val AVATAR_SIZE = 42.dp

    /** Main line font size. ✅Old project `contact_name` textSize=16dp*/
    val ROW_TITLE_SIZE = 16.sp

    /** Subline font size. ✅ Old project `contact_sub_name` textSize=12*/
    val ROW_SUB_SIZE = 12.sp

    /** Spacing between sub-line and main line. ✅ Old project `contact_sub_name` marginTop=2dp*/
    val ROW_SUB_GAP = 2.dp

    /** Search for hit highlight color. ✅ Old project `R.color.color_337eff`*/
    val HIGHLIGHT_COLOR = Color(0xFF337EFF)

    val EMPTY_TOP = 55.dp
    val EMPTY_ICON_SIZE = 60.dp
}
