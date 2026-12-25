/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.menu

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.Placeable.PlacementScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics

/**
 * The placement of four pieces of content（2026-12-08 Change to「Level 1 + Second level on the right」double column）。
 *
 * ## structure
 *
 * ```
 *               ┌── Emoticon line ──────────────────────┐
 *               │  😀 😀 😀 😀 😀 😀  ✛           │
 *               └────────────────────────────────┘
 *               ┌── Long pressed message ────────┐
 *               │  hello                 │
 *               └────────────────────────┘
 *                       ┌─ Level 1 ───┐   ┌─ Level 2（point「More」after）─┐
 *                       │ Reply     │   │ Copy                 │
 *                       │ forward     │   │ mark                 │
 *                       │ Delete     │   │ Multiple choice                 │
 *                       │ Withdraw     │   │ Collection                 │
 *                       │ More ▸   │   │ Voice playback …           │
 *                       └──────────┘   └──────────────────────┘
 * ```
 *
 * ## Why is the second level on the right side instead of replacing the first level?（User 2026-12-08 correct）
 *
 * > 「Click more to display another one on the right item List display」
 *
 * Replacement（What I did in the previous version）Will make level one disappear，user lost「Where were those items just now?」
 * reference，There is no way to return in Level 2——You can only close the entire menu and try again。
 *
 * Side by side on the right, two pieces of information are retained at the same time.：The first level is still in place、Level 2 is the new layer。
 * screenshot `Clipboard_Screenshot.png` This is the form。
 *
 * ## Horizontal rules
 *
 * 1. The first level column is on the same side as the message block（I sent it to the right、The opponent served to the left）。
 * 2. Secondary column attached**screen edge**put，Instead of posting one level column——
 *       Such a level + The width of the second level maximizes the use of the screen，Used between two levels 8dp gap separates。
 * 3. When the screen is too narrow to accommodate two columns，The second level is changed to**Above the first level**（horizontal coverage），
 *       Make sure it is at least readable；This is better than「If you can’t put it down, it won’t be displayed.」Honesty。
 *
 * ## vertical rules（User 2026-12-08 request「The default location remains unchanged，Not enough to move anymore」）
 *
 * > 「The default message location is the same as the current message location.，But if you display an expression or operate a menu,，
 * > If the position is not enough, you can move it up or down.」
 *
 * Specific practices：
 *
 * 1. **By default, long-pressed messages will stay where they are.**：Align the redrawn message block `anchor` the original
 *       Up and down position。This way the user clicks on the menu，The message I saw**no jump**。
 * 2. I want to place the emoticon line above the message，The action column is placed below the message。
 * 3. When there is not enough space on either side，**overall translation**（delta）rather than rearrange——
 *       Translation can be maintained at the same time「The message is in place」and「Content on both sides is fully visible」。
 * 4. Can't fit up or down（super high news / large font size）time，Center the message block、Compression gap on both sides，
 *       Last pocket bottom welt。
 *
 * ⚠️ was before「Prioritize the top，If the top is not enough, put it below」，The result is：After clicking on the menu
 * Messages that are long pressed will run to the other side of the screen，Users can’t instantly find which one they are operating on。
 */
