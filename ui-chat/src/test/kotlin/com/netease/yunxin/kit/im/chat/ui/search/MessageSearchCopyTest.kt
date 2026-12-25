package com.netease.yunxin.kit.im.chat.ui.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 2026-12-23 User confirmation：Search copywriting、Files Tags with Files sender of result/Time display。*/
class MessageSearchCopyTest {

    @Test
    fun `默认和英文搜索框使用 Search，Messages 空态使用 Search Messages`() {
        listOf("values", "values-en").forEach { dir ->
            val source = readResource("$dir/strings.xml")
            assertTrue(source.contains("""<string name="chat_search_hint">Search</string>"""))
            assertTrue(
                source.contains("""<string name="chat_search_messages_empty">Search Messages</string>"""),
            )
            assertFalse(source.contains("""<string name="chat_search_hint">Search messages</string>"""))
        }
    }

    @Test
    fun `五语都有 Messages 默认文案，非英文保持本地化`() {
        listOf("values-fr", "values-ja", "values-ar").forEach { dir ->
            val source = readResource("$dir/strings.xml")
            assertTrue("$dir 缺少 Messages 空态文案", source.contains("""<string name="chat_search_messages_empty">"""))
        }
        assertTrue(readResource("values-fr/strings.xml").contains("""<string name="chat_search_hint">Rechercher</string>"""))
        assertTrue(readResource("values-ja/strings.xml").contains("""<string name="chat_search_hint">検索</string>"""))
        assertTrue(readResource("values-ar/strings.xml").contains("""<string name="chat_search_hint">بحث</string>"""))
    }

    @Test
    fun `搜索页接入 Files 标签和分区空态，移除硬编码 No Messages`() {
        val screen = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/search/MessageSearchScreen.kt",
        )
        assertTrue(
            screen.contains(
                "listOf(R.string.chat_search_messages, R.string.chat_search_file, R.string.chat_search_photos_videos)",
            ),
        )
        assertTrue(screen.contains("R.string.chat_search_messages_empty"))
        assertFalse(screen.contains("\"No Messages\""))
    }

    @Test
    fun `Files 结果副信息顺序为大小 发送者 发送时间且发送者时间仅空格分隔`() {
        assertEquals("1.2 MB · Alice 10:24", fileSearchMeta("1.2 MB", "Alice", "alice", "10:24"))
        assertEquals("1.2 MB · alice 10:24", fileSearchMeta("1.2 MB", "", "alice", "10:24"))
    }

    @Test
    fun `Files 结果行绑定 senderName 和 createTime 且文件名中间省略`() {
        val screen = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/search/MessageSearchScreen.kt",
        )
        assertTrue(screen.contains("sentAt = NIMMessageTimeDisplay.text(message.createTime)"))
        assertTrue(screen.contains("senderName = message.senderName"))
        assertTrue(screen.contains("overflow = TextOverflow.MiddleEllipsis"))
        assertFalse(screen.contains("MessageTimeFormatter.format("))
    }

    @Test
    fun `全局消息时间格式的日期之间用空格不用斜杠`() {
        listOf("values", "values-en", "values-fr", "values-ja", "values-ar").forEach { dir ->
            val timeFormatLines = readResource("$dir/strings.xml")
                .lines()
                .filter { it.contains("name=\"time_format_") }
            assertTrue("$dir 缺少 time_format 资源", timeFormatLines.isNotEmpty())
            timeFormatLines.forEach { line ->
                val value = line.substringAfter(">").substringBefore("<")
                assertFalse("$dir 的时间格式仍含斜杠: $line", value.contains("/"))
            }
        }
        val english = readResource("values-en/strings.xml")
        assertTrue(english.contains("""<string name="time_format_m_d_h_m">MMM dd HH:mm</string>"""))
        assertTrue(english.contains("""<string name="time_format_y_m_d_h_m">MM dd yy HH:mm</string>"""))
    }

    @Test
    fun `全局消息时间展示统一走 NIMMessageTimeDisplay`() {
        val display = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/common/NIMMessageTimeDisplay.kt",
        )
        assertTrue(display.contains("R.string.time_format_y_m_d_h_m"))
        assertTrue(display.contains("R.string.time_format_m_d_h_m"))
        assertTrue(display.contains("LocaleController.currentLocale()"))
        assertTrue(display.contains("MessageTimeFormatter.format("))
        listOf(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/ChatViewModel.kt",
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/forward/ForwardDetailViewModel.kt",
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/mark/MarkedListScreen.kt",
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/search/MessageSearchScreen.kt",
        ).forEach { path ->
            assertTrue("$path 未接入全局消息时间展示", readSource(path).contains("NIMMessageTimeDisplay."))
        }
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

    private fun readSource(relativePath: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val direct = File(dir, relativePath)
            if (direct.exists()) return direct.readText()
            dir = dir.parentFile
        }
        error("找不到 $relativePath")
    }
}
