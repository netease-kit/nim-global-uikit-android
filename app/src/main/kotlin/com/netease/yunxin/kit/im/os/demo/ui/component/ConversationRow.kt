/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.ui.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect

/**
 * conversationrow。
 *
 * Specifications (design draft `.row`):
 * - Line height 64, left and right padding 12, element spacing 12
 * - Avatar 40 (circular), unread badge (`.av-badge`) is displayed in the upper left corner
 * - Center: session name 16sp/400 (height 21) + summary 13sp (height 16), vertical spacing 4
 * - Right side: time 12sp + status area (do not disturb/@mention), vertical spacing 5, right aligned
 *
 * ⚠️ **Use `offset` and `Alignment.TopEnd`** for unread corners - the Arabic subtitles will automatically fall to the upper left corner.
 *
 * ⚠️ **No bottom tab red dot** (v4 cropping), unread information is only reflected in the avatar corner mark.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConversationRow(
    name: String,
    preview: String,
    time: String,
    avatarText: String,
    avatarColor: Color,
    unreadCount: Int = 0,
    muted: Boolean = false,
    selected: Boolean = false,
    showDivider: Boolean = true,
    onClick: () -> Unit = {},
    /**
 * Long press the callback, the parameter is the **root coordinate** of the row (can be used directly to dig holes in the masking layer).
     *
 * If null, long press is not supported.
     */
    onLongClick: ((Rect) -> Unit)? = null,
) {
    val colors = NIMTheme.colors
    val spacing = NIMTheme.spacing

    // Long press to report the coordinates. Maintenance is only required if long press is supported.
    var bounds by remember { mutableStateOf(Rect.Zero) }

    Column(modifier = Modifier.background(colors.surface)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(spacing.listRowHeight)
                .background(if (selected) colors.surfaceVariant else colors.surface)
                .then(
                    if (onLongClick != null) {
                        Modifier.onGloballyPositioned { bounds = it.boundsInRoot() }
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (onLongClick != null) {
                        Modifier.combinedClickable(
                            onClick = onClick,
                            onLongClick = { onLongClick(bounds) },
                        )
                    } else {
                        Modifier.clickable(onClick = onClick)
                    },
                )
                .padding(horizontal = spacing.listItemPaddingH),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.listItemGap),
        ) {
            // ---- Avatar + Unread tag ----
            AvatarWithBadge(
                text = avatarText,
                background = avatarColor,
                unreadCount = unreadCount,
            )

            // ---- Middle: session name + summary ----
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = name,
                    style = NIMTheme.typography.body,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = preview,
                    style = NIMTheme.typography.caption,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // ---- Right side: time + status ----
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.widthIn(min = 35.dp),
            ) {
                Text(
                    text = time,
                    style = NIMTheme.typography.timestamp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
                // Status area: Do not disturb icon (fixed height 18, maintain line height rhythm)
                Box(
                    modifier = Modifier.height(18.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    if (muted) {
                        NIMIcon(
                            imageVector = NIMTheme.icons.mute.resolve(),
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            size = 16.dp,
                        )
                    }
                }
            }
        }

        // between rowsdivider（design draft `.row + .row::before`）
        // Starts at 52dp on the start side (= 12 leading + 40 avatars) and ends at 12dp on the end side.
        // Expressed using start/end, the drawing will automatically start from the inside of the avatar on the right side in Arabic.
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 52.dp, end = spacing.listItemPaddingH)
                    .height(HairlineWidth)
                    .background(colors.divider),
            )
        }
    }
}

/*0.5dp hairline (the design draft uses `transform:scaleY(.5)` to realize the half-pixel dividing line)*/
private val HairlineWidth = 0.5.dp

/**
 * Avatar + unread tag.
 *
 * The corner mark position uses `Alignment.TopEnd` + `offset` instead of `right = -4.dp`,
 * In this way, the Arabic subscript is automatically mirrored from the lower left/upper left to the correct position.
 */
@Composable
fun AvatarWithBadge(
    text: String,
    background: Color,
    unreadCount: Int = 0,
    size: Dp = NIMTheme.spacing.listAvatarSize,
) {
    val colors = NIMTheme.colors

    Box {
        // Avatar body: initials + identity color block
        Box(
            modifier = Modifier
                .size(size)
                .background(background, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                // Design draft: 14sp for 40dp avatar, 20sp for 56dp profile card avatar
                fontSize = if (size >= 48.dp) 20.sp else 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp,
                color = Color.White,
                maxLines = 1,
            )
        }

        // Unread subscript: by TopEnd, offset 4dp outward
        //
        // ⚠️ The layout direction must be determined explicitly here, and `offset(x = 4.dp)` cannot be written directly:
        // The `x` of `offset` is the **physical direction** (positive numbers are always to the right), and the subscript in Arabic will run to the inside of the avatar.
        // Compose 1.5's `Modifier.offset` does not have an `end` named parameter, so use
        // `LocalLayoutDirection` scaling notation: LTR outward is +x, RTL outward is -x.
        // This works in conjunction with `Alignment.TopEnd`, so that the subscript falls on the outer edge of the avatar in both directions.
        if (unreadCount > 0) {
            val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            val outwardX = if (isRtl) (-4).dp else 4.dp
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = outwardX, y = (-4).dp)
                    .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                    .background(colors.unreadBadge, CircleShape)
                    .padding(horizontal = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                    style = NIMTheme.typography.badge,
                    color = colors.onUnreadBadge,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}
