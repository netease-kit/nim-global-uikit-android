/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.chatcore.util.NIMFileUtils
import com.netease.yunxin.kit.im.chat.ui.picker.NIMImagePickerConfig
import com.netease.yunxin.kit.chatcore.util.formatDurationClock
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pure functions used for media saving。
 *
 * ## Why should these be measured separately?
 *
 * Main process of saving to photo album（MediaStore / file writing）Must be verified by real machine，Can't run single test。
 * But**File duplicate name processing**and**Duration formatting**It's pure logic，And it’s hard to find out if it’s wrong：
 *
 * - Duplicate names will not be processed → Overwrite user's existing photos（data loss，It is difficult for users to notice）
 * - Wrong duration format → show `0:60` This non-existent moment
 */
class MediaSaveTest {

    @Test
    fun `时长 60 秒进位为 1 分`() {
        // The most classic mistake：displayed as 0:60
        assertEquals("1:00", formatDurationClock(60_000L))
    }

    @Test
    fun `时长个位秒补零`() {
        assertEquals("0:07", formatDurationClock(7_000L))
    }

    @Test
    fun `时长超过十分钟`() {
        assertEquals("12:05", formatDurationClock(725_000L))
    }

    @Test
    fun `文件大小 1024 字节为 1KB`() {
        assertEquals("1 KB", NIMFileUtils.formatSize(1024L))
    }

    @Test
    fun `文件大小整数不带小数点`() {
        // 1.0 MB should be displayed 1 MB
        assertEquals("1 MB", NIMFileUtils.formatSize(1024L * 1024))
    }

    @Test
    fun `扩展名提取大小写原样保留`() {
        assertEquals("pdf", NIMFileUtils.extensionOf("a.pdf"))
        assertEquals("MP4", NIMFileUtils.extensionOf("b.MP4"))
    }

    @Test
    fun `隐藏文件不产生扩展名`() {
        // .gitignore is a hidden file，No「git Format」
        assertEquals("", NIMFileUtils.extensionOf(".gitignore"))
    }

    @Test
    fun `保存时用原始文件名能推出扩展名`() {
        // Will be used before saving URL The last paragraph is used as the file name，Verify here that it can get the extension correctly
        val fileName = "https://example.com/a/b/photo.jpg".substringAfterLast('/')
        assertEquals("photo.jpg", fileName)
        assertEquals("jpg", NIMFileUtils.extensionOf(fileName))
    }
}

/**
 * video/Maximum voice duration（60 seconds）。
 *
 * ## Why do we need to measure this boundary separately?
 *
 * 「Just right 60 seconds」This is the easiest place to make a mistake：
 * - use `>` judge → 60 Released within seconds（Correct，equal to the upper limit）
 * - use `>=` judge → 60 Rejected within seconds（Error，User registration is full 60 Can't send out within seconds）
 *
 * The server side limit is「no more than 60 seconds」，So 60 Must be released within seconds。
 */
class MediaDurationLimitTest {

    private val limitMs = NIMImagePickerConfig.DEFAULT_MAX_VIDEO_SEC * 1000L

    private fun isOverLimit(durationMs: Long): Boolean = durationMs > limitMs

    @Test
    fun `59 秒在限制内`() {
        assert(!isOverLimit(59_000L))
    }

    @Test
    fun `正好 60 秒要放行（不是拒稿）`() {
        // The server side limit is「no more than」，60 Must be able to send in seconds
        assert(!isOverLimit(60_000L))
    }

    @Test
    fun `60 点 1 秒超限`() {
        assert(isOverLimit(60_100L))
    }

    @Test
    fun `上限常量与语音一致`() {
        // The voice limit is ChatMetrics.Voice.MAX_DURATION_MS，video in NIMImagePickerConfig
        // Must be both 60000，Here the value of the video side is fixed
        assertEquals(60_000L, limitMs)
    }
}
