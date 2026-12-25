/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Offset maintenance of input box @ draft.
 *
 * ## Why it is necessary to test the boundaries one by one
 *
 * The core of `AitDraft` is "move the recorded character range to the right one after each edit".
 * This type of algorithm misaligns a boundary, and the performance is "@ background block is misaligned by one frame" or "deleted but still highlighted"——
 * It is difficult to detect with the naked eye, and it is impossible to spot it completely by humans, so it can only be nailed down by assertion.
 *
 * The following covers all branches of the old project `AitBlock.moveRight/moveLeft`.
 *
 * ## Agreement
 *
 * The example uses `Hello @Zhang San are you there` (length 9):
 *
 * ```
 * Index: 0 you 1 good 2 spaces 3@ 4 sheets 5 three 6 spaces 7 in 8?
 * ```
 *
 * - `@Zhang San ` occupies **[3, 6]** (inclusive, 4 characters, **including trailing spaces**)
 * - Corresponds to the semi-open interval **[3, 7)**
 * - ⚠️ Trailing spaces are counted in the interval - align to old project `AitBlock.text = "@" + name + " "`.
 *   Not containing spaces will cause "backspace at the space" to be misjudged as "delete to the middle of the block" and invalidate the entire @
 */
class AitDraftTest {

    /** Create a draft of "@Zhang San, interval [3,6]" */
    private fun draftWithZhangSan(): AitDraft {
        val d = AitDraft()
        // The start of addMember is "the position of the @ character itself" = 3
        d.addMember("zs", "张三", start = 3)
        return d
    }

    @Test
    fun `插入成员后区间正确`() {
        val d = draftWithZhangSan()
        val ranges = d.activeRanges()
        assertEquals(1, ranges.size)
        assertEquals("zs", ranges[0].accountId)
        // "@Zhang San" accounts for [3,6] inclusive → semi-open interval [3,7)
        assertEquals(3, ranges[0].start)
        assertEquals(7, ranges[0].endExclusive)
    }

    @Test
    fun `在块之前插字 - 整块右移`() {
        val d = draftWithZhangSan() // [3,6] inclusive / [3,7) half open
        // Insert 2 words at the beginning
        d.onInsertText(start = 0, length = 2)
        val r = d.activeRanges()[0]
        assertEquals(5, r.start) // 3 + 2
        assertEquals(9, r.endExclusive) // 7 + 2
    }

    @Test
    fun `在块之后插字 - 区间不变`() {
        val d = draftWithZhangSan() // [3,6]
        // Append at the end (position 9)
        d.onInsertText(start = 9, length = 1)
        val r = d.activeRanges()[0]
        assertEquals(3, r.start)
        assertEquals(7, r.endExclusive)
    }

    @Test
    fun `在块中间插字 - 块作废`() {
        val d = draftWithZhangSan() // [3,6]
        // Insert between "Zhang" and "San" (position 5)
        d.onInsertText(start = 4, length = 1)
        assertFalse("块中间插字后 @ 应作废", d.hasActive())
        assertTrue(d.activeRanges().isEmpty())
        assertEquals(emptyList<String>(), d.activeAccountIds())
    }

    @Test
    fun `在块之前删字 - 整块左移`() {
        val d = draftWithZhangSan() // [3,6]
        // Delete the first 1 character ([0,1))
        d.onDeleteText(start = 1, length = 1)
        val r = d.activeRanges()[0]
        assertEquals(2, r.start)
        assertEquals(6, r.endExclusive)
    }

    @Test
    fun `删穿整个块 - 该块移除`() {
        val d = draftWithZhangSan() // [3,5]
        // Delete from 0 to 7 (including the entire @Zhang San), after = 0 <= segment.start(3)
        d.onDeleteText(start = 7, length = 7)
        assertFalse(d.hasActive())
        assertTrue(d.activeRanges().isEmpty())
    }

    @Test
    fun `删到块中间 - 块作废`() {
        val d = draftWithZhangSan() // [3,6]
        // Delete "three" (delete 1 before position 5): start=6, after=5, fall within the block
        d.onDeleteText(start = 6, length = 1)
        assertFalse("删到块中间后 @ 应作废", d.hasActive())
    }

    @Test
    fun `在块之后删字 - 区间不变`() {
        val d = draftWithZhangSan() // [3,6]
        // Delete the "?" at the end (after position 8)
        d.onDeleteText(start = 9, length = 1)
        val r = d.activeRanges()[0]
        assertEquals(3, r.start)
        assertEquals(7, r.endExclusive)
    }

    @Test
    fun `退格命中块末尾 - 能定位到整块`() {
        val d = draftWithZhangSan() // [3,6]
        // The cursor is after "@Zhang San", which is position 7 (segment.end + 1 = 7)
        val seg = d.findSegmentEndingAt(cursor = 7)
        assertNotNull("@ 块末尾退格应命中", seg)
        assertEquals(3, seg!!.start)
    }

    @Test
    fun `退格不在块末尾 - 不命中`() {
        val d = draftWithZhangSan()
        // The cursor is in the middle, so the whole block should not be deleted.
        assertNull(d.findSegmentEndingAt(cursor = 5))
    }

    @Test
    fun `同一个人被 @ 两次 - 两个区间一条记录`() {
        val d = AitDraft()
        d.addMember("zs", "张三", start = 3) // Interval 1: [3,6]
        d.addMember("zs", "张三", start = 11) // Interval 2: [11,14]
        val ranges = d.activeRanges()
        assertEquals(2, ranges.size)
        // Only push one account when sending
        assertEquals(listOf("zs"), d.activeAccountIds())
    }

    @Test
    fun `broken 的区间不导出 JSON`() {
        val d = draftWithZhangSan()
        d.onInsertText(start = 4, length = 1) // Insert between @ and Zhang → invalid
        assertEquals("{}", d.toJsonString())
    }

    @Test
    fun `JSON 结构与老工程一致`() {
        val d = draftWithZhangSan()
        // Use MentionData's parser to reverse check: what is written can be read out
        //
        // This is more reliable than character-by-character comparison of strings - JSON field order and whitespace do not affect parsing.
        // But the offset error was immediately exposed.It also ensures that the "writing format" and "reading format" are consistent.
        val spans = MentionData.parse("""{"yxAitMsg":${d.toJsonString()}}""")
        assertEquals(1, spans.size)
        assertEquals(3, spans[0].start)
        // Half-open interval [3,7) → analytical side endExclusive is also 7
        assertEquals(7, spans[0].endExclusive)

        // At the same time, nail the field name to avoid changing the key in the future and causing the server to not be able to read it.
        val raw = d.toJsonString()
        assertTrue(raw.contains("\"text\":\"@张三 \""))
        assertTrue(raw.contains("\"accountId\":\"zs\""))
        assertTrue(raw.contains("\"start\":3"))
        assertTrue(raw.contains("\"end\":6"))
    }

    @Test
    fun `reset 后清空`() {
        val d = draftWithZhangSan()
        d.reset()
        assertFalse(d.hasActive())
        assertEquals("{}", d.toJsonString())
    }

    @Test
    fun `重复插入同一账号后删空 - Map 不残留`() {
        val d = AitDraft()
        d.addMember("zs", "张三", start = 3)
        // Delete
        d.onDeleteText(start = 7, length = 7)
        // It should be normal if you plug it in again.
        d.addMember("zs", "张三", start = 1)
        assertTrue(d.hasActive())
    }
}
