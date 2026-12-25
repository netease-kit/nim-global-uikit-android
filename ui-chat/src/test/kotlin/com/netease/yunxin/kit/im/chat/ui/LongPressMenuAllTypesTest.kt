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
 * Check long press menu by type，**Align old projects**functional logic。
 *
 * ## Reference source
 *
 * old project：`chatkit-ui/.../factory/ChatPopActionFactory.java`
 * of `getMessageActions(Context, ChatMessageBean)`。
 *
 * That's the long press menu**sole source of truth**，new project `LongPressAction.isAllowedFor`
 * Benchmark it item by item。This test「Benchmarking results」solidify into assertion，
 * Avoid inadvertent deviations when changing rules in the future。
 *
 * ## Branch structure of old projects
 *
 * ```java
 * if (hasErrorCode) {
 *         actions.add(Delete)
 * } else if (sendingState == FAILED || SENDING || viewType == INVALID) {
 *         addCopyActionIfNeed()   // Only text is not empty
 *         actions.add(Delete)
 *         actions.add(MultiSelect)
 *         addPluginTextActionIfNeed()
 * } else {
 *         if (messageType == AUDIO) actions.add(VoicePlay)
 *         if (viewType == nrtc_netcall) {
 *                 actions.add(Delete); actions.add(MultiSelect)
 *         } else {
 *                 addCopyActionIfNeed()          // text / rich text
 *                 actions.add(Reply)
 *                 if (viewType != audio) actions.add(Transmit)
 *                 if (enablePin) actions.add(Pin)
 *                 actions.add(Delete)
 *                 if (!isReceived) actions.add(Recall)
 *                 actions.add(MultiSelect)
 *                 if (enableCollection) actions.add(Collect)
 *                 if (enableTop && TEAM) actions.add(TopSticky)
 *                 if (TEXT && Not empty && received && non-streaming) actions.add(Translate)
 *                 addPluginTextActionIfNeed()
 *         }
 * }
 * ```
 *
 * ## Known differences for new projects（User has ruled）
 *
 * | item | old project | new project | ruling |
 * |---|---|---|---|
 * | Withdrawn | No menu at all | Delete + More | User approval（Reserved for deletion） |
 * | Translate/Hide translation | Reserve | Remove | User 2026-12-09「Keep removing」 |
 * | Collect to notice | allow | prohibited | v4 Checklist「Non-limited notice」，from list |
 */
class LongPressMenuAllTypesTest {

    private val m = ChatMetrics.LongPressMenu

    private fun msg(
        content: Content,
        isSelf: Boolean = false,
        status: MessageStatus = MessageStatus.SUCCESS,
        revoked: String = "",
    ) = NIMessage(
        key = "k",
        messageClientId = "c",
        messageServerId = "s",
        conversationId = "p2p1",
        conversationType = ConversationType.P2P,
        senderId = "u1",
        senderName = "Lucas",
        senderAvatar = "",
        createTime = 0L,
        isSelf = isSelf,
        status = status,
        progress = 100,
        content = content,
        revoked = revoked.isNotBlank(),
        revokedTip = revoked,
    )

    private fun all(mm: NIMessage) =
        m.primaryActionsFor(mm) + m.otherActionsFor(mm)

    // ══ Various types of structures ══════════════════════════════════════

    // Parameter press NIMessage.kt Fill in the actual signature（Don't guess）
    private val text = Content.Text("hello")
    private val emptyText = Content.Text("   ")
    private val image = Content.Image(url = "http://a", path = "", width = 100, height = 100)
    private val audio = Content.Audio(url = "http://a", path = "/a", durationMs = 3000L)
    private val video = Content.Video(
        url = "http://v", path = "", width = 100, height = 100, durationMs = 5000L,
    )
    private val file = Content.File(url = "http://f", path = "", name = "a.pdf", size = 1024L)
    private val sticker = Content.Sticker(url = "http://s")
    private val tip = Content.Tip("系统提示")
    private val notification = Content.Notification("通知")
    private val call = Content.Call(text = "通话结束", durationMs = 3000L)
    private val unsupported = Content.Unsupported(rawType = "-1")

    // ══ text ══════════════════════════════════════════════

