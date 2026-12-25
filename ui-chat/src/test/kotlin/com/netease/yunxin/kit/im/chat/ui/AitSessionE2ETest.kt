/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * @ functional**end-to-end link**：input `@` → Pop-up window opens。
 *
 * ## Why is this test needed?
 *
 * User reported「Input box input @ No pop-ups pop up」。
 *
 * The root cause is not diff Algorithm is wrong，Rather**The link is down**：
 * `AitSession.onInput` This method is written、Single test also covers `AitInputController`，
 * But `ChatViewModel.onInputChange` inside**never calls it**——it only adjusts
 * `onExternalTextChange`，And that method is clearly stated「not generated @ event」。
 *
 * That is to say：Every part has been tested and is correct，But**Parts are not connected**。
 * Single test only tests a single class，Can't find this problem。
 *
 * So this test deliberately starts from [AitSession] of**External interface**set off，
 * Simulation「The user typed a character」this thing，Assert final state。
 */
class AitSessionE2ETest {

    /** Test scope。Create one for each use case，Don't worry about it after running（TestScope Does not hold threads）*/
    private val scope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.Dispatchers.Unconfined,
    )

    private fun tfv(text: String, cursor: Int = text.length) =
        TextFieldValue(text = text, selection = TextRange(cursor))

    /**
     * Core use cases：input `@`，The pop-up window must be opened。
     *
     * group chat（`isGroup = true`）Only then。
     */
    @Test
    fun `群聊输入 @ - 弹窗打开`() {
        val session = AitSession("123|1|456", scope)

        assertFalse("初始不该弹窗", session.sheetVisible.value)

        session.onInput(
            old = tfv(""),
            new = tfv("@"),
            isGroup = true,
        )

        assertTrue("打 @ 后弹窗必须打开", session.sheetVisible.value)
    }

    @Test
    fun `单聊输入 @ - 不弹窗`() {
        val session = AitSession("123|2|456", scope)

        session.onInput(
            old = tfv(""),
            new = tfv("@"),
            isGroup = false,
        )

        assertFalse("单聊不做 @（Q4）", session.sheetVisible.value)
    }

    @Test
    fun `输入普通字符 - 不弹窗`() {
        val session = AitSession("123|1|456", scope)

        session.onInput(old = tfv(""), new = tfv("a"), isGroup = true)

        assertFalse(session.sheetVisible.value)
    }

    @Test
    fun `粘贴含 @ 的文本 - 不弹窗`() {
        val session = AitSession("123|1|456", scope)

        // insert once 11 characters，`@` is one of them → No「Take the initiative to fight @」
        session.onInput(old = tfv(""), new = tfv("hello@world"), isGroup = true)

        assertFalse("粘贴不该弹窗", session.sheetVisible.value)
    }

    @Test
    fun `@ 后面接着打字 - 弹窗关闭`() {
        val session = AitSession("123|1|456", scope)

        session.onInput(old = tfv(""), new = tfv("@"), isGroup = true)
        assertTrue(session.sheetVisible.value)

        // Keep playing「Zhang」
        session.onInput(old = tfv("@"), new = tfv("@张"), isGroup = true)

        assertFalse("继续打字应关闭弹窗", session.sheetVisible.value)
    }

    /**
     * After selecting members：The text becomes `@name `，Pop-up window closes，The draft has a valid range。
     */
    @Test
    fun `选中成员 - 文本替换且弹窗关闭`() {
        val session = AitSession("123|1|456", scope)

        session.onInput(old = tfv(""), new = tfv("@"), isGroup = true)
        assertTrue(session.sheetVisible.value)

        val current = session.lastValue()
        val after = session.select(
            candidate = com.netease.yunxin.kit.chatcore.message.AitMember(
                accountId = "zs",
                teamNick = "张三",
                avatarUrl = "",
            ),
            current = current,
            allName = "所有人",
        )

        assertNotNull("选中应返回新状态", after)
        assertEquals("@张三 ", after!!.text)
        assertFalse("选完应关闭弹窗", session.sheetVisible.value)

        // There should be one valid item in the draft @
        val payload = session.payload()
        assertNotNull("应有发送载荷", payload)
        assertEquals(listOf("zs"), payload!!.accountIds)
    }

    /**
     * Reset after sending：Clear draft、Clear range、Pop-up window closes。
     */
    @Test
    fun `reset 后完全干净`() {
        val session = AitSession("123|1|456", scope)
        session.onInput(old = tfv(""), new = tfv("@"), isGroup = true)
        session.select(
            candidate = com.netease.yunxin.kit.chatcore.message.AitMember(
                accountId = "zs",
                teamNick = "张三",
                avatarUrl = "",
            ),
            current = session.lastValue(),
            allName = "所有人",
        )

        session.reset()

        assertFalse(session.sheetVisible.value)
        assertTrue("区间应清空", session.rangesFlow().value.isEmpty())
        assertEquals(null, session.payload())
    }

    /**
     * External changes（Clear after sending、Insert emoticon）Cannot trigger pop-ups。
     */
    @Test
    fun `外部改文本到含 @ - 不弹窗`() {
        val session = AitSession("123|1|456", scope)

        // Simulation「After inserting the emoticon, the text becomes @」
        session.syncExternal("@")

        assertFalse("外部改动不该弹窗", session.sheetVisible.value)
    }

    /**
     * After closing the pop-up window，`@` stay in text（Q5：when ordinary characters）。
     */
    @Test
    fun `关闭弹窗 - 文本不变`() {
        val session = AitSession("123|1|456", scope)
        session.onInput(old = tfv("hi"), new = tfv("hi@"), isGroup = true)

        session.dismissSheet()

        assertFalse(session.sheetVisible.value)
        // Not valid in draft @（No one selected）
        assertEquals(null, session.payload())
    }
}
