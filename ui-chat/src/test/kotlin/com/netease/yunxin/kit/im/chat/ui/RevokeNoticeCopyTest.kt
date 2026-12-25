package com.netease.yunxin.kit.im.chat.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 2026-12-24 User confirmation：Withdraw yourself blue Re-edit entrance，When others withdraw, the general copy will be displayed uniformly.。*/
class RevokeNoticeCopyTest {

    @Test
    fun `撤回提示按自己与别人分流使用新文案`() {
        val row = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/list/RevokedRow.kt",
        )
        assertTrue(row.contains("stringResource(R.string.chat_revoke_tip_self)"))
        assertTrue(row.contains("stringResource(R.string.chat_revoke_tip_other)"))
        assertFalse("别人撤回不再使用带发送者昵称的文案", row.contains("chat_revoke_tip_other_named"))
    }

    @Test
    fun `自己撤回的 Re-edit 是蓝色可点击入口`() {
        val tip = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/list/MessageParts.kt",
        )
        assertTrue(tip.contains("ChatRes.string.chat_revoke_reedit"))
        assertTrue(tip.contains(".clickable(onClick = onReeditClick)"))
        assertTrue(tip.contains("color = NIMTheme.colors.primary"))
        assertFalse("Re-edit 右侧箭头已去掉", tip.contains("arrowRight.resolve()"))
    }

    @Test
    fun `默认和英文资源使用 A message was recalled 与 Re-edit`() {
        listOf("values", "values-en").forEach { dir ->
            val source = readResource("$dir/strings.xml")
            assertTrue(source.contains("""<string name="chat_revoke_tip_self">You recalled a message</string>"""))
            assertTrue(source.contains("""<string name="chat_revoke_tip_other">A message was recalled</string>"""))
            assertTrue(source.contains("""<string name="chat_revoke_reedit">Re-edit</string>"""))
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
