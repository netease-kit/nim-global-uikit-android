package com.netease.yunxin.kit.im.chat.ui.teamsetting

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 2026-12-23 User confirmation：Only group avatars are clickable，Permission inheritance，Refresh avatar after successful update。*/
class GroupAvatarUpdateTest {

    @Test
    fun `群资料更新权限沿用老工程规则`() {
        assertTrue(canUpdateTeamInfo(MemberRole.OWNER, isDiscussionGroup = false, updateInfoAll = false))
        assertTrue(canUpdateTeamInfo(MemberRole.MANAGER, isDiscussionGroup = false, updateInfoAll = false))
        assertFalse(canUpdateTeamInfo(MemberRole.NORMAL, isDiscussionGroup = false, updateInfoAll = false))
        assertTrue(canUpdateTeamInfo(MemberRole.NORMAL, isDiscussionGroup = false, updateInfoAll = true))
        assertTrue(canUpdateTeamInfo(MemberRole.NORMAL, isDiscussionGroup = true, updateInfoAll = false))
    }

    @Test
    fun `去掉整个群头部的点击并仅给头像加选择事件`() {
        val screen = readSource("android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/teamsetting/TeamSettingScreen.kt")
        assertFalse("旧挂整个 GroupHero 的 onOpenProfile 点击不能保留", screen.contains("onOpenProfile"))
        assertTrue(screen.contains("private fun GroupHero(team: TeamSummary, onAvatarClick: (() -> Unit)?)"))
        assertTrue(screen.contains("Modifier.clip(CircleShape).clickable(onClick = onAvatarClick)"))
        assertTrue("Group ID 的长按复制要保留", screen.contains("onLongClick = {"))
        assertTrue("只给有权限的头像传点击事件", screen.contains("onOpenAvatar = if (canUpdateAvatar)"))
        assertTrue(screen.contains("NIMAvatarChoiceSheet("))
    }

    @Test
    fun `选择头像后上传并更新，成功才刷新页面头像`() {
        val screen = readSource("android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/teamsetting/TeamSettingScreen.kt")
        assertTrue(screen.contains("if (result.hasSelection)"))
        assertTrue(screen.contains("viewModel.updateTeamAvatar(path)"))

        val vm = readSource("android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/teamsetting/TeamSettingViewModel.kt")
        assertTrue(vm.contains("NIMTeamCreationService().uploadAvatar(avatarPath)"))
        assertTrue(vm.contains("dataSource.setTeamAvatar(teamId, url)"))
        assertTrue(vm.contains("current.team.copy(avatarUrl = url)"))
        assertTrue("无权更新时不能发起头像请求", vm.contains("canUpdateTeamInfo(content.selfRole"))

        val dataSource = readSource("android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/teamsetting/TeamSettingDataSource.kt")
        assertTrue(dataSource.contains("suspend fun setTeamAvatar(teamId: String, avatarUrl: String)"))
        assertTrue(dataSource.contains("params.setAvatar(avatarUrl)"))
    }

    @Test
    fun `头像弹窗没有实际选择时不会回退到默认头像`() {
        val sheet = readSource("android/ui-contact/src/main/kotlin/com/netease/yunxin/kit/im/contact/ui/avatar/NIMAvatarChoiceSheet.kt")
        assertTrue(sheet.contains("val hasSelection: Boolean = false"))
        assertTrue(sheet.contains("hasSelection = resultPath.isNotBlank() || pendingDefaultRes != null"))
    }

    private fun readSource(relativePath: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            if (File(dir, "RULES.md").exists()) return File(dir, relativePath).readText()
            dir = dir.parentFile
        }
        error("找不到仓库根目录")
    }
}
