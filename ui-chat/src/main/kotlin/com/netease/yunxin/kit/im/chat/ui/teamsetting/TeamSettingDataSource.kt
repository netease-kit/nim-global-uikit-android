/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teamsetting

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.team.V2NIMTeamService
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamAgreeMode
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamChatBannedMode
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamInviteMode
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamJoinMode
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamMemberRole
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamMemberRoleQueryType
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamUpdateInfoMode
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeam
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeamMember
import com.netease.nimlib.sdk.v2.team.option.V2NIMTeamMemberQueryOption
import com.netease.nimlib.sdk.v2.user.V2NIMUser
import com.netease.nimlib.sdk.v2.user.V2NIMUserService
import com.netease.nimlib.sdk.v2.team.result.V2NIMTeamMemberListResult
import com.netease.nimlib.sdk.v2.friend.V2NIMFriend
import com.netease.nimlib.sdk.v2.friend.V2NIMFriendService
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.chatcore.message.AitAtAllPolicy
import org.json.JSONObject
import com.netease.yunxin.kit.chatcore.team.NIMTeamMemberComparator
import com.netease.nimlib.sdk.v2.team.params.V2NIMUpdateTeamInfoParams
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * The group sets the homepage data source and directly adjusts the V2NIM SDK (transparent transmission class calls are not encapsulated into chatcore).
 *
 * ## Signature source
 * All from `basesdk-10.11.11-sources.jar` Verification, key differences:
 * - The changed group information is `updateTeamInfo` (one more nullable antispamConfig), not updateTeam
 * - Use `NIMClient.getCurrentAccount()` for the current account
 * - My group nickname getter is `getTeamNick()`
 *
 * Business fact source: old project `BaseTeamSettingActivity.java` + `TeamRepo.kt` /
 * `TeamSettingViewModel.java`.
 */
class TeamSettingDataSource {

    private val teamService: V2NIMTeamService
        get() = NIMClient.getService(V2NIMTeamService::class.java)
    private val userService: V2NIMUserService
        get() = NIMClient.getService(V2NIMUserService::class.java)
    private val friendService: V2NIMFriendService
        get() = NIMClient.getService(V2NIMFriendService::class.java)

    /**
     * The true type of the current group.
     *
     * ##Why is this field needed?
     *
     * Almost every group interface of `V2NIMTeamService` requires passing `V2NIMTeamType`,
     * The route only takes `teamId` (`NIMRoute.TeamSetting(teamId)`).
     *
     * Previously, `V2NIM_TEAM_TYPE_NORMAL` was hardcoded in all 8 places here, resulting in ** super large group (SUPER)
     * The whole page cannot be opened**: `loadTeam` fails directly to check the SUPER group using NORMAL, and the page enters the Error state.
     *
     * Now changed to: `loadTeam`, press NORMAL → SUPER to detect in sequence, the successful type is recorded here,
     * All subsequent interfaces will read it. The probe is only done once.
     */
    @Volatile
    private var cachedTeamType: V2NIMTeamType? = null

    /**
     * Detected group type; returns NORMAL if not detected.
     *
     * It is safe to use NORMAL under cover: most groups are high-level groups, and the caller usually
     * `loadTeam` has not been executed yet (the normal process `loadTeam` must be executed first).
     */
    private fun teamType(): V2NIMTeamType =
        cachedTeamType ?: V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL

    /**
     * Check user information (avatar + nickname) in batches.
     *
     * ⚠️ Group member object `V2NIMTeamMember` **without avatar field** (sources jar verified),
     * Avatar/nickname can only be obtained from user profile. If it fails, an empty Map will be returned, and the UI will degenerate into the first letter color block.
     * The entire member area cannot be displayed because the avatar query fails.
     */
    suspend fun loadUsers(accountIds: List<String>): Map<String, V2NIMUser> {
        if (accountIds.isEmpty()) return emptyMap()
        val result: Result<List<V2NIMUser>> = awaitSdk { onSuccess, onFailure ->
            userService.getUserList(
                accountIds,
                V2NIMSuccessCallback<List<V2NIMUser>> { list -> onSuccess(list.orEmpty()) },
                V2NIMFailureCallback { error -> onFailure(error) },
            )
        }
        return result.getOrDefault(emptyList())
            .filter { !it.accountId.isNullOrBlank() }
            .associateBy { it.accountId }
    }

