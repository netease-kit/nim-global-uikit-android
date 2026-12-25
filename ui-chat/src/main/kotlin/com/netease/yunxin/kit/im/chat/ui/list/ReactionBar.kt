package com.netease.yunxin.kit.im.chat.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import com.netease.yunxin.kit.im.chat.ui.ReactionItem
import com.netease.yunxin.kit.im.chat.ui.UnknownReactionItem
import com.netease.yunxin.kit.im.chat.ui.reaction.ReactionIcon
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn

/**
 * message bubble**below**emoticon reply。
 *
 * ## structure（User 2026-12-10 + Design draft `341:5315`）
 *
 * ```
 * [😊+] [😀 8] [❤ 26]     ← The first fix is「Quickly add emoticons」entrance
 * [👍 3]                    ← Wrap when width is exceeded，Pave all
 * ```
 *
 * - **first position**always [QuickAddChip]：Click it to open the quick emoticon panel
 * - There are already expressions behind it chip：Click it to give yourself a vote / Cancel
 * - Line wrap all flattened，Not folded、Not added「+N」（User 2026-12-09 decision making）
 *
 * ## All dimensions are from the design draft（node `341:5412`）
 *
 * | item | value | Source |
 * |---|---|---|
 * | chip high | 26 | padding 4 + expression 18 + padding 4 |
 * | expression | 18×18 | RECTANGLE w/h = 18 |
 * | chip inner distance | 4（four sides） | `padding {l:4,r:4,t:4,b:4}` |
 * | icon↔numbers | 4 | Row `gap = 4` |
 * | chip spacing | 4 | Emoji container `gap = 4` |
 * | rounded corners | full circle | `cornerRadius = 20` ≥ high/2 |
 * | background color | `#EFF1F4` | fills |
 * | Stroke | `#FFFFFF` 1dp | strokes |
 * | Move up as a whole | 12 | Emoji container `y = -12` |
 *
 * ## Why move up offset + layout combination
 *
 * Simple `offset(y = -12.dp)` Only move the drawing position，**The layout occupancy remains unchanged**，
 * will be left below 12dp blank，Looks better than the design draft「far」。
 *
 * `Modifier.padding(bottom = -12.dp)` not be Compose accept（Negative values are coerce Arrive 0），
 * So use `layout { }` Manually reduce your own height 12，Let the brothers below stick close to you。
 *
 * @param reactions Aggregated expression list（According to the number of people/Time sorting）
 * @param onReactionClick Expression chip：callback index，Determined by the caller「add one vote / Cancel」
 * @param onAddClick Click the first one「Quickly add emoticons」entrance
 */
@Composable
internal fun ReactionBar(
    reactions: List<ReactionItem>,
    onReactionClick: (Long) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (reactions.isEmpty()) return
    val m = ChatMetrics.ReactionBar
    val lift = with(androidx.compose.ui.platform.LocalDensity.current) { m.LIFT.roundToPx() }

    FlowRow(
        modifier = modifier
            .offset(y = -m.LIFT)
            // Negative padding The equivalent implementation of：subtract its own height lift，Let the brothers below stick close to you。
            // use layout instead of padding，because Modifier.padding will put negative values coerce Arrive 0。
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, (placeable.height - lift).coerceAtLeast(0)) {
                    placeable.placeRelative(0, 0)
                }
            },
        horizontalArrangement = Arrangement.spacedBy(m.ITEM_GAP),
        verticalArrangement = Arrangement.spacedBy(m.ROW_GAP),
    ) {
        // ① first position：Quick entry to add emoticons（User 2026-12-10）
        QuickAddChip(onClick = onAddClick)

        // ② There are already known expressions chip
        reactions.forEach { item ->
            ReactionChip(
                item = item,
                onClick = { onReactionClick(item.index) },
            )
        }
    }
}

/**
 * Conservative display bar for unknown quick comment protocol records。
 *
 * Do not show guesses Unicode；Show only original rawIndex/count，guarantee unknown identifiable and not
 * participate known Expression counting。The actual product downgrade copy will be confirmed by the product later.，This component only retains semantics。
 */
@Composable
internal fun UnknownReactionBar(
    unknowns: List<UnknownReactionItem>,
    onUnknownClick: (Long, String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (unknowns.isEmpty()) return
    val m = ChatMetrics.ReactionBar
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(m.ITEM_GAP),
        verticalArrangement = Arrangement.spacedBy(m.ROW_GAP),
    ) {
        unknowns.forEach { item ->
            val shape = RoundedCornerShape(percent = m.ITEM_PERCENT_CORNER)
            Row(
                modifier = Modifier
                    .heightIn(min = m.CHIP_MIN_HEIGHT)
                    .clip(shape)
                    .background(m.ITEM_BG)
                    .border(m.ITEM_STROKE_WIDTH, m.ITEM_STROKE, shape)
                    .clickable { onUnknownClick(item.rawIndex, item.serverExtension) }
                    .padding(m.CONTENT_PADDING_WITH_BORDER),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "?",
                    fontSize = m.COUNT_FONT_SIZE.sp,
                    color = NIMTheme.colors.onSurface,
                    modifier = Modifier.padding(start = m.COUNT_GAP),
                )
                if (shouldShowCount(item.count)) {
                    Text(
                        text = countText(item.count),
                        fontSize = m.COUNT_FONT_SIZE.sp,
                        color = if (item.mine) NIMTheme.colors.primary else NIMTheme.colors.onSurface,
                        modifier = Modifier.padding(start = m.COUNT_GAP),
                    )
                }
            }
        }
    }
}

