package com.netease.yunxin.kit.im.contact.verify

import com.netease.nimlib.sdk.v2.friend.V2NIMFriendAddApplication
import com.netease.nimlib.sdk.v2.friend.enums.V2NIMFriendAddApplicationStatus
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamJoinActionStatus
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamJoinActionType
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeamJoinActionInfo

sealed interface VerificationItem {
    val id: String
    val timestamp: Long
    val unreadCount: Int
    val statusTextRes: Int?
    val canOperate: Boolean
}

data class FriendVerificationItem(
    val application: V2NIMFriendAddApplication,
    val applications: List<V2NIMFriendAddApplication>,
    val displayName: String,
    val avatarUrl: String,
    override val unreadCount: Int,
    val status: V2NIMFriendAddApplicationStatus,
) : VerificationItem {
    override val id: String get() = application.serverId.orEmpty()
    override val timestamp: Long get() = application.timestamp
    override val statusTextRes: Int? = null
    override val canOperate: Boolean get() = status == V2NIMFriendAddApplicationStatus.V2NIM_FRIEND_ADD_APPLICATION_STATUS_INIT
}

data class TeamVerificationItem(
    val action: V2NIMTeamJoinActionInfo,
    val actions: List<V2NIMTeamJoinActionInfo>,
    val teamName: String,
    val teamAvatarUrl: String,
    val operatorName: String,
    val operatorAvatarUrl: String,
    override val unreadCount: Int,
    val status: V2NIMTeamJoinActionStatus,
    val actionType: V2NIMTeamJoinActionType,
) : VerificationItem {
    override val id: String get() = action.serverId.orEmpty()
    override val timestamp: Long get() = action.timestamp
    override val statusTextRes: Int? = null
    override val canOperate: Boolean get() = status == V2NIMTeamJoinActionStatus.V2NIM_TEAM_JOIN_ACTION_STATUS_INIT
}

data class VerificationUiState(
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val items: List<VerificationItem> = emptyList(),
    val error: String? = null,
    val submittingIds: Set<String> = emptySet(),
)

internal data class FriendVerificationGroupKey(
    val applicantAccountId: String,
    val recipientAccountId: String,
    val status: V2NIMFriendAddApplicationStatus,
)

internal data class TeamVerificationGroupKey(
    val teamId: String,
    val operatorAccountId: String,
    val actionType: V2NIMTeamJoinActionType,
    val status: V2NIMTeamJoinActionStatus,
    val targetAccountId: String,
)

internal object VerificationGrouping {
    fun friendKey(application: V2NIMFriendAddApplication): FriendVerificationGroupKey =
        FriendVerificationGroupKey(
            applicantAccountId = application.applicantAccountId.orEmpty(),
            recipientAccountId = application.recipientAccountId.orEmpty(),
            status = application.status ?: V2NIMFriendAddApplicationStatus.V2NIM_FRIEND_ADD_APPLICATION_STATUS_INIT,
        )

    fun teamKey(action: V2NIMTeamJoinActionInfo): TeamVerificationGroupKey =
        TeamVerificationGroupKey(
            teamId = action.teamId.orEmpty(),
            operatorAccountId = action.operatorAccountId.orEmpty(),
            actionType = action.actionType ?: V2NIMTeamJoinActionType.V2NIM_TEAM_JOIN_ACTION_TYPE_APPLICATION,
            status = action.actionStatus ?: V2NIMTeamJoinActionStatus.V2NIM_TEAM_JOIN_ACTION_STATUS_INIT,
            targetAccountId = action.targetAccountId.orEmpty(),
        )

    fun shouldExpireFriend(application: V2NIMFriendAddApplication, now: Long): Boolean =
        application.status == V2NIMFriendAddApplicationStatus.V2NIM_FRIEND_ADD_APPLICATION_STATUS_INIT &&
            now - application.timestamp > FRIEND_EXPIRE_MILLIS

    fun representativeFriend(applications: List<V2NIMFriendAddApplication>): V2NIMFriendAddApplication =
        applications.maxWithOrNull(compareBy<V2NIMFriendAddApplication> { it.timestamp }.thenBy { it.serverId.orEmpty() })
            ?: error("friend group is empty")

    fun representativeTeam(actions: List<V2NIMTeamJoinActionInfo>): V2NIMTeamJoinActionInfo =
        actions.maxWithOrNull(compareBy<V2NIMTeamJoinActionInfo> { it.timestamp }.thenBy { it.serverId.orEmpty() })
            ?: error("team group is empty")

    private const val FRIEND_EXPIRE_MILLIS = 7L * 24L * 60L * 60L * 1000L
}