    /**
     * Read notes and user information in friends' profiles.
     *
     * The group member cache of the old project will be reused first FriendUserCache: friend's alias/name/avatar
     * Already unified information in the address book; group settings are also displayed with the same priority to avoid inconsistency between friends' avatar nicknames and here.
     */
    suspend fun loadFriends(accountIds: List<String>): Map<String, V2NIMFriend> {
        if (accountIds.isEmpty()) return emptyMap()
        val result: Result<List<V2NIMFriend>> = awaitSdk { onSuccess, onFailure ->
            friendService.getFriendList(
                V2NIMSuccessCallback { friends ->
                    onSuccess(friends.orEmpty().filter { friend ->
                        friend.accountId in accountIds
                    })
                },
                V2NIMFailureCallback { error -> onFailure(error) },
            )
        }
        return result.getOrDefault(emptyList())
            .filter { !it.accountId.isNullOrBlank() }
            .associateBy { it.accountId }
    }

    /**
     * Load group information. The group information part of the old project `getTeamWithMember`.
     *
     * ## Detect group types simultaneously
     *
     * The SDK's `getTeamInfo` must specify the group type, and there is no "type-insensitive" overload.
     * So here press [TEAM_TYPE_CANDIDATES] to try in sequence,
     * **Remember the hit type to [cachedTeamType]**, so you don’t have to guess for subsequent interfaces.
     *
     * There are only two types of V2 SDK: NORMAL / SUPER (the discussion group of V1 has been removed).
     */
    suspend fun loadTeam(teamId: String): Result<V2NIMTeam> {
        var lastFailure: Result<V2NIMTeam>? = null
        // The local library may not be in the library after the new group is created; check the local NORMAL / SUPER first, and then use the cloud to find out.
        for (type in TEAM_TYPE_CANDIDATES) {
            val result = awaitSdk<V2NIMTeam> { onSuccess, onFailure ->
                teamService.getTeamInfo(
                    teamId,
                    type,
                    V2NIMSuccessCallback { team ->
                        // The callback is successful but the object is empty: processed as no data
                        if (team != null) onSuccess(team) else onFailure(null)
                    },
                    V2NIMFailureCallback { error -> onFailure(error) },
                )
            }
            if (result.isSuccess) {
                cachedTeamType = type
                NIMLog.d(TAG, "loadTeam ok team=$teamId type=$type")
                return result
            }
            lastFailure = result
        }
        for (type in TEAM_TYPE_CANDIDATES) {
            val cloud = fetchTeamFromCloud(teamId, type)
            if (cloud != null) {
                cachedTeamType = type
                NIMLog.d(TAG, "loadTeam cloud ok team=$teamId type=$type")
                return Result.success(cloud)
            }
        }
        NIMLog.w(TAG, "loadTeam failed all types team=$teamId")
        return lastFailure ?: Result.failure(TeamSettingException(-1, null))
    }

    private suspend fun fetchTeamFromCloud(
        teamId: String,
        type: V2NIMTeamType,
    ): V2NIMTeam? = awaitSdk<V2NIMTeam?> { onSuccess, onFailure ->
        teamService.getTeamInfoFromCloud(
            teamId,
            type,
            V2NIMSuccessCallback { team -> onSuccess(team) },
            V2NIMFailureCallback { error -> onFailure(error) },
        )
    }.getOrNull()

