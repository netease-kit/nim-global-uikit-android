/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import com.netease.yunxin.kit.chatcore.message.NIMessage
import com.netease.yunxin.kit.im.chat.ui.list.MessageRow
import com.netease.yunxin.kit.im.chat.ui.menu.ReactionDetailPanel
import com.netease.yunxin.kit.im.chat.ui.menu.LongPressMenu
import com.netease.yunxin.kit.im.chat.ui.menu.accumulateEmojiShiftDown
import com.netease.yunxin.kit.im.chat.ui.menu.reactionBarTopMinForPanel
import com.netease.yunxin.kit.im.chat.ui.menu.reactionPanelTop
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Long press menu + expanded expression panel.
 *
 * ## Why put these two pieces together?
 *
 * They share the same "action object" (the message that was long pressed), and **must be closed together**:
 * If the emoticon panel is still open when closing the menu, the expanded state will be directly displayed next time the user presses and hold it, which will confuse the user.
 * Put it in a Composable, "closed together" is guaranteed by the structure, and does not rely on two call points to remember to synchronize.
 *
 * ## Why does the menu need to redraw the message on the floating layer?
 *
 * Below the menu is a **pure white mask** (`lay` of the design draft), and the original message has been covered.
 * If it is not redrawn, the user will not be able to see which item they clicked after clicking on the menu.
 * Remove the avatar and nickname when redrawing, leaving only the bubbles - reducing visual noise.
 *
 * ## Geometry of screen 18 (expression panel)
 *
 * | item | value | source |
 * | --- | --- | --- |
 * | Distance from top | Status bar 58 + 31 = 89 | Design draft `lay.y` + `gap` |
 * | Horizontal padding | (402 - 378) / 2 = 12 | Design draft screen width and panel width |
 *
 * @param message The message of long press; no floating layer will be displayed when null
 * @param anchor The rectangle (pixels) of the message on the screen, used to determine where the menu pops up.
 * @param emojiExpanded Whether the emoticon panel is expanded ("+"/the state triggered by the corner mark)
 * @param moreExpanded Whether the second-level menu is expanded (the state triggered by the first-level "more")
 * @param reactions Existing emoticon responses to this message
 */
