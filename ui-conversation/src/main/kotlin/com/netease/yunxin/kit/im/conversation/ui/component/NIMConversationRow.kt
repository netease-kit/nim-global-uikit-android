/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.ui.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.Skins
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.im.conversation.R
import com.netease.yunxin.kit.im.conversation.model.ConversationItem
import com.netease.yunxin.kit.im.conversation.ui.formatConversationTime
import com.netease.yunxin.kit.im.conversation.ui.previewText
import com.netease.yunxin.kit.im.conversation.ui.yesterdayLabel
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.netease.yunxin.kit.chatcore.ui.component.NIMOnlineDot

/**
 * Session list rows (real data version).
 *
 * Row layout specifications:
 * - Line height 64, left and right padding 12, element spacing 12
 * - Avatar 40 (circle), unread corner mark in the upper left corner
 * - Middle: session name 16sp + summary 13sp, vertical spacing 4
 * - Right: Time 12sp + DND logo, aligned by abstract two lines (title 21 + spacing 4 + abstract 16), right aligned, minimum width 35
 *
 * @param item conversationdata
 * @param showDivider Whether to draw the bottom dividing line (the last line is not drawn)
 * @param onClick click
 * @param onLongClick long press, the parameter is the root coordinate of the row (for long press menu positioning)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NIMConversationRow(
    item: ConversationItem,
    showDivider: Boolean,
    modifier: Modifier = Modifier,
    /**
 * Whether the peer is online. Only meaningful for single chat.
     *
 * Fetched from `OnlineStatusService.onlineAccounts` by the caller,
 * Then Compose reorganizes the driver to refresh - **do not do** "manually refresh once after subscribing".
     */
    isOnline: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: ((Rect) -> Unit)? = null,
) {
    val colors = NIMTheme.colors
    val spacing = NIMTheme.spacing

    // In the long press operation state, you need to know the position of this line on the screen, so you maintain a copy of bounds yourself.
    // onGloballyPositioned will be refreshed every frame, and the current value will always be obtained after scrolling.
    var bounds by remember { mutableStateOf(Rect.Zero) }

    // Pinned conversations are distinguished by separate background colors.
    //
    // Just "ranking at the top" is not enough: users cannot tell which items are at the top after scrolling down.
    // Moreover, new sessions may pop up from below when pagination is loaded, making the boundaries visually unclear.
    Column(
        modifier = modifier.background(
            if (item.pinned) colors.pinnedBackground else colors.surface,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(spacing.listRowHeight)
                // ⚠️ Must use combinedClickable, not just clickable——
                // If you only use clickable, long pressing will be treated as a normal click and jump directly to the chat page.
                // The coordinates need to be reported at the same time for coverage and positioning in the long press operation state.
                .onGloballyPositioned { bounds = it.boundsInRoot() }
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = if (onLongClick != null) {
                        { onLongClick(bounds) }
                    } else {
                        null
                    },
                )
                .padding(horizontal = spacing.listItemPaddingH),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.listItemGap),
        ) {
            NIMConversationRowContent(item = item, isOnline = isOnline)
        }

        // divider
        //
        // divider：`inset-inline-start:52px; inset-inline-end:12px; height:1px`
        //        + `transform: scaleY(.5)` → visualheight 0.5px
        //
        // ⚠️ **The dividing line cannot occupy the layout height**, otherwise the row height will change from 64dp to 65dp.
        // The actual measured line spacing is 224px → 228px (1.8% deviation, the cumulative total of 9 lines has been obviously misaligned).
        //
        // Implementation points: Use `layout` to report height 0, directly draw 1dp at y = -1dp,
        // It does not rely on the `height` modifier at all (that will lock the constraints, and it will be useless if you change it).
        if (showDivider) {
            val dividerHeightPx = with(LocalDensity.current) {
                1.dp.roundToPx()
            }
            val startPx = with(LocalDensity.current) {
                52.dp.roundToPx()
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        layout(placeable.width, 0) {
                            placeable.place(0, -dividerHeightPx)
                        }
                    }
                    .drawBehind {
                        // Draw directly from the start side 52dp to the end side 12dp
                        val endInset = 12.dp.toPx()
                        drawRect(
                            color = colors.divider,
                            topLeft = Offset(startPx.toFloat(), 0f),
                            size = Size(
                                width = size.width - startPx - endInset,
                                height = dividerHeightPx.toFloat(),
                            ),
                        )
                    },
            )
        }
    }
}

