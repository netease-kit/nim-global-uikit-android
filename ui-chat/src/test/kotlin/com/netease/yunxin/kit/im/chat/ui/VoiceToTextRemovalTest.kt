package com.netease.yunxin.kit.im.chat.ui

import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

/** User 2026-12-24：Speech-to-text menu items and their resources、data link、Show logical overall removal。*/
class VoiceToTextRemovalTest {

    @Test
    fun `语音转文字菜单、服务、图标和资源全部清理`() {
        val root = repoRoot()
        val paths = listOf(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/LongPressAction.kt",
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/ChatMetrics.kt",
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/ChatMenuActionHandler.kt",
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/ChatViewModel.kt",
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/ChatScreen.kt",
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/menu/MenuActionPanel.kt",
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/list/CallBubbleContent.kt",
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/list/ReactionViews.kt",
            "android/chatcore/src/main/kotlin/com/netease/yunxin/kit/chatcore/message/MessageActionsService.kt",
            "android/chatcore/src/main/kotlin/com/netease/yunxin/kit/chatcore/theme/token/SkinIcons.kt",
            "android/chatcore/src/main/kotlin/com/netease/yunxin/kit/chatcore/theme/token/Icons.kt",
        ) + listOf("values", "values-en", "values-fr", "values-ja", "values-ar").map {
            "android/ui-chat/src/main/res/$it/strings.xml"
        }
        paths.forEach { path ->
            val source = File(root, path).readText()
            assertFalse("$path 仍有 VoiceToText 残留", source.contains("VoiceToText", ignoreCase = true))
            assertFalse("$path 仍有 voice_to_text 资源残留", source.contains("voice_to_text", ignoreCase = true))
        }
    }

    private fun repoRoot(): File {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            if (File(dir, "RULES.md").exists()) return dir
            dir = dir.parentFile
        }
        error("找不到仓库根目录")
    }
}
