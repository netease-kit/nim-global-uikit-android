package com.netease.yunxin.kit.im.contact.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.netease.yunxin.kit.chatcore.team.NIMTeamCreationService
import com.netease.yunxin.kit.chatcore.team.NIMTeamMemberCache
import com.netease.yunxin.kit.chatcore.sdk.NIMUserService
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.chatcore.ui.component.NIMSecondaryNavBar
import com.netease.yunxin.kit.im.contact.R
import com.netease.yunxin.kit.im.contact.model.ContactItem
import com.netease.yunxin.kit.im.contact.data.ContactDataSource
import com.netease.yunxin.kit.im.contact.ui.avatar.NIMAvatarChoiceResult
import com.netease.yunxin.kit.im.contact.ui.avatar.NIMAvatarChoiceSheet
import com.netease.yunxin.kit.im.contact.ui.avatar.NIMAvatarChoiceSheetDefaults
import kotlinx.coroutines.launch
import java.io.File

/*Group creation acceptance page: Members have returned from the address book selector and continue to edit information and submit for creation.*/
@Composable
fun GroupCreateScreen(
    isDiscussionGroup: Boolean,
    selectedAccountIds: List<String>,
    selectedMemberNames: List<String> = emptyList(),
    onBack: () -> Unit,
    onCreated: (String, String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val contactDataSource = remember { ContactDataSource() }
    var memberProfiles by remember { mutableStateOf<List<ContactItem>>(emptyList()) }
    var name by remember { mutableStateOf("") }
    var nameEdited by remember { mutableStateOf(false) }
    var avatarPath by remember { mutableStateOf("") }
    var defaultAvatarRes by remember { mutableStateOf<Int?>(null) }
    var hasChosenAvatar by remember { mutableStateOf(false) }
    var avatarSheetVisible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    val defaultDiscussionName = stringResource(R.string.group_create_default_name)
    val defaultAdvancedName = stringResource(R.string.group_create_advanced_default_name)

    LaunchedEffect(selectedAccountIds) {
        if (selectedAccountIds.isEmpty()) {
            memberProfiles = emptyList()
        } else {
            contactDataSource.loadFriends().onSuccess { friends ->
                val selected = selectedAccountIds.toSet()
                memberProfiles = friends.filter { it.accountId in selected }
            }
        }
    }

    val pageTitle = stringResource(R.string.group_create_title)
    val doneText = stringResource(R.string.group_create_done)
    val fallbackName = if (isDiscussionGroup) defaultDiscussionName else defaultAdvancedName
    val creatorName = NIMUserService.currentUser.value?.displayName
        ?: NIMUserService.currentAccountId().orEmpty()
    val defaultGroupName = remember(creatorName, selectedMemberNames, fallbackName) {
        resolveGroupDisplayName(
            name = "",
            creatorName = creatorName,
            selectedMemberNames = selectedMemberNames,
            fallbackName = fallbackName,
        )
    }

    LaunchedEffect(defaultGroupName) {
        if (!nameEdited && name.isBlank()) name = defaultGroupName
    }

    val selectedAvatarUrl = when {
        avatarPath.isNotBlank() -> Uri.fromFile(File(avatarPath)).toString()
        defaultAvatarRes != null -> "android.resource://${context.packageName}/${defaultAvatarRes}"
        else -> ""
    }

    Column(
        modifier = modifier.fillMaxSize().background(NIMTheme.colors.surface),
    ) {
        NIMSecondaryNavBar(
            title = pageTitle,
            onBack = onBack,
            actions = {
                Text(
                    text = doneText,
                    color = if (name.trim().isNotEmpty() && !creating) NIMTheme.colors.primary else NIMTheme.colors.onSurfaceVariant,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = name.trim().isNotEmpty() && !creating) {
                            creating = true
                            error = ""
                            val displayName = resolveGroupDisplayName(
                                name = name,
                                creatorName = creatorName,
                                selectedMemberNames = selectedMemberNames,
                                fallbackName = fallbackName,
                            )
                            scope.launch {
                                val chosenAvatarPath = when {
                                    avatarPath.isNotBlank() -> avatarPath
                                    defaultAvatarRes != null -> NIMAvatarChoiceSheetDefaults.cacheDefaultAvatar(context, defaultAvatarRes!!)
                                    else -> {
                                        // When the user does not enter the avatar selection pop-up window, one is randomly selected from the default avatar list as the group avatar.
                                        NIMAvatarChoiceSheetDefaults.cacheDefaultAvatar(
                                            context,
                                            NIMAvatarChoiceSheetDefaults.DEFAULT_AVATARS.random(),
                                        )
                                    }
                                }
                                val teamCreationService = NIMTeamCreationService()
                                teamCreationService.create(
                                    isDiscussionGroup = isDiscussionGroup,
                                    name = displayName,
                                    avatarPath = chosenAvatarPath,
                                    memberAccountIds = selectedAccountIds,
                                ).onSuccess { result ->
                                    // The team returned by createTeam does not contain the member list; first write the members to the shared cache,
                                    // This prevents the group notification from displaying the accountId when the local member database is not synchronized when entering a group chat.
                                    if (result.teamId.isNotBlank() && selectedAccountIds.isNotEmpty()) {
                                        val prefetched = teamCreationService.prefetchMembers(
                                            teamId = result.teamId,
                                            memberAccountIds = selectedAccountIds,
                                        ).getOrDefault(emptyList())
                                        if (prefetched.isNotEmpty()) {
                                            NIMTeamMemberCache.putMembers(result.teamId, prefetched)
                                        }
                                    }
                                    creating = false
                                    // When a new group is first created, the SDK local group data may not be available yet.
                                    // The creation results are first written into the shared cache, and the chat page/member page/settings page is immediately available.
                                    if (result.teamId.isNotBlank()) {
                                        NIMTeamMemberCache.applyCloudTeamInfo(
                                            teamId = result.teamId,
                                            title = result.name,
                                            avatar = result.avatar,
                                            memberCount = result.memberCount,
                                        )
                                    }
                                    onCreated(
                                        result.teamId,
                                        result.name,
                                        result.avatar,
                                    )
                                }.onFailure {
                                    creating = false
                                    error = it.message.orEmpty()
                                }
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            },
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            SectionTitle(
                title = stringResource(R.string.group_create_group_name),
            )
            val selectedAvatarContentDescription = stringResource(R.string.group_create_avatar_content_description)
            val fieldShape = RoundedCornerShape(20.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable { avatarSheetVisible = true },
                    contentAlignment = Alignment.Center,
                ) {
                    if (hasChosenAvatar && avatarPath.isNotBlank()) {
                        NIMAvatar(
                            url = Uri.fromFile(File(avatarPath)).toString(),
                            name = name.ifBlank { "Group" },
                            colorKey = name.ifBlank { "group" },
                            size = 40.dp,
                            modifier = Modifier.size(40.dp),
                        )
                    } else if (hasChosenAvatar && defaultAvatarRes != null) {
                        androidx.compose.foundation.Image(
                            painter = painterResource(defaultAvatarRes!!),
                            contentDescription = selectedAvatarContentDescription,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape),
                        )
                    } else {
                        Icon(
                            imageVector = NIMTheme.icons.avatarEntry.resolve(),
                            contentDescription = stringResource(R.string.group_create_default_avatar_content_description),
                            tint = androidx.compose.ui.graphics.Color.Unspecified,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
                Spacer(Modifier.size(12.dp))
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(fieldShape)
                        .background(NIMTheme.colors.surfaceVariant)
                        .padding(start = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicTextField(
                        value = name,
                        onValueChange = {
                            if (it.length <= NIMAvatarChoiceSheetDefaults.GROUP_NAME_MAX_LENGTH) {
                                nameEdited = true
                                name = it
                                error = ""
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = NIMTheme.colors.onSurface,
                            fontSize = 15.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { /* ， Done  (translated note)*/ },
                        ),
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (name.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.group_create_group_name_hint),
                                        color = NIMTheme.colors.onSurfaceVariant,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                innerTextField()
                            }
                        },
                    )
                    if (name.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clickable {
                                    nameEdited = true
                                    name = ""
                                    error = ""
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = NIMTheme.icons.clearInput.resolve(),
                                contentDescription = stringResource(R.string.search_clear_hint),
                                tint = androidx.compose.ui.graphics.Color.Unspecified,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
            if (error.isNotBlank()) {
                Text(
                    text = error,
                    color = NIMTheme.colors.error,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            SectionTitle(
                title = "${stringResource(R.string.group_create_members)} ${memberProfiles.size}",
            )
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 0.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                selectedAccountIds.chunked(5).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        row.forEach { accountId ->
                            val member = memberProfiles.firstOrNull { it.accountId == accountId }
                            Column(
                                modifier = Modifier.width(56.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                NIMAvatar(
                                    url = member?.avatarUrl.orEmpty(),
                                    name = member?.displayName ?: accountId,
                                    colorKey = accountId,
                                    size = 48.dp,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    member?.displayName ?: accountId,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 11.sp,
                                    color = NIMTheme.colors.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            if (creating) {
                CircularProgressIndicator(
                    color = NIMTheme.colors.primary,
                    modifier = Modifier
                        .padding(top = 20.dp)
                        .size(24.dp),
                )
            }
        }
    }

    if (avatarSheetVisible) {
        NIMAvatarChoiceSheet(
            selectedAvatarUrl = selectedAvatarUrl,
            selectedDisplayName = name,
            initialDefaultRes = defaultAvatarRes ?: NIMAvatarChoiceSheetDefaults.DEFAULT_AVATARS.first(),
            onCancel = { avatarSheetVisible = false },
            onDone = { result: NIMAvatarChoiceResult ->
                hasChosenAvatar = true
                avatarPath = result.avatarPath
                    .ifBlank { result.defaultAvatarRes?.let { NIMAvatarChoiceSheetDefaults.cacheDefaultAvatar(context, it) }.orEmpty() }
                defaultAvatarRes = result.defaultAvatarRes
                error = ""
                avatarSheetVisible = false
            },
        )
    }
}

/**
 * The group name priority remains the same as that of the old project:
 * - Use the input value when the user enters a non-empty name;
 * - If not entered, the current account nickname + the selected member’s nickname will be used to concatenate it, with a maximum of 15 characters;
 * - Use the discussion group/advanced group's secret name when the selected member nickname is unavailable.
 */
private fun resolveGroupDisplayName(
    name: String,
    creatorName: String,
    selectedMemberNames: List<String>,
    fallbackName: String,
): String {
    val trimmed = name.trim()
    if (trimmed.isNotEmpty()) {
        return trimmed.take(NIMAvatarChoiceSheetDefaults.GROUP_NAME_MAX_LENGTH)
    }
    val names = selectedMemberNames.map { it.trim() }.filter { it.isNotEmpty() }
    val creator = creatorName.trim()
    val parts = buildList {
        if (creator.isNotEmpty()) add(creator)
        addAll(names)
    }
    if (parts.isNotEmpty()) {
        return parts.joinToString("、").take(NIMAvatarChoiceSheetDefaults.GROUP_NAME_MAX_LENGTH)
    }
    return fallbackName.take(NIMAvatarChoiceSheetDefaults.GROUP_NAME_MAX_LENGTH)
}

@Composable
private fun SectionTitle(title: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = NIMTheme.colors.onSurface,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(NIMTheme.colors.surfaceVariant),
        )
    }
}
