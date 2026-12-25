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
 * Long press menu「which items appear」constraints。
 *
 * ## why these had to be crucified
 *
 * The menu item's filtering logic has no visible algorithmic features——One more item and one less item are displayed normally on the interface.，
 * Users will only feel「Something is missing」But can't tell clearly。Once subsequent changes break a branch
 * （For example, it is also displayed for voice messages.「Copy」），compile、lint、Invisible to the naked eye。
 *
 * ## authoritative source
 *
 * Compare old projects item by item `chatkit-ui`
 * `src/main/java/.../ui/factory/ChatPopActionFactory.java`
 * of `getMessageActions()` branch（Not a guess，Not a photo either v4 List description——
 * both in「Whether deletion is limited to your own」There are differences in，Subject to the implementation of the old project，see
 * [LongPressAction.Delete] Comment）。
 *
 * v4 Feature List No. 138–154 line regulations「Message long press menu（17 item）」，This file is fixed
 * Enumeration quantity = 17，Prevent someone from deleting an item without reporting an error。
 */
class LongPressMenuActionsTest {

    private fun msg(
        content: Content,
        isSelf: Boolean = false,
        status: MessageStatus = MessageStatus.SUCCESS,
        type: ConversationType = ConversationType.P2P,
        revoked: String = "",
    ) = NIMessage(
        key = "k",
        messageClientId = "c",
        messageServerId = "s",
        conversationId = if (type == ConversationType.TEAM) "team1" else "p2p1",
        conversationType = type,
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

    /** First level menu（Reply / forward / Delete / Withdraw / More）*/
    private fun primary(m: NIMessage) = ChatMetrics.LongPressMenu.primaryActionsFor(m)

    /** Secondary menu（Copy / mark / Multiple choice / Collection / Advanced items）*/
    private fun secondary(m: NIMessage) = ChatMetrics.LongPressMenu.otherActionsFor(m)

    /**
     * Level 1 + secondary merger（Maintain the relative order within each）。
     *
     * used for「Can this message be done? X」this type of judgment——X At which level should assertions not be affected?。
     */
    private fun actions(m: NIMessage) = primary(m) + secondary(m)

    // ── Enumeration integrity ──────────────────────────────────────────────

    @Test
    fun `枚举恰好 12 项`() {
        // v4 List No. 138–154 Line up 17 Article，But the same file「Feature removed」table
        // No. 77–79 line reads「Remove pinned message bar」——That's not the operation in the long press menu，
        // But the permanent banner at the top of the group。
        //
        // ⚠️ Be careful not to confuse：What was removed was「Pinned message strip（TopSticky）」，
        // 「mark / Unmark（Mark，Personal bookmarks）」**Reserve**（No. 145 OK）。
        // 2026-12-08 The user decided to remove「Make a call」（Project None RTC Ability），15 → 14
        // 17 − pin to top 2 − Make a call 1 − Voice playback 1 − forward translation 1 + 「More」1 = 13
        //
        // Voice playback：The bubble itself is the play button，There are duplicate entries in the menu
        // forward translation：Dependent forwarding selection page（Not done），and the user did not mention this variant
        // speech to text：User 2026-12-24 Request to add menu items and remove related code resources as a whole
        assertEquals(
            "上一版 13 项，再移除语音转文字 = 12",
            12,
            LongPressAction.entries.size,
        )
    }

    @Test
    fun `三张表必须覆盖全部枚举，不重不漏`() {
        // List unlike when That has compile-time exhaustive checking，New enumeration values are easily missed，
        // The missing performance is「You will never see this item in the menu」——The logic is written but the user cannot click it。
        //
        // ## 2026-12-09 Add third table REMOVED_ORDER
        //
        // User requirements「Remove translation button from secondary menu」。But the enumeration value cannot be deleted——
        // Business distribution and embedding points are still referencing it.。So list it separately「Removed」table，
        // Let the invariants continue to hold：Enumeration complete set = Level 1 ∪ Level 2 ∪ Removed。
        val all = ChatMetrics.LongPressMenu.ALL_ORDER
        val removed = ChatMetrics.LongPressMenu.REMOVED_ORDER
        val union = (all + removed).toSet()

        assertEquals("一级+二级不能有重复项", all.size, all.toSet().size)
        assertEquals(
            "枚举全集与三张表的并集必须相同，差集 = 永远不会显示的项",
            LongPressAction.entries.toSet(),
            union,
        )
        assertEquals(
            "已移除表也不能与渲染表重叠",
            0,
            (all.toSet() intersect removed.toSet()).size,
        )
    }

    @Test
    fun `翻译与隐藏译文已不在任何渲染表里`() {
        val rendered = ChatMetrics.LongPressMenu.ALL_ORDER.toSet()
        assertFalse("翻译已移除（用户 2026-12-09）", LongPressAction.Translate in rendered)
        assertFalse("隐藏译文随之移除", LongPressAction.HideTranslation in rendered)
        // but still REMOVED_ORDER inside，Ensure that enumeration is not lost
        val removed = ChatMetrics.LongPressMenu.REMOVED_ORDER
        assertTrue(LongPressAction.Translate in removed)
        assertTrue(LongPressAction.HideTranslation in removed)
    }

    // ── Two level menu（User 2026-12-08 Specify）─────────────────────────

    @Test
    fun `一级菜单固定五项且顺序为用户指定的顺序`() {
        // User 2026-12-22 Specify：「Reply forward Copy Withdraw More」
        assertEquals(
            "文本消息的一级菜单",
            // The other party’s message cannot be withdrawn，So the first level is these four items
            listOf(
                LongPressAction.Reply,
                LongPressAction.Forward,
                LongPressAction.Copy,
                LongPressAction.More,
            ),
            primary(msg(Content.Text("hello"))),
        )
    }

    @Test
    fun `二级菜单前四项是用户点名的删除-标记-多选-收藏`() {
        // User 2026-12-22 Specify：More expanded to Delete/mark/Multiple choice/Collection
        val a = secondary(msg(Content.Text("hello")))
        assertEquals(
            "二级菜单前四项必须是用户指定的顺序",
            listOf(
                LongPressAction.Delete,
                LongPressAction.Mark,
                LongPressAction.MultiSelect,
                LongPressAction.Collect,
            ),
            a.take(4),
        )
    }

    @Test
    fun `更多只在二级有内容时出现`() {
        // Delete/After multiple selections are moved to the second level，Tips/Notification/Sending failure messages also requires「More」entrance，
        // Otherwise, the deletion ability in the second level will lose its entrance.。There is still no menu when withdrawing a message。
        assertTrue("普通文本有更多", LongPressAction.More in primary(msg(Content.Text("hi"))))
        assertTrue("提示应有更多", LongPressAction.More in primary(msg(Content.Tip("系统"))))
        assertTrue(
            "通知应有更多",
            LongPressAction.More in primary(msg(Content.Notification("通知"))),
        )
        assertFalse(
            "撤回提示没有更多",
            LongPressAction.More in primary(msg(Content.Text("hi"), revoked = "已撤回")),
        )
        assertTrue(
            "发送失败应用更多承载删除/多选",
            LongPressAction.More in primary(
                msg(Content.Text("hi"), status = MessageStatus.FAILED),
            ),
        )
    }

    // ── Compare old engineering branches item by item ──────────────────────────────────────

    @Test
    fun `文本消息-收到的-单聊`() {
        val a = actions(msg(Content.Text("hello")))
        assertTrue("文本可复制", LongPressAction.Copy in a)
        assertTrue("可回复", LongPressAction.Reply in a)
        assertTrue("非语音可转发", LongPressAction.Forward in a)
        assertTrue("可删除", LongPressAction.Delete in a)
        assertFalse("对方的不能撤回", LongPressAction.Unsend in a)
        assertTrue("可多选", LongPressAction.MultiSelect in a)
        assertFalse("翻译已从菜单移除（2026-12-09）", LongPressAction.Translate in a)

    }

    @Test
    fun `文本消息-自己发的`() {
        val a = actions(msg(Content.Text("hi"), isSelf = true))
        assertTrue("可撤回", LongPressAction.Unsend in a)
        assertFalse("翻译只给收到的", LongPressAction.Translate in a)
        assertFalse("译文派生项同样只给收到的", LongPressAction.HideTranslation in a)
    }

    @Test
    fun `语音消息只保留未移除的菜单项`() {
        val a = actions(msg(Content.Audio(url = "", path = "/a", durationMs = 3000)))
        // Voice playback、Speech to text has been removed from the menu（User 2026-12-24）。
        assertEquals(
            listOf(
                LongPressAction.Reply,
                LongPressAction.More,
                LongPressAction.Delete,
                LongPressAction.Mark,
                LongPressAction.MultiSelect,
                LongPressAction.Collect,
            ),
            a,
        )
    }

    @Test
    fun `图片消息不出现复制与翻译，但可转发`() {
        val a = actions(msg(Content.Image(url = "u", path = "", width = 1, height = 1)))
        assertFalse(LongPressAction.Copy in a)
        assertFalse(LongPressAction.Translate in a)
        assertTrue(LongPressAction.Forward in a)
        assertTrue(LongPressAction.Reply in a)
    }

    @Test
    fun `提示与通知消息对齐老工程 —— 回复 删除 多选`() {
        // old project `ChatPopActionFactory.getMessageActions` Yes TIP / Notification
        // **No separate judgment**，they go「Others」branch，Finally got：
        //   Reply + Delete + MultiSelect
        // （Copy Because there is nothing text Be addCopyActionIfNeed skip）
        //
        // 2026-12-09 User：「Refer to the logic in the old project」
        listOf(Content.Tip("t"), Content.Notification("n")).forEach { c ->
            val a = actions(msg(c))
            assertEquals(
                "${c::class.simpleName} 应为 回复/更多 + 二级删除/多选，实际 $a",
                listOf(
                    LongPressAction.Reply,
                    LongPressAction.More,
                    LongPressAction.Delete,
                    LongPressAction.MultiSelect,
                ),
                a,
            )
            assertFalse("提示类不应出现复制（无文本）", LongPressAction.Copy in a)
        }
    }

    @Test
    fun `撤回后的消息没有任何菜单项 —— 对齐老工程`() {
        // old project `ChatBaseFragment.onMessageLongClick`：
        //   if (messageBean.isRevoked()) return false;
        // That is, do not pop up the menu at all。
        //
        // 2026-12-10 User Adjudication「Keep old projects consistent」，So the menu item is empty。
        assertEquals(
            "撤回消息不应有任何菜单项",
            emptyList<LongPressAction>(),
            actions(msg(Content.Text("hi"), revoked = "已撤回")),
        )
    }

    @Test
    fun `发送中与发送失败给复制-更多，二级删除-多选`() {
        listOf(MessageStatus.SENDING, MessageStatus.FAILED).forEach { st ->
            val a = actions(msg(Content.Text("x"), isSelf = true, status = st))
            // Delete/After multiple selections are moved to the second level，More Entrance must be preserved。
            assertEquals(
                "发送中/失败应为 Copy/More + Delete/MultiSelect，实际 $a",
                listOf(
                    LongPressAction.Copy,
                    LongPressAction.More,
                    LongPressAction.Delete,
                    LongPressAction.MultiSelect,
                ),
                a,
            )
        }
    }

    @Test
    fun `空文本不出现复制`() {
        assertFalse(LongPressAction.Copy in actions(msg(Content.Text(""))))
        assertFalse(LongPressAction.Copy in actions(msg(Content.Text("   "))))
    }

    @Test
    fun `翻译与隐藏译文都不再出现在二级菜单`() {
        // ⚠️ This original assertion「Both are mutually exclusive」，2026-12-09 User requirements
        // 「Remove translation button from secondary menu」after，Both are completely de-rendered.。
        //
        // Keep this test instead of deleting it，It's to keep「The user has explicitly requested removal」this fact——
        // If anyone wants to add it back in the future，You will first see this assertion and its comments。
        val m = msg(Content.Text("hello"))
        val withTranslation =
            ChatMetrics.LongPressMenu.otherActionsFor(m.copy(translation = "Hello"))
        val without =
            ChatMetrics.LongPressMenu.otherActionsFor(m)

        listOf("有译文" to withTranslation, "无译文" to without).forEach { (label, list) ->
            assertFalse("$label 时不应有「翻译」", LongPressAction.Translate in list)
            assertFalse("$label 时不应有「隐藏译文」", LongPressAction.HideTranslation in list)
        }
    }

    @Test
    fun `二级菜单同时最多 6 项`() {
        // User 2026-12-08：「Most displayed in Level 26One can still receive it」
        val menu = ChatMetrics.LongPressMenu
        // Try all the message types that can be retrieved，No one should exceed 6
        listOf(
            msg(Content.Text("hello")),
            msg(Content.Text("hello"), isSelf = true),
            msg(Content.Text("hello")).copy(translation = "Hello"),
            msg(Content.Audio(url = "", path = "", durationMs = 1000)),
            msg(Content.Audio(url = "", path = "", durationMs = 1000)).copy(translation = "语音文字"),
            msg(Content.Image(url = "u", path = "", width = 1, height = 1)),
            msg(Content.File(url = "", path = "", name = "a", size = 1)),
            msg(Content.Video(url = "", path = "", width = 1, height = 1, durationMs = 1)),
        ).forEach { m ->
            val a = menu.otherActionsFor(m)
            assertTrue(
                "${m.content::class.simpleName}(self=${m.isSelf},translated=${m.translation.isNotBlank()}) " +
                    "二级有 ${a.size} 项，超过上限 ${menu.SECONDARY_MAX_ITEMS}：$a",
                a.size <= menu.SECONDARY_MAX_ITEMS,
            )
        }
    }

    @Test
    fun `两层各自的顺序都遵循各自的表`() {
        // The order is wrong and cannot be seen on the interface.（Still those items，Just the arrangement is different），
        // But it will be slower for users to find functions，and is inconsistent with the order specified by the user。
        val menu = ChatMetrics.LongPressMenu
        val m = msg(Content.Text("hello"))
        assertEquals(
            "一级顺序必须与 PRIMARY_ORDER 的子序列一致",
            menu.PRIMARY_ORDER.filter { it in primary(m) },
            primary(m),
        )
        assertEquals(
            "二级顺序必须与 OTHER_ORDER 的子序列一致",
            menu.OTHER_ORDER.filter { it in secondary(m) },
            secondary(m),
        )
    }

    @Test
    fun `任何消息的菜单项数都不会超过全集表`() {
        // Keep everything in mind：Ensure that two-level filtering does not create items out of thin air that are not in the collection
        val all = LongPressAction.entries.associateWith { false }
        listOf(
            msg(Content.Text("x")),
            msg(Content.Text("x"), isSelf = true),
            msg(Content.Audio(url = "", path = "", durationMs = 1)),
            msg(Content.File(url = "", path = "", name = "a", size = 1)),
            msg(Content.Video(url = "", path = "", width = 1, height = 1, durationMs = 1)),
            msg(Content.Sticker(url = "u")),
            msg(Content.Call("t", 1)),
            msg(Content.Tip("t")),
            msg(Content.Notification("n")),
            msg(Content.Unsupported("x")),
        ).forEach { m ->
            actions(m).forEach { action ->
                assertTrue(
                    "${m.content::class.simpleName} 产出了不在全集内的项 $action",
                    action in all,
                )
            }
        }
    }

    // ── Menu item wiring status（2026-12-08 complete）─────────────────────────

    @Test
    fun `多选与收藏对各自可用的消息出现`() {
        val text = msg(Content.Text("hello"))
        val a = actions(text)
        assertTrue("文本可多选", LongPressAction.MultiSelect in a)
        assertTrue("文本可收藏", LongPressAction.Collect in a)
    }

    @Test
    fun `已接线项不再出现在未接线清单里`() {
        // This test is for「Forgot to wire」The bottom line：A certain action is obviously realized，
        // but still stay ChatScreen of `-> Unit` In the branch，The user clicked but no response。
        //
        // The reverse is also true：Not realized but from Unit Remove branches，If you click on it, it will collapse.。
        // So both sides must be checked manually.，Only fixed here「wired collection」。
        val wired = setOf(
            LongPressAction.Reply,
            LongPressAction.Copy,
            LongPressAction.Unsend,
            LongPressAction.MultiSelect,
            LongPressAction.Delete,
            LongPressAction.Mark,
            LongPressAction.Collect,
            LongPressAction.Translate,
            LongPressAction.HideTranslation,
            // 「More」Not an operation，It’s a level switch，Already in ChatScreen received toggleMenuMore
            LongPressAction.More,
        )
        // Unwired items：
        // - Forward：Depend on**Forward selection page**（Missing design draft）
        // - Reaction：Not in the action column（Emoticon row at the top of the menu，Already by onReaction Process）
        val notWired = LongPressAction.entries.toSet() - wired
        assertEquals(
            "未接线项应当只剩这几项，实际 $notWired",
            setOf(
                LongPressAction.Forward,
                LongPressAction.Reaction,
            ),
            notWired,
        )
    }
}
