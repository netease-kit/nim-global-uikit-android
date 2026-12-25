/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The @I judgment of the session list has the same caliber as the old project `AitService.parseMessage`:
 * Structured accountId, not regular text; @Everyone can also be considered as a reminder of the current account.
 */
class ConversationMentionTest {

    private fun ext(inner: String) = """{"other":"x","yxAitMsg":$inner}"""

    @Test
    fun `消息 @ 当前账号时命中`() {
        val extension = ext(
            """{"me":{"text":"@Me","accountId":"me","segments":[{"start":0,"end":2}]}}""",
        )
        assertTrue(messageMentionsAccount(extension, "me"))
        assertFalse(messageMentionsAccount(extension, "someone-else"))
    }

    @Test
    fun `消息 @ 所有人时当前账号也命中`() {
        val extension = ext(
            """{"ait_all":{"text":"@All","accountId":"ait_all","segments":[{"start":0,"end":3}]}}""",
        )
        assertTrue(messageMentionsAccount(extension, "me"))
    }

    @Test
    fun `没有扩展或解析失败不算 @`() {
        assertFalse(messageMentionsAccount(null, "me"))
        assertFalse(messageMentionsAccount("not json", "me"))
        assertFalse(messageMentionsAccount("""{"other":"x"}""", "me"))
    }

    @Test
    fun `空账号不算 @`() {
        val extension = ext(
            """{"me":{"text":"@Me","accountId":"me","segments":[{"start":0,"end":2}]}}""",
        )
        assertFalse(messageMentionsAccount(extension, ""))
    }

    @Test
    fun `老服务端 accid 格式也能识别当前账号和 @所有人`() {
        val legacy = """{"yxAitMsg":{"uikit90":{"accid":"uikit90","text":"@duikit90 ","segments":[{"end":9,"start":0}]}}}"""
        assertTrue(messageMentionsAccount(legacy, "uikit90"))
        assertFalse(messageMentionsAccount(legacy, "someone-else"))

        val all = """{"yxAitMsg":{"ait_all":{"accid":"ait_all","text":"@All","segments":[{"start":0,"end":3}]}}}"""
        assertTrue(messageMentionsAccount(all, "someone-else"))
    }

    @Test
    fun `列表提示只在会话有未读时显示`() {
        val source = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/conversation/ui/component/NIMConversationRow.kt",
            "ui-conversation",
        )
        assertTrue(source.contains("if (item.hasUnreadMention && item.unreadCount > 0) {"))
    }

    @Test
    fun `未读@扫描启用会话已读同步并只按 readTime 截断`() {
        val initializer = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/chatcore/sdk/NIMSDKInitializer.kt",
            "chatcore",
        )
        assertTrue("sessionReadAck 关闭时 getConversationReadTime 返回 misuse", initializer.contains("this.sessionReadAck = true"))

        val dataSource = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/conversation/data/ConversationDataSource.kt",
            "ui-conversation",
        )
        assertTrue("有 readTime 时不能按 unreadCount 限制扫描条数", dataSource.contains("limit = if (readTime != null) {"))
        assertTrue("未读边界必须继续使用 createTime <= readTime", dataSource.contains("message.createTime <= readTime"))
    }

    private fun readSource(relativePath: String, module: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val direct = File(dir, relativePath)
            if (direct.exists()) return direct.readText()
            val inModule = File(dir, "$module/$relativePath")
            if (inModule.exists()) return inModule.readText()
            dir = dir.parentFile
        }
        error("找不到 $relativePath")
    }
}
