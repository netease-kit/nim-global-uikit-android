/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teamsetting

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.chatcore.team.NIMTeamMemberCache
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.chatcore.ui.component.NIMSecondaryNavBar
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.contact.ui.avatar.NIMAvatarChoiceSheet
import com.netease.yunxin.kit.im.contact.ui.avatar.NIMAvatarChoiceSheetDefaults
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign

/**
 * Group settings home page.
 *
 * ## Design draft
 * `group-settings.html` main page `214:5364` (402×1354), 7 blocks:
 * Group information → Members → Setting → My Setting → Permission → Disband Group.
 *
 * ## Functional logic
 * Old project `BaseTeamSettingActivity`, permission logic (role visibility) by user
 * 2026-12-09 Decision-making "design draft visual + old project permission logic" implemented.
 *
 * @param teamId group ID
 * @param onBack return
 * @param onOpenMembers View member list
 * @param onOpenManagers View the list of group managers (only senior group owners can see the entrance)
 * @param onOpenHistory View chat history (secondary page is not implemented, leave callback first)
 * @param onOpenMark View Mark message (secondary page is not implemented)
 *
 * Note: The three items of group name/group introduction/my group nickname** are completed using the pop-up window at the bottom of this page**.
 * Does not jump to the second page, so there is no corresponding external callback.
 */
