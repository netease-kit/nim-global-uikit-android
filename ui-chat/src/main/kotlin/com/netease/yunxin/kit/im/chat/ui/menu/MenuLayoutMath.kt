/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.menu

/**
 * long press menu**layout calculation**（pure function，does not contain any Composable）。
 *
 * ## Why a single file
 *
 * These two functions determine「The location where the menu pops up」with「How high can the panel be?」，It’s in this module
 * **The only logic that can be asserted by a single test**。Put them together with the rendering code，will make people mistakenly think
 * Just an internal implementation detail；Separately written and declared `internal`，It's like telling those who come after you：
 * 「Every rule here has `LongPressMenuLayoutTest` guard，Test before changing」。
 *
 * ## with [LongPressMenu] relationship
 *
 * `LongPressMenu` in `Layout` They are called during the measurement phase，After getting the coordinates, you are only responsible `place()`。
 * Separation of rendering and calculation——This is also the reason why it can be measured。
 */

/**
 * Calculate the maximum height of the operation column（Pixel）。
 *
 * ## 2026-12-08 User requirements「Secondary menu changed to scrollable」
 *
 * Total secondary menu 10 item（12×2 inner distance + 48×10 = 504dp），Can’t fit on a small screen。
 * Change to「Panel height cap + internal scrolling」before，You can only rely on pressing the gap and forcing the edges，
 * Visually very crowded；Moreover, the different heights of the two levels will cause the panel to grow taller when switching./become shorter、message displacement。
 *
 * ## How to calculate the upper limit
 *
 * Deduct it from the available height first「Emoticon line + two gaps + message block + top and bottom margins」，
 * The rest is the budget of the operation column：
 *
 * ```
 * budget = screen height − 2×margin − Emoticon line − gap − news − gap
 * ```
 *
 * Then clip to `[minHeightPx, maxHeightPx]` interval：
 *
 * - **lower limit 160dp**：At least it can show 3 item（12 + 48×3 = 156）。If it's any less, you'll have to go away for a long time.
 *     Only then can you see the 4 item，It's better to let the news leak less。
 * - **upper limit 400dp**：approx. 8 item。If it exceeds this height, the panel will take up more than half of the screen.，
 *     At this time, the user’s attention should be on the message，Not on the long menu。
 *
 * ## Why lower limit/The upper limit is determined by the caller with px incoming
 *
 * This is a pure function，No `Density` Available（`roundToPx()` Yes `Density` extension）。
 * Let the caller be in `Layout` put in scope dp converted to px Pass it in again，
 * While maintaining the measurability of pure functions，Also avoid creating one out of thin air inside the function. Density。
 *
 * @return Available height of action column（px），has been clamped into a reasonable range
 */
internal fun panelMaxHeight(
    screenHeight: Int,
    marginPx: Int,
    barHeight: Int,
    previewHeight: Int,
    gapPx: Int,
    minHeightPx: Int,
    maxHeightPx: Int,
): Int {
    val budget = screenHeight - marginPx * 2 - barHeight - gapPx - previewHeight - gapPx
    // extremely small budget（super high news）Always use the lower limit to save money，instead of 0——
    // 0 High panel equals「Can’t order from the secondary menu」，That's a lack of functionality, not crowding
    return budget.coerceIn(minHeightPx, maxHeightPx)
}

/**
 * Vertical position of three pieces of content。
 *
 * @param barTop Emoticon line top
 * @param previewTop message block top
 * @param panelTop top of action column
 * @param mode Hit placement mode（Used for single test assertion and debugging）
 */
internal data class MenuVerticalLayout(
    val barTop: Int,
    val previewTop: Int,
    val panelTop: Int,
    val mode: MenuPlacementMode = MenuPlacementMode.InPlace,
)

/**
 * Menu placement mode。
 *
 * ## Why have explicit mode enumerations?
 *
 * The old implementation only used「numerical shift」expression position，In any case「Calculate a displacement」。
 * The result is：**Unable to assert「How should the bottom message be placed?」**——Only final coordinates can be compared，
 * Can't tell which rule is hit，When something goes wrong, I don’t know which piece of logic is wrong.。
 *
 * split into 4 after a named pattern，Each rule can independently assert input → mode → coordinates。
 */