    /**
     * Load members horizontally.
     *
     * ⚠️ The number of items returned by `getTeamMemberList` in a single page is controlled by server-side paging (actual test limit=12 only returns 4 items),
     * Therefore, you must press `nextToken` to cycle through the pages until you get enough [limit] items or the page is finished.
     * Consistent with the paging pull behavior of the old project `TeamKitTeamMemberCache`.
     */
    suspend fun loadMembers(
        teamId: String,
        teamType: V2NIMTeamType,
        limit: Int,
    ): Result<List<V2NIMTeamMember>> {
        val collected = mutableListOf<V2NIMTeamMember>()
        var token = ""
        var page = 0
        while (collected.size < limit && page < MAX_MEMBER_PAGES) {
            val result = fetchMemberPage(teamId, teamType, limit - collected.size, token)
            if (result.isFailure) {
                // If the home page fails, the error will be thrown directly to the caller; if subsequent pages fail, the obtained data will be downgraded to avoid emptying the entire block.
                if (collected.isEmpty()) {
                    return Result.failure(result.exceptionOrNull() ?: TeamSettingException(-1, null))
                }
                break
            }
            val pageData = result.getOrThrow()
            val list = pageData.memberList.orEmpty()
            collected += list
            val next = pageData.nextToken.orEmpty()
            NIMLog.d(
                TAG,
                "loadMembers page=$page size=${list.size} total=${collected.size} " +
                    "hasNext=${next.isNotBlank()}",
            )
            if (next.isBlank() || next == token || list.isEmpty()) break
            token = next
            page++
        }
        return Result.success(collected.take(limit))
    }

    /**
     * Load group owner + administrator (group administrator list).
     *
     * The old project `BaseTeamManagerListActivity` takes all members and filters by MANAGER;
     * SDK's `roleQueryType = MANAGER` comment clearly states "including group owner", this time the user confirmed
     * The administrator list must include the group owner, so owner is no longer filtered out. Sorting follows the group member list
     * [NIMTeamMemberComparator]: Group leader first, same role in ascending order by joinTime.
     */
    suspend fun loadManagers(teamId: String): Result<List<V2NIMTeamMember>> =
        loadMembersByRole(
            teamId,
            V2NIMTeamMemberRoleQueryType.V2NIM_TEAM_MEMBER_ROLE_QUERY_TYPE_MANAGER,
        ).map { list ->
            list.filter {
                it.memberRole == V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_OWNER ||
                    it.memberRole == V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER
            }.distinctBy { it.accountId }.sortedWith(NIMTeamMemberComparator)
        }

    /**
     * Load regular members who can be set as admins (add admin selector).
     *
     * Old project `TeamManagerListActivity.startTeamMemberSelector` puts the current administrator list
     * and the current account are put into filterList to disable selection; only NORMAL members are checked here, and group owners/admins are naturally excluded.
     * The current account (group owner) will also not appear in the NORMAL results.
     */
    suspend fun loadAdminCandidates(teamId: String): Result<List<V2NIMTeamMember>> =
        loadMembersByRole(
            teamId,
            V2NIMTeamMemberRoleQueryType.V2NIM_TEAM_MEMBER_ROLE_QUERY_TYPE_NORMAL,
        ).map { list ->
            list.filter { it.accountId != currentAccount() }
                .distinctBy { it.accountId }
                .sortedWith(NIMTeamMemberComparator)
        }

    /** Before confirming to add an administrator on the new group member selection page, complete the member information by account and update the management role.*/
    suspend fun loadMemberByAccountIds(
        teamId: String,
        accountIds: List<String>,
    ): Result<List<V2NIMTeamMember>> {
        if (accountIds.isEmpty()) return Result.success(emptyList())
        return awaitSdk { onSuccess, onFailure ->
            teamService.getTeamMemberListByIds(
                teamId,
                teamType(),
                accountIds,
                V2NIMSuccessCallback { list -> onSuccess(list.orEmpty()) },
                V2NIMFailureCallback { error -> onFailure(error) },
            )
        }
    }

