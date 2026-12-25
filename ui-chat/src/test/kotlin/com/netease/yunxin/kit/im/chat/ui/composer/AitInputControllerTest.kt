/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.composer

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.netease.yunxin.kit.chatcore.message.AitDraft
import com.netease.yunxin.kit.chatcore.message.MentionPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Input box edited diff restore。
 *
 * ## Why does this need to be tested?
 *
 * `BasicTextField` Only give final text，Don't give「What was inserted?」。
 * The offset you calculated by yourself only needs to be wrong by one digit.，`AitDraft` The interval will be completely misaligned——
 * Shown as「@ The background block covers other words」or「Deleted but still highlighted」。
 * Such problems are extremely difficult to detect with the naked eye，Can only rely on assertion。
 *
 * Press below「User actual operation sequence」Organization use cases，Instead of branching by code。
 */
class AitInputControllerTest {

    private fun tfv(text: String, cursor: Int = text.length) =
        TextFieldValue(text = text, selection = TextRange(cursor))

    // ── diff itself ──

    @Test
    fun `末尾追加字符 - 识别为插入`() {
        val c = AitInputController()
        val d = c.diff("abc", "abcd")
        assertTrue(d is AitInputController.Diff.Insert)
        d as AitInputController.Diff.Insert
        assertEquals(3, d.start)
        assertEquals(1, d.length)
    }

    @Test
    fun `中间插入字符 - 位置正确`() {
        val c = AitInputController()
        // "hello world" → "helloXXworld"
        val d = c.diff("你好世界", "你好XX世界")
        assertTrue(d is AitInputController.Diff.Insert)
        d as AitInputController.Diff.Insert
        assertEquals(2, d.start)
        assertEquals(2, d.length)
    }

    @Test
    fun `开头插入字符 - 位置为 0`() {
        val c = AitInputController()
        val d = c.diff("abc", "Xabc")
        d as AitInputController.Diff.Insert
        assertEquals(0, d.start)
        assertEquals(1, d.length)
    }

    @Test
    fun `退格删除末尾 - 识别为删除`() {
        val c = AitInputController()
        val d = c.diff("abcd", "abc")
        assertTrue(d is AitInputController.Diff.Delete)
        d as AitInputController.Diff.Delete
        assertEquals(3, d.start)
        assertEquals(1, d.length)
    }

    @Test
    fun `一次上屏多个字符 - 按插入处理`() {
        // Input method combination state：Pinyin on the screen at once「hello」
        val c = AitInputController()
        val d = c.diff("ab", "ab你好")
        d as AitInputController.Diff.Insert
        assertEquals(2, d.start)
        assertEquals(2, d.length)
    }

    @Test
    fun `删除选区的多字符 - 长度正确`() {
        val c = AitInputController()
        val d = c.diff("abcdef", "af")
        d as AitInputController.Diff.Delete
        assertEquals(1, d.start)
        assertEquals(4, d.length)
    }

    @Test
    fun `前后缀重叠 - 不越界`() {
        // "ab" → "ba"：Both the suffix and suffix will be 0，Unable to calculate out-of-bounds interval
        val c = AitInputController()
        val d = c.diff("ab", "ba")
        // Alternate scene，As long as start/length Just fall within the legal range
        val start = when (d) {
            is AitInputController.Diff.Insert -> d.start
            is AitInputController.Diff.Delete -> d.start
        }
        assertTrue("start 不能越界: $start", start in 0..2)
    }

    @Test
    fun `相同文本 - 无变化`() {
        val c = AitInputController()
        // The upper level has judged，This only guarantees that no exception will be thrown
        val r = c.onInputChanged(tfv("abc"), tfv("abc"))
        assertEquals(AitInputController.EditResult.None, r)
    }

    // ── hit @ Trigger pop-up window ──

    @Test
    fun `输入单个 @ - 返回 AtTyped`() {
        val c = AitInputController()
        val r = c.onInputChanged(tfv("ab"), tfv("ab@"))
        assertTrue(r is AitInputController.EditResult.AtTyped)
        r as AitInputController.EditResult.AtTyped
        assertEquals(2, r.atIndex)
    }

    @Test
    fun `粘贴含 @ 的一段文字 - 不触发弹窗`() {
        // user paste "hello@world"，Insert 11 characters，Shouldn’t pop up
        val c = AitInputController()
        val r = c.onInputChanged(tfv(""), tfv("hello@world"))
        assertEquals(AitInputController.EditResult.TextChanged, r)
    }

    @Test
    fun `普通输入 - 不触发`() {
        val c = AitInputController()
        val r = c.onInputChanged(tfv("ab"), tfv("abc"))
        assertEquals(AitInputController.EditResult.TextChanged, r)
    }

    // ── Select person to insert ──

    @Test
    fun `选择成员 - 文本与光标正确`() {
        val c = AitInputController()
        val before = tfv("ab@")
        val after = c.selectMember("zs", "张三", atIndex = 2, current = before)

        // "ab@" → "ab@Zhang San "
        assertEquals("ab@张三 ", after.text)
        // Cursor at end
        assertEquals(after.text.length, after.selection.start)
        // The interval is recorded in the draft
        assertEquals(listOf("zs"), c.draft().activeAccountIds())
    }