    @Test
    fun `文本-收到的-完整菜单`() {
        val a = all(msg(text))
        // old project：Copy + Reply + Transmit + Delete + MultiSelect (+ Pin/Collect Depends on configuration)
        assertTrue("复制", LongPressAction.Copy in a)
        assertTrue("回复", LongPressAction.Reply in a)
        assertTrue("转发", LongPressAction.Forward in a)
        assertTrue("删除", LongPressAction.Delete in a)
        assertTrue("多选", LongPressAction.MultiSelect in a)
        assertTrue("标记", LongPressAction.Mark in a)
        assertTrue("收藏", LongPressAction.Collect in a)
        assertFalse("对方的不能撤回（老工程 !isReceivedMessage）",
            LongPressAction.Unsend in a)
        assertFalse("翻译已按用户要求移除", LongPressAction.Translate in a)
    }

    @Test
    fun `文本-自己发的-可撤回不可翻译`() {
        val a = all(msg(text, isSelf = true))
        assertTrue("自己发的可撤回", LongPressAction.Unsend in a)
        assertFalse("翻译只给收到的（老工程 isReceivedMessage）",
            LongPressAction.Translate in a)
        assertFalse("隐藏译文同样只给收到的",
            LongPressAction.HideTranslation in a)
    }

    @Test
    fun `文本-空内容-不出现复制`() {
        // old project addCopyActionIfNeed：!TextUtils.isEmpty(text) Caijia
        assertFalse(LongPressAction.Copy in all(msg(emptyText)))
    }

    // ══ Voice ══════════════════════════════════════════════

    @Test
    fun `语音-不出现转发和已移除的转文字`() {
        // old project：if (viewType != audio) Caijia Transmit
        val a = all(msg(audio))
        assertFalse("语音不能转发（老工程 viewType != audio 才加转发）",
            LongPressAction.Forward in a)
        assertFalse("语音转文字菜单项已按用户 2026-12-24 整体移除",
            LongPressAction.entries.any { it.name == "VoiceToText" })
        assertFalse("语音不出现复制", LongPressAction.Copy in a)
        assertTrue("语音可删除", LongPressAction.Delete in a)
        assertTrue("语音可回复", LongPressAction.Reply in a)
    }

    @Test
    fun `语音-自己发的可撤回`() {
        assertTrue(LongPressAction.Unsend in all(msg(audio, isSelf = true)))
    }

    // ══ pictures / video / File / expression ═══════════════════════

    @Test
    fun `图片-可转发不用复制`() {
        // old project Copy only give text with richtext
        val a = all(msg(image))
        assertFalse("图片不出现复制", LongPressAction.Copy in a)
        assertTrue("图片可转发", LongPressAction.Forward in a)
        assertTrue(LongPressAction.Delete in a)
        assertTrue(LongPressAction.Reply in a)
    }

    @Test
    fun `视频-可转发`() {
        val a = all(msg(video))
        assertTrue(LongPressAction.Forward in a)
        assertFalse(LongPressAction.Copy in a)
    }

    @Test
    fun `文件-可转发`() {
        val a = all(msg(file))
        assertTrue(LongPressAction.Forward in a)
        assertFalse(LongPressAction.Copy in a)
    }

    @Test
    fun `表情-可转发`() {
        val a = all(msg(sticker))
        assertTrue(LongPressAction.Forward in a)
    }

    // ══ call ══════════════════════════════════════════════

    @Test
    fun `通话-不转发 —— 老工程 netcall 分支只给删除与多选`() {
        // old project：if (viewType == nrtc_netcall) { Delete; MultiSelect }
        val a = all(msg(call))
        assertTrue("通话可删除", LongPressAction.Delete in a)
        assertTrue("通话可多选", LongPressAction.MultiSelect in a)
        assertFalse("通话不能转发", LongPressAction.Forward in a)
        assertFalse("通话不能回复", LongPressAction.Reply in a)
    }

    // ══ Tips / Notification ═══════════════════════════════════════

    @Test
    fun `提示-对齐老工程 回复删除多选`() {
        // Old project pair TIP No separate judgment，go「Others」branch：
        // Reply + Delete + MultiSelect
        val a = all(msg(tip))
        assertEquals(
            "提示消息应为 回复/更多 + 二级删除/多选",
            listOf(
                LongPressAction.Reply,
                LongPressAction.More,
                LongPressAction.Delete,
                LongPressAction.MultiSelect,
            ),
            a,
        )
    }

