/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.ui.screen

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.netease.yunxin.kit.chatcore.sdk.CurrentUser
import com.netease.yunxin.kit.chatcore.sdk.NIMUserService
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.os.demo.R
import com.netease.yunxin.kit.im.os.demo.ui.component.NIMIcon24
import com.netease.yunxin.kit.im.os.demo.ui.component.SecondaryNavBar
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier

/**
 * Personal information page.
 *
 * ## Why do you need this page?
 *
 * The data card at the top of the settings page did not respond when I clicked it (`onClick = {}`).
 * Users see their avatar and nickname but cannot view/confirm their complete information.
 *
 * ## content
 *
 * | item | source | null value handling |
 * |---|---|---|
 * | Avatar | [CurrentUser.avatar] | Nickname initials color block without picture |
 * | Nickname | [CurrentUser.nickname] | Not set. Display "Not set" |
 * | Account | [CurrentUser.accountId] | Required |
 * | Personalized signature | [CurrentUser.signature] | If not set, display "Not set" |
 * | Mobile | [CurrentUser.mobile] | Unbound displays "Unbound" |
 * | Email | [CurrentUser.email] | Unbound displays "Unbound" |
 *
 * ⚠️ Make a **middle four-digit mask** for your mobile phone number: This is a personal information page. Others may be viewing the same screen.
 * Showing the full number is not necessary.
 *
 * Signature, mobile phone number, and email address support entering independent editing pages for modification (aligned with the old project EditUserInfoActivity).
 *
 * @param onBack back
 * @param onEditField Open the signature/mobile phone number/email edit page
 */
@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    onEditField: (String) -> Unit = {},
) {
    val colors = NIMTheme.colors
    val spacing = NIMTheme.spacing
    val user by NIMUserService.currentUser.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        // Secondary page header bar: with a return button, the title is centered, and the font size is 16sp for the secondary page (not 32sp for the root page)
        SecondaryNavBar(
            title = stringResource(R.string.profile_title),
            onBack = onBack,
            centerTitle = true,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            ProfileHeader(user = user)

            // ---- Information list ----
            ProfileInfoGroup {
                ProfileInfoRow(
                    label = stringResource(R.string.profile_nickname),
                    value = user?.nickname?.takeIf { it.isNotBlank() },
                    emptyHint = stringResource(R.string.profile_not_set),
                )
                ProfileInfoRow(
                    label = stringResource(R.string.profile_account),
                    value = user?.accountId,
                    emptyHint = stringResource(R.string.profile_not_set),
                )
                ProfileInfoRow(
                    label = stringResource(R.string.profile_signature),
                    value = user?.signature?.takeIf { it.isNotBlank() },
                    emptyHint = stringResource(R.string.profile_not_set),
                    onClick = { onEditField("signature") },
                )
                ProfileInfoRow(
                    label = stringResource(R.string.profile_mobile),
                    value = user?.mobile?.takeIf { it.isNotBlank() }?.let(::maskMobile),
                    emptyHint = stringResource(R.string.profile_not_bound),
                    onClick = { onEditField("mobile") },
                )
                ProfileInfoRow(
                    label = stringResource(R.string.profile_email),
                    value = user?.email?.takeIf { it.isNotBlank() },
                    emptyHint = stringResource(R.string.profile_not_bound),
                    showDivider = false,
                    onClick = { onEditField("email") },
                )
            }

        }
    }
}

/**
 * Top avatar + nickname.
 *
 * The avatar temporarily uses the first letter color block: the avatar URL loading of the personal information page needs to share the same set of Glide logic with the list.
 * But that set of logic (`NIMAvatar`) is inside the ui-conversation module and cannot be obtained by the demo.
 * When ui-chat/address book also needs an avatar, it will be brought to the public layer, and then this page will be used as well.
 */
@Composable
private fun ProfileHeader(user: CurrentUser?) {
    val colors = NIMTheme.colors
    val spacing = NIMTheme.spacing

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(vertical = spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .background(colors.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = user?.initials ?: "?",
                fontSize = 28.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
        }
        Text(
            text = user?.displayName ?: stringResource(R.string.setting_not_logged_in),
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = spacing.md, start = spacing.md, end = spacing.md),
        )
        val signature = user?.signature?.takeIf { it.isNotBlank() }
        if (signature != null) {
            Text(
                text = signature,
                style = NIMTheme.typography.caption,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(
                    top = spacing.xs,
                    start = spacing.lg,
                    end = spacing.lg,
                ),
            )
        }
    }
}

/**
 * One line of information: label on the left, value on the right.
 *
 * @param value null means not set, use [emptyHint] to hide the gray background
 */
@Composable
private fun ProfileInfoRow(
    label: String,
    value: String?,
    emptyHint: String,
    showDivider: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val colors = NIMTheme.colors
    val spacing = NIMTheme.spacing

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = spacing.md, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = NIMTheme.typography.body,
                color = colors.onSurface,
                maxLines = 1,
            )
            Row(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(start = spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = value ?: emptyHint,
                    style = NIMTheme.typography.body,
                    color = if (value == null) colors.onSurfaceVariant else colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (onClick != null) {
                    Icon(
                        imageVector = NIMTheme.icons.arrowRight.resolve(),
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = spacing.md, end = spacing.md)
                    .size(width = 1.dp, height = 0.5.dp)
                    .background(colors.divider),
            )
        }
    }
}

/**
 * Information grouping container: white background with rounded corners, several [ProfileInfoRow] inside.
 *
 * Use the same container for multiple sets of information (basic information/contact information) on the personal information page.
 * Group by spacing, not by different card styles.
 */
@Composable
private fun ProfileInfoGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(NIMTheme.colors.surface),
        content = content,
    )
}

/**
 * Mobile phone number desensitization: `138****5678`.
 *
 * ## Why code in the middle instead of the tail?
 *
 * When users look at their own information, they need to confirm "whether this is my number" by looking at the first and last words;
 * Only the tail (`****5678`) is left to make it indistinguishable when multiple numbers are similar.
 *
 * If there are less than 7 digits, no desensitization will be done (it is not a normal mobile phone number, desensitization will cover all the information).
 */
private fun maskMobile(mobile: String): String {
    if (mobile.length < 7) return mobile
    return mobile.replaceRange(3, mobile.length - 4, "****")
}