/**
 * 「Quickly add emoticons」entrance chip。
 *
 * ## Why Container Styles Vs Expressions chip completely consistent
 *
 * User 2026-12-10 choose「with chip Same style」：same height 26、Same background color `#EFF1F4`、
 * Same as white stroke、Same as full circle。This way the whole row looks like the same thing，
 * instead of「a button + several tags」。
 *
 * ## Why is the icon gray `#555`
 *
 * SVG The original text is `#555`。It’s one notch weaker than color emoticons，
 * Semantically just right——「This is an operation entrance，Not someone's expression」。
 */
@Composable
private fun QuickAddChip(onClick: () -> Unit) {
    val m = ChatMetrics.ReactionBar
    val shape = RoundedCornerShape(percent = m.ITEM_PERCENT_CORNER)
    // with `ReactionChip` Share the same set of indicators，The height of the two rows will not be inconsistent
    val innerPadding = m.CONTENT_PADDING_WITH_BORDER

    Row(
        modifier = Modifier
            .heightIn(min = m.CHIP_MIN_HEIGHT)
            .widthIn(min = m.CHIP_MIN_WIDTH)
            .clip(shape)
            .background(m.ITEM_BG)
            .border(m.ITEM_STROKE_WIDTH, m.ITEM_STROKE, shape)
            .clickable(onClick = onClick)
            .padding(innerPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = NIMTheme.icons.reactionQuickAdd.resolve(),
            contentDescription = stringResource(R.string.chat_reaction_add),
            modifier = Modifier.size(m.EMOJI_SIZE),
            // tint use Unspecified Reserve SVG primary color #555，
            // instead of following onSurface——The design draft clearly gave this gray
            tint = Color.Unspecified,
        )
    }
}

/**
 * single「expression + count」chip。Design draft `341:5412`。
 *
 * ## 「I clicked」= white outer ring**Leave it as is** + Draw another circle of blue on the inside（User 2026-12-11）
 *
 * User's original words：
 * > 「The expression I replied to，blue border retained，But the outer layer should also retain a white border」
 * > 「The outer white circle of the emoticon reply I participated in remains unchanged.，Add a blue circle inside」
 *
 * **key：The width of the white circle remains unchanged**（still 1dp），blue circle drawn on it**inside**，
 * Do not occupy the white circle's position：
 * ```
 * ┌────────────────┐  ← white outer ring 1dp（location/Thickness remains unchanged）
 * │┌──────────────┐│  ← blue inner ring 1.5dp（inside，stay between 0.5dp Bottom）
 * ││ 😀 8         ││
 * │└──────────────┘│
 * └────────────────┘
 * ```
 *
 * ## Implementation method（Cannot use two layers border stack）
 *
 * written before
 * ```kotlin
 * .border(SELF_STROKE + ITEM_STROKE_WIDTH, white)   // ← The white frame is bolded
 * .border(SELF_STROKE, blue)
 * ```
 * that is「The white frame becomes thicker + The blue frame covers the inside」，The white circle visually becomes twice as thick。
 *
 * Correct approach：The outer white frame remains unchanged，Use a blue frame**Shrink one layer**of Box Draw alone。
 */
