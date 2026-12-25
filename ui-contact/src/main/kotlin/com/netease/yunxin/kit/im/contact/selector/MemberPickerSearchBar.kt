/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.contact.R
import com.netease.yunxin.kit.chatcore.ui.component.NIMSearchClearButton

/**
 * Selector search box.
 *
 * Specifications (design draft `214:6177`): height 40, rounded corners 20, bottom `#F0F2F5`,
 * Padding 15, icon 24, spacing between icon and text 12, text 13sp.
 *
 * It is visually consistent with the search box on the group member list page, but does not reuse that component:
 * It belongs to the ui-chat module, and cross-module reuse will make ui-contact reversely dependent on ui-chat.
 * The size constants on both sides take their values ​​from the same design draft.
 */
@Composable
fun MemberPickerSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NIMTheme.colors

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = MemberPickerMetrics.SEARCH_WRAP_PADDING,
                end = MemberPickerMetrics.SEARCH_WRAP_PADDING,
                top = MemberPickerMetrics.SEARCH_WRAP_PADDING,
                bottom = 0.dp,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(MemberPickerMetrics.SEARCH_HEIGHT)
                .clip(RoundedCornerShape(MemberPickerMetrics.SEARCH_RADIUS))
                .background(colors.surfaceVariant)
                .padding(horizontal = MemberPickerMetrics.SEARCH_INNER_INSET),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = NIMTheme.icons.search.resolve(),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(MemberPickerMetrics.SEARCH_ICON_SIZE),
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = MemberPickerMetrics.SEARCH_ICON_GAP),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.member_picker_search_hint),
                        fontSize = MemberPickerMetrics.SEARCH_TEXT_SIZE,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    textStyle = TextStyle(
                        fontSize = MemberPickerMetrics.SEARCH_TEXT_SIZE,
                        color = colors.onSurface,
                    ),
                    singleLine = true,
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Search,
                    ),
                    keyboardActions = KeyboardActions(
                        // guard:allow local real-time filtering, no additional action is required by pressing the search key
                        onSearch = {},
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
