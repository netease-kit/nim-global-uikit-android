/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import com.netease.yunxin.kit.im.chat.ui.LongPressAction
import com.netease.yunxin.kit.im.chat.R

/**
 * long press menu**Operation column**（Level 1 / Level 2 shares the same component）。
 *
 * ## Why a single file
 *
 * The operation column contains four mutually coupled things：panel container、Single rendering、icon map、Copy mapping。
 * The reasons for their changes are highly consistent（「Add an item to the menu / Change an icon」），
 * And `LongPressMenu.kt` expression lines in/Message preview/The reasons for changes in layout calculations are completely different。
 * After taking it apart，To add menu items, you only need to move this file。
 *
 * ## Level 1 and Level 2 share it
 *
 * two-level appearance、interaction、The graying rules are exactly the same，Just the data source is different
 * （`PRIMARY_ORDER` / `OTHER_ORDER`）。A copy will inevitably appear
 * 「One side has been changed and the other side has been forgotten.」drift。
 */

/**
 * Operation column。
 *
 * ✅ Design draft：160 wide、Rounded corners on white background 20，Each item 128×48 rounded corners 12，Left and right inner distance 16。
 *
 * ## height：content adaptive，Roll if limit exceeded（2026-12-08 User requirements）
 *
 * Level 1 5 item = 264dp，Can fit it；Level 2 10 item = 504dp，Can’t fit on a small screen。
 *
 * Implementation is divided into two layers：
 *
 * 1. **Outer layer [Column]** Only responsible for the background、rounded corners、inner distance——height by `MenuLayout`
 *       use `Constraints(maxHeight = panelMaxH)` Limit。
 * 2. **inner layer [Column] add `verticalScroll`**：Scroll when content exceeds limit，
 *       within time**No scrolling and no blank space**（`verticalScroll` When the content is short
 *       Height equals content height，Will not fill the parent container）。
 *
 * ## Why is the scroll area within the padding?
 *
 * let 12dp The top and bottom padding are in the scroll area**outside**：The first item does not stick to the rounded edge when scrolling，
 * Up and down will not appear「Content is cut in half」perception——The inner distance is always retained。
 *
 * ## scroll bar
 *
 * Do not draw scroll bars。160dp Adding a vertical line to a wide panel will look crowded，
 * And「The next item whose content is cut in half」The scrolling prompt itself（Material convention）。
 */
@Composable
internal fun ActionPanel(
    actions: List<LongPressAction>,
    disabled: Set<LongPressAction>,
    marked: Boolean,
    /** Panel minimum width；When the content is long, it will be naturally stretched by the text.，The upper limit is limited by the parent constraint。*/
    width: Dp,
    onAction: (LongPressAction) -> Unit,
) {
    val menu = ChatMetrics.LongPressMenu

    Column(
        modifier = Modifier
            .widthIn(min = width)
            // ══ rounded corners + border + shadow（User 2026-12-09 request）══
            //
            // > 「Add rounded border with shadow to menu，The first-level menu and the second-level menu are separate」
            //
            // ## The order must be shadow → clip → background → border
            //
            // `Modifier.shadow` painted on**below content**And comes with rounded corner cutting，
            // But it must be `clip` before——Otherwise the shadow will be clipped。
            // `border` put last，draw on top，Will not be covered by background color。
            //
            // ## Independent implementation methods for the first and second levels
            //
            // this Composable by first and second level**Call each**（see LongPressMenu），
            // So each panel gets its own set shadow/border，
            // The shadows don't stay together，You can tell at a glance that there are two layers。
            .shadow(
                elevation = menu.ACTION_PANEL_SHADOW,
                shape = RoundedCornerShape(menu.ACTION_PANEL_CORNER),
                clip = false,
                ambientColor = NIMTheme.colors.shadow,
                spotColor = NIMTheme.colors.shadow,
            )
            .clip(RoundedCornerShape(menu.ACTION_PANEL_CORNER))
            .background(NIMTheme.colors.surface)
            .border(
                width = menu.ACTION_PANEL_BORDER_WIDTH,
                // Shallow（User 2026-12-09「Border color is too dark」）：divider @ 40%
                color = NIMTheme.colors.divider.copy(alpha = menu.BORDER_ALPHA),
                shape = RoundedCornerShape(menu.ACTION_PANEL_CORNER),
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier
                // Scroll only when content exceeds limit，No side effects when installed just right
                .verticalScroll(rememberScrollState()),
            // ✅ Design draft screen 15：spacing between items **2**（Xiang Gao 48 + spacing 2 = step by step 50）
            //
            // Panel height 272 = 12 + 5×48 + 4×2 + 12。
            // Missing this 2，The panel will be shorter 8dp、5 Items stuck together，It cannot be seen that it is an independent clickable area.。
            verticalArrangement = Arrangement.spacedBy(menu.ACTION_ITEM_GAP),
        ) {
            actions.forEach { action ->
                // Item width follows panel：Level 1 128、Level 2 118（= Panel width − 2×16 inner distance）
                ActionItem(
                    action = action,
                    itemWidth = width - 16.dp * 2,
                    enabled = action !in disabled,
                    marked = marked,
                    onClick = { onAction(action) },
                )
            }
        }
    }
}

/**
 * single action item。
 *
 * ✅ Design draft：item 128×48（rounded corners 12），icon 32 on the left、text 16sp Right from the icon 6。
 *
 * ## color
 *
 * Use the same icon and text [tint]（`onSurface`，The default skin is `#111111`）。
 * The icon itself has no color——User provided SVG written in `fill="#111"`、
 * Who are the old projects? `#656A72`，But both are `ImageVector` Color values are discarded at all stages，
 * Uniformly colored from here。So visually it’s exactly the same，And three sets of skins/Darkness can follow。
 *
 * ## Icon source
 *
 * Each item has an icon，No empty space。See itemized sources `SkinIcons.MenuIcons` table。
 */
