/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.ui.component

import androidx.compose.runtime.Composable
import com.netease.yunxin.kit.chatcore.ui.component.NIMSecondaryNavBar
import androidx.compose.ui.Modifier

/**
 * Secondary page header bar (with return + title).
 *
 * ## This is just a shell
 *
 * The real implementation is in chatcore’s [NIMSecondaryNavBar].
 *
 * Why keep this function: There are already multiple pages in the demo (appearance/language/personal information) that have been using it.
 * Keeping the entry with the same name can avoid changing a bunch of files at once.
 *
 * ⚠️ **Don’t add any style logic here**. Before, I wrote a set of header bars for demo and ui-contact respectively.
 * As a result, the left margin and title alignment of the return buttons on both sides are different. Any visual adjustments will be changed
 * The one implemented in chatcore.
 *
 * @param centerTitle Whether the title is horizontally centered on the entire header bar (default true, **do not pass false**)
 */
@Composable
fun SecondaryNavBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    centerTitle: Boolean = true,
) {
    NIMSecondaryNavBar(
        title = title,
        onBack = onBack,
        modifier = modifier,
        centerTitle = centerTitle,
    )
}
