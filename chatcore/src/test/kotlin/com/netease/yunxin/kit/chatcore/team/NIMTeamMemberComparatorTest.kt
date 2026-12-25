/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.team

import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamMemberRole
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeamMember
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Behavioral testing of [NIMTeamMemberComparator].
 *
 * ## Why do we need to test this?
 *
 * The sorting rules come from the old project `TeamUtils.teamManagerComparator()`, but the
 * `compareRoles` The bottom branch `else return 1` does not satisfy the **antisymmetry** of Comparator.
 * We switched to an explicit weight table, and we must use tests to nail down the properties of "antisymmetry/transmission/idempotence".
 * Otherwise, once the error is corrected, ghost problems such as "sometimes the same person is at the front and sometimes at the back" will appear in the list.
 */
class NIMTeamMemberComparatorTest {

    private fun member(
        accountId: String,
        role: V2NIMTeamMemberRole,
        joinTime: Long,
    ): V2NIMTeamMember = FakeTeamMember(accountId, role, joinTime)

    // ──────────────────────── Main Rules ────────────────────────

    @Test
    fun `群主排在最前 即使管理员更早入群`() {
        val owner = member("owner", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_OWNER, joinTime = 9999)
        val manager = member("mgr", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER, joinTime = 1)

        val sorted = listOf(manager, owner).sortedWith(NIMTeamMemberComparator)

        assertEquals(listOf("owner", "mgr"), sorted.map { it.accountId })
    }

    @Test
    fun `管理员排在普通成员之前 即使普通成员更早入群`() {
        val manager = member("mgr", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER, joinTime = 9999)
        val normal = member("user", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL, joinTime = 1)

        val sorted = listOf(normal, manager).sortedWith(NIMTeamMemberComparator)

        assertEquals(listOf("mgr", "user"), sorted.map { it.accountId })
    }

    @Test
    fun `同角色按 joinTime 升序 早入群在前`() {
        val a = member("a", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL, joinTime = 300)
        val b = member("b", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL, joinTime = 100)
        val c = member("c", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL, joinTime = 200)

        val sorted = listOf(a, b, c).sortedWith(NIMTeamMemberComparator)

        assertEquals(listOf("b", "c", "a"), sorted.map { it.accountId })
    }

    @Test
    fun `完整三段排序 群主 - 管理员们 - 普通成员们`() {
        val list = listOf(
            member("u3", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL, joinTime = 30),
            member("m2", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER, joinTime = 20),
            member("u1", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL, joinTime = 10),
            member("owner", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_OWNER, joinTime = 99),
            member("m1", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER, joinTime = 5),
        )

        val sorted = list.sortedWith(NIMTeamMemberComparator)

        assertEquals(
            listOf("owner", "m1", "m2", "u1", "u3"),
            sorted.map { it.accountId },
        )
    }

    // ───────────────────────── Invariants ────────────────────────

    @Test
    fun `反对称性 任意两人交换顺序结果相反`() {
        val all = listOf(
            member("owner", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_OWNER, 3),
            member("m1", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER, 2),
            member("m2", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER, 1),
            member("u1", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL, 5),
            member("u2", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL, 4),
        )

        for (a in all) {
            for (b in all) {
                val ab = NIMTeamMemberComparator.compare(a, b)
                val ba = NIMTeamMemberComparator.compare(b, a)
                assertEquals(
                    "违反反对称性: ${a.accountId} vs ${b.accountId}",
                    -ab.sign(),
                    ba.sign(),
                )
            }
        }
    }

    @Test
    fun `自反性 自己和自己比较永远为 0`() {
        val m = member("a", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL, 1)
        assertEquals(0, NIMTeamMemberComparator.compare(m, m))
    }

    @Test
    fun `null 元素排最后 不抛异常`() {
        val m = member("a", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL, 1)
        assertEquals(1, NIMTeamMemberComparator.compare(null, m))
        assertEquals(-1, NIMTeamMemberComparator.compare(m, null))
        assertEquals(0, NIMTeamMemberComparator.compare(null, null))
    }

    // ───────────────────── Character weight (explicit table)─────────────────────

    @Test
    fun `角色权重 群主0 管理员1 普通2`() {
        assertEquals(
            0,
            NIMTeamMemberComparator.roleWeight(
                member("x", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_OWNER, 0),
            ),
        )
        assertEquals(
            1,
            NIMTeamMemberComparator.roleWeight(
                member("x", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER, 0),
            ),
        )
        assertEquals(
            2,
            NIMTeamMemberComparator.roleWeight(
                member("x", V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL, 0),
            ),
        )
    }

    private fun Int.sign(): Int = when {
        this < 0 -> -1
        this > 0 -> 1
        else -> 0
    }

    /** The smallest available fake implementation of [V2NIMTeamMember], only fills in the fields used for sorting. */
    private class FakeTeamMember(
        private val id: String,
        private val role: V2NIMTeamMemberRole,
        private val joined: Long,
    ) : V2NIMTeamMember {
        override fun getTeamId(): String = "team1"

        override fun getTeamType(): V2NIMTeamType = V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL

        override fun getAccountId(): String = id

        override fun getMemberRole(): V2NIMTeamMemberRole = role

        override fun getTeamNick(): String? = null

        override fun getServerExtension(): String? = null

        override fun getJoinTime(): Long = joined

        override fun getUpdateTime(): Long = 0

        override fun getInvitorAccountId(): String? = null

        override fun isInTeam(): Boolean = true

        override fun isChatBanned(): Boolean = false

        override fun getFollowAccountIds(): List<String> = emptyList()
    }
}
