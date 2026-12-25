/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamMemberRole
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeamMember
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Behavioral testing of [SenderResolver.mergeTeamNicks].
 *
 * ## Why is this piece of logic worth testing separately?
 *
 * After the group chat page accesses the group member cache, the group nickname has three sources:
 * Cache hits, SDK retrieval, and "neither side".
 * Wrong merging order will result in **Someone is clearly in the group but their account number is displayed**.
 * And it only reappears under the boundary of "cache partial hit" - it is difficult to find manually.
 */
class SenderResolverMergeTest {

    private fun member(accountId: String, nick: String?): V2NIMTeamMember =
        FakeMember(accountId, nick)

    // ───────────────── Priority ──────────────────

    @Test
    fun `回源结果优先于缓存`() {
        val cached = mapOf("a" to member("a", "缓存昵称"))
        val fromSdk = mapOf("a" to "SDK昵称")

        val merged = SenderResolver.mergeTeamNicks(cached, fromSdk, listOf("a"))

        assertEquals("SDK昵称", merged["a"])
    }

    @Test
    fun `缓存命中且没有回源时用缓存`() {
        val cached = mapOf("a" to member("a", "缓存昵称"))

        val merged = SenderResolver.mergeTeamNicks(cached, emptyMap(), listOf("a"))

        assertEquals("缓存昵称", merged["a"])
    }

    @Test
    fun `回源给空串时退回缓存昵称`() {
        // The SDK may return members but teamNick is empty. At this time, the existing nicknames in the cache cannot be discarded.
        val cached = mapOf("a" to member("a", "缓存昵称"))
        val fromSdk = mapOf("a" to "")

        val merged = SenderResolver.mergeTeamNicks(cached, fromSdk, listOf("a"))

        assertEquals("缓存昵称", merged["a"])
    }

    @Test
    fun `缓存昵称为空时不产生条目`() {
        val cached = mapOf("a" to member("a", null))

        val merged = SenderResolver.mergeTeamNicks(cached, emptyMap(), listOf("a"))

        assertTrue(merged.isEmpty())
    }

    @Test
    fun `两边都没有时不产生条目 由调用方兜底成账号`() {
        val merged = SenderResolver.mergeTeamNicks(emptyMap(), emptyMap(), listOf("a"))
        assertTrue(merged.isEmpty())
    }

    // ──────────────── Scope ─────────────────

    @Test
    fun `只输出请求范围内的账号`() {
        val cached = mapOf(
            "a" to member("a", "A"),
            "b" to member("b", "B"),
        )

        val merged = SenderResolver.mergeTeamNicks(cached, emptyMap(), listOf("a"))

        assertEquals(setOf("a"), merged.keys)
    }

    @Test
    fun `部分命中 部分回源 混合正确`() {
        // a is in the cache; b is not in the cache and is filled in by the SDK; c is missing on both sides.
        val cached = mapOf("a" to member("a", "缓存A"))
        val fromSdk = mapOf("b" to "SDK-B")

        val merged = SenderResolver.mergeTeamNicks(cached, fromSdk, listOf("a", "b", "c"))

        assertEquals("缓存A", merged["a"])
        assertEquals("SDK-B", merged["b"])
        assertEquals(null, merged["c"])
        assertEquals(2, merged.size)
    }

    @Test
    fun `空账号列表返回空 不抛异常`() {
        val merged = SenderResolver.mergeTeamNicks(
            mapOf("a" to member("a", "A")),
            mapOf("a" to "SDK"),
            emptyList(),
        )
        assertTrue(merged.isEmpty())
    }

    /** Minimal [V2NIMTeamMember] Fake implementation, only fills in the fields used by the merge logic. */
    private class FakeMember(
        private val id: String,
        private val nick: String?,
    ) : V2NIMTeamMember {
        override fun getTeamId(): String = "team1"

        override fun getTeamType(): V2NIMTeamType = V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL

        override fun getAccountId(): String = id

        override fun getMemberRole(): V2NIMTeamMemberRole =
            V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL

        override fun getTeamNick(): String? = nick

        override fun getServerExtension(): String? = null

        override fun getJoinTime(): Long = 0

        override fun getUpdateTime(): Long = 0

        override fun getInvitorAccountId(): String? = null

        override fun isInTeam(): Boolean = true

        override fun isChatBanned(): Boolean = false

        override fun getFollowAccountIds(): List<String> = emptyList()
    }
}