    /**
     * Pull all members by role (turn the page until the SDK says isFinished).
     *
     * The difference with `loadMembers`: there is no limit on the number of items, the server can pull as many pages as there are;
     * Only used for small set queries such as administrator list/add administrator candidate.
     */
    private suspend fun loadMembersByRole(
        teamId: String,
        roleQueryType: V2NIMTeamMemberRoleQueryType,
    ): Result<List<V2NIMTeamMember>> {
        if (cachedTeamType == null) {
            val teamResult = loadTeam(teamId)
            if (teamResult.isFailure) {
                return Result.failure(
                    teamResult.exceptionOrNull() ?: TeamSettingException(-1, null),
                )
            }
        }
        val collected = mutableListOf<V2NIMTeamMember>()
        var token = ""
        var page = 0
        while (page < MAX_ROLE_QUERY_PAGES) {
            val option = V2NIMTeamMemberQueryOption().apply {
                this.roleQueryType = roleQueryType
                setOnlyChatBanned(false)
                this.nextToken = token
                setLimit(ROLE_QUERY_PAGE_SIZE)
            }
            val result = awaitSdk { onSuccess, onFailure ->
                teamService.getTeamMemberList(
                    teamId,
                    teamType(),
                    option,
                    V2NIMSuccessCallback { value -> onSuccess(value) },
                    V2NIMFailureCallback { error ->
                        NIMLog.w(
                            TAG,
                            "loadMembersByRole fail code=${error?.code} desc=${error?.desc}",
                        )
                        onFailure(error)
                    },
                )
            }
            if (result.isFailure) {
                if (collected.isEmpty()) {
                    return Result.failure(
                        result.exceptionOrNull() ?: TeamSettingException(-1, null),
                    )
                }
                break
            }
            val pageData = result.getOrThrow()
            collected += pageData.memberList.orEmpty()
            val next = pageData.nextToken.orEmpty()
            if (pageData.isFinished || next.isBlank() || next == token) break
            token = next
            page++
        }
        return Result.success(collected)
    }

    /** Pull a page of group members.*/
    private suspend fun fetchMemberPage(
        teamId: String,
        teamType: V2NIMTeamType,
        limit: Int,
        nextToken: String,
    ): Result<V2NIMTeamMemberListResult> {
        val option = V2NIMTeamMemberQueryOption().apply {
            roleQueryType = V2NIMTeamMemberRoleQueryType.V2NIM_TEAM_MEMBER_ROLE_QUERY_TYPE_ALL
            setOnlyChatBanned(false)
            this.nextToken = nextToken
            setLimit(limit.coerceAtLeast(1))
        }
        return awaitSdk { onSuccess, onFailure ->
            teamService.getTeamMemberList(
                teamId,
                teamType,
                option,
                V2NIMSuccessCallback { result -> onSuccess(result) },
                V2NIMFailureCallback { error ->
                    NIMLog.w(TAG, "loadMembers fail code=${error?.code} desc=${error?.desc}")
                    onFailure(error)
                },
            )
        }
    }

    /** Check my members in the group (get roles, group nicknames). There is no "getSelfRole" method in the SDK.*/
    suspend fun loadSelfMember(teamId: String): Result<V2NIMTeamMember?> {
        val account = currentAccount()
        if (account.isBlank()) return Result.success(null)
        return awaitSdk { onSuccess, onFailure ->
            teamService.getTeamMemberListByIds(
                teamId,
                teamType(),
                listOf(account),
                V2NIMSuccessCallback { list -> onSuccess(list?.firstOrNull()) },
                V2NIMFailureCallback { error -> onFailure(error) },
            )
        }
    }

