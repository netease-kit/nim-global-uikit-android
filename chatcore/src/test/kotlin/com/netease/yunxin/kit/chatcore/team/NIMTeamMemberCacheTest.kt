/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.team

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * **Lifecycle** tests for [NIMTeamMemberCache].
 *
 * ## Only test the parts that do not require network
 *
 * Load ([NIMTeamMemberCache.loadNextPage] / [NIMTeamMemberCache.loadAll]) dependent SDK,
 * There is no real machine environment in the single test, so only **reference counting and cleaning** are covered here - this is what users
 * 2026-12-09 The core semantics set:
 *
 * > "Cache only requires a single group, enter the chat page to start caching, and exit to clean up."
 *
 * ## Regression to guard against
 *
 * `ensureTeam` of the old project will silently discard the old Scope once the teamId is changed.
 * When "Group A chat page + Group B member page" are opened at the same time, they will crowd out each other.For this test
 * "Two pages acquire/release respectively" nails the reference counting semantics.
 */
class NIMTeamMemberCacheTest {

    @Before
    fun setUp() {
        NIMTeamMemberCache.clear()
    }

    @After
    fun tearDown() {
        NIMTeamMemberCache.clear()
    }

    @Test
    fun `acquire 建立缓存`() {
        NIMTeamMemberCache.acquire("team1")
        assertEquals("team1", NIMTeamMemberCache.currentTeamId())
    }

    @Test
    fun `同群重复 acquire 只建一次 且计数累加`() {
        NIMTeamMemberCache.acquire("team1")
        NIMTeamMemberCache.acquire("team1")

        // Released once it should still be retained
        NIMTeamMemberCache.release("team1")
        assertEquals("team1", NIMTeamMemberCache.currentTeamId())

        // Release it again to clear it
        NIMTeamMemberCache.release("team1")
        assertNull(NIMTeamMemberCache.currentTeamId())
    }

    @Test
    fun `release 一次就清空 当只有一个持有者`() {
        NIMTeamMemberCache.acquire("team1")
        NIMTeamMemberCache.release("team1")
        assertNull(NIMTeamMemberCache.currentTeamId())
    }

    @Test
    fun `release 不匹配的 teamId 被忽略 不会误清`() {
        NIMTeamMemberCache.acquire("team1")
        // Another page mistakenly called/delayed callback
        NIMTeamMemberCache.release("team2")
        assertEquals("team1", NIMTeamMemberCache.currentTeamId())
    }

    @Test
    fun `切换到另一个群会丢弃旧群`() {
        NIMTeamMemberCache.acquire("team1")
        NIMTeamMemberCache.acquire("team2")
        assertEquals("team2", NIMTeamMemberCache.currentTeamId())

        // The release of the old group should not affect the new group
        NIMTeamMemberCache.release("team1")
        assertEquals("team2", NIMTeamMemberCache.currentTeamId())
    }

    @Test
    fun `clear 同时清理群生命周期状态`() {
        NIMTeamMemberCache.clear()
        assertNull(NIMTeamMemberCache.teamLifecycle.value)
    }

    @Test
    fun `初始群生命周期状态为空`() {
        assertNull(NIMTeamMemberCache.teamLifecycle.value)
    }

    @Test
    fun `clear 无条件清空`() {
        NIMTeamMemberCache.acquire("team1")
        NIMTeamMemberCache.acquire("team1")
        NIMTeamMemberCache.clear()
        assertNull(NIMTeamMemberCache.currentTeamId())
        assertTrue(NIMTeamMemberCache.members.value.isEmpty())
        assertFalse(NIMTeamMemberCache.allLoaded.value)
    }

    @Test
    fun `空 teamId 不建立缓存`() {
        assertFalse(NIMTeamMemberCache.acquire(""))
        assertNull(NIMTeamMemberCache.currentTeamId())
    }

    @Test
    fun `未缓存时读成员返回空 不抛异常`() {
        assertTrue(NIMTeamMemberCache.allMembers("team1").isEmpty())
        assertNull(NIMTeamMemberCache.memberOf("team1", "acc1"))
    }

    @Test
    fun `缓存别的群时读本群返回空 不串群`() {
        NIMTeamMemberCache.acquire("team1")
        assertTrue(NIMTeamMemberCache.allMembers("team2").isEmpty())
        assertNull(NIMTeamMemberCache.memberOf("team2", "acc1"))
    }

    @Test
    fun `初始状态 members 为空 allLoaded 为假`() {
        assertTrue(NIMTeamMemberCache.members.value.isEmpty())
        assertFalse(NIMTeamMemberCache.allLoaded.value)
    }

    @Test
    fun `清空后 members 与 allLoaded 一并重置`() {
        NIMTeamMemberCache.acquire("team1")
        NIMTeamMemberCache.clear()
        assertTrue(NIMTeamMemberCache.members.value.isEmpty())
        assertFalse(NIMTeamMemberCache.allLoaded.value)
    }
}
