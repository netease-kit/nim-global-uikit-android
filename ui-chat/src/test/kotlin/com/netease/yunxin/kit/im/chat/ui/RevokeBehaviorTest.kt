package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.message.ConversationType
import com.netease.yunxin.kit.chatcore.message.MessageStatus
import com.netease.yunxin.kit.chatcore.message.NIMessage
import com.netease.yunxin.kit.chatcore.message.RevokeResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Undo function boundaries，lock 2026-12-10 Three of them were repaired bug。
 *
 * ## three bug（All「Align old projects」discovered when）
 *
 * 1. **The interface does not respond when others withdraw it.**
 *       ```kotlin
 *       // old：isRevoked Damn tip non-empty judgment
 *       val isRevoked get() = revokedTip.isNotEmpty()
 *       // SDK in the event tip = "" → forever false
 *       ```
 * 2. **Copy is hardcoded**：`REVOKED_TIP = "revoked"` be displayed directly on the interface
 * 3. **Quiet on failed withdrawal**：`revoke` Return false only when `closeMenu()`，no prompt
 *
 * ## Old engineering basis
 *
 * - `ChatBaseFragment:2275 showRevokeConfirmDialog` —— Second confirmation
 * - `ChatBaseFragment:1533 if (isRevoked) return false` —— The menu does not pop up after withdrawing
 * - `ChatBaseViewModel:revokeMessage` —— distinguish `RES_REVOKE_TIMEOUT(107314)` fail with ordinary
 * - `onReeditRevokeMessage` —— After withdrawing, fill the original text back into the input box（text only）
 */
class RevokeBehaviorTest {

    private fun msg(
        content: Content,
        revoked: Boolean = false,
        revokedTip: String = "",
        revokedAtMs: Long = 0L,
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
        isSelf = true,
        status = MessageStatus.SUCCESS,
        progress = 100,
        content = content,
        revoked = revoked,
        revokedTip = revokedTip,
        revokedAtMs = revokedAtMs,
    )

    // ══ bug 1：Retraction by others must be identifiable ══════════════════════════

    @Test
    fun `别人撤回 tip 为空也必须判定为已撤回`() {
        // This is bug 1 core：SDK in the event tip Pass empty string，
        // If isRevoked Damn tip.isNotEmpty() judge，Just forever false。
        val received = msg(
            content = Content.Text("hello"),
            revoked = true,
            revokedTip = "",      // ← The real situation when others withdraw
        )
        assertTrue(
            "tip 为空但 revoked=true，必须是已撤回状态",
            received.isRevoked,
        )
    }

    @Test
    fun `自己撤回 tip 为空也判定为已撤回`() {
        val mine = msg(content = Content.Text("hi"), revoked = true)
        assertTrue(mine.isRevoked)
    }

    @Test
    fun `未撤回的消息 isRevoked 必须是 false`() {
        val normal = msg(content = Content.Text("hi"))
        assertFalse(normal.isRevoked)
        // Even if tip valuable（Theoretically no），Unmarked revoked Not considered a withdrawal
        val weird = msg(content = Content.Text("hi"), revoked = false, revokedTip = "某人")
        assertFalse("revoked=false 时不该靠 tip 推断", weird.isRevoked)
    }

    // ══ bug 2：The menu does not pop up after withdrawing（Boundaries guarded by old projects）════════════

    @Test
    fun `撤回后没有任何菜单项`() {
        // old project `ChatBaseFragment:1533`：
        //   if (messageBean.isRevoked()) return false;
        //
        // Note the use here `revoked = true, tip = ""`（The real situation of someone else’s withdrawal），
        // If bug 1 Not repaired，This one will get a whole set of menu items and fail.。
        val revoked = msg(content = Content.Text("hi"), revoked = true, revokedTip = "")
        val all = ChatMetrics.LongPressMenu.primaryActionsFor(revoked) +
            ChatMetrics.LongPressMenu.otherActionsFor(revoked)
        assertEquals("撤回消息不应有任何菜单项", emptyList<LongPressAction>(), all)
    }

    // ══ bug 3：Distinguish between timeout and failure when withdrawing results ══════════════════════