internal enum class MenuPlacementMode {
    /** message in situ，Can fit up or down。preferred status*/
    InPlace,

    /** Message at top of screen，There’s no room for the emoji line above → Move down as a whole*/
    ShiftDown,

    /** Message at the bottom of the screen，There is no room for the action bar below → Move up as a whole（IM highest frequency）*/
    ShiftUp,

    /** Not enough up and down（Very long message / small screen）→ Message centered + Keep the gap to a minimum*/
    Compressed,
}

/**
 * Horizontal position of secondary panel。
 *
 * ## rules（User 2026-12-08：「Click more to display another one on the right item list」）
 *
 * 1. **Widescreen can be side by side**：Secondary sticker on the other side of the screen。
 *       - Level 1 to the right（Messages sent by oneself）→ Level 2 to the left
 *       - One level to the left（The message sent by the other party）→ Level 2 to the right
 * 2. **Narrow screen cannot accommodate two columns**：The second level is above the first level，Staggered horizontally [overlapPx]，
 *       Allow users to still see the first-level edges——know「There is another layer below」，
 *       Turn off the second level and come back.。Than「If you can’t put it down, it won’t be displayed.」Honesty。
 *
 * ## Why stick it to the edge of the screen instead of to the first level?
 *
 * If you post a first-level column，Level 1 + gap + The right border of the secondary level will be far away from the edge of the screen，
 * On a narrow screen, it is directly squeezed out of the screen.。Sticking to the edge of the screen can fill up the available width。
 *
 * ## ⚠️ Design draft screen 19 The actual layout is「The second level is immediately to the right of the first level」
 *
 * screen 19 Actual measurement：Level 1 `l=0 w=160` → right edge 160；Level 2 `l=164` → gap **4**。
 * This is the design canvas 402dp The arrangement below。This item is reserved for compatibility with narrow screens「Stick to the edge of the screen」
 * with「Narrow screen coverage」Two downgrade paths，See branch below。
 *
 * @param primaryLeft Level 1 column left
 * @param panelWidth Panel width（Two levels the same width）
 * @param screenWidth screen width
 * @param marginPx screen margins
 * @param sideGapPx gap when side by side
 * @param overlapPx Amount of misalignment in narrow screen
 * @param primaryOnRight Is level one to the right?（Messages sent by oneself）
 * @return Left side of secondary column
 */
internal fun secondaryPanelLeft(
    primaryLeft: Int,
    primaryWidth: Int,
    secondaryWidth: Int,
    screenWidth: Int,
    marginPx: Int,
    sideGapPx: Int,
    overlapPx: Int,
    primaryOnRight: Boolean,
): Int {
    // ══ First choice：The second level is close to the first level**outside**，spacing sideGap ══
    //
    // Design draft screen 19 Actual measurement：Level 1 l=0 w=160 → right edge 160；
    // Level 2 l=164 → and one-level spacing **4**。
    //
    // ## ⚠️ The old implementation pushed the secondary to the other side of the screen，is wrong
    //
    // old code `if (primaryOnRight) marginPx else screenWidth-margin-panelWidth`
    // Attach the secondary level to the edge of the screen。360dp Actual measurement on screen：
    //
    //   Level 1 l=188dp（Keep right）→ right edge 348dp
    //   Level 2 l=12dp（Paste left）→ right edge 162dp
    //   empty in the middle **184dp**
    //
    // visually like「A new menu appeared out of thin air on the left」，Users will think that the first level has been replaced。
    // this is「point More The next level disappears」the real reason——Level 1 has not disappeared，
    // Just separated 184dp blank，Looks like two unrelated menus。
    //
    // Correct approach：The second level follows the first level，stick to it forever，form「Expand from more」sense of belonging。
    val beside = if (primaryOnRight) {
        primaryLeft - sideGapPx - secondaryWidth      // Level one on the right → Put it on the left side of the second level
    } else {
        primaryLeft + primaryWidth + sideGapPx        // Level 1 is on the left → Put it on the right side of the second level
    }

    val fitsOnScreen = beside >= marginPx &&
        beside + secondaryWidth <= screenWidth - marginPx

    if (fitsOnScreen) return beside

    // ══ Downgrade 1：Stick to the other side of the screen ══
    //
    // Level 1 is too far away、When the second level cannot be placed on the outside，Retreat to the opposite side of the screen。
    // this remains「Both columns are visible at the same time」，Just the distance becomes wider。
    val opposite = if (primaryOnRight) {
        marginPx
    } else {
        screenWidth - marginPx - secondaryWidth
    }
    val oppositeFits = opposite + secondaryWidth + sideGapPx <= primaryLeft ||
        primaryLeft + primaryWidth + sideGapPx <= opposite

    if (oppositeFits) return opposite

    // ══ Downgrade 2：Pressed on level one，stagger overlap ══
    //
    // Screen is too narrow，The two columns cannot be accommodated no matter what.。Stack and expose edges，
    // let users know「There is another layer below」。
    return (primaryLeft + overlapPx)
        .coerceIn(marginPx, (screenWidth - marginPx - secondaryWidth).coerceAtLeast(marginPx))
}

