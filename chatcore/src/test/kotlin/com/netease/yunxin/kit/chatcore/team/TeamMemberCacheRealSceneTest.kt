package com.netease.yunxin.kit.chatcore.team

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * **Real usage scenarios** of group member cache.
 *
 * ## Prerequisite (clarified by user 2026-12-11)
 *
 * > "There will only be one group chat page"
 *
 * The group member page is entered from the group chat page, and the teamId is taken directly from the current chat page.
 * （`TeamMemberListScreen(teamId = route.teamId)`），
 * So **the teamId of the two pages is always the same**.
 *
 * There are only two forms of real page stacks:
 * ```
 * Group A chat page → acquire(A)
 * Group A chat page → Group A member page → acquire(A) again (same as teamId, reused)
 * ```
 *
 * Therefore, a single slot + reference count is enough, and there is no need for multiple groups to coexist.
 * These tests nail "behavior in real scenarios" to prevent future modifications.
 */
class TeamMemberCacheRealSceneTest {

    @After
    fun tearDown() = NIMTeamMemberCache.clear()

    @Test
    fun `群A聊天页 + 群A成员页 - 共用同一份引用`() {
        NIMTeamMemberCache.acquire("teamA")
        assertEquals("聊天页占用后 ref=1", 1, NIMTeamMemberCache.debugRefCount())

        // Enter the member page from the chat page: same teamId → reuse, no reconstruction
        NIMTeamMemberCache.acquire("teamA")
        assertEquals("成员页进来后 ref=2，且是同一份缓存", 2, NIMTeamMemberCache.debugRefCount())
        assertEquals("teamA", NIMTeamMemberCache.currentTeamId())
    }

    @Test
    fun `退出成员页 缓存必须保留给聊天页`() {
        NIMTeamMemberCache.acquire("teamA") // chat page
        NIMTeamMemberCache.acquire("teamA") // Member page
        NIMTeamMemberCache.release("teamA") // Exit member page

        assertEquals("聊天页还在，ref=1", 1, NIMTeamMemberCache.debugRefCount())
        assertEquals("缓存不能被清掉", "teamA", NIMTeamMemberCache.currentTeamId())
    }

    @Test
    fun `全部退出后清理`() {
        NIMTeamMemberCache.acquire("teamA")
        NIMTeamMemberCache.acquire("teamA")
        NIMTeamMemberCache.release("teamA")
        NIMTeamMemberCache.release("teamA")

        assertEquals(0, NIMTeamMemberCache.debugRefCount())
        assertNull("归零应清理", NIMTeamMemberCache.currentTeamId())
        assertTrue(NIMTeamMemberCache.members.value.isEmpty())
    }

    @Test
    fun `反复进出成员页 计数不漂移`() {
        NIMTeamMemberCache.acquire("teamA") // Chat page ref=1
        repeat(5) {
            NIMTeamMemberCache.acquire("teamA") // Enter member page
            NIMTeamMemberCache.release("teamA") // Member withdrawal page
        }
        assertEquals("进进出出 5 次后仍是聊天页的 1", 1, NIMTeamMemberCache.debugRefCount())
        assertEquals("teamA", NIMTeamMemberCache.currentTeamId())
    }

    @Test
    fun `空 teamId 不占用缓存`() {
        assertEquals(false, NIMTeamMemberCache.acquire(""))
        assertNull(NIMTeamMemberCache.currentTeamId())
        assertEquals(0, NIMTeamMemberCache.debugRefCount())
    }

    @Test
    fun `release 未知群不崩也不影响当前群`() {
        NIMTeamMemberCache.acquire("teamA")
        NIMTeamMemberCache.release("teamX")
        assertEquals("teamA", NIMTeamMemberCache.currentTeamId())
        assertEquals(1, NIMTeamMemberCache.debugRefCount())
    }

    @Test
    fun `查询非当前群返回空 - 不串数据`() {
        NIMTeamMemberCache.acquire("teamA")
        assertTrue(NIMTeamMemberCache.allMembers("teamB").isEmpty())
        assertNull(NIMTeamMemberCache.memberOf("teamB", "u1"))
        assertTrue(NIMTeamMemberCache.membersOf("teamB", listOf("u1")).isEmpty())
    }

    @Test
    fun `clear 清空`() {
        NIMTeamMemberCache.acquire("teamA")
        NIMTeamMemberCache.acquire("teamA")
        NIMTeamMemberCache.clear()
        assertNull(NIMTeamMemberCache.currentTeamId())
        assertEquals(0, NIMTeamMemberCache.debugRefCount())
    }
}
