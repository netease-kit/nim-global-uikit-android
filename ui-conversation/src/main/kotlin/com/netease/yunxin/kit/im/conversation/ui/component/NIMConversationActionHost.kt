/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import kotlin.math.roundToInt

/**
 * "Mask + Menu" host during long press session.
 *
 * The masking layer covers the entire screen and digs holes in the long-pressed row, and the menu is displayed below or above the row position.
 */
@Composable
fun NIMConversationActionHost(
    state: ConversationActionState?,
    onDismiss: () -> Unit,
) {
    if (state == null) return

    val density = LocalDensity.current
    val scrimColor = NIMTheme.colors.scrim
    var hostSize by remember { mutableStateOf(IntSize.Zero) }
    var menuSize by remember { mutableStateOf(IntSize.Zero) }
    val gapPx = with(density) { MENU_GAP.toPx() }
    val anchor = state.anchorBounds

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { hostSize = it.size },
    ) {
        NIMScrimHole(
            holeBounds = anchor,
            scrimColor = scrimColor,
            onDismiss = onDismiss,
        )

        val menuWidthPx = with(density) { MENU_WIDTH.toPx() }
        val safeMenuWidthPx = minOf(menuWidthPx, hostSize.width.toFloat()).coerceAtLeast(0f)
        val x = ((hostSize.width - safeMenuWidthPx) / 2f)
            .coerceIn(0f, (hostSize.width - safeMenuWidthPx).coerceAtLeast(0f))
        val y = resolveMenuTop(
            anchor = anchor,
            menuHeight = menuSize.height,
            containerHeight = hostSize.height,
            gap = gapPx,
        )

        Box(
            modifier = Modifier
                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                .onGloballyPositioned { menuSize = it.size },
        ) {
            NIMConversationActionMenu(
                items = state.items.map { item ->
                    item.copy(
                        onClick = {
                            // Close the menu first and then execute the callback: deleting the confirmation pop-up layer will reuse the same full-screen floating layer slot.
                            onDismiss()
                            item.onClick()
                        },
                    )
                },
                modifier = Modifier.widthInSafe(hostSize.width.toFloat(), density),
            )
        }
    }
}

/**
 * Menu vertical position: Priority is placed below the long-pressed row, and if there is insufficient space below, it will be flipped to the top.
 */
private fun resolveMenuTop(
    anchor: Rect,
    menuHeight: Int,
    containerHeight: Int,
    gap: Float,
): Float {
    if (menuHeight <= 0 || containerHeight <= 0) return anchor.bottom + gap

    val belowTop = anchor.bottom + gap
    val spaceBelow = containerHeight - belowTop
    val spaceAbove = anchor.top - gap

    return when {
        spaceBelow >= menuHeight -> belowTop
        spaceAbove >= menuHeight -> anchor.top - gap - menuHeight
        spaceBelow >= spaceAbove ->
            (containerHeight - menuHeight).toFloat().coerceAtLeast(0f)
        else -> gap
    }
}

private fun Modifier.widthInSafe(
    containerWidthPx: Float,
    density: Density,
): Modifier = if (containerWidthPx > 0f) {
    val maxDp = with(density) { containerWidthPx.toDp() }
    this.then(Modifier.widthIn(max = maxDp))
} else {
    this
}

private val MENU_GAP: Dp = 8.dp

/*The width of the menu is positioned horizontally and the left side of the original pop-up window is left blank.*/
private val MENU_WIDTH: Dp = 331.dp

/**
 * Menu state when long pressing session.
 *
 * @param anchorBounds The root coordinates of the long-pressed row, used for digging holes and menu positioning
 * @param items menu items
 */
data class ConversationActionState(
    val anchorBounds: Rect,
    val items: List<ConversationActionItem>,
)