/**
 * work out「Expression is the best、Message centered、Actions are listed below」Vertical coordinates of three blocks。
 *
 * ## rules（User 2026-12-08 request，2026-12-09 Complete segment）
 *
 * > 「The default message location is the same as the current message location.，But if you display an expression or operate a menu,，
 * > If the position is not enough, you can move it up or down.」
 *
 * ## Four modes（According to the order of judgment，see [MenuPlacementMode]）
 *
 * The structure is fixed「Emoticon line / news / Operation column」three sections，So「Where is the menu popup?」
 * Equivalent to「Which part of the screen does the message block fall on?」：
 *
 * ```
 *           ┌──────── Availability Zone ────────┐
 * mode1 │ Emoticon line + message in situ + Operation column   │  Enough for both top and bottom → First choice
 * mode2 │      ↓ Message moves down            │  Not enough above、Enough below
 * mode3 │      ↑ Message moved up            │  Not enough below、High enough（Bottom message high frequency）
 * mode4 │ Emoticon line top + Message centered + Operation column bottom │ Not enough
 *           └───────────────────────┘
 * ```
 *
 * ### mode 1 · InPlace
 *
 * `anchorTop` from top of screen ≥ `margin + Emoticon line + gap`，and
 * `anchorBottom + gap + Operation column` ≤ Bottom of screen − `margin`。
 * The news is motionless——Which item does the user click?，Which one did you see?。
 *
 * ### mode 2 · ShiftDown
 *
 * There’s no room for the emoji line above。Just fill the gap：Move down as a whole `missing space above`。
 * No need「Move to the center」——That would make the message travel far，User thinks the menu is another thing。
 *
 * ### mode 3 · ShiftUp
 *
 * There is no room for the action bar below。**This is IM The highest frequency situation in**：
 * What users long press often means they have just received/Just sent message，They are attached to the input fields。
 * Move up as a whole `missing space below`。
 *
 * ### mode 4 · Compressed
 *
 * Not enough up and down at the same time（The message is higher than the visible area，or small screen + large font size）。
 * Panning can't save it，Change to：Message block centered、The gap is pressed to `minGapPx`，
 * Make the emoticon row and operation column visible next to each other。
 *
 * **Priority description**：Operation column > Emoticon line > The message is in place。
 * The first two are things that users must order next.，Being laid off means losing functionality；
 * If the news jumps a little, it will only cause a loss of experience.，The lesser of two evils。
 *
 * ## Why is it a pure function?
 *
 * This is the entire logic of the entire rule，But its effect can only be achieved through「Does the message jump after the menu pops up?」
 * to judge——In the simulator, the naked eye is more shaking than the opponent and cannot be reproduced.。After extracting it into a pure function，
 * A single test can directly assert results for several sets of coordinates.（see `LongPressMenuLayoutTest`）。
 *
 * @param anchorTop anchor point top（Pixel）。null Indicates that the location is not known（Such as coming in from the emoticon corner），
 *     At this time, the whole is centered（regarded as [MenuPlacementMode.Compressed] centering semantics）
 */
