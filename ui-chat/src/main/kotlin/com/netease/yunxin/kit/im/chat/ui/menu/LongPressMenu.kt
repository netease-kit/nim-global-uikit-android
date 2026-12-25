package com.netease.yunxin.kit.im.chat.ui.menu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Density
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.message.NIMessage
import com.netease.yunxin.kit.chatcore.message.UnicodeEmojiCatalog
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import com.netease.yunxin.kit.im.chat.ui.LongPressAction
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.reaction.ReactionIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.random.Random

/** Formatting the duration of action items = None。The following rewrites the entry signature and internal implementation。*/

/**
 * The menu that pops up after long pressing the message。
 *
 * ## structure（✅ Design draft screen 15，screen 19 Supplementary menu items；2026-12-08 User changed to two levels）
 *
 * three pieces，from top to bottom：
 * 1. **Emoticon line** 351×56，rounded corners 40，7 slot（6 expression + 1 a「More」）
 * 2. **Long pressed message**（by the caller with [content] incoming，Draw it again in the floating layer）
 * 3. **Operation column** 160 wide，Each item 128×48
 *
 * ## The operation column is divided into two levels（User 2026-12-08 Specify）
 *
 * | Hierarchy | item |
 * |---|---|
 * | Level 1（Default） | Reply / forward / Delete / Withdraw / More |
 * | Level 2（point「More」） | Copy / mark / Multiple choice / Collection / Other advanced items |
 *
 * point「More」Yes**replace**content instead of appending——see [ChatUiState.menuMoreExpanded]。
 *
 * ## Why should the message body be drawn again here?
 *
 * That blue bubble in the design draft is not「The original news came out」，Rather**Copy to floating layer and redraw**。
 * Because there is a pure white mask underneath（[ChatMetrics.LongPressMenu.SCRIM_COLOR]），
 * The original message has been covered up。Copy it to the floating layer，It is visually「float」Get up。
 *
 * ## 「More」slot（Emoticons 7 grid）
 *
 * User 2026-12-08 Designated `Nav (3).svg`（four-way arrow），Click it to open the full expression panel。
 *
 * ## Unavailable items：Gray out instead of hiding
 *
 * by [LongPressAction.isAllowedFor] Judgment「Does this news make sense?」——
 * meaningless**does not appear**（Show text message「Play voice」It's noise）。
 *
 * And「Makes sense but is currently unavailable」（If the switch is not turned on、No permission）should**Shown but grayed out**：
 *
 * - hide → Users don’t know this feature exists，I even thought I missed it
 * - Ash → Users can understand「Not supported yet」，Won't take it as bug
 * - Available but not responding → Users will click repeatedly，Finally come to complain
 */