@Composable
fun TeamSettingScreen(
    teamId: String,
    onBack: () -> Unit,
    onLeaveTeam: () -> Unit = onBack,
    onOpenMembers: (String) -> Unit = {},
    onOpenManagers: (String) -> Unit = {},
    onOpenHistory: (String) -> Unit = {},
    onOpenMark: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: TeamSettingViewModel = viewModel(
        key = "team_setting_$teamId",
        factory = teamSettingViewModelFactory(teamId),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(teamId) {
        NIMTeamMemberCache.teamLifecycle
            .filter { it?.teamId == teamId }
            .filterNotNull()
            .collect { onBack() }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is TeamSettingEffect.Message -> {
                    val base = context.getString(effect.resId)
                    val text = if (effect.withCode) "$base(${effect.code})" else base
                    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                }
                TeamSettingEffect.Dismiss -> onBack()
                TeamSettingEffect.LeaveTeam -> onLeaveTeam()
            }
        }
    }

    // The top bar is always transparent: the fixed layer below only draws the top slice of the original image with the height of the status bar + title bar.
    // This layer does not move when the list is scrolled (requested by user 2026-12-17).
    val scrollState = rememberScrollState()

    // ⚠️ The system bar avoids "must be unified in the navigation layer" (RULES.md), so this page does not add statusBarsPadding.
    // The origin of the coordinates obtained by the page is already below the status bar, and the hero background is "drawn out of bounds" upward with a negative offset.
    // The height of the status bar, covering it to the top of the screen. padding does not clip sub-content, negative offsets are valid.
    val density = LocalDensity.current
    val statusBarHeight = WindowInsets.statusBars.getTop(density)
    val statusBarInset = with(density) { statusBarHeight.toDp() }

    // The visibility status of the "More" pop-up layer in the header bar and the bottom input pop-up window of "Change Group Name/Change Profile".
    // Put it here instead of ViewModel: pure UI visibility, nothing to do with business.
    var menuVisible by remember { mutableStateOf(false) }
    var editingField by remember { mutableStateOf<TeamInfoField?>(null) }
    var avatarPickerVisible by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NIMTheme.colors.sectionCardPageBackground),
    ) {
        // Fixed "status bar + title bar" background slice.
        // The above-the-fold image (260dp) is now placed with scrolling content (see TeamSettingScrollingHero),
        // What rolls away is the large image, and the top slice of this layer remains unchanged.
        TeamSettingTopBarBackground(statusBarInset)
        Column(modifier = Modifier.fillMaxSize()) {
            NIMSecondaryNavBar(
                title = stringResource(R.string.team_setting_title),
                onBack = onBack,
                transparent = true,
                // User 2026-12-11 Article 3: Back button left margin = left margin of the item below.
                // Pass the same constant rather than having them each take the theme's default value - which just happens to be equal.
                paddingH = TeamSettingMetrics.CONTENT_INSET,
                // The "More" button on the right: 36×36, the icon follows the three dots in the header bar of the chat page.
                actions = {
                    TeamSettingMoreButton(onClick = { menuVisible = true })
                },
            )
            when (state) {
                TeamSettingState.Loading -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = NIMTheme.colors.primary)
                }

                is TeamSettingState.Error -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.team_setting_load_failed),
                        color = NIMTheme.colors.onSurfaceVariant,
                        modifier = Modifier.clickable { viewModel.load() },
                    )
                }

                is TeamSettingState.Content -> {
                    val content = state as TeamSettingState.Content
                    // The group information permissions follow the old project hasUpdateTeamInfoPermission: everyone can edit/group owner or administrator/discussion group.
                    val canUpdateAvatar = canUpdateTeamInfo(
                        role = content.selfRole,
                        isDiscussionGroup = content.team.isDiscussionGroup,
                        updateInfoAll = content.team.updateInfoAll,
                    )
                    TeamSettingBody(
                        state = content,
                        scrollState = scrollState,
                        statusBarInset = statusBarInset,
                        onOpenMembers = { onOpenMembers(teamId) },
                        // Only the avatar can be clicked; clicks on the name and Group ID have been removed (long press to copy and retain).
                        onOpenAvatar = if (canUpdateAvatar) {
                            { avatarPickerVisible = true }
                        } else {
                            null
                        },
                        // "My Group Nickname" no longer jumps to the second page: directly use the same editing pop-up window.
                        // Shared with `TeamInfoField` + `TeamInfoEditSheet` for changing group name/group profile.
                        onOpenNickname = { editingField = TeamInfoField.MY_NICK },
                        onOpenHistory = { onOpenHistory(teamId) },
                        onOpenMark = { onOpenMark(teamId) },
                        onOpenAdministrator = { onOpenManagers(teamId) },
                        onToggleChatBanned = viewModel::toggleChatBanned,
                        onSetInviteAll = viewModel::setInviteAll,
                        onSetJoinNeedsApproval = viewModel::setJoinNeedsApproval,
                        onSetUpdateInfoAll = viewModel::setUpdateInfoAll,
                        onSetInviteeConsent = viewModel::setInviteeConsent,
                        onDismiss = viewModel::dismissTeam,
                        onLeave = viewModel::leaveTeam,
                    )
                }
            }
        }

        // "More" drop-down layer: stacked on the entire page, click outside to close.
        // Top anchor point = header bar height (56) + 6dp gap between spring layer and header bar, falling below the button.
        if (menuVisible) {
            TeamSettingMoreMenu(
                anchorTopPadding = TeamSettingMetrics.NAV_BAR_HEIGHT +
                    TeamSettingMetrics.MORE_MENU_TOP_GAP,
                onDismiss = { menuVisible = false },
                onEditName = {
                    menuVisible = false
                    editingField = TeamInfoField.NAME
                },
                onEditIntro = {
                    menuVisible = false
                    editingField = TeamInfoField.INTRO
                },
            )
        }

        // Change group name/Change group introduction: Enter the pop-up window at the bottom.
        // editingField is a delegate attribute and cannot be smart cast. The local variable must be obtained first and then empty.
        val content = state as? TeamSettingState.Content
        val field = editingField
        if (field != null && content != null) {
            TeamInfoEditSheet(
                title = stringResource(field.titleRes),
                initialText = when (field) {
                    TeamInfoField.NAME -> content.team.name
                    TeamInfoField.INTRO -> content.team.intro
                    TeamInfoField.MY_NICK -> content.myNickname
                },
                placeholder = stringResource(field.placeholderRes),
                allowEmpty = field.allowEmpty,
                maxLength = field.maxLength,
                onDismiss = { editingField = null },
                onConfirm = { text ->
                    editingField = null
                    viewModel.updateTeamField(field, text)
                },
            )
        }

        if (avatarPickerVisible && content != null) {
            NIMAvatarChoiceSheet(
                selectedAvatarUrl = content.team.avatarUrl,
                selectedDisplayName = content.team.name,
                onCancel = { avatarPickerVisible = false },
                onDone = { result ->
                    avatarPickerVisible = false
                    if (result.hasSelection) {
                        val path = result.avatarPath.ifBlank {
                            result.defaultAvatarRes?.let {
                                NIMAvatarChoiceSheetDefaults.cacheDefaultAvatar(context, it)
                            }.orEmpty()
                        }
                        if (path.isNotBlank()) viewModel.updateTeamAvatar(path)
                    }
                },
            )
        }
    }
}