internal fun layoutVertically(
    anchorTop: Int?,
    screenHeight: Int,
    marginPx: Int,
    barHeight: Int,
    previewHeight: Int,
    panelHeight: Int,
    gapPx: Int,
    minGapPx: Int,
    minPreviewVisiblePx: Int,
): MenuVerticalLayout {
    // Emoticon lines may be hidden（When expanding the full expression panel），At this time it is high 0 and**Does not occupy any gaps**。
    val hasBar = barHeight > 0
    val spec = VerticalSpec(
        screenHeight = screenHeight,
        marginPx = marginPx,
        barHeight = barHeight,
        previewHeight = previewHeight,
        panelHeight = panelHeight,
        topGap = if (hasBar) gapPx else 0,
        topMinGap = if (hasBar) minGapPx else 0,
        gapPx = gapPx,
        minGapPx = minGapPx,
        minPreviewVisiblePx = minPreviewVisiblePx,
    )

    // Don't know anchor point（Enter from the emoticon corner）：Overall centered
    if (anchorTop == null) return spec.centered()

    // Determine whether the upper and lower levels are sufficient
    val spaceAbove = anchorTop - marginPx
    val spaceBelow = screenHeight - marginPx - (anchorTop + previewHeight)

    // first judgment compression：When the sum exceeds the available high，No matter how you calculate the translation, one end will be cut off.
    if (spec.needsCompression()) return spec.compressed()

    return when {
        spaceAbove >= spec.needAbove && spaceBelow >= spec.needBelow ->
            spec.inPlace(anchorTop)
        spaceAbove < spec.needAbove ->
            spec.shiftDown(anchorTop, deficit = spec.needAbove - spaceAbove)
        else ->
            spec.shiftUp(anchorTop, deficit = spec.needBelow - spaceBelow)
    }
}

/**
 * `layoutVertically` size parameter set。
 *
 * The commission is private data class purpose：put 4 Each of these arrangements becomes**a named method**，
 * The main function only has「Decide which one to use」。This way each method is shorter、Can be read individually，
 * It also prevents the main function from being connected in series with more than a dozen local variables.（that's exactly what it was before 120 Reason for doing）。
 */