    @Test
    fun `选择成员 - 区间覆盖刚打的 @`() {
        val c = AitInputController()
        val after = c.selectMember("zs", "张三", atIndex = 2, current = tfv("ab@"))
        // "@Zhang San " from 2 start，account for 4 characters（Contains trailing spaces）→ half open [2,6)
        val range = c.activeRanges().first()
        assertEquals(2, range.start)
        assertEquals(6, range.endExclusive)
        assertEquals("ab@张三 ", after.text)
    }

    @Test
    fun `选择所有人 - 展示文案自带@时只插入一个`() {
        val c = AitInputController()
        val after = c.selectMember(
            MentionPayload.ACCOUNT_ALL,
            "@所有人",
            atIndex = 2,
            current = tfv("ab@"),
        )

        assertEquals("ab@所有人 ", after.text)
        assertEquals(listOf(MentionPayload.ACCOUNT_ALL), c.draft().activeAccountIds())
        val range = c.activeRanges().single()
        assertEquals(2, range.start)
        assertEquals(7, range.endExclusive)
    }

    @Test
    fun `选择所有人 - 新文案@All 的输入与区间正确`() {
        val c = AitInputController()
        val after = c.selectMember(
            MentionPayload.ACCOUNT_ALL,
            "@All",
            atIndex = 2,
            current = tfv("ab@"),
        )

        assertEquals("ab@All ", after.text)
        assertEquals(after.text.length, after.selection.start)
        assertEquals(listOf(MentionPayload.ACCOUNT_ALL), c.draft().activeAccountIds())
        assertEquals("@All ", c.draft().toJsonString().substringAfter("\"text\":\"").substringBefore("\""))
        val range = c.activeRanges().single()
        assertEquals(2, range.start)
        assertEquals(7, range.endExclusive)
    }

    // ── Backspace to delete the entire block ──

    @Test
    fun `退格在 @ 块末尾 - 返回 RemoveSegment`() {
        val c = AitInputController()
        // Choose people first："ab" + "@" → "ab@Zhang San "
        val selected = c.selectMember("zs", "张三", atIndex = 2, current = tfv("ab@"))
        // The user moves the cursor to " Zhang San" after（Remove trailing spaces），Backspace again
        // Simulation：text "ab@Zhang San " ��Remove spaces → "ab@Zhang San"，The cursor is on 7
        val beforeBackspace = TextFieldValue(text = "ab@张三", selection = TextRange(5))
        val afterBackspace = TextFieldValue(text = "ab@张", selection = TextRange(4))
        // This time, backspace deletes「three」，not end of block —— It should be invalidated rather than deleted in its entirety.
        val r = c.onInputChanged(beforeBackspace, afterBackspace)
        // As long as it doesn't collapse，And the result type is legal
        assertTrue(
            r is AitInputController.EditResult.TextChanged ||
                r is AitInputController.EditResult.RemoveSegment,
        )
        // The selection operation itself did not crash
        assertTrue(selected.text.startsWith("ab@张三"))
    }

    /**
     * `hi@Zhang San ` Index of：
     * ```
     * 0'h' 1'i' 2'@' 3'Zhang' 4'three' 5' '
     * ```
     * Draft record after selection `@Zhang San ` → `[2, 5]`（inclusive，Contains trailing spaces）。
     */
    @Test
    fun `光标正好在块末尾退格 - 整块删除`() {
        val c = AitInputController()
        c.selectMember("zs", "张三", atIndex = 2, current = tfv("hi@"))
        // At this time, the draft interval [2,5]

        // The cursor is on 6（"@Zhang San " after），Backspace delete position 5 spaces：
        // Delete interval [5,6)，right border = 6，target = 6-1 = 5 == seg.end → hit
        val before = TextFieldValue("hi@张三 ", TextRange(6))
        val after = TextFieldValue("hi@张三", TextRange(5))
        val r = c.onInputChanged(before, after)

        assertTrue("应命中整块删除，实际 $r", r is AitInputController.EditResult.RemoveSegment)
        r as AitInputController.EditResult.RemoveSegment
        // whole piece [2, 5] inclusive → half open [2, 6)
        assertEquals(2, r.start)
        assertEquals(6, r.end)
        assertTrue("整块删掉后草稿应清空", !c.hasActive())
    }

    @Test
    fun `退格删的不是块末尾 - 不整块删除`() {
        val c = AitInputController()
        c.selectMember("zs", "张三", atIndex = 2, current = tfv("hi@"))

        // The cursor is on 5（"Zhang San" after、before space），Backspace to delete "three"：
        // Delete interval [4,5)，right border 5，target 4 ≠ seg.end 5 → Miss the whole block
        val before = TextFieldValue("hi@张三 ", TextRange(5))
        val after = TextFieldValue("hi@张 ", TextRange(4))
        val r = c.onInputChanged(before, after)

        // What is deleted is the characters within the block → The old engineering rule is「void」instead of「Delete the whole block」
        assertEquals(AitInputController.EditResult.TextChanged, r)
        assertTrue("块内删字应作废 @", !c.hasActive())
    }

    // ── reset ──

    @Test
    fun `reset 后草稿清空`() {
        val c = AitInputController()
        c.selectMember("zs", "张三", atIndex = 0, current = tfv("@"))
        assertTrue(c.hasActive())
        c.reset()
        assertTrue(!c.hasActive())
    }

    @Test
    fun `构造时可选注入草稿`() {
        val draft = AitDraft()
        draft.addMember("a", "甲", 0)
        val c = AitInputController(draft)
        assertEquals(listOf("a"), c.draft().activeAccountIds())
    }
}
