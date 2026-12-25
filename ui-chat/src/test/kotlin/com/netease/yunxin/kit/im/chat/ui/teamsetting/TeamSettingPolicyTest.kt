/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teamsetting

import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamChatBannedMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Group settings visibility policy single test。
 *
 * Rules come from old projects `BaseTeamSettingActivity` / `TeamUtils.isTeamGroup`：
 * - discussion group：serverExtension Contains im_ui_kit_group or teamType == INVALID；
 * - Senior group：Group owner/Administrator/Ordinary members are shown and hidden according to blocks；
 * - Group bans are only for senior group owners。
 */
class TeamSettingPolicyTest {

    @Test
    fun `缺失或异常扩展默认允许所有人`() {
        assertEquals(AtAllMode.ALL, resolveAtAllMode(null))
        assertEquals(AtAllMode.ALL, resolveAtAllMode("{}"))
        assertEquals(AtAllMode.ALL, resolveAtAllMode("not-json"))
    }

    @Test
    fun `yxAllowAt manager 解析为仅群主和管理员`() {
        assertEquals(
            AtAllMode.OWNER_AND_MANAGER,
            resolveAtAllMode("{\"yxAllowAt\":\"manager\",\"other\":\"keep\"}"),
        )
        assertEquals(AtAllMode.ALL, resolveAtAllMode("{\"yxAllowAt\":\"all\"}"))
    }

    // ───────── Discussion group judgment ─────────

    @Test
    fun `serverExtension 带 im_ui_kit_group 的 NORMAL 群是讨论组`() {
        assertTrue(
            isDiscussionTeam(
                V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL,
                """{"im_ui_kit_group":true}""",
            ),
        )
    }

    @Test
    fun `INVALID teamType 是讨论组`() {
        assertTrue(isDiscussionTeam(V2NIMTeamType.V2NIM_TEAM_TYPE_INVALID, null))
    }

    @Test
    fun `没有标签的 NORMAL 与 SUPER 是高级群`() {
        assertFalse(isDiscussionTeam(V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL, null))
        assertFalse(isDiscussionTeam(V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL, "{}"))
        assertFalse(isDiscussionTeam(V2NIMTeamType.V2NIM_TEAM_TYPE_SUPER, null))
    }

    // ───────── discussion group：Group information + Members + Setting + leave ─────────

    @Test
    fun `讨论组保留群信息和成员但隐藏我的设置权限且群主也不解散`() {
        for (role in MemberRole.values()) {
            val sections = teamSettingSections(isDiscussionGroup = true, role = role)
            assertTrue("$role hero", sections.showHero)
            assertTrue("$role members", sections.showMembers)
            assertFalse("$role mySetting", sections.showMySetting)
            assertFalse("$role permission", sections.showPermission)
            assertFalse("$role canDisband", sections.canDisband)
        }
    }

    // ───────── Senior group：All currently displayed ─────────

    @Test
    fun `高级群三个角色都展示群信息和成员和我的设置`() {
        for (role in MemberRole.values()) {
            val sections = teamSettingSections(isDiscussionGroup = false, role = role)
            assertTrue("$role hero", sections.showHero)
            assertTrue("$role members", sections.showMembers)
            assertTrue("$role mySetting", sections.showMySetting)
        }
    }

    @Test
    fun `高级群 Permission 只给群主与管理员`() {
        assertTrue(teamSettingSections(false, MemberRole.OWNER).showPermission)
        assertTrue(teamSettingSections(false, MemberRole.MANAGER).showPermission)
        assertFalse(teamSettingSections(false, MemberRole.NORMAL).showPermission)
    }

    @Test
    fun `高级群只有群主看到解散`() {
        assertTrue(teamSettingSections(false, MemberRole.OWNER).canDisband)
        assertFalse(teamSettingSections(false, MemberRole.MANAGER).canDisband)
        assertFalse(teamSettingSections(false, MemberRole.NORMAL).canDisband)
    }

    // ───────── Group ban / Administrator ─────────

    @Test
    fun `群禁言只给高级群群主`() {
        assertTrue(canToggleGroupMute(isDiscussionGroup = false, role = MemberRole.OWNER))
        assertFalse(canToggleGroupMute(isDiscussionGroup = false, role = MemberRole.MANAGER))
        assertFalse(canToggleGroupMute(isDiscussionGroup = false, role = MemberRole.NORMAL))
        assertFalse(canToggleGroupMute(isDiscussionGroup = true, role = MemberRole.OWNER))
    }

    @Test
    fun `Administrator 只有群主可见`() {
        assertTrue(canOpenAdministratorList(MemberRole.OWNER))
        assertFalse(canOpenAdministratorList(MemberRole.MANAGER))
        assertFalse(canOpenAdministratorList(MemberRole.NORMAL))
    }

    @Test
    fun `群禁言按非 UNBAN 即开启 与老工程一致`() {
        assertFalse(isChatBanned(null))
        assertFalse(isChatBanned(V2NIMTeamChatBannedMode.V2NIM_TEAM_CHAT_BANNED_MODE_UNBAN))
        assertTrue(isChatBanned(V2NIMTeamChatBannedMode.V2NIM_TEAM_CHAT_BANNED_MODE_BANNED_NORMAL))
        assertTrue(isChatBanned(V2NIMTeamChatBannedMode.V2NIM_TEAM_CHAT_BANNED_MODE_BANNED_ALL))
    }

    @Test
    fun `可见性矩阵四个组合齐全`() {
        val cases = listOf(
            Triple(false, MemberRole.OWNER, TeamSettingSections(true, true, true, true, true)),
            Triple(false, MemberRole.MANAGER, TeamSettingSections(true, true, true, true, false)),
            Triple(false, MemberRole.NORMAL, TeamSettingSections(true, true, true, false, false)),
            Triple(true, MemberRole.OWNER, TeamSettingSections(true, true, false, false, false)),
        )
        for ((discussion, role, expected) in cases) {
            assertEquals(expected, teamSettingSections(discussion, role))
        }
    }
}
