/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.contact.R
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.im.contact.model.ContactItem
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.ui.Modifier
import com.netease.yunxin.kit.chatcore.ui.component.NIMOnlineDot

/**
 * Row grid of address book.
 *
 * All three sizes are taken from the CSS of screen 02 of the interface specification `skin-default.html`:
 * - `.ct-row{height:64px; gap:12px; padding:0 12px}`
 * - `.ct-row .av{width:40px}` (common rule for `.row .av`)
 * - `.sec-head{height:32px; padding:0 12px}`
 */
object ContactMetrics {
    /*Good friends*/
    val ROW_HEIGHT = 64.dp

    /*Group header height*/
    val SECTION_HEADER_HEIGHT = 32.dp

    /*Avatar diameter*/
    val AVATAR_SIZE = 40.dp

    /*Inline horizontal padding*/
    val H_INSET = 12.dp

    /*Spacing between avatar and text*/
    val AVATAR_GAP = 12.dp

    /*Quick entry icon container diameter (same size as avatar)*/
    val QUICK_ICON_SIZE = 40.dp

    /** quick entryicon bodysize */
    val QUICK_ICON_GLYPH = 24.dp

    /*Alphabetical index column width*/
    val INDEX_BAR_WIDTH = 16.dp

    /** */
    val INDEX_BAR_EDGE = 2.dp
}

/**
 * Letter group header.
 *
 * Interface specification: `.sec-head` height 32, font size 13, font weight 600, color `--t-title`,
 * A **full width** dividing line at the bottom (`left:0 right:0`, no indentation).
 */
@Composable
fun ContactSectionHeader(
    initial: Char,
    modifier: Modifier = Modifier,
) {
    val colors = NIMTheme.colors

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(ContactMetrics.SECTION_HEADER_HEIGHT),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = initial.toString(),
            modifier = Modifier.padding(horizontal = ContactMetrics.H_INSET),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            // Line height 1: Interface specification `.sec-l{line-height:1}` to avoid letters being offset in 32dp
            lineHeight = 13.sp,
        )
        // Bottom dividing line (full width)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(0.5.dp)
                .background(colors.divider),
        )
    }
}

/**
 * friendrow。
 *
 * Interface specifications: avatar 40 + spacing 12 + name 16sp; the dividing line between adjacent rows starts from the right side of the avatar**
 * (`left:52px`, that is, 12 padding + 40 avatar), not a banner.
 *
 * @param showDivider Whether to draw the top hairline. Pass false for the last line of the group
 */
@Composable
fun ContactRow(
    item: ContactItem,
    showDivider: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /*Is it online? Align `onlineView` of old project `ContactViewHolder`*/
    isOnline: Boolean = false,
) {
    val colors = NIMTheme.colors

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(ContactMetrics.ROW_HEIGHT)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = ContactMetrics.H_INSET),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ContactMetrics.AVATAR_GAP),
        ) {
            // Avatar + online points.
            //
            // Press the green dot on the lower right side of the avatar, and reuse a unified 10dp / 1dp white inner stroke.
            // Wrap a layer of Box instead of changing NIMAvatar: the avatar component is shared globally.
            // Adding the "online point" parameter to it will pollute all call points.
            Box {
                NIMAvatar(
                    url = item.avatarUrl,
                    name = item.displayName,
                    colorKey = item.accountId,
                    size = ContactMetrics.AVATAR_SIZE,
                )
                // Only green dots are displayed when online, gray dots are not drawn when offline.
                if (isOnline) {
                    NIMOnlineDot(
                        online = true,
                        borderColor = colors.surface,
                        modifier = Modifier.align(Alignment.BottomEnd),
                    )
                }
            }
            Text(
                text = item.displayName,
                fontSize = 16.sp,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        if (showDivider) {
            // The dividing line starts from the right edge of the avatar: 12(padding) + 40(avatar) = 52dp
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(start = ContactMetrics.H_INSET + ContactMetrics.AVATAR_SIZE)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(colors.divider),
            )
        }
    }
}

/**
 * Quick entry line (Verification Message/Blacklist/My Group Sharing).
 *
 * The interface specification `.q-row` is exactly the same as the `.ct-row` grid: row height 64, icon container 40 full circle,
 * Figure body 24, title 16sp, number on the right 13sp.
 *
 * @param badgeCount There is no reading on the right side; <=0 does not display. Style aligns old project `bg_shape_red_dot` with existing session `UnreadBadge`: 18dp height, minimum width 18dp, left and right 5dp padding, theme unread color capsule, 11sp semi-bold white text.
 */
