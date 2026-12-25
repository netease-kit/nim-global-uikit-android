/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.chatcore.message.MessageStatus
import com.netease.yunxin.kit.chatcore.util.NIMFileUtils
import com.netease.yunxin.kit.im.chat.ui.bubble.metaTextOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Three pure functions for file messages。
 *
 * ## Why do these need to be tested?
 *
 * Size formatting and extension extraction are「Looks right、Actually wrong」high-risk areas：
 *
 * - `1023 B` Still `1.0 KB`？boundary difference 1 That's wrong
 * - `1.0 MB` Still `1 MB`？One more decimal point will make users feel unprofessional.
 * - `archive.tar.gz` take `gz` Still `tar.gz`？
 * - What is displayed when there is no extension？
 *
 * These are not conspicuous on the interface，You can't even notice it with the naked eye.。
 */
class FileMetaTest {

    @Test
    fun `小于 1KB 直接显示字节`() {
        assertEquals("0 B", NIMFileUtils.formatSize(0))
        assertEquals("1 B", NIMFileUtils.formatSize(1))
        // 1023 is the closest 1KB number of bytes，should still show B
        assertEquals("1023 B", NIMFileUtils.formatSize(1023))
    }

    @Test
    fun `1024 字节是 1KB 且去掉小数点`() {
        assertEquals("1 KB", NIMFileUtils.formatSize(1024))
        assertEquals("1.5 KB", NIMFileUtils.formatSize(1536))
    }

    @Test
    fun `1MB 边界`() {
        assertEquals("1 MB", NIMFileUtils.formatSize(1024L * 1024))
        // 1.5MB = 1572864
        assertEquals("1.5 MB", NIMFileUtils.formatSize(1024L * 1024 * 3 / 2))
    }

    @Test
    fun `GB 级文件`() {
        assertEquals("1 GB", NIMFileUtils.formatSize(1024L * 1024 * 1024))
    }

    @Test
    fun `负数与异常值不崩`() {
        // File size theory will not be negative，But SDK pass 0 or outliers are possible
        assertEquals("0 B", NIMFileUtils.formatSize(-1))
    }

    @Test
    fun `扩展名提取保留原始大小写`() {
        assertEquals("pdf", NIMFileUtils.extensionOf("report.pdf"))
        assertEquals("MP4", NIMFileUtils.extensionOf("clip.MP4"))
    }

    @Test
    fun `多段扩展名取最后一段`() {
        // archive.tar.gz of「Type」Yes gz（Compressed package），No tar
        assertEquals("gz", NIMFileUtils.extensionOf("archive.tar.gz"))
    }

    @Test
    fun `无扩展名返回空串`() {
        assertEquals("", NIMFileUtils.extensionOf("README"))
        // Hidden files starting with dot but no extension
        assertEquals("", NIMFileUtils.extensionOf(".gitignore"))
    }

    @Test
    fun `发送中显示百分比而不是大小`() {
        assertEquals("45%", metaOf(size = 2_000_000, status = MessageStatus.SENDING, progress = 45))
    }

    @Test
    fun `成功显示大小`() {
        assertEquals("1.9 MB", metaOf(size = 2_000_000, status = MessageStatus.SUCCESS, progress = 100))
    }

    @Test
    fun `失败显示失败文案`() {
        assertEquals(FAILED, metaOf(size = 2_000_000, status = MessageStatus.FAILED, progress = 0))
    }

    @Test
    fun `文件名单行中间省略且大小位于名称下方`() {
        val source = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/bubble/FileBubble.kt",
        )
        assertTrue("文件名最多展示一行", source.contains("maxLines = 1"))
        assertTrue(
            "文件名单行超长时中间省略",
            source.contains("overflow = TextOverflow.MiddleEllipsis"),
        )
        val nameStart = source.indexOf("text = content.name")
        val sizeStart = source.indexOf("metaTextOf(content.size")
        assertTrue("文件大小必须在文件名之后展示", nameStart >= 0 && sizeStart > nameStart)
    }

    /** Forward to the pure function under test，Didn't pass the test Composable*/
    private fun metaOf(size: Long, status: MessageStatus, progress: Int): String =
        metaTextOf(size, status, progress, FAILED)

    private companion object {
        const val FAILED = "发送失败"
    }

    private fun readSource(relativePath: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val direct = File(dir, relativePath)
            if (direct.exists()) return direct.readText()
            val inModule = File(dir, "ui-chat/$relativePath")
            if (inModule.exists()) return inModule.readText()
            dir = dir.parentFile
        }
        error("找不到 $relativePath")
    }
}
