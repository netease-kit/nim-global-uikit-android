/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamChatBannedMode
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamMemberRole
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Group chat input ban rules。
 *
 * Rules come from old projects `ChatUtils.isMute(currentMember, teamInfo)`：
 * Group owner/Administrators are not affected，Ordinary members are banned when the group is banned。
 */
class ChatTeamPolicyTest {

    @Test
    fun `群主和管理员不受群禁言影响`() {
        for (mode in V2NIMTeamChatBannedMode.values()) {
            assertFalse(isTeamChatMuted(mode, V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_OWNER))
            assertFalse(isTeamChatMuted(mode, V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER))
        }
    }

    @Test
    fun `普通成员在 UNBAN 时不禁言`() {
        assertFalse(
            isTeamChatMuted(
                V2NIMTeamChatBannedMode.V2NIM_TEAM_CHAT_BANNED_MODE_UNBAN,
                V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL,
            ),
        )
    }

    @Test
    fun `普通成员在全部禁言模式时都禁言`() {
        assertTrue(
            isTeamChatMuted(
                V2NIMTeamChatBannedMode.V2NIM_TEAM_CHAT_BANNED_MODE_BANNED_NORMAL,
                V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL,
            ),
        )
        assertTrue(
            isTeamChatMuted(
                V2NIMTeamChatBannedMode.V2NIM_TEAM_CHAT_BANNED_MODE_BANNED_ALL,
                V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL,
            ),
        )
    }

    @Test
    fun `成员或群信息未知时不禁言`() {
        assertFalse(
            isTeamChatMuted(
                V2NIMTeamChatBannedMode.V2NIM_TEAM_CHAT_BANNED_MODE_BANNED_ALL,
                null,
            ),
        )
        assertFalse(
            isTeamChatMuted(
                null,
                V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL,
            ),
        )
    }

    @Test
    fun `禁言输入区保留控件灰色禁用并保留取消禁言恢复路径`() {
        val areaSource = chatComposerSource()
        val composerSource = composerSource()
        val mutedBranch = areaSource.substringAfter("if (muted) {").substringBefore("} else if")
        assertTrue("禁言分支必须渲染 Composer", mutedBranch.contains("Composer("))
        assertTrue("禁言分支必须传 muted = true", mutedBranch.contains("muted = true"))
        assertTrue("禁言时不能渲染附件面板", !mutedBranch.contains("AttachPanel"))
        assertTrue("禁言时不能渲染表情面板", !mutedBranch.contains("ComposerEmojiPanel"))
        val normalBranch = areaSource.substringAfter("} else if (record is RecordState.Recording)")
        assertTrue("取消禁言后必须回到正常 Composer", normalBranch.contains("Composer("))
        assertTrue("取消禁言后必须传 muted = false", normalBranch.contains("muted = false"))

        assertTrue("旧 MutedInputBar 实现必须清理", !areaSource.contains("private fun MutedInputBar"))
        assertTrue(
            "Composer 必须支持禁言态参数",
            composerSource.contains("muted: Boolean = false"),
        )
        assertTrue(
            "禁言态输入框必须保留并禁用",
            composerSource.contains("enabled = !muted") &&
                composerSource.contains("readOnly = muted"),
        )
        assertTrue(
            "禁言态占位文案必须显示 Muted",
            composerSource.contains("R.string.chat_team_all_mute"),
        )
        assertTrue(
            "禁言态四个按钮和发送按钮必须统一禁用",
            composerSource.contains("EmojiButton(onClick = onEmojiClick, enabled = !muted)") &&
                composerSource.contains("enabled = !muted") &&
                composerSource.contains("onClick = onAttachClick") &&
                composerSource.contains("onClick = onVoiceClick") &&
                composerSource.contains("onClick = onPlusClick") &&
                composerSource.contains("SendButton(onClick = onSend, enabled = !muted)"),
        )
        assertTrue(
            "禁言态按钮必须使用灰色禁用色",
            composerSource.contains("onSurfaceVariant") &&
                composerSource.contains("sendButtonDisabled"),
        )
        assertTrue(
            "禁言态只能灰显输入胶囊，外层输入栏不能铺整条长方形背景",
            composerSource.contains(".background(Color.Transparent)\n            .padding(horizontal = ChatMetrics.Composer.PADDING_H)") &&
                !composerSource.contains(".background(if (muted) colors.surfaceVariant else Color.Transparent)"),
        )
    }

    private fun chatComposerSource(): String {
        val relative = "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/ChatComposerArea.kt"
        return listOf(File(relative), File("android/ui-chat/$relative"))
            .firstOrNull { it.exists() }
            ?.readText()
            ?: error("ChatComposerArea.kt not found")
    }

    private fun composerSource(): String {
        val relative = "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/composer/Composer.kt"
        return listOf(File(relative), File("android/ui-chat/$relative"))
            .firstOrNull { it.exists() }
            ?.readText()
            ?: error("Composer.kt not found")
    }
}
