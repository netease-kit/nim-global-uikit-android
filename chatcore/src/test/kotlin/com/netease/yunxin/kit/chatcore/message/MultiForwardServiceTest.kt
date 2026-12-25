/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Constructed test for merging forwarded (chat log) file contents.
 *
 * Align old project `MessageHelper.createForwardMessageListFileDetail`:
 * The first line is header JSON, and each line from the second line onwards is a serialized message.
 */
class MultiForwardServiceTest {

    private fun msg(clientId: String, serverId: String) = NIMessage(
        key = "s:$serverId",
        messageClientId = clientId,
        messageServerId = serverId,
        conversationId = "team_1",
        conversationType = ConversationType.TEAM,
        senderId = "sender",
        senderName = "sender",
        senderAvatar = "",
        createTime = 1L,
        isSelf = false,
        status = MessageStatus.SUCCESS,
        progress = 100,
        content = Content.Text(clientId),
    )

    @Test
    fun `buildForwardFileContent 第一行是 header 第二行起是消息`() {
        val content = MultiForwardService.buildForwardFileContent(
            listOf("msg-1", "msg-2"),
        )
        val lines = content.split("\n")
        assertEquals(3, lines.size)
        assertTrue("header 必须包含 version", lines[0].contains("\"version\":0"))
        assertTrue("header 必须包含 terminal", lines[0].contains("\"terminal\":1"))
        assertTrue("header 必须包含 sdk_version", lines[0].contains("\"sdk_version\""))
        assertTrue("header 必须包含 message_count", lines[0].contains("\"message_count\":2"))
        assertEquals("msg-1", lines[1])
        assertEquals("msg-2", lines[2])
    }

    @Test
    fun `buildForwardFileContent 空列表返回空串`() {
        assertEquals("", MultiForwardService.buildForwardFileContent(emptyList()))
    }

    @Test
    fun `message_count 跟随实际消息数量`() {
        val one = MultiForwardService.buildForwardFileContent(listOf("only"))
        assertTrue(one.split("\n")[0].contains("\"message_count\":1"))
    }

    @Test
    fun `合并转发详情重复 serverId 时改用唯一 clientId key`() {
        val messages = listOf(
            msg(clientId = "client-a", serverId = "same-server-id"),
            msg(clientId = "client-b", serverId = "same-server-id"),
            msg(clientId = "client-c", serverId = "same-server-id"),
        )

        val fixed = MultiForwardService().ensureUniqueForwardMessageKeys(messages)

        assertEquals(
            listOf("c:client-a", "c:client-b", "c:client-c"),
            fixed.map { it.key },
        )
    }

    @Test
    fun `合并转发详情 key 唯一时不改动原 key`() {
        val messages = listOf(
            msg(clientId = "client-a", serverId = "server-a"),
            msg(clientId = "client-b", serverId = "server-b"),
        )

        val fixed = MultiForwardService().ensureUniqueForwardMessageKeys(messages)

        assertEquals(listOf("s:server-a", "s:server-b"), fixed.map { it.key })
    }
}
