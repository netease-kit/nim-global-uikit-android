package com.netease.yunxin.kit.im.contact.search

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/*User 2026-12-24: The Add Friend of non-friends is mentioned above, arranged in the order of the content, with a spacing of 60dp.*/
class UserCardNonFriendLayoutTest {

    @Test
    fun `非好友 Add Friend 位于资料区之后且隐藏 Basic Information`() {
        val screen = readSource(
            "android/ui-contact/src/main/kotlin/com/netease/yunxin/kit/im/contact/search/UserCardScreen.kt",
        )
        val profile = screen.indexOf("UserCardProfile(state = state, isOnline = isOnline)")
        val addFriend = screen.indexOf("UserCardAddFriendButton(")
        val basicInfo = screen.indexOf("UserCardBasicInformation(state = state)")
        assertTrue("Add Friend 应处于资料区之后", profile in 0 until addFriend)
        val basicInfoGuard = screen.substring((basicInfo - 600).coerceAtLeast(0), basicInfo)
        assertTrue("Basic Information 只能出现在 state.isFriend 分支内", basicInfoGuard.contains("if (state.isFriend)"))
        assertFalse("非好友 Add Friend 不能再固定在底部", screen.contains("Alignment.BottomCenter"))
        assertFalse("底部固定按钮的占位补偿应已删除", screen.contains("NON_FRIEND_ADD_BUTTON_RESERVE"))
    }

    @Test
    fun `非好友间距常量是 60dp`() {
        val metrics = readSource(
            "android/ui-contact/src/main/kotlin/com/netease/yunxin/kit/im/contact/search/UserCardMetrics.kt",
        )
        assertTrue(metrics.contains("val NON_FRIEND_SECTION_GAP = 60.dp"))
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
