/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.ui.component

import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier

/**
 * Disconnection prompt bar.
 *
 * ## Source of specifications (`errorTv` of old project `conversation_fragment.xml`)
 *
 * | Item | Old Project Value |
 * | --- | --- |
 * | height | 36dp |
 * | Background | `#FEE3E6` (`color_conversation_network_error_bg`) |
 * | Text color | `#FC596A` (`color_conversation_network_error_text`) |
 * | Font size | 14dp |
 * | Align | Center |
 *
 * ## Why not use theme color
 *
 * These two color values ​​of the old project are fixed values dedicated to the disconnection prompt and do not change with the skin.
 * Disconnection is an abnormal state that requires attention. If it follows the skin (for example, the warm sand turns beige under the skin),
 * It loses its warning effect.Deliberately not going to `NIMTheme.colors` here.
 *
 * In dark mode, the contrast between these two values is low, but the old project did not do dark adaptation;
 * Prioritize consistency and add it separately later if necessary.
 */
@Composable
fun NetworkErrorBar(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(NETWORK_BAR_HEIGHT)
            .background(NIMTheme.colors.blockSurface),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.nim_network_error),
            modifier = Modifier.padding(horizontal = 16.dp),
            fontSize = 14.sp,
            color = NIMTheme.colors.blockContent,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/** Prompt bar height, align to old project `android:layout_height="36dp"` */
private val NETWORK_BAR_HEIGHT = 36.dp

/*
 * The color of the network speed/connection prompt bar is **not hard-coded**:
 * Originally, we took `#fee3e6` / `#fc596a` from the old project, which had a fixed light red background and red letters.
 * It will be dazzlingly white under dark skin.
 *
 * Use the pair of semantic colors `blockSurface` (error base) + `blockContent` (error text) instead.
 * The three sets of skins are individually defined, and the dark colors will automatically become darker.
 */
