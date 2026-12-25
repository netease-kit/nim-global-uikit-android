/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.ui

import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.chatcore.ui.component.NIMErrorState
import com.netease.yunxin.kit.chatcore.ui.component.NIMOnlineDot
import com.netease.yunxin.kit.chatcore.ui.component.NIMOnlineDotLargeAvatarInset
import com.netease.yunxin.kit.chatcore.ui.component.NIMSecondaryNavBar
import com.netease.yunxin.kit.im.contact.R
import com.netease.yunxin.kit.im.contact.model.FriendProfile
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.ui.Modifier

/**
 * Dimensions of friend profile pages.
 *
 * ⚠️ All taken from the CSS of the "Friend Information Page" starting from line 782 of the interface specification `skin-default.html`.
 * The comment also states that "all dimensions on this page come from the node attributes of interface specification 30:666 and are not recommended by myself."
 */
/**
 * content areahorizontalinset（20dp）。
 *
 * The reason why it is made into an extension function instead of using `padding` directly:
 * The two types of sub-items "indented" and "unindented" are mixed together on the page and unified into a semantic name.
 * It is easier to read than scattered `padding(horizontal = 20.dp)`, and also facilitates unified adjustment in the future.
 */
private fun Modifier.inset(): Modifier = this.padding(horizontal = ProfileMetrics.CONTENT_H_INSET)

private object ProfileMetrics {
    /*Secondary page header column height*/
    val NAV_HEIGHT = 56.dp

    /** back button 40 circular background */
    val BACK_SIZE = 40.dp

    /** top barhorizontalpadding */
    val NAV_H_INSET = 20.dp

    /*The left and right inner margins of the content area (given here uniformly, each block no longer needs to be added by itself)*/
    val CONTENT_H_INSET = 20.dp

    /*Avatar diameter*/
    val AVATAR_SIZE = 80.dp

    /** namefont size */
    val NAME_SIZE = 28.sp

    /** phone/signaturefont size */
    val BODY_SIZE = 16.sp

    /** */
    val PILL_HEIGHT = 66.dp

    /*capsule rounded corners*/
    val PILL_RADIUS = 20.dp

    /*capsule icon*/
    val PILL_ICON = 24.dp

    /*Group title height*/
    val SECTION_TITLE_HEIGHT = 41.dp

    /** section headerfont size */
    val SECTION_TITLE_SIZE = 20.sp

    /*Data row height*/
    val CELL_HEIGHT = 56.dp
}

/**
 * friend profile page。
 *
 * ## Layout (Screen 09 of Interface Specification)
 *
 * ```
 * ‹ Contacts                          ← top bar 56，40 circular backgroundback + 16/600 title
 * (80 avatar·green dot) Emma Wilson ← Name 28/700
 *                +11 435 555 0182      ← phone 16
 * Coffee, photography & good design    ← signature 16/24
 * [Message][Video][Audio][Search] ← 4 capsules 66 high r20
 * Shared Content ← Group Title 20/600 High 41
 * Media 24 photos… › ← Line 56, title left/subtitle right
 *   Documents                8 files ›
 *   Links                   12 links ›
 * Group in Common
 *   Design Team         12 members  ›
 *   …
 * Block Emma Wilson ← red text, no arrow
 * ```
 *
 * ## Integration with feature list (confirmed with user)
 *
 * - Interface standard 4 capsules + two shared/common group partitions **Full Painting**
 * - Account ID/nickname/remarks/birthday/mobile phone/email required by v4 list **please add it below the signature**
 *
 * ## Unimplemented functionality
 *
 * "For functions that are not yet available on the page, the click event will not be executed yet"——Video / Audio / Search /
 * Shared Content / Group in Common There is no response for the time being when clicking these buttons (the corresponding pages have not been created yet).
 */
