/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.chatcore.ui.component.NIMOnlineDot
import com.netease.yunxin.kit.chatcore.ui.component.NIMOnlineDotLargeAvatarInset
import com.netease.yunxin.kit.chatcore.ui.component.NIMSectionCard
import com.netease.yunxin.kit.chatcore.ui.component.NIMSectionDivider
import com.netease.yunxin.kit.im.contact.R

/**
 * The content blocks of the business card page: information area, quick operations, Shared Content, and content rows.
 *
 * ## Why split from UserCardScreen.kt
 *
 * `UserCardScreen.kt` reaches 843 lines, exceeding the 800-line limit of `code_guard`.
 * The dividing line of splitting is divided according to responsibilities: **The "page skeleton" (background/navigation/overlay/shell) remains in Screen,
 * The "content block" (pure display, only eating state and callbacks) is placed here**.
 *
 * In this way, Screen only has assembly logic left, and only this file needs to be touched when changing visual details.
 *
 * ## Why are these components private?
 *
 * They are not general components and only serve the business card page; exposing them will induce others to use them directly.
 * "Two sets of implementations of the same vision" appear. To reuse, chatcore must be mentioned first.
 */

/**
 * Data area (`341:9355`): avatar + name/subtitle.
 *
 * ## What does the subtitle show (user 2026-12-23)
 *
 * **Mobile phone number** is displayed below the nickname (displayName); if there is no mobile phone number, the subtitle will not be displayed.
 * The previous rule of "display three lines of remarks/nickname/id when there are remarks" has been revoked according to user confirmation.
 *
 * The mobile phone number comes from `V2NIMUser.mobile` (see the `mobile` field of [UserCardViewModel]),
 * The subtitle of the friend search page also uses the same data source.
 */
