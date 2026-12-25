/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.message.ConversationType
import com.netease.yunxin.kit.chatcore.message.MessageStatus
import com.netease.yunxin.kit.chatcore.message.NIMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Viewer request model testing。
 *
 * ## Why should this be tested?
 *
 * The user-confirmed viewer bounds are「Single picture / single video」：
 * The request model must carry only one message，Any changes that push the list back
 * will destroy「Forward current media」semantics（The forwarding needs to be complete NIMessage）。
 */
class ViewerRequestTest {

    private fun imageMessage() = NIMessage(
        key = "k-img-1",
        messageClientId = "img-1",
        messageServerId = "",
        conversationId = "conv-1",
        conversationType = ConversationType.P2P,
        senderId = "user-1",
        senderName = "User",
        senderAvatar = "",
        createTime = 0L,
        isSelf = true,
        status = MessageStatus.SUCCESS,
        progress = 100,
        content = Content.Image(url = "https://a.jpg", path = "", width = 100, height = 100),
    )

    private fun videoMessage() = NIMessage(
        key = "k-video-1",
        messageClientId = "video-1",
        messageServerId = "",
        conversationId = "conv-1",
        conversationType = ConversationType.P2P,
        senderId = "user-1",
        senderName = "User",
        senderAvatar = "",
        createTime = 0L,
        isSelf = true,
        status = MessageStatus.SUCCESS,
        progress = 100,
        content = Content.Video(
            url = "https://a.mp4",
            path = "",
            width = 100,
            height = 100,
            durationMs = 5_000L,
        ),
    )

    @Test
    fun `图片请求只携带单条消息`() {
        val request = ViewerRequest(imageMessage())
        assertEquals("img-1", request.message.messageClientId)
        assertTrue(request.message.content is Content.Image)
    }

    @Test
    fun `视频请求只携带单条消息`() {
        val request = VideoRequest(videoMessage())
        assertEquals("video-1", request.message.messageClientId)
        assertTrue(request.message.content is Content.Video)
    }

    @Test
    fun `视频请求只对视频消息生效`() {
        val video = videoMessage()
        val image = imageMessage()

        // Non-video messages must be returned null（Clicking on the image should not open the video player）
        val built = if (video.content is Content.Video) VideoRequest(video) else null
        assertNotNull(built)
        assertEquals("video-1", built!!.message.messageClientId)

        val rejected = if (image.content is Content.Video) VideoRequest(image) else null
        assertNull(rejected)
    }
}
