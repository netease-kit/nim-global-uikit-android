/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.mark

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Tag list sorting、time and files/Source code guard of voice receiving side style。
 *
 * User 2026-12-23 Confirm：
 * - Mark list continues by pressing Mark reverse chronological order；
 * - Three-file format and five-language resources for time multiplexed message pages；
 * - The bubble style on the receiving side of the multiplexed message list in the file and voice content area。
 */
class MarkedListPolicyTest {

    @Test
    fun `标记列表仍按 Mark 时间倒序`() {
        val service = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/chatcore/message/MarkedMessageService.kt",
            "chatcore",
        )
        assertTrue(
            "标记列表必须继续按 Mark 时间倒序",
            service.contains("messages.sortedByDescending { msg ->") &&
                service.contains("markTimeByClientId[msg.messageClientId] ?: 0L"),
        )
        assertTrue(
            "Mark 时间映射必须读取 mark.createTime",
            service.contains("mark.createTime"),
        )
    }

    @Test
    fun `标记卡片时间复用消息页格式与五语资源`() {
        val screen = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/mark/MarkedListScreen.kt",
            "ui-chat",
        )
        assertTrue(
            "标记卡片时间必须走全局消息时间展示入口",
            screen.contains("NIMMessageTimeDisplay.text(item.createTime)"),
        )
        val display = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/common/NIMMessageTimeDisplay.kt",
            "ui-chat",
        )
        assertTrue(
            "全局消息时间展示必须使用消息页资源格式",
            display.contains("R.string.time_format_y_m_d_h_m") &&
                display.contains("R.string.time_format_m_d_h_m"),
        )
        assertTrue(
            "全局消息时间展示必须走 MessageTimeFormatter",
            display.contains("MessageTimeFormatter.format("),
        )
        assertFalse(
            "标记页不能再保留独立的 MMMM d 时间格式",
            screen.contains("MMMM d, yyyy, h:mm a") ||
                screen.contains("formatTime(item.createTime)"),
        )
    }

    @Test
    fun `文件和语音内容区使用标记页独立样式`() {
        val screen = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/mark/MarkedListScreen.kt",
            "ui-chat",
        )
        assertTrue(
            "文件消息使用独立标记内容组件",
            screen.contains("MarkedKind.FILE -> markedFileContent(item, fileDownloading, fileProgress, onFileClick)") &&
                screen.contains("private fun markedFileContent") &&
                screen.contains("FileTypeIcon("),
        )
        assertTrue(
            "语音消息使用独立标记内容组件",
            screen.contains("MarkedKind.AUDIO -> markedAudioContent(") &&
                screen.contains("private fun markedAudioContent") &&
                screen.contains("MarkedAudioWaveform("),
        )
        assertFalse(
            "标记文件语音不再复用聊天页气泡组件",
            screen.contains("ChatBubble(") ||
                screen.contains("FileBubble(") ||
                screen.contains("AudioBubble("),
        )
        assertTrue(
            "标记语音时长走消息页统一时长格式化",
            screen.contains("formatDurationClock(durationMs)") &&
                screen.contains("audioDurationMs"),
        )
    }

    @Test
    fun `标记页交互按老工程补齐`() {
        val screen = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/mark/MarkedListScreen.kt",
            "ui-chat",
        )
        assertTrue(
            "文件消息需要可点击并走本机打开或下载打开链路",
            screen.contains("markedFileContent(item, fileDownloading, fileProgress, onFileClick)") &&
                screen.contains(".clickable(onClick = onClick)") &&
                screen.contains("openMarkedFile(") &&
                screen.contains("MessageAttachmentService") &&
                screen.contains("openWithSystem("),
        )
        assertTrue(
            "文本查看弹窗需要白色背景和长按复制",
            screen.contains(".background(Color.White)") &&
                screen.contains("onLongClick = onLongClick") &&
                screen.contains("clipboardManager.setText(AnnotatedString(text))"),
        )
        assertTrue(
            "更多弹窗需要无标题、分割线及文本 Copy 操作",
            screen.contains("MarkSheetDivider()") &&
                screen.contains("R.string.chat_action_copy") &&
                screen.contains("onCopy"),
        )
        assertTrue(
            "语音消息需要可点击播放并维护播放态",
            screen.contains("viewModel.playAudio(item)") &&
                screen.contains("playingAudioKey") &&
                screen.contains("isPlaying = isPlaying"),
        )
    }

    @Test
    fun `语音计时与已下载文件直接打开链路存在`() {
        val mark = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/mark/MarkedListScreen.kt",
            "ui-chat",
        )
        val player = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/chatcore/audio/AudioPlayer.kt",
            "chatcore",
        )
        val chatVm = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/ChatViewModel.kt",
            "ui-chat",
        )
        val opens = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/attachment/AttachmentUtils.kt",
            "ui-chat",
        )
        assertTrue("播放器需暴露共享实例与进度", player.contains("val shared: AudioPlayer") && player.contains("elapsedRealtime"))
        assertTrue("标记语音计时需消费播放进度", mark.contains("elapsedSeconds") && mark.contains("audioProgressMs"))
        assertTrue("标记文件需优先打开已下载缓存", mark.contains("tryOpenExisting") && mark.contains("markedFileCachePath"))
        assertTrue("聊天文件需优先打开本地路径", chatVm.contains("localPath") && chatVm.contains("File(it).isFile"))
        assertTrue("系统打开需授予读写权限", opens.contains("FLAG_GRANT_WRITE_URI_PERMISSION"))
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
