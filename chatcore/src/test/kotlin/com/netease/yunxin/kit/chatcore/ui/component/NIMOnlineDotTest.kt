/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.ui.component

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Online green dot spec regression testing. */
class NIMOnlineDotTest {

    @Test
    fun `默认在线点规格统一为十点外径与一点内描边`() {
        assertEquals(10.dp, ONLINE_DOT_DEFAULT_SIZE)
        assertEquals(1.dp, ONLINE_DOT_DEFAULT_BORDER)
        assertEquals(6.dp, NIMOnlineDotLargeAvatarInset)
    }

    @Test
    fun `在线点使用主题绿与内描边且不再使用旧色值`() {
        val source = readSource("NIMOnlineDot.kt")
        assertTrue("在线填充必须使用主题 presenceOnline", source.contains("NIMTheme.colors.presenceOnline"))
        assertTrue("描边必须使用 borderWidth 内描边", source.contains("border(width = borderWidth"))
        assertFalse("不能退回旧的 #84ED85 在线色", source.contains("84ED85"))
    }

    private fun readSource(fileName: String): String {
        val relative = "src/main/kotlin/com/netease/yunxin/kit/chatcore/ui/component/$fileName"
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val direct = File(dir, relative)
            if (direct.exists()) return direct.readText()
            val inModule = File(dir, "chatcore/$relative")
            if (inModule.exists()) return inModule.readText()
            dir = dir.parentFile
        }
        error("找不到 $fileName")
    }
}