@Composable
fun LongPressMenu(
    /** Long pressed message，Determine which action items appear in the menu*/
    message: NIMessage,
    /** Message rectangle on screen（Pixel）。Zero value means「Don't know the location」，The menu is now centered*/
    anchor: Rect,
    /** Click on an emoticon*/
    onReaction: (index: Long) -> Unit,
    /** Click on the emoticon line 7 grid「More」，Open the full expression panel*/
    onMoreEmoji: () -> Unit,
    /** Click an action item*/
    onAction: (LongPressAction) -> Unit,
    /** Click mask blank to close*/
    onDismiss: () -> Unit,
    /**
     * Whether the secondary menu is expanded。
     *
     * by `ChatUiState.menuMoreExpanded` provide，`LongPressAction.More`
     * The click is converted by the caller to toggle this value。
     */
    moreExpanded: Boolean = false,
    /**
     * Whether the full emoticon panel is being displayed。
     *
     * for true time**Hide the entire line of emoticons**（User 2026-12-08 request）——
     * The panel has spread out all the expressions，There is another row of quick selections above, and there will be two sets of expressions to choose from.，
     * And the panel will press the lower half of it，reveal afterimage。
     */
    emojiPanelOpen: Boolean = false,
    /**
     * Show only emoticons、Do not show action items（Align old projects `ChatPopMenu.showEmojiOnly`）。
     *
     * ## when to use
     *
     * Click below the bubble「+」icon。old project `showEmojiOnly` practices：
     * ```java
     * reactionOnly = true;
     * recyclerView.setVisibility(View.GONE);   // Hide action item list
     * reactionGrid.setVisibility(View.VISIBLE); // Leave only the expression grid
     * ```
     *
     * Semantically more reasonable：user point「+」I just want to pick an expression，
     * Play a bunch of「Copy/forward/Withdraw」Being around makes people hesitate。
     *
     * ## with [emojiPanelOpen] The difference
     *
     * - [emojiPanelOpen]：Complete expression panel（112 a）Whether to expand，**stack on top**
     * - [emojiOnly]：**The entire floating layer only contains expressions**，No action column
     *
     * Both are orthogonal：can be「only expressions + full panel」，It can also be
     * 「full menu + Panel expansion」（Long press and click 7 grid「More」）。
     */
    emojiOnly: Boolean = false,
    /**
     * When the expression panel cannot fit，The distance the message block needs to move down（Pixel）。
     *
     * ## Source（User 2026-12-09 request）
     *
     * > 「If the required level of the expression list is not enough，The message position moves down」
     *
     * Expression panel should be maintained「Align the bottom edge of a single line emoticon」。when「top of screen → Quick line bottom」
     * When the panel cannot be installed at this height，The top of the panel will be counted as a negative number。
     *
     * The early approach was to put the panel `coerceIn(0, …)` Press hard to the top of the screen——The consequence is that the panel is covered
     * Emoticon line and message above，Users can neither see which item they are operating on，I can't see my expression clearly either。
     *
     * Now change to：**The gap is borne by the message block**。The caller calculates the gap and passes it here，
     * `layoutVertically` message block（and the operation column below it）Move this amount down as a whole，
     * The panel is fully displayed and the bottom edge is still aligned。
     *
     * for 0 Indicates that the panel can be placed，No need to give way。
     */
    emojiPanelShiftDownPx: Int = 0,
    /**
     * Which action items are currently**Not available**（Shown but grayed out）。
     *
     * with「does not appear」See the class annotation for the difference.。Empty means all are available。
     *
     * ## Why is it given by the caller
     *
     * Availability depends on configuration switches（Such as `EnablePinMessage` Wait）
     * with permissions（Only the group leader can ban all members.），these are UI layer/Configuration layer knowledge，
     * The data layer should not know。UI The calculation is done and passed in，This is only responsible for rendering。
     */
    disabledActions: Set<LongPressAction> = emptySet(),
    /**
     * Report back after layout is completed「The bottom edge of the shortcut emoticon row Y coordinates」（Pixel，Relative to the top of the floating layer）。
     *
     * ## Purpose（User 2026-12-09 request）
     *
     * > 「Click+When displaying the emoticon list，The bottom position of the emoticon list remains the same as the single-line emoticon.」
     *
     * Expand the complete expression panel to**Align bottom edge to the bottom edge of this row**，So the caller must know
     * Where does the shortcut line fall? Y——it consists of `layoutVertically` dynamic calculation decision，
     * Hard-coded constants（original `TOP_OFFSET = 89dp`）Not right。
     *
     * When the shortcut row is hidden（Panel is expanded）return `null`，The caller can retain the last value。
     */
    onEmojiBarBottom: (Int?) -> Unit = {},
    emojiBarTopMinPx: Int = 0,
    /**
     * The body of the long-pressed message（The repainted piece in the floating layer）。
     *
     * ## Why is it called `content` and put it last
     *
     * Compose two hard agreements（lint `ComposableLambdaParameterNaming` /
     * `ComposableLambdaParameterPosition`）：
     *
     * 1. Composable lambda parameters**Must**named `content`
     * 2. must be placed**the last one**parameters，in order to use trailing lambda Grammar
     *
     * Failure to comply will not result in compilation failure.，But the compiler cannot optimize it into `ComposableLambda`，
     * Each reorganization will create a new lambda Example，Causes all subkeys to be reorganized。
     */
    content: @Composable () -> Unit,
) {
    // Level 1**always show**；「More」Whether to expand or not only determines whether there is an additional secondary panel on the right side.。
    //
    // Why not mutually exclusive switching?：User 2026-12-08 correct——「Click more to display on the right
    // one item List display」。Level 1 remains in place，Users have reference points，
    // You can also order it again「More」put it away。
    val primaryActions = ChatMetrics.LongPressMenu.primaryActionsFor(message)
    val secondaryActions = if (moreExpanded) {
        ChatMetrics.LongPressMenu.otherActionsFor(message)
    } else {
        emptyList()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            // 2026-12-17 User clear：Long press the pop-up window background to white + 0.7 Transparency，
            // and cover to full screen（With status bar、Bottom system area）。
            //
            // with general pop-ups `NIMTheme.DialogScrim` separate：Fixed to use white here
            // translucent matte，The underlying message is 30% vaguely revealed；Messages redrawn in overlays remain opaque，
            // Easy to identify the current long press object。
            //
            // 2026-12-17 User confirmation solution E（Pseudo frosted glass）：on white 0.7 superimposed on top
            // radial gradient（center bright、Dark all around）+ Fine noise（Frosted particles），full API consistent、
            // No additional performance overhead。see [drawFrostedBackdrop]。
            .drawFrostedBackdrop()
            // Click blank to close。Place on the entire mask instead of the content，
            // It can be turned off anywhere，conform to「Click outside to close」general expectations。
            // No need for water ripples on the mask：Click on a blank space and the entire screen will be covered.，
            // A circle of ripples looks dirty instead
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        // Use custom Layout Place four pieces：
        //   - Emoticon line and message preview belong to the same category「content area」，Align horizontally
        //   - First level post content area（Design draft：The panel is to the right below the bubble）
        //   - Secondary column posted on the other side of the screen，Align to top of first-level column
        //   - Try to maintain the original position as much as possible with the anchor point as the center.，If there's not enough space, move it up./move down
        MenuLayout(
            anchor = anchor,
            // User 2026-12-17：News to the left/Keep right to follow the direction of the message（Received to the left，I sent it to the right）
            isSelf = message.isSelf,
            // When expanding the full expression panel**Hide entire row**（User 2026-12-08 request）。
            //
            // Why hide instead of keep?：The panel itself has been 112 All expressions spread out，
            // Hang another line above 6 A quick selection of emoticons，Users will see two sets of emoticons、Don't know which one to order，
            // Moreover, the lower half pressed by the panel will be exposed a little.，like incomplete UI。
            // Shortcut rows remain as measurement anchors when the panel is expanded。The panel draw layer covers it above，
            // So users don’t see duplicate content，But the layout can continue to provide real bottom coordinates。
            // Like this from the message bubble「+」When opening, it will not be fixed first. TOP_OFFSET Render one frame and then jump to the real position。
            emojiBar = {
                EmojiBar(
                    onReaction = onReaction,
                    onMore = onMoreEmoji,
                )
            },
            preview = content,
            // emojiOnly Do not draw the action item column when（old project showEmojiOnly of
            // `recyclerView.setVisibility(GONE)`）。
            //
            // ⚠️ Pass zero size Spacer instead of null：
            // `MenuLayout` Internally `measurables[i]` Index to get child elements，
            // One less child will cause the subsequent secondary panel to fetch the wrong element。
            // Spacer Dimensions are 0，Keep the index unchanged，Doesn't take up space。
            actionPanel = if (emojiOnly) {
                { Spacer(Modifier.size(0.dp)) }
            } else {
                {
                    ActionPanel(
                        actions = primaryActions,
                        disabled = disabledActions,
                        // 「mark」The copy will be switched depending on whether it is currently marked or not.（mark / Unmark）
                        marked = message.isMarked,
                        width = ChatMetrics.LongPressMenu.ACTION_PANEL_WIDTH,
                        onAction = onAction,
                    )
                }
            },
            secondaryPanel = if (emojiOnly || secondaryActions.isEmpty()) {
                null
            } else {
                {
                    ActionPanel(
                        actions = secondaryActions,
                        disabled = disabledActions,
                        marked = message.isMarked,
                        width = ChatMetrics.LongPressMenu.ACTION_PANEL_WIDTH_SECONDARY,
                        onAction = onAction,
                    )
                }
            },
            onEmojiBarBottom = onEmojiBarBottom,
            emojiBarTopMinPx = emojiBarTopMinPx,
            emojiPanelShiftDownPx = emojiPanelShiftDownPx,
        )
    }
}


