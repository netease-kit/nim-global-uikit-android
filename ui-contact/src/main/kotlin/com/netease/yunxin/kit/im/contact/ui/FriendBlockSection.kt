/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.contact.R
import com.netease.yunxin.kit.im.contact.model.FriendProfile
import com.netease.yunxin.kit.chatcore.ui.component.NIMConfirmDialog

/**
 * The "Block/Unblock" operation block on the friend profile page.
 *
 * Reason for separate file: This section is the only dangerous operation on the page,
 * There are independent three states (unblocked/blocked/requesting) and independent measurement constant groups.
 * Mixed in `FriendProfileScreen.kt` would make that file exceed the 800 line limit,
 * It also makes the two concerns of "data display" and "dangerous operations" entangled.
 */

/**
 * Block/unblock operation block (the only dangerous operation on the entire page).
 *
 * ## Bidirectional operation
 *
 * | state | copy | background color | content color | click |
 * | --- | --- | --- | --- | --- |
 * | Not blocked | Blocked | `blockSurface` (light red) | `blockContent` (red) | Click "Confirm Block" → Blocked |
 * | Blocked | **Unblocked** | `surfaceVariant` (neutral gray) | `onSurfaceVariant` | Click "Confirm Cancel" → Dismiss |
 * | Requesting | Original copy | — | 50% transparent | Unclickable |
 *
 * ## Why use neutral gray instead of red when blackened?
 *
 * "Blocking" is a dangerous move → Red alert;
 * "Unblock" is a **recovery** action → you should not continue to use dangerous colors, otherwise the user will think that another destructive operation is being clicked.
 * But it can’t be made into the main color (that will become the main operation of the page), so use neutral gray:
 * It's pointable, restrained, and doesn't steal the show.
 *
 * ## Specification
 *
 * | item | value | based on |
 * | --- | --- | --- |
 * | Row height | **56dp** | The same height as the data row, forming a stable 56 rhythm |
 * | Rounded Corners | **12dp** | Same family as Project Menu Rounded Corners |
 * | Left and right inner spacing | **16dp** | The inner spacing must be > rounded so that the rounded corners are not cramped |
 * | Icon | **20dp** | Inline auxiliary element, one step smaller than the capsule icon 24dp |
 * | icon-textspacing | **10dp** | visual centermore stable |
 * | Top and bottom space | **16dp + 12dp divider** | See `SectionDivider` |
 */
@Composable
internal fun BlockRow(
    profile: FriendProfile,
    blocking: Boolean,
    onClick: () -> Unit,
) {
    val colors = NIMTheme.colors

    val blocked = profile.isBlocked
    // It cannot be clicked while the request is in progress (to prevent repeated submission); it can be clicked in other statuses.
    val enabled = !blocking

    var showConfirm by remember { mutableStateOf(false) }

    val shape = RoundedCornerShape(BLOCK_CORNER)

    // Blackened → neutral gray (recovery action); not blackened → light red (dangerous action)
    val bgColor = if (blocked) colors.surfaceVariant else colors.blockSurface
    val contentColor = if (blocked) colors.onSurfaceVariant else colors.blockContent

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(BLOCK_ROW_HEIGHT)
            .clip(shape)
            .background(bgColor)
            .then(
                if (enabled) {
                    Modifier.clickable { showConfirm = true }
                } else {
                    Modifier
                },
            )
            .alpha(if (blocking) BLOCKING_ALPHA else 1f)
            .padding(horizontal = BLOCK_PADDING_H),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BLOCK_ICON_TEXT_GAP),
        ) {
            Icon(
                imageVector = NIMTheme.icons.shieldCheck.resolve(),
                contentDescription = null,
                tint = contentColor,
                // The negative offset offset icon comes with white space to align the ink BLOCK_PADDING_H
                modifier = Modifier
                    .size(BLOCK_ICON_SIZE)
                    .offset(x = -BLOCK_ICON_VISUAL_INSET),
            )
            Text(
                text = stringResource(
                    if (blocked) R.string.profile_unblock_action else R.string.profile_block,
                ),
                fontSize = 16.sp,
                lineHeight = (16 * 1.4f).sp,
                color = contentColor,
            )
        }
    }

    if (showConfirm) {
        // The color of the copy and button switches according to the direction: use dangerous red to block, and use the main color to cancel (not to create a sense of tension)
        val titleRes = if (blocked) {
            R.string.profile_unblock_confirm_title
        } else {
            R.string.profile_block_confirm_title
        }
        val msgRes = if (blocked) {
            R.string.profile_unblock_confirm_message
        } else {
            R.string.profile_block_confirm_message
        }
        val okRes = if (blocked) {
            R.string.profile_unblock_confirm_ok
        } else {
            R.string.profile_block_confirm_ok
        }
        // Blacklisting is a destructive operation (use red), canceling blacklisting is not (use main color)
        NIMConfirmDialog(
            title = stringResource(titleRes),
            message = stringResource(msgRes),
            confirmText = stringResource(okRes),
            destructive = !blocked,
            onConfirm = {
                showConfirm = false
                onClick()
            },
            onDismiss = { showConfirm = false },
        )
    }
}