    /** Set a group ban (visible only to the group owner). Old project muteTeamAllMember.*/
    suspend fun setChatBanned(teamId: String, banned: Boolean): Result<Unit> {
        val mode = if (banned) {
            V2NIMTeamChatBannedMode.V2NIM_TEAM_CHAT_BANNED_MODE_BANNED_NORMAL
        } else {
            V2NIMTeamChatBannedMode.V2NIM_TEAM_CHAT_BANNED_MODE_UNBAN
        }
        return awaitSdk { onSuccess, onFailure ->
            teamService.setTeamChatBannedMode(
                teamId,
                teamType(),
                mode,
                V2NIMSuccessCallback { onSuccess(Unit) },
                V2NIMFailureCallback { error -> onFailure(error) },
            )
        }
    }

    /** Modify invitation permissions. Old project updateInvitePrivilege. all=true→everyone.*/
    suspend fun setInviteMode(teamId: String, all: Boolean): Result<Unit> =
        updateInfo(teamId) { params ->
            params.setInviteMode(
                V2NIMTeamInviteMode.typeOfValue(if (all) 1 else 0),
            )
        }

    /** Set @Everyone permissions and retain other business fields of serverExtension.*/
    suspend fun setAtAllMode(teamId: String, mode: AtAllMode): Result<Unit> {
        val team = loadTeam(teamId).getOrElse { return Result.failure(it) }
        val extension = runCatching {
            JSONObject(team.serverExtension.orEmpty())
        }.getOrElse { JSONObject() }
        extension.put(
            AitAtAllPolicy.KEY_ALLOW_AT_ALL,
            if (mode == AtAllMode.ALL) AitAtAllPolicy.VALUE_ALLOW_ALL else "manager",
        )
        extension.put("lastOpt", AitAtAllPolicy.KEY_ALLOW_AT_ALL)
        return updateInfo(teamId) { params -> params.setServerExtension(extension.toString()) }
    }

    /** Modify group information editing permissions. Old project updateInfoPrivilege.*/
    suspend fun setUpdateInfoMode(teamId: String, all: Boolean): Result<Unit> =
        updateInfo(teamId) { params ->
            params.setUpdateInfoMode(
                V2NIMTeamUpdateInfoMode.typeOfValue(if (all) 1 else 0),
            )
        }

    /** Modify the review mode for application to join the group. APPLY=needs review, FREE=free to join the group.*/
    suspend fun setJoinMode(teamId: String, needsApproval: Boolean): Result<Unit> =
        updateInfo(teamId) { params ->
            params.setJoinMode(
                if (needsApproval) {
                    V2NIMTeamJoinMode.V2NIM_TEAM_JOIN_MODE_APPLY
                } else {
                    V2NIMTeamJoinMode.V2NIM_TEAM_JOIN_MODE_FREE
                },
            )
        }

    /** Modify "Whether invitees need to agree". Old project updateAgreeMode. consent=true→AUTH(0).*/
    suspend fun setAgreeMode(teamId: String, consent: Boolean): Result<Unit> =
        updateInfo(teamId) { params ->
            params.setAgreeMode(
                V2NIMTeamAgreeMode.typeOfValue(if (consent) 0 else 1),
            )
        }

    /** Invite friends to join group chat. Align old project TeamRepo.inviteTeamMembers.*/
    suspend fun inviteMembers(
        teamId: String,
        teamType: V2NIMTeamType,
        accountIds: List<String>,
    ): Result<Unit> {
        if (accountIds.isEmpty()) return Result.success(Unit)
        return awaitSdk { onSuccess, onFailure ->
            teamService.inviteMember(
                teamId,
                teamType,
                accountIds,
                null,
                V2NIMSuccessCallback { onSuccess(Unit) },
                V2NIMFailureCallback { error -> onFailure(error) },
            )
        }
    }

