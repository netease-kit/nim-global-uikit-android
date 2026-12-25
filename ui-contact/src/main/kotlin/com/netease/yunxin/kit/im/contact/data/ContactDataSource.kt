/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.data

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.auth.V2NIMLoginDetailListener
import com.netease.nimlib.sdk.v2.auth.V2NIMLoginService
import com.netease.nimlib.sdk.v2.auth.enums.V2NIMConnectStatus
import com.netease.nimlib.sdk.v2.auth.enums.V2NIMDataSyncState
import com.netease.nimlib.sdk.v2.auth.enums.V2NIMDataSyncType
import com.netease.nimlib.sdk.v2.friend.V2NIMFriend
import com.netease.nimlib.sdk.v2.friend.V2NIMFriendListener
import com.netease.nimlib.sdk.v2.friend.V2NIMFriendAddApplication
import com.netease.nimlib.sdk.v2.friend.enums.V2NIMFriendDeletionType
import com.netease.nimlib.sdk.v2.friend.V2NIMFriendService
import com.netease.nimlib.sdk.v2.team.V2NIMTeamListener
import com.netease.nimlib.sdk.v2.team.V2NIMTeamService
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeam
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeamJoinActionInfo
import com.netease.nimlib.sdk.v2.team.option.V2NIMTeamJoinActionInfoQueryOption
import com.netease.nimlib.sdk.v2.team.result.V2NIMTeamJoinActionInfoResult
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamJoinActionStatus
import com.netease.yunxin.kit.im.contact.verify.ContactVerificationReadStore
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeamMember
import com.netease.nimlib.sdk.v2.user.V2NIMUser
import com.netease.nimlib.sdk.v2.user.V2NIMUserListener
import com.netease.nimlib.sdk.v2.user.V2NIMUserService
import com.netease.yunxin.kit.im.contact.model.ContactItem
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback

/**
 * Contact data source: wraps the SDK friend APIs + friend change listeners.
 *
 * ## Wrap only the parts that add value
 *
 * Per project conventions, the UI can call V2NIM directly for pass-through APIs. This class wraps two things:
 * 1. Converts callback APIs to `suspend` functions (avoiding callback hell in the UI layer)
 * 2. Consolidates friend change events into one Flow (avoiding a separate listener per page)
 */
class ContactDataSource {

    private val friendService: V2NIMFriendService
        get() = NIMClient.getService(V2NIMFriendService::class.java)

    private val teamService: V2NIMTeamService
        get() = NIMClient.getService(V2NIMTeamService::class.java)

    private val userService: V2NIMUserService
        get() = NIMClient.getService(V2NIMUserService::class.java)

    /** Whether the listener has been registered, to avoid duplicate events */
    private var listenerRegistered = false

    private val friendListener = FriendListener()
    private val userListener = UserListener()
    private val teamJoinListener = TeamJoinListener()
    private val mainDataSyncListener = MainDataSyncListener()