@Composable
internal fun ChatOverlays(
    message: NIMessage?,
    anchor: Rect,
    emojiExpanded: Boolean,
    moreExpanded: Boolean,
    /** Only display emoticons but not action items (old project `showEmojiOnly`); true when clicking "+"*/
    emojiOnly: Boolean,
    /** The picture message that is long-pressed belongs to the complete picture group, ensuring that the pop-up window preview size is consistent with the list.*/
    imageRun: List<NIMessage> = emptyList(),
    /**
     * The one that was long pressed in the picture group (user 2026-12-17).
     *
     * When the value is set, the pop-up preview only renders this one, and no longer draws the entire group——
     * Fix for "long-pressing one of two consecutive pictures, both will appear in the pop-up window".
     */
    pressedImage: NIMessage? = null,
    reactions: List<ReactionItem>,
    unknownReactions: List<UnknownReactionItem> = emptyList(),
    onReaction: (Long) -> Unit,
    onUnknownReaction: (Long, String?) -> Unit = { _, _ -> },
    onExpandEmoji: () -> Unit,
    onCollapseEmoji: () -> Unit,
    onAction: (LongPressAction) -> Unit,
    onDismiss: () -> Unit,
    /** The accumulated overall downward movement amount will be retained after the panel is closed until the menu is closed or reopened.*/
    emojiPanelShiftDownPx: Int = 0,
    /** The accumulated overall downward movement amount when the expression panel is expanded (only increases, not decreases).*/
    onEmojiPanelShiftDown: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (message == null) return

    // Bottom edge of the shortcut row Y (pixels, relative to the top of the overlay).
    //
    // User 2026-12-09 requested: "When clicking the + sign to display the emoticon list, the bottom position of the emoticon list
    // Keep the same bottom position for single-line emoticons." Therefore, the bottom edge of the expanded panel should be attached to the bottom edge of this line.
    //
    // This value is returned by LongPressMenu during layout phase - it is calculated dynamically
    // (`layoutVertically` will move up/down according to the space), hard-coded constants will not match.
    //
    // Use remember to remember the last value: the shortcut line will be hidden after the panel is expanded.
    // At this time, null is returned, and the value before hiding must be used, otherwise the panel will jump.
    var emojiBarBottomPx by remember { mutableIntStateOf(0) }

    // After the expression panel is expanded, the cumulative amount of the overall downward movement of the floating layer is saved by the upper layer state:
    // When unfolding, the upper gap is calculated and moved downward. When folded, the position remains unchanged, and when reopened, it returns to zero.
    // The calculation rule is in [accumulateEmojiShiftDown] (pure function, see MenuLayoutMath).
    val density = LocalDensity.current
    val statusBarSafeTopPx = with(density) {
        // The top safe area of ​​statusBars must read top; getBottom() means bottom inset,
        // Normally 0 in full-screen overlays, which erroneously allowed the emoticon area to enter the status bar.
        (WindowInsets.statusBars.getTop(this).toDp() + ChatMetrics.LongPressMenu.STATUS_BAR_GAP).toPx().toInt()
    }
    val panelHeightPx = with(density) { ChatMetrics.ReactionPanel.HEIGHT.toPx() }.toInt()
    val barHeightPx = with(density) { ChatMetrics.LongPressMenu.EMOJI_BAR_HEIGHT.toPx() }.toInt()
    // The panel is located above the shortcut row, and the constraint cannot only ensure that the shortcut row itself does not enter the status bar.
    // It must be ensured: shortcut row bottom - panel height >= status bar safety line,
    // That is, the top of the shortcut row >= safeTop + panelHeight - barHeight.
    val emojiBarTopMinPx = reactionBarTopMinForPanel(
        safeTopPx = statusBarSafeTopPx,
        panelHeightPx = panelHeightPx,
        barHeightPx = barHeightPx,
    )
    val resolvedShiftPx = accumulateEmojiShiftDown(
        accumulatedPx = emojiPanelShiftDownPx,
        barBottomPx = emojiBarBottomPx,
        panelHeightPx = panelHeightPx,
        expanded = emojiExpanded,
    )
    LaunchedEffect(resolvedShiftPx) {
        if (resolvedShiftPx > emojiPanelShiftDownPx) {
            onEmojiPanelShiftDown(resolvedShiftPx)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LongPressMenu(
            message = message,
            anchor = anchor,
            onReaction = onReaction,
            onMoreEmoji = onExpandEmoji,
            onAction = onAction,
            onDismiss = onDismiss,
            moreExpanded = moreExpanded,
            emojiOnly = emojiOnly,          // Hide the action bar when entering by clicking "+"
            emojiPanelOpen = emojiExpanded, // The entire row of emoticons is hidden when the full panel is expanded.
            // When the emoticon panel cannot be placed, the amount the message block needs to move down (to make room for the panel)
            emojiPanelShiftDownPx = resolvedShiftPx,
            onEmojiBarBottom = { y ->
                if (y != null) emojiBarBottomPx = y
            },
            emojiBarTopMinPx = emojiBarTopMinPx,
        ) {
            // Trailing lambda: Redraw the long-pressed message on the floating layer (white mask below)
            // Preview uses "the one that was long pressed" (if it is in the image group), and only single imageRun,
            // Prevent the entire group of multiple pictures from being drawn into the pop-up window (user 2026-12-17).
            val previewMessage = pressedImage ?: message
            val previewImageRun = if (pressedImage != null) listOf(pressedImage) else imageRun
            MessageRow(
                message = previewMessage,
                showAvatar = false,
                showSenderName = false,
                tailCorner = true,
                imageRun = previewImageRun,
                reactions = reactions,
                unknownReactions = unknownReactions,
                onUnknownReactionClick = onUnknownReaction,
                // Click on the redrawn emoticon icon on the floating layer → expand the emoticon panel
                // (Entry to Design Draft 214:1478).
                //
                // Why reuse emojiExpanded instead of opening a new state:
                // These two panels do the same thing at this moment - let the user choose an expression.
                // Dividing into two states will result in "+ expand in menu" and "click to expand"
                // Each has its own opening and closing logic, and the timing of closing is easily inconsistent.
                onReactionClick = { onExpandEmoji() },
                // The preview in the floating layer has been positioned, and there is no need to pass the bounds again.
                onAddReactionClick = { onExpandEmoji() },
            )
        }

        // The emoticon panel covers the menu (same as Box, with the last declarator on top)
        // Wait for the shortcut row to complete a real layout measurement before drawing the panel to avoid displaying the fixed first
        // TOP_OFFSET, then jump to the flicker and displacement caused by the message anchor point.
        if (emojiExpanded && emojiBarBottomPx > 0) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val panelHeightDp = ChatMetrics.ReactionPanel.HEIGHT

                // The bottom edge of the panel is aligned with the bottom edge of the shortcut row: top = bottom of the shortcut row − panel height.
                val rawTopDp = with(LocalDensity.current) {
                    reactionPanelTop(emojiBarBottomPx, panelHeightDp.toPx().toInt()).toDp()
                }
                // LongPressMenu has moved the shortcut row, message and operation columns down as a whole
                // `resolvedShiftPx`, the new barBottom calculation result must be used directly here,
                // You cannot superimpose another shift, otherwise the emoticon panel will have an extra distance from the message/shortcut line.
                val effectivePanelTopDp = rawTopDp

                // User 2026-12-17: The emoticon panel of the long-press pop-up window cannot be extended to the status bar**.
                // Long-press the floating layer to be cast to the full-screen host (without inset). Previously, the top was only clipped to 0.
                // When there is insufficient space above, the panel will push into the status bar area.
                // Here, clip the top of the panel to the "bottom edge of the status bar + margin" to ensure that it does not enter the status bar.
                // ══ Bottom edge alignment vs not enough screen ══
                //
                // User 2026-12-09:
                // > "When clicking the + sign to display the emoticon list, the single line of emoticons remains at the bottom of the emoticon list.
                // > The same bottom position, if the required height of the emoticon list is not enough, the message position will be moved down."
                //
                // There are two situations:
                //
                // 1. **Top ≥ 0**: The panel can be placed completely → the bottom edge is strictly aligned with the bottom edge of the shortcut row
                // 2. **Top < 0**: The panel is higher than "from the bottom edge of the shortcut bar to the top of the screen" → cannot be placed.
                //    At this time, ** is no longer hard-clamped to 0** (which will cover the emoticons and messages at the top),
                //    Instead, keep the bottom edge aligned and let the panel overflow a little.
                //    And move the message block down the corresponding distance (passed by `emojiShiftDownPx` to LongPressMenu).
                //
                // Why choose "Let panel overflow + move message down" instead of "Panel on top":
                // Sticking to the top will break the visual contract of "aligning the bottom edge with the bottom of the single-line emoticon".
                // Users will see that the panel and the line of emoticons are staggered, like two things.
                // MenuLayout has been constrained by "the panel completely falls below the status bar safety line"
                // The shortcut row, message and operation column have been moved as a whole, and the separate clamp panel can no longer be used here.
                // Otherwise, the panel will be pressed above the message. Here the final anchor point of the same coordinate system is used.
                val panelTopDp = effectivePanelTopDp

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            // Leave 6dp on each side; panel fillMaxWidth → width = screen width − 12
                            // (The old implementation fixed 378 and only set start, the 360 ​​screen will overflow 30dp on the right side)
                            start = ChatMetrics.ReactionPanel.HORIZONTAL_INSET,
                            end = ChatMetrics.ReactionPanel.HORIZONTAL_INSET,
                            top = panelTopDp,
                        ),
                ) {
                    // User 2026-12-08 specified: After clicking the emoticon reply button in the message,
                    // What pops up is the panel of the design draft `214:1478` (with shortcut lines + dividers + grid),
                    // rather than a simplified version.
                    //
                    // `mine` is used to mark "emoticons I have already clicked": clicking again will cancel it.
                    ReactionDetailPanel(
                        mine = reactions.filter { it.mine }.map { it.index }.toSet(),
                        onPick = { index ->
                            onReaction(index)
                            // Put it away after selecting it to avoid blocking the message.
                            onCollapseEmoji()
                        },
                        onCollapse = onCollapseEmoji,
                    )
                }
            }
        }
    }
}
