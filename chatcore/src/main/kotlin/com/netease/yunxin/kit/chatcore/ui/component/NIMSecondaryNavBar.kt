/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

/**
 * Globally unified secondary page header bar (with return + title).**All secondary pages must use this**.
 *
 * ## Why put it in chatcore
 *
 * Before, I wrote a set of demo and ui-contact respectively. As a result, the left margin of the return button on both sides,
 * The title alignment is different.The header bar is the skeleton that users will see on every secondary page.
 * Inconsistencies make the entire application look cobbled together.Placed on a neutral base, no one can write a copy.
 *
 * ## The difference with the root page header bar
 *
 * | | Root page (Tab page) | Second-level page (this component) |
 * | --- | --- | --- |
 * | Title font size | 32sp / SemiBold | **16sp / SemiBold** |
 * | Back button | None | Yes (mirror under RTL) |
 * | Height | 56 | 56 |
 *
 * ## Title alignment: uniformly centered
 *
 * Default [centerTitle] = true, **all secondary page titles are horizontally centered on the entire header bar**.
 *
 * I once distinguished between "list-type left-aligned / detail-type centered", but in actual testing, different pages at the same level
 * The title position is inconsistent and will jump significantly when switching pages.After unified and centered, the sense of hierarchy is consistent.
 * And the position of the return arrow is also stable.
 *
 * Keep the [centerTitle] parameter just in case a page needs to be left aligned in the future.
 * **Do not pass false for new pages**.
 *
 * @param title title copy
 * @param onBack return callback
 * @param centerTitle Whether the title is horizontally centered on the entire header bar
 * @param transparent Whether the background is transparent.The header of the group settings page is a blurred background image (design draft `.hero`
 *   Spread 260px from y=0), the header bar needs to reveal the image below; the default is false, and other pages will not be affected.
 * @param content Right action area (optional).There is a `acts` container on the right side of the design draft `.tbar`.
 *   The group settings page puts a 36×36 "More" button.It is empty by default and other pages will not be affected.
 */
@Composable
fun NIMSecondaryNavBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    centerTitle: Boolean = true,
    transparent: Boolean = false,
    /**
     * Action area on the right.
     *
     * ## Why use @Suppress instead of renaming it to content
     *
     * Compose lint `ComposableLambdaParameterNaming` requires unique
     * The composable lambda parameter is called `content`.There is really only one lambda here,
     * So lint will report an error.
     *
     * But the reasons for not changing the name:
     * 1. Semantically it is an "action area" rather than a "content area". It is more accurate to call it actions.
     * 2. The caller already uses `actions = { ... }`. Changing the name will also change the business code.
     *
     * Using local `@Suppress` to precisely suppress this area is much safer than turning off the entire rule globally——
     * Other Composables will still be checked if written incorrectly.
     */
    @Suppress("ComposableLambdaParameterNaming")
    actions: @Composable RowScope.() -> Unit = {},
    /**
     * Left and right inner spacing.The default theme is `spacing.navBarPaddingH`.
     *
     * ## Why is this parameter needed (User 2026-12-11 Article 3)
     *
     * > "The distance between the return button and the left margin of the group settings page is uniformly set to the same left margin as the item below**"
     *
     * The item set by the group uses `TeamSettingMetrics.CONTENT_INSET`.
     * The header uses the theme's `navBarPaddingH` - both happen to be 20dp.
     *
     * It happens that equality does not count as unity: if anyone changes one in the future, the other will not follow suit.
     * The return button will be staggered with the item below.Let the caller pass in the same constant,
     * It's the **structural** alignment.
     */
    paddingH: Dp = NIMTheme.spacing.navBarPaddingH,
) {
    val colors = NIMTheme.colors
    val spacing = NIMTheme.spacing
    val barBackground = if (transparent) Color.Transparent else colors.surface

    if (centerTitle) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(spacing.navBarHeight)
                .background(barBackground),
        ) {
            // The return button is attached to the start side (RTL automatic mirroring)
            BackButton(
                onBack = onBack,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = paddingH),
            )

            // The title is centered horizontally across the entire header column.
            // Leave "padding + icon width" on the left and right sides to prevent long titles from pressing on the return button.
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(
                        start = paddingH + spacing.iconSize,
                        end = paddingH + spacing.iconSize,
                    ),
            )

            // The right action area is attached to the end side.Wrap it with Row to facilitate placing multiple actions in the future.
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = paddingH),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
        return
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(spacing.navBarHeight)
            .background(barBackground)
            .padding(horizontal = paddingH),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        BackButton(onBack = onBack)

        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Return button: 40 round bottom clickable area, icon 24 */
@Composable
private fun BackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = NIMTheme.colors
    val spacing = NIMTheme.spacing

    Box(
        modifier = modifier
            .size(spacing.touchTargetSize)
            .clickable(onClick = onBack),
        contentAlignment = Alignment.Center,
    ) {
        // The return arrow is an icon with directional semantics and must be flipped horizontally under RTL.
        // Otherwise, Arabic users will see arrows pointing in the wrong direction in a right-aligned interface.
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        Icon(
            imageVector = NIMTheme.icons.back.resolve(),
            contentDescription = null,
            tint = colors.onSurface,
            modifier = Modifier
                .size(spacing.iconSize)
                .then(
                    if (isRtl) Modifier.scale(scaleX = -1f, scaleY = 1f) else Modifier,
                ),
        )
    }
}