/**
 * The avatar, title, summary, time and status content of the conversation line.
 *
 * The caller must be [RowScope].
 */
@Composable
internal fun RowScope.NIMConversationRowContent(
    item: ConversationItem,
    isOnline: Boolean,
) {
    ConversationRowAvatar(item = item, isOnline = isOnline)
    ConversationRowSummary(item = item, modifier = Modifier.weight(1f))
    ConversationRowStatus(item = item)
}

/**
 * Avatar + Unread badge/DND red dot + Online dot.
 *
 * ## Structure description
 *
 * The digital corner mark and the DND red dot are mutually exclusive, and both are pressed in the upper right corner of the avatar (not the status bar on the right).
 * The DND red dot is an 8dp pure red dot with no white circle, 2dp from the top/right of the avatar; the digital corner mark retains the existing white circle and overflow style.
 *
 * ## Implementation Notes
 *
 * Use `Layout` to place child elements accurately to avoid `align`/`offset` positioning uncertainty in the wrapContent container.
 * Historical pitfalls: Negative padding will cause Row measurement confusion; `layout(0,0)` will lose the positioning datum; white strokes will eat up the internal height.
 * Density must be retrieved from the Composable context before being passed into measure. CompositionLocal cannot be read in the measure block.
 */
@Composable
private fun ConversationRowAvatar(
    item: ConversationItem,
    isOnline: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = NIMTheme.colors
    val density = LocalDensity.current
    val avatarSizePx = with(density) { AVATAR_SIZE.roundToPx() }
    // Digital subtitle: Right edge extends 4dp beyond the avatar
    val badgeOverflowPx = with(density) { BADGE_OVERFLOW.roundToPx() }
    // Requirement correction: The numerical corner mark is moved **to the right** by 4dp based on the specifications.
    val badgeShiftPx = with(density) { BADGE_SHIFT_X.roundToPx() }
    // Do not disturb red dot: 2dp from the right/top of the avatar, no white circle
    val dotInsetPx = with(density) { DOT_INSET.roundToPx() }
    val dotTopPx = with(density) { DOT_TOP.roundToPx() }
    // The corner markers are placed in logical directions: LTR falls on the upper right of the avatar, and RTL falls on the upper left (corresponding to inset-inline-end)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    // Outer ring color:
    // - Bright color: pure white, used to separate the red block from the light-colored avatar
    // - Dark color: transparent (no circle). The dark lower corner mark background color #FF6B78 is bright enough in itself.
    // The white circle looks dirty instead, like a white-edged sticker.
    val badgeRingColor = if (Skins.isDark(NIMTheme.skin)) {
        Color.Transparent
    } else {
        BADGE_RING_WHITE
    }

    // Container width and height = avatar + subscript overflow (the maximum overflow after the subscript is moved to the right is overflow + shift)
    //
    // There is an extra layer of Box on the outside to put **online points**:
    // In the old project `conversation_view_holder.xml`
    // - Unread corner mark / Do not disturb red dot → `top|end`
    // - online point → `bottom|end`
    // The two are up and down, not blocking each other. The vertical direction of the new project's badge is `y = -badgeOverflow` (upward),
    // The lower right corner is originally empty, so placing the green dot here will not cause collision.
    Box(modifier = modifier) {
    Layout(
        modifier = Modifier.size(AVATAR_SIZE + BADGE_OVERFLOW + BADGE_SHIFT_X),
        content = {
            // Global unified avatar (chatcore): The color palette and placeholder text rules are shared with the address book and data page.
            // ColorKey passes the conversationId, and the targetId will be removed internally and then the color will be selected - consistent with the old project.
            NIMAvatar(
                url = item.avatarUrl,
                name = item.title,
                colorKey = item.conversationId,
                size = AVATAR_SIZE,
            )
            // Mutually exclusive: only draw red dots when Do Not Disturb, otherwise draw digital markers
            when {
                item.showMutedDot -> MutedDot(
                    color = colors.unreadBadge,
                )
                item.showUnreadBadge -> UnreadBadge(
                    text = item.unreadText,
                    scrimColor = badgeRingColor,
                    badgeColor = colors.unreadBadge,
                    textColor = colors.onUnreadBadge,
                )
            }
        },
    ) { measurables, constraints ->
        // ⚠️ Avatars must be measured within the **exact constraints** of the container dimensions.
        // Directly `measure(constraints)` will get the loose constraints of the parent container (52dp),
        // The `size(44.dp)` inside the avatar will be stretched to the upper limit of the constraint under loose constraints → the actual rendering is 50dp.
        val exactConstraints = constraints.copy(
            minWidth = avatarSizePx,
            maxWidth = avatarSizePx,
            minHeight = avatarSizePx,
            maxHeight = avatarSizePx,
        )
        val avatarPlaceable = measurables[0].measure(exactConstraints)

        // The declaration occupies the size of the avatar (does not affect the spacing of the Row), but allows child elements to be drawn outside
        layout(avatarSizePx, avatarSizePx) {
            // The avatar is posted on the start side (LTR upper left/RTL upper right, Row has been automatically mirrored)
            avatarPlaceable.place(0, 0)

            if (measurables.size > 1) {
                val marker = measurables[1].measure(
                    constraints.copy(minWidth = 0, minHeight = 0),
                )
                // Horizontal: The start side (LTR right/RTL left) edge is close to the edge of the avatar
                // - Digital corner mark: right edge = right edge of avatar + 4dp, then 4dp to the right (maintain the existing style)
                // - Red dot: right edge = right edge of avatar - 2dp
                // Calculated uniformly based on the "offset from the start side edge of the marker (LTR right/RTL left) to the edge of the avatar"
                // - Red dot: right edge indentation [DOT_INSET] (old project marginEnd 9dp)
                // - Numeric subscript: expand the right edge outward [BADGE_OVERFLOW], and then move the entire right edge [BADGE_SHIFT_X]
                val edgeOffset = if (item.showMutedDot) {
                    dotInsetPx
                } else {
                    -(badgeOverflowPx + badgeShiftPx)
                }
                // LTR: right edge = right edge of avatar - edgeOffset → x = W - offset - markerW
                // RTL: left edge = left edge of avatar + edgeOffset → x = offset
                val sx = if (isRtl) {
                    edgeOffset
                } else {
                    avatarSizePx - edgeOffset - marker.width
                }
                // Vertical: The red point is 2dp from the top of the avatar; the corner marker remains moved upward [BADGE_OVERFLOW]
                val sy = if (item.showMutedDot) dotTopPx else -badgeOverflowPx
                marker.place(x = sx, y = sy)
            }
        }
    }

    // ---- Online point: lower right of the avatar (only online single chat) ----
    //
    // Only displayed for online single chats: there is no concept of "online" in group chats, and no gray dots are drawn when offline.
    // Use SDK's `conversationType` to determine whether P2P, without manually splitting the id string.
    // (Last time, I split the string by hand and got the wrong segment, see CHANGELOG C1211-03).
    //
    // The outer container is 52dp, with a 44dp avatar in the center and 4dp on each side.
    // After the line point is set back 4dp, its lower right outer edge is aligned with the lower right corner of the avatar to avoid any further indentation.
    if (item.isP2P && isOnline) {
        NIMOnlineDot(
            online = true,
            borderColor = colors.surface,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = ONLINE_DOT_INSET, bottom = ONLINE_DOT_INSET),
        )
    }
    }
}

