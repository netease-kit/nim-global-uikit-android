/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.ui.component

import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect

/**
 * An item in the TitleBar "plus sign" pop-up menu.
 *
 * @param label copy (localized)
 * @param icon icon (changes color following the theme)
 * @param onClick clickcallback
 */
data class TitleBarMenuItem(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

/**
 * TitleBar plus sign pop-up menu (refer to the old project `PopItemFactory`).
 *
 * ## Menu items
 *
 * fixedorder：Add Friend → Join Group → New Discussion → New Group。
 *
 * ## UI adjusted according to new project style
 *
 * The old project is `TextView + setCompoundDrawables` (the icon is pressed to the left of the text, and the line height is fixed).
 * Change this to `Row` of Compose:
 * - Rounded corner cards + theme surface color
 * - Each item is 40dp high, the icon is 18dp, and the spacing between text and text is 10dp
 * - Use `typography.body` for text and `onSurface` for color
 * - Use `divider` for the dividing line, which is consistent with the long press menu
 *
 * ## position
 *
 * The anchor point is the root coordinate of the plus button, and the pop-up window is attached below it and aligned to the right (automatically mirrored to the left under RTL).
 * Use `offset { IntOffset }` like the long press menu to position relative to the window.
 *
 * @param anchorBounds The position of the plus button in the window
 * @param items menu items
 * @param onDismiss close callback
 */
@Composable
fun NIMTitleBarMenu(
    anchorBounds: Rect,
    items: List<TitleBarMenuItem>,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
) {
    val colors = NIMTheme.colors
    val typography = NIMTheme.typography
    val density = LocalDensity.current

    var menuSize by remember { mutableStateOf(IntSize.Zero) }

    val gapPx = with(density) { MENU_GAP.roundToPx() }

    // Horizontal: The right edge is aligned to the right edge of the anchor point; under RTL, it is changed to the left edge to align the left edge of the anchor point.
    val isRtl = LocalLayoutDirection.current ==
        LayoutDirection.Rtl
    val x = if (isRtl) {
        anchorBounds.left
    } else {
        anchorBounds.right - menuSize.width
    }
    // Vertical: stick below the anchor point
    val y = anchorBounds.bottom + gapPx

    Box(
        modifier = modifier
            .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
            .onGloballyPositioned { menuSize = it.size }
            .width(MENU_WIDTH)
            // Shadow + Stroke + Rounded Corners: Three layers can be superimposed to "float" above the list.
            //
            // `shadow` is drawn **below** the background, `border` is drawn on the edge, and both must have the same rounded corners.
            // Otherwise, there will be a circle of irregular burrs at the corners.
            .shadow(
                elevation = MENU_ELEVATION,
                shape = MENU_SHAPE,
                clip = false,
            )
            .background(colors.surface, MENU_SHAPE)
            .border(MENU_BORDER_WIDTH, colors.divider, MENU_SHAPE),
    ) {
        Column {
            items.forEachIndexed { index, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MENU_ITEM_HEIGHT)
                        .clickable {
                            item.onClick()
                            onDismiss()
                        }
                        .padding(horizontal = MENU_PADDING_H),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MENU_ICON_GAP),
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = colors.onSurface,
                        modifier = Modifier.size(MENU_ICON_SIZE),
                    )
                    Text(
                        text = item.label,
                        // The floating menu is not the main text, so use 14sp (one step smaller than the body’s 16sp).
                        // Using body will make it appear as heavy as the main text of the list, and the floating layer will lose the lightness of hierarchy.
                        style = typography.body.copy(fontSize = MENU_TEXT_SIZE),
                        color = colors.onSurface,
                        maxLines = 1,
                    )
                }

                if (index != items.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = MENU_PADDING_H + MENU_ICON_SIZE + MENU_ICON_GAP, end = MENU_PADDING_H)
                            .height(0.5.dp)
                            .background(colors.divider),
                    )
                }
            }
        }
    }
}

/*Spacing between menu and anchor*/
private val MENU_GAP = 6.dp

/*The menu has a fixed width to prevent the width of different items from jumping and to display long copy in its entirety.*/
private val MENU_WIDTH = 180.dp

/*Single item height (40dp is more compact than the previous 44dp, and is still a clickable safe area)*/
private val MENU_ITEM_HEIGHT = 40.dp

/*Menu left and right padding*/
private val MENU_PADDING_H = 12.dp

/** iconsize */
private val MENU_ICON_SIZE = 18.dp

/*Spacing between icon and text*/
private val MENU_ICON_GAP = 10.dp

/*Menu text font size. The floating menu is one level smaller than the main text to maintain a lightweight feel*/
private val MENU_TEXT_SIZE = 14.sp

/** cardcorner radius */
private val MENU_SHAPE = RoundedCornerShape(12.dp)

/*Shadow height (enough to see "floating", but not as heavy as a dialog box)*/
private val MENU_ELEVATION = 8.dp

/*Stroke width (give a solid line outside the shadow to make it clearer in dark colors)*/
private val MENU_BORDER_WIDTH = 0.5.dp