@Composable
internal fun MenuLayout(
    anchor: Rect,
    /** Did you send the message yourself?：Determines the level of the preview to the left/Keep right（User 2026-12-17）*/
    isSelf: Boolean? = null,
    /** Emoticon line；null express「The complete expression panel has been expanded」，No room for it at this time*/
    emojiBar: (@Composable () -> Unit)?,
    preview: @Composable () -> Unit,
    actionPanel: @Composable () -> Unit,
    /** secondary panel；null express「More」Not ordered yet，Does not take up space*/
    secondaryPanel: (@Composable () -> Unit)?,
    /** Report shortcut line bottom Y（see LongPressMenu Parameters with the same name）*/
    onEmojiBarBottom: (Int?) -> Unit,
    /** Safe margin at the top of emoticon row（bottom of status bar + spacing，px）。*/
    emojiBarTopMinPx: Int = 0,
    /** When the expression panel cannot fit，The distance the message block moves down to give way（px）*/
    emojiPanelShiftDownPx: Int = 0,
) {
    val menu = ChatMetrics.LongPressMenu

    Layout(
        content = {
            if (emojiBar != null) emojiBar() else Spacer(Modifier.size(0.dp))
            preview()
            actionPanel()
            if (secondaryPanel != null) secondaryPanel() else Spacer(Modifier.size(0.dp))
        },
    ) { measurables, constraints ->
        val screenWidth = constraints.maxWidth
        val screenHeight = constraints.maxHeight
        val marginPx = menu.SCREEN_MARGIN.roundToPx()

        // Measurement of three pieces of content（Emoticon line / news / Operation column）All collected in measurePieces inside
        val m = measurePieces(
            measurables = measurables,
            hasEmojiBar = emojiBar != null,
            hasSecondary = secondaryPanel != null,
            screenWidth = screenWidth,
            screenHeight = screenHeight,
            marginPx = marginPx,
        )
        val barWidthPx = m.barWidthPx
        val barWidthDesignPx = m.barWidthDesignPx
        val preferredMargin = m.preferredMarginPx
        val gapPx = m.gapPx
        val barPlaceable = m.bar
        val previewPlaceable = m.preview
        val panelWidthPx = m.panels.primaryWidthPx
        val panelPlaceable = m.panels.primary
        val secondaryPlaceable = m.panels.secondary
        val hasSecondary = m.panels.hasSecondary

        // ── level ────────────────────────────────────────────────
        // The first-level column is on the same side as the content area：Anchor point is on the right half of the screen → Keep right；on the left half of the screen → Keep left。
        val h = horizontalPlacement(
            anchorCenterX = anchor.center.x,
            screenWidth = screenWidth,
            contentWidth = maxOf(barPlaceable.width, previewPlaceable.width),
            barWidthPx = barWidthPx,
            barWidthDesignPx = barWidthDesignPx,
            // Must be passed SCREEN_MARGIN，Can't pass m.preferredMarginPx
            // （The latter was emojiBarWidth of min() pressed into 8，Calculated to be equivalent to the old implementation）
            preferredMarginPx = menu.SCREEN_MARGIN.roundToPx(),
            panelWidthPx = panelWidthPx,
            previewWidthPx = previewPlaceable.width,
            // User 2026-12-17：Judge according to the real left and right boundaries of the bubble「Keep left/Keep right」，
            // Avoid receiving long messages due to center Crossing the center line of the screen was misjudged as being to the right.。
            anchorLeftPx = if (anchor.width > 0f) anchor.left.toInt() else null,
            anchorRightPx = if (anchor.width > 0f) anchor.right.toInt() else null,
            // User 2026-12-17：Keep left/Keep right to follow the direction of the message（I sent it to the right，Received to the left）
            isSelf = isSelf,
        )

        // The horizontal position of the secondary column：**Close to the outside of the first level**（Design draft screen 19，spacing 4）
        //
        // ⚠️ The old implementation pushed the secondary to the other side of the screen，360dp One level above the screen is on the right edge 348dp、
        // Level 2 is on the left edge 12dp，empty in the middle 184dp——looks like「A new menu pops up」，
        // Users thought the first level had been replaced。See details secondaryPanelLeft Comments。
        val secondaryLeft = secondaryPanelLeft(
            primaryLeft = h.primaryLeft,
            primaryWidth = panelPlaceable.width,
            secondaryWidth = secondaryPlaceable.width,
            screenWidth = screenWidth,
            marginPx = marginPx,
            sideGapPx = SECONDARY_GAP_DP.roundToPx(),
            overlapPx = SIDE_OVERLAP_DP.roundToPx(),
            primaryOnRight = h.primaryOnRight,
        )

        // ── vertical ────────────────────────────────────────────────
        // Calculations focus on [layoutVertically]（pure function），This is only responsible for transmitting the measurement results.。
        // extracted because it is「The message stays in place、Move if not enough」All implementations of this rule，
        // And can directly assert the coordinates using a single test——Instead of relying on naked eye comparison in the simulator。
        val v = layoutVertically(
            anchorTop = if (anchor.height > 0f) anchor.top.toInt() else null,
            screenHeight = screenHeight,
            marginPx = marginPx,
            barHeight = barPlaceable.height,
            previewHeight = previewPlaceable.height,
            panelHeight = panelPlaceable.height,
            gapPx = gapPx,
            minGapPx = MIN_GAP_DP.roundToPx(),
            minPreviewVisiblePx = MIN_PREVIEW_VISIBLE_DP.roundToPx(),
        )

        // When the expression panel cannot fit，Message block moves down to give way（See details resolveEmojiShiftDown）
        val emojiShift = resolveEmojiShiftDown(
            requestedPx = emojiPanelShiftDownPx,
            panelTop = v.panelTop,
            panelHeight = panelPlaceable.height,
            screenHeight = screenHeight,
            marginPx = marginPx,
        )
        // User 2026-12-17：To move down as a whole, three pieces must be added together.，Otherwise it will become
        // 「emoticon with message、The menu is far away」——The upper and lower spacing must be consistent。
        // The status bar security boundary must be as“overall layout”constraints，Rather than just clipping the emoticon line。
        // Only clip barTop will let the news/The operation column is still placed according to the old coordinates，subsequently secondary shift
        // Or maybe barTop Lift back into the status bar。Calculate unified safe downward movement first，Then hand it over to the secondary layout。
        val baseBarTop = v.barTop + emojiShift
        val safetyShift = (emojiBarTopMinPx - baseBarTop).coerceAtLeast(0)
        val barTop = baseBarTop + safetyShift
        val previewTop = v.previewTop + emojiShift + safetyShift
        val panelTop = v.panelTop + emojiShift + safetyShift

        // Secondary positioning + overflow move up（See details resolveSecondaryShift Comments）
        val sec = resolveSecondaryShift(
            primaryPanelTop = panelTop,
            barTop = barTop,
            previewTop = previewTop,
            secondaryHeight = if (hasSecondary) secondaryPlaceable.height else 0,
            itemHeight = menu.ACTION_ITEM_HEIGHT.roundToPx(),
            itemGap = menu.ACTION_ITEM_GAP.roundToPx(),
            screenHeight = screenHeight,
            marginPx = marginPx,
            topMinPx = emojiBarTopMinPx,
        )
        val finalBarTop = sec.barTop
        val finalPreviewTop = sec.previewTop
        val finalPanelTop = sec.panelTop
        val secondaryTop = sec.secondaryTop

        layout(screenWidth, screenHeight) {
            placePieces(
                bar = barPlaceable,
                preview = previewPlaceable,
                panel = panelPlaceable,
                secondary = if (hasSecondary) secondaryPlaceable else null,
                contentLeft = h.contentLeft,
                contentWidth = h.contentWidth,
                primaryOnRight = h.primaryOnRight,
                primaryLeft = h.primaryLeft,
                barTop = finalBarTop,
                previewTop = finalPreviewTop,
                panelTop = finalPanelTop,
                secondaryLeft = secondaryLeft,
                secondaryTop = secondaryTop,
                hasEmojiBar = emojiBar != null,
                onEmojiBarBottom = onEmojiBarBottom,
                // The right edge of the message shares the same line with the first-level menu（screen width − SCREEN_MARGIN）
                bubbleRightLimit = screenWidth - menu.SCREEN_MARGIN.roundToPx(),
                anchorLeftPx = if (anchor.width > 0f) anchor.left.toInt() else 0,
                anchorRightPx = if (anchor.width > 0f) anchor.right.toInt() else 0,
                anchorWidthPx = if (anchor.width > 0f) anchor.width.toInt() else 0,
            )
        }
    }
}