@Composable
fun FriendProfileScreen(
    accountId: String,
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit = {},
    onAddFriend: (String) -> Unit = {},
    onBlock: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: FriendProfileViewModel = viewModel(
        key = "profile_$accountId",
        factory = profileViewModelFactory(accountId),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val blocking by viewModel.blocking.collectAsStateWithLifecycle()
    // online account set：drives in real timegreen dot
    val onlineAccounts by viewModel.onlineAccounts.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    // The blackout state is recalibrated every time the page returns to the foreground.
    //
    // Scenario: The user unblocks the blacklist on the blacklist page, and the ViewModel is retained by the navigation layer when returning to this page.
    // (`SaveableStateProvider`), it will not be reloaded, and the button will stay in the old state.
    LifecycleResumeEffect(Unit) {
        viewModel.refreshBlockState()
        onPauseOrDispose { }
    }

    // Use Toast prompt when the blacklist fails (one-time)
    val context = LocalContext.current
    LaunchedEffect(message) {
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    FriendProfileContent(
        state = state,
        isOnline = accountId in onlineAccounts,
        blocking = blocking,
        onBack = onBack,
        onSendMessage = { onSendMessage(accountId) },
        onAddFriend = { onAddFriend(accountId) },
        // Block/unblock ViewModel. After success, isBlocked will be updated by ViewModel.
        // The button status is refreshed accordingly; the external callback is only used to notify the host (such as refreshing the blacklist page)
        onToggleBlock = { blockNow ->
            if (blockNow) viewModel.block() else viewModel.unblock()
            onBlock(accountId)
        },
        onRetry = { viewModel.load() },
        modifier = modifier,
    )
}

/**
 * content area（does not depend on ViewModel，for conveniencepreview）。
 */
@Composable
fun FriendProfileContent(
    state: FriendProfileState,
    /*Real-time online status (calculated by Screen from the global collection)*/
    isOnline: Boolean,
    onBack: () -> Unit,
    onSendMessage: () -> Unit,
    onAddFriend: () -> Unit,
    /*The parameter true means "block", false means "unblock"*/
    onToggleBlock: (Boolean) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    blocking: Boolean = false,
) {
    val colors = NIMTheme.colors

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface),
    ) {
        // The title is fixed to "Friend Information" and does not follow the friend's name.
        // If you use a name as a title, the long name will squeeze the title into an ellipsis and duplicate the 28sp big name below.
        NIMSecondaryNavBar(
            title = stringResource(R.string.profile_screen_title),
            onBack = onBack,
            // Detail page: The title is centered, and the visual focus is on the avatar and name below.
            centerTitle = true,
        )

        when (state) {
            FriendProfileState.Loading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = colors.primary)
            }

            is FriendProfileState.Error -> NIMErrorState(
                onRetry = onRetry,
                title = stringResource(R.string.profile_load_failed),
            )

            is FriendProfileState.Content -> ProfileBody(
                isOnline = isOnline,
                profile = state.profile,
                onSendMessage = onSendMessage,
                onAddFriend = onAddFriend,
                onToggleBlock = onToggleBlock,
                blocking = blocking,
            )
        }
    }
}

/**
 * Data subject (scrollable).
 *
 * Interface specification `⚠ All direct children of a scroll container must have flex:none, otherwise Flex will compress them to the available height`.
 * The corresponding thing in Compose is **Don't use weight**, let each block occupy its own height.
 *
 * ## Indentation strategy: The parent is not indented, and the children are indented individually.
 *
 * The content area requires 20dp left and right margins, but the dividing line above the "blackout" must be **border** (attached to the edge of the screen).
 * If you add padding to the outermost Column, the children will not be able to hold it out no matter how you modify it.
 * (Compose does not allow negative padding, and it will collapse if you try hard).
 *
 * Therefore: the outer Column has no horizontal padding;
 * Information content includes a layer of `inset()` Column;
 * The dividing line is placed outside the wrapping layer, and `fillMaxWidth()` is used to directly fill the screen width.
 */