/**
 * Horizontal position of first-level columns and message blocks。
 *
 * @param contentLeft content area（Emoticon line / news）left
 * @param contentWidth Content area width
 * @param primaryLeft Level 1 column left
 * @param primaryOnRight Is level one to the right?
 */
internal data class HorizontalPlacement(
    val contentLeft: Int,
    val contentWidth: Int,
    val primaryLeft: Int,
    val primaryOnRight: Boolean,
)

/**
 * Figure out the content area、message block、The horizontal position of the first-level column。
 *
 * ## rules
 *
 * The entire content is posted on the side where the anchor point is located：The messages you send are on the right half of the screen → All to the right，
 * The other party sent it on the left half of the screen → All to the left。This way the menu won’t span the entire screen，Will not leave the quilt
 * Long press message is too far away。
 *
 * ## ⚠️ The welt direction of the first-level column must follow `onRight` go
 *
 * Old implementation writes unconditionally `primaryLeft = contentLeft + contentWidth - panelWidth`，
 * That is**Always post to the right of the content area**。So：
 *
 * ```
 * The message sent by the other party（onRight = false）
 *     contentLeft = 8（Paste left）
 *     primaryLeft = 8 + 344 − 160 = 192  ← Went to the right
 * ```
 *
 * Level 1 should be on the left but appears on the right，Immediately afterwards `secondaryPanelLeft` Basis
 * `primaryOnRight=false` Put the second level in「First level right」（356dp），
 * **fly directly out 360dp screen**。
 *
 * What the user sees is「point More The next level is gone」——The first level position is wrong、Level 2 is off screen。
 *
 * ## Must be used when leaning to the right `preferredMarginPx`，Cannot be used `effectiveMargin`
 *
 * `effectiveMargin` Yes「The remaining margin after the emoticon bar is centered」：
 * ```
 * 360 screen、Article 344 → (360−344)/2 = 8
 * ```
 * it is better than SCREEN_MARGIN(12) small，So `screenWidth − effectiveMargin` = 352，
 * and「Paste the right edge of the content area」exactly the same——**If you change it, it means you haven’t changed it.**。
 *
 * use `preferredMarginPx` Only then can the menu truly retreat to the inside of the screen margins.：
 * ```
 * 360 − 12 − 140 = 208（left edge），right edge 348
 * ```
 *
 * ## why not「Align message right edge」
 *
 * The message block itself is attached to the right edge of the content area.，The right edge of the content area = Right edge of emoticon bar，
 * The three are inherently equal，write「Align message right edge」is an equivalent transformation，no visual effects。
 */
