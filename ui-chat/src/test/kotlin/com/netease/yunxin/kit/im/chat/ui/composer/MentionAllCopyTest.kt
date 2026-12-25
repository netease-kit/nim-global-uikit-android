package com.netease.yunxin.kit.im.chat.ui.composer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** input/Send mentions using `@All`，The option names in the pop-up window are `All Member`，Both are independent。*/
class MentionAllCopyTest {

    @Test
    fun `默认和英文资源使用短文案@All`() {
        listOf("values", "values-en").forEach { dir ->
            val source = readResource("$dir/strings.xml")
            assertEquals(
                "$dir 的 @all 文案应为 @All",
                1,
                Regex("""<string name="ait_picker_all">\\@All</string>""").findAll(source).count(),
            )
        }
    }

    @Test
    fun `其它语言保持本地化文案`() {
        listOf("values-fr", "values-ja", "values-ar").forEach { dir ->
            val source = readResource("$dir/strings.xml")
            assertEquals(
                "$dir 不应改成英文 @All",
                0,
                Regex("""<string name="ait_picker_all">\\@All</string>""").findAll(source).count(),
            )
        }
    }

    @Test
    fun `弹窗选项使用 All Member 且不改输入发送的 @All`() {
        listOf("values", "values-en").forEach { dir ->
            val source = readResource("$dir/strings.xml")
            assertTrue(
                "$dir 的弹窗选项应为 All Member",
                source.contains("""<string name="ait_picker_all_label">All Member</string>"""),
            )
            assertTrue(
                "$dir 的输入发送资源仍是 @All",
                source.contains("""<string name="ait_picker_all">\@All</string>"""),
            )
        }
        val selector = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/composer/AitSelectorSheet.kt",
        )
        assertTrue(selector.contains("stringResource(R.string.ait_picker_all_label)"))
        val composer = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/composer/ComposerPanelHost.kt",
        )
        assertTrue(composer.contains("stringResource(R.string.ait_picker_all)"))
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
