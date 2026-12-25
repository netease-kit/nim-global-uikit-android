package com.netease.yunxin.kit.chatcore.team

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.common.V2NIMAntispamConfig
import com.netease.nimlib.sdk.v2.team.V2NIMTeamService
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamAgreeMode
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamInviteMode
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamJoinMode
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamUpdateExtensionMode
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamUpdateInfoMode
import com.netease.nimlib.sdk.v2.team.params.V2NIMCreateTeamParams
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeam
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeamMember
import com.netease.nimlib.sdk.v2.team.result.V2NIMCreateTeamResult
import com.netease.nimlib.sdk.v2.storage.V2NIMStorageService
import com.netease.nimlib.sdk.v2.storage.V2NIMUploadFileParams
import com.netease.yunxin.kit.chatcore.log.NIMLog
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Summary of results after creating a discussion group/advanced group.
 *
 * Not only returns [V2NIMCreateTeamResult], but also the group name, avatar and number of members required to enter the home screen of the chat page
 * Bring it out as a hint to prevent the titlebar from returning to the teamId when the group data has not been synchronized locally.
 */
data class NIMTeamCreationInfo(
    val teamId: String,
    val name: String,
    val avatar: String,
    val memberCount: Int,
    val team: V2NIMTeam? = null,
)

/** Create business orchestration of discussion groups/advanced groups, and the parameters are aligned with the old project TeamUIService.createTeam. */
class NIMTeamCreationService {
    private val teamService get() = NIMClient.getService(V2NIMTeamService::class.java)
    private val storageService get() = NIMClient.getService(V2NIMStorageService::class.java)

    suspend fun create(
        isDiscussionGroup: Boolean,
        name: String,
        avatarPath: String,
        memberAccountIds: List<String>,
        presetAvatarUrl: String = "",
    ): Result<NIMTeamCreationInfo> {
        val avatar = when {
            avatarPath.isNotBlank() -> uploadAvatar(avatarPath).getOrElse { return Result.failure(it) }
            else -> presetAvatarUrl
        }
        val params = V2NIMCreateTeamParams().apply {
            teamType = V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL
            this.name = name
            this.avatar = avatar
            inviteMode = if (isDiscussionGroup) {
                V2NIMTeamInviteMode.V2NIM_TEAM_INVITE_MODE_ALL
            } else {
                V2NIMTeamInviteMode.V2NIM_TEAM_INVITE_MODE_MANAGER
            }
            updateInfoMode = if (isDiscussionGroup) {
                V2NIMTeamUpdateInfoMode.V2NIM_TEAM_UPDATE_INFO_MODE_ALL
            } else {
                V2NIMTeamUpdateInfoMode.V2NIM_TEAM_UPDATE_INFO_MODE_MANAGER
            }
            agreeMode = V2NIMTeamAgreeMode.V2NIM_TEAM_AGREE_MODE_NO_AUTH
            joinMode = V2NIMTeamJoinMode.V2NIM_TEAM_JOIN_MODE_FREE
            updateExtensionMode = V2NIMTeamUpdateExtensionMode.V2NIM_TEAM_UPDATE_EXTENSION_MODE_ALL
            serverExtension = if (isDiscussionGroup) "{\"im_ui_kit_group\":true}" else "{}"
        }
        return suspendCancellableCoroutine { continuation ->
            teamService.createTeam(params, memberAccountIds, null, null, { result ->
                val team = result?.team
                val info = NIMTeamCreationInfo(
                    teamId = team?.teamId.orEmpty(),
                    name = team?.name?.takeIf { it.isNotBlank() } ?: name,
                    avatar = team?.avatar?.takeIf { it.isNotBlank() } ?: avatar,
                    memberCount = team?.memberCount ?: memberAccountIds.size + 1,
                    team = team,
                )
                if (continuation.isActive) continuation.resume(Result.success(info))
            }, { error ->
                if (continuation.isActive) continuation.resume(Result.failure(RuntimeException("${error.code}:${error.desc}")))
            })
        }
    }

    /** Group avatar upload; creating a group and modifying a group avatar share the same NOS upload implementation. */
    suspend fun uploadAvatar(path: String): Result<String> = suspendCancellableCoroutine { continuation ->
        val task = storageService.createUploadFileTask(V2NIMUploadFileParams(path))
        storageService.uploadFile(task, { url ->
            if (continuation.isActive) continuation.resume(Result.success(url))
        }, { error ->
            NIMLog.w("NIMTeamCreationService", "avatar upload failed: ${error.code} ${error.desc}")
            if (continuation.isActive) continuation.resume(Result.failure(RuntimeException(error.desc)))
        }, null)
    }

    /**
     * After successful creation, it will actively pull a page of group members.
     *
     * The `V2NIMCreateTeamResult.team` returned by `createTeam` only contains group information and does not include the member list;
     * If the local member library has not been synchronized when entering the chat page, the member cache will be empty and the notification message will be returned to the accountId.
     * Here, members on the first page are queried by group type, and an attempt is made to write back the shared cache to ensure that member nicknames are available when entering the group chat immediately after creation.
     */
    suspend fun prefetchMembers(
        teamId: String,
        memberAccountIds: List<String>,
        teamType: V2NIMTeamType = V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL,
    ): Result<List<V2NIMTeamMember>> {
        if (teamId.isBlank() || memberAccountIds.isEmpty()) return Result.success(emptyList())
        return suspendCancellableCoroutine { continuation ->
            teamService.getTeamMemberListByIds(
                teamId,
                teamType,
                memberAccountIds,
                { result ->
                    val members = result.orEmpty()
                    if (continuation.isActive) continuation.resume(Result.success(members))
                },
                { error ->
                    if (continuation.isActive) {
                        continuation.resume(Result.failure(RuntimeException("${error?.code}:${error?.desc}")))
                    }
                },
            )
        }
    }

    /**
     * After successful creation, explicitly invite the selected members.
     *
     * The old project `NormalCreateTeamFactory` will call `PATH_TEAM_INVITE_ACTION` after it is successfully created.
     * Avoid missing members due to confusion in the order of server-side creation notifications and invitation notifications.The same compensating action remains here.
     */
    suspend fun inviteMembers(
        teamId: String,
        memberAccountIds: List<String>,
        teamType: com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType =
            com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL,
    ): Result<List<String>> {
        if (teamId.isBlank() || memberAccountIds.isEmpty()) return Result.success(emptyList())
        return suspendCancellableCoroutine { continuation ->
            teamService.inviteMember(
                teamId,
                teamType,
                memberAccountIds,
                null,
                { result ->
                    if (continuation.isActive) continuation.resume(Result.success(result.orEmpty()))
                },
                { error ->
                    if (continuation.isActive) {
                        continuation.resume(Result.failure(RuntimeException("${error.code}:${error.desc}")))
                    }
                },
            )
        }
    }
}