internal fun horizontalPlacement(
    anchorCenterX: Float,
    screenWidth: Int,
    contentWidth: Int,
    barWidthPx: Int,
    barWidthDesignPx: Int,
    preferredMarginPx: Int,
    panelWidthPx: Int,
    /** The actual width of the message bubble。0 Indicates unknown，For return contentWidth*/
    previewWidthPx: Int = 0,
    /**
     * The true left and right borders of the message bubble on the screen（Pixel）。
     *
     * Use it to judge when it is valuable「Keep left or right」：**left margin ≤ right margin → Keep left**。
     * No need center（`anchorCenterX`）judge：
     * Long message received（Group chat with avatar slot）Bubbles are very wide，center will cross the center line of the screen，
     * press center will be misjudged as「Keep right」——User 2026-12-17 feedback
     * 「Long press the received long message in the pop-up window，Messages are displayed to the right」That's the problem。
     */
    anchorLeftPx: Int? = null,
    anchorRightPx: Int? = null,
    /**
     * Did you send the message yourself?（User 2026-12-17 final confirmation）。
     *
     * 「Long press the received long message in the pop-up window，Messages are displayed to the right，It should be kept to the left according to a fixed distance.」
     * → Keep left/Keep right**Follow the message directly**：`isSelf = true` Keep right，Otherwise keep to the left。
     * no more geometry（center or left and right margins）to infer——Received long messages even if the bubble is very wide、
     * Center crosses the center line of the screen，Must also stay to the left。
     */
    isSelf: Boolean? = null,
): HorizontalPlacement {
    val onRight = if (isSelf != null) {
        isSelf
    } else if (anchorLeftPx != null && anchorRightPx != null) {
        screenWidth - anchorRightPx < anchorLeftPx
    } else {
        anchorCenterX > screenWidth / 2f
    }
    // The margins of the emoticon line can be centered when the design draft is full width.；If it is narrowed, use adaptive margins.
    val effectiveMargin = if (barWidthPx == barWidthDesignPx) {
        (screenWidth - barWidthPx) / 2
    } else {
        preferredMarginPx
    }
    val contentLeft = if (onRight) {
        (screenWidth - contentWidth - effectiveMargin).coerceAtLeast(effectiveMargin)
    } else {
        effectiveMargin
    }

    // Align the right margin of the screen to the right，Paste the left margin of the screen to the left（Derivation see function KDoc）
    val rawPrimaryLeft = if (onRight) {
        screenWidth - preferredMarginPx - panelWidthPx
    } else {
        contentLeft
    }

    // Keep everything in mind：Ensure that the panel is completely within the screen
    val primaryLeft = rawPrimaryLeft.coerceIn(
        minimumValue = preferredMarginPx,
        maximumValue = (screenWidth - preferredMarginPx - panelWidthPx)
            .coerceAtLeast(preferredMarginPx),
    )

    return HorizontalPlacement(
        contentLeft = contentLeft,
        contentWidth = contentWidth,
        primaryLeft = primaryLeft,
        primaryOnRight = onRight,
    )
}

