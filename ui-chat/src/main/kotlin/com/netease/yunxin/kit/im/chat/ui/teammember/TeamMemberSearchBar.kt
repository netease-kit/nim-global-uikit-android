/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teammember

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.chat.R
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.chatcore.ui.component.NIMSearchClearButton

/**
 * Group member search box.
 *
 * Specifications (design draft `214:5705`): height 40, rounded corners 20, bottom `#F0F2F5`,
 * Padding 15, icon 24, icon and text spacing 12, text 13sp.
 *
 * ## Why use BasicTextField instead of OutlinedTextField
 *
 * Here is the **borderless capsule**, `OutlinedTextField` comes with stroke and internal padding,
 * If you want to restore the design draft, you must turn it off all the way (`colors` fully transparent, `shape` overlay, `contentPadding` reset to zero),
 * On the contrary, it is more convoluted. BasicTextField draws our own container directly for more control.
 *
 * (The editing pop-up window of the group settings page uses OutlinedTextField because it requires a border.
 * And requires `editable` accessibility semantics - that's a different scenario, not to be confused with. )
 */
@Composable
fun TeamMemberSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onFocus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NIMTheme.colors
    val textStyle = TextStyle(
        fontSize = TeamMemberMetrics.SEARCH_TEXT_SIZE,
        color = colors.onSurface,
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            // The outer layer 12 and the inner distance are from the design draft `214:5704` padding=12
            .padding(TeamMemberMetrics.SEARCH_WRAP_PADDING),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(TeamMemberMetrics.SEARCH_HEIGHT)
                .clip(RoundedCornerShape(TeamMemberMetrics.SEARCH_RADIUS))
                .background(colors.surfaceVariant)
                .padding(horizontal = TeamMemberMetrics.SEARCH_INNER_INSET),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = NIMTheme.icons.search.resolve(),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(TeamMemberMetrics.SEARCH_ICON_SIZE),
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = TeamMemberMetrics.SEARCH_ICON_GAP),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.team_member_search_hint),
                        fontSize = TeamMemberMetrics.SEARCH_TEXT_SIZE,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    textStyle = textStyle,
                    singleLine = true,
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Search,
                    ),
                    keyboardActions = KeyboardActions(
                        // guard:allow search is filtered as input (runs every time onValueChange), no additional action is required when pressing the search key
                        onSearch = {},
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) onFocus() },
                )
            }

            if (query.isNotEmpty()) {
                NIMSearchClearButton(onClick = { onQueryChange("") })
            }
        }
    }
}
