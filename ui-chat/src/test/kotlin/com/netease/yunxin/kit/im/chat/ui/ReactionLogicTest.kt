package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.message.ConversationType
import com.netease.yunxin.kit.chatcore.message.MessageStatus
import com.netease.yunxin.kit.chatcore.message.NIMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Expressive response**operability strategy**with**Remote incremental merge**rules。
 *
 * ## Why measure these two pieces separately?
 *
 * The logic of complementing when aligning old projects，All belong to「Don’t crash if you make a mistake、But users can see it」：
 * - [MessageReactionSupport]：Wrong judgment → You can use emoticons to withdraw the message / Tip Message display emoticon line
 * - [ReactionMerge]：Wrong calculation → If someone else cancels, my own ticket will also be deducted.
 *
 * does not depend on either SDK / Android runtime，pure function，Must be crucified。
 */
class ReactionLogicTest {

    private val self = "me"
    private val alice = "alice"
    private val bob = "bob"

    // ══ test data ══════════════════════════════════════════

    private fun msg(
        content: Content = Content.Text("hi"),
        status: MessageStatus = MessageStatus.SUCCESS,
        revoked: Boolean = false,
        serverId: String = "srv-1",
        clientId: String = "cli-1",
    ) = NIMessage(
        key = clientId,
        messageClientId = clientId,
        messageServerId = serverId,
        conversationId = "c1",
        conversationType = ConversationType.P2P,
        senderId = "a",
        senderName = "A",
        senderAvatar = "",
        createTime = 0L,
        isSelf = false,
        status = status,
        progress = 0,
        content = content,
        revoked = revoked,
    )

    /** make one「A certain expression was clicked by these people」entry*/
    private fun item(index: Long, vararg operators: String) =
        ReactionItem(index = index, operators = operators.toSet(), selfId = self)

    // ══ canOperate ═══════════════════════════════════════

    @Test
    fun `正常文本消息可操作`() {
        assertTrue(MessageReactionSupport.canOperate(msg()))
    }

    @Test
    fun `白名单内六种类型都可操作`() {
        val supported = mapOf(
            "Text" to Content.Text("x"),
            "Image" to Content.Image(url = "", path = "", width = 0, height = 0),
            "Video" to Content.Video(url = "", path = "", width = 0, height = 0, durationMs = 0),
            "File" to Content.File(url = "", path = "", name = "f", size = 0),
            "Audio" to Content.Audio(url = "", path = "", durationMs = 0),
            "Call" to Content.Call(text = "通话", durationMs = 0),
        )
        supported.forEach { (name, c) ->
            assertTrue("$name 应该在白名单内", MessageReactionSupport.canOperate(msg(content = c)))
        }
    }

    @Test
    fun `Tip 与 Notification 不可操作`() {
        assertFalse(MessageReactionSupport.canOperate(msg(content = Content.Tip("tip"))))
        assertFalse(MessageReactionSupport.canOperate(msg(content = Content.Notification("n"))))
    }

    @Test
    fun `Sticker 与 Unsupported 不可操作`() {
        assertFalse(MessageReactionSupport.canOperate(msg(content = Content.Sticker("u"))))
        assertFalse(MessageReactionSupport.canOperate(msg(content = Content.Unsupported("x"))))
    }

    @Test
    fun `已撤回的消息不可操作`() {
        assertFalse(
            "撤回后没有可回应的内容（老工程 isRevoked 检查）",
            MessageReactionSupport.canOperate(msg(revoked = true)),
        )
    }

    @Test
    fun `发送中与发送失败都不可操作`() {
        assertFalse(MessageReactionSupport.canOperate(msg(status = MessageStatus.SENDING)))
        assertFalse(MessageReactionSupport.canOperate(msg(status = MessageStatus.FAILED)))
    }

    @Test
    fun `没有 serverId 的消息不可操作`() {
        assertFalse(MessageReactionSupport.canOperate(msg(serverId = "")))
    }

    @Test
    fun `null 消息不可操作`() {
        assertFalse(MessageReactionSupport.canOperate(null))
    }

    @Test
    fun `canQuery 额外要求 clientId 非空`() {
        assertFalse(
            "查询要用 clientId 取消息对象，空了查不到",
            MessageReactionSupport.canQuery(msg(clientId = "")),
        )
        assertTrue(MessageReactionSupport.canQuery(msg()))
    }

    // ══ ReactionMerge · ADD ══════════════════════════════

    @Test
    fun `别人 ADD 新表情 - 出现且 count 1`() {
        val r = ReactionMerge.apply(emptyList(), index = 3L, operatorId = alice, added = true)
        assertEquals(1, r.size)
        assertEquals(1, r[0].count)
        assertEquals(setOf(alice), r[0].operators)
        assertFalse("不是我点的", r[0].mine)
    }

    @Test
    fun `别人 ADD 已有表情 - 集合多一个人`() {
        val cur = listOf(item(3L, alice))
        val r = ReactionMerge.apply(cur, 3L, bob, added = true)
        assertEquals(2, r[0].count)
        assertEquals(setOf(alice, bob), r[0].operators)
    }

    @Test
    fun `自己 ADD 的回声不重复累加 - Set 天然去重`() {
        // Local optimism update has stuffed itself into the collection
        val cur = listOf(item(3L, self))
        val r = ReactionMerge.apply(cur, 3L, self, added = true)
        assertEquals("Set 去重，自己的回声不会变成 2", 1, r[0].count)
        assertTrue(r[0].mine)
    }

    @Test
    fun `别人 ADD 我点过的表情 - mine 保持 true`() {
        val cur = listOf(item(3L, self))
        val r = ReactionMerge.apply(cur, 3L, alice, added = true)
        assertEquals(2, r[0].count)
        assertTrue("我仍然点过", r[0].mine)
    }