/**
 * Emoticon line width and margins。
 *
 * @param widthPx actual width（May be narrowed by the screen）
 * @param designPx Design draft width 351dp
 * @param marginPx screen margins（at least 8）
 */
internal data class EmojiBarSize(
    val widthPx: Int,
    val designPx: Int,
    val marginPx: Int,
)

/**
 * Calculate the width and margin of the emoticon line。
 *
 * ## Why are margins「at least 8，most 25」
 *
 * Design draft canvas 402dp、Emoticon line 351dp，Leave on each side 25.5dp。
 * The screen width of this machine is only 361dp，`351 + 25.5×2 = 402` Can't fit。
 *
 * The early writing was「screen width - 12×2 = 337」，Narrowed the expression line 14dp，
 * result 7 The spacing between grooves is determined from the design draft 52.5dp fall to 40dp。
 *
 * The right choice：**Emoticon line width takes precedence**，Margins make it adaptive——
 * Use it if the screen is wide enough 25 margin（Fit design draft），If it's not enough, reduce it to 8，
 * If it’s not enough, narrow down the expression line itself。
 *
 * ## why the parameter is px
 *
 * it is a top level function，No `Density`（`roundToPx()` Yes `Density` extension），
 * So the caller is `Layout` Convert it in the scope and then pass it in.。
 */
internal fun emojiBarWidth(
    screenWidth: Int,
    designPx: Int,
    screenMarginPx: Int,
): EmojiBarSize {
    val marginPx = minOf(
        screenMarginPx,
        (screenWidth - designPx) / 2,
    ).coerceAtLeast(MIN_MARGIN_PX)
    return EmojiBarSize(
        widthPx = minOf(designPx, screenWidth - marginPx * 2).coerceAtLeast(0),
        designPx = designPx,
        marginPx = marginPx,
    )
}

/** Emoticon line / news / standard spacing between action columns（dp）。in Layout Used inside `roundToPx()` Conversion*/
internal val GAP_DP = 12.dp

/**
 * The minimum gap allowed for compression when there is insufficient space。
 *
 * 0 Already equal to「clinging」，If you press it again, it will overlap.（Overlap will make the three pieces look like one）。
 * use dp instead of px：under different densities「clinging」The physical meaning of。
 */
internal val MIN_GAP_DP = 0.dp

/**
 * extreme cases（The message is taller than the entire screen）The minimum height that the message block must be exposed。
 *
 * 24dp ≈ The height of a line of small characters。less than this amount，Not visible to users「This is the one I just long-pressed」，
 * The floating layer is lost「Prompt operation object」role。
 */
internal val MIN_PREVIEW_VISIBLE_DP = 24.dp

