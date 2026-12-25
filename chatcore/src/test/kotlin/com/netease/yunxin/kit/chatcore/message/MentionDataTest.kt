package com.netease.yunxin.kit.chatcore.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * @mention parsing (`serverExtension.yxAitMsg`).
 *
 * ## Why it is necessary to test
 *
 * The old project** does not rely on regular expressions to find @**, but reads the precise character offset `segments` issued by the server:
 * ```json
 * "yxAitMsg": {
 *   "zs": {"text":"@Zhang San","accountId":"zs","segments":[{"start":0,"end":3}]}
 * }
 * ```
 *
 * There are many pitfalls in this logic (whether end is included or not, whether broken should be filtered, how to arrange multiple @),
 * One symptom of the error is "@ highlight position shift" - it is difficult to detect with the naked eye and must be nailed by assertions.
 */
class MentionDataTest {

    private fun ext(inner: String) = """{"other":"x","yxAitMsg":$inner}"""

    @Test
    fun `单个 @ 正确解析`() {
        val spans = MentionData.parse(
            ext("""{"zs":{"text":"@张三","accountId":"zs","segments":[{"start":0,"end":3}]}}"""),
        )
        assertEquals(1, spans.size)
        val s = spans[0]
        assertEquals(0, s.start)
        // The end of the old project is included (0..3 = 4 characters "@Zhang San"), and after being converted into a half-open interval, it is 4
        assertEquals(4, s.endExclusive)
        assertEquals("zs", s.accountId)
        assertEquals("@张三", s.text)
    }

    @Test
    fun `end 是包含的 - 不能直接当半开区间用`() {
        // "@Zhang San" length 3 (@+2 Chinese characters).Old project end = start + len - 1 = 2
        val spans = MentionData.parse(
            ext("""{"zs":{"text":"@张三","accountId":"zs","segments":[{"start":0,"end":2}]}}"""),
        )
        assertEquals("endExclusive 必须是 3", 3, spans[0].endExclusive)
    }

    @Test
    fun `多个 @ 按位置升序`() {
        val spans = MentionData.parse(
            ext(
                """{
                  "a":{"text":"@A","accountId":"a","segments":[{"start":10,"end":11}]},
                  "b":{"text":"@B","accountId":"b","segments":[{"start":0,"end":1}]}
                }""",
            ),
        )
        assertEquals(2, spans.size)
        assertEquals("必须按 start 升序", listOf(0, 10), spans.map { it.start })
    }

    @Test
    fun `同一个人被 @ 两次 - 两个 segment`() {
        val spans = MentionData.parse(
            ext(
                """{"zs":{"text":"@张三","accountId":"zs",
                    "segments":[{"start":0,"end":2},{"start":8,"end":10}]}}""",
            ),
        )
        assertEquals("同一个人两处 @ 都要高亮", 2, spans.size)
        assertEquals(listOf(0, 8), spans.map { it.start })
    }

    @Test
    fun `broken 的 segment 要忽略`() {
        val spans = MentionData.parse(
            ext(
                """{"zs":{"text":"@张三","accountId":"zs",
                    "segments":[{"start":0,"end":2,"broken":true}]}}""",
            ),
        )
        assertTrue("broken 表示输入时已被破坏，不该高亮", spans.isEmpty())
    }

    @Test
    fun `没有 yxAitMsg 返回空`() {
        assertTrue(MentionData.parse("""{"other":"x"}""").isEmpty())
        assertTrue(MentionData.parse("").isEmpty())
        assertTrue(MentionData.parse(null).isEmpty())
        assertTrue(MentionData.parse("not json").isEmpty())
    }

    @Test
    fun `yxAitMsg 是空对象返回空`() {
        assertTrue(MentionData.parse(ext("{}")).isEmpty())
    }

    @Test
    fun `多个 block 内部结构不串`() {
        // Root object + two blocks, the brackets must be paired correctly, otherwise the second block will be missed
        val spans = MentionData.parse(
            ext(
                """{
                  "a":{"text":"@A","accountId":"a","segments":[{"start":0,"end":1}]},
                  "b":{"text":"@Bob Smith","accountId":"b","segments":[{"start":5,"end":14}]}
                }""",
            ),
        )
        assertEquals(2, spans.size)
        assertEquals("@Bob Smith", spans.first { it.accountId == "b" }.text)
    }

    @Test
    fun `昵称含空格也能准确切分 - 这是正则做不到的`() {
        val spans = MentionData.parse(
            ext("""{"b":{"text":"@Bob Smith","accountId":"b","segments":[{"start":0,"end":9}]}}"""),
        )
        assertEquals("endExclusive = 10（@ + 9 个字符）", 10, spans[0].endExclusive)
    }

    @Test
    fun `字符串里的花括号不影响配对`() {
        val spans = MentionData.parse(
            ext("""{"a":{"text":"@A{test}","accountId":"a","segments":[{"start":0,"end":8}]}}"""),
        )
        assertEquals(1, spans.size)
        assertEquals("@A{test}", spans[0].text)
    }

    @Test
    fun `extractAitJson 能取出完整对象`() {
        val json = MentionData.extractAitJson(ext("""{"a":{"text":"@A"}}"""))
        assertTrue(json != null && json.startsWith("{") && json.endsWith("}"))
    }

    @Test
    fun `extractAitJson 找不到返回 null`() {
        assertNull(MentionData.extractAitJson("""{"x":1}"""))
        assertNull(MentionData.extractAitJson(""))
    }

    @Test
    fun `老服务端消息用 accid 且账号在外层 key`() {
        // The original text of serverExtension captured on real machine on 2026-12-23 (Ios-newteam unread @ message).
        val spans = MentionData.parse(
            """{"yxAitMsg":{"uikit90":{"accid":"uikit90","text":"@duikit90 ",
                "segments":[{"end":9,"start":0}]}}}""",
        )
        assertEquals(1, spans.size)
        assertEquals("uikit90", spans.single().accountId)
        assertEquals(0, spans.single().start)
        assertEquals(10, spans.single().endExclusive)
    }

    @Test
    fun `没有内层账号字段时仍可从 yxAitMsg 外层 key 取账号`() {
        val spans = MentionData.parse(
            ext("""{"ait_all":{"text":"@All","segments":[{"start":0,"end":3}]}}"""),
        )
        assertEquals(1, spans.size)
        assertEquals("ait_all", spans.single().accountId)
    }
}
