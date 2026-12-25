package com.netease.yunxin.kit.chatcore.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReactionLedgerTest {
    private val refer = ReactionMessageRefer(clientId = "m1", serverId = "s1")

    private fun raw(
        index: Long,
        operator: String = "u1",
        extension: String? = UnicodeEmojiCatalog.SERVER_EXTENSION,
        time: Long = 1L,
    ) = RawReactionContribution(
        messageRefer = refer,
        operatorId = operator,
        rawIndex = index,
        serverExtension = extension,
        createTime = time,
        accountId = "account",
        visitId = "visit",
        queryGeneration = 1L,
    )

    @Test
    fun `known wire id resolves to Unicode entry`() {
        val result = ReactionResolver.resolve(raw(1L))
        assertTrue(result is ReactionResolution.Known)
        assertEquals("💯", (result as ReactionResolution.Known).entry.unicode)
    }

    @Test
    fun `unknown extension stays unknown with raw identity`() {
        val contribution = raw(1L, extension = null)
        val result = ReactionResolver.resolve(contribution)
        assertTrue(result is ReactionResolution.Unknown)
        assertEquals(contribution.rawKey, (result as ReactionResolution.Unknown).raw.rawKey)
        assertEquals(UnknownReason.UNKNOWN_EXTENSION, result.reason)
    }

    @Test
    fun `unknown wire id is not guessed as another Unicode`() {
        val contribution = raw(113L)
        val result = ReactionResolver.resolve(contribution)
        assertTrue(result is ReactionResolution.Unknown)
        assertEquals(UnknownReason.UNKNOWN_WIRE_ID, (result as ReactionResolution.Unknown).reason)
    }

    @Test
    fun `known reaction keeps raw contributions and deduplicates operators`() {
        val first = raw(1L, operator = "u1")
        val second = raw(1L, operator = "u2", time = 2L)
        val projection = ReactionLedgerProjector.project(listOf(first, second))
        assertEquals(2, projection.known.single().contributions.size)
        assertEquals(setOf("u1", "u2"), projection.known.single().operators)
    }

    @Test
    fun `unknown extension is separate from known even with same raw index`() {
        val known = raw(1L, extension = UnicodeEmojiCatalog.SERVER_EXTENSION)
        val unknown = raw(1L, operator = "u2", extension = "future")
        val projection = ReactionLedgerProjector.project(listOf(known, unknown))
        assertEquals(1, projection.known.size)
        assertEquals(1, projection.unknown.size)
        assertEquals(1L, projection.unknown.single().rawIndex)
    }

    @Test
    fun `duplicate raw key counts once`() {
        val first = raw(1L, time = 1L)
        val duplicate = raw(1L, time = 2L)
        val projection = ReactionLedgerProjector.project(listOf(first, duplicate))
        assertEquals(1, projection.known.single().contributions.size)
    }
}