@Composable
private fun ActionItem(
    action: LongPressAction,
    itemWidth: Dp,
    enabled: Boolean,
    marked: Boolean,
    onClick: () -> Unit,
) {
    val menu = ChatMetrics.LongPressMenu

    // For ashes 30% Transparency。The reason why you don’t need to be shallower：No matter how shallow it is, it will be lower than
    // Lower bound of readability（Insufficient text contrast 3:1），Users will think the rendering is broken。
    val contentAlpha = if (enabled) 1f else 0.3f
    val tint = NIMTheme.colors.onSurface.copy(alpha = contentAlpha)

    Row(
        modifier = Modifier
            .widthIn(min = itemWidth)
            .height(menu.ACTION_ITEM_HEIGHT)
            .clip(RoundedCornerShape(menu.ACTION_ITEM_CORNER))
            .clickable(enabled = enabled, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(menu.ACTION_ICON_SIZE),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = action.icon(),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(menu.ACTION_ICON_SIZE),
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = stringResource(action.dynamicLabelRes(marked)),
            fontSize = menu.ACTION_TEXT_SIZE.sp,
            color = tint,
            fontWeight = FontWeight.Normal,
            // Panel minimum width no longer truncates short copy；Long copy should be stretched according to content，Single line omitted when parent limit is exceeded。
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            // No need weight：weight will Row Hold to the maximum limit，Unable to adapt to content。
            modifier = Modifier,
        )
    }
}

/**
 * Action item icon。**Each item has**，No empty space。
 *
 * ## Source（2026-12-08 explicitly specified by the user）
 *
 * - Copy / Reply / forward / Delete / Withdraw / More / Multiple choice / mark / Collection
 *     → **User provided SVG**（`Downloads` A single file in a directory，32×32 canvas）
 * - Translate / Hide translation / Make a call / Voice playback
 *     → **old project**（`chatkit-ui` of VectorDrawable）
 *
 * ## Why does forwarding translation share the same icon as forwarding?
 *
 * it is「forward」a variant of（Follow the same process，Only send plain text），
 * Old projects don’t have separate icons either。Sharing one without losing semantics，On the contrary, it is clearer。
 */
@Composable
internal fun LongPressAction.icon(): ImageVector {
    val icons = NIMTheme.icons.menu
    return when (this) {
        LongPressAction.Copy -> icons.copy.resolve()
        LongPressAction.Reply -> icons.reply.resolve()
        LongPressAction.Forward -> icons.forward.resolve()
        LongPressAction.Delete -> icons.delete.resolve()
        LongPressAction.Unsend -> icons.unsend.resolve()
        LongPressAction.MultiSelect -> icons.select.resolve()
        LongPressAction.Collect -> icons.collect.resolve()
        LongPressAction.Mark -> icons.mark.resolve()
        LongPressAction.Translate -> icons.translate.resolve()
        LongPressAction.HideTranslation -> icons.translateHide.resolve()
        // 「More」：**three horizontal lines**（User 2026-12-08 Confirm by screenshot）。
        //
        // ⚠️ I missed this before：once used `Nav (3).svg` four-way arrow。
        // On the screenshot, this item is drawn with three short horizontal lines.（x=82/94/106 three 5px short strip），
        // Yes IM The most common「More」graphics。
        LongPressAction.More -> icons.more.resolve()
        // Expression replies do not appear in the action bar（The entrance is in the emoticon line at the top of the menu），
        // But the enumeration must be exhaustive，for the same figure「More」That’s it。
        LongPressAction.Reaction -> icons.more.resolve()
    }
}

/** Copywriting resources for action items。focus here，Avoid copywriting scattered in when everywhere*/
internal fun LongPressAction.labelRes(): Int = when (this) {
    LongPressAction.Reply -> R.string.chat_action_reply
    LongPressAction.Copy -> R.string.chat_action_copy
    LongPressAction.Unsend -> R.string.chat_action_unsend
    LongPressAction.MultiSelect -> R.string.chat_action_multi_select
    LongPressAction.Delete -> R.string.chat_action_delete
    LongPressAction.Forward -> R.string.chat_action_forward
    // 「mark」The copywriting changes with the status，See below markedLabelRes()
    LongPressAction.Mark -> R.string.chat_action_mark
    LongPressAction.Collect -> R.string.chat_action_collect
    LongPressAction.Translate -> R.string.chat_action_translate
    LongPressAction.HideTranslation -> R.string.chat_action_translation_hide
    LongPressAction.Reaction -> R.string.chat_action_reaction
    LongPressAction.More -> R.string.chat_action_more
}

/**
 * 「mark」The actual copy of this item：Shown when tagged「Unmark」。
 *
 * ## Why is only this one dynamic?
 *
 * old project `ChatPopActionFactory.getPinAction` is the same action Change copywriting：
 * ```java
 * !TextUtils.isEmpty(message.getPinAccid())
 *         ? context.getString(R.string.chat_message_action_pin_cancel)   // Unmark
 *         : context.getString(R.string.chat_message_action_pin)          // mark
 * ```
 *
 * The remaining items are either fixed copy，Either two independent action（as translated vs Hide translation），
 * Don't go here。
 */
internal fun LongPressAction.dynamicLabelRes(marked: Boolean): Int =
    if (this == LongPressAction.Mark && marked) {
        R.string.chat_action_unmark
    } else {
        labelRes()
    }

/** Lower limit of screen margins（px）。see `MenuLayout` inside `preferredMargin` description*/