@Composable
fun ContactQuickEntryRow(
    icon: ImageVector,
    title: String,
    iconBackground: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
    /**
 * Whether the icon **comes with a round bottom** (used directly for the entire 40×40 picture).
     *
 * ## Why do we need this switch?
     *
 * The default icon is "24 line graphics + 40 round bottom drawn by this component".
 * The background colors of the three entrances can be different.
     *
 * But the `New Contacts` user gave a 40×40 image (`Group 117.svg`) with a dark round bottom.
 * If you still follow the default path, it will become "a small figure inside the dark circle + a circle of theme color drawn outside".
 * It's obviously wrong to put a circle within a circle.
     *
 * Therefore: `fullBleedPainter` does not draw the background color of the container when it is not empty, does not cut 24, and directly fills 40.
     */
    fullBleedPainter: Painter? = null,
) {
    val colors = NIMTheme.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(ContactMetrics.ROW_HEIGHT)
            .clickable(onClick = onClick)
            .padding(horizontal = ContactMetrics.H_INSET),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ContactMetrics.AVATAR_GAP),
    ) {
        if (fullBleedPainter != null) {
            androidx.compose.foundation.Image(
                painter = fullBleedPainter,
                contentDescription = null,
                modifier = Modifier.size(ContactMetrics.QUICK_ICON_SIZE),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(ContactMetrics.QUICK_ICON_SIZE)
                    .background(iconBackground, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(ContactMetrics.QUICK_ICON_GLYPH),
                )
            }
        }
        Text(
            text = title,
            fontSize = 16.sp,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .height(18.dp)
                    .widthIn(min = 18.dp)
                    .background(colors.unreadBadge, NIMTheme.shapes.pill)
                    .padding(horizontal = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (badgeCount > MAX_BADGE) "$MAX_BADGE+" else badgeCount.toString(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onUnreadBadge,
                    maxLines = 1,
                )
            }
            // According to user feedback, reduce the value by 12dp and retain the actual occupancy of 12dp.
            Spacer(modifier = Modifier.width(12.dp))
        }
    }
}

/**
 * Alphabetical index column on the right.
 *
 * Interface specification `.alpha`: width 16, right 2px, vertical center, letter 9sp, line height 1.55.
 *
 * ## Why is there no "press to jump to a certain letter" interaction?
 *
 * The function list puts the index column under the "Friends List and Alphabetical Index" item, but **clarifies the interaction details**
 * (drag, bubble tip) No specs given. Here we first implement the minimum visual and "click to jump"
 * Available interactions, dragging + bubbles, etc. will be supplemented with specifications.
 *
 * @param available The actual grouping letters. **Cannot click** if it does not exist (but the color will not be changed, see instructions below)
 * @param onSelect click on a letter
 */
@Composable
fun ContactIndexBar(
    available: Set<Char>,
    onSelect: (Char) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NIMTheme.colors

    Column(
        modifier = modifier
            .padding(end = ContactMetrics.INDEX_BAR_EDGE)
            .width(ContactMetrics.INDEX_BAR_WIDTH),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        ALL_INITIALS.forEach { letter ->
            Text(
                text = letter.toString(),
                fontSize = 9.sp,
                lineHeight = (9 * 1.55f).sp,
                // ⚠️ All letters are in the same color, and the interface specification is `.alpha span{color:var(--t-sub)}`.
                //
                // Previously, I used divider color to gray out the letters that "do not have this group". As a result, among the 27 letters
                // Two colors appear (#999999 and #D9D9D9), which look like the rendering is messed up.
                // The interface specification does not make this distinction - the index bar is a whole and the color must be consistent.
                color = colors.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    // You cannot click if there is no such group, but you don’t want it to be grayed out:
                    // It's just that the click doesn't work, but visually it's still a normal index bar.
                    .clickable(enabled = letter in available) { onSelect(letter) },
                textAlign = TextAlign.Center,
            )
        }
    }
}

/*Index column alphabetical order: A–Z + #*/
private val ALL_INITIALS: List<Char> = ('A'..'Z').toList() + '#'

/*The maximum display value of the corner mark, if it exceeds the display value `999+`*/
private const val MAX_BADGE = 999

/*Empty state: displayed when there are no friends*/
@Composable
fun ContactEmptyState(modifier: Modifier = Modifier) {
    val colors = NIMTheme.colors

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.contact_empty),
            fontSize = 15.sp,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
