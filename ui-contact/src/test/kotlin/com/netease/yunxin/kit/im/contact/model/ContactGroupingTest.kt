/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Address book grouping logic.
 *
 * Grouping is purely logical and can be completely covered; interface rendering still requires installation and confirmation.
 */
class ContactGroupingTest {

    private fun item(name: String, id: String = "id_$name") =
        ContactItem(accountId = id, displayName = name, avatarUrl = "")

    // ----Single name ----

    @Test
    fun `英文名取大写首字母`() {
        assertEquals('A', ContactGrouping.initialOf("Alex Liu"))
        assertEquals('B', ContactGrouping.initialOf("ben okafor"))
        assertEquals('Z', ContactGrouping.initialOf("Zoe"))
    }

    @Test
    fun `中文名取拼音首字母`() {
        // Old projects use the same TinyPinyin engine, and the results must be consistent.
        assertEquals('Z', ContactGrouping.initialOf("张三"))
        assertEquals('L', ContactGrouping.initialOf("李四"))
        assertEquals('W', ContactGrouping.initialOf("王五"))
        assertEquals('C', ContactGrouping.initialOf("陈明"))
    }

    @Test
    fun `数字与符号落到井号`() {
        assertEquals('#', ContactGrouping.initialOf("123"))
        assertEquals('#', ContactGrouping.initialOf("@someone"))
        assertEquals('#', ContactGrouping.initialOf("(unnamed)"))
    }

    @Test
    fun `空名字落到井号`() {
        assertEquals('#', ContactGrouping.initialOf(""))
        assertEquals('#', ContactGrouping.initialOf("   "))
    }

    // ---- section ----

    @Test
    fun `分组顺序是 A 到 Z 再到井号`() {
        val items = listOf(
            item("123"),
            item("Bob"),
            item("Alex"),
            item("Zoe"),
        )
        val groups = ContactGrouping.group(items)

        assertEquals(listOf('A', 'B', 'Z', '#'), groups.map { it.first })
    }

    @Test
    fun `空组不产生节点`() {
        val groups = ContactGrouping.group(listOf(item("Alex"), item("Zoe")))

        // There are only two groups A and Z, and there should be no empty nodes in the middle B–Y.
        assertEquals(2, groups.size)
        assertEquals(listOf('A', 'Z'), groups.map { it.first })
    }

    @Test
    fun `组内按名字排序`() {
        val groups = ContactGrouping.group(
            listOf(item("Amelia"), item("Alex"), item("Aaron")),
        )

        assertEquals(
            listOf("Aaron", "Alex", "Amelia"),
            groups.single().second.map { it.displayName },
        )
    }

    @Test
    fun `同名时按账号稳定排序`() {
        // The relative order of friends with the same name must be stable, otherwise the interface will jump back and forth.
        val a = ContactItem("acc_b", "Same Name", "")
        val b = ContactItem("acc_a", "Same Name", "")

        val first = ContactGrouping.group(listOf(a, b)).single().second
        val second = ContactGrouping.group(listOf(b, a)).single().second

        assertEquals(first.map { it.accountId }, second.map { it.accountId })
        assertEquals(listOf("acc_a", "acc_b"), first.map { it.accountId })
    }

    @Test
    fun `空列表返回空分组`() {
        assertTrue(ContactGrouping.group(emptyList()).isEmpty())
    }

    @Test
    fun `索引栏包含 26 个字母加井号`() {
        assertEquals(27, ContactGrouping.INDEX.size)
        assertEquals('A', ContactGrouping.INDEX.first())
        assertEquals('#', ContactGrouping.INDEX.last())
    }
}