/*Black block height: same height as the data line (56dp), forming a stable vertical rhythm*/
internal val BLOCK_ROW_HEIGHT = 56.dp

/*Black block rounded corners: same family as item menu rounded corners (12dp)*/
internal val BLOCK_CORNER = 12.dp

/*The inner distance between the left and right sides of the blackened block must be larger than the rounded corners (12dp) so that the rounded corners are not cramped.*/
internal val BLOCK_PADDING_H = 16.dp

/*Black block icon: inline auxiliary element, one step smaller than the capsule icon 24dp*/
internal val BLOCK_ICON_SIZE = 20.dp

/**
 * **Visual left compensation** for icons.
 *
 * The ink of the shield graphic on the 20dp canvas is only about 13.7dp, leaving ~3.15dp of blank space on the left and right.
 * Without compensation, the visual content will start at 19.1dp instead of the designed 16dp.
 * The whole block looks "inward" and the left margin is wider than the right.
 *
 * The compensation measure takes the measured ink margin (3dp), so that the **ink** is aligned at 16dp, not canvas aligned.
 * This is standard practice for icon layout: alignment looks at the ink, not the bounding box.
 */
internal val BLOCK_ICON_VISUAL_INSET = 3.dp

/*Spacing between icon and text: 20dp, 10dp for icon, more stable visual center of gravity*/
internal val BLOCK_ICON_TEXT_GAP = 10.dp

/**
 * The height of the barrier between "data area ↔ hazardous operations".
 *
 * 12dp: Align the grouping spacing of the design draft (`--g-sep`).
 * It is more obvious than the hairline and more compact than the 28dp blank space, which just expresses "crossing a level".
 */
internal val SECTION_DIVIDER_HEIGHT = 12.dp

/**
 * Draw out the distance between the black block and the upper dividing line, the dividing line and the data area.
 *
 * 16dp: The separation is provided by the banner line. To leave blank space, just keep the line away from the content.
 * There is no need to use large white spaces to "hint" the hierarchy.
 */
internal val BLOCK_SECTION_GAP = 16.dp

/*Blacken the white space from the bottom of the page*/
internal val BLOCK_BOTTOM_GAP = 24.dp

/*Opacity while request is in progress*/
internal const val BLOCKING_ALPHA = 0.5f

/** online status dot（design draft `.ci-dot{background:#34C759}`） */
// Online green point uses NIMTheme.colors.presenceOnline instead (changes with skin)

/*Factory that passes accountId to [FriendProfileViewModel]*/
internal fun profileViewModelFactory(accountId: String): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            FriendProfileViewModel(accountId) as T
    }
