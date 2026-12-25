package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.chatcore.message.MentionData
import com.netease.yunxin.kit.im.chat.ui.bubble.buildMentionAnnotated
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * @ rendering text**Deskew**。
 *
 * ## Why is it necessary to test
 *
 * for「@ Leave a space between the text before and after」，We inserted it into the text stream thin space，
 * This will make all the following span The overall misalignment of the offset。
 *
 * And the background is by `span.start/endExclusive` painted —— Offset is wrong，
 * The background will be drawn onto the words next door（User 2026-12-11 reported「The background covers the content behind it」）。
 *
 * This dislocation**Extremely difficult to detect with the naked eye**（One or two characters missing），Can only be crucified by assertion。
 */
class MentionRenderTest {

    private fun span(start: Int, endExclusive: Int, text: String = "@A") =
        MentionData.Span(start = start, endExclusive = endExclusive, accountId = "a", text = text)

    /** Remove all gap characters，Restore original text（used to assert「The content has not been changed」）*/
    private fun strip(s: String) = s.replace("\u2009", "")

    @Test
    fun `插入空隙 - 前后各一个`() {
        // @ There are no spaces before and after → Insert one on each side
        val r = buildMentionAnnotated("hi@Tom,bye", listOf(span(2, 6, "@Tom")))
        assertEquals("hi\u2009@Tom\u2009,bye", r.annotated.text)
    }

    @Test
    fun `内容不会被改坏`() {
        val text = "hi@Tom,bye"
        val r = buildMentionAnnotated(text, listOf(span(2, 6, "@Tom")))
        assertEquals("去掉空隙后必须与原文一致", text, strip(r.annotated.text))
    }

    @Test
    fun `span 偏移已校正 - 指向真正的 @Tom`() {
        val r = buildMentionAnnotated("hi@Tom,bye", listOf(span(2, 6, "@Tom")))
        val m = r.mentions[0]
        assertEquals("@Tom", r.annotated.text.substring(m.start, m.endExclusive))
    }

    @Test
    fun `前面已有空格时不重复插`() {
        // "@" preceded by a space → Leave the left side unplugged；end of line → Don't insert it on the right side either
        val r = buildMentionAnnotated("hi @Tom", listOf(span(3, 7, "@Tom")))
        assertEquals("hi @Tom", r.annotated.text)
    }

    @Test
    fun `行首 @ 不插左空隙`() {
        val r = buildMentionAnnotated("@Tomhi", listOf(span(0, 4, "@Tom")))
        // Do not insert left at the beginning of the line；"@Tom" Follow closely 'h' → Insert right
        assertEquals("@Tom\u2009hi", r.annotated.text)
        assertEquals("@Tom", r.annotated.text.substring(r.mentions[0].start, r.mentions[0].endExclusive))
    }

    @Test
    fun `行尾 @ 不插右空隙`() {
        val r = buildMentionAnnotated("hi@Tom", listOf(span(2, 6, "@Tom")))
        // Insert on the left（It was before 'i'）；Do not insert at the end of the right line
        assertEquals("hi\u2009@Tom", r.annotated.text)
    }

    @Test
    fun `自带尾随空格时不重复插`() {
        // Design draft style："@Aisha Patel " Bring a trailing space yourself
        val r = buildMentionAnnotated("@Aisha Patel ok", listOf(span(0, 12, "@Aisha Patel")))
        // before：Do not insert at the beginning of the line；after：Original article No. 12 Bits are spaces，No penetration
        assertEquals("@Aisha Patel ok", r.annotated.text)
        assertEquals("@Aisha Patel", r.annotated.text.substring(r.mentions[0].start, r.mentions[0].endExclusive))
    }

    @Test
    fun `两个 @ 时第二个偏移正确`() {
        val text = "a@X,b@Y,c"
        val r = buildMentionAnnotated(
            text,
            listOf(span(1, 3, "@X"), span(5, 7, "@Y")),
        )
        // each @ Insert each 2 gap（There are no spaces before and after）
        assertEquals(text, strip(r.annotated.text))
        assertEquals("@X", r.annotated.text.substring(r.mentions[0].start, r.mentions[0].endExclusive))
        assertEquals("@Y", r.annotated.text.substring(r.mentions[1].start, r.mentions[1].endExclusive))
    }

    @Test
    fun `乱序传入也能正确处理`() {
        // Server map Traversal order is not guaranteed —— Must be sorted internally
        val text = "a@X,b@Y,c"
        val r = buildMentionAnnotated(
            text,
            listOf(span(5, 7, "@Y"), span(1, 3, "@X")),
        )
        assertEquals(text, strip(r.annotated.text))
        val found = r.mentions.map { r.annotated.text.substring(it.start, it.endExclusive) }
        assertEquals(setOf("@X", "@Y"), found.toSet())
    }

    @Test
    fun `越界的 span 被跳过且不崩`() {
        val text = "hi @Tom"
        val r = buildMentionAnnotated(
            text,
            listOf(span(3, 99, "@Tom"), span(50, 60, "beyond")),
        )
        // end caught text.length
        assertEquals("@Tom", r.annotated.text.substring(r.mentions[0].start, r.mentions[0].endExclusive))
        // A completely out of bounds second span should not produce
        assertEquals(1, r.mentions.size)
    }

    @Test
    fun `空 mentions 原文不变`() {
        val r = buildMentionAnnotated("hello", emptyList())
        assertEquals("hello", r.annotated.text)
        assertTrue(r.mentions.isEmpty())
    }
}
