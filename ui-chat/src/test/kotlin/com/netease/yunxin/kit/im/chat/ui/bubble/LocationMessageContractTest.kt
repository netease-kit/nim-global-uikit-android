/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.bubble

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * map（location）Source code level guard of message display link。
 *
 * User 2026-12-16 demand：
 * 1. Only supports display、Not supported for sending；
 * 2. The default map is taken from the old project；
 * 3. The layout is based on the old project normal Layout，Color according to new project token；
 * 4. Data analysis is based on old projects（LOCATION + V2NIMMessageLocationAttachment）；
 * 5. mark page、The merge and forward details page is also supported。
 */
class LocationMessageContractTest {

    @Test
    fun `Content 支持 Location 且 mapper 按老工程解析`() {
        val message = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/chatcore/message/NIMessage.kt",
            "chatcore",
        )
        assertTrue("Content 必须有 Location 子类", message.contains("data class Location("))
        assertTrue(
            "Location 标题、地址、经纬度字段",
            message.contains("val title: String") &&
                message.contains("val address: String") &&
                message.contains("val latitude: Double") &&
                message.contains("val longitude: Double"),
        )

        val mapper = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/chatcore/message/MessageMapper.kt",
            "chatcore",
        )
        assertTrue(
            "mapper 必须识别 V2NIM_MESSAGE_TYPE_LOCATION",
            mapper.contains("V2NIMMessageType.V2NIM_MESSAGE_TYPE_LOCATION ->"),
        )
        assertTrue(
            "mapper 必须用 V2NIMMessageLocationAttachment 读取地理解析字段",
            mapper.contains("V2NIMMessageLocationAttachment") &&
                mapper.contains("att.address") &&
                mapper.contains("att.latitude") &&
                mapper.contains("att.longitude"),
        )
        assertTrue("mapper 标题取 message.text", mapper.contains("title = raw.text.orEmpty()"))
    }

    @Test
    fun `气泡布局按老工程 normal 几何且颜色走主题 token`() {
        val metrics = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/ChatMetrics.kt",
            "ui-chat",
        )
        assertTrue("宽度 260dp（固定尺寸）", metrics.contains("val WIDTH: Dp = 260.dp"))
        assertTrue("圆角 12dp（老工程 normal）", metrics.contains("val CORNER: Dp = 12.dp"))
        assertTrue("地图区 88dp", metrics.contains("val MAP_HEIGHT: Dp = 88.dp"))
        assertTrue("标题 16sp", metrics.contains("val TITLE_FONT_SIZE: Int = 16"))
        assertTrue("地址 12sp", metrics.contains("val ADDRESS_FONT_SIZE: Int = 12"))

        val bubble = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/bubble/LocationBubble.kt",
            "ui-chat",
        )
        assertTrue("默认地图图来自老工程资源", bubble.contains("R.drawable.ic_chat_location_default"))
        assertTrue(
            "气泡背景与文本一致（bubbleSelf/bubbleOther）",
            bubble.contains("colors.bubbleSelf") && bubble.contains("colors.bubbleOther"),
        )
        assertTrue(
            "文字色走 onBubbleSelf/onBubbleOther",
            bubble.contains("colors.onBubbleSelf") && bubble.contains("colors.onBubbleOther"),
        )
    }

    @Test
    fun `聊天行列表与转发服务都接入 Location`() {
        val row = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/list/MessageRow.kt",
            "ui-chat",
        )
        assertTrue("MessageRow 渲染 Location 气泡", row.contains("is Content.Location -> LocationBubble("))

        val list = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/list/MessageList.kt",
            "ui-chat",
        )
        assertTrue("contentTypeOf 识别 location", list.contains("is Content.Location -> \"location\""))

        val forward = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/forward/MessageForwardService.kt",
            "ui-chat",
        )
        assertTrue("合并转发摘要取 address", forward.contains("is Content.Location -> content.address"))
        assertTrue("转发预览含地理位置占位", forward.contains("is Content.Location -> previewText(R.string.forward_preview_location, context)"))
    }

    @Test
    fun `标记页与合并转发详情支持 Location`() {
        val marked = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/chatcore/message/MarkedMessageService.kt",
            "chatcore",
        )
        assertTrue("summarize 必须处理 V2NIM_MESSAGE_TYPE_LOCATION", hasCode(marked, "V2NIM_MESSAGE_TYPE_LOCATION"))
        assertTrue("MarkedKind 含 LOCATION", marked.contains("LOCATION,"))
        assertTrue("summarize 产出 LOCATION 摘要", marked.contains("MarkedSummary(kind = MarkedKind.LOCATION"))

        val screen = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/mark/MarkedListScreen.kt",
            "ui-chat",
        )
        assertTrue("MarkedListScreen 有 LOCATION 分支", screen.contains("MarkedKind.LOCATION ->"))

        // Merge and forward details page reuse MessageRow，New Location automatically take effect after；
        // Keep here「Details page is still available MessageRow rendering」not be changed to independent when。
        val detail = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/forward/ForwardDetailScreen.kt",
            "ui-chat",
        )
        assertTrue("详情页复用 MessageRow", detail.contains("MessageList(") || detail.contains("MessageRow("))
    }

    @Test
    fun `会话列表最后一条消息支持地理摘要`() {
        val mapper = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/conversation/data/ConversationMapper.kt",
            "ui-conversation",
        )
        assertTrue(mapper.contains("V2NIMMessageType.V2NIM_MESSAGE_TYPE_LOCATION ->"))
        assertTrue(mapper.contains("ConversationPreview.Location("))

        val text = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/conversation/ui/ConversationText.kt",
            "ui-conversation",
        )
        assertTrue(text.contains("is ConversationPreview.Location ->"))
    }

    private fun hasCode(source: String, needle: String): Boolean =
        source.lines().any { line -> line.contains(needle) && !line.trimStart().startsWith("//") }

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
