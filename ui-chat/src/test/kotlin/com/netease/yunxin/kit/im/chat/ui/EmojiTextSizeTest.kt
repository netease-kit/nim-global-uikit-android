package com.netease.yunxin.kit.im.chat.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.im.chat.ui.emoji.enlargeEmojiRuns
import com.netease.yunxin.kit.im.chat.ui.emoji.isSingleEmojiSequence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EmojiTextSizeTest {
    @Test
    fun `emoji local font size enlarged without normal text`() {
        val source = AnnotatedString("你好😀👍🏽")
        val result = enlargeEmojiRuns(source, 20.dp)
        assertEquals(source.text, result.text)
        assertTrue("emoji should receive enlarged span", result.spanStyles.any { it.start == 2 })
        assertTrue("normal text should not be enlarged", result.spanStyles.none {
            it.start == 0 && it.end == 2
        })
    }

    @Test
    fun `existing link style should remain after emoji enlargement`() {
        val source = AnnotatedString.Builder().apply {
            append("看 😀 https://example.com")
            addStyle(SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), 4, 23)
        }.toAnnotatedString()
        val result = enlargeEmojiRuns(source, 20.dp)
        assertEquals(source.text, result.text)
        assertTrue(result.spanStyles.any { it.item.fontWeight == androidx.compose.ui.text.font.FontWeight.Bold })
        assertTrue(result.spanStyles.any { it.start == 2 && it.end == 4 })
    }

    @Test
    fun `single emoji sequence is detected`() {
        assertTrue(isSingleEmojiSequence("😀"))
        assertTrue(isSingleEmojiSequence("👍🏽"))
        assertTrue(isSingleEmojiSequence("❤️"))
        assertTrue(isSingleEmojiSequence("👩‍💻"))
        assertTrue(isSingleEmojiSequence("🇨🇳"))
        assertTrue(isSingleEmojiSequence("1️⃣"))
        org.junit.Assert.assertFalse(isSingleEmojiSequence("😀😀"))
        org.junit.Assert.assertFalse(isSingleEmojiSequence("你好"))
    }
}