@Composable
private fun ProfileBody(
    profile: FriendProfile,
    /** real-timeonline status */
    isOnline: Boolean,
    onSendMessage: () -> Unit,
    onAddFriend: () -> Unit,
    onToggleBlock: (Boolean) -> Unit,
    blocking: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        // ----Information area (unified 20dp indent)----
        Column(modifier = Modifier.inset()) {
            ProfileHero(profile, isOnline)

            Spacer(Modifier.height(12.dp))

            // ---- 4 capsules ----
            ActionPills(
                primaryLabel = if (profile.isFriend) {
                    stringResource(R.string.profile_action_message)
                } else {
                    stringResource(R.string.profile_add_friend)
                },
                primaryIcon = if (profile.isFriend) {
                    NIMTheme.icons.tabChat.resolve()
                } else {
                    NIMTheme.icons.addContact.resolve()
                },
                onPrimary = if (profile.isFriend) onSendMessage else onAddFriend,
            )

            // ----Data field (not included in the interface specification, please fill it in according to the function list)----
            ProfileDetailSection(profile)
        }

        // ---- Blackout operation area ----
        //
        // ## Spacing: banner dividing line + moderate white space
        //
        // Before, there was 28dp of pure white space at the top and bottom. The problem was:
        // There are hairlines between every two lines inside the data area. When it comes to "Data Area ↔ Dangerous Operation"
        // There are no lines on the **larger level** boundary, and distance is used to imply relationships.
        // The result is unclear and takes up 56dp of vertical space.
        //
        // Now change it to the same **banner hairline** as the data area (left 0 to right 0):
        // - The segmentation method maintains the same language as the above 6 data lines, and no new rules are introduced
        // - The banner is wider than the content area, making it visually clear that "the boundary of the content block is crossed here"
        // - White space receives 16dp from 28dp because the line already takes over the separation duties
        Spacer(Modifier.height(BLOCK_SECTION_GAP))
        SectionDivider()
        Spacer(Modifier.height(BLOCK_SECTION_GAP))

        // ----Pull out the black block (return to the indentation of the content area)----
        Column(modifier = Modifier.inset()) {
            BlockRow(
                profile = profile,
                blocking = blocking,
                onClick = { onToggleBlock(!profile.isBlocked) },
            )
        }

        Spacer(Modifier.height(BLOCK_BOTTOM_GAP))
    }
}

/**
 * Information area: 80 avatar + online green dot + name 28/700 + phone number + signature.
 *
 * UI specification `.ci-row-top{padding:8px 0}` / `.ci-nm{28/700}` / `.ci-ph{16}`
 * / `.ci-bio{16, line-height 24, margin-top 12}`。
 */
@Composable
private fun ProfileHero(profile: FriendProfile, isOnline: Boolean) {
    val colors = NIMTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Avatar + online green dot in the lower right corner
        Box {
            NIMAvatar(
                url = profile.avatarUrl,
                name = profile.avatarName,
                colorKey = profile.accountId,
                size = ProfileMetrics.AVATAR_SIZE,
            )
            // Online points: Displayed only if friends are online, no gray points are drawn when offline; reuse unified 10dp / 1dp white inner stroke.
            if (profile.isFriend && isOnline) {
                NIMOnlineDot(
                    online = true,
                    borderColor = colors.surface,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            end = NIMOnlineDotLargeAvatarInset,
                            bottom = NIMOnlineDotLargeAvatarInset,
                        ),
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = profile.displayName,
                fontSize = ProfileMetrics.NAME_SIZE,
                fontWeight = FontWeight.Bold,
                lineHeight = (28 * 1.28f).sp,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // The phone is talented and shows
            if (profile.mobile.isNotBlank()) {
                Text(
                    text = profile.mobile,
                    fontSize = ProfileMetrics.BODY_SIZE,
                    lineHeight = (16 * 1.5f).sp,
                    color = colors.onSurface,
                )
            }
        }
    }

    // signatureindependentrow
    if (profile.sign.isNotBlank()) {
        Text(
            text = profile.sign,
            modifier = Modifier.padding(top = 12.dp),
            fontSize = ProfileMetrics.BODY_SIZE,
            lineHeight = 24.sp,
            color = colors.onSurface,
        )
    }
}

/**
 * 4 operating capsules.
 *
 * UI specification `.ci-pill{flex:1; height:66; radius:20; bg:#F3F3F3}` +
 * Icon 24 + text 12, arranged vertically with gap 4.
 *
 * ## The relationship between the first capsule and the function list
 *
 * The four interface specifications are all fixed actions. The function list requires "Friends → Send message" and "Non-Friends → Add friends".
 * So **the first capsule is switched by isFriend**, and the last three (Video/Audio/Search) maintain the interface standard style.
 * But the click is not done yet (the corresponding page has not been implemented yet).
 */
