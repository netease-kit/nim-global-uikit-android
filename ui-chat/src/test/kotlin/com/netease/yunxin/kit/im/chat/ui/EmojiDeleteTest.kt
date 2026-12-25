package com.netease.yunxin.kit.im.chat.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Unicode Emoticon deletion rules：not dependent on catalog，Press complete Unicode grapheme border removal。*/
class EmojiDeleteTest {
    @Test
    fun `删除末尾完整 catalog emoji`() {
        assertEquals("你好", EmojiDeleteText.apply("你好❤️"))
    }

    @Test
    fun `删除组合 emoji 不拆散 surrogate`() {
        assertEquals("你好", EmojiDeleteText.apply("你好😀"))
    }

    @Test
    fun `删除普通 BMP 字符`() {
        assertEquals("你好", EmojiDeleteText.apply("你好吗"))
    }

    @Test
    fun `删除普通 supplementary code point`() {
        assertEquals("你好", EmojiDeleteText.apply("你好𠮷"))
    }

    @Test
    fun `空串不崩`() {
        assertEquals("", EmojiDeleteText.apply(""))
    }

    @Test
    fun `变体序列删除完整序列`() {
        assertEquals("", EmojiDeleteText.apply("❤️"))
    }

    @Test
    fun `catalog 外肤色组合表情不拆散`() {
        assertEquals("文本", EmojiDeleteText.apply("文本👍🏽"))
    }

    @Test
    fun `catalog 外 ZWJ 组合表情不拆散`() {
        assertEquals("文本", EmojiDeleteText.apply("文本👩‍💻"))
    }

    @Test
    fun `catalog 外国旗不拆成一个区域指示符`() {
        assertEquals("文本", EmojiDeleteText.apply("文本🇨🇳"))
    }

    @Test
    fun `catalog 外 keycap 不拆散`() {
        assertEquals("文本", EmojiDeleteText.apply("文本1️⃣"))
    }

    @Test
    fun `catalog 外多层 ZWJ 组合表情不拆散`() {
        assertEquals("文本", EmojiDeleteText.apply("文本👨‍👩‍👧‍👦"))
    }
}
