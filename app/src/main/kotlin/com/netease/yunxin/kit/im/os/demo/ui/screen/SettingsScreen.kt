/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.ui.screen

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Divider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.sdk.CurrentUser
import com.netease.yunxin.kit.chatcore.sdk.LoginState
import com.netease.yunxin.kit.chatcore.sdk.NIMLoginService
import com.netease.yunxin.kit.chatcore.sdk.NIMUserService
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.ui.component.NIMConfirmDialog
import com.netease.yunxin.kit.common.ui.activities.BrowseActivity
import com.netease.nimlib.sdk.NIMClient
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.chatcore.ui.avatar.AvatarBlock
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.os.demo.R
import com.netease.yunxin.kit.im.os.demo.ui.component.NIMIcon24
import com.netease.yunxin.kit.im.os.demo.ui.component.RootNavBar
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier

/**
 * Setting Tab (Design Screen 03).
 *
 * **P2 phase implementation scope** (user 2026-12-03 instruction):
 * - **Real Features**: Appearance (Skin + Dark), Language
 * - **Only UI**: No response when clicking on other items (Account/Privacy/Notifications/Chat Settings/Help/About)
 * - **Real Function**: Log Out clears the current account and returns to the welcome page
 *
 * Structure (design draft `.set-*`):
 * - Data card (56 avatar + name + VIP logo + subtitle + right arrow)
 * - Three groups of setting items, row height **60** (shorter than list row 64, no avatar)
 * - 8px gray band (`sectionGap`) between groups, 1px dividing line within the group
 *
 * ## The profile card shows the real logged-in user
 *
 * Previously, "Daniel Chen / DC / @daniel.c" was hard-coded here and could not be used to determine whether the login was successful.
 * Now connect to [NIMUserService]:
 *
 * | state | display |
 * |---|---|
 * | Logged in + has a nickname | Nickname + `@accountId · View your profile` |
 * | Logged in + No nickname | **Account id as name** + "No nickname set" |
 * | Not logged in | "Not logged in" + "Logging in..." |
 *
 * In this way, you can see at a glance "whether the login was successful or not, and which account you logged in to."
 */
@Composable
fun SettingsScreen(
    onOpenAppearance: () -> Unit = {},
    onOpenLanguage: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    currentLanguageName: String = "",
    currentAppearanceSummary: String = "",
    onLogout: () -> Unit = {},
) {
    val colors = NIMTheme.colors
    val spacing = NIMTheme.spacing
    val context = LocalContext.current
    val showLogoutConfirm = remember { mutableStateOf(false) }
    val sdkVersion = remember { runCatching { NIMClient.getSDKVersion() }.getOrDefault("") }

    val currentUser by NIMUserService.currentUser.collectAsState()
    val loginState by NIMLoginService.state.collectAsState()

    // Refresh the data once when entering the settings page (there is a local cache, the overhead is very small)
    LaunchedEffect(loginState) {
        if (loginState is LoginState.LoggedIn) {
            NIMUserService.refreshCurrentUser()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        RootNavBar(title = stringResource(R.string.tab_settings))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // ----Data card (real login information)----
            ProfileCard(user = currentUser, loginState = loginState, onClick = onOpenProfile)

            // ----Group 1: Appearance + Language (Real Function)----
            SettingsGroup {
                // ✅ Real functionality: Appearance
                SettingItem(
                    title = stringResource(R.string.setting_appearance),
                    subtitle = currentAppearanceSummary,
                    icon = NIMTheme.icons.palette.resolve(),
                    onClick = onOpenAppearance
                )
                // ✅ Real features: Language
                SettingItem(
                    title = stringResource(R.string.setting_language),
                    subtitle = currentLanguageName,
                    icon = NIMTheme.icons.globe.resolve(),
                    onClick = onOpenLanguage,
                    isLast = true
                )
            }

            SectionGap()

            // ----Group 2: About (real function)----
            SettingsGroup {
                SettingItem(
                    title = stringResource(R.string.setting_about),
                    subtitle = stringResource(R.string.setting_about_sub, sdkVersion),
                    icon = NIMTheme.icons.info.resolve(),
                    onClick = {
                        BrowseActivity.launch(
                            context,
                            context.getString(R.string.setting_about),
                            ABOUT_URL,
                        )
                    },
                    isLast = true,
                )
            }

            SectionGap()

            SettingsGroup {
                SettingItem(
                    title = stringResource(R.string.setting_logout),
                    subtitle = stringResource(R.string.setting_logout_sub),
                    icon = NIMTheme.icons.info.resolve(),
                    onClick = { showLogoutConfirm.value = true },
                    isLast = true,
                )
            }

            Spacer(Modifier.height(spacing.xl))

            if (showLogoutConfirm.value) {
                NIMConfirmDialog(
                    title = stringResource(R.string.setting_logout_confirm_title),
                    message = stringResource(R.string.setting_logout_confirm_message),
                    confirmText = stringResource(R.string.setting_logout_confirm),
                    onConfirm = {
                        showLogoutConfirm.value = false
                        onLogout()
                    },
                    onDismiss = { showLogoutConfirm.value = false },
                    destructive = true,
                )
            }
        }
    }
}