@Composable
private fun ActionPills(
    primaryLabel: String,
    primaryIcon: ImageVector,
    onPrimary: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ProfilePill(
            icon = primaryIcon,
            label = primaryLabel,
            modifier = Modifier.weight(1f),
            onClick = onPrimary,
        )
        ProfilePill(
            icon = NIMTheme.icons.tabChat.resolve(),
            label = stringResource(R.string.profile_action_video),
            modifier = Modifier.weight(1f),
            // Video calls are a function of the chat page and will not be used in this round.
            onClick = null,
        )
        ProfilePill(
            icon = NIMTheme.icons.bell.resolve(),
            label = stringResource(R.string.profile_action_audio),
            modifier = Modifier.weight(1f),
            onClick = null,
        )
        ProfilePill(
            icon = NIMTheme.icons.search.resolve(),
            label = stringResource(R.string.profile_action_search),
            modifier = Modifier.weight(1f),
            onClick = null,
        )
    }
}

/**
 * Single capsule.
 *
 * @param onClick passing null means that the function is not implemented and **does not respond to clicks** (and does not display press feedback)
 */
@Composable
private fun ProfilePill(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)?,
) {
    val colors = NIMTheme.colors
    val enabled = onClick != null
    val contentColor = if (enabled) colors.onSurface else colors.onSurfaceVariant

    Column(
        modifier = modifier
            .height(ProfileMetrics.PILL_HEIGHT)
            .clip(RoundedCornerShape(ProfileMetrics.PILL_RADIUS))
            .background(colors.surfaceVariant.copy(alpha = if (enabled) 1f else 0.5f))
            .let { if (enabled) it.clickable(onClick = onClick!!) else it },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(ProfileMetrics.PILL_ICON),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            lineHeight = (12 * 1.2f).sp,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Data field area.
 *
 * ## Why does the interface specification not have this paragraph?
 *
 * The interface specification only draws "avatar + name + phone number + signature". But the v4 manifest explicitly requires showing
 * "Account ID, nickname, birthday, mobile phone number, email address", fill in the missing fields here.
 *
 * Empty values ​​uniformly display "not set" instead of leaving blank - blank will make people think that the loading is not completed.
 */
@Composable
private fun ProfileDetailSection(profile: FriendProfile) {
    ProfileSection(title = stringResource(R.string.profile_sec_info)) {
        ProfileCell(
            title = stringResource(R.string.profile_account),
            subtitle = profile.accountId,
        )
        ProfileCell(
            title = stringResource(R.string.profile_nickname),
            subtitle = profile.nickname,
        )
        // The remarks line **always displays**, and the right side is left blank when not set.
        // Do not write "not set": the remark is filled in by the user himself, leaving it blank means "I did not give him a name".
        // Adding placeholder text seems like a system error.
        ProfileCell(
            title = stringResource(R.string.profile_alias),
            subtitle = profile.alias,
        )
        ProfileCell(
            title = stringResource(R.string.profile_mobile),
            subtitle = profile.mobile,
        )
        ProfileCell(
            title = stringResource(R.string.profile_email),
            subtitle = profile.email,
        )
        // ⚠️ here**must not**pass showDivider = false。
        //
        // `showDivider` draws the top line of this row, which is the dividing line between it and the previous row.
        // Passing false is equivalent to deleting the line between "mailbox-birthday".
        // As a result, the entire data area has only 5 lines but 6 pieces of data, which is visually one less line.
        //
        // The **bottom** of the last line does not draw a line (ProfileCell only draws the top line),
        // So just keep the default here.
        ProfileCell(
            title = stringResource(R.string.profile_birthday),
            subtitle = profile.birthday,
        )
    }
}

/**
 * Grouping: Heading 20/600 High 41 + Content Rows.
 *
 * UI specification `.ci-sec-t{height:41; font-size:20; font-weight:600; margin-bottom:8}`
 * / `.ci-sec + .ci-sec{margin-top:24}`。
 */
@Composable
private fun ProfileSection(
    title: String,
    content: @Composable () -> Unit,
) {
    val colors = NIMTheme.colors

    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(ProfileMetrics.SECTION_TITLE_HEIGHT),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = title,
                fontSize = ProfileMetrics.SECTION_TITLE_SIZE,
                fontWeight = FontWeight.SemiBold,
                lineHeight = (20 * 1.2f).sp,
                color = colors.onSurface,
            )
        }
        Spacer(Modifier.height(8.dp))
        content()
    }
}

