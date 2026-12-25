package com.netease.yunxin.kit.chatcore.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnicodeEmojiCatalogTest {
    @Test
    fun `wire id is stable and lookup preserves full unicode`() {
        val heart = UnicodeEmojiCatalog.byWireId(65L)
        assertEquals("❤️", heart?.unicode)
        assertEquals("2764-FE0F", heart?.canonicalKey)
    }

    @Test
    fun `catalog ids are unique and in namespace`() {
        val ids = UnicodeEmojiCatalog.entries.map { it.wireId }
        assertEquals(UnicodeEmojiCatalog.ENTRY_COUNT, ids.size)
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.all { it in 1L..112L })
    }

    @Test
    fun `catalog matches attachment 112 emoji order`() {
        val entries = UnicodeEmojiCatalog.entries
        assertEquals("💯", entries.first().unicode)
        assertEquals("🌞", entries[104].unicode)
        assertEquals("🌸", entries.last().unicode)
        assertEquals(112, entries.map { it.unicode }.toSet().size)
        assertEquals(112, entries.map { it.canonicalKey }.toSet().size)
    }

    @Test
    fun `quick rows are independent lists with attachment order`() {
        val expected = listOf("👌", "🙏", "💯", "✅", "❤️", "👍", "👏")
        assertEquals(expected, UnicodeEmojiCatalog.reactionQuickEntries.map { it.unicode })
        assertEquals(expected, UnicodeEmojiCatalog.composerQuickEntries.map { it.unicode })
        assertTrue(
            "两个快捷列表必须仍引用主库条目，不能产生新的 wireId",
            UnicodeEmojiCatalog.reactionQuickEntries.all { entry ->
                UnicodeEmojiCatalog.entries.any { it === entry }
            } && UnicodeEmojiCatalog.composerQuickEntries.all { entry ->
                UnicodeEmojiCatalog.entries.any { it === entry }
            },
        )
    }

    @Test
    fun `invalid numeric values are rejected`() {
        assertNull(UnicodeEmojiCatalog.resolveWireId(Double.NaN))
        assertNull(UnicodeEmojiCatalog.resolveWireId(Double.POSITIVE_INFINITY))
        assertNull(UnicodeEmojiCatalog.resolveWireId(2_000_001.5))
        assertNull(UnicodeEmojiCatalog.resolveWireId(113.0))
    }
}
