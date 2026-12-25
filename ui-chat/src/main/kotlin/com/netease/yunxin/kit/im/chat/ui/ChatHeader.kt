/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.chatcore.ui.component.NIMOnlineDot

/**
 * Chat header bar.
 *
 * ## Geometry (messages-standalone screen 01, all measured)
 *
 * ```
 * Header COMPONENT 402×60 @ y=61
 * ├ Left FRAME 183×44 @ l=16
 * │ ├ Return to hot zone 44×44 @ l=16 (icon 24×24 @ l=24, arrow with inner distance 7.75/5)
 * │ └ Avatar 40×40 @ l=72 + Title 14sp @ l=120
 * └ Right FRAME 44×44 @ l=342 ← 2026-12-07 Supplement
 *     └ Icon 24×24 @ l=352, t=79 (vertically centered)
 * ```
 *
 * Header column height 60, left and right padding 16, title 14sp/600.
 *
 * Implementation constraints: "opaque bottom + level higher than the message area = messages rolling off the screen are naturally covered,
 * Instead of relying on overflow hard cutting (hard cutting will expose the straight edge at 117, the actual measured difference is 6px)."
 * So here we use **opaque surface background** without setting any transparency.
 *
 * ## Right button click behavior
 *
 * User 2026-12-07 explicitly requested "Click empty to implement, group settings will not be implemented yet."
 * This part of the old project is `MessageProperties.titleBarRightClick` configurable callback (default null),
 * So here is the same as the `onMoreClick` parameter, which is empty by default.
 *
 * @param onMoreClick Click on the "More" button on the right. Default empty implementation
 */
