/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.ui.component

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/*Regression testing of the display conditions and positioning of the online green dot in the session list.*/
class ConversationOnlineDotTest {

    @Test
    fun `在线点与头像右下角对齐`() {
        assertEquals(4.dp, ONLINE_DOT_INSET)
        assertEquals((BADGE_OVERFLOW + BADGE_SHIFT_X) / 2, ONLINE_DOT_INSET)
    }

    @Test
    fun `会话列表只在线单聊显示绿点`() {
        val source = readRowSource()
        assertTrue("只有在线单聊显示在线点", source.contains("if (item.isP2P && isOnline)"))
        assertTrue("在线点必须传 online = true", source.contains("online = true"))
        assertFalse("离线不能再画灰点", source.contains("online = isOnline"))
    }

    private fun readRowSource(): String {
        val relative = "src/main/kotlin/com/netease/yunxin/kit/im/conversation/ui/component/NIMConversationRow.kt"
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val direct = File(dir, relative)
            if (direct.exists()) return direct.readText()
            val inModule = File(dir, "ui-conversation/$relative")
            if (inModule.exists()) return inModule.readText()
            dir = dir.parentFile
        }
        error("找不到 NIMConversationRow.kt")
    }
}
