/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector.multi

import com.netease.nimlib.sdk.v2.conversation.enums.V2NIMConversationType
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * "Recently forwarded" merge rule test.
 *
 * Three behaviors corresponding to the old project `SettingRepo.saveRecentForward`:
 * Remove duplicates, new records first, upper limit 5.
 */
class RecentForwardRulesTest {

    private fun p2p(id: String, time: Long = 0L) =
        RecentForwardEntry(id, V2NIMConversationType.V2NIM_CONVERSATION_TYPE_P2P, time)

    private fun team(id: String, time: Long = 0L) =
        RecentForwardEntry(id, V2NIMConversationType.V2NIM_CONVERSATION_TYPE_TEAM, time)

    @Test
    fun `空存储时直接返回本次记录`() {
        val merged = RecentForwardRules.merge(listOf(p2p("a"), team("g1")), emptyList(), 5)
        assertEquals(listOf("a", "g1"), merged.map { it.sessionId })
    }

    @Test
    fun `本次记录排在已有记录之前`() {
        val merged = RecentForwardRules.merge(
            incoming = listOf(p2p("new")),
            existing = listOf(p2p("old1"), p2p("old2")),
            maxCount = 5,
        )
        assertEquals(listOf("new", "old1", "old2"), merged.map { it.sessionId })
    }

    @Test
    fun `重复会话不会出现两次`() {
        // ⚠️ Key: If the same group is forwarded twice, there can only be one avatar in the horizontal bar.
        // Without deduplication, users will see two identical items.
        val merged = RecentForwardRules.merge(
            incoming = listOf(team("g1")),
            existing = listOf(team("g1"), p2p("a")),
            maxCount = 5,
        )
        assertEquals(2, merged.size)
        assertEquals(1, merged.count { it.sessionId == "g1" })
        //
        assertEquals("g1", merged.first().sessionId)
    }

    @Test
    fun `同 id 不同会话类型视为不同目标`() {
        // P2P's "x" (account x) and TEAM's "x" (group x) are two different sessions.
        // If you delete duplicates by id, one will be deleted by mistake.
        val merged = RecentForwardRules.merge(
            incoming = listOf(team("x")),
            existing = listOf(p2p("x")),
            maxCount = 5,
        )
        assertEquals(2, merged.size)
    }

    @Test
    fun `超过上限时截断到 maxCount`() {
        val existing = (1..5).map { p2p("old$it") }
        val merged = RecentForwardRules.merge(
            incoming = listOf(p2p("new")),
            existing = existing,
            maxCount = 5,
        )
        assertEquals(5, merged.size)
        // The new ones go first, and the oldest ones are squeezed out.
        assertEquals("new", merged.first().sessionId)
        assertEquals("old4", merged.last().sessionId)
    }

    @Test
    fun `本次内部重复也会去重`() {
        val merged = RecentForwardRules.merge(
            incoming = listOf(p2p("same"), p2p("same")),
            existing = emptyList(),
            maxCount = 5,
        )
        assertEquals(1, merged.size)
    }

    @Test
    fun `本次为空时保留已有记录`() {
        val existing = listOf(p2p("a"), p2p("b"))
        val merged = RecentForwardRules.merge(emptyList(), existing, 5)
        assertEquals(listOf("a", "b"), merged.map { it.sessionId })
    }

    @Test
    fun `上限为 1 时只留最新的`() {
        val merged = RecentForwardRules.merge(
            incoming = listOf(p2p("new")),
            existing = listOf(p2p("old")),
            maxCount = 1,
        )
        assertEquals(1, merged.size)
        assertEquals("new", merged.first().sessionId)
    }
}