@Composable
internal fun UserCardProfile(
    state: UserCardState.Content,
    /**
     * Real-time online status.
     *
     * Not reading from `state`: `state.isOnline` is just a snapshot when entering the page,
     * The online situation will change (the other party logs out), and the real-time value must be passed by the caller.
     */
    isOnline: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = UserCardMetrics.PROFILE_INSET_H,
                end = UserCardMetrics.PROFILE_INSET_H,
                top = UserCardMetrics.PROFILE_TOP_INSET,
                bottom = UserCardMetrics.PROFILE_INSET_V,
            ),
        verticalArrangement = Arrangement.spacedBy(UserCardMetrics.PROFILE_GAP),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(UserCardMetrics.PROFILE_HEAD_HEIGHT)
                .padding(vertical = UserCardMetrics.PROFILE_HEAD_INSET_V),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(UserCardMetrics.AVATAR_GAP),
        ) {
            Box {
                NIMAvatar(
                    url = state.avatarUrl,
                    name = state.displayName,
                    colorKey = state.accountId,
                    size = UserCardMetrics.AVATAR_SIZE,
                )
                // Online points: Only friends are displayed - strangers do not talk about "online".
                //
                // The business card page is "this person's homepage". It only displays green dots for friends who are online, and does not draw gray dots for offline friends.
                // Reuse a unified 10dp / 1dp white inner stroke.
                if (state.isFriend && isOnline) {
                    NIMOnlineDot(
                        online = true,
                        borderColor = NIMTheme.colors.surface,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(
                                end = NIMOnlineDotLargeAvatarInset,
                                bottom = NIMOnlineDotLargeAvatarInset,
                            ),
                    )
                }
            }

            // The information group on the right side of the avatar
            //
            // User 2026-12-23: The mobile phone number is displayed below the nickname (if there is no mobile phone number, the subtitle will not be displayed).
            // The previous rule of "display three lines of remarks/nickname/id when friends have comments" has been revoked.
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = state.displayName,
                    fontSize = UserCardMetrics.NAME_SIZE,
                    fontWeight = FontWeight.SemiBold,
                    color = NIMTheme.colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                // Mobile phone number (V2NIMUser.mobile): If it is empty, the entire line will not occupy space.
                if (state.mobile.isNotBlank()) {
                    Text(
                        text = state.mobile,
                        fontSize = UserCardMetrics.PHONE_SIZE,
                        color = NIMTheme.colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Signature (interface specification `341:9359`): a separate line below the avatar line, color #333, 15px.
        // When there is no signature, the entire line does not occupy space - do not leave a blank space.
        if (state.sign.isNotBlank()) {
            Text(
                text = state.sign,
                fontSize = UserCardMetrics.BIO_SIZE,
                color = NIMTheme.colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Quick operation (`341:9366`): Only friends display 4 shortcut buttons; "Add Friend" for non-friends is below the data area. */
@Composable
internal fun UserCardQuickActions(
    onSendMessage: () -> Unit,
    onVideoCall: () -> Unit,
    onAudioCall: () -> Unit,
    onSearch: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = UserCardMetrics.QUICK_INSET_H,
                vertical = UserCardMetrics.QUICK_INSET_V,
            ),
        horizontalArrangement = Arrangement.spacedBy(UserCardMetrics.QUICK_GAP),
    ) {
        QuickAction(
            label = stringResource(R.string.user_card_quick_message),
            onClick = onSendMessage,
            modifier = Modifier.weight(1f),
        ) { UserCardIconMessage() }
        QuickAction(
            label = stringResource(R.string.user_card_quick_video),
            onClick = onVideoCall,
            modifier = Modifier.weight(1f),
        ) { UserCardIconVideo() }
        QuickAction(
            label = stringResource(R.string.user_card_quick_audio),
            onClick = onAudioCall,
            modifier = Modifier.weight(1f),
        ) { UserCardIconAudio() }
        // Search Enter the current conversation message search page, and switch to the text Tab by default.
        QuickAction(
            label = stringResource(R.string.user_card_quick_search),
            onClick = onSearch,
            modifier = Modifier.weight(1f),
        ) { UserCardIconSearch() }
    }
}

@Composable
internal fun QuickAction(
    label: String,
    /**
     * Click callback; **null means the item is temporarily unavailable** (does not respond to clicks).
     *
     * Use nullable instead of empty to implement `{}`: the former can be seen at a glance at the call point that "this button has no function."
     * The latter reads like "I took it but forgot to write it."
     */
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    /**
     * Weakened style: The text turns gray, indicating "This is not the current recommended action."
     *
     * Use `alpha` instead of changing a set of color constants - three skins (Default / WarmSand / Dark)
     * Unlike surfaceVariant , writing grayscale will cause problems on dark skin.
     */
    muted: Boolean = false,
    icon: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(UserCardMetrics.QUICK_RADIUS))
            .background(NIMTheme.colors.sectionCardBackground)
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
            .padding(
                horizontal = UserCardMetrics.QUICK_PADDING_H,
                vertical = UserCardMetrics.QUICK_PADDING_V,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(UserCardMetrics.QUICK_ICON_GAP),
    ) {
        icon()
        Text(
            text = label,
            fontSize = UserCardMetrics.QUICK_TEXT_SIZE,
            color = if (muted) NIMTheme.colors.onSurfaceVariant else NIMTheme.colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Content area (`341:9297`).
 *
 * ## Cropping of user 2026-12-10
 *
 * - **Remove Links**
 * - **Remove the entire Group in Common module**
 * - Keep the bottom **Block row** (interface specification `341:9349`)
 *
 * The copy of the Block row is "Block + Notes > Username > id" - the same set of priorities as the navigation title.
 * Provided by [UserCardState.Content.displayName].
 *
 * @param state current information
 * @param onBlockClick click Block line
 */
@Composable
internal fun UserCardSections(
    state: UserCardState.Content,
    onBlockClick: () -> Unit,
    onUnblock: () -> Unit,
    /** Open the "Mark" message list */
    onOpenMark: (String) -> Unit = {},
    /** Open the current conversation message search page and switch to the Media Tab */
    onOpenMediaSearch: (String) -> Unit = {},
    /** Open the current session message search page and switch to Documents/Files Tab */
    onOpenDocumentsSearch: (String) -> Unit = {},
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(UserCardMetrics.CARD_GAP),
    ) {
        NIMSectionCard {
            Column(modifier = Modifier.fillMaxWidth()) {
                UserCardSectionTitle(stringResource(R.string.user_card_shared_content))
                NIMSectionDivider()
                // The Links and Group in Common interface specifications have been tailored according to user requirements; Media / Documents are retained.
                // The two rows of statistical subtitles are not filled in yet (the function has not been implemented, and no false numbers are made).
                UserCardContentRow(
                    title = stringResource(R.string.user_card_media),
                    subtitle = "",
                    onClick = { onOpenMediaSearch(state.accountId) },
                )
                NIMSectionDivider()
                UserCardContentRow(
                    title = stringResource(R.string.user_card_documents),
                    subtitle = "",
                    onClick = { onOpenDocumentsSearch(state.accountId) },
                )
                NIMSectionDivider()
                UserCardContentRow(
                    title = stringResource(R.string.profile_action_mark),
                    subtitle = "",
                    onClick = { onOpenMark(state.accountId) },
                )
            }
        }
        UserCardBlockButton(state = state, onBlockClick = onBlockClick, onUnblock = onUnblock)
    }
}

/** Block title (same geometry as group setting `TeamSettingRows.SectionTitle`: 32dp high, content start 16dp, vertically centered). */
@Composable
private fun UserCardSectionTitle(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(UserCardMetrics.SECTION_TITLE_HEIGHT)
            .padding(horizontal = UserCardMetrics.CARD_CONTENT_INSET),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = text,
            fontSize = UserCardMetrics.SECTION_TITLE_SIZE,
            fontWeight = FontWeight.Bold,
            color = NIMTheme.colors.onSurface,
        )
    }
}

/**
 * Basic Information: Account ID / Gender / Birthday / Email (confirmed by user 2026-12-23).
 *
 * Fixed display of these four items; **leave blank** when not set (Not set will no longer be displayed).
 * A single white card, located between Quick Actions and Shared Content (the card format is consistent with the group settings).
 */
@Composable
internal fun UserCardBasicInformation(state: UserCardState.Content) {
    // The Gender value is aligned with the old project: 1=male, 2=female, and the rest (including 0) are left blank.
    val genderText = when (state.gender) {
        1 -> stringResource(R.string.user_card_gender_male)
        2 -> stringResource(R.string.user_card_gender_female)
        else -> ""
    }
    NIMSectionCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            UserCardSectionTitle(stringResource(R.string.user_card_basic_info))
            NIMSectionDivider()
            UserCardContentRow(
                title = stringResource(R.string.user_card_account_id),
                subtitle = state.accountId,
                onClick = null,
                showArrow = false,
            )
            NIMSectionDivider()
            UserCardContentRow(
                title = stringResource(R.string.user_card_gender),
                subtitle = genderText,
                onClick = null,
                showArrow = false,
            )
            NIMSectionDivider()
            UserCardContentRow(
                title = stringResource(R.string.profile_birthday),
                subtitle = state.birthday,
                onClick = null,
                showArrow = false,
            )
            NIMSectionDivider()
            UserCardContentRow(
                title = stringResource(R.string.profile_email),
                subtitle = state.email,
                onClick = null,
                showArrow = false,
            )
        }
    }
}