/**
 * Data row: height 56, title left, subtitle right, with arrow.
 *
 * UI specification `.ci-cell{height:56; gap:12}` / `.c-t{16}` / `.c-s{15, opacity:.6}`
 * / between rowsdivider `left:0 right:0`（full-width）。
 *
 * @param subtitle subtitle on the right; if empty, it will not be displayed
 * @param showDivider Whether to draw the top hairline
 */
@Composable
private fun ProfileCell(
    title: String,
    subtitle: String,
    showDivider: Boolean = true,
    /*Clickable row (with right arrow). null means it is only for display and cannot be clicked.*/
    onClick: (() -> Unit)? = null,
) {
    val colors = NIMTheme.colors

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ProfileMetrics.CELL_HEIGHT)
            // It can only be clicked if onClick is passed. Maintain "pure display" semantics when not passed
            // (`clickable(null)` is illegal in Compose and can only be applied conditionally)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                fontSize = ProfileMetrics.BODY_SIZE,
                lineHeight = (16 * 1.4f).sp,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.weight(1f))
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 15.sp,
                    lineHeight = (15 * 1.4f).sp,
                    // Interface specification opacity:.6, here expressed in semi-transparent equivalent
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = NIMTheme.icons.arrowRight.resolve(),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }

        if (showDivider) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(colors.divider),
            )
        }
    }
}

/**
 * Banner dividing lines (left and right are attached to the edges of the screen, **not limited by the 20dp margin of the content area**).
 *
 * ## The difference between the data line and the hairline
 *
 * The lines between data lines are inside the content area (within the 20dp margin) and belong to "line separation within the same block";
 * This line is used to express the **cross-block hierarchical boundary** - here is the boundary between the "data area" and "dangerous operations".
 *
 * The width difference itself is a hierarchy signal: wider lines mean that the separation is "larger" this time.
 * This is why it is not replaced by pure blank space - blank space can only mean "far", not "cross-level".
 *
 * ⚠️ Use `divider` token instead of `surfaceVariant`:
 * The `divider` under the three sets of skins all ensures a groove feeling that is "slightly deeper than the bottom of the page", and the dark colors will not be reversed.
 */
@Composable
private fun SectionDivider() {
    // Implementation method of banner column: **The parent Column does not have horizontal padding**,
    // Add `Modifier.inset()` to the content that needs to be indented (see ProfileBody).
    // In this way, fillMaxWidth is the real screen width directly here, and no negative padding is needed.
    //
    // ⚠️ Don’t try to use `Modifier.padding(horizontal = -20.dp)` to reverse the padding:
    // Compose does not allow negative padding and will throw
    // `IllegalArgumentException: Padding must be non-negative`。
    //
    // ## 12dp height + `sectionGap` color
    //
    // Changed from 0.5dp hairline to 12dp solid ribbon, reason:
    // - The hairline is very light under the three sets of skins, especially the warm sand (#EFE7DA base + same color line) is almost invisible,
    // It doesn't have the effect of "a level has been crossed here"
    // - 12dp is the size of the grouping interval in the interface specification (`--g-sep`), which is consistent with other page languages
    //
    // ⚠️ The color value must use `sectionGap` instead of `surfaceVariant`:
    // In dark color, `sectionGap`(#05080A) is **darker** (grooved) than the bottom of the page (#0B141A),
    // The `surfaceVariant`(#2A3942) is brighter and will become a raised bright bar, with the semantics reversed.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(SECTION_DIVIDER_HEIGHT)
            .background(NIMTheme.colors.sectionGap),
    )
}
