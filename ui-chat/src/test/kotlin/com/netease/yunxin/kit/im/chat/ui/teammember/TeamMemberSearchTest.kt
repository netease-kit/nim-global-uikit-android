/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teammember

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * [TeamMemberSearch] Behavioral testing。
 *
 * Rules come from old projects `BaseTeamMemberListAdapter.findSearchResult()`，
 * Put here「Priority order」with「Hit location」crucify——UI Highlighting is completely dependent on `start/end`，
 * If you make a mistake, the wrong word will be highlighted.。
 */
class TeamMemberSearchTest {

    @Test
    fun `空搜索词不匹配`() {
        assertNull(
            TeamMemberSearch.match(
                query = "",
                alias = "小明",
                teamNick = null,
                userName = null,
                accountId = "acc1",
            ),
        )
    }

    @Test
    fun `优先级 备注 高于 群昵称`() {
        val hit = TeamMemberSearch.match(
            query = "明",
            alias = "小明",
            teamNick = "明明",
            userName = "张三",
            accountId = "acc1",
        )
        assertEquals(SearchHitType.ALIAS, hit?.type)
        assertEquals("小明", hit?.matchedText)
    }

    @Test
    fun `优先级 群昵称 高于 昵称`() {
        val hit = TeamMemberSearch.match(
            query = "明",
            alias = null,
            teamNick = "明明",
            userName = "张明",
            accountId = "acc1",
        )
        assertEquals(SearchHitType.TEAM_NICK, hit?.type)
    }

    @Test
    fun `优先级 昵称 高于 账号`() {
        val hit = TeamMemberSearch.match(
            query = "ming",
            alias = null,
            teamNick = null,
            userName = "mingzi",
            accountId = "acc_ming",
        )
        assertEquals(SearchHitType.USER_NAME, hit?.type)
    }

    @Test
    fun `只有账号能匹配时命中账号`() {
        val hit = TeamMemberSearch.match(
            query = "acc1",
            alias = null,
            teamNick = null,
            userName = null,
            accountId = "acc1",
        )
        assertEquals(SearchHitType.ACCOUNT, hit?.type)
        assertEquals(0, hit?.start)
        assertEquals(4, hit?.end)
    }

    @Test
    fun `大小写不敏感`() {
        val hit = TeamMemberSearch.match(
            query = "ALICE",
            alias = null,
            teamNick = null,
            userName = "alice",
            accountId = "x",
        )
        assertEquals(SearchHitType.USER_NAME, hit?.type)
        assertEquals(0, hit?.start)
        assertEquals(5, hit?.end)
    }

    @Test
    fun `命中位置正确 用于高亮`() {
        // "Shanghai Branch-Wang Xiaoming"：on0 sea1 points2 Public3 Division4 -5 king6 small7 Ming8
        // "king" in index 6（the first time i wrote 5，It’s a clerical error in this test，It’s not a code error）
        val hit = TeamMemberSearch.match(
            query = "王",
            alias = null,
            teamNick = "上海分公司-王小明",
            userName = null,
            accountId = "x",
        )
        assertEquals(6, hit?.start)
        assertEquals(7, hit?.end)
    }

    @Test
    fun `中文子串匹配`() {
        val hit = TeamMemberSearch.match(
            query = "分公司",
            alias = null,
            teamNick = "上海分公司",
            userName = null,
            accountId = "x",
        )
        assertEquals(2, hit?.start)
        assertEquals(5, hit?.end)
    }

    @Test
    fun `全部字段都不命中返回 null`() {
        assertNull(
            TeamMemberSearch.match(
                query = "zzz",
                alias = "小明",
                teamNick = "明明",
                userName = "张三",
                accountId = "acc1",
            ),
        )
    }

    @Test
    fun `搜索词长于字段值时不匹配`() {
        assertNull(
            TeamMemberSearch.match(
                query = "小明小明",
                alias = "小明",
                teamNick = null,
                userName = null,
                accountId = "a",
            ),
        )
    }

    @Test
    fun `空字段被跳过 不误判为命中`() {
        val hit = TeamMemberSearch.match(
            query = "a",
            alias = "",
            teamNick = null,
            userName = null,
            accountId = "abc",
        )
        assertEquals(SearchHitType.ACCOUNT, hit?.type)
    }
}