/**
 * Measurement results of three pieces of content。
 *
 * @param bar Emoticon line（When hidden, it is 0×0）
 * @param preview message block
 * @param panels Level 1 / Secondary operation column
 */
private class MeasuredPieces(
    val bar: Placeable,
    val preview: Placeable,
    val panels: PanelPlaceables,
    val barWidthPx: Int,
    val barWidthDesignPx: Int,
    val preferredMarginPx: Int,
    val gapPx: Int,
)

/**
 * Measuring Expression Lines、message block、Operation column。
 *
 * ## Why take it out separately?
 *
 * `MenuLayout` Originally「Measure + Calculate the level + Calculate vertical + place」Four big steps written in one
 * 179 in the function of the row，exceed codeGuard of 150 Row limit。
 * The measurement only depends on the screen size and whether there is an emoticon line/secondary panel，It has nothing to do with subsequent coordinate calculations，
 * clear boundaries，dismantle it first。
 */
private fun Density.measurePieces(
    measurables: List<Measurable>,
    hasEmojiBar: Boolean,
    hasSecondary: Boolean,
    screenWidth: Int,
    screenHeight: Int,
    marginPx: Int,
): MeasuredPieces {
    val menu = ChatMetrics.LongPressMenu

    // Emoticon line width and margins：see [emojiBarWidth] description
    val bar = emojiBarWidth(
        screenWidth = screenWidth,
        designPx = menu.EMOJI_BAR_WIDTH.roundToPx(),
        screenMarginPx = menu.SCREEN_MARGIN.roundToPx(),
    )
    val barWidthPx = bar.widthPx
    val gapPx = GAP_DP.roundToPx()

    val barPlaceable = measurables[0].measure(
        if (!hasEmojiBar) {
            // Emoticon row hidden：Measured 0×0，Does not occupy any place。
            // Failure to do so will leave a blank line，message looks like「hanging in the air」
            Constraints.fixed(0, 0)
        } else {
            Constraints.fixed(
                width = barWidthPx,
                height = menu.EMOJI_BAR_HEIGHT.roundToPx(),
            )
        },
    )

    // Message preview：The maximum width is the same as the emoticon line（351dp）。
    // Don't give「screen width − margin」It's because then the preview block will be wider than the emoticon line，When left aligned, there is an extra section on the right。
    val previewPlaceable = measurables[1].measure(
        Constraints(maxWidth = barWidthPx),
    )

    val panels = measurePanels(
        primary = measurables[2],
        secondary = measurables[3],
        hasSecondary = hasSecondary,
        screenWidth = screenWidth,
        screenHeight = screenHeight,
        marginPx = marginPx,
        previewHeight = previewPlaceable.height,
        gapPx = gapPx,
    )

    return MeasuredPieces(
        bar = barPlaceable,
        preview = previewPlaceable,
        panels = panels,
        barWidthPx = barWidthPx,
        barWidthDesignPx = bar.designPx,
        preferredMarginPx = bar.marginPx,
        gapPx = gapPx,
    )
}