/**
 * Fixed background of the top bar: only draw the "status bar + title bar (56dp)", which comes from the same coordinates of the original image.
 *
 * ## Why not cut the picture in advance?
 *
 * The height of the status bar changes randomly/horizontally and vertically/folding screen, and cutting a fixed-height PNG will not fully cover it.
 * Here, the same picture is drawn directly according to the size of the original hero (`HERO_HEIGHT + statusBarInset`).
 * Use `clipToBounds` again to expose only the top `NAV_BAR_HEIGHT + statusBarInset`.
 * ⚠️ Cannot be changed to "Height = Title Bar + ContentScale.Crop": it will rescale according to the new height.
 * What you see is no longer the one at the top of the original image.
 *
 * The page has unified status bar avoidance in the navigation layer, so the origin is below the status bar;
 * Use `offset(y = -statusBarInset)` to overlay to the top of the screen.
 */
@Composable
private fun TeamSettingTopBarBackground(statusBarInset: Dp) {
    val modifier = Modifier
        .fillMaxWidth()
        .height(TeamSettingMetrics.NAV_BAR_HEIGHT + statusBarInset)
        .offset(y = -statusBarInset)
        .clipToBounds()
    // User 2026-12-17: In dark mode, the head background and titlebar background are changed to pure page background color.
    if (NIMTheme.isDark) {
        Box(modifier = modifier.background(NIMTheme.colors.sectionCardPageBackground))
        return
    }
    Box(
        modifier = modifier,
    ) {
        Image(
            painter = painterResource(R.drawable.team_setting_hero_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            // ⚠️ requiredHeight must be used here: the height of the outer Box is only
            // NAV_BAR_HEIGHT + statusBarInset, normal height() will be clamped by the parent constraint
            // At this height, only the middle section of the image is exposed after being rescaled by ContentScale.Crop
            // (Status bar background deformed). requiredHeight ignores the parent constraint and measures it according to the original hero height.
            // Then use the outer layer clipToBounds to cut out only the top slice, which is the top slice of the original image.
            modifier = Modifier
                .fillMaxWidth()
                .requiredHeight(TeamSettingMetrics.HERO_HEIGHT + statusBarInset),
        )
    }
}

/**
 * Large picture on the first screen (will scroll away with the list). The geometry is exactly the same as the fixed hero before the transformation:
 * Cover all the way from the top of the screen (including status bar) to 260dp, full width, ContentScale.Crop.
 * The local origin of the scrolling content is below the title bar, so it is offset upward by `status bar + title bar`.
 */
@Composable
private fun TeamSettingScrollingHero(statusBarInset: Dp) {
    val modifier = Modifier
        .fillMaxWidth()
        .height(TeamSettingMetrics.HERO_HEIGHT + statusBarInset)
        .offset(y = -(TeamSettingMetrics.NAV_BAR_HEIGHT + statusBarInset))
    // Dark mode does not require a header image: the header background and titlebar background are unified into a black background on the page.
    if (NIMTheme.isDark) {
        Box(modifier = modifier.background(NIMTheme.colors.sectionCardPageBackground))
        return
    }
    Box(
        modifier = modifier,
    ) {
        Image(
            painter = painterResource(R.drawable.team_setting_hero_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(TeamSettingMetrics.HERO_VEIL_HEIGHT)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            NIMTheme.colors.sectionCardPageBackground,
                        ),
                    ),
                ),
        )
    }
}

