/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teammember

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.im.chat.R

/**
 * A row for the group members list.
 *
 * ## Layout (design draft `214:5639`)
 *
 * ```
 * [Avatar 40] gap12 [Name 16sp] ... [Character Tag]
 *                   [Subtitle 12sp] ← Only when search hits
 * ```
 *
 * Line height: no subtitle `64` (design draft value); with subtitle `72` (design draft does not have this example,
 * The request comes from user 2026-12-09 "Search hit display subtitle", see [TeamMemberMetrics]).
 *
 * ## role tag
 *
 * According to the old project normal skin `tvIdentify`:
 * Bottom `#F7F7F7`, stroke `1dp #D6D8DB`, rounded corners `12`, padding `12×4`, font `12sp #656A72`.
 * **The styles of group owners and administrators are exactly the same, only the copywriting is different**.
 */
@Composable
fun TeamMemberRowItem(
    row: TeamMemberRow,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    /** Enter the selection state when it is not null: a check dot is displayed on the right (used to add administrator-selected members).*/
    selection: Boolean? = null,
    /** Whether to display the role label; the administrator page is only displayed to Owner, and the member page follows the default rule of displaying by role.*/
    showRoleTag: Boolean = row.showRoleTag,
) {
    val colors = NIMTheme.colors
    val hasSub = row.hit != null
    val rowHeight = if (hasSub) {
        TeamMemberMetrics.MEMBER_ROW_HEIGHT_WITH_SUB
    } else {
        TeamMemberMetrics.MEMBER_ROW_HEIGHT
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = rowHeight)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick.takeIf { row.canRemove },
            )
            .padding(horizontal = TeamMemberMetrics.MEMBER_ROW_INSET),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NIMAvatar(
            url = row.avatarUrl,
            name = row.displayName,
            colorKey = row.accountId,
            size = TeamMemberMetrics.MEMBER_AVATAR,
        )

        Spacer(Modifier.width(TeamMemberMetrics.MEMBER_ROW_GAP))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = highlightedName(row),
                fontSize = TeamMemberMetrics.MEMBER_NAME_SIZE,
                lineHeight = TeamMemberMetrics.MEMBER_NAME_LINE_HEIGHT,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (row.hit != null) {
                Spacer(Modifier.height(TeamMemberMetrics.MEMBER_NAME_SUB_GAP))
                Text(
                    text = subTitle(row),
                    fontSize = TeamMemberMetrics.MEMBER_SUB_SIZE,
                    lineHeight = TeamMemberMetrics.MEMBER_SUB_LINE_HEIGHT,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (selection != null) {
            Spacer(Modifier.width(TeamMemberMetrics.ROLE_TAG_GAP))
            SelectionDot(selected = selection)
        } else if (showRoleTag) {
            Spacer(Modifier.width(TeamMemberMetrics.ROLE_TAG_GAP))
            RoleTag(isOwner = row.isOwner)
        }
    }
}

/** Selected dots: unselected = hollow stroke; selected = solid main color + check mark.*/
@Composable
private fun SelectionDot(selected: Boolean) {
    val colors = NIMTheme.colors
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(shape)
            .background(if (selected) colors.primary else colors.surface)
            .border(1.dp, if (selected) colors.primary else colors.onSurfaceVariant, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                imageVector = NIMTheme.icons.check.resolve(),
                contentDescription = null,
                tint = colors.onPrimary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

/**
 * Role tag.
 *
 * ⚠️ The colors are **hard-coded** instead of taking `NIMTheme.colors`: these two sets of values ​​are from the old project normal skin
 * Fixed value (`res-normal/drawable/bg_item_team_owner.xml` and textColor of item layout),
 * Does not belong to the theme Token. Only by writing it to death can the visual consistency with the old project be ensured; when changing the skin, separate resources need to be provided.
 */
@Composable
private fun RoleTag(isOwner: Boolean) {
    val text = if (isOwner) {
        stringResource(R.string.team_member_role_owner)
    } else {
        stringResource(R.string.team_member_role_manager)
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(TeamMemberMetrics.ROLE_TAG_RADIUS))
            .background(TagBackground)
            .border(
                width = TeamMemberMetrics.ROLE_TAG_BORDER,
                color = TagBorder,
                shape = RoundedCornerShape(TeamMemberMetrics.ROLE_TAG_RADIUS),
            )
            .padding(
                horizontal = TeamMemberMetrics.ROLE_TAG_H_INSET,
                vertical = TeamMemberMetrics.ROLE_TAG_V_INSET,
            ),
    ) {
        Text(
            text = text,
            fontSize = TeamMemberMetrics.ROLE_TAG_TEXT_SIZE,
            // The Owner label text follows the main color of the theme; the Administrator label still maintains the neutral gray of the old project.
            color = if (isOwner) NIMTheme.colors.primary else TagText,
            maxLines = 1,
        )
    }
}

/** Name: When the search hits the "name field", the hit segment is highlighted.*/
@Composable
private fun highlightedName(row: TeamMemberRow): AnnotatedString {
    val hit = row.hit
    val highlight = NIMTheme.colors.primary
    return buildAnnotatedString {
        append(row.displayName)
        if (hit != null && hit.type.isNameField && hit.matchedText == row.displayName) {
            addStyle(
                SpanStyle(color = highlight),
                hit.start,
                (hit.end).coerceAtMost(row.displayName.length),
            )
        }
    }
}

/** Subtitle: Indicates which field was hit (old project `tvUserNameSub` behavior).*/
@Composable
private fun subTitle(row: TeamMemberRow): AnnotatedString {
    val hit = row.hit ?: return AnnotatedString("")
    val label = when (hit.type) {
        SearchHitType.ALIAS -> stringResource(R.string.team_member_sub_alias, hit.matchedText)
        SearchHitType.TEAM_NICK -> stringResource(R.string.team_member_sub_team_nick, hit.matchedText)
        SearchHitType.USER_NAME -> stringResource(R.string.team_member_sub_user_name, hit.matchedText)
        SearchHitType.ACCOUNT -> stringResource(R.string.team_member_sub_account, hit.matchedText)
    }
    val highlight = NIMTheme.colors.primary
    return buildAnnotatedString {
        append(label)
        // The position of the hit segment in the spliced ​​string = prefix length + hit.start
        val prefixLen = label.length - hit.matchedText.length
        val start = prefixLen + hit.start
        val end = prefixLen + hit.end
        if (start >= 0 && end <= label.length && start < end) {
            addStyle(SpanStyle(color = highlight, fontWeight = FontWeight.SemiBold), start, end)
        }
    }
}

/** Whether the hit field belongs to the field "will be displayed in the name".*/
private val SearchHitType.isNameField: Boolean
    get() = this == SearchHitType.ALIAS ||
        this == SearchHitType.TEAM_NICK ||
        this == SearchHitType.USER_NAME

// ── Character label color matching (old project normal skin setting)──
/** `<solid android:color="#f7f7f7"/>` of `bg_item_team_owner.xml`*/
private val TagBackground = Color(0xFFF7F7F7)

/** `<stroke android:width="1dp" android:color="#d6d8db"/>` of `bg_item_team_owner.xml`*/
private val TagBorder = Color(0xFFD6D8DB)

/** `android:textColor="#656a72"` of `team_member_list_item.xml`*/
private val TagText = Color(0xFF656A72)
