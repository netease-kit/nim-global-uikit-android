/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.ui.component

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape

/**
 * bottom Tab Bar。
 *
 * Specifications (design draft `.tabbar`):
 * - Total height 102, including 54 upper content and 34 lower Home Indicator area
 * - horizontal padding 20，content areavertical padding 16 / 22
 * - Per Tab: Vertically centered, 28 icons + 10 tabs, rounded capsule selection block
 * - Selected state: `tabSelected` background + `onSurface` content; unselected: transparent background + `onSurfaceVariant`
 *
 * ## Red Dot (2026-12-10 user added)
 *
 * - "Conversation" Tab: Display a red dot when there are unread messages
 * - "Contact Book" Tab: Display a red dot when there is a verification message
 *
 * The red dot is drawn in the upper right corner of the icon, **without a number** - the unread number is already on the conversation list item,
 * Hanging numbers on the Tab will be repeated and take up space.
 *
 * ⚠️ There was a page of comments that said "v4 cropping: no red dots on the bottom tab".
 * That is to mistake "the design draft is not drawn" for "the function has been cut". Check v4 checklist
 * Confirmed after "Feature Removed": The ones that were axed were "Chat Page New Message Badge" and
 * "Session rating unread corner mark", **The red dot at the bottom of the Tab has never been included in the cropping item**.
 */
@Composable
fun RootTabBar(
    items: List<TabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NIMTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface),
    ) {
        // Icon + label area (fixed 54, actual test in design draft)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 20.dp, vertical = 0.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                TabButton(
                    item = item,
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Bottom safe area: Use system navigation bar inset instead of hard-coding 34dp.
        //
        // The 34 in the design draft is the height of the iPhone gesture bar, which is different among Android models (three-button navigation is about 48,
        // Full screen gestures approx. 24). Writing to death will cause too much white space on small screens and remain blocked on large screens.
        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
    }
}

/**
 * Single Tab.
 */
@Composable
private fun TabButton(
    item: TabItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NIMTheme.colors
    val interaction = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .height(54.dp)
            .background(
                color = if (selected) colors.tabSelected else Color.Transparent,
                // Design draft `.tab` uses `border-radius: var(--r-full)` (capsule),
                // Not CircleShape - Circle will pull the "short and wide" Tab into an ellipse/circle.
                shape = NIMTheme.shapes.pill,
            )
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(horizontal = spacing8, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Hang a red dot in the upper right corner of the icon: stack it with Box, and position the red dot in the upper right corner of the icon
        Box {
            NIMIcon(
                imageVector = item.icon,
                contentDescription = item.label,
                tint = if (selected) colors.onSurface else colors.onSurfaceVariant,
                size = NIMTheme.spacing.tabIconSize,
            )
            if (item.showDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        // Upper right offset: Let the red dot press against the icon border instead of squeezing outside
                        .offset(x = DOT_OFFSET_X, y = -DOT_OFFSET_Y)
                        .size(DOT_SIZE)
                        .background(colors.error, CircleShape),
                )
            }
        }
        Text(
            text = item.label,
            style = NIMTheme.typography.tabLabel,
            color = if (selected) colors.onSurface else colors.onSurfaceVariant,
        )
    }
}

private val spacing8 = 8.dp

/**
 * Tab item definition.
 *
 * @param showDot Whether to display red dots (**without numbers**).
 *   conversation tab checks「whether there isunread」，contacts tab checks「whether there isverification messages」。
 */
data class TabItem(
    val label: String,
    val icon: ImageVector,
    val showDot: Boolean = false,
)

/*Red dot diameter. Choose 8dp: bold enough without covering up the icon.*/
private val DOT_SIZE = 8.dp

/**
 * Red dot offset.
 *
 * The icon is 28dp wrapped in a Box, and the red dot is 8dp aligned to TopEnd.
 * Push 1dp outward and 2dp upward so that the red dot is right on the visual edge of the upper right corner of the icon.
 */
private val DOT_OFFSET_X = 1.dp
private val DOT_OFFSET_Y = 2.dp