/**
 * Data card: 56 avatar + name + VIP logo + subtitle + right arrow.
 *
 * ## All content comes from real login status
 *
 * | Scene | Avatar | Main title | Subtitle | VIP |
 * |---|---|---|---|---|
 * | Logged in + has a nickname | Initial letter | Nickname | `@account · View your profile` | Show |
 * | Logged in + No nickname | Initial letter | Account id | `No nickname set` | Hide |
 * | Login failed | ? | `Login failed` | Error code | Hide |
 * | Not logged in/Logging in | … | `Not logged in` | `Logging in...` / `Not logged in` | Hide |
 *
 * In this way, the settings page can be used directly to determine the login result - no logs are needed.
 */
@Composable
private fun ProfileCard(
    user: CurrentUser?,
    loginState: LoginState,
    onClick: () -> Unit,
) {
    val colors = NIMTheme.colors
    val spacing = NIMTheme.spacing
    val info = profileDisplayInfo(user, loginState)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.md, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        ProfileAvatar(info = info)
        ProfileTexts(info = info, modifier = Modifier.weight(1f))

        // Right arrow (mirror under RTL)
        NIMIcon24(
            imageVector = NIMTheme.icons.arrowRight.resolve(),
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            mirroredInRtl = true,
        )
    }
}

/**
 * All copy + status to be displayed on the data card are calculated at once.
 *
 * Extract ordinary (non-Composable) structures and let [ProfileCard] only be responsible for typesetting——
 * Previously, "calculating copywriting" and "drawing UI" were mixed together, with 5 levels of nesting and 118 lines. To change the copywriting, you had to go through a bunch of boxes.
 */
private data class ProfileDisplayInfo(
    val title: String,
    val subtitle: String,
    val initials: String,
    val showVip: Boolean,
    val isLoggedIn: Boolean,
    /*Avatar address, empty string means none - the same as address book and conversation list.*/
    val avatarUrl: String = "",
    /*Color seed selection: Use account ID to ensure that the same person has the same color on all pages*/
    val colorKey: String = "",
)

@Composable
private fun profileDisplayInfo(user: CurrentUser?, loginState: LoginState): ProfileDisplayInfo {
    // The login status only recognizes the unified status of chatcore; user information is the derived data after login.
    // It cannot be reversed to prove that the current account is still logged in.
    val isLoggedIn = loginState is LoginState.LoggedIn

    if (isLoggedIn && user != null) {
        return ProfileDisplayInfo(
            title = user.displayName,
            subtitle = if (user.nickname.isBlank()) {
                // The nickname is not set: explain it directly to avoid users thinking it is a bug.
                stringResource(R.string.setting_profile_no_nickname, user.accountId)
            } else {
                stringResource(R.string.setting_profile_subtitle, user.accountId)
            },
            initials = user.initials,
            showVip = user.nickname.isNotBlank(),
            isLoggedIn = true,
            avatarUrl = user.avatar.orEmpty(),
            colorKey = user.accountId,
        )
    }

    // Not logged in/Logging in/Login failed
    //
    // ⚠️ Login failure **no error code displayed**.
    // What was written before was `"${loginState.code} · ${loginState.message}"`,
    // What the user sees is something meaningless like "3004031 · unknown".
    // The error code is only written in the log, and the interface gives understandable prompts + actionable suggestions.
    val (title, subtitle) = when (loginState) {
        is LoginState.Failed -> stringResource(R.string.setting_login_failed) to
            stringResource(R.string.setting_login_failed_hint)

        LoginState.Logging ->
            stringResource(R.string.setting_not_logged_in) to
                stringResource(R.string.setting_logging_in)

        LoginState.LoggingOut ->
            stringResource(R.string.setting_not_logged_in) to
                stringResource(R.string.setting_logging_in)

        else ->
            stringResource(R.string.setting_not_logged_in) to
                stringResource(R.string.setting_profile_login_hint)
    }

    return ProfileDisplayInfo(
        title = title,
        subtitle = subtitle,
        initials = "?",
        showVip = false,
        isLoggedIn = false,
    )
}