/**
 * Place the measured four pieces on the calculated coordinates。
 *
 * The reason for extraction is the same as [measurePieces]：`MenuLayout` of「Calculate」Already demolished，
 * There's only one left here「put」，It's a purely mechanical action，After being independent into a function, the main function reads as
 * 「Measure → Calculate the level → Calculate vertical → place」four sentences。
 */
private fun Placeable.PlacementScope.placePieces(
    bar: Placeable,
    preview: Placeable,
    panel: Placeable,
    secondary: Placeable?,
    contentLeft: Int,
    contentWidth: Int,
    primaryOnRight: Boolean,
    primaryLeft: Int,
    barTop: Int,
    previewTop: Int,
    panelTop: Int,
    secondaryLeft: Int,
    secondaryTop: Int,
    hasEmojiBar: Boolean,
    onEmojiBarBottom: (Int?) -> Unit,
    /** The upper limit of the right edge of the message（= screen width − margin），Ensure the same line as the first-level menu*/
    bubbleRightLimit: Int,
    /** The true left edge of the bubble on the screen（px），Used to align with the left and right spacing of the list*/
    anchorLeftPx: Int,
    /** The true right edge of the bubble on the screen（px）*/
    anchorRightPx: Int,
    /** bubble true width（px），0 Indicates unknown*/
    anchorWidthPx: Int,
) {
    bar.place(contentLeft, barTop)

    // Report shortcut line bottom Y：The expanded complete expression panel should be aligned with the bottom edge here。
    // Do not report when shortcut line is hidden（null），Let the caller inherit the last value，Otherwise the panel will jump。
    onEmojiBarBottom(
        if (hasEmojiBar) barTop + bar.height else null,
    )

    // ══ The message block must also be posted**screen margins**，Same line as first-level menu ══
    //
    // 2026-12-09 third amendment。The previous implementation was：
    // ```
    // previewLeft = contentLeft + contentWidth − preview.width
    // ```
    // Instant message sticker「Right edge of emoticon bar」（360 on screen = 352）。
    // The menu is posted on「screen margins」（= 348）。The difference between the two 4dp，
    // What the user sees is「The menu is not right aligned with the message」。
    //
    // Now the message is also attached to the margin line，three（Emoticon bar / news / menu）right edge unity：
    // ```
    // 360 screen: Emoticon bar 12~332（Narrow to 320 after）
    //         Right edge of news 348
    //         Menu right edge 348
    // ```
    // This is「visually aligned」——Not numerically equal，Rather**fall on the same reference line**。
    //
    // ## The same applies when staying to the left
    //
    // `contentLeft` itself `effectiveMargin`（Emoticon bar left margin），
    // it is related to `preferredMarginPx` Not necessarily equal，Therefore, margin lines are also used on the left side.。
    // Keep right：left edge = margin line − message width（This way the right edge falls exactly on the margin line）
    //
    // ⚠️ Cannot be used `contentLeft + contentWidth − width` Again coerceAtMost：
    // That's just「Clamp」left edge，Once the message is wider than the available zone it will be pushed back，
    // The right edge still extends beyond the margin line（360 Measured right edge of screen 352 vs margin line 348）。
    // Directly push back from the right edge to the left edge，Nature will not cross the line。
    // User 2026-12-17：The left and right spacing between the message in the pop-up window and the screen should be equal to**Exactly the same in the list**。
    //
    // Cannot use fixed 12dp to push：If the other party’s message in the list has an avatar slot（group chat）or
    // Quote/Read etc.，bubble true left edge ≠ 12dp。So it is passed in directly using the list.
    // `anchor`（Realistic rectangle of bubbles on screen）：
    // - Bubbles to the left → Align left edge `anchor.left`
    // - Bubbles to the right → Align right edge `anchor.right`（left edge = anchor.right - Preview wide）
    //
    // Send like this/There will be no error in receiving，Won't appear either「Received long messages are displayed to the right」。
    val hasAnchor = anchorWidthPx > 0
    val previewLeft = if (hasAnchor) {
        if (primaryOnRight) {
            (anchorRightPx - preview.width).coerceAtLeast(0)
        } else {
            anchorLeftPx.coerceAtLeast(0)
        }
    } else {
        if (primaryOnRight) {
            (bubbleRightLimit - preview.width).coerceAtLeast(0)
        } else {
            0
        }
    }
    preview.place(previewLeft, previewTop)

    panel.place(primaryLeft, panelTop)
    secondary?.place(secondaryLeft, secondaryTop)
}

