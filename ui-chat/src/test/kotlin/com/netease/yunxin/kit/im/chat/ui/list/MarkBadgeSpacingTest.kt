package com.netease.yunxin.kit.im.chat.ui.list

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Mark lines and bubbles/Nicknames share the same content column left edge，Horizontal padding may no longer be stacked。*/
class MarkBadgeSpacingTest {

    @Test
    fun `标记行不额外加水平内边距`() {
        val source = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/list/MarkBadge.kt",
        )
        assertFalse(source.contains(".padding(horizontal"))
        assertFalse(source.contains("MarkBadge.PADDING_H"))
        assertTrue(source.contains(".widthIn(max = maxWidth)"))
    }

    @Test
    fun `标记行显示标记人并统一图标在前`() {
        val badge = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/list/MarkBadge.kt",
        )
        assertTrue(badge.contains("operatorName: String"))
        assertFalse("标记行不应再按自身消息反转顺序", badge.contains("isSelf"))
        assertTrue(
            "顺序必须是 MarkIcon → MarkText",
            badge.indexOf("MarkIcon()") in 0 until badge.indexOf("MarkText(text = text)"),
        )

        val row = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/list/MessageRow.kt",
        )
        assertTrue(row.contains("operatorName = message.markOperatorName"))
    }

    @Test
    fun `标记操作人从 pin 事件进入消息并复用消息名称解析`() {
        val message = readSource(
            "android/chatcore/src/main/kotlin/com/netease/yunxin/kit/chatcore/message/NIMessage.kt",
        )
        assertTrue(message.contains("val markOperatorName: String = \"\""))

        val bridge = readSource(
            "android/chatcore/src/main/kotlin/com/netease/yunxin/kit/chatcore/message/MessageEventBridge.kt",
        )
        assertTrue(bridge.contains("operatorId = pin.operatorId.orEmpty()"))

        val service = readSource(
            "android/chatcore/src/main/kotlin/com/netease/yunxin/kit/chatcore/message/MarkedMessageService.kt",
        )
        assertTrue(service.contains("suspend fun loadMarkedClientOperators"))
        assertTrue(service.contains("pin.operatorId.orEmpty()"))

        val viewModel = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/ChatViewModel.kt",
        )
        assertTrue(viewModel.contains("markedService.loadMarkedClientOperators(conversationId)"))
        assertTrue(viewModel.contains("SenderResolver.resolve("))
        assertTrue(viewModel.contains("msg.copy(isMarked = shouldMark, markOperatorName = operatorName)"))
    }

    private fun readSource(relativePath: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            if (File(dir, "RULES.md").exists()) return File(dir, relativePath).readText()
            dir = dir.parentFile
        }
        error("找不到仓库根目录")
    }
}
