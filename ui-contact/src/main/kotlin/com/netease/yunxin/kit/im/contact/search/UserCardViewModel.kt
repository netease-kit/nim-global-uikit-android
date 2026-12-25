/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.friend.V2NIMFriend
import com.netease.nimlib.sdk.v2.friend.V2NIMFriendService
import com.netease.nimlib.sdk.v2.friend.param.V2NIMFriendAddParams
import com.netease.nimlib.sdk.v2.user.V2NIMUser
import com.netease.nimlib.sdk.v2.user.V2NIMUserListener
import com.netease.nimlib.sdk.v2.user.V2NIMUserService
import com.netease.yunxin.kit.chatcore.log.NIMLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import com.netease.nimlib.sdk.v2.friend.enums.V2NIMFriendAddMode
import com.netease.nimlib.sdk.v2.friend.V2NIMFriendAddApplication
import com.netease.nimlib.sdk.v2.friend.enums.V2NIMFriendDeletionType
import com.netease.nimlib.sdk.v2.friend.V2NIMFriendListener
import com.netease.nimlib.sdk.v2.friend.param.V2NIMFriendDeleteParams
import com.netease.nimlib.sdk.v2.friend.param.V2NIMFriendSetParams
import com.netease.yunxin.kit.im.contact.data.ContactRefreshBus
import com.netease.yunxin.kit.im.contact.data.FriendProfileDataSource
import com.netease.yunxin.kit.chatcore.conversation.OnlineStatusService

/**
 * User profile status.
 *
 * Button three states (user decided on 2026-12-09 "Already a friend → Send message"):
 * - Non-Friends: Add friends
 * - Already a friend: send a message
 * - Application has been sent: Add friends (disabled)
 */
sealed interface UserCardState {

    data object Loading : UserCardState

    data class Failed(val message: String?) : UserCardState

    data class Content(
        val accountId: String,
        /** User's real name (without remarks) */
        val name: String,
        /**
         * User signature (`V2NIMUser.sign`). An empty string means no signature is set.
         *
         * Design draft `341:9359`: a separate line below the avatar line, color `#333`, 15px.
         */
        val sign: String = "",
        val avatarUrl: String,
        /** Whether you are already a friend (deciding whether the button is "Send Message" or "Add Friend") */
        val isFriend: Boolean,
        /**
         * Remarks (only for friends).
         *
         * An empty string means there is no device note. Display name priority on the interface:
         * **Remarks > Username > Account id** (required by user 2026-12-10).
         */
        val alias: String = "",
        /**
         * Whether the other party has been blacklisted (`ui-contact` blacklist).
         *
         * Only affects the Add Friend / Unblock button when **not a friend**:
         * - true → Button copy "Remove Blacklist", gray, click to unblock
         * - false → Button copy "Add friend", main color, click to apply
         */
        val blocked: Boolean = false,
        /**
         * Whether the peer is online.
         *
         * Driven by the global collection of [OnlineStatusService] (see [UserCardViewModel.onlineAccounts]),
         * Do not save into State - the online status will continue to change. To save into State, you need to copy it once in each callback.
         * It is simpler for the UI to subscribe to the collection directly.
         *
         * ⚠️ The fields reserved here are just for "having an initial value when the page is first rendered".
         * The real real-time value goes [UserCardViewModel.onlineAccounts].
         */
        val isOnline: Boolean = false,
        /** Whether a friend application has been submitted (button disabled to prevent duplication) */
        val requestSent: Boolean = false,
        /** Request in progress */
        val submitting: Boolean = false,
        /** Data operation (change notes/delete friends) is in progress */
        val operating: Boolean = false,
        /** Birthday (V2NIMUser.birthday; empty string = not set) */
        val birthday: String = "",
        /** Mobile phone number (V2NIMUser.mobile; empty string = not set) */
        val mobile: String = "",
        /** Email (V2NIMUser.email; empty string = not set) */
        val email: String = "",
        /** Gender (V2NIMUser.gender: 0=not set/unknown, 1=male, 2=female) */
        val gender: Int = 0,
    ) : UserCardState {

        /**
         * Interface title: `remark > username > account id`.
         *
         * User 2026-12-10: "Replace Contacts in the title with Notes>User Name>id".
         */
        val displayName: String
            get() = alias.ifBlank { name }.ifBlank { accountId }
    }
}