@Composable
internal fun ChatHeader(
    title: String,
    subtitle: String,
    avatarUrl: String,
    onBack: () -> Unit,
    onMoreClick: () -> Unit = {},
    /**
     * Whether to display the two buttons "Audio Call + Video Call" (instead of "More").
     *
     * User 2026-12-10:
     * > "The button in the upper right corner of the title is replaced by audio call and video call"
     *
     * Only takes effect for **single chat**; group chat still displays "more" (the entrance to group settings is here,
     * Group calls are not included in this issue).
     */
    showCallActions: Boolean = false,
    /** Audio calls*/
    onAudioCall: () -> Unit = {},
    /** Video call*/
    onVideoCall: () -> Unit = {},
    /**
     * Click the "Avatar + Name" area.
     *
     * User 2026-12-10:
     * > "Click on the user's avatar and name on the title to jump to the friend's business card page"
     *
     * Default empty implementation: There is currently no corresponding page here for group chat (for group business cards, go to the group settings in "More").
     */
    onProfileClick: () -> Unit = {},
    /**
     * Whether the peer is online.
     *
     * Only meaningful for **single chat**. The caller passes `showCallActions = true` (single chat) before rendering.
     * Even if the group chat is uploaded, it will not be drawn - "Who is online" in the group is meaningless.
     *
     * Align old project `ChatP2PViewModel.subscribeOnlineStatus`.
     */
    isOnline: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ChatMetrics.Screen.HEADER_HEIGHT)
            .background(NIMTheme.colors.surface)
            // Separate the left and right padding: align the left side with the message line avatar (12), and keep 16 on the right side
            .padding(
                start = ChatMetrics.Screen.HEADER_PADDING_START,
                end = ChatMetrics.Screen.HEADER_PADDING_H,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Return key: Hot zone 44×44, icon **24×24** centered.
        //
        // ## User 2026-12-11 Article 1: The icon is consistent with the group settings page
        //
        // The group settings page `NIMSecondaryNavBar.BackButton` uses `spacing.iconSize`
        // (=24dp). Here it turns out to be 18dp, which is visibly different from the group settings.
        // Now unified into `NIMTheme.spacing.iconSize`, if you change the two places, you will change them together.
        //
        // ⚠️ Must `requiredSize`: `size(44.dp)` will be expanded by the minimum touch target (48dp),
        // The measured hot area on the real machine changes to 48dp, and the entire rear element is pushed to the right by 2dp.
        Box(
            modifier = Modifier
                .requiredSize(ChatMetrics.Screen.HEADER_ACTION_SIZE)
                .clip(CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = NIMTheme.icons.back.resolve(),
                contentDescription = stringResource(R.string.chat_back),
                tint = NIMTheme.colors.onSurface,
                modifier = Modifier.size(NIMTheme.spacing.iconSize),
            )
        }

        // ## User 2026-12-11 Article 2: Spacing between avatar and return button = 24dp
        //
        // It turns out to be 12dp. After changing to 24, "Return to the right edge of the hot area → the left edge of the avatar" is exactly the width of an avatar.
        // Visually divide "navigation action" and "conversation body" into two sections.
        Box(modifier = Modifier.width(ChatMetrics.Screen.HEADER_BACK_TO_AVATAR_GAP))

        // "Avatar + Name" can be clicked as a whole → Friend's business card (required by user 2026-12-10)
        //
        // ⚠️ Use `weight(1f)` instead of adding weight to each child element:
        // In this way, clicking on the hot area covers the entire horizontal space, and the user clicks on the blank space to the right of the name to trigger it.
        // Comply with Material's principle of "touch target ≥ 48dp and as large as possible".
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onProfileClick)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Avatar + online points.
            //
            // It only shows up in single chat: "Who is online" in the group is meaningless, and a dot is added to the 40dp avatar.
            // In the context of a group chat, it will be misread as "someone in this group is online."
            Box {
                NIMAvatar(
                    url = avatarUrl,
                    name = title,
                    colorKey = title,
                    size = ChatMetrics.Screen.HEADER_AVATAR_SIZE,
                    modifier = Modifier.clip(CircleShape),
                )
                // Only online single chats display green dots; the default 10dp / 1dp white inner stroke of the online dot component is uniformly reused.
                if (showCallActions && isOnline) {
                    NIMOnlineDot(
                        online = true,
                        borderColor = NIMTheme.colors.surface,
                        modifier = Modifier.align(Alignment.BottomEnd),
                    )
                }
            }

            // The right edge of the avatar is 72+40=112 → the left edge of the title is 120, with an interval of **8dp**
            Box(modifier = Modifier.width(8.dp))

            Column {
                Text(
                    text = title,
                    fontSize = ChatMetrics.Screen.HEADER_TITLE_FONT_SIZE.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NIMTheme.colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = NIMTheme.colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (showCallActions) {
            // Single chat: Right side = audio call + video call (requested by user 2026-12-10)
            //
            // The distance between the two buttons is `HEADER_CALL_GAP` (0 from 2026-12-11):
            // 44×2 = 88dp, 44dp wider than the original single "more" (44dp),
            // The "avatar + name" area is automatically replaced by `weight(1f)`. If the title is too long, it will be truncated by an ellipsis.
            //
            // When the spacing is 0, the width of the lower Box is 0 and does not occupy any space.
            // Keep this Box (instead of deleting it):
            // To adjust the interval back in the future, you only need to change the constant, and there is no need to change the layout structure.
            HeaderActionButton(
                icon = NIMTheme.icons.audioCall.resolve(),
                description = stringResource(R.string.chat_audio_call),
                onClick = onAudioCall,
            )
            Box(modifier = Modifier.width(ChatMetrics.Screen.HEADER_CALL_GAP))
            HeaderActionButton(
                icon = NIMTheme.icons.videoCall.resolve(),
                description = stringResource(R.string.chat_video_call),
                onClick = onVideoCall,
            )
        } else {
            // Group chat (or call not enabled): Right side = "More", enter group settings
            HeaderActionButton(
                icon = NIMTheme.icons.headerMore.resolve(),
                description = stringResource(R.string.chat_more),
                onClick = onMoreClick,
            )
        }
    }
}

/**
 * Action button on the right side of the title bar: hot area 44×44, icon 24×24 centered.
 *
 * ## Why extract it separately?
 *
 * Originally, write the same `Box + requiredSize + clip + clickable + Icon` in both "More" and "Return",
 * There are now three common buttons on the right side (audio call/video call/more), which can be extracted to avoid three duplications.
 *
 * ## ⚠️ Must `requiredSize`
 *
 * `size(44.dp)` will be expanded by Compose's minimum touch target (48dp),
 * The actual measurement of the hot zone on the real machine changes to 48dp, and the entire following elements are pushed to the right by 2dp.
 */
@Composable
private fun HeaderActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .requiredSize(ChatMetrics.Screen.HEADER_ACTION_SIZE)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = NIMTheme.colors.onSurface,
            modifier = Modifier.size(24.dp),
        )
    }
}