@Composable
private fun ReactionChip(
    item: ReactionItem,
    onClick: () -> Unit,
) {
    val m = ChatMetrics.ReactionBar
    val colors = NIMTheme.colors
    val shape = RoundedCornerShape(percent = m.ITEM_PERCENT_CORNER)

    // ══ Outer layer：white circle（fixed width 1dp，I've ordered it and it doesn't change.）══
    //
    // ⚠️ `contentAlignment = Center` Can't save（User 2026-12-11：
    // 「Neither the icon nor the number of the reply emoticon is centered vertically」）。
    //
    // `Box` The default alignment is `TopStart`，The one inside `Row` will be posted on**top**，
    // Icons and numbers just hang over chip upper half。Previously I only gave `Row` Set up
    // `verticalAlignment = CenterVertically`——Just care Row **internal**of
    // icon↔Number alignment，Can't control it Row in Box location。
    // ══ outer dimensions：Must = content + inner distance + Leave the border blank ══
    //
    // ⚠️ Written to death before `height(EMOJI_SIZE + CONTENT_PADDING*2)`：
    // The content is just right = 2 + 18 + 2 = 22，high with outer layer**exactly equal**。
    // blue frame（When I clicked）In the inner layer again `padding(1dp)` inward retraction → Only available height remains 20dp，
    // And the content still accounts for 22dp → **Content overflows blue box、cover the border**
    // （User 2026-12-11：「Background size and borders are not adjusted，Overlay emoticon appears」）。
    //
    // Correct approach：**The outer layer only gives a lower limit，Let the content unfold on its own**，
    // and put「The blue frame is retracted 1dp」Count in，The content will not hit the border。
    //
    // formula：minHeight = CONTENT_PADDING*2 + EMOJI_SIZE + margin within the border
    //   margin within the border = SELF_STROKE（The width of the blue box，worst case scenario）
    //
    // use `heightIn(min = ...)` instead of `height(...)`：
    // Just in case Text Line height is taller than icon（large font size / System font enlargement），
    // The container can grow accordingly，Will not be cropped by fixed height。
    // ══ outer dimensions = content + inner distance + Leave the border blank ══
    //
    // High content（icon 18） + inner distance（CONTENT_PADDING + white frame + blue frame，Count once for each side）
    //
    // use `heightIn(min = ...)` rather than `height(...)`：
    // Text Line height may exceed icon（When system fonts are enlarged），Fixed height will crop text。
    val innerPadding = m.CONTENT_PADDING_WITH_BORDER
    Box(
        modifier = Modifier
            // Strictly maintain a perfect circle when there are no numbers；Fixed height when there are numbers、Width expands with content。
            .then(
                if (shouldShowCount(item.count)) {
                    Modifier
                        .height(m.CHIP_MIN_HEIGHT)
                        .widthIn(min = m.CHIP_MIN_WIDTH)
                } else {
                    Modifier.size(m.CHIP_MIN_HEIGHT)
                },
            )
            .clip(shape)
            .background(m.ITEM_BG)
            .border(m.ITEM_STROKE_WIDTH, m.ITEM_STROKE, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // ══ inner layer：When I clicked on it, it was in the white circle**inside**Draw another circle of blue ══
        //
        // use `padding` Let the blue circle shrink as a whole `ITEM_STROKE_WIDTH`，
        // This way it sticks to the inner edge of the white circle，**Does not affect the thickness and position of the white circle itself**。
        if (item.mine) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(m.ITEM_STROKE_WIDTH)
                    .border(m.SELF_STROKE, colors.primary, shape),
            )
        }

        // ══ content padding = 2dp + Leave the border blank ══
        //
        // ⚠️ only give `padding(CONTENT_PADDING)` is not enough：
        // border（white frame 1dp、I will overlay the blue frame when I click on it 1.5dp）Draw inside the edge of the container，
        // Only content remains 2dp If it does, it will stick to the border or even be covered.。
        //
        // So the inner distance = CONTENT_PADDING + bezel thickness，
        // let「icon/numbers → inner edge of border」of**visual spacing**Just right 2dp。
        Row(
            modifier = Modifier.padding(innerPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Below the bubble, only the emoticon body is reduced.；chip background、border、Padding and height remain the same。
            ReactionIcon(index = item.index, size = m.BUBBLE_EMOJI_SIZE)

            // only in count > 1 Display numbers when（See the rules shouldShowCount）
            if (shouldShowCount(item.count)) {
                Text(
                    text = countText(item.count),
                    fontSize = m.COUNT_FONT_SIZE.sp,
                    // digital color：I clicked → main color；Otherwise dark（Design draft #111111）
                    color = if (item.mine) colors.primary else colors.onSurface,
                    fontWeight = if (item.mine) FontWeight.Medium else FontWeight.Normal,
                    modifier = Modifier.padding(start = m.COUNT_GAP),
                )
            }
        }
    }
}

/**
 * Should it be chip Display numbers on。
 *
 * User 2026-12-11：「quantity greater than1Only need to show」。
 *
 * Render a separate function instead of writing it in `ReactionChip` inside，It’s for single testing——
 * If this rule is changed incorrectly, it will not collapse.，Only「1 Show more people 1」，Easiest to miss。
 */
internal fun shouldShowCount(count: Int): Boolean = count > 1

/**
 * Format the number of people into chip text displayed on。
 *
 * User 2026-12-10：「100 and above display 99+」——avoid chip Frequent widening due to bit changes。
 *
 * ⚠️ The caller is only in `count > 1` tune in time（see `ReactionChip`）。
 * 1 The entire digital area of human time is not displayed，Just leave the expression。
 */
internal fun countText(count: Int): String =
    if (count > ChatMetrics.ReactionBar.COUNT_MAX) {
        "${ChatMetrics.ReactionBar.COUNT_MAX}+"
    } else {
        count.toString()
    }