    /**
     * Add/remove group administrators.
     *
     * Old project `TeamRepo.addManagers / removeManagers`:
     * `TeamProvider.updateTeamMemberRole(..., MANAGER / NORMAL)`.
     * Only allowed to be called by the group owner (the entrance and operation buttons are only rendered under the owner).
     */
    suspend fun updateManagers(
        teamId: String,
        accountIds: List<String>,
        manager: Boolean,
    ): Result<Unit> {
        if (accountIds.isEmpty()) return Result.success(Unit)
        val role = if (manager) {
            V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER
        } else {
            V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL
        }
        return awaitSdk { onSuccess, onFailure ->
            teamService.updateTeamMemberRole(
                teamId,
                teamType(),
                accountIds,
                role,
                V2NIMSuccessCallback { onSuccess(Unit) },
                V2NIMFailureCallback { error ->
                    NIMLog.w(
                        TAG,
                        "updateManagers fail code=${error?.code} desc=${error?.desc}",
                    )
                    onFailure(error)
                },
            )
        }
    }

    /**
     * Modify the group name.
     *
     * SDK side field is `V2NIMUpdateTeamInfoParams.name` (sources jar verified).
     * Only pass name, keep other fields null → SDK will not overwrite the original value.
     */
    suspend fun setTeamName(teamId: String, name: String): Result<Unit> =
        updateInfo(teamId) { params -> params.setName(name) }

    /** Modify group avatar. The SDK's `V2NIMUpdateTeamInfoParams.avatar` has verified the presence of setAvatar.*/
    suspend fun setTeamAvatar(teamId: String, avatarUrl: String): Result<Unit> =
        updateInfo(teamId) { params -> params.setAvatar(avatarUrl) }

    /**
     * Modify group profile.
     *
     * SDK side fields are `V2NIMUpdateTeamInfoParams.intro` (sources jar verified).
     * Only intro is passed, other fields remain null.
     */
    suspend fun setTeamIntro(teamId: String, intro: String): Result<Unit> =
        updateInfo(teamId) { params -> params.setIntro(intro) }

    /**
     * Modify "My nickname in this group".
     *
     * SDK: `updateTeamMemberNick(teamId, teamType, accountId, teamNick, ...)`
     * (verified sources jar:241). Only change yourself, accountId passes the current login account.
     *
     * ⚠️ Passing an empty string means **clear the group nickname** (return to the user nickname), the SDK accepts the empty string,
     * So the empty string is not treated as an error here.
     */
    suspend fun setMyTeamNick(teamId: String, nick: String): Result<Unit> {
        val account = NIMClient.getCurrentAccount()
        if (account.isNullOrBlank()) {
            return Result.failure(TeamSettingException(-1, "not logged in"))
        }
        return awaitSdk { onSuccess, onFailure ->
            teamService.updateTeamMemberNick(
                teamId,
                teamType(),
                account,
                nick,
                V2NIMSuccessCallback {
                    NIMLog.d(TAG, "setMyTeamNick ok team=$teamId")
                    onSuccess(Unit)
                },
                V2NIMFailureCallback { error ->
                    NIMLog.w(TAG, "setMyTeamNick fail code=${error?.code} desc=${error?.desc}")
                    onFailure(error)
                },
            )
        }
    }

    private suspend fun updateInfo(
        teamId: String,
        configure: (V2NIMUpdateTeamInfoParams) -> Unit,
    ): Result<Unit> {
        val params = V2NIMUpdateTeamInfoParams()
        configure(params)
        return awaitSdk { onSuccess, onFailure ->
            teamService.updateTeamInfo(
                teamId,
                teamType(),
                params,
                null, // antispamConfig: Not required when not auditing
                V2NIMSuccessCallback {
                    NIMLog.d(TAG, "updateInfo ok")
                    onSuccess(Unit)
                },
                V2NIMFailureCallback { error ->
                    NIMLog.w(TAG, "updateInfo fail code=${error?.code} desc=${error?.desc}")
                    onFailure(error)
                },
            )
        }
    }