private data class VerticalSpec(
    val screenHeight: Int,
    val marginPx: Int,
    val barHeight: Int,
    val previewHeight: Int,
    val panelHeight: Int,
    val topGap: Int,
    val topMinGap: Int,
    val gapPx: Int,
    val minGapPx: Int,
    val minPreviewVisiblePx: Int,
) {
    /** Needed above：Emoticon line + gap*/
    val needAbove: Int get() = barHeight + topGap

    /** Needed below：gap + Operation column*/
    val needBelow: Int get() = gapPx + panelHeight

    /**
     * three pieces + Whether the upper and lower fixed spacing exceeds the available height。
     *
     * User 2026-12-17：「The distance between the two should be consistent」→ Determine compression is no longer needed「Minimum gap」
     * （0dp），Instead use**Fixed gapPx**。Only company「news + One each up and down gapPx」
     * Only when I couldn't let go did I enter the pocket.，Avoid pressing the gap into 0 resulting in one near and one far。
     */
    fun needsCompression(): Boolean {
        val total = barHeight + topGap + previewHeight + gapPx + panelHeight
        return total > screenHeight - marginPx * 2
    }

    /**
     * 「Don't know anchor point」（Come in from the expression corner，No long press position）When the whole is centered。
     *
     * The three blocks still maintain a fixed distance `topGap` / `gapPx`；The whole is centered vertically within the screen。
     */
    fun centered(): MenuVerticalLayout {
        val total = barHeight + topGap + previewHeight + gapPx + panelHeight
        val top = ((screenHeight - total) / 2).coerceAtLeast(marginPx)
        return MenuVerticalLayout(
            barTop = top,
            previewTop = top + barHeight + topGap,
            panelTop = top + barHeight + topGap + previewHeight + gapPx,
            mode = MenuPlacementMode.Compressed,
        )
    }

    /** mode 1 · message in situ，Three blocks arranged around the anchor point。*/
    fun inPlace(anchorTop: Int): MenuVerticalLayout = MenuVerticalLayout(
        barTop = anchorTop - topGap - barHeight,
        previewTop = anchorTop,
        panelTop = anchorTop + previewHeight + gapPx,
        mode = MenuPlacementMode.InPlace,
    )

    /** mode 2 · Not enough above → Overall move down to fill the gap。*/
    fun shiftDown(anchorTop: Int, deficit: Int): MenuVerticalLayout =
        shifted(anchorTop + deficit, MenuPlacementMode.ShiftDown)

    /** mode 3 · Not enough below → Generally speaking, filling the gap（IM highest frequency）。*/
    fun shiftUp(anchorTop: Int, deficit: Int): MenuVerticalLayout =
        shifted(anchorTop - deficit, MenuPlacementMode.ShiftUp)

    /**
     * mode 4 the real arrangement of：Not enough space physically（The message is higher than the availability zone）The secret of time。
     *
     * ## User 2026-12-17 rules
     *
     * > 「Calculated based on the position of the long press on the message，Ensure that emoticons and menus can be displayed both above and below，
     * >  At the same time, ensure that the spacing between the message bodies in the two distance pop-up windows is consistent.，Can't express faces very close to each other，
     * >  The menu is far away」
     *
     * So when you pocket the bottom, you no longer stick to the top and bottom.，Rather：Emoticon sticker top、Operation column bottom，
     * The message block is in between**center**——Take the upper and lower clearance**same one**compressible value，instead of
     * One pressed 0、The other one stays big。Even if I can't let go，It is also visually symmetrical。
     */
    fun compressed(): MenuVerticalLayout {
        val barTop = marginPx
        val panelTop = screenHeight - marginPx - panelHeight
        // It can be placed between the bottom of the emoticon bar and the top of the operation column「news + Two equal gaps above and below」。
        val innerSpace = panelTop - (barTop + barHeight)
        // The upper and lower gaps are equal：Subtract the message height from the inner space and divide it in half between the upper and lower parts.。
        // When the message itself is higher than the inner space gap is negative——here**Not caught 0**，
        // But let gap keep this negative：The message will be pressed on the emoticon bar and operation bar at the same time，
        // The upper and lower overflows are still equal（Symmetrical cutting），There won’t be a situation of being empty and being pressed at the same time.。
        val gap = (innerSpace - previewHeight) / 2
        val previewTop = barTop + barHeight + gap
        return MenuVerticalLayout(
            barTop = barTop,
            previewTop = previewTop,
            panelTop = panelTop,
            mode = MenuPlacementMode.Compressed,
        )
    }

    /**
     * Pan `previewTop` general arrangement after：**Three pieces of overall translation，The upper and lower clearance is always maintained gapPx**。
     *
     * ## User 2026-12-17 rules
     *
     * > 「At the same time, ensure that the spacing between the message bodies in the two distance pop-up windows is consistent.，Can't express faces very close to each other，
     * >  The menu is far away」
     *
     * use「plus one dy」Achieve overall translation，`barTop` / `panelTop` All by
     * `previewTop` Calculate by adding and subtracting fixed amounts——**The distance is always topGap / gapPx**，
     * No matter how much you pan, one side will not become closer and the other will be far.。
     *
     * ## feasible interval of translation
     *
     * Let all three pieces fall `[margin, screenHeight − margin]` The conditions within are：
     * ```
     * barTop    ≥ margin                → previewTop ≥ margin + bar + topGap
     * panelTop  + panelHeight ≤ Available bottom  → previewTop ≤ screenHeight − margin − panelHeight − gap
     * ```
     * The feasible interval may be empty（The news is too high，The total of three pieces cannot be accommodated.）——Then there will be no more forced clamping
     * to cross the line，But return「Emoticon sticker top / Operation column bottom」welt pocket bottom，
     * At this time the gap remains equal gapPx，It’s just that the message itself has been cut。
     */
    private fun shifted(previewTopInput: Int, mode: MenuPlacementMode): MenuVerticalLayout {
        val minPreviewTop = marginPx + barHeight + topGap
        val maxPreviewTop = screenHeight - marginPx - panelHeight - gapPx
        val previewTop = previewTopInput.coerceIn(minPreviewTop, maxPreviewTop)
        val barTop = previewTop - topGap - barHeight
        val panelTop = previewTop + previewHeight + gapPx
        return MenuVerticalLayout(barTop, previewTop, panelTop, mode)
    }
}