/**
 * Profile card avatar.
 *
 * Share [NIMAvatar] with other pages: the same account is used in conversation list, address book, and profile page**
 * They must be the same color and the same placeholder text**, otherwise users will think they are two different people.
 *
 * When you are not logged in, there is no account to choose the color. Use a neutral background color + question mark.
 * Avoid "random color patches that look like real users."
 */
@Composable
private fun ProfileAvatar(info: ProfileDisplayInfo) {
    val colors = NIMTheme.colors
    val spacing = NIMTheme.spacing

    if (info.isLoggedIn) {
        NIMAvatar(
            url = info.avatarUrl,
            name = info.title,
            colorKey = info.colorKey,
            size = spacing.profileAvatarSize,
        )
    } else {
        AvatarBlock(
            text = "?",
            background = colors.surfaceVariant,
            size = spacing.profileAvatarSize,
        )
    }
}

/*Text area on the right side of the data card: name + VIP logo + subtitle*/
@Composable
private fun ProfileTexts(info: ProfileDisplayInfo, modifier: Modifier = Modifier) {
    val colors = NIMTheme.colors

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = info.title,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (info.showVip) {
                VipBadge()
            }
        }
        Text(
            text = info.subtitle,
            style = NIMTheme.typography.settingSubtitle,
            color = colors.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/*VIP logo: red background + reverse text (design draft --on-red)*/
@Composable
private fun VipBadge() {
    val colors = NIMTheme.colors
    Box(
        modifier = Modifier
            .background(colors.unreadBadge, NIMTheme.shapes.pill)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Text(
            text = "VIP",
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onUnreadBadge,
        )
    }
}

/**
 * Setting items.
 *
 * Specifications (design draft `.set-row`):
 * - Row height 60
 * - padding 0 12
 * - Icon 24 + Spacing 14 + Title 16 + Subtitle 13 + Right Arrow
 */
@Composable
private fun SettingItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    isLast: Boolean = false
) {
    val colors = NIMTheme.colors
    val spacing = NIMTheme.spacing

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(spacing.settingRowHeight)
                .clickable(onClick = onClick)
                .padding(horizontal = spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            NIMIcon24(
                imageVector = icon,
                contentDescription = null,
                tint = colors.onSurface
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = NIMTheme.typography.label,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = NIMTheme.typography.settingSubtitle,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            NIMIcon24(
                imageVector = NIMTheme.icons.arrowRight.resolve(),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                mirroredInRtl = true
            )
        }
        // Dividing line within the group: Starting from the right side of the icon (offset from the start side), automatic mirroring in Arabic
        if (!isLast) {
            Divider(
                modifier = Modifier.padding(start = 50.dp, end = 12.dp),
                thickness = 1.dp,
                color = colors.divider
            )
        }
    }
}

/**
 * Gray band between groups.
 *
 * ⚠️ Use `sectionGap` instead of `surfaceVariant` - both have the same value in bright colors,
 * But **in dark colors, `sectionGap` is darker (grooved) than the bottom of the page, and `surfaceVariant` is lighter (raised) than the bottom**,
 * Used incorrectly, the grouping semantics can be reversed. This is a trap specifically pointed out by the designer.
 */
@Composable
private fun SectionGap() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(NIMTheme.spacing.sectionGap)
            .background(NIMTheme.colors.sectionGap)
    )
}

/**
 * Setting group container: white background with rounded corners and several [SettingItem] inside.
 *
 * The settings page has multiple groups (Account/General/About), the same container + spacing between groups,
 * Don’t style each group differently – that will make the page look fragmented.
 */
private const val ABOUT_URL = "https://commsease.com/"

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(NIMTheme.colors.surface),
        content = content,
    )
}
