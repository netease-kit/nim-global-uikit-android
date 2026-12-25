package com.netease.yunxin.kit.im.chat.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 2026-12-23 User confirmation：Delete（Contains multiple selections）and withdrawal require a confirmation pop-up window at the bottom.。*/
class ChatMessageConfirmPolicyTest {

    @Test
    fun `长按删除和撤回只登记待确认动作`() {
        val handler = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/ChatMenuActionHandler.kt",
        )
        assertTrue(handler.contains("LongPressAction.Delete -> pendingDelete(message)"))
        assertTrue(handler.contains("LongPressAction.Unsend ->"))
        assertTrue(handler.contains("pendingRevoke(message)"))
        assertFalse(handler.contains("LongPressAction.Delete -> vm.deleteMessage(message)"))
    }

    @Test
    fun `删除与撤回确认使用统一确认弹窗且确认后才执行`() {
        val screen = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/ChatScreen.kt",
        )
        assertTrue(screen.contains("pendingRevoke?.let { message ->"))
        assertTrue(screen.contains("R.string.chat_revoke_confirm_message"))
        assertTrue(screen.contains("R.string.chat_delete_confirm_message"))
        assertTrue(screen.contains("destructive = true"))
        assertTrue(screen.contains("vm.revokeMessage(message)"))
        assertTrue(screen.contains("vm.deleteMessage(deleteMessage)"))
    }

    @Test
    fun `多选删除进入同一个确认状态并在确认后调用批量删除`() {
        val screen = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/ChatScreen.kt",
        )
        assertTrue(screen.contains("pendingDeleteSelected = true"))
        assertTrue(screen.contains("vm.deleteSelected()"))
        assertTrue(screen.contains("onRequestDelete = { message ->"))
        assertTrue(screen.contains("onRequestRevoke = { message -> pendingRevoke = message }"))
    }

    @Test
    fun `删除确认文案五语齐全`() {
        listOf("values", "values-en", "values-fr", "values-ja", "values-ar").forEach { dir ->
            val source = readResource("$dir/strings.xml")
            val line = source.lines().firstOrNull { it.contains("name=\"chat_delete_confirm_message\"") }
            assertTrue("$dir 缺少 chat_delete_confirm_message", line != null)
            assertTrue("$dir 的删除确认文案为空", line!!.substringAfter(">").substringBefore("<").isNotBlank())
        }
    }

    private fun readSource(relativePath: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            if (File(dir, "RULES.md").exists()) return File(dir, relativePath).readText()
            dir = dir.parentFile
        }
        error("找不到仓库根目录")
    }

    private fun readResource(relativePath: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val inModule = File(dir, "ui-chat/src/main/res/$relativePath")
            if (inModule.exists()) return inModule.readText()
            val direct = File(dir, "src/main/res/$relativePath")
            if (direct.exists()) return direct.readText()
            dir = dir.parentFile
        }
        error("找不到 $relativePath")
    }
}