/** Scrollable body.*/
@Composable
private fun TeamSettingBody(
    state: TeamSettingState.Content,
    scrollState: ScrollState,
    statusBarInset: Dp,
    onOpenMembers: () -> Unit,
    onOpenAvatar: (() -> Unit)?,
    onOpenNickname: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenMark: () -> Unit,
    onOpenAdministrator: () -> Unit,
    onToggleChatBanned: () -> Unit,
    onSetInviteAll: (Boolean) -> Unit,
    onSetJoinNeedsApproval: (Boolean) -> Unit,
    onSetUpdateInfoAll: (Boolean) -> Unit,
    onSetInviteeConsent: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onLeave: () -> Unit,
) {
    val sections = teamSettingSections(state.team.isDiscussionGroup, state.selfRole)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NIMTheme.colors.sectionCardPageBackground)
            .clipToBounds()
            .verticalScroll(scrollState),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // The first screen large image is in the scrolling content (scrolls away with the list); the fixed slice of the top bar is shown in TeamSettingTopBarBackground.
            if (sections.showHero) {
                TeamSettingScrollingHero(statusBarInset)
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(16.dp))
                if (sections.showHero) {
                    GroupHero(state.team, onOpenAvatar)
                    Spacer(Modifier.height(TeamSettingMetrics.HERO_TO_MEMBERS_GAP))
                }
                if (sections.showMembers) {
                    TeamSettingCard {
                        MembersSection(state.team, state.members, onOpenMembers)
                    }
                    Spacer(Modifier.height(TeamSettingMetrics.CARD_GAP))
                }

                TeamSettingCard {
                    SettingSection(
                        onOpenHistory = onOpenHistory,
                        onOpenMark = onOpenMark,
                    )
                }

                if (sections.showMySetting) {
                    Spacer(Modifier.height(TeamSettingMetrics.CARD_GAP))
                    TeamSettingCard {
                        MySettingSection(
                            state = state,
                            onOpenNickname = onOpenNickname,
                            onToggleChatBanned = onToggleChatBanned,
                        )
                    }
                }

                if (sections.showPermission) {
                    Spacer(Modifier.height(TeamSettingMetrics.CARD_GAP))
                    TeamSettingCard {
                        PermissionSection(
                            state = state,
                            onOpenAdministrator = onOpenAdministrator,
                            onSetInviteAll = onSetInviteAll,
                            onSetJoinNeedsApproval = onSetJoinNeedsApproval,
                            onSetUpdateInfoAll = onSetUpdateInfoAll,
                            onSetInviteeConsent = onSetInviteeConsent,
                        )
                    }
                }

                Spacer(Modifier.height(TeamSettingMetrics.CARD_GAP))
                DangerSection(
                    disbandAllowed = sections.canDisband,
                    onDismiss = onDismiss,
                    onLeave = onLeave,
                )
                Spacer(Modifier.height(TeamSettingMetrics.BOTTOM_BUTTON_BOTTOM_GAP))
            }
        }
    }
}

