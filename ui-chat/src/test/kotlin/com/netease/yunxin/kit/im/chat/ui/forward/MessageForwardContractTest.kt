/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.forward

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Source-level guards for key constraints on forwarding links（This round of rework has been implemented）。
 *
 * Lock down four things that have gone wrong before：
 * 1. The forwarding success judgment cannot be used errorCode == 0（The success code is 200 / sendingState is the correct semantics）；
 * 2. item by item/The merged and forwarded postscript is only sent to the target where the original message was successfully sent.；
 * 3. Multiple choice P.S./Send can no longer be retained「Postscript for failed targets」；
 * 4. ChatScreen Forwarding exceptions must be reset forwarding logo。
 */
class MessageForwardContractTest {

    @Test
    fun `转发成功判定使用 sendingState 而非 errorCode 0`() {
        val source = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/forward/MessageForwardService.kt",
            "ui-chat",
        )
        assertTrue(
            "canForward 必须基于 sendingState 判定发送成功",
            source.contains("V2NIM_MESSAGE_SENDING_STATE_SUCCEEDED"),
        )
        // Remove the comments and check again，Avoid comments「Used errorCode == 0」False positive。
        val code = source.lines()
            .filterNot { it.trimStart().startsWith("//") || it.trimStart().startsWith("*") }
            .joinToString("\n")
        assertFalse(
            "不能用 errorCode == 0 判定成功（成功码是 200）",
            code.contains("errorCode == 0"),
        )
    }

    @Test
    fun `逐条和合并转发附言只发成功目标`() {
        val source = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/forward/MessageForwardService.kt",
            "ui-chat",
        )
        assertTrue(
            "逐条/合并转发必须收集成功目标",
            source.contains("succeededConversations") && source.contains("linkedSetOf<String>()"),
        )
        assertTrue(
            "附言必须使用成功目标列表",
            source.contains("sendPostscript(postscript, succeededConversations.toList(), showRead)"),
        )
        assertFalse(
            "不能再把全部 conversationIds 传给 sendPostscript（失败目标也发）",
            source.contains("sendPostscript(postscript, conversationIds, showRead)"),
        )
    }

    @Test
    fun `转发协程异常会复位 forwarding`() {
        val source = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/ChatScreen.kt",
            "ui-chat",
        )
        assertTrue("forwarding 必须有 try/catch/finally 保护", source.contains("} finally {"))
        assertTrue("finally 里复位 forwarding", source.contains("forwarding = false"))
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