/** Bottom operation button: the same width and rounded corners as the block card, the content is 12dp above and below (the bottom exit button is set in the same group). */
@Composable
private fun UserCardBottomActionButton(
    label: String,
    labelColor: Color,
    onClick: () -> Unit,
) {
    NIMSectionCard(
        verticalPadding = UserCardMetrics.BLOCK_BUTTON_VERTICAL_PADDING,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(UserCardMetrics.BLOCK_BUTTON_HEIGHT)
                .padding(horizontal = UserCardMetrics.CARD_CONTENT_INSET),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                fontSize = UserCardMetrics.ROW_TITLE_SIZE,
                color = labelColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Block / Unblock button at the bottom of friends. */
@Composable
private fun UserCardBlockButton(
    state: UserCardState.Content,
    onBlockClick: () -> Unit,
    onUnblock: () -> Unit,
) {
    UserCardBottomActionButton(
        label = if (state.blocked) {
            stringResource(R.string.user_card_unblock_action, state.displayName)
        } else {
            stringResource(R.string.user_card_block_action, state.displayName)
        },
        labelColor = if (state.blocked) {
            NIMTheme.colors.onSurfaceVariant
        } else {
            BlockActionRed
        },
        onClick = if (state.blocked) onUnblock else onBlockClick,
    )
}

/**
 * Non-Friends Add Friend / Unblock button.
 *
 * User 2026-12-24: Mentioned below the information area, 60dp away from the information area; Basic Information is hidden for non-friends.
 * When blocked, you can still click to unblock it (user 2026-12-11 rule: gray does not mean disabled).
 */
@Composable
internal fun UserCardAddFriendButton(
    state: UserCardState.Content,
    onAddFriend: () -> Unit,
    onUnblock: () -> Unit,
) {
    UserCardBottomActionButton(
        label = if (state.blocked) {
            stringResource(R.string.user_card_unblock_action, state.displayName)
        } else {
            stringResource(R.string.user_card_add_friend)
        },
        labelColor = if (state.blocked) {
            NIMTheme.colors.onSurfaceVariant
        } else {
            // User 2026-12-17: The text of the non-friend Add button is changed to blue; searchHighlight is the existing semantic color that remains blue in the three sets of skins.
            NIMTheme.colors.searchHighlight
        },
        onClick = if (state.blocked) onUnblock else onAddFriend,
    )
}

/**
 * A line in the content area (interface specification `341:9319`, etc.).
 *
 * Left and right layout: 14sp black title on the left, 14sp gray subtitle on the right, 6×12 arrow at the end of the line, full line height 48.
 *
 * @param subtitle subtitle; **No placeholder when empty string** (to avoid a blank line)
 * @param onClick click callback; null means it is not clickable yet
 */
@Composable
internal fun UserCardContentRow(
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    showArrow: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(UserCardMetrics.ROW_HEIGHT)
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
            .padding(horizontal = UserCardMetrics.CARD_CONTENT_INSET),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = UserCardMetrics.ROW_TITLE_SIZE,
            color = NIMTheme.colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = subtitle,
                fontSize = UserCardMetrics.ROW_SUB_SIZE,
                color = NIMTheme.colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
            )
        }
        if (showArrow) {
            Spacer(Modifier.width(UserCardMetrics.ROW_TRAILING_GAP))
            UserCardRowArrow()
        }
    }
}

/**
 * Block The text color of the row.
 *
 * Interface specification `341:9353` color filling `#F24957`. This is the red color specified by the interface specification for the action "Block".
 * It is not the same value as `unreadBadge` of the topic, so the token is not set.
 */
private val BlockActionRed = Color(0xFFF24957)
