package com.netease.yunxin.kit.chatcore.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The priority and details of "name resolution" in group notifications.
 *
 * ## Why must it be crucified?
 *
 * 2026-12-11 Users reported two consecutive rounds of feedback that "the user ID is still displayed in the notification message."
 * There are two root causes, both of which are locked here:
 *
 * 1. **Read-only group nickname** (`teamNick`), if the user does not set a group nickname, the id will be returned
 *    → The correct priority is `group nickname > user nickname > id`
 * 2. **Only use accountId, no resolver**
 *    →Both the operator and the operated person must go through name resolution
 *
 * Rules for old projects `ChatUserCache.getNickname` / `TeamMemberCache.getNickname`:
 * The cache has not actively initiated an asynchronous request. This time it will be displayed using the id, and will be refreshed by the callback after checking.
 */
class NotificationNamePriorityTest {

    /** Simulate the three-layer parsing of ViewModel: parsed → group cache → none */
    private class FakeResolver(
        val resolved: Map<String, String> = emptyMap(),
        val cache: Map<String, String> = emptyMap(),
        val remote: Map<String, String> = emptyMap(),
    ) {
        /** What can be obtained by synchronization (layer ①②) */
        fun syncNameOf(id: String): String? =
            resolved[id]?.takeIf { it.isNotBlank() }
                ?: cache[id]?.takeIf { it.isNotBlank() }

        /** Do you still need to check asynchronously? */
        fun needsRemote(id: String): Boolean = syncNameOf(id) == null && remote.containsKey(id)

        /** Obtained after asynchronous checking */
        fun remoteNameOf(id: String): String? =
            remote[id]?.takeIf { it.isNotBlank() }
    }

    private fun render(
        operator: String,
        targets: List<String>,
        nameOf: (String) -> String?,
    ): String {
        // Simulate the value order of NotificationTextResolver.build:
        // If there is a name, use the name; if not, use the id.
        val op = nameOf(operator) ?: operator
        val ts = targets.map { nameOf(it) ?: it }
        return TeamNotificationText.build(
            type = TeamNotificationText.Type.INVITE,
            operatorName = op,
            targetNames = ts,
            updated = null,
            chatBanned = false,
            isAdvancedTeam = true,
            res = FakeRes,
        ).text
    }

    @Test
    fun `群昵称命中时用群昵称`() {
        val r = FakeResolver(cache = mapOf("zs" to "张三"))
        assertEquals("张三", r.syncNameOf("zs"))
    }

    @Test
    fun `已解析缓存优先于群缓存`() {
        // resolvedNames is the equivalent of "check once and remember" in old projects
        val r = FakeResolver(
            resolved = mapOf("zs" to "张三(已解析)"),
            cache = mapOf("zs" to "张三(群昵称)"),
        )
        assertEquals("张三(已解析)", r.syncNameOf("zs"))
    }

    @Test
    fun `都没有时需要异步查`() {
        val r = FakeResolver(remote = mapOf("ls" to "李四"))
        assertEquals(null, r.syncNameOf("ls"))
        assertTrue("不在缓存里，必须异步查", r.needsRemote("ls"))
    }

    @Test
    fun `异步查到后用查到的名字`() {
        val r = FakeResolver(remote = mapOf("ls" to "李四"))
        assertEquals("李四", r.remoteNameOf("ls"))
    }

    @Test
    fun `异步也查不到时渲染出 id - 这是用户看到的现象`() {
        val r = FakeResolver()
        val text = render("zhangsan001", listOf("lisi002"), r::syncNameOf)
        assertTrue("拿不到名字时显示 id 是**预期兜底**，但不能永远是 id", text.contains("zhangsan001"))
        assertTrue(text.contains("lisi002"))
    }

    @Test
    fun `异步查完后同一段文案变成名字`() {
        val r = FakeResolver(remote = mapOf("zhangsan001" to "张三", "lisi002" to "李四"))
        val before = render("zhangsan001", listOf("lisi002"), r::syncNameOf)
        val after = render("zhangsan001", listOf("lisi002")) { r.syncNameOf(it) ?: r.remoteNameOf(it) }
        assertTrue("首帧显示 id", before.contains("zhangsan001"))
        assertTrue("刷新后显示名字", after.contains("张三"))
        assertTrue("被操作人也要刷新", after.contains("李四"))
        assertFalse("刷新后不该再出现 id", after.contains("zhangsan001"))
    }

    @Test
    fun `操作人也必须过 resolver - 本轮的根因`() {
        // Previously operatorName used notification.operatorName (= id) directly,
        // Only targetNames has passed the resolver → the operator column on the interface is always id
        val r = FakeResolver(cache = mapOf("op1" to "王五"))
        val text = render("op1", emptyList(), r::syncNameOf)
        assertTrue("操作人必须显示名字", text.contains("王五"))
        assertFalse("不能显示操作人 id", text.contains("op1"))
    }

    @Test
    fun `多个被操作人全部解析`() {
        val r = FakeResolver(cache = mapOf("a" to "甲", "b" to "乙", "c" to "丙"))
        val text = render("a", listOf("b", "c"), r::syncNameOf)
        assertTrue(text.contains("乙"))
        assertTrue(text.contains("丙"))
        assertTrue("多个人用逗号分隔", text.contains("乙,丙"))
    }

    @Test
    fun `空名字视为没有 - 不能渲染空串`() {
        val r = FakeResolver(cache = mapOf("x" to "  "))
        assertEquals("空白名字等同没查到", null, r.syncNameOf("x"))
    }

    private object FakeRes : TeamNotificationText.Resources {
        override fun get(key: String): String = "[$key]"
        override fun format(key: String, vararg args: String): String = "[$key]" + args.joinToString("｜")
    }
}