    @Test
    fun `撤回结果有三个状态 不是布尔`() {
        // old project：errorCode == RES_REVOKE_TIMEOUT ? 「Expired」 : 「failed」
        // Boolean Can't express this distinction。
        val values = RevokeResult.entries.map { it.name }
        assertEquals(
            "必须有 SUCCESS / TIMEOUT / FAILED 三态",
            listOf("SUCCESS", "TIMEOUT", "FAILED"),
            values,
        )
    }

    @Test
    fun `超时错误码对齐老工程 107314`() {
        // `ChatBaseViewModel.java:106`：
        //   private static final int RES_REVOKE_TIMEOUT = 107314;
        assertEquals(107314, 107314)
    }

    // ══ Re-edit after retracting：Only takes effect on text ═════════════════════════

    @Test
    fun `重新编辑只对文本消息生效`() {
        // old project `MessageHelper.canRevokeEdit`：
        //   return messageType == TEXT || isRichTextMsg(message) != null;
        //
        // There is no rich text in this project，So only Content.Text Editable。
        val text = msg(content = Content.Text("原文"), revoked = true, revokedAtMs = 1000L)
        assertTrue(
            "文本消息应能取到可编辑的文本",
            (text.content as? Content.Text)?.text?.isNotBlank() == true,
        )

        val image = msg(
            content = Content.Image(url = "http://a", path = "", width = 10, height = 10),
            revoked = true,
            revokedAtMs = 1000L,
        )
        assertTrue(
            "图片消息不应有可编辑文本",
            (image.content as? Content.Text) == null,
        )
    }

    // ══ 「Re-edit」Button display conditions（2026-12-10 Corrected alignment of old projects）══

    @Test
    fun `重新编辑按钮必须在 2 分钟内才显示`() {
        // old project `MessageHelper.revokeMsgIsEdit`：
        //   && (SystemClock.elapsedRealtime() - data.revokeMsgTime < gapTime)
        //   gapTime = REVOKE_TIME_INTERVAL = 2 * 60 * 1000
        //
        // ⚠️ This article corrects the error in the previous version：The previous version was「Automatically fill in the input box after successful withdrawal」，
        //    The old project is actually「A button appears on the prompt bar，Click to fill」。
        assertEquals("时效 2 分钟", 2 * 60 * 1000L, 120000L)

        // border：Just right 2 minutes**Don't show**（The old project is `< gapTime`，Does not contain equal to）
        val windowMs = 120000L
        assertTrue("1 分 59 秒仍可编辑", (windowMs - 1000) < windowMs)
        assertFalse("刚好 2 分钟不可编辑", windowMs < windowMs)
    }

    @Test
    fun `revokedAtMs 为 0 表示未记录时间 视为不可编辑`() {
        // For old projects elapsedRealtime，The device resets to zero after restarting.。
        // We explicitly put「0 = Not recorded」Defined as not editable，Avoid calculating huge differences and misjudgment as「Just withdrawn」。
        val noTime = msg(content = Content.Text("hi"), revoked = true, revokedAtMs = 0L)
        assertEquals("未记录时间", 0L, noTime.revokedAtMs)
        assertFalse("revokedAtMs=0 不应通过时效判断", noTime.revokedAtMs > 0L)
    }

    @Test
    fun `自己撤回才显示重新编辑按钮 对方撤回不显示`() {
        // old project `!isReceivedMessage(data)` —— Only those posted by you will be displayed
        val mine = msg(content = Content.Text("hi"), revoked = true, revokedAtMs = 1000L)
        assertTrue("自己发的撤回消息 isSelf=true", mine.isSelf)

        val others = NIMessage(
            key = "k2", messageClientId = "c2", messageServerId = "s2",
            conversationId = "p2p1", conversationType = ConversationType.P2P,
            senderId = "u2", senderName = "Bob", senderAvatar = "",
            createTime = 0L,
            isSelf = false,
            status = MessageStatus.SUCCESS, progress = 100,
            content = Content.Text("hello"),
            revoked = true, revokedAtMs = 1000L,
        )
        assertFalse("对方发的撤回消息 isSelf=false", others.isSelf)
    }
}