/**
 * Minimum height of operation column。
 *
 * 160dp ≈ 3 item（12 Top and bottom padding + 48×3 = 156）。No matter how short the user is, they will have to scroll for a long time to see it.
 * No. 4 item，It’s better to make the message block less revealing.——The operability of the menu takes precedence over the complete presentation of the message。
 */
internal val PANEL_MIN_HEIGHT_DP = 160.dp

/**
 * Operation column height limit。
 *
 * 400dp ≈ 8 item。If it exceeds this height, the panel will take up more than half of the screen.，At this time the user's attention
 * should be in the message itself，rather than on a long menu。
 */
internal val PANEL_MAX_HEIGHT_DP = 400.dp

/**
 * The horizontal spacing between primary and secondary columns when they are side by side。
 *
 * ✅ **12dp（User 2026-12-09 Specify）**
 *
 * > 「The spacing between the first and second menu levels is reduced，Spacing is set to12dp」
 *
 * ## Version history
 *
 * - initially 8dp：press「clear separation」intuition，Does not match the design draft
 * - Change to 4dp：Design draft screen 19 Actual measurement（`Level 1 0..160`，`Level 2 164`，Poor 4）
 * - **now 12dp**：4dp too close，The rounded corners of the two panels are almost touching，Can't tell it's two layers。
 *     12dp It can also make the boundary between the two levels clear，It won't be stretched like the old implementation. 184dp。
 *
 * Note：This value only serves「Can visually distinguish two pieces」，Not an alignment base——
 * There are other rules for the vertical position of the second level（Align level one 2 item，see `secondaryPanelTop`）。
 */
internal val SECONDARY_GAP_DP = 12.dp

/**
 * The horizontal misalignment of the secondary column pressing on the primary column when the screen is narrow。
 *
 * When two columns cannot fit，The second level cannot directly cover all the content of the first level.——stagger 12dp enables users
 * See the edge of level one，know「There is another layer below」，Turn off the second level and come back.。
 */
internal val SIDE_OVERLAP_DP = 12.dp

/**
 * Emoticon line：6 expression + 1 a「+」。
 *
 * ✅ Design draft：351×56，rounded corners 40，slot 40×40，icon 32×32，from inner left 12 start。
 *
 * ## Groove spacing is not fixed
 *
 * design draft x The coordinates are 12 / 64 / 117 / 169 / 221 / 274 / 326，
 * Difference 52、53、52、52、53、52 —— Yes「Divide equally」rather than fixed gap。
 *
 * So here we use `Arrangement.SpaceBetween` + Left and right inner distance 12 realize：
 * let 7 a 40 Wide grooves equally divided 351-24=327 available width，automatically get the same position。
 * The advantage is that there is no need to recalculate when the screen width changes. gap。
 */