    /**
     * Friend change events.
     *
     * Use `extraBufferCapacity` instead of `replay`: the UI only cares that it should refresh now,
     * not replaying history; buffering a few events prevents loss during rapid consecutive changes.
     */
    private val _events = MutableSharedFlow<ContactEvent>(
        replay = 0,
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events: SharedFlow<ContactEvent> = _events.asSharedFlow()

    /**
     * Registers friend change listeners.
     *
     * Idempotent: repeated calls register only once. **Do not unregister** when the page is destroyed—the data source is
     * a ViewModel-level singleton, and unregistration is handled in ViewModel.onCleared.
     */
    fun observeChanges() {
        if (listenerRegistered) return
        listenerRegistered = true
        friendService.addFriendListener(friendListener)
        userService.addUserListener(userListener)
        teamService.addTeamListener(teamJoinListener)
        runCatching { NIMClient.getService(V2NIMLoginService::class.java)?.addLoginDetailListener(mainDataSyncListener) }
    }

    /**
     * Unregisters listeners.
     *
     * The old `ContactViewModel.onCleared()` unregistered listeners for friend requests, login, team events, and more;
     * otherwise, the new project would accumulate an SDK listener each time the ViewModel was recreated.
     */
    fun release() {
        if (!listenerRegistered) return
        listenerRegistered = false
        runCatching { friendService.removeFriendListener(friendListener) }
        runCatching { userService.removeUserListener(userListener) }
        runCatching { teamService.removeTeamListener(teamJoinListener) }
        runCatching { NIMClient.getService(V2NIMLoginService::class.java)?.removeLoginDetailListener(mainDataSyncListener) }
    }

    /**
     * Verification message unread count = unread friend requests + unread team join requests.
     *
     * Matches the old `ContactViewModel.requestApplicationUnreadCount()`: the old implementation made two asynchronous queries
     * and merged the results into the “verification message” entry badge on success. A single failure is treated as 0 and does not affect the other unread count.
     */
    suspend fun loadVerificationUnreadCount(): Int? {
        val friendCount: Int? = withTimeoutOrNull(5000) {
            suspendCancellableCoroutine<Int?> { cont ->
                friendService.getAddApplicationUnreadCount(
                    V2NIMSuccessCallback { count ->
                        if (cont.isActive) cont.resume(count ?: 0)
                    },
                    V2NIMFailureCallback {
                        if (cont.isActive) cont.resume(null)
                    },
                )
            }
        }
        val teamCount: Int? = withTimeoutOrNull(5000) {
            suspendCancellableCoroutine<Int?> { cont ->
                val option = V2NIMTeamJoinActionInfoQueryOption().apply {
                    limit = 100
                    offset = 0
                }
                teamService.getTeamJoinActionInfoList(
                    option,
                    V2NIMSuccessCallback<V2NIMTeamJoinActionInfoResult> { result ->
                        val readTime = ContactVerificationReadStore.teamReadTime()
                        val count = result?.infos.orEmpty().count { info ->
                            info.actionStatus == V2NIMTeamJoinActionStatus.V2NIM_TEAM_JOIN_ACTION_STATUS_INIT &&
                                info.timestamp > readTime
                        }
                        if (cont.isActive) cont.resume(count)
                    },
                    V2NIMFailureCallback {
                        if (cont.isActive) cont.resume(null)
                    },
                )
            }
        }
        if (friendCount == null && teamCount == null) return null
        return (friendCount ?: 0) + (teamCount ?: 0)
    }

    /** Loads all friends */
    suspend fun loadFriends(): Result<List<ContactItem>> = suspendCancellableCoroutine { cont ->
        friendService.getFriendList(
            V2NIMSuccessCallback { friends ->
                // friends is `List<V2NIMFriend>?`; the SDK may return null
                cont.resume(Result.success(friends.orEmpty().mapNotNull { it.toItem() }))
            },
            V2NIMFailureCallback { error: V2NIMError? ->
                cont.resume(Result.failure(ContactException(error?.code ?: -1, error?.desc)))
            },
        )
    }

    /**
     * Loads the set of blocked account IDs.
     *
     * The new contact list displays “friend relationship - block list”, matching the filtering rules of the old
     * `ContactRepo.getContactList()`. Returns an empty set on query failure so the block-list query does not prevent the friend list from being displayed.
     */
    suspend fun loadBlockedAccountIds(): Set<String> = suspendCancellableCoroutine { cont ->
        userService.getBlockList(
            V2NIMSuccessCallback { list ->
                if (cont.isActive) cont.resume(list.orEmpty().toSet())
            },
            V2NIMFailureCallback {
                if (cont.isActive) cont.resume(emptySet())
            },
        )
    }

    /**
     * Converts an SDK friend object into a list item.
     *
     * Display name priority: alias > nickname (name) > account id.
     * The alias comes first because “the name I gave them” is the one I recognize.
     */
    private fun V2NIMFriend.toItem(): ContactItem? {
        val id = accountId ?: return null
        val profile = userProfile
        val alias = alias.orEmpty().trim()
        val nickname = profile?.name.orEmpty().trim()
        val displayName = when {
            alias.isNotEmpty() -> alias
            nickname.isNotEmpty() -> nickname
            else -> id
        }
        return ContactItem(
            accountId = id,
            displayName = displayName,
            avatarUrl = profile?.avatar.orEmpty(),
            // Preserve the original fields: the search page checks alias/nickname matches separately
            alias = alias,
            nickname = nickname,
        )
    }

    /**
     * Friend change listener.
     *
     * Every callback does one thing: emits a [ContactEvent.Changed] event so the upper layer reloads.
     *
     * Why not perform incremental updates here: friend lists usually contain only a few dozen entries,
     * and a full reload costs far less than maintaining the correctness of incremental merging.
     * (Conversation lists use incremental updates because they are paginated, can contain hundreds of entries, and change frequently.)
     */
    private inner class FriendListener : V2NIMFriendListener {

        override fun onFriendAdded(friend: V2NIMFriend?) {
            _events.tryEmit(ContactEvent.Changed)
        }

        override fun onFriendDeleted(accountId: String?, type: V2NIMFriendDeletionType?) {
            _events.tryEmit(ContactEvent.Changed)
        }

        override fun onFriendInfoChanged(friend: V2NIMFriend?) {
            _events.tryEmit(ContactEvent.Changed)
        }

        override fun onFriendAddApplication(application: V2NIMFriendAddApplication?) {
            // A new friend request increases the unread count of the verification message entry
            _events.tryEmit(ContactEvent.Changed)
        }

        override fun onFriendAddRejected(application: V2NIMFriendAddApplication?) {
            _events.tryEmit(ContactEvent.Changed)
        }
    }

    /** User nickname/avatar changes → refresh friend profiles in the contact list, search, and picker. */
    private inner class UserListener : V2NIMUserListener {
        override fun onUserProfileChanged(users: MutableList<V2NIMUser>?) {
            if (!users.isNullOrEmpty()) _events.tryEmit(ContactEvent.Changed)
        }

        override fun onBlockListAdded(user: V2NIMUser?) {
            if (user?.accountId.isNullOrBlank()) return
            _events.tryEmit(ContactEvent.Changed)
        }

        override fun onBlockListRemoved(removedAccountId: String?) {
            if (removedAccountId.isNullOrBlank()) return
            _events.tryEmit(ContactEvent.Changed)
        }
    }

    /** Team profile/member/join-request changes → refresh team caches and unread badges in the contact list. */
    private inner class TeamJoinListener : V2NIMTeamListener {
        override fun onReceiveTeamJoinActionInfo(joinActionInfo: V2NIMTeamJoinActionInfo?) = emitChanged()

        override fun onSyncStarted() = Unit
        override fun onSyncFinished() = emitChanged()
        override fun onSyncFailed(error: V2NIMError?) = Unit
        override fun onTeamCreated(team: V2NIMTeam?) = emitChanged()
        override fun onTeamDismissed(team: V2NIMTeam?) = emitChanged()
        override fun onTeamJoined(team: V2NIMTeam?) = emitChanged()
        override fun onTeamLeft(team: V2NIMTeam?, isKicked: Boolean) = emitChanged()
        override fun onTeamInfoUpdated(team: V2NIMTeam?) = emitChanged()
        override fun onTeamMemberJoined(teamMembers: MutableList<V2NIMTeamMember>?) = emitChanged()
        override fun onTeamMemberKicked(
            operatorAccountId: String?,
            teamMembers: MutableList<V2NIMTeamMember>?,
        ) = emitChanged()
        override fun onTeamMemberLeft(teamMembers: MutableList<V2NIMTeamMember>?) = emitChanged()
        override fun onTeamMemberInfoUpdated(teamMembers: MutableList<V2NIMTeamMember>?) = emitChanged()

        private fun emitChanged() {
            _events.tryEmit(ContactEvent.Changed)
        }
    }

    /** Refresh contacts after main data synchronization completes: same semantics as the old `ContactViewModel.loginDetailListener`. */
    private inner class MainDataSyncListener : V2NIMLoginDetailListener {
        override fun onDataSync(
            type: V2NIMDataSyncType?,
            state: V2NIMDataSyncState?,
            error: V2NIMError?,
        ) {
            if (type == V2NIMDataSyncType.V2NIM_DATA_SYNC_MAIN &&
                state == V2NIMDataSyncState.V2NIM_DATA_SYNC_STATE_COMPLETED
            ) {
                _events.tryEmit(ContactEvent.Changed)
            }
        }

        override fun onConnectStatus(status: V2NIMConnectStatus?) = Unit
        override fun onDisconnected(error: V2NIMError?) = Unit
        override fun onConnectFailed(error: V2NIMError?) = Unit
    }
}

/** Contact event */
sealed interface ContactEvent {
    /** Friend additions, deletions, updates / friend request changes → reload both the list and unread count */
    data object Changed : ContactEvent
}

/** Contact operation exception */
class ContactException(val code: Int, val desc: String?) :
    Exception("code=$code, desc=$desc")
