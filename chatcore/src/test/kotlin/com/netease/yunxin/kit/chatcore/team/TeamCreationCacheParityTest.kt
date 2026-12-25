/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.team

import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamMemberRole
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeamMember
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Regression testing of group data and member cache after group establishment (2026-12-18 "Display ID after group establishment" fix).
 *
 * Corresponding user feedback: After successfully creating a group and entering the chat page, the titlebar displays teamId, and group notification members display accountId.
 * This batch of tests nails the shared cache invariants of the repair dependencies and does not depend on the real machine/SDK:
 *
 * 1. [NIMTeamMemberCache.applyCloudTeamInfo] is created successfully, and the group name/avatar is not lost before acquiring the chat page;
 * 2. The pre-written members that are successfully created [NIMTeamMemberCache.putMembers] will be turned positive when acquired;
 * 3. Cache cross-group isolation: pre-written data/members of group A cannot be transferred to group B;
 * 4. After clear / release, the pre-written data will be cleared together and will not remain until the next group establishment.
 */
class TeamCreationCacheParityTest {

    @Before
    fun setUp() {
        NIMTeamMemberCache.clear()
    }

    @After
    fun tearDown() {
        NIMTeamMemberCache.clear()
    }

    @Test
    fun `建群前写入群资料 acquire 时即成为当前群资料`() {
        NIMTeamMemberCache.applyCloudTeamInfo(
            teamId = "teamNew",
            title = "New Group",
            avatar = "https://avatar/new.png",
            memberCount = 3,
        )

        // The chat page has not yet been entered: the scope cannot be created in advance, but the hint must still be retained for subsequent acquire use.
        assertNull("未进入聊天页时不应提前建立缓存", NIMTeamMemberCache.currentTeamId())

        NIMTeamMemberCache.acquire("teamNew")

        val snapshot = NIMTeamMemberCache.currentTeamInfo("teamNew")
        assertNotNull("acquire 后群资料应立即可用", snapshot)
        assertEquals("New Group", snapshot?.name)
        assertEquals("https://avatar/new.png", snapshot?.avatar)
        assertEquals(3, snapshot?.memberCount)
        assertTrue("teamInfo 流同时应发出同一份群资料", NIMTeamMemberCache.teamInfo.value?.teamId == "teamNew")
    }

    @Test
    fun `建群后预写成员 acquire 时转正并且可被 membersOf 读到`() {
        NIMTeamMemberCache.applyCloudTeamInfo(
            teamId = "teamNew",
            title = "New Group",
            avatar = "https://avatar/new.png",
            memberCount = 2,
        )
        NIMTeamMemberCache.putMembers(
            "teamNew",
            listOf(fakeMember("teamNew", "u1", "Alice"), fakeMember("teamNew", "u2", "Bob")),
        )

        NIMTeamMemberCache.acquire("teamNew")

        val hit = NIMTeamMemberCache.membersOf("teamNew", listOf("u1", "u2"))
        assertEquals("预写成员应转正到当前群缓存", 2, hit.size)
        assertEquals("Alice", hit["u1"]?.teamNick)
        assertEquals("Bob", hit["u2"]?.teamNick)
        assertEquals(2, NIMTeamMemberCache.allMembers("teamNew").size)
    }

    @Test
    fun `预写资料不会串到另一个群`() {
        NIMTeamMemberCache.applyCloudTeamInfo(
            teamId = "teamNew",
            title = "New Group",
            avatar = "https://avatar/new.png",
            memberCount = 3,
        )
        NIMTeamMemberCache.putMembers("teamNew", listOf(fakeMember("teamNew", "u1", "Alice")))

        NIMTeamMemberCache.acquire("teamOther")

        assertNull("预写的是 teamNew，不应出现在 teamOther", NIMTeamMemberCache.currentTeamInfo("teamOther"))
        assertTrue("预写成员不应出现在 teamOther", NIMTeamMemberCache.allMembers("teamOther").isEmpty())
        assertTrue(NIMTeamMemberCache.membersOf("teamOther", listOf("u1")).isEmpty())
    }

    @Test
    fun `release 清空后 下次 acquire 不会残留上一次预写数据`() {
        NIMTeamMemberCache.applyCloudTeamInfo(
            teamId = "teamNew",
            title = "New Group",
            avatar = "https://avatar/new.png",
            memberCount = 3,
        )
        NIMTeamMemberCache.putMembers("teamNew", listOf(fakeMember("teamNew", "u1", "Alice")))
        NIMTeamMemberCache.acquire("teamNew")
        NIMTeamMemberCache.release("teamNew")

        // Re-enter the same group: the pre-written data/members of the previous session have been cleared during release
        NIMTeamMemberCache.acquire("teamNew")

        assertNull("release 后不应保留上一轮预写的群资料", NIMTeamMemberCache.currentTeamInfo("teamNew"))
        assertTrue("release 后不应保留上一轮预写的成员", NIMTeamMemberCache.allMembers("teamNew").isEmpty())
    }

    @Test
    fun `已有 scope 时写入群资料直接更新当前 teamInfo`() {
        NIMTeamMemberCache.acquire("teamLive")

        NIMTeamMemberCache.applyCloudTeamInfo(
            teamId = "teamLive",
            title = "Live Group",
            avatar = "https://avatar/live.png",
            memberCount = 4,
        )

        val snapshot = NIMTeamMemberCache.currentTeamInfo("teamLive")
        assertEquals("Live Group", snapshot?.name)
        assertEquals("https://avatar/live.png", snapshot?.avatar)
        assertEquals(4, snapshot?.memberCount)
    }

    @Test
    fun `写入已缓存的另一群不会污染当前群`() {
        NIMTeamMemberCache.acquire("teamA")
        NIMTeamMemberCache.applyCloudTeamInfo(
            teamId = "teamA",
            title = "Group A",
            avatar = "https://avatar/a.png",
            memberCount = 2,
        )

        NIMTeamMemberCache.applyCloudTeamInfo(
            teamId = "teamB",
            title = "Group B",
            avatar = "https://avatar/b.png",
            memberCount = 5,
        )

        val current = NIMTeamMemberCache.currentTeamInfo("teamA")
        assertEquals("当前群仍是 teamA 的资料", "Group A", current?.name)
        assertNull("teamB 的资料不应写进当前群", NIMTeamMemberCache.teamInfo.value?.takeIf { it.teamId == "teamB" })
    }

    private fun fakeMember(teamId: String, accountId: String, nick: String): V2NIMTeamMember =
        object : V2NIMTeamMember {
            override fun getTeamId(): String = teamId
            override fun getTeamType(): V2NIMTeamType = V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL
            override fun getAccountId(): String = accountId
            override fun getMemberRole(): V2NIMTeamMemberRole =
                V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL
            override fun getTeamNick(): String = nick
            override fun getServerExtension(): String? = null
            override fun getJoinTime(): Long = 0
            override fun getUpdateTime(): Long = 0
            override fun getInvitorAccountId(): String? = null
            override fun isInTeam(): Boolean = true
            override fun isChatBanned(): Boolean = false
            override fun getFollowAccountIds(): List<String> = emptyList()
        }
}
