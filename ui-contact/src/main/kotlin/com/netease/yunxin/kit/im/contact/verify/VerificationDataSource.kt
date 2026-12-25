package com.netease.yunxin.kit.im.contact.verify

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.friend.V2NIMFriendAddApplication
import com.netease.nimlib.sdk.v2.friend.V2NIMFriend
import com.netease.nimlib.sdk.v2.friend.V2NIMFriendListener
import com.netease.nimlib.sdk.v2.friend.V2NIMFriendService
import com.netease.nimlib.sdk.v2.friend.option.V2NIMFriendAddApplicationQueryOption
import com.netease.nimlib.sdk.v2.friend.result.V2NIMFriendAddApplicationResult
import com.netease.nimlib.sdk.v2.team.V2NIMTeamListener
import com.netease.nimlib.sdk.v2.team.V2NIMTeamService
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamJoinActionType
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeam
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeamJoinActionInfo
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeamMember
import com.netease.nimlib.sdk.v2.team.option.V2NIMTeamJoinActionInfoQueryOption
import com.netease.nimlib.sdk.v2.team.result.V2NIMTeamJoinActionInfoResult
import com.netease.nimlib.sdk.v2.user.V2NIMUser
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

class VerificationDataSource {
    private val friendService: V2NIMFriendService
        get() = NIMClient.getService(V2NIMFriendService::class.java)
    private val teamService: V2NIMTeamService
        get() = NIMClient.getService(V2NIMTeamService::class.java)
    private var registered = false
    private val friendListener = object : V2NIMFriendListener {
        override fun onFriendAddApplication(applicationInfo: com.netease.nimlib.sdk.v2.friend.V2NIMFriendAddApplication?) {
            applicationInfo?.let { _events.tryEmit(Unit) }
        }
        override fun onFriendAddRejected(rejectionInfo: com.netease.nimlib.sdk.v2.friend.V2NIMFriendAddApplication?) {
            rejectionInfo?.let { _events.tryEmit(Unit) }
        }
        override fun onFriendAdded(friendInfo: V2NIMFriend?) = Unit
        override fun onFriendDeleted(accountId: String?, deletionType: com.netease.nimlib.sdk.v2.friend.enums.V2NIMFriendDeletionType?) = Unit
        override fun onFriendInfoChanged(friendInfo: V2NIMFriend?) = Unit
    }
    private val teamListener = object : V2NIMTeamListener {
        override fun onReceiveTeamJoinActionInfo(joinActionInfo: V2NIMTeamJoinActionInfo?) {
            joinActionInfo?.let { _events.tryEmit(Unit) }
        }
        override fun onSyncStarted() = Unit
        override fun onSyncFinished() = Unit
        override fun onSyncFailed(error: V2NIMError?) = Unit
        override fun onTeamCreated(team: V2NIMTeam?) = Unit
        override fun onTeamDismissed(team: V2NIMTeam?) = Unit
        override fun onTeamJoined(team: V2NIMTeam?) = Unit
        override fun onTeamLeft(team: V2NIMTeam?, isKicked: Boolean) = Unit
        override fun onTeamInfoUpdated(team: V2NIMTeam?) = Unit
        override fun onTeamMemberJoined(teamMembers: MutableList<V2NIMTeamMember>?) = Unit
        override fun onTeamMemberKicked(operatorAccountId: String?, teamMembers: MutableList<V2NIMTeamMember>?) = Unit
        override fun onTeamMemberLeft(teamMembers: MutableList<V2NIMTeamMember>?) = Unit
        override fun onTeamMemberInfoUpdated(teamMembers: MutableList<V2NIMTeamMember>?) = Unit
    }
    private val _events = MutableSharedFlow<Unit>(extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val events: SharedFlow<Unit> = _events.asSharedFlow()

    fun observe() {
        if (registered) return
        registered = true
        friendService.addFriendListener(friendListener)
        teamService.addTeamListener(teamListener)
    }

    fun release() {
        if (!registered) return
        registered = false
        friendService.removeFriendListener(friendListener)
        teamService.removeTeamListener(teamListener)
    }

    suspend fun loadFriends(offset: Long, limit: Int): Result<FriendPage> = withTimeoutOrNull(TIMEOUT) {
        suspendCancellableCoroutine { cont ->
            friendService.getAddApplicationList(
                V2NIMFriendAddApplicationQueryOption(offset, limit, emptyList(), null),
                V2NIMSuccessCallback<V2NIMFriendAddApplicationResult> { result ->
                    if (cont.isActive) cont.resume(Result.success(FriendPage(result?.infos.orEmpty(), result?.offset ?: offset, result?.isFinished ?: true)))
                },
                V2NIMFailureCallback { error ->
                    if (cont.isActive) cont.resume(Result.failure(VerificationException(error?.code ?: -1, error?.desc)))
                },
            )
        }
    } ?: Result.failure(VerificationException(-1, "timeout"))

    suspend fun loadTeams(offset: Long, limit: Int): Result<TeamPage> = withTimeoutOrNull(TIMEOUT) {
        suspendCancellableCoroutine { cont ->
            val option = V2NIMTeamJoinActionInfoQueryOption().apply {
                this.offset = offset
                this.limit = limit
            }
            teamService.getTeamJoinActionInfoList(
                option,
                V2NIMSuccessCallback<V2NIMTeamJoinActionInfoResult> { result ->
                    if (cont.isActive) cont.resume(Result.success(TeamPage(result?.infos.orEmpty(), result?.offset ?: offset, result?.isFinished ?: true)))
                },
                V2NIMFailureCallback { error ->
                    if (cont.isActive) cont.resume(Result.failure(VerificationException(error?.code ?: -1, error?.desc)))
                },
            )
        }
    } ?: Result.failure(VerificationException(-1, "timeout"))

    suspend fun resolveUser(accountId: String): V2NIMUser? = withTimeoutOrNull(TIMEOUT) {
        suspendCancellableCoroutine { cont ->
            NIMClient.getService(com.netease.nimlib.sdk.v2.user.V2NIMUserService::class.java).getUserList(
                listOf(accountId),
                V2NIMSuccessCallback { users -> if (cont.isActive) cont.resume(users?.firstOrNull()) },
                V2NIMFailureCallback { if (cont.isActive) cont.resume(null) },
            )
        }
    }

    suspend fun resolveTeam(teamId: String, type: V2NIMTeamType): V2NIMTeam? = withTimeoutOrNull(TIMEOUT) {
        suspendCancellableCoroutine { cont ->
            teamService.getTeamInfo(
                teamId,
                type,
                V2NIMSuccessCallback { team -> if (cont.isActive) cont.resume(team) },
                V2NIMFailureCallback { if (cont.isActive) cont.resume(null) },
            )
        }
    }

    suspend fun acceptFriend(application: V2NIMFriendAddApplication): Result<Unit> = friendOperation { success, failure -> friendService.acceptAddApplication(application, success, failure) }
    suspend fun rejectFriend(application: V2NIMFriendAddApplication): Result<Unit> = friendOperation { success, failure -> friendService.rejectAddApplication(application, null, success, failure) }
    suspend fun acceptTeam(action: V2NIMTeamJoinActionInfo): Result<Unit> = withTimeoutOrNull(TIMEOUT) {
        suspendCancellableCoroutine { cont ->
            val success = V2NIMSuccessCallback<Void> { if (cont.isActive) cont.resume(Result.success(Unit)) }
            val failure = V2NIMFailureCallback { error -> if (cont.isActive) cont.resume(Result.failure(VerificationException(error?.code ?: -1, error?.desc))) }
            if (action.actionType == V2NIMTeamJoinActionType.V2NIM_TEAM_JOIN_ACTION_TYPE_INVITATION) {
                teamService.acceptInvitation(
                    action,
                    V2NIMSuccessCallback { if (cont.isActive) cont.resume(Result.success(Unit)) },
                    failure,
                )
            } else {
                teamService.acceptJoinApplication(action, success, failure)
            }
        }
    } ?: Result.failure(VerificationException(-1, "timeout"))
    suspend fun rejectTeam(action: V2NIMTeamJoinActionInfo): Result<Unit> = withTimeoutOrNull(TIMEOUT) {
        suspendCancellableCoroutine { cont ->
            val failure = V2NIMFailureCallback { error -> if (cont.isActive) cont.resume(Result.failure(VerificationException(error?.code ?: -1, error?.desc))) }
            val success = V2NIMSuccessCallback<Void> { if (cont.isActive) cont.resume(Result.success(Unit)) }
            if (action.actionType == V2NIMTeamJoinActionType.V2NIM_TEAM_JOIN_ACTION_TYPE_INVITATION) {
                teamService.rejectInvitation(action, null, success, failure)
            } else {
                teamService.rejectJoinApplication(action, null, success, failure)
            }
        }
    } ?: Result.failure(VerificationException(-1, "timeout"))
    suspend fun clearFriends(): Result<Unit> = friendOperation { success, failure -> friendService.clearAllAddApplication(success, failure) }
    suspend fun clearTeams(): Result<Unit> = withTimeoutOrNull(TIMEOUT) { suspendCancellableCoroutine { cont -> teamService.clearAllTeamJoinActionInfo(V2NIMSuccessCallback { if (cont.isActive) cont.resume(Result.success(Unit)) }, V2NIMFailureCallback { error -> if (cont.isActive) cont.resume(Result.failure(VerificationException(error?.code ?: -1, error?.desc))) }) } } ?: Result.failure(VerificationException(-1, "timeout"))
    suspend fun markFriendsRead(): Result<Unit> = friendOperation { success, failure -> friendService.setAddApplicationRead(success, failure) }

    suspend fun markTeamsRead(applicationInfo: V2NIMTeamJoinActionInfo? = null): Result<Unit> = withTimeoutOrNull(TIMEOUT) {
        suspendCancellableCoroutine { cont ->
            teamService.setTeamJoinActionInfoRead(
                applicationInfo,
                V2NIMSuccessCallback { if (cont.isActive) cont.resume(Result.success(Unit)) },
                V2NIMFailureCallback { error ->
                    if (cont.isActive) cont.resume(Result.failure(VerificationException(error?.code ?: -1, error?.desc)))
                },
            )
        }
    } ?: Result.failure(VerificationException(-1, "timeout"))

    private suspend fun friendOperation(call: (V2NIMSuccessCallback<Void>, V2NIMFailureCallback) -> Unit): Result<Unit> = withTimeoutOrNull(TIMEOUT) { suspendCancellableCoroutine { cont -> call(V2NIMSuccessCallback { if (cont.isActive) cont.resume(Result.success(Unit)) }, V2NIMFailureCallback { error -> if (cont.isActive) cont.resume(Result.failure(VerificationException(error?.code ?: -1, error?.desc))) }) } } ?: Result.failure(VerificationException(-1, "timeout"))

    data class FriendPage(val items: List<V2NIMFriendAddApplication>, val offset: Long, val finished: Boolean)
    data class TeamPage(val items: List<V2NIMTeamJoinActionInfo>, val offset: Long, val finished: Boolean)
    private companion object { const val TIMEOUT = 8_000L }
}

class VerificationException(val code: Int, message: String?) : Exception(message)
