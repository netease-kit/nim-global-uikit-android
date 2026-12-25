package com.netease.yunxin.kit.im.chat.ui.teamsetting

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 2026-12-23 User confirmation：Invite others / Edit group info options first Group owner，after Everyone。*/
class TeamSettingChoiceOrderTest {

    @Test
    fun `权限勾选弹窗先 Group owner 再 Everyone`() {
        val rows = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/teamsetting/TeamSettingRows.kt",
        )
        val options = rows.substringAfter("options = listOf(", "")
            .substringBefore("onSelect =", "")
        val owner = options.indexOf("R.string.team_setting_owner_admin")
        val everyone = options.indexOf("R.string.team_setting_everyone")
        assertTrue("没有找到 Group owner 选项", owner >= 0)
        assertTrue("没有找到 Everyone 选项", everyone >= 0)
        assertTrue("Group owner 必须在 Everyone 前面", owner < everyone)
        assertTrue("选项必须绑定权限值，不能依赖索引", rows.contains("val all = option.isAllMembers"))
    }

    @Test
    fun `勾选弹窗按选项值回调而不再按索引计算 Everyone`() {
        val sheet = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/teamsetting/TeamSettingChoiceSheet.kt",
        )
        assertTrue(sheet.contains("onSelect: (TeamSettingChoiceOption) -> Unit"))
        assertTrue(sheet.contains("onSelect(option)"))
        assertTrue(sheet.contains("val isAllMembers: Boolean"))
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