/** Group information: Avatar 80 left + group name on the right (vertically centered), Group ID and group introduction below.*/
@Composable
private fun GroupHero(team: TeamSummary, onAvatarClick: (() -> Unit)?) {
    val inset = Modifier.padding(horizontal = TeamSettingMetrics.CONTENT_INSET)
    Column(
        modifier = inset.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NIMAvatar(
                url = team.avatarUrl,
                name = team.name,
                colorKey = team.teamId,
                size = TeamSettingMetrics.GROUP_AVATAR,
                modifier = if (onAvatarClick != null) {
                    Modifier.clip(CircleShape).clickable(onClick = onAvatarClick)
                } else {
                    Modifier
                },
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = team.name,
                    fontSize = TeamSettingMetrics.GROUP_NAME_SIZE,
                    fontWeight = FontWeight.SemiBold,
                    color = NIMTheme.colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (team.teamId.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    // Long press Group ID Copy: Write to system clipboard and Toast `Copied!` (user 2026-12-23).
                    // Click does not respond (user 2026-12-23: click event with ID removed).
                    val context = LocalContext.current
                    Text(
                        text = stringResource(R.string.team_setting_group_id, team.teamId),
                        fontSize = TeamSettingMetrics.SUBTITLE_SIZE,
                        color = NIMTheme.colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.combinedClickable(
                            // guard:allow does not respond to clicks (only long-press copying is retained), not a missed callback
                            onClick = {},
                            onLongClick = {
                                copyToClipboard(context, team.teamId)
                                Toast.makeText(
                                    context,
                                    R.string.chat_action_copied,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                        ),
                    )
                }
            }
        }
        if (team.intro.isNotBlank()) {
            // The lower edge of the design draft `.avatar{top:154;h:80}` is 234 → `.para{top:262}`, and the spacing is 28dp.
            // Writing 12dp earlier resulted in the overall introduction being higher than 16dp (actual measurement on real machine is 202.6, target is about 218).
            Spacer(Modifier.height(TeamSettingMetrics.HERO_INTRO_GAP))
            GroupIntro(text = team.intro)
        }
    }
}

/** The placeholder mark for "more / less" at the end of the group introduction line in AnnotatedString.*/
private const val INTRO_TOKEN = "intro_more"

/**
 * Group profile: At most [TeamSettingMetrics.INTRO_MAX_LINES] lines when collapsed, at line 3 when exceeded
 * **The end of the line** displays "... more", click to expand the full text; after expansion, "less" is displayed, click to collapse.
 *
 * ## Implementation (simple, reliable)
 *
 * 1. First use `onTextLayout` to measure the text with no limit on the number of lines and get the real `lineCount`;
 * 2. Overflow is considered when the actual number of lines > 3. In this case, change the displayed text to "text + ` more`" and use
 *    `maxLines=3` + `Ellipsis` truncation - Compose will put the ellipsis at the end of line 3,
 *    more is appended to the end with `inlineContent`, so it will also appear on line 3;
 * 3. Click more to expand (no limit on the number of lines, followed by less at the end).
 *
 * ⚠️ I have tried using `TextMeasurer` to cut the length of the text in two parts (I want to accurately control the content of the 3rd line),
 * As a result, when the width of the first frame of `BoxWithConstraints` is 0, the text is cut into nothing, leaving only "more".
 * After switching to "Let Compose truncate itself", the behavior is stable and no longer relies on manual measurement.
 */
@Composable
private fun GroupIntro(text: String) {
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    // Whether the actual number of rows exceeds the upper limit. Use the result of "unlimited number of rows once" to determine and only test once.
    var overflowing by remember(text) { mutableStateOf(false) }
    var measured by remember(text) { mutableStateOf(false) }

    val moreLabel = stringResource(R.string.team_setting_intro_more)
    val lessLabel = stringResource(R.string.team_setting_intro_less)
    val descStyle = TextStyle(
        fontSize = TeamSettingMetrics.DESC_SIZE,
        lineHeight = TeamSettingMetrics.DESC_LINE_HEIGHT,
    )

    val annotated = remember(text, expanded, overflowing, moreLabel, lessLabel) {
        buildAnnotatedString {
            append(text)
            if (overflowing) {
                append("  ")
                appendInlineContent(INTRO_TOKEN, if (expanded) lessLabel else moreLabel)
            }
        }
    }

    Text(
        text = annotated,
        style = descStyle,
        color = NIMTheme.colors.onSurfaceVariant,
        // The folding time limit is 3 lines, and Compose will add ellipses beyond that; there is no limit after expansion.
        maxLines = if (expanded) Int.MAX_VALUE else TeamSettingMetrics.INTRO_MAX_LINES,
        overflow = TextOverflow.Ellipsis,
        // Only perform a "real number of rows" measurement: there is no limit to the number of rows, and the number of rows will be displayed immediately after the measurement is completed.
        // measured guarantees that it will not be measured repeatedly (otherwise onTextLayout will jitter due to changes in maxLines).
        onTextLayout = { result ->
            if (!measured && !expanded) {
                // This layout uses maxLines=3; if lineCount==3 and the end is omitted,
                // The description should be more than 3 lines long. Use hasVisualOverflow to judge the most accurately.
                if (result.lineCount >= TeamSettingMetrics.INTRO_MAX_LINES &&
                    result.hasVisualOverflow
                ) {
                    overflowing = true
                }
                measured = true
            }
        },
        inlineContent = mapOf(
            INTRO_TOKEN to InlineTextContent(
                Placeholder(
                    width = TeamSettingMetrics.INTRO_MORE_WIDTH,
                    height = TeamSettingMetrics.DESC_LINE_HEIGHT,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                ),
            ) {
                Text(
                    text = if (expanded) lessLabel else moreLabel,
                    fontSize = TeamSettingMetrics.DESC_SIZE,
                    lineHeight = TeamSettingMetrics.DESC_LINE_HEIGHT,
                    color = NIMTheme.colors.primary,
                    modifier = Modifier.clickable { expanded = !expanded },
                )
            },
        ),
    )
}

/**
 * Members block: title + count + horizontal arrangement of members (avatar at the top, nickname at the bottom).
 *
 * ## Layout caliber (finally confirmed by user on 2026-12-09)
 * - **Fixed one line**: no scrolling, no line wrapping. Put "Add + [MEMBER_ROW_SLOTS] members" in one line,
 *   Excessive pixels are directly truncated (no special processing is required for widescreen).
 * - **Fixed size and spacing**: Each slot uses fixed column width and fixed column spacing, arranged from left to right,
 *   Do not divide the remaining width equally based on the current number of members.
 * - **Number of impressions**: Only take the first `MEMBER_ROW_SLOTS` (ViewModel side `MEMBER_PREVIEW_LIMIT`
 *   has been limited to the same number), including the group owner and current account, and no additional members will be hidden.
 *
 * "Add" is always ranked first, which is convenient for attracting people to join the group.
 */
@Composable
private fun MembersSection(
    team: TeamSummary,
    members: List<MemberSummary>,
    onOpenMembers: () -> Unit,
) {
    val inset = Modifier.padding(horizontal = TeamSettingMetrics.CARD_CONTENT_INSET)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(TeamSettingMetrics.SECTION_TITLE_HEIGHT)
                .clickable(onClick = onOpenMembers)
                .padding(horizontal = TeamSettingMetrics.CARD_CONTENT_INSET),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.team_setting_members),
                fontSize = TeamSettingMetrics.SECTION_TITLE_SIZE,
                fontWeight = FontWeight.Bold,
                color = NIMTheme.colors.onSurface,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = pluralStringResource(R.plurals.team_setting_member_count, team.memberCount, team.memberCount),
                fontSize = TeamSettingMetrics.SUBTITLE_SIZE,
                color = NIMTheme.colors.onSurfaceVariant,
            )
            Spacer(Modifier.width(TeamSettingMetrics.ROW_TRAILING_GAP))
            Chevron()
        }
        TeamSettingDivider()
        Spacer(Modifier.height(12.dp))
        // Fixed size display (confirmed by user 2026-12-23):
        // Do not use Row + Arrangement to automatically allocate (it will be compressed/spaced smaller when there is not enough space).
        // Here, slots are placed one by one according to a fixed step size (column width 48dp + spacing MEMBER_GAP), and the position is completely determined by
        // Determined by "slot number × step size", it has nothing to do with the width of the container: the slot size and spacing are not random
        // The remaining width of the parent container changes, the avatar is fixed at 36dp without compression; it exceeds the slot on the right edge of the card
        // (No. 6) Cut from card `clip` so only part of it is exposed.
        Layout(
            modifier = inset.fillMaxWidth(),
            content = {
                AddMemberAvatar(onClick = onOpenMembers)
                members.take(TeamSettingMetrics.MEMBER_ROW_SLOTS).forEach { member ->
                    MemberAvatar(member = member)
                }
            },
        ) { measurables, constraints ->
            val colW = TeamSettingMetrics.MEMBER_COL_WIDTH.roundToPx()
            val gap = TeamSettingMetrics.MEMBER_GAP.roundToPx()
            // Each slot is measured as a fixed column width: the remaining width of the container is ignored and is never compressed.
            val fixed = Constraints.fixedWidth(colW)
            val placeables = measurables.map { it.measure(fixed) }
            val height = placeables.maxOfOrNull { it.height } ?: 0
            layout(constraints.maxWidth, height) {
                var x = 0
                placeables.forEach { placeable ->
                    placeable.placeRelative(x = x, y = 0)
                    x += colW + gap
                }
            }
        }
    }
}