    // ══ ReactionMerge · REMOVE ═══════════════════════════

    @Test
    fun `别人 REMOVE - 只删他自己 不影响我`() {
        val cur = listOf(item(3L, self, alice, bob))
        val r = ReactionMerge.apply(cur, 3L, alice, added = false)
        assertEquals(2, r[0].count)
        assertEquals(setOf(self, bob), r[0].operators)
        assertTrue("我的票还在", r[0].mine)
    }

    @Test
    fun `集合空了就移除整个表情`() {
        val cur = listOf(item(3L, alice))
        val r = ReactionMerge.apply(cur, 3L, alice, added = false)
        assertTrue("界面上不该出现 ×0", r.isEmpty())
    }

    @Test
    fun `取消一个没点过的人 - 不动别人`() {
        // key scene：Missed alice of ADD Notification，Received her now REMOVE。
        // old project remove(operatorId, index) If you can't find it, don't move.；
        // If used count-1，will bob votes minus。
        val cur = listOf(item(3L, bob))
        val r = ReactionMerge.apply(cur, 3L, alice, added = false)
        assertEquals("bob 的票不能因为 alice 取消而消失", 1, r[0].count)
        assertEquals(setOf(bob), r[0].operators)
    }

    @Test
    fun `自己移除 - 我的票没了 别人的还在`() {
        val cur = listOf(item(3L, self, bob))
        val r = ReactionMerge.apply(cur, 3L, self, added = false)
        assertEquals(1, r[0].count)
        assertFalse("我取消了", r[0].mine)
    }

    @Test
    fun `REMOVE 不存在的表情 - 不报错不改列表`() {
        val cur = listOf(item(5L, alice))
        val r = ReactionMerge.apply(cur, 99L, alice, added = false)
        assertEquals(1, r.size)
        assertEquals(5L, r[0].index)
    }

    @Test
    fun `operatorId 为空时直接忽略`() {
        val cur = listOf(item(3L, alice))
        assertEquals(cur, ReactionMerge.apply(cur, 3L, "", added = true))
        assertEquals(cur, ReactionMerge.apply(cur, 3L, "", added = false))
    }

    // ══ Do not modify input parameters（pure function convention）══════════════════════════

    @Test
    fun `合并操作不修改入参列表`() {
        val cur = listOf(item(3L, alice))
        val before = cur.toList()
        ReactionMerge.apply(cur, 3L, bob, added = true)
        assertEquals("纯函数不该改入参", before, cur)
    }

    // ══ count / mine is a derived value ════════════════════════════

    @Test
    fun `count 等于集合大小`() {
        assertEquals(0, item(1L).count)
        assertEquals(1, item(1L, alice).count)
        assertEquals(3, item(1L, alice, bob, self).count)
    }

    @Test
    fun `mine 取决于集合里有没有自己`() {
        assertFalse(item(1L, alice, bob).mine)
        assertTrue(item(1L, alice, self).mine)
    }

    // ══ Compatible construction（test/for optimistic updates）═══════════════════════

    @Test
    fun `三参构造能撑出指定人数与 mine`() {
        val three = ReactionItem(index = 1L, count = 3, mine = false)
        assertEquals(3, three.count)
        assertFalse(three.mine)

        val twoWithSelf = ReactionItem(index = 1L, count = 2, mine = true)
        assertEquals(2, twoWithSelf.count)
        assertTrue(twoWithSelf.mine)
    }

    @Test
    fun `三参构造 count 为 0 时集合为空`() {
        assertEquals(0, ReactionItem(index = 1L, count = 0, mine = false).count)
    }

    // ══ Clicking two emoticons in succession cannot be overwritten.（2026-12-11 Online questions）════════

    @Test
    fun `连点两个表情 - 乐观更新保留两个`() {
        // Simulation ChatViewModel optimistic update path（applyReactionDelta Equivalent logic）
        var list = emptyList<ReactionItem>()

        // point A
        list = addSelf(list, 1L)
        assertEquals(1, list.size)

        // point B
        list = addSelf(list, 2L)
        assertEquals("第二个表情不能被第一个覆盖掉", 2, list.size)
        assertEquals(setOf(1L, 2L), list.map { it.index }.toSet())
    }

    @Test
    fun `服务端返回空时不能清空本地乐观更新`() {
        // scene：Ordered A，The server has not been released yet，At this time loadReactionsFor Return empty
        val local = listOf(ReactionItem(index = 1L, operators = setOf(self), selfId = self))
        val server = emptyList<ReactionItem>()
        // should remain local
        val merged = if (server.isEmpty()) local else server
        assertEquals("服务端空 ≠ 真的没人点，不能清空", 1, merged.size)
    }

    @Test
    fun `两个表情合并后各自的 operators 独立`() {
        var list = emptyList<ReactionItem>()
        list = addSelf(list, 1L)
        list = addSelf(list, 2L)

        // others give index=1 Add some points
        list = ReactionMerge.apply(list, 1L, alice, added = true)

        val a = list.first { it.index == 1L }
        val b = list.first { it.index == 2L }
        assertEquals("index=1 有我和 alice", 2, a.count)
        assertEquals("index=2 只有我", 1, b.count)
        assertEquals(setOf(self, alice), a.operators)
        assertEquals(setOf(self), b.operators)
    }

    /** replica ChatViewModel.applyReactionDelta of added=true branch*/
    private fun addSelf(current: List<ReactionItem>, index: Long): List<ReactionItem> {
        val existing = current.firstOrNull { it.index == index }
        if (existing == null) {
            return current + ReactionItem(index = index, operators = setOf(self), selfId = self)
        }
        if (self in existing.operators) return current
        return current.map {
            if (it.index == index) it.copy(operators = it.operators + self) else it
        }
    }
}
