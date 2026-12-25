/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.ui.component

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier

// Avatar size and subtitle overflow: Use both Row and subtitle placement.
/*Avatar size (DESIGN-RULES.md §2.4: message list/call history/address book unified 44px)*/
internal val AVATAR_SIZE = 44.dp

/*The distance between the corner mark and the outside of the avatar frame (design draft top:-4 / end:-4)*/
internal val BADGE_OVERFLOW = 4.dp

/*The numerals are an additional 4dp to the right based on the size.*/
internal val BADGE_SHIFT_X = 4.dp

/*The space reserved for the corner mark around the avatar container (to be > BADGE_OVERFLOW + white stroke 2dp)*/
internal val AVATAR_OVERFLOW = 8.dp

/**
 * The color of the outer ring of the unread indicator/do not disturb red dot (for bright colors).
 *
 * Fixed pure white, **does not change with the skin**: its function is to separate the red block from the avatar content.
 * It is a structural stroke. If the surface becomes darker in dark mode, the red circle will blend into the avatar.
 */
internal val BADGE_RING_WHITE = Color.White

/*DND red dot diameter.*/
internal val MUTED_DOT_SIZE = 8.dp

/*The DND red dot is retracted from the right edge of the avatar.*/
internal val DOT_INSET = 2.dp

/*The DND red dot shrinks inward from the upper edge of the avatar.*/
internal val DOT_TOP = 2.dp

/**
 * Unread subscript.
 *
 * The specifications are taken from the design draft `.av-badge`:
 * - Minimum width 18, height 18, left and right padding 5, fully rounded corners
 * - Font size 11, font weight 600
 * - `box-shadow: 0 0 0 2px white` → a 2dp outer circle
 *
 * ⚠️ The outer ring is implemented with "outer background color + padding 2dp", **cannot use `Modifier.border`**:
 * When the border is drawn inside the component, the height of 18dp will be eaten up by 2dp×2, leaving only 49px (should be 63px) according to actual measurement.
 *
 * @param scrimColor outer ring color. Bright colors convey pure white, dark colors convey transparency (see [BADGE_RING_WHITE])
 */
@Composable
internal fun UnreadBadge(
    text: String,
    scrimColor: Color,
    badgeColor: Color,
    textColor: Color,
) {
    Box(
        modifier = Modifier
            .background(scrimColor, NIMTheme.shapes.pill)
            .padding(2.dp),
    ) {
        Box(
            modifier = Modifier
                .height(18.dp)
                .widthIn(min = 18.dp)
                .background(badgeColor, NIMTheme.shapes.pill)
                .padding(horizontal = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1,
            )
        }
    }
}

/**
 * Unread red dot for DND conversations.
 *
 * - No white circle/stroke; 8dp pure red dot, color theme `unreadBadge`;
 * - Press on the upper right corner of the avatar, 2dp from the top and right of the avatar;
 * - Only shown when `muted && unreadCount > 0` (see `ConversationItem.showMutedDot` for conditions).
 */
@Composable
internal fun MutedDot(color: Color) {
    Box(
        modifier = Modifier
            .size(MUTED_DOT_SIZE)
            .background(color, CircleShape),
    )
}
