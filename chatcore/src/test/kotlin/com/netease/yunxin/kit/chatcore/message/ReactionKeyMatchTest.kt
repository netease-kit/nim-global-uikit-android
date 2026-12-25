package com.netease.yunxin.kit.chatcore.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Key matching rules for emoticon query results.
 *
 * ## Why must it be crucified?
 *
 * 2026-12-11 One of the root causes of the online problem "All emoticon replies disappear after restarting the APP":
 * The new project only writes `map[serverId]`, but the SDK may actually use clientId as the key.
 * The old project `ChatBaseViewModel.findQuickComments` is a triple match.
 *
 * If this rule is wrong, it will not crash, it will just "the expression comes and goes" - the most difficult type of bug to check.
 */
class ReactionKeyMatchTest {

    private val clientId = "cli-1"
    private val serverId = "srv-1"

    @Test
    fun `SDK 用 clientId 做 key 时能命中`() {
        val map = mapOf(clientId to listOf("comment-a"))
        assertEquals(
            "这是重启后表情丢失的直接场景：之前只查 serverId 会返回 null",
            listOf("comment-a"),
            ReactionKeyMatch.byKeys(map, clientId, serverId),
        )
    }

    @Test
    fun `SDK 用 serverId 做 key 时能命中`() {
        val map = mapOf(serverId to listOf("comment-b"))
        assertEquals(
            listOf("comment-b"),
            ReactionKeyMatch.byKeys(map, clientId, serverId),
        )
    }

    @Test
    fun `两个 key 都有时优先 clientId`() {
        val map = mapOf(
            clientId to listOf("by-client"),
            serverId to listOf("by-server"),
        )
        assertEquals(
            "与老工程一致：先 get(clientId)，再 get(serverId)",
            listOf("by-client"),
            ReactionKeyMatch.byKeys(map, clientId, serverId),
        )
    }

    @Test
    fun `都没命中返回 null 让调用方走 refer 兜底`() {
        val map = mapOf("other" to listOf("x"))
        assertNull(ReactionKeyMatch.byKeys(map, clientId, serverId))
    }

    @Test
    fun `空 map 返回 null`() {
        assertNull(ReactionKeyMatch.byKeys(emptyMap<String, List<String>>(), clientId, serverId))
    }

    @Test
    fun `serverId 为空时只用 clientId 查`() {
        val map = mapOf(clientId to listOf("c"))
        assertEquals(listOf("c"), ReactionKeyMatch.byKeys(map, clientId, ""))
    }

    @Test
    fun `clientId 为空时只用 serverId 查`() {
        val map = mapOf(serverId to listOf("s"))
        assertEquals(listOf("s"), ReactionKeyMatch.byKeys(map, "", serverId))
    }

    @Test
    fun `两个 id 都为空时返回 null`() {
        val map = mapOf("" to listOf("empty-key"))
        assertNull(
            "空 key 不该命中任何消息",
            ReactionKeyMatch.byKeys(map, "", ""),
        )
    }
}