@Composable
private fun EmojiBar(
    onReaction: (index: Long) -> Unit,
    onMore: () -> Unit,
) {
    val menu = ChatMetrics.LongPressMenu
    val indexes = UnicodeEmojiCatalog.quickEntries.map { it.wireId }

    Row(
        modifier = Modifier
            // ══ content adaptive width + rounded border shadow（User 2026-12-09）══
            //
            // > 「Single line shortcut expression with border and shadow」
            // > 「The width and height of the bar are adaptive according to the content」
            //
            // ## Width is no longer fixed 351
            //
            // The old implementation was `Fixed 351 + SpaceBetween Divide equally`，The distance is calculated passively。
            // Now change to `wrapContentWidth + Fixed 16dp spacing`：
            // ```
            // wide = inner distance 12×2 + icon 26×7 + spacing 16×6 = 302
            // ```
            // Benefits：Change icon/spacing/any number of items，The other two items are not affected。
            //
            // ## order shadow → clip → background → border
            //
            // with operation panel、Expression panels maintain the same visual language，
            // The three floating layers have the same appearance，Users will not feel that they are elastic layers from different sources.。
            .wrapContentWidth()
            .height(menu.EMOJI_BAR_HEIGHT)
            .shadow(
                elevation = menu.ACTION_PANEL_SHADOW,
                shape = RoundedCornerShape(menu.EMOJI_BAR_CORNER),
                clip = false,
                ambientColor = NIMTheme.colors.shadow,
                spotColor = NIMTheme.colors.shadow,
            )
            .clip(RoundedCornerShape(menu.EMOJI_BAR_CORNER))
            .background(NIMTheme.colors.surface)
            .border(
                width = menu.ACTION_PANEL_BORDER_WIDTH,
                // Shallow（User 2026-12-09「Border color is too dark」）：divider @ 40%
                color = NIMTheme.colors.divider.copy(alpha = menu.BORDER_ALPHA),
                shape = RoundedCornerShape(menu.EMOJI_BAR_CORNER),
            )
            .padding(
                horizontal = menu.EMOJI_BAR_PADDING_H,
                vertical = menu.EMOJI_BAR_PADDING_V,
            ),
        verticalAlignment = Alignment.CenterVertically,
        // Fixed 16dp Left and right spacing，No longer divide the remaining space equally
        horizontalArrangement = Arrangement.spacedBy(menu.EMOJI_BAR_ITEM_GAP),
    ) {
        indexes.forEach { index ->
            // ⚠️ Can't clip rounded rectangle（2026-12-09 Correction）
            //
            // It turned out to be `clip(RoundedCornerShape(ICON/2))`，rounded corners 13dp = radius，
            // equal to 26×26 The square frame is cut into**round**。
            //
            // Emoticon buttons are displayed directly Unicode encoding，The size is only based on the font rendering results and design draft constraints：
            // ```
            // 003.png: content 295×384，Leave space above and below 0
            // 005.png: content 384×384，Leave white space on all sides 0   ← completely fills the canvas
            // 021.png: content 384×384，Leave white space on all sides 0
            // ```
            // Content fills the canvas → When cut into a circle, the expression content in the four corners is cut off.，
            // What the user sees is「Expression cut off」。
            //
            // The emoticon itself is already a complete graphic（May come with round bottom），
            // No need to cut the outer layer again。only keep `clickable` Provide clicks。
            Box(
                modifier = Modifier
                    .size(menu.EMOJI_ICON_SIZE)
                    // Click only，without any cropping——Full display of emoticons
                    .clickable { onReaction(index) },
                contentAlignment = Alignment.Center,
            ) {
                ReactionIcon(index = index, size = menu.EMOJI_ICON_SIZE)
            }
        }

        // No. 7 slot：Entrance to expand the complete expression panel。
        //
        // ✅ User 2026-12-08 Designated `Nav.svg`（**Right cross +**）。
        // Original words：「When quickly replying to a single line display，More icons use this」——
        // 「Quick reply single line display」It refers to this line（only one line、6 A quick selection of emoticons）。
        //
        // ⚠️ Don't make peace `Nav (3).svg` mix：That belt 45° rotate，Yes X shape，
        // Shortcut line for expression details panel（see `ReactionDetailPanel`）。
        Box(
            modifier = Modifier
                .size(menu.EMOJI_ICON_SIZE)
                .clip(RoundedCornerShape(menu.EMOJI_ICON_SIZE / 2))
                .clickable { onMore() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = NIMTheme.icons.menu.quickMore.resolve(),
                contentDescription = stringResource(R.string.chat_emoji_more),
                tint = NIMTheme.colors.onSurface,
                modifier = Modifier.size(menu.EMOJI_MORE_ICON_SIZE),
            )
        }
    }
}

/**
 * Lower limit of screen margins（px）。
 *
 * Emoticon line press design draft 351dp full width，The margins on both sides are (screen width − 351) / 2；
 * This value will be very small on a narrow screen.，lower than 8px Just close to the edge，Very bad look and feel。
 */
internal const val MIN_MARGIN_PX = 8
/** Level 1 / Secondary panel measurement results*/
internal class PanelPlaceables(
    val primary: Placeable,
    val secondary: Placeable,
    val primaryWidthPx: Int,
    val hasSecondary: Boolean,
)

/**
 * Measure primary and secondary panels。
 *
 * ## Unified height limit
 *
 * For two levels**same one** `panelMaxH`（see [panelMaxHeight]）。If the height is different, it will look like two pieces
 * misaligned board，And when the user scrolls the first level, he cannot see how much is left in the second level.。
 *
 * ## The width varies according to the design draft
 *
 * Level 1 160（item 128）、Level 2 150（item 118）——screen 19 Actual measurement。
 * for「two-level alignment」And uniform width will leave a blank space on the right side of the second level。
 */
