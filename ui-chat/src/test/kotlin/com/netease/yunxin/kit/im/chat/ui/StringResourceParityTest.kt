package com.netease.yunxin.kit.im.chat.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Consistency check of five-language copywriting resources。
 *
 * ## Why is this test needed?
 *
 * Project requirements「Chinese benchmark + English/law/day/Ah Si language，Switchable at runtime」。
 * The consequence of missing a language is not collapse，Rather**When switching to this language, Chinese appears on the interface**——
 * This is easily missed during acceptance（Who would click through all five languages every time?？）。
 *
 * And after writing the test，Fewer resource files for any language key will fail immediately。
 *
 * ## Why unexpected「Whether the value has been translated」
 *
 * That requires human judgment（`Copy` in French it's `Copier`，Machines can't compare）。
 * Here we only guarantee**structural alignment**：key Sets are the same、no null value。
 * Semantic correctness is manually checked。
 *
 * ## Why read directly XML file instead of using `Resources`
 *
 * Unit tests run on JVM on，No Android of `Resources` system。
 * Read directly `src/main/res/` Below the language directory `strings.xml` On the contrary, it is more direct，
 * and can cover「A certain language file obviously exists but is missing key」this situation。
 */
class StringResourceParityTest {

    private val resDir = File("src/main/res")

    /** Chinese benchmark。All other languages must have the same batch as it key*/
    private val base = "values"

    private val locales = listOf("values", "values-en", "values-fr", "values-ja", "values-ar")

    private fun keyOf(file: File): Set<String> {
        val text = file.readText()
        return Regex("""<string\s+name="([^"]+)"""")
            .findAll(text)
            .map { it.groupValues[1] }
            .toSet()
    }

    @Test
    fun `res 目录存在`() {
        assertTrue(
            "找不到资源目录 ${resDir.absolutePath}，测试工作目录应当模块根目录",
            resDir.isDirectory,
        )
    }

    @Test
    fun `五种语言文件都存在`() {
        locales.forEach { dir ->
            val f = File(resDir, "$dir/strings.xml")
            assertTrue("缺少语言文件 $dir/strings.xml", f.isFile)
        }
    }

    @Test
    fun `各语言 key 集合与中文基准一致`() {
        val baseKeys = keyOf(File(resDir, "$base/strings.xml"))
        assertTrue("中文基准不该为空", baseKeys.isNotEmpty())

        locales.filter { it != base }.forEach { dir ->
            val keys = keyOf(File(resDir, "$dir/strings.xml"))
            val missing = baseKeys - keys
            val extra = keys - baseKeys

            assertTrue(
                "$dir 缺少 ${missing.size} 个 key：${missing.sorted().take(10)}",
                missing.isEmpty(),
            )
            // extra key Also have to report：Most likely, the language has accumulated obsolete copy.
            // （For example, after the pinned function is removed，A certain language file was not deleted）
            assertTrue(
                "$dir 多出 ${extra.size} 个 key：${extra.sorted().take(10)}",
                extra.isEmpty(),
            )
        }
    }

    @Test
    fun `长按菜单的每一项都有五语文案`() {
        // The symptoms of missing copywriting on menu items are:「A blank line appears in the menu」——Very hidden。
        // Check here one by one according to enumeration，If you forget to add copy when adding an enumeration value, it will fail directly.。
        val required = LongPressAction.entries.map { action ->
            when (action) {
                LongPressAction.Reply -> "chat_action_reply"
                LongPressAction.Copy -> "chat_action_copy"
                LongPressAction.Unsend -> "chat_action_unsend"
                LongPressAction.MultiSelect -> "chat_action_multi_select"
                LongPressAction.Delete -> "chat_action_delete"
                LongPressAction.Forward -> "chat_action_forward"
                LongPressAction.Mark -> "chat_action_mark"
                LongPressAction.Collect -> "chat_action_collect"
                LongPressAction.Translate -> "chat_action_translate"
                LongPressAction.HideTranslation -> "chat_action_translation_hide"
                LongPressAction.Reaction -> "chat_action_reaction"
                LongPressAction.More -> "chat_action_more"
            }
        } + listOf(
            // 「mark」another state of：Shown when tagged「Unmark」
            "chat_action_unmark",
            // Operation result prompt
            "chat_action_copied",
            "chat_action_mark_failed",
            "chat_action_translate_failed",
        )

        locales.forEach { dir ->
            val keys = keyOf(File(resDir, "$dir/strings.xml"))
            val missing = required.filterNot { it in keys }
            assertTrue("$dir 缺少菜单相关文案：$missing", missing.isEmpty())
        }
    }

    @Test
    fun `文案值不为空`() {
        locales.forEach { dir ->
            val text = File(resDir, "$dir/strings.xml").readText()
            // Note：Cannot be written in regular expressions「asterisk followed by slash」sequence，
            // Otherwise it will be Kotlin as comment terminator（Tested and stepped on）
            val empty = Regex("""<string\s+name="([^"]+)"\s+/\x3E""")
                .findAll(text)
                .map { it.groupValues[1] }
                .toList()
            assertTrue(
                "$dir 里有空值文案（会显示成空白）：${empty.take(10)}",
                empty.isEmpty(),
            )
        }
    }

    @Test
    fun `格式化占位符在五种语言里保持一致`() {
        // a certain language `%1$d` written as `%d` Will crash directly（IllegalFormatException）。
        // Such problems only come to light when changing languages，Must rely on testing。
        val placeholder = Regex("""%(\d+)\$[a-z]""")
        val perLocale = locales.associateWith { dir ->
            val text = File(resDir, "$dir/strings.xml").readText()
            Regex("""<string\s+name="([^"]+)">([^<]*)</string>""")
                .findAll(text)
                .associate { m ->
                    m.groupValues[1] to placeholder.findAll(m.groupValues[2])
                        .map { it.value }
                        .sorted()
                        .toList()
                }
        }

        val baseMap = perLocale.getValue(base)
        locales.filter { it != base }.forEach { dir ->
            val current = perLocale.getValue(dir)
            baseMap.forEach { (key, expected) ->
                val actual = current[key]
                if (actual != null && expected.isNotEmpty()) {
                    assertEquals(
                        "$dir 的 $key 占位符与中文不一致（运行时会崩）",
                        expected,
                        actual,
                    )
                }
            }
        }
    }
}
