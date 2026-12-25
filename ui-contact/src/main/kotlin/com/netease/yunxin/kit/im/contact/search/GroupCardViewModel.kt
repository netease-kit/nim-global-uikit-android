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
import com.netease.nimlib.sdk.v2.team.V2NIMTeamService
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeam
import com.netease.yunxin.kit.chatcore.log.NIMLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Group business card page status.
 *
 * ## Why are buttons in four states instead of two states?
 *
 * User 2026-12-09 decision: "Already in the group → the button changes to enter the group chat."
 * But there is still an intermediate state **The application has been submitted and is waiting for approval** - at this time the button should be disabled and display "Application Sent".
 * Otherwise the user will apply repeatedly.
 */
sealed interface GroupCardState {

    data object Loading : GroupCardState

    data class Failed(val message: String?) : GroupCardState

    data class Content(
        val teamId: String,
        val name: String,
        val avatarUrl: String,
        val intro: String,
        val memberCount: Int,
        /** Whether you are already in the group (deciding whether the button is "Enter group chat" or "Apply to join") */
        val joined: Boolean,
        /** Whether the application has been submitted (button disabled to prevent repeated submission) */
        val applied: Boolean = false,
        /** Application request in progress */
        val applying: Boolean = false,
        /**
         * Whether the result of this application requires the consent of the other party/administrator.
         *
         * 2026-12-23 User confirmation: After initiating the application to join the group,
         * - No consent from the other party is required (join the group directly) → Directly enter the group chat page
         * - The other party's consent is required → A successful application prompt will be displayed and the application will stay on the current page (no jump)
         */
        val needApproval: Boolean = false,
    ) : GroupCardState
}

/**
 * Group Business Card ViewModel.
 *
 * ## Which fields to display (user 2026-12-09 decision)
 *
 * Keep the "Group Introduction" and the rest is consistent with the information at the top of the group settings homepage:
 * Group avatar / group name / introduction / group number / number of members.
 *
 * ## Are you already in the group?
 *
     * Use `getTeamMemberListByIds(teamId, type, [self])` to determine:
 * You can find yourself = you are already in the group.
 *
 * This query may not be successful (the SDK may report an error when you are not in the group).
 * Therefore, failure is handled as "Not in the group", so that users can see "Apply to join" instead of a blank button.
 */