/*The height and spacing between the two summary lines; the status column reuses the same set of values ​​to prevent the time from jumping up and down when the Do Not Disturb icon appears or disappears.*/
private val CONVERSATION_TITLE_LINE_HEIGHT = 21.dp
private val CONVERSATION_LINE_GAP = 4.dp
private val CONVERSATION_PREVIEW_LINE_HEIGHT = 16.dp

@Composable
private fun ConversationRowSummary(
    item: ConversationItem,
    modifier: Modifier = Modifier,
) {
    val colors = NIMTheme.colors

    // ---- Middle: session name + summary ----
    //
    // Fixed line height and 4dp spacing to prevent the natural height of text from floating due to font differences.
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(CONVERSATION_LINE_GAP),
    ) {
        Text(
            text = item.title,
            style = NIMTheme.typography.body,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.height(CONVERSATION_TITLE_LINE_HEIGHT),
        )
        if (item.hasUnreadMention && item.unreadCount > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.height(CONVERSATION_PREVIEW_LINE_HEIGHT),
            ) {
                Text(
                    text = stringResource(R.string.conv_mention_tip),
                    style = NIMTheme.typography.caption,
                    color = colors.error,
                    maxLines = 1,
                )
                Text(
                    text = previewText(item),
                    style = NIMTheme.typography.caption,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Text(
                text = previewText(item),
                style = NIMTheme.typography.caption,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.height(CONVERSATION_PREVIEW_LINE_HEIGHT),
            )
        }
    }
}

