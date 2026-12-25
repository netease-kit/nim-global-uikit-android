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
 * Picture group「Long press one of the → The pop-up window only displays this one」source code level guard。
 *
 * User 2026-12-17 feedback bug：
 * > 「Two consecutive pictures I sent，Long press one of the pop-up windows，Both images appear in the pop-up window」
 *
 * root cause：Long press callback does not distinguish which picture in the group，Pop-up window preview takes the entire group `imageRun` Redraw，
 * So the entire group of two pictures were drawn into the pop-up window.。
 */
class ImageGroupLongPressPreviewTest {

    @Test
    fun `图片组长按回调回传被长按的那一张`() {
        val bubble = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/bubble/ImageGroupBubble.kt",
            "ui-chat",
        )
        assertTrue(
            "ImageGroupBubble.onLongPress 必须带 index",
            bubble.contains("onLongPress: (index: Int) -> Unit") ||
                bubble.contains("onLongPress: (Int) -> Unit"),
        )
        assertTrue(
            "每张卡片按自己的 index 回调",
            bubble.contains("onLongPress = { onLongPress(index) }"),
        )
    }

    @Test
    fun `MessageRow 把被长按的图片消息透传出去`() {
        val row = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/list/MessageRow.kt",
            "ui-chat",
        )
        assertTrue("MessageRow 有 onLongPressImage 参数", row.contains("onLongPressImage: (NIMessage) -> Unit"))
        assertTrue(
            "图片组分支按 index 取具体消息并回调",
            row.contains("group.getOrNull(index)?.let(onLongPressImage)"),
        )
    }

    @Test
    fun `MessageList 长按带出被长按的图片`() {
        val list = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/list/MessageList.kt",
            "ui-chat",
        )
        assertTrue(
            "onLongPress 第 4 参为被长按的图片消息",
            list.contains("(NIMessage, Rect, List<NIMessage>, NIMessage?) -> Unit"),
        )
        assertTrue("透传 pressedImage", list.contains("listItem.imageRun, pressedImageRef"))
        assertTrue("接收 onLongPressImage 回调", list.contains("onLongPressImage = { img -> pressedImageRef = img }"))
    }

    @Test
    fun `ChatOverlays 预览只画被长按的那一张`() {
        val overlays = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/ChatOverlays.kt",
            "ui-chat",
        )
        assertTrue("预览消息取 pressedImage", overlays.contains("val previewMessage = pressedImage ?: message"))
        assertTrue(
            "预览 imageRun 收敛为单张",
            overlays.contains("val previewImageRun = if (pressedImage != null) listOf(pressedImage) else imageRun"),
        )
        assertTrue(
            "MessageRow 用 previewImageRun",
            overlays.contains("imageRun = previewImageRun"),
        )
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