/**
 * Final vertical position of secondary panel，and the new coordinates of the entire block of content to make way for it。
 *
 * ## User 2026-12-09 request
 *
 * > 「When displaying at the second level, align it with the second one at the first levelitemtop，The first message position guarantees normal display at the first level，
 * >  If the secondary display is not enough according to the rules,，Then move the message up and the emoticon area up」
 *
 * ## three steps
 *
 * 1. **ideal top**：Align level one 2 item（`secondaryPanelIdealTop`，No screen clamping）
 * 2. **Count overflow**：ideal bottom − screen bottom border，How much more is exceeded is the gap
 * 3. **Move up as a whole**：Expression area / news / Level 1 / Level two raises the gap value together
 *
 * ## Why do you have to take it first?「No gripping」ideal value
 *
 * If used first `secondaryPanelTop`（Bring your own coerceIn），It has pushed the secondary level back into the screen，
 * The calculated overflow is always 0——It seems「No overflow」，The price is that the second level is separated from the second level 2 item。
 * In that case the message will not move up，What the user sees is「The second level was squeezed flat、Not aligned」。
 *
 * ## Upper limit of shift amount
 *
 * Can't let the emoticon line be pushed off the top of the screen，So move up to「Emoticon line top = margin」。
 * The remaining gap can only be borne by the secondary itself.。
 */