    @Test
    fun `通知-对齐老工程 回复删除多选`() {
        // Notifications in old projects are also inherited ChatBaseMessageViewHolder，
        // messageContainer long press**No type judgment**，So you can also press and hold。
        val a = all(msg(notification))
        assertEquals(
            "通知消息应为 回复/更多 + 二级删除/多选",
            listOf(
                LongPressAction.Reply,
                LongPressAction.More,
                LongPressAction.Delete,
                LongPressAction.MultiSelect,
            ),
            a,
        )
    }

    @Test
    fun `通知不可收藏 —— 从 v4 清单而非老工程`() {
        // ⚠️ This is**Known differences**：old project getCollectionAction Unconditional addition，
        // new project press v4 Checklist「Non-limited notice」prohibited。
        // documented，To prevent someone from working on old projects in the future「Repair」。
        assertFalse(LongPressAction.Collect in all(msg(notification)))
        assertFalse(LongPressAction.Collect in all(msg(tip)))
    }

    // ══ Type not supported ════════════════════════════════════════

    @Test
    fun `不支持类型-仍可删除`() {
        // The old project takes the normal branch for customized messages.，Just not dealt with specifically
        val a = all(msg(unsupported))
        assertTrue("未知类型也要能删掉", LongPressAction.Delete in a)
    }

    // ══ Send status ══════════════════════════════════════════

    @Test
    fun `发送失败-复制更多入口，二级删除多选`() {
        val a = all(msg(text, status = MessageStatus.FAILED))
        assertEquals(
            "发送失败：Copy + More + 二级 Delete/MultiSelect",
            listOf(
                LongPressAction.Copy,
                LongPressAction.More,
                LongPressAction.Delete,
                LongPressAction.MultiSelect,
            )
                .sortedBy { it.ordinal },
            a.sortedBy { it.ordinal },
        )
        assertTrue("失败消息需要更多入口承载删除/多选",
            LongPressAction.More in a)
    }

    @Test
    fun `发送中-同样只有复制删除多选`() {
        val a = all(msg(text, status = MessageStatus.SENDING))
        assertTrue("发送中需要更多入口承载删除/多选", LongPressAction.More in a)
        assertFalse(LongPressAction.Reply in a)
        assertFalse(LongPressAction.Forward in a)
    }

    // ══ Withdrawn ════════════════════════════════════════════

    @Test
    fun `已撤回-没有任何菜单项 —— 完全对齐老工程`() {
        // old project：`if (messageBean.isRevoked()) return false;` → No menu popup
        // 2026-12-10 User Adjudication「Keep old projects consistent」。
        //
        // Note：MessageRow The withdrawn branch will no longer be uploaded. onLongPress，Double insurance。
        val a = all(msg(text, revoked = "对方撤回了一条消息"))
        assertEquals("撤回消息不应有菜单项", emptyList<LongPressAction>(), a)
    }

    // ══ invariant：All types are within bounds ═══════════════════════════

    @Test
    fun `所有类型的菜单项都在全集表内`() {
        val universe = m.ALL_ORDER.toSet()
        val allContents = listOf(
            text, emptyText, image, audio, video, file, sticker,
            tip, notification, call, unsupported,
        )
        allContents.forEach { c ->
            listOf(false, true).forEach { self ->
                val a = all(msg(c, isSelf = self))
                assertTrue(
                    "内容 ${c::class.simpleName}（isSelf=$self）出现未登记项：${a - universe}",
                    universe.containsAll(a),
                )
            }
        }
    }

    @Test
    fun `任何类型都不会同时出现重复项`() {
        val allContents = listOf(text, image, audio, video, file, sticker, tip, notification, call)
        allContents.forEach { c ->
            val a = all(msg(c))
            assertEquals(
                "${c::class.simpleName} 的菜单出现重复项：$a",
                a.size,
                a.toSet().size,
            )
        }
    }

    @Test
    fun `一级菜单永远含更多 —— 删除能力归入二级`() {
        // Delete/After multiple selections are moved to the second level，Tips/Notifications also need more entrances。
        val normal = listOf(text, image, audio, video, file, sticker, call, unsupported)
        normal.forEach { c ->
            assertTrue(
                "${c::class.simpleName} 的一级应有更多",
                LongPressAction.More in m.primaryActionsFor(msg(c)),
            )
        }
        assertTrue("提示应有更多", LongPressAction.More in m.primaryActionsFor(msg(tip)))
        assertTrue("通知应有更多", LongPressAction.More in m.primaryActionsFor(msg(notification)))
    }
}