/**
 * secondary panel**ideal top**：Align the top of the first level 2 a item，**No screen clipping**。
 *
 * ## Why should we distinguish「ideal location」and「final position」
 *
 * `secondaryPanelTop` The results will be clipped into the visible area of the screen。But the caller also needs to know
 * **Original alignment position**——It can only be calculated by taking the original value「How much does the second level exceed?」，
 * Then decide how much to move the message and emoticon area up（User 2026-12-09 request）。
 *
 * If you directly use the clamped value to calculate the overflow，The result is always 0：Because the clamping itself
 * Already pressed it into the screen，It seems「no overflow」，But the price is that the second level is separated from the first level. 2 item。
 *
 * So split it into two functions：
 * - [secondaryPanelIdealTop]：pure alignment，No gripping（This function）
 * - [secondaryPanelTop]：Clamp the screen based on the ideal value
 */
internal fun secondaryPanelIdealTop(
    primaryPanelTop: Int,
    itemHeight: Int,
    itemGap: Int,
): Int = primaryPanelTop + itemHeight + itemGap

/**
 * Vertical position of secondary panel：**Align the top of the first level 2 a item**，and clip it into the visible area。
 *
 * ## User 2026-12-09 final confirmation
 *
 * > 「When displaying at the second level, align it with the second one at the first levelitemtop」
 *
 * ## why not「Align bottom edge」（My previous wrong implementation）
 *
 * screen 19 There are two conditions in**established at exactly the same time**，Therefore, I misjudged that the bottom edge was aligned.：
 *
 * ```
 * Level 1 160×272 @ t=0，Level 2 150×222 @ t=50
 *     Flush bottom edge：  50 + 222 = 272 = First level bottom
 *     Alignment2item： 50 + 12  = 62 = first level item2Top
 * ```
 *
 * But aligning the bottom edge has fatal consequences：**When the number of secondary terms increases, it grows upward.**。
 * Level 2 is the most 6 item（`SECONDARY_MAX_ITEMS`），high **322** > Level 1 272，
 * So：
 *
 * ```
 * Level 2 top = First level bottom − 322 = 272 − 322 = −50
 *                   ⇒ Top exceeds 50dp，Press directly to the message area
 * ```
 *
 * Actual screenshots confirm this phenomenon：「point More Then it automatically moves up to cover the message content.」。
 *
 * Aligning at the top will naturally not overwhelm the message.——Second level from first level 2 item start**down**long。
 *
 * ## Calculate
 *
 * The secondary panel itself has 12dp Upper inner distance，It will push the first item down one more。
 * to let「First item top」Align「First level 2 Top of item」，The inner distance needs to be reduced from the top of the panel：
 *
 * ```
 * Secondary panel top = (First level panel top + inner distance + Xiang Gao + spacing between items) − Secondary inner distance
 *                       = First level panel top + Xiang Gao + spacing between items        （Internal distances cancel each other out）
 * ```
 *
 * screen 19 Check calculation：`0 + 48 + 2 = 50` ✔ Consistent with the design draft。
 *
 * @return Secondary panel top（Clamped back to viewable area；It is up to the caller to determine whether the alignment is therefore out of alignment.）
 */
