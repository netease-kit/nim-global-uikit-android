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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.chatcore.ui.component.NIMListEmpty
import com.netease.yunxin.kit.chatcore.ui.component.NIMSearchClearButton
import com.netease.yunxin.kit.chatcore.ui.component.NIMSecondaryNavBar
import com.netease.yunxin.kit.im.contact.R

/**
 * Search pages for groups/users by id.
 *
 * ## Two pages share one implementation
 *
 * In user requirements, the structures of "group search page" and "user search page" are exactly the same.
 * Only the title, placeholder copy, query interface, and jump target are different.
 * Use [IdSearchKind] to distinguish to avoid duplicating two copies of 90% identical code.
 *
 * ## Design draft
 *
 * Ardot `214:3605` (Search Group): Header 60 + Search Box 40 + Results Row 64.
 *
 * @param kind Search groups or people?
 * @param onBack return
 * @param onOpenResult Clicked on the result row (group → group business card, user → user information)
 */
@Composable
fun IdSearchScreen(
    kind: IdSearchKind,
    onBack: () -> Unit,
    onOpenResult: (IdSearchResult) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: IdSearchViewModel = viewModel(
        key = "id_search_$kind",
        factory = idSearchViewModelFactory(kind),
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NIMTheme.colors.surface),
    ) {
        NIMSecondaryNavBar(
            title = stringResource(kind.titleRes),
            onBack = onBack,
        )

        IdSearchBar(
            query = query,
            placeholder = stringResource(kind.hintRes),
            onQueryChange = viewModel::onInputChange,
            onSearch = viewModel::search,
        )

        when (val current = state) {
            // Haven't searched yet: nothing is displayed (different from "Searched but no results")
            IdSearchState.Idle -> Unit

            IdSearchState.Searching -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 40.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.dp,
                    color = NIMTheme.colors.primary,
                )
            }

            // User 2026-12-09 Decision: If the search cannot be found, an empty prompt should be displayed, and it cannot be blank.
            IdSearchState.Empty -> NIMListEmpty(
                message = stringResource(R.string.id_search_empty),
            )

            is IdSearchState.Failed -> NIMListEmpty(
                message = stringResource(R.string.id_search_failed),
            )

            is IdSearchState.Found -> IdSearchFoundRow(
                result = current.result,
                kind = kind,
                onOpenResult = onOpenResult,
                onAddFriend = viewModel::addFriend,
            )
        }
    }
}

/**
 * Search results row + action button on the right (user: Add Friend; group: Request).
 *
 * Split into independent Composable: avoid adding a layer of when branch nesting to IdSearchScreen.
 */
@Composable
private fun IdSearchFoundRow(
    result: IdSearchResult,
    kind: IdSearchKind,
    onOpenResult: (IdSearchResult) -> Unit,
    onAddFriend: (String, (Boolean) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val addFriendClick: (() -> Unit)? = if (kind == IdSearchKind.USER && result.canAddFriend) {
        {
            onAddFriend(result.id) { ok ->
                toast(
                    context,
                    ok,
                    R.string.user_card_add_friend_sent,
                    R.string.user_card_add_friend_failed,
                )
            }
        }
    } else {
        null
    }
    // Group search results: Request is displayed on the right when not in the group (click to enter the group information page); not displayed when already in the group.
    val requestClick: (() -> Unit)? = if (kind == IdSearchKind.GROUP && !result.joined) {
        { onOpenResult(result) }
    } else {
        null
    }
    IdSearchResultRow(
        result = result,
        kind = kind,
        onClick = { onOpenResult(result) },
        onAddFriend = addFriendClick,
        onRequest = requestClick,
    )
}

/**Search box. The specifications are the same as the design draft `214:3620`: height 40, rounded corner 20, bottom `#F0F2F5`, inner distance 15. */
@Composable
private fun IdSearchBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
) {
    val colors = NIMTheme.colors

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surfaceVariant)
                .padding(horizontal = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = NIMTheme.icons.search.resolve(),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 13.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    textStyle = TextStyle(
                        fontSize = 13.sp,
                        color = colors.onSurface,
                    ),
                    singleLine = true,
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Search,
                    ),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                NIMSearchClearButton(onClick = { onQueryChange("") })
            }
        }
    }
}

/** Result row. Design draft `214:3618`: height 64, padding 12, gap 12, avatar 40. */
@Composable
private fun IdSearchResultRow(
    result: IdSearchResult,
    kind: IdSearchKind,
    onClick: () -> Unit,
    onAddFriend: (() -> Unit)? = null,
    onRequest: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NIMAvatar(
            url = result.avatarUrl,
            name = result.displayName,
            colorKey = result.id,
            size = 40.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = result.displayName,
                fontSize = 16.sp,
                color = NIMTheme.colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // Subtitle line: The group displays `Group ID: XXXX`, and the user displays the mobile phone number (if it is empty, there is no subtitle).
            val subtitle = when (kind) {
                IdSearchKind.GROUP -> stringResource(R.string.id_search_group_id, result.id)
                IdSearchKind.USER -> result.mobile
            }
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = NIMTheme.colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onAddFriend != null) {
            Spacer(Modifier.width(12.dp))
            SearchResultAddFriendButton(onClick = onAddFriend)
        }
        if (onRequest != null) {
            Spacer(Modifier.width(12.dp))
            SearchResultRequestButton(onClick = onRequest)
        }
    }
}

/**
 * Add Friend button to the right of the search results row (Figma Frame 423).
 *
 * Fixed 100×31, capsule rounded corners; left and right padding 12, top and bottom padding 4; content horizontally/vertically centered; only text.
 */
@Composable
private fun SearchResultAddFriendButton(onClick: () -> Unit) {
    SearchResultActionButton(text = stringResource(R.string.user_card_add_friend), onClick = onClick)
}

/**
 * Request button on the right side of the group search results row (requested by user 2026-12-23).
 *
 * Same specifications as Add Friend (100×31 capsule main color button), click to enter the group information page.
 */
@Composable
private fun SearchResultRequestButton(onClick: () -> Unit) {
    SearchResultActionButton(text = stringResource(R.string.id_search_request), onClick = onClick)
}

@Composable
private fun SearchResultActionButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(100.dp)
            .height(31.dp)
            .clip(RoundedCornerShape(9999.dp))
            .background(NIMTheme.colors.primary)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            color = NIMTheme.colors.onPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Title copy. Design draft `214:3637` The original text is `Search Group`. */
private val IdSearchKind.titleRes: Int
    get() = when (this) {
        IdSearchKind.GROUP -> R.string.id_search_title_group
        IdSearchKind.USER -> R.string.id_search_title_user
    }

/**Search box placeholder. */
private val IdSearchKind.hintRes: Int
    get() = when (this) {
        IdSearchKind.GROUP -> R.string.id_search_hint_group
        IdSearchKind.USER -> R.string.id_search_hint_user
    }

@Composable
private fun idSearchViewModelFactory(kind: IdSearchKind): ViewModelProvider.Factory =
    remember(kind) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                IdSearchViewModel(kind) as T
        }
    }
