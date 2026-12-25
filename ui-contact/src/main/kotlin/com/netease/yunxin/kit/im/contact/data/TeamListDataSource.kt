/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.data

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.team.V2NIMTeamService
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeam
import com.netease.yunxin.kit.im.contact.model.TeamItem
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback

/**
 * Data source for “My Groups”.
 *
 * Uses `getJoinedTeamList` to retrieve groups I joined, including groups I created.
 */
class TeamListDataSource {

    private val teamService: V2NIMTeamService
        get() = NIMClient.getService(V2NIMTeamService::class.java)

    /**
     * Loads groups I joined.
     *
     * @return groups sorted by name
     */
    suspend fun loadJoinedTeams(): Result<List<TeamItem>> {
        // Include both team types (normal + advanced). In the SDK, null means no type limit,
        // but listing them explicitly is clearer and avoids future SDK semantic changes.
        val types = listOf(V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL, V2NIMTeamType.V2NIM_TEAM_TYPE_SUPER)

        val fetch: FetchResult<List<V2NIMTeam>> = suspendCancellableCoroutine { cont ->
            teamService.getJoinedTeamList(
                types,
                V2NIMSuccessCallback { list -> cont.resume(FetchResult.Success(list.orEmpty())) },
                V2NIMFailureCallback { error: V2NIMError? ->
                    cont.resume(FetchResult.Failure(error?.code ?: -1, error?.desc))
                },
            )
        }

        return when (fetch) {
            is FetchResult.Success -> Result.success(
                fetch.value
                    .map { team ->
                        TeamItem(
                            teamId = team.teamId.orEmpty(),
                            // The team name may be empty if none was set at creation; fall back to the team ID.
                            name = team.name.orEmpty().ifBlank { team.teamId.orEmpty() },
                            avatarUrl = team.avatar.orEmpty(),
                            memberCount = team.memberCount,
                            isAdvancedTeam = team.teamType == V2NIMTeamType.V2NIM_TEAM_TYPE_SUPER,
                        )
                    }
                    // Sort by team name (case-insensitive), using teamId as a stable tie-breaker.
                    .sortedWith(
                        compareBy<TeamItem> { it.name.lowercase() }.thenBy { it.teamId },
                    ),
            )

            is FetchResult.Failure -> Result.failure(
                ContactException(fetch.code, fetch.desc),
            )
        }
    }

    /**
     * Checks whether a team is still valid. Call this before opening a team from search results.
     *
     * ## Why this is needed
     *
     * Search results come from the **locally cached** team list. The user may have been removed
     * from the team, or the team may have been disbanded, while the local cache is not yet synced.
     * Opening the chat directly would lead to a page that cannot be opened.
     *
     * The legacy `BaseSearchActivity` first calls `queryTeam(teamId)`,
     * and navigates only when valid team information is returned; otherwise it shows a prompt
     * and removes the result after the user confirms.
     *
     * ## ⚠️ The team type must be NORMAL
     *
     * The legacy `TeamProvider.getTeamInfo` hardcodes
     * `V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL`。
     * Passing SUPER the first time caused **neither callback to fire**, leaving the coroutine suspended —
     * the team tap appeared to do nothing and produced no error.
     *
     * ## Timeout protection
     *
     * Even if the SDK callback fails, the user must not get stuck. `withTimeoutOrNull`
     * provides a fallback: a timeout is treated as invalid and produces a prompt instead of silently doing nothing.
     *
     * @return true if the team is still valid and can be opened
     */
    suspend fun isTeamValid(teamId: String): Boolean {
        if (teamId.isBlank()) return false

        return withTimeoutOrNull(VALIDATE_TIMEOUT_MS) {
            val result: V2NIMTeam? = suspendCancellableCoroutine { cont ->
                teamService.getTeamInfo(
                    teamId,
                    V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL,
                    object : V2NIMSuccessCallback<V2NIMTeam> {
                        override fun onSuccess(data: V2NIMTeam?) {
                            if (cont.isActive) cont.resume(data)
                        }
                    },
                    object : V2NIMFailureCallback {
                        override fun onFailure(error: V2NIMError?) {
                            if (cont.isActive) cont.resume(null)
                        }
                    },
                )
            }
            // A non-null object with a non-empty teamId means the team exists and I am still a member.
            result != null && !result.teamId.isNullOrBlank()
        } ?: false
    }

    private companion object {
        /** Validation timeout; treat expiration as invalid to prevent the UI from getting stuck. */
        const val VALIDATE_TIMEOUT_MS = 5_000L
    }
}