/** Single member: avatar + name, the whole is centered according to the fixed column width.*/
@Composable
private fun MemberAvatar(member: MemberSummary, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        // The outer custom Layout has been measured with a fixed column width of 48dp; it is only responsible for vertical arrangement here.
        modifier = modifier,
    ) {
        NIMAvatar(
            // Real avatar URL (retrieved from user profile by ViewModel).
            // Previously, an empty string was written here → NIMAvatar will always take the initial letter color block branch.
            // It looks like "the avatar is not displayed".
            url = member.avatarUrl,
            name = member.displayName,
            colorKey = member.accountId,
            size = TeamSettingMetrics.MEMBER_AVATAR,
        )
        Spacer(Modifier.height(TeamSettingMetrics.MEMBER_AVATAR_NAME_GAP))
        Text(
            text = member.displayName,
            fontSize = TeamSettingMetrics.MEMBER_NAME_SIZE,
            color = NIMTheme.colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AddMemberAvatar(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(TeamSettingMetrics.MEMBER_AVATAR)
                .clip(CircleShape)
                .background(NIMTheme.colors.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = NIMTheme.icons.plus.resolve(),
                contentDescription = null,
                tint = NIMTheme.colors.onSurface,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.height(TeamSettingMetrics.MEMBER_AVATAR_NAME_GAP))
        Text(
            text = stringResource(R.string.team_setting_add),
            fontSize = TeamSettingMetrics.MEMBER_NAME_SIZE,
            color = NIMTheme.colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Chevron() {
    Icon(
        imageVector = NIMTheme.icons.arrowRight.resolve(),
        contentDescription = null,
        tint = NIMTheme.colors.onSurfaceVariant,
        modifier = Modifier.size(TeamSettingMetrics.CHEVRON),
    )
}

/** Write to the system clipboard (same caliber as `ChatScreen.copyToClipboard`).*/
private fun copyToClipboard(context: Context, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        ?: return
    manager.setPrimaryClip(ClipData.newPlainText("message", text))
}