@Composable
private fun ConversationRowStatus(
    item: ConversationItem,
    modifier: Modifier = Modifier,
) {
    val colors = NIMTheme.colors

    // ---- Right: Time + Do Not Disturb logo ----
    //
    // Fixed to the same two-line structure as the abstract (title line + summary line):
    // The time is always centered in the title row, and the Do Not Disturb logo is aligned with the summary row; when there is no need to disturb, the height of the second row is also retained.
    // Avoid the time jumping up and down after operating Do Not Disturb.
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(CONVERSATION_LINE_GAP),
        modifier = modifier.widthIn(min = 35.dp),
    ) {
        Box(
            modifier = Modifier.height(CONVERSATION_TITLE_LINE_HEIGHT),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Text(
                text = formatConversationTime(item.timestamp, yesterdayLabel()),
                style = NIMTheme.typography.timestamp,
                color = colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier.height(CONVERSATION_PREVIEW_LINE_HEIGHT),
            contentAlignment = Alignment.CenterEnd,
        ) {
            if (item.muted) {
                MutedMark()
            }
        }
    }
}

/**
 * Do not disturb sign.
 *
 * The visible path within the 16dp icon box is 10dp and the color follows `onSurfaceVariant`.
 * Right aligned with the summary line.
 */
@Composable
private fun MutedMark() {
    val colors = NIMTheme.colors
    Icon(
        painter = painterResource(R.drawable.ic_conversation_mute_mark),
        contentDescription = null,
        tint = colors.onSurfaceVariant,
        modifier = Modifier.size(16.dp),
    )
}

/**
 * The amount of setback from the line point relative to the lower right corner of the container.
 *
 * The avatar container is [AVATAR_SIZE] + [BADGE_OVERFLOW] + [BADGE_SHIFT_X], and the avatar is centered and left on all four sides.
 * `(BADGE_OVERFLOW + BADGE_SHIFT_X) / 2`; After retreating by this value, the lower right outer edge of the green point will be aligned with the avatar.
 */
internal val ONLINE_DOT_INSET = (BADGE_OVERFLOW + BADGE_SHIFT_X) / 2
