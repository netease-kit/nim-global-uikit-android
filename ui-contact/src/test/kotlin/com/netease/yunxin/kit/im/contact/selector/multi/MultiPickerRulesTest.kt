/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector.multi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Rule testing for [MultiPickerRules].
 *
 * Focus on covering three things that can easily go wrong:
 * 1. **Cross-Tab deduplication** (friends and conversations may be the same person → same conversationId)
 * 2. **Maximum sharing** (the sum of the three Tabs does not exceed 10)
 * 3. **Selected order** (in click order, not in tab order)
 */
class MultiPickerRulesTest {

    private fun item(id: String, conv: String, name: String = id) =
        MultiPickerItem(id = id, conversationId = conv, displayName = name, avatarUrl = "")

    private val config = MultiPickerConfig(maxSelectCount = 10)

    // ───────────────── Check/Cancel ─────────────────

    @Test
    fun `未满时追加到末尾`() {
        val a = item("a", "conv-a")
        val b = item("b", "conv-b")

        val result = MultiPickerRules.toggle(listOf(a), b, config)

        assertEquals(listOf("conv-a", "conv-b"), result.selected.map { it.conversationId })
        assertFalse(result.rejected)
    }

    @Test
    fun `点击已选的会取消`() {
        val a = item("a", "conv-a")
        val b = item("b", "conv-b")

        val result = MultiPickerRules.toggle(listOf(a, b), a, config)

        assertEquals(listOf("conv-b"), result.selected.map { it.conversationId })
    }

    /**
 * This is the core: the "same person" in the friend tab and the conversation tab must be recognized as the same.
     */
    @Test
    fun `跨 Tab 按 conversationId 去重 不按 id`() {
        // Two sources for the same person: different ids but the same conversationId
        val fromFriend = item(id = "wang", conv = "p2p|1|wang")
        val fromConversation = item(id = "p2p|1|wang", conv = "p2p|1|wang")

        val first = MultiPickerRules.toggle(emptyList(), fromFriend, config)
        val second = MultiPickerRules.toggle(first.selected, fromConversation, config)

        // The second click should be treated as "cancel the one already selected" rather than adding another one.
        assertTrue(second.selected.isEmpty())
    }

    @Test
    fun `已满时拒绝未选的`() {
        val full = (1..10).map { item("i$it", "c$it") }
        val extra = item("x", "cx")

        val result = MultiPickerRules.toggle(full, extra, config)

        assertEquals(10, result.selected.size)
        assertTrue(result.rejected)
    }

    @Test
    fun `已满时仍可取消 否则用户卡死`() {
        val full = (1..10).map { item("i$it", "c$it") }

        val result = MultiPickerRules.toggle(full, full.first(), config)

        assertEquals(9, result.selected.size)
        assertFalse(result.rejected)
    }

    @Test
    fun `已选顺序按点击顺序 不是按 Tab 顺序`() {
        // Select the group first, then select friends, then select the session
        val group = item("g", "team-g")
        val friend = item("f", "p2p-f")
        val conv = item("c", "conv-c")

        var selected = MultiPickerRules.toggle(emptyList(), group, config).selected
        selected = MultiPickerRules.toggle(selected, friend, config).selected
        selected = MultiPickerRules.toggle(selected, conv, config).selected

        assertEquals(listOf("team-g", "p2p-f", "conv-c"), selected.map { it.conversationId })
    }

    // ──────────────── Exclusions ─────────────────

    @Test
    fun `被排除的不能选`() {
        val cfg = MultiPickerConfig(excludeConversationIds = setOf("conv-self"))
        val self = item("self", "conv-self")

        val result = MultiPickerRules.toggle(emptyList(), self, cfg)

        assertTrue(result.selected.isEmpty())
        assertTrue(result.rejected)
    }

    @Test
    fun `排除优先于已满`() {
        val cfg = MultiPickerConfig(
            maxSelectCount = 2,
            excludeConversationIds = setOf("conv-x"),
            excludedReasonRes = 123,
        )
        // Full + also on the exclusion list
        val reason = MultiPickerRules.disabledReasonOf(item("x", "conv-x"), 2, cfg)

        assertTrue(reason is MultiPickerDisabledReason.Excluded)
        assertEquals(123, (reason as MultiPickerDisabledReason.Excluded).reasonRes)
    }

    @Test
    fun `未满且未排除时可选`() {
        assertNull(MultiPickerRules.disabledReasonOf(item("a", "c-a"), 1, config))
    }

    @Test
    fun `当前会话不在排除名单时可以正常选中`() {
        val current = item("self", "p2p|1|self")
        val cfg = MultiPickerConfig()

        assertTrue("转发默认不排除当前会话", cfg.excludeConversationIds.isEmpty())
        assertNull(MultiPickerRules.disabledReasonOf(current, 0, cfg))

        val result = MultiPickerRules.toggle(emptyList(), current, cfg)
        assertFalse(result.rejected)
        assertEquals(listOf(current.conversationId), result.selected.map { it.conversationId })
    }

    @Test
    fun `已满时原因是 LimitReached`() {
        val reason = MultiPickerRules.disabledReasonOf(item("a", "c-a"), 10, config)
        assertEquals(MultiPickerDisabledReason.LimitReached, reason)
    }

    // ───────────────── Search / Build ─────────────────

    @Test
    fun `搜索按展示名 大小写不敏感`() {
        val it = item("a", "c-a", "User Experience Design")
        assertTrue(MultiPickerRules.matches(it, "user"))
        assertTrue(MultiPickerRules.matches(it, "EXPERIENCE"))
        assertFalse(MultiPickerRules.matches(it, "backend"))
    }

    @Test
    fun `空搜索词匹配所有`() {
        assertTrue(MultiPickerRules.matches(item("a", "c-a", "任意"), ""))
    }

    @Test
    fun `buildRows 派生选中状态`() {
        val a = item("a", "c-a")
        val b = item("b", "c-b")

        val rows = MultiPickerRules.buildRows(
            items = listOf(a, b),
            selected = listOf(b),
            query = "",
            config = config,
        )

        assertFalse(rows.first { it.item.conversationId == "c-a" }.selected)
        assertTrue(rows.first { it.item.conversationId == "c-b" }.selected)
    }

    @Test
    fun `buildRows 过滤掉不匹配搜索词的`() {
        val rows = MultiPickerRules.buildRows(
            items = listOf(item("a", "c-a", "张三"), item("b", "c-b", "李四")),
            selected = emptyList(),
            query = "张",
            config = config,
        )

        assertEquals(1, rows.size)
    }

    // ──────────────── Return ─────────────────

    @Test
    fun `回传是 conversationId 列表`() {
        val selected = listOf(
            item("wang", "p2p|1|wang"),
            item("team1", "team|2|team1"),
        )

        assertEquals(
            listOf("p2p|1|wang", "team|2|team1"),
            MultiPickerRules.toConversationIds(selected),
        )
    }

    // ──────────────── Configuration ──────────────────

    @Test
    fun `默认上限是 10 与老工程一致`() {
        assertEquals(10, MultiPickerConfig().maxSelectCount)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `上限必须大于 0`() {
        MultiPickerConfig(maxSelectCount = 0)
    }
}