internal fun Density.measurePanels(
    primary: Measurable,
    secondary: Measurable,
    hasSecondary: Boolean,
    screenHeight: Int,
    screenWidth: Int,
    marginPx: Int,
    previewHeight: Int,
    gapPx: Int,
): PanelPlaceables {
    val menu = ChatMetrics.LongPressMenu
    val maxH = panelMaxHeight(
        screenHeight = screenHeight,
        marginPx = marginPx,
        barHeight = menu.EMOJI_BAR_HEIGHT.roundToPx(),
        previewHeight = previewHeight,
        gapPx = gapPx,
        minHeightPx = PANEL_MIN_HEIGHT_DP.roundToPx(),
        maxHeightPx = PANEL_MAX_HEIGHT_DP.roundToPx(),
    )
    val primaryW = menu.ACTION_PANEL_WIDTH.roundToPx()
    val secondaryW = menu.ACTION_PANEL_WIDTH_SECONDARY.roundToPx()
    val maxPanelW = (screenWidth - marginPx * 2).coerceAtLeast(primaryW)
    val primaryPlaceable = primary.measure(
        Constraints(minWidth = primaryW, maxWidth = maxPanelW, maxHeight = maxH),
    )
    val secondaryPlaceable = secondary.measure(
        Constraints(minWidth = secondaryW, maxWidth = maxPanelW, maxHeight = maxH),
    )
    return PanelPlaceables(
        primary = primaryPlaceable,
        secondary = secondaryPlaceable,
        primaryWidthPx = primaryPlaceable.width,
        hasSecondary = hasSecondary,
    )
}

/**
 * Long press the masked「Pseudo frosted glass」background（User 2026-12-17 Plan E）。
 *
 * ## Why isn't it really blurry?
 *
 * `Modifier.blur` can only be blurred**Drawn content itself**，The chat page on another layer below cannot be blurred.；
 * True background blurring required API 31+ of `RenderEffect` or window level
 * `backgroundBlurRadius`，This project minSdk 23 And long pressing the floating layer is not an independent window。
 * Used here「White translucent bottom + Fine noise」in**arbitrary API** Gives the look of frosted particles，
 * without increasing the level and performance overhead。
 *
 * ## composition（2026-12-17 User：Remove gray gradient，Leave only the noise，White bottom 0.8）
 *
 * 1. White bottom（[ChatMetrics.LongPressMenu.WHITE_SCRIM_ALPHA]，0.8）；
 * 2. Fine noise：random 1px point，Transparency
 *       [ChatMetrics.LongPressMenu.FROSTED_NOISE_ALPHA]，Simulated frosted particles。
 *
 * Noise is only recalculated when size changes（[drawWithCache]）。
 */
private fun Modifier.drawFrostedBackdrop(): Modifier = this.drawWithCache {
    val scrimAlpha = ChatMetrics.LongPressMenu.WHITE_SCRIM_ALPHA
    val noiseAlpha = ChatMetrics.LongPressMenu.FROSTED_NOISE_ALPHA
    val w = size.width
    val h = size.height
    // Pregenerated noise location（fixed seed，Avoid flickering on every frame reordering）。
    // Quantity is based on area（approx. 1 a / 1500px²），1080p approx. 2000 point，Density close to frosted glass。
    val random = Random(42)
    val noiseCount = ((w * h) / 1500f).toInt().coerceIn(400, 4000)
    val noisePoints = List(noiseCount) {
        Offset(random.nextFloat() * w, random.nextFloat() * h)
    }
    val noiseColor = Color.Black.copy(alpha = noiseAlpha)
    // 2026-12-17 User：remove gray（radial gradient）background、Keep only the noise。
    onDrawBehind {
        drawRect(Color.White.copy(alpha = scrimAlpha))
        drawNoise(noisePoints, noiseColor)
    }
}

private fun DrawScope.drawNoise(points: List<Offset>, color: Color) {
    points.forEach { p ->
        drawRect(color = color, topLeft = p, size = androidx.compose.ui.geometry.Size(1f, 1f))
    }
}