private fun resolveSecondaryShift(
    primaryPanelTop: Int,
    barTop: Int,
    previewTop: Int,
    secondaryHeight: Int,
    itemHeight: Int,
    itemGap: Int,
    screenHeight: Int,
    marginPx: Int,
    topMinPx: Int,
): SecondaryShift {
    val idealTop = secondaryPanelIdealTop(
        primaryPanelTop = primaryPanelTop,
        itemHeight = itemHeight,
        itemGap = itemGap,
    )

    val overflowBottom = if (secondaryHeight > 0) {
        (idealTop + secondaryHeight - (screenHeight - marginPx)).coerceAtLeast(0)
    } else {
        0
    }

    val maxShiftUp = (barTop - maxOf(marginPx, topMinPx)).coerceAtLeast(0)
    val shiftUp = overflowBottom.coerceAtMost(maxShiftUp)

    val finalBarTop = barTop - shiftUp
    val finalPanelTop = primaryPanelTop - shiftUp

    // If the second level still sticks out of the screen after moving up（The emoticon line has been posted to the top、Can't lift it anymore），
    // use secondaryPanelTop Do the final pinch and grab the bottom——It ensures that the panel is at least
    // Completely falls within the visible area，The rest of the overflow is left to scrolling inside the panel。
    val secondaryTop = secondaryPanelTop(
        primaryPanelTop = finalPanelTop,
        itemHeight = itemHeight,
        itemGap = itemGap,
        secondaryHeight = secondaryHeight,
        screenHeight = screenHeight,
        marginPx = marginPx,
    )

    return SecondaryShift(
        barTop = finalBarTop,
        previewTop = previewTop - shiftUp,
        panelTop = finalPanelTop,
        secondaryTop = secondaryTop,
    )
}

/** [resolveSecondaryShift] the result*/
private class SecondaryShift(
    val barTop: Int,
    val previewTop: Int,
    val panelTop: Int,
    val secondaryTop: Int,
)

/**
 * When the expression panel cannot fit，How far down does the message block need to be moved?（Upper limit clamped）。
 *
 * ## User 2026-12-09 request
 *
 * > 「If the required level of the expression list is not enough，The message position moves down」
 *
 * @param requestedPx The gap calculated by the caller（The top of the panel is a negative absolute value）
 * @return Actual move down，0 Indicates no need to give way
 *
 * ## Why clamp the upper limit?
 *
 * Moving down cannot push the operation bar out of the bottom of the screen。At most, only give way to
 * 「The bottom of the operation column just touches the lower border of the screen」so far——No matter how many gaps there are, the panel can only
 * Self-overflow responsibility（At this time, the top of the panel will stick to the top of the screen，But the bottom edge is still aligned with the shortcut row，
 * The visual contract is not broken）。
 */
private fun resolveEmojiShiftDown(
    requestedPx: Int,
    panelTop: Int,
    panelHeight: Int,
    screenHeight: Int,
    marginPx: Int,
): Int {
    val requested = requestedPx.coerceAtLeast(0)
    val maxShift = (screenHeight - marginPx - panelTop - panelHeight).coerceAtLeast(0)
    return requested.coerceAtMost(maxShift)
}