/**
 * User information page ViewModel.
 *
 * ## Layout (user 2026-12-09 decided "center")
 *
 * Use **centered** arrangement (avatar at the top, name at the bottom) instead of the left and right arrangement of the friend profile page:
 * This page is "Search stranger → See who it is", and the center is more like a business card;
 * The friend information page is "View existing contacts", which is left aligned to make it easier to place the information fields.
 *
 * ## Where does the information come from?
 *
 * `getUserListFromCloud`: Pull from the cloud, because the target users are usually not their friends,
 * There is no data in the local library.
 */
class UserCardViewModel(
    private val accountId: String,
) : ViewModel() {

    private val _state = MutableStateFlow<UserCardState>(UserCardState.Loading)
    val state: StateFlow<UserCardState> = _state.asStateFlow()

    private val userService: V2NIMUserService
        get() = NIMClient.getService(V2NIMUserService::class.java)

    private val friendService: V2NIMFriendService
        get() = NIMClient.getService(V2NIMFriendService::class.java)

    private val userListener = object : V2NIMUserListener {
        override fun onUserProfileChanged(users: MutableList<V2NIMUser>?) = Unit

        override fun onBlockListAdded(user: V2NIMUser?) {
            if (user?.accountId == accountId) updateBlocked(true)
        }

        override fun onBlockListRemoved(removedAccountId: String?) {
            if (removedAccountId == accountId) updateBlocked(false)
        }
    }

    /** Block/unblock. Reuse the existing data source of the address book module without repeatedly writing SDK calls. */
    private val blockDataSource = FriendProfileDataSource()

    /**
     * Online account collection (global). UI direct subscription.
     *
     * Do not write "online" into State: it is a global variable that changes frequently.
     * Stuffing the page State will trigger a full page copy every time the state is pushed.
     */
    val onlineAccounts: StateFlow<Set<String>> get() = OnlineStatusService.onlineAccounts

    /**
     * Monitor changes in friends.
     *
     * User 2026-12-10: "Need to monitor changes in friends and refresh the page accordingly."
     *
     * Three paths are covered:
     * - [onFriendInfoChanged]: Remarks were changed **elsewhere** (such as the settings page) → this page changed accordingly
     * - [onFriendDeleted]: Deleted friends elsewhere → This page returns to "non-friend" form
     * - [onFriendAdded]: The other party agrees to the application → the button changes from "Add Friend" to "Send Message"
     *
     * ## Why do you only care about this account?
     *
     * Listening is global (the SDK only presses the listener callback and does not distinguish between pages).
     * But this page only displays `accountId`. Changes in other people should not trigger reorganization——
     * Otherwise, as soon as the friend list is synchronized, all open business card pages will flash.
     */
    private val friendListener = object : V2NIMFriendListener {
        override fun onFriendAdded(friendInfo: V2NIMFriend?) {
            if (friendInfo?.accountId == accountId) refreshFromFriend(friendInfo)
        }

        override fun onFriendDeleted(
            friendAccountId: String,
            deletionType: V2NIMFriendDeletionType,
        ) {
            if (friendAccountId != accountId) return
            val content = _state.value as? UserCardState.Content ?: return
            NIMLog.d(TAG, "onFriendDeleted account=$accountId type=$deletionType")

            // Friend → Non-Friend: Immediately return to the non-friend form (user 2026-12-11 "General Refresh").
            //
            // Whether it's "I delete him" or "He deletes me", **all friend-specific elements** on this page
            // They will all disappear together: notes, more menus, shortcut operations, Shared Content, and Block rows.
            // These elements are all driven by `isFriend` / `alias`, so only changing these two fields is enough.
            // There is no need to notify each child component one by one.
            //
            // `blocked` cannot be cleared on the spot - blocking and being a friend are two different things.
            // I might still hold onto him after being unfriended. So we need to check the real status again.
            _state.value = content.copy(
                isFriend = false,
                alias = "",
                requestSent = false,
            )
            // Asynchronous correction of blacklist status: update after checking to avoid overwriting real data with wrong assumptions
            viewModelScope.launch {
                val blocked = checkBlocked()
                val latest = _state.value as? UserCardState.Content ?: return@launch
                // You may become friends again during this period. This situation is not covered.
                if (!latest.isFriend) {
                    _state.value = latest.copy(blocked = blocked)
                }
            }
        }

        override fun onFriendInfoChanged(friendInfo: V2NIMFriend?) {
            if (friendInfo?.accountId == accountId) refreshFromFriend(friendInfo)
        }

        override fun onFriendAddApplication(application: V2NIMFriendAddApplication?) = Unit

        override fun onFriendAddRejected(rejectionInfo: V2NIMFriendAddApplication?) {
            // The application I sent was rejected: the recovery button can be clicked to allow re-application.
            if (rejectionInfo?.applicantAccountId != accountId) return
            val content = _state.value as? UserCardState.Content ?: return
            _state.value = content.copy(requestSent = false)
        }
    }

    /**
     * Refresh the status with the latest friend information (including notes).
     *
     * ## Why do we need to update the nickname/avatar/signature together?
     *
     * `V2NIMFriend` In addition to `alias`, it also carries `userProfile: V2NIMUser`,
     * There is name / avatar / sign (verified field) inside.
     *
     * If only alias is updated: non-friend → the moment the friend is successfully added,
     * The page will switch to the friend status, but the nickname/avatar/signature will still be the old data when entering the page.
     * The nickname changed by the other party will not take effect until you re-enter the page.
     *
     * ## Null value protection
     *
     * `userProfile` may be null (SDK does not guarantee non-null),
     * It is also possible that name/avatar/sign is an empty string. At this time, **retain the original value**,
     * Do not overwrite already displayed content with an empty string.
     */
    private fun refreshFromFriend(friend: V2NIMFriend) {
        val content = _state.value as? UserCardState.Content
        NIMLog.d(
            TAG,
            "refreshFromFriend account=$accountId alias=${friend.alias} " +
                "hasProfile=${friend.userProfile != null}",
        )
        if (content == null) {
            // Still loading: reload directly to ensure the final state is correct
            load()
            return
        }
        val profile = friend.userProfile
        _state.value = content.copy(
            isFriend = true,
            alias = friend.alias.orEmpty(),
            // Nickname: Profile will only be overwritten if it has a value, otherwise the original one (maybe id) will be retained.
            name = profile?.name?.takeIf { it.isNotBlank() } ?: content.name,
            avatarUrl = profile?.avatar?.takeIf { it.isNotBlank() } ?: content.avatarUrl,
            sign = profile?.sign?.takeIf { it.isNotBlank() } ?: content.sign,
            requestSent = false,
        )
    }

    init {
        friendService.addFriendListener(friendListener)
        userService.addUserListener(userListener)
        load()
    }

    override fun onCleared() {
        // Not removing them will accumulate listeners when the page is opened repeatedly.
        runCatching { friendService.removeFriendListener(friendListener) }
        runCatching { userService.removeUserListener(userListener) }
        super.onCleared()
    }

    private fun updateBlocked(blocked: Boolean) {
        val content = _state.value as? UserCardState.Content ?: return
        if (content.blocked != blocked) {
            _state.value = content.copy(blocked = blocked)
        }
    }

    fun load() {
        viewModelScope.launch {
            _state.value = UserCardState.Loading
            val user = fetchUser()
            if (user == null) {
                _state.value = UserCardState.Failed(null)
                return@launch
            }
            // Subscribe to this person's online presence. Align old project `ChatP2PViewModel.subscribeOnlineStatus`:
            // When you enter the page, you subscribe. If you have subscribed, the data layer will be deduplicated internally.
            OnlineStatusService.subscribe(listOf(accountId))

            val friend = findFriend()
            // Blocked status and friend status are independent of each other (blocking does not remove friends), so check them separately.
            val blocked = checkBlocked()
            _state.value = UserCardState.Content(
                accountId = user.accountId.orEmpty(),
                name = user.name.orEmpty().ifBlank { user.accountId.orEmpty() },
                avatarUrl = user.avatar.orEmpty(),
                sign = user.sign.orEmpty(),
                isFriend = friend != null,
                // Remarks are only available for friends; blank for non-friends
                alias = friend?.alias.orEmpty(),
                blocked = blocked,
                birthday = user.birthday.orEmpty(),
                mobile = user.mobile.orEmpty(),
                email = user.email.orEmpty(),
                gender = user.gender ?: 0,
            )
        }
    }

    /**
     * Modify friend notes.
     *
     * Use `setFriendInfo` + `V2NIMFriendSetParamsBuilder.withAlias(alias)`.
     * Passing an empty string means **clear the remarks** (SDK documentation: "Empty means clearing the alias").
     *
     * @param alias new comment
     * @param onDone completion callback, the parameter is whether it is successful or not
     */
    fun updateAlias(alias: String, onDone: ((Boolean) -> Unit)? = null) {
        val content = _state.value as? UserCardState.Content ?: return
        if (!content.isFriend || content.operating) return

        viewModelScope.launch {
            _state.value = content.copy(operating = true)
            val params = V2NIMFriendSetParams.V2NIMFriendSetParamsBuilder
                .builder()
                // Only the alias is changed, and the extended fields are not passed (document: not passed means not set)
                .withAlias(alias.trim())
                .build()
            val result = awaitSdk<Void?> { onSuccess, onFailure ->
                friendService.setFriendInfo(
                    accountId,
                    params,
                    V2NIMSuccessCallback { onSuccess(null) },
                    V2NIMFailureCallback { error -> onFailure(error) },
                )
            }
            val ok = result.isSuccess
            NIMLog.d(TAG, "updateAlias account=$accountId ok=$ok alias=${alias.trim()}")
            val latest = _state.value as? UserCardState.Content
            if (latest != null) {
                _state.value = latest.copy(
                    operating = false,
                    // It will take effect locally immediately after success, without waiting for the onFriendInfoChanged callback.
                    alias = if (ok) alias.trim() else latest.alias,
                )
            }
            onDone?.invoke(ok)
        }
    }

    /**
     * Delete friends.
     *
     * `V2NIMFriendDeleteParams`'s `deleteAlias`: Whether to delete notes when deleting friends.
     * Here is `true`——Since all the friends have been deleted, there is no point in keeping the notes.
     * And an old note can be confusing the next time you add it back.
     *
     * @param onDone completion callback, the parameter is whether it is successful or not
     */
    fun deleteFriend(onDone: ((Boolean) -> Unit)? = null) {
        val content = _state.value as? UserCardState.Content ?: return
        if (!content.isFriend || content.operating) return

        viewModelScope.launch {
            _state.value = content.copy(operating = true)
            val params = V2NIMFriendDeleteParams.V2NIMFriendDeleteParamsBuilder
                .builder()
                .withDeleteAlias(true)
                .build()
            val result = awaitSdk<Void?> { onSuccess, onFailure ->
                friendService.deleteFriend(
                    accountId,
                    params,
                    V2NIMSuccessCallback { onSuccess(null) },
                    V2NIMFailureCallback { error -> onFailure(error) },
                )
            }
            val ok = result.isSuccess
            NIMLog.d(TAG, "deleteFriend account=$accountId ok=$ok")
            val latest = _state.value as? UserCardState.Content
            if (latest != null) {
                _state.value = if (ok) {
                    // After the deletion is successful, it becomes "non-friend": only the avatar name + add friend button are left on the page.
                    latest.copy(isFriend = false, alias = "", operating = false, requestSent = false)
                } else {
                    latest.copy(operating = false)
                }
            }
            onDone?.invoke(ok)
        }
    }

    /** Add friends. Ignore when already a friend/applied/in progress. */
    fun addFriend(onDone: ((Boolean) -> Unit)? = null) {
        val content = _state.value as? UserCardState.Content ?: return
        if (content.isFriend || content.submitting) return
        // The application has been sent: the button still displays Add Friend, and feedback must be given when clicked repeatedly. It cannot be silent and unresponsive.
        if (content.requestSent) {
            onDone?.invoke(true)
            return
        }

        viewModelScope.launch {
            _state.value = content.copy(submitting = true)
            val ok = addFriendInternal()
            val latest = _state.value as? UserCardState.Content ?: return@launch
            _state.value = latest.copy(
                submitting = false,
                requestSent = ok,
            )
            onDone?.invoke(ok)
        }
    }

    /**
     * Block this friend (Block line of design draft `341:9349`).
     *
     * ## The difference between "Delete Friends" (don't confuse it)
     *
     * | | Block | Delete friends |
     * | --- | --- | --- |
     * | Friendship | **Keep** | Dismiss |
     * | The other party can send me messages | No | —— (No longer a friend) |
     * | Will it affect the chat history | No impact | Optional to delete it altogether |
     *
     * So these two are **different** operations, and there are two entrances on the page, which cannot replace each other.
     *
     * @param onDone completion callback, the parameter is whether it is successful or not
     */
    fun blockUser(onDone: ((Boolean) -> Unit)? = null) {
        val content = _state.value as? UserCardState.Content ?: return
        if (content.operating) return

        viewModelScope.launch {
            _state.value = content.copy(operating = true)
            val result = runCatching { blockDataSource.block(accountId) }.getOrNull()
            val ok = result?.isSuccess == true
            NIMLog.d(TAG, "blockUser account=$accountId ok=$ok")
            val latest = _state.value as? UserCardState.Content
            if (latest != null) {
                _state.value = latest.copy(
                    operating = false,
                    // The local bit is set immediately after success: the button **immediately** changes to "Remove Blacklist".
                    // Don’t wait to check again next time you enter the page.
                    blocked = if (ok) true else latest.blocked,
                )
            }
            if (ok) {
                // Align the old project ContactRepo.onBlockListAdded -> ContactViewModel.removeFriend:
                // After the business card page is successfully blocked, it will proactively notify the address book to refresh, so as to avoid returning to the friend list and still displaying the friend.
                ContactRefreshBus.notifyChanged()
            }
            onDone?.invoke(ok)
        }
    }

    /**
     * Remove the other party from the blacklist (button "Remove Blacklist").
     *
     * Symmetrical with [blockUser]: after success, the local `blocked = false` immediately,
     * The button changes back to "Add Friend".
     *
     * @param onDone completion callback, the parameter is whether it is successful or not
     */
    fun unblockUser(onDone: ((Boolean) -> Unit)? = null) {
        val content = _state.value as? UserCardState.Content ?: return
        if (content.operating) return

        viewModelScope.launch {
            _state.value = content.copy(operating = true)
            val result = runCatching { blockDataSource.unblock(accountId) }.getOrNull()
            val ok = result?.isSuccess == true
            NIMLog.d(TAG, "unblockUser account=$accountId ok=$ok")
            val latest = _state.value as? UserCardState.Content
            if (latest != null) {
                _state.value = latest.copy(
                    operating = false,
                    blocked = if (ok) false else latest.blocked,
                )
            }
            if (ok) {
                // After removing the blacklist, align the old project RemoveBlack to restore the friend to the address book friend list.
                ContactRefreshBus.notifyChanged()
            }
            onDone?.invoke(ok)
        }
    }

    /**
     * Check if this person is on my blacklist.
     *
     * Use `checkBlock(listOf(accountId))` instead of `getBlockList()`:
     * The latter draws up an entire blacklist (perhaps hundreds of people) just to judge that the cost of one person is too high.
     *
     * Returns false when the query fails - **does not block the page**: the blocked status is secondary information,
     * A failed pull should not put the entire business card page into the Failed state.
     */
    private suspend fun checkBlocked(): Boolean {
        val result = awaitSdk<Map<String, Boolean>> { onSuccess, onFailure ->
            userService.checkBlock(
                listOf(accountId),
                V2NIMSuccessCallback { map -> onSuccess(map.orEmpty()) },
                V2NIMFailureCallback { error -> onFailure(error) },
            )
        }
        return result.getOrNull()?.get(accountId) == true
    }

    // ──────────────────────── Internal ────────────────────────

    private suspend fun fetchUser(): V2NIMUser? {
        val result = awaitSdk<List<V2NIMUser>> { onSuccess, onFailure ->
            userService.getUserListFromCloud(
                listOf(accountId),
                V2NIMSuccessCallback { list -> onSuccess(list.orEmpty()) },
                V2NIMFailureCallback { error -> onFailure(error) },
            )
        }
        return result.getOrNull()?.firstOrNull()
    }

    /**
     * Find this person in your friends list.
     *
     * Pull a friends list to compare. There are usually dozens of friends, and the cost is acceptable;
     * More stable than `getFriendByIds` (the latter will report an error when not a friend, while "not a friend" is the normal state).
     *
     * @return Returns information (including remarks) if the friend is a friend; returns null if the friend is not a friend
     */
    private suspend fun findFriend(): V2NIMFriend? {
        val result = awaitSdk<List<V2NIMFriend>> { onSuccess, onFailure ->
            friendService.getFriendList(
                V2NIMSuccessCallback { list -> onSuccess(list.orEmpty()) },
                V2NIMFailureCallback { error -> onFailure(error) },
            )
        }
        return result.getOrNull()?.firstOrNull { it.accountId == accountId }
    }

    private suspend fun addFriendInternal(): Boolean {
        // ⚠️ `V2NIMFriendAddParams` **There is no parameterless constructor and no setter**,
        // You can only use Builder, and the mode must be specified (sources jar has been verified).
        //
        // Use APPLY (the other party needs to be verified) instead of ADD (become a friend directly):
        // The semantics of "applying to add a stranger" means that the other party has the right to refuse.
        // Using ADD will become a one-way friend addition without the other party knowing.
        val params = V2NIMFriendAddParams.V2NIMFriendAddParamsBuilder
            .builder(V2NIMFriendAddMode.V2NIM_FRIEND_MODE_TYPE_APPLY)
            // P.S. Leave blank: Customizing the verification message requires additional input boxes, which will not be done in this issue.
            .withPostscript("")
            .build()
        val result = awaitSdk<Void?> { onSuccess, onFailure ->
            friendService.addFriend(
                accountId,
                params,
                V2NIMSuccessCallback { onSuccess(null) },
                V2NIMFailureCallback { error -> onFailure(error) },
            )
        }
        val ok = result.isSuccess
        NIMLog.d(TAG, "addFriend account=$accountId ok=$ok")
        return ok
    }

    private suspend fun <T> awaitSdk(
        block: ((T) -> Unit, (V2NIMError?) -> Unit) -> Unit,
    ): Result<T> = withTimeoutOrNull(TIMEOUT_MS) {
        suspendCancellableCoroutine { cont ->
            block(
                { value -> if (cont.isActive) cont.resume(Result.success(value), null) },
                { error ->
                    if (cont.isActive) {
                        cont.resume(
                            Result.failure(IdSearchException(error?.code ?: -1, error?.desc)),
                            null,
                        )
                    }
                },
            )
        }
    } ?: Result.failure(IdSearchException(-1, "timeout"))

    private companion object {
        const val TAG = "UserCardVM"
        const val TIMEOUT_MS = 8_000L
    }
}
