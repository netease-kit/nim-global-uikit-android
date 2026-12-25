/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * @ Pop-up search.
 *
 * ## Why test one by one?
 *
 * The logic of the old project `NormalAitContactAdapter.filter` + `bindMemberName`
 * There are a large number of implicit rules (4 field matching order, main row/sub row switching, where to highlight),
 * If an item is missed, users will feel that "no one can be found" or "the wrong word has been highlighted."
 */
class AitSearchTest {

    /** A person with complete fields: remarks=Lao Wang, group nickname=Wang Wu, username=Wang Wu, account=wangwu */
    private val full = AitMember(
        accountId = "wangwu",
        alias = "老王",
        teamNick = "王五",
        userName = "Wang Wu",
    )

    /** People with only accounts */
    private val bare = AitMember(accountId = "zhangsan")

    @Test
    fun `空查询返回全部且无高亮`() {
        val hits = AitSearch.filter(listOf(full, bare), "")
        assertEquals(2, hits.size)
        hits.forEach {
            assertEquals(AitHitType.None, it.hitType)
            assertNull(it.primaryHit)
        }
    }

    @Test
    fun `按备注搜到`() {
        val hits = AitSearch.filter(listOf(full), "老王")
        assertEquals(1, hits.size)
        assertEquals(AitHitType.Alias, hits[0].hitType)
        assertEquals("老王", hits[0].primary)
        assertEquals(0 until 2, hits[0].primaryHit)
    }

    @Test
    fun `按群昵称搜到 - 有备注时走副行高亮`() {
        val hits = AitSearch.filter(listOf(full), "王五")
        assertEquals(1, hits.size)
        val h = hits[0]
        assertEquals(AitHitType.TeamNick, h.hitType)
        // The main line is notes and is not highlighted.
        assertEquals("老王", h.primary)
        assertNull(h.primaryHit)
        // The deputy line is the group nickname, highlighted
        assertEquals("王五", h.secondary)
        assertEquals(0 until 2, h.secondaryHit)
    }

    @Test
    fun `按用户名搜到 - 英文大小写不敏感`() {
        val hits = AitSearch.filter(listOf(full), "wang wu")
        assertEquals(1, hits.size)
        val h = hits[0]
        assertEquals(AitHitType.UserName, h.hitType)
        // Get notes from the main line (highest priority)
        assertEquals("老王", h.primary)
        assertEquals("Wang Wu", h.secondary)
        assertNotNull(h.secondaryHit)
    }

    @Test
    fun `按账号搜到`() {
        val hits = AitSearch.filter(listOf(bare), "zhangsan")
        assertEquals(1, hits.size)
        val h = hits[0]
        assertEquals(AitHitType.Account, h.hitType)
        assertEquals("zhangsan", h.primary)
        // The display name is the account number → no subline required
        assertEquals("", h.secondary)
        assertEquals(0 until 8, h.primaryHit)
    }

    @Test
    fun `搜索时命中优先级 - 备注优先于群昵称`() {
        // I specially created a person who can hit both comments and group nicknames.
        val both = AitMember(
            accountId = "u1",
            alias = "王",
            teamNick = "王五",
            userName = "王五六",
        )
        val hits = AitSearch.filter(listOf(both), "王")
        assertEquals(1, hits.size)
        // All three fields can be hit, but the note has the highest priority.
        assertEquals(AitHitType.Alias, hits[0].hitType)
    }

    @Test
    fun `没有任何字段命中 - 被过滤`() {
        val hits = AitSearch.filter(listOf(full), "不存在的人")
        assertTrue(hits.isEmpty())
    }

    @Test
    fun `只有备注的人 - 群昵称命中时不显示副行`() {
        val onlyNick = AitMember(accountId = "u2", teamNick = "小李")
        val hits = AitSearch.filter(listOf(onlyNick), "小李")
        assertEquals(1, hits.size)
        // No remarks → The group nickname is directly used as the main line and highlighted
        assertEquals("小李", hits[0].primary)
        assertEquals("", hits[0].secondary)
        assertEquals(0 until 2, hits[0].primaryHit)
    }

    @Test
    fun `查询前后空白被裁掉`() {
        val hits = AitSearch.filter(listOf(full), "  老王  ")
        assertEquals(1, hits.size)
        assertEquals(AitHitType.Alias, hits[0].hitType)
    }

    @Test
    fun `纯空白查询等同空查询`() {
        val hits = AitSearch.filter(listOf(full, bare), "   ")
        assertEquals(2, hits.size)
        assertEquals(AitHitType.None, hits[0].hitType)
    }

    @Test
    fun `展示名优先级 - 备注 群昵称 用户名 账号`() {
        assertEquals("老王", full.displayName)
        assertEquals("王五", AitMember("u", teamNick = "王五", userName = "W").displayName)
        assertEquals("Wang", AitMember("u", userName = "Wang").displayName)
        assertEquals("u", AitMember("u").displayName)
    }

    @Test
    fun `命中区间准确 - 中间命中`() {
        val m = AitMember(accountId = "abc", alias = "张三丰")
        val hits = AitSearch.filter(listOf(m), "三")
        assertEquals(1, hits.size)
        // "Zhang Sanfeng" in "San" is in index 1
        assertEquals(1 until 2, hits[0].primaryHit)
    }
}
