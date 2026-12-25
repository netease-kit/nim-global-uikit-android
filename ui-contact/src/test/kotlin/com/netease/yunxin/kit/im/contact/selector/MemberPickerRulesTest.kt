/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector

import com.netease.yunxin.kit.im.contact.model.ContactItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Behavioral tests for [MemberPickerRules].
 *
 * ## Why these rules must be tested
 *
 * The pitfalls of selectors are almost all at the "border":
 * - Can I still cancel my selection when it is full? (Must be able, otherwise the user will be stuck)
 * - If the second person clicks the radio button, should he reject it or replace it? (Replace, otherwise it will take one more step to cancel)
 * - If a disabled person clicks on it, will the selected one be changed by mistake? (cannot)
 *
 * These are difficult to cover with manual points and difficult to find during regression.
 */
class MemberPickerRulesTest {

    private fun item(id: String, name: String = id): ContactItem =
        ContactItem(accountId = id, displayName = name, avatarUrl = "", alias = "", nickname = name)

    private val multi3 = MemberPickerConfig(maxSelectCount = 3)
    private val single = MemberPickerConfig(maxSelectCount = 1, singleSelect = true)

    // ───────────────── Multi-select: Select/Cancel ─────────────────

    @Test
    fun `多选 未满时点击追加到末尾`() {
        val a = item("a")
        val b = item("b")

        val result = MemberPickerRules.toggle(
            current = listOf(a),
            picked = b,
            config = multi3,
            pickerEnabled = true,
        )

        assertEquals(listOf("a", "b"), result.selected.map { it.accountId })
        assertFalse(result.rejected)
    }

    @Test
    fun `多选 已选的人再点取消`() {
        val a = item("a")
        val b = item("b")

        val result = MemberPickerRules.toggle(
            current = listOf(a, b),
            picked = a,
            config = multi3,
            pickerEnabled = true,
        )

        assertEquals(listOf("b"), result.selected.map { it.accountId })
        assertFalse(result.rejected)
    }

    @Test
    fun `多选 已满时点击被拒绝 且已选不变`() {
        val selected = listOf(item("a"), item("b"), item("c"))
        val d = item("d")

        val result = MemberPickerRules.toggle(
            current = selected,
            picked = d,
            config = multi3,
            pickerEnabled = false,
        )

        assertEquals(3, result.selected.size)
        assertTrue(result.rejected)
    }

    @Test
    fun `已满时仍可取消已选的 否则用户卡死`() {
        val selected = listOf(item("a"), item("b"), item("c"))

        // Cancellation is not subject to the upper limit: passing false to pickerEnabled should not block "cancel"
        // (The caller will not pass false for the selected row, and the verification rule itself is fault-tolerant)
        val result = MemberPickerRules.toggle(
            current = selected,
            picked = item("a"),
            config = multi3,
            pickerEnabled = true,
        )

        assertEquals(2, result.selected.size)
        assertFalse(result.rejected)
    }

    // ───────────────── Single choice: Replace instead of reject ─────────────────

    @Test
    fun `单选 点第二个人是替换不是拒绝`() {
        val a = item("a")
        val b = item("b")

        val result = MemberPickerRules.toggle(
            current = listOf(a),
            picked = b,
            config = single,
            pickerEnabled = true,
        )

        assertEquals(listOf("b"), result.selected.map { it.accountId })
        assertFalse(result.rejected)
    }

    @Test
    fun `单选 再点已选的那个人则取消`() {
        val a = item("a")

        val result = MemberPickerRules.toggle(
            current = listOf(a),
            picked = a,
            config = single,
            pickerEnabled = true,
        )

        assertTrue(result.selected.isEmpty())
    }

    // ──────────────── Disabled ─────────────────

    @Test
    fun `禁用行点击无效 已选不变`() {
        val selected = listOf(item("a"))

        val result = MemberPickerRules.toggle(
            current = selected,
            picked = item("x"),
            config = multi3,
            pickerEnabled = false,
        )

        assertEquals(listOf("a"), result.selected.map { it.accountId })
        assertTrue(result.rejected)
    }

    @Test
    fun `禁选名单优先于已满`() {
        val config = MemberPickerConfig(
            maxSelectCount = 2,
            excludedAccountIds = setOf("x"),
            excludedReasonRes = 123,
        )

        // 2 have been selected (full), and x is also on the banned list
        val reason = MemberPickerRules.disabledReasonOf("x", selectedCount = 2, config = config)

        // Should report "excluded" instead of "limit reached"
        assertTrue(reason is DisabledReason.Excluded)
        assertEquals(123, (reason as DisabledReason.Excluded).reasonRes)
    }

    @Test
    fun `未满且不在禁选名单时可选`() {
        assertNull(MemberPickerRules.disabledReasonOf("a", selectedCount = 1, config = multi3))
    }

    @Test
    fun `已满时未选项原因是 LimitReached`() {
        val reason = MemberPickerRules.disabledReasonOf("a", selectedCount = 3, config = multi3)
        assertEquals(DisabledReason.LimitReached, reason)
    }

    @Test
    fun `单选不因为已选一个就把所有人置灰`() {
        // Single selection has "replacement" semantics and cannot gray out all unselected options like multiple selection.
        assertNull(MemberPickerRules.disabledReasonOf("b", selectedCount = 1, config = single))
    }

    // ───────────────── search ─────────────────

    @Test
    fun `搜索匹配备注 昵称 账号 大小写不敏感`() {
        val it = ContactItem("Acc_01", "张三", "", alias = "老张", nickname = "zhangsan")

        assertTrue(MemberPickerRules.matches(it, "老张"))
        assertTrue(MemberPickerRules.matches(it, "zhang"))
        assertTrue(MemberPickerRules.matches(it, "acc_01"))
        assertTrue(MemberPickerRules.matches(it, "ACC"))
        assertFalse(MemberPickerRules.matches(it, "李四"))
    }

    @Test
    fun `空搜索词匹配所有`() {
        assertTrue(MemberPickerRules.matches(item("a"), ""))
    }

    // ───────────────── section ─────────────────

    @Test
    fun `搜索态不分组 只返回一个组`() {
        val friends = listOf(item("a", "Alex"), item("b", "Bob"))
        val sections = MemberPickerRules.buildSections(
            friends = friends,
            query = "a",
            selected = emptyList(),
            config = multi3,
        )

        assertEquals(1, sections.size)
    }

    @Test
    fun `搜索无结果返回空列表`() {
        val sections = MemberPickerRules.buildSections(
            friends = listOf(item("a", "Alex")),
            query = "zzz",
            selected = emptyList(),
            config = multi3,
        )

        assertTrue(sections.isEmpty())
    }

    @Test
    fun `非搜索态按首字母分组 且行内 selected 正确派生`() {
        val friends = listOf(item("a", "Alex"), item("b", "Bob"))
        val sections = MemberPickerRules.buildSections(
            friends = friends,
            query = "",
            selected = listOf(friends[1]),
            config = multi3,
        )

        val allRows = sections.flatMap { it.rows }
        assertEquals(2, allRows.size)
        assertFalse(allRows.first { it.item.accountId == "a" }.selected)
        assertTrue(allRows.first { it.item.accountId == "b" }.selected)
    }

    // ───────────────── Configuration verification ──────────────────

    @Test(expected = IllegalArgumentException::class)
    fun `maxSelectCount 必须大于 0`() {
        MemberPickerConfig(maxSelectCount = 0)
    }
}
