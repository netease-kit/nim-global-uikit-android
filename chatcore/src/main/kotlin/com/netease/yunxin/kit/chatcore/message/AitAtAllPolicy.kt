/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.team.V2NIMTeamService
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeam
import com.netease.yunxin.kit.chatcore.log.NIMLog
import org.json.JSONObject

/**
 * Whether "@everyone" is available.
 *
 * ## Judgment basis: **Group configuration**, not my role
 *
 * Align old project `ChatUtils.teamAllowAllMemberAt(V2NIMTeam)` line by line:
 *
 * ```java
 * if (teamInfo == null || TextUtils.isEmpty(teamInfo.getServerExtension())) {
 *     return true; // not configured = allowed
 * }
 * String result = obj.optString(KEY_EXTENSION_AT_ALL, TYPE_EXTENSION_ALLOW_ALL);
 * return TextUtils.equals(result, TYPE_EXTENSION_ALLOW_ALL);
 * ```
 *
 * Constant value (old project `ChatConstants`):
 * - key = `"yxAllowAt"`
 * - ALLOW = `"all"`
 *
 * ## ⚠️ I wrote it wrong before
 *
 * I wrote this judgment as "Group owners/administrators only give it to @everyone" (`role in OWNER/MANAGER`).
 * **That's wrong** - the rule of the old project is "whether the group is allowed", which is determined by the group configuration.
 * It has nothing to do with the role.Ordinary members can also @ everyone in allowed groups.
 *
 * Why it’s easy to get it wrong: `AitManager.canAtAll()` **does** have character judgment,
 * But that's a remnant of the old logic (`showAll || role == OWNER || role == MANAGER`),
 * And `showAll` is calculated from `updateTeamInfo` from the group configuration.
 * In other words: the role judgment is just a "cover-up", what really takes effect is the group configuration.
 *
 * The new project only retains the **group configuration** branch (according to project specifications: the compatibility switch is not retained),
 * Because the group configuration has clearly expressed "allow/disallow".
 *
 * ## Returns true if parsing fails
 *
 * Consistent with old projects: parsing failures should not cause functionality to disappear.
 * At the bottom level, there is also @everyone verification on the server side - even if the client releases it,
 * If the server does not allow it, the message cannot be sent.
 */
object AitAtAllPolicy {

    /** The key to control @Everyone in the group configuration.✅Old project `KEY_EXTENSION_AT_ALL` */
    const val KEY_ALLOW_AT_ALL = "yxAllowAt"

    /** The value of "allow".✅Old project `TYPE_EXTENSION_ALLOW_ALL` */
    const val VALUE_ALLOW_ALL = "all"

    private val teamService: V2NIMTeamService
        get() = NIMClient.getService(V2NIMTeamService::class.java)

    /**
     * Determine whether @everyone is allowed from the group object.
     *
     * @param team group information; null is regarded as "not configured" → allowed
     */
    fun isAllowed(team: V2NIMTeam?): Boolean = isAllowed(team?.serverExtension)

    /**
     * Judging from the `serverExtension` of the group.
     *
     * @param extension group extension field; empty or parsing failed → allowed
     */
    fun isAllowed(extension: String?): Boolean {
        if (extension.isNullOrBlank()) return true
        return runCatching {
            val json = JSONObject(extension)
            val value = json.optString(KEY_ALLOW_AT_ALL, VALUE_ALLOW_ALL)
            value == VALUE_ALLOW_ALL
        }.onFailure {
            NIMLog.w(TAG, "parse team extension failed: ${it.message}")
        }.getOrDefault(true)
    }

    /**
     * Check the group information and judge.
     *
     * ## Why does it return true even if it cannot be found?
     *
     * To check group information, you need to use the SDK (it may fail or time out).If it is because "cannot be found"
     * Just hide @everyone, users will feel that the function is intermittent.
     * It is better to give it out first and have it verified by the server when sending.
     *
     * @param teamId group id
     * @param teamType team type (NORMAL / SUPER), taken from the cache detection capability by the caller
     */
    suspend fun resolve(teamId: String, teamType: V2NIMTeamType?): Boolean {
        if (teamId.isBlank()) return false
        return runCatching {
            // The group type must be passed correctly: SUPER group, use NORMAL to check, it will not be found.
            val type = teamType ?: V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL
            val team = teamService.getTeamInfo(teamId, type)?.data
            isAllowed(team)
        }.onFailure {
            NIMLog.w(TAG, "getTeamInfo failed: ${it.message}")
        }.getOrDefault(true)
    }

    private const val TAG = "AitAtAllPolicy"
}