internal fun secondaryPanelTop(
    primaryPanelTop: Int,
    itemHeight: Int,
    itemGap: Int,
    secondaryHeight: Int,
    screenHeight: Int,
    marginPx: Int,
): Int {
    val aligned = secondaryPanelIdealTop(primaryPanelTop, itemHeight, itemGap)

    val lo = marginPx
    val hi = (screenHeight - marginPx - secondaryHeight).coerceAtLeast(lo)
    return aligned.coerceIn(lo, hi)
}

/**
 * When the emoticon reply panel is expanded，whole floating layer（Emoticon bar / news / Operation panel）Cumulative amount that needs to be moved down additionally。
 *
 * ## User 2026-12-17 set rules
 *
 * > 「When clicking More in the emoticon box to expand the list，Calculate whether the area above is sufficient，
 * >  If it’s not enough, move the whole thing down to ensure there’s enough space for the expression list above.，Subsequent retracting will keep the position unchanged.」
 *
 * That is：
 * 1. **When expanded**：Align the bottom edge of the panel with the bottom edge of the emoticon bar（`panelTop = barBottom − panelHeight`）。
 *       if `panelTop < 0`，Description「top of screen → Bottom edge of emoticon bar」The panel cannot be placed at this height，
 *       notch = `-panelTop`。This whole floating layer（Emoticon bar、Message preview、Operation column）Move the gap value down together，
 *       The panel can completely fall into the screen，And the bottom edge is still aligned with the original expression bar。
 * 2. **When retracted**：Keep accumulated downward movement，**If you don't move up, move it back.**——Avoid floating layer「jump back」。
 * 3. **reopen / Close menu**：Cumulative amount cleared（Managed by upper-level state）。
 *
 * @param barBottomPx Bottom edge of emoticon bar Y（Pixel，Relative to the top of the floating layer）；<= 0 Said it hasn’t been measured yet
 * @param panelHeightPx Expand panel height（Pixel）
 * @param expanded Is it currently in「Panel expansion」Status
 * @return The amount of downward movement that needs to be accumulated this time（px）；When there is no need to move down, it is 0
 */
internal fun emojiPanelShiftDown(
    barBottomPx: Int,
    panelHeightPx: Int,
    expanded: Boolean,
): Int {
    if (!expanded || barBottomPx <= 0) return 0
    val panelTop = barBottomPx - panelHeightPx
    return (-panelTop).coerceAtLeast(0)
}

/**
 * The final downward movement of the entire floating layer when the panel is expanded.：**only increase but not decrease**。
 *
 * Cumulative amount taken during expansion period「Already accumulated value」with「This gap」The greater of；
 * After retracting（expanded=false）The existing accumulated value will be used and not recycled.。
 *
 * @param accumulatedPx The accumulated downward movement amount
 * @param barBottomPx Bottom edge of emoticon bar（Pixel）
 * @param panelHeightPx Panel height（Pixel）
 * @param expanded Whether to expand
 */
internal fun accumulateEmojiShiftDown(
    accumulatedPx: Int,
    barBottomPx: Int,
    panelHeightPx: Int,
    expanded: Boolean,
): Int {
    val required = emojiPanelShiftDown(barBottomPx, panelHeightPx, expanded)
    return maxOf(accumulatedPx.coerceAtLeast(0), required)
}

/**
 * Unified computing expression panel/Top safety constraints for shortcut rows。
 * The panel is above the shortcut row，So you can't just constrain the shortcut row itself。
 */
internal fun reactionBarTopMinForPanel(
    safeTopPx: Int,
    panelHeightPx: Int,
    barHeightPx: Int,
): Int = safeTopPx + (panelHeightPx - barHeightPx).coerceAtLeast(0)

/** The final top of the panel when anchored by the bottom edge of the shortcut row。*/
internal fun reactionPanelTop(
    barBottomPx: Int,
    panelHeightPx: Int,
): Int = barBottomPx - panelHeightPx
