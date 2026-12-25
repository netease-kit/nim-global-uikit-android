/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Merge forwarding (chat records) raw JSON parsing test.
 *
 * ## Why it is necessary to test
 *
 * Parse error = entire message type is displayed as "not supported".This logic is a pure function (no Android dependencies),
 * There is no reason for unforeseen circumstances.Sample JSON key and old project
 * `ChatKitUIConstant.KEY_MULTI_TRANSMIT_*` is verbatim identical.
 */
class ForwardedHistoryRecordTest {

    @Test
    fun `标准 JSON 全字段解析`() {
        val raw = """
            {"type":101,"data":{"sessionId":"s1","sessionName":"项目群",
            "url":"https://a/b.txt","md5":"abc","depth":1,
            "abstracts":[{"senderNick":"Lucas Reed","content":"Hello","userAccId":"u1"},
            {"senderNick":"Liam Carter","content":"Hi","userAccId":"u2"},
            {"senderNick":"Sophia Reed","content":"你好","userAccId":"u3"}]}}
        """.trimIndent()

        val info = ForwardedHistoryRecord.parse(raw)
        assertNotNull(info)
        info!!
        assertEquals("s1", info.sessionId)
        assertEquals("项目群", info.sessionName)
        assertEquals("https://a/b.txt", info.url)
        assertEquals("abc", info.md5)
        assertEquals(1, info.depth)
        assertEquals(3, info.abstracts.size)
        assertEquals("Lucas Reed", info.abstracts[0].senderNick)
        assertEquals("Hello", info.abstracts[0].content)
        assertEquals("u1", info.abstracts[0].senderId)
    }

    @Test
    fun `type 不是101 不认`() {
        // CDR type=1, similar structure - there must be no misjudgment
        val callRaw = """{"type":1,"status":2,"data":{"sessionId":"x"}}"""
        assertNull(ForwardedHistoryRecord.parse(callRaw))

        // No type field at all
        assertNull(ForwardedHistoryRecord.parse("""{"data":{"sessionId":"x"}}"""))

        // Empty string / null
        assertNull(ForwardedHistoryRecord.parse(""))
        assertNull(ForwardedHistoryRecord.parse(null))
    }

    @Test
    fun `abstracts 缺失时摘要为空列表 标题仍可渲染`() {
        val raw = """{"type":101,"data":{"sessionId":"s","sessionName":"群"}}"""
        val info = ForwardedHistoryRecord.parse(raw)
        assertNotNull(info)
        assertTrue(info!!.abstracts.isEmpty())
        assertEquals("群", info.sessionName)
    }

    @Test
    fun `昵称缺失回退 accId`() {
        // Old project optString(SEND_NICK, userAccId) behavior
        val raw = """
            {"type":101,"data":{"sessionName":"g",
            "abstracts":[{"content":"hi","userAccId":"acc-9"}]}}
        """.trimIndent()
        val info = ForwardedHistoryRecord.parse(raw)
        assertNotNull(info)
        assertEquals("acc-9", info!!.abstracts[0].senderNick)
    }

    @Test
    fun `字段顺序无关且 data 可省略`() {
        // abstracts first, no data package, depth default → 1
        val raw = """
            {"abstracts":[{"userAccId":"u1","content":"x","senderNick":"n"}],
            "type":101,"sessionName":"直接顶层"}
        """.trimIndent()
        val info = ForwardedHistoryRecord.parse(raw)
        assertNotNull(info)
        assertEquals("直接顶层", info!!.sessionName)
        assertEquals(1, info.depth)
        assertEquals(1, info.abstracts.size)
    }

    @Test
    fun `二次编码包装剥掉后再解析`() {
        val raw = "\"{\\\"type\\\":101,\\\"data\\\":{\\\"sessionName\\\":\\\"g\\\"}}\""
        val info = ForwardedHistoryRecord.parse(raw)
        assertNotNull(info)
        assertEquals("g", info!!.sessionName)
    }

    @Test
    fun `摘要内容含转义引号`() {
        // In the Kotlin string, \\" is first converted to \" to form a legal JSON escape form.
        //(The raw sent by the real SDK is in this form)
        val raw =
            "{\"type\":101,\"data\":{\"sessionName\":\"g\"," +
                "\"abstracts\":[{\"senderNick\":\"a\",\"content\":\"say \\\"hi\\\"\",\"userAccId\":\"u\"}]}}"
        val info = ForwardedHistoryRecord.parse(raw)
        assertNotNull(info)
        assertEquals("say \"hi\"", info!!.abstracts[0].content)
    }

    /**
     * The slash in the URL sent by the server is in the JSON escape form `https:\/\/host\/path`.
     *
     * Only restore `\"` / `\\` without restoring `\/`, which will cause the url to have a backslash and the download will inevitably fail.
     * (Real machine performance: The merged forwarding details always "failed to load").
     */
    @Test
    fun `url 与 md5 的斜杠转义必须还原`() {
        // \\/ in Kotlin represents \/ in JSON
        val raw =
            "{\"type\":101,\"data\":{\"sessionId\":\"s1\",\"sessionName\":\"g\"," +
                "\"url\":\"https:\\/\\/nim-nosdn.yunxinsvr.com\\/MjYxNDkzNzE=\\/bmlt\"," +
                "\"md5\":\"1533cbddc593f70ebb42078eb6c65c93\"}}"
        val info = ForwardedHistoryRecord.parse(raw)
        assertNotNull(info)
        assertEquals("https://nim-nosdn.yunxinsvr.com/MjYxNDkzNzE=/bmlt", info!!.url)
        assertTrue("url 不能再含反斜杠", !info.url.contains('\\'))
        assertEquals("1533cbddc593f70ebb42078eb6c65c93", info.md5)
    }

    @Test
    fun `二次编码包装里 url 的斜杠同样还原`() {
        // After the outer secondary encoding, the field content is a two-level escape of \\\/\\\/
        val inner = "{\"type\":101,\"data\":{\"sessionName\":\"g\"," +
            "\"url\":\"https:\\/\\/host\\/a.txt\"}}"
        val wrapped = "\"" + inner.replace("\"", "\\\"") + "\""
        val info = ForwardedHistoryRecord.parse(wrapped)
        assertNotNull(info)
        assertEquals("https://host/a.txt", info!!.url)
    }
}