    /** Disband the group (only the group owner). Old project dismissTeam.*/
    suspend fun dismissTeam(teamId: String): Result<Unit> = awaitSdk { onSuccess, onFailure ->
        teamService.dismissTeam(
            teamId,
            teamType(),
            V2NIMSuccessCallback { onSuccess(Unit) },
            V2NIMFailureCallback { error -> onFailure(error) },
        )
    }

    /**
     * Withdraw from the group.
     *
     * The group owner cannot call leaveTeam directly: the SDK will reject "group owner leaving the group". The old project here first transfers the group owner to
     * Pass leave=true to other members; the group will be disbanded when there are no other members. Although the UI of the discussion group only displays "Exit group chat",
     * But the bottom layer still retains the role of group leader, so this path must also be taken.
     */
    suspend fun leaveTeam(teamId: String, isOwner: Boolean): Result<Unit> {
        val type = teamType()
        if (!isOwner) {
            return awaitSdk { onSuccess, onFailure ->
                teamService.leaveTeam(
                    teamId,
                    type,
                    V2NIMSuccessCallback { onSuccess(Unit) },
                    V2NIMFailureCallback { error -> onFailure(error) },
                )
            }
        }

        val members = loadMembers(teamId, type, limit = 2).getOrElse { return Result.failure(it) }
        val currentAccount = currentAccount()
        val successor = members.firstOrNull { it.accountId.orEmpty() != currentAccount }
            ?.accountId
            ?.takeIf { it.isNotBlank() }
        if (successor.isNullOrBlank()) {
            return dismissTeam(teamId)
        }
        return awaitSdk { onSuccess, onFailure ->
            teamService.transferTeamOwner(
                teamId,
                type,
                successor,
                true,
                V2NIMSuccessCallback { onSuccess(Unit) },
                V2NIMFailureCallback { error -> onFailure(error) },
            )
        }
    }

    companion object {
        private const val TAG = "TeamSettingDS"

        /**
         * Group type detection order: high-level groups (most of them) first, then super-large groups.
         *
         * The `V2NIMTeamType` of V2 SDK only has INVALID / NORMAL / SUPER,
         * The V1 discussion group (TEAM) has been removed.
         */
        private val TEAM_TYPE_CANDIDATES = listOf(
            V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL,
            V2NIMTeamType.V2NIM_TEAM_TYPE_SUPER,
            // V1 compatible discussion group (teamType = 0); the old project TeamUtils.isTeamGroup also uses it as a discussion group.
            V2NIMTeamType.V2NIM_TEAM_TYPE_INVALID,
        )

        /** The maximum number of page turns for member pagination to prevent nextToken exceptions from causing an infinite loop.*/
        private const val MAX_MEMBER_PAGES = 10

        /** Check the paging limit and number of entries per page for administrators/candidates by role.*/
        private const val MAX_ROLE_QUERY_PAGES = 100
        private const val ROLE_QUERY_PAGE_SIZE = 100

        fun currentAccount(): String = NIMClient.getCurrentAccount().orEmpty()
    }
}

/**
 * Unified encapsulation of SDK callback → suspend.
 *
 * `onSuccess` / `onFailure` is triggered by the caller in the SDK callback, and is only called once.
 * Use `cont.isActive` to ensure that resume will not be repeated after timeout or recovery.
 */
private suspend fun <T> awaitSdk(
    invoke: (
        onSuccess: (T) -> Unit,
        onFailure: (V2NIMError?) -> Unit,
    ) -> Unit,
): Result<T> = suspendCancellableCoroutine { cont ->
    invoke(
        { value -> if (cont.isActive) cont.resume(Result.success(value)) },
        { error ->
            if (cont.isActive) {
                cont.resume(
                    Result.failure(TeamSettingException(error?.code ?: -1, error?.desc)),
                )
            }
        },
    )
}

class TeamSettingException(val code: Int, message: String?) : Exception(message)