class GroupCardViewModel(
    private val teamId: String,
    private val dataSource: IdSearchDataSource = IdSearchDataSource(),
) : ViewModel() {

    private val _state = MutableStateFlow<GroupCardState>(GroupCardState.Loading)
    val state: StateFlow<GroupCardState> = _state.asStateFlow()

    private val teamService: V2NIMTeamService
        get() = NIMClient.getService(V2NIMTeamService::class.java)

    /**
     * The type of group detected when loading.
     *
     * The application must be submitted with the correct type, and [fetchTeam] has already tried the correct one.
     * Cache it to avoid secondary detection (and avoid write operation retries).
     */
    private var resolvedTeamType: V2NIMTeamType? = null

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = GroupCardState.Loading
            val team = fetchTeam()
            if (team == null) {
                _state.value = GroupCardState.Failed(null)
                return@launch
            }
            _state.value = GroupCardState.Content(
                teamId = team.teamId.orEmpty(),
                name = team.name.orEmpty(),
                avatarUrl = team.avatar.orEmpty(),
                intro = team.intro.orEmpty(),
                memberCount = team.memberCount,
                joined = isJoined(),
            )
        }
    }

    /** Apply to join. Do not resubmit when you are already in the group/have applied/are applying. */
    fun applyJoin() {
        val content = _state.value as? GroupCardState.Content ?: return
        if (content.joined || content.applied || content.applying) return

        viewModelScope.launch {
            _state.value = content.copy(applying = true)
            val joinedDirectly = applyJoinInternal()
            val latest = _state.value as? GroupCardState.Content ?: return@launch
            _state.value = when (joinedDirectly) {
                null -> latest.copy(applying = false)
                true -> latest.copy(
                    applying = false,
                    applied = true,
                    joined = true,
                    needApproval = false,
                )
                false -> latest.copy(applying = false, applied = true, needApproval = true)
            }
        }
    }

    // ──────────────────────── Internal ────────────────────────

    private suspend fun fetchTeam(): V2NIMTeam? {
        // Check the local library first, and then go to the cloud to find out (the semantics of TeamRepo.getTeamInfo in the old project:
        // If there is none locally, use the SDK asynchronous callback to ask the server; when a new group has just been created and the local area has not yet been synchronized.
        // If you only check locally, you will get null, and the group business card will directly show that it failed to load).
        for (type in TEAM_TYPES) {
            val result = awaitSdk<V2NIMTeam> { onSuccess, onFailure ->
                teamService.getTeamInfo(
                    teamId,
                    type,
                    V2NIMSuccessCallback { team ->
                        if (team != null) onSuccess(team) else onFailure(null)
                    },
                    V2NIMFailureCallback { error -> onFailure(error) },
                )
            }
            result.getOrNull()?.let {
                resolvedTeamType = type
                return it
            }
        }
        for (type in TEAM_TYPES) {
            val result = awaitSdk<V2NIMTeam> { onSuccess, onFailure ->
                teamService.getTeamInfoFromCloud(
                    teamId,
                    type,
                    V2NIMSuccessCallback { team ->
                        if (team != null) onSuccess(team) else onFailure(null)
                    },
                    V2NIMFailureCallback { error -> onFailure(error) },
                )
            }
            result.getOrNull()?.let {
                resolvedTeamType = type
                return it
            }
        }
        return null
    }

    /**
     * Are you already in the group?
     *
     * ⚠️ Same caliber as [IdSearchDataSource.isJoinedTeam]: use `getJoinedTeamList` (list of groups I joined)
     * Judgment, no need to `getTeamMemberListByIds` - the local member cache may still remain after leaving the group,
     * It will be misjudged as "already in the group", causing the business card page to not provide the "Apply to Join" button (user feedback 2026-12-23).
     */
    private suspend fun isJoined(): Boolean {
        val result = awaitSdk<List<V2NIMTeam>> { onSuccess, onFailure ->
            teamService.getJoinedTeamList(
                TEAM_TYPES,
                V2NIMSuccessCallback { list -> onSuccess(list.orEmpty()) },
                V2NIMFailureCallback { error -> onFailure(error) },
            )
        }
        return result.getOrNull()?.any { it.teamId == teamId } == true
    }

    /**
     * Submit an application to join the group.
     *
     * ⚠️ **Do not retry between group types**: `applyJoinTeam` is a write operation,
     * Guessing the wrong type will result in failure, but it is also possible that the submission is successful the first time.
     * Just callback exception. Retrying will result in a duplicate application. So just try it once.
     *
     * The group type can be determined by the result that [IdSearchDataSource] has already detected——
     * If the page can be loaded, it means the type is correct.
     *
     * @return `null` failed to submit; `true` joined the group directly without the other party’s consent;
     *   `false` has submitted the application but needs the approval of the other party/administrator
     */
    private suspend fun applyJoinInternal(): Boolean? {
        val type = resolvedTeamType ?: return null
        val result = awaitSdk<V2NIMTeam> { onSuccess, onFailure ->
            teamService.applyJoinTeam(
                teamId,
                type,
                // postscript Leave blank: Applying for postscript requires additional UI input, which will not be done in this issue.
                "",
                V2NIMSuccessCallback { team ->
                    if (team != null) onSuccess(team) else onFailure(null)
                },
                V2NIMFailureCallback { error -> onFailure(error) },
            )
        }
        val team = result.getOrNull()
        if (team == null) {
            NIMLog.d(TAG, "applyJoin team=$teamId type=$type failed")
            return null
        }
        // Align old project `TeamProfileViewModel.applyJoinTeam`:
        // `data.isValidTeam()` → Enter the group chat directly; otherwise, an application has been submitted and the other party’s consent is required.
        val joinedDirectly = team.isValidTeam
        NIMLog.d(TAG, "applyJoin team=$teamId type=$type joinedDirectly=$joinedDirectly")
        return joinedDirectly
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
        const val TAG = "GroupCardVM"
        const val TIMEOUT_MS = 8_000L
        val TEAM_TYPES = listOf(
            V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL,
            V2NIMTeamType.V2NIM_TEAM_TYPE_SUPER,
        )
    }
}
