/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.ui.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The outer circle and geometric rules of the unread number marker/DND red dot.
 *
 * - Digital unread corner badge: bright skin retains 2dp white circle, dark skin is transparent (the only entry is `badgeRingColor`).
 * - Do not disturb red dot: 8dp solid red dot, no outer ring, located in the upper right corner of the avatar, 2dp from the top/right of the avatar.
 *
 * The following invariants are fixed here:
 * 1. The constant itself must be pure white
 * 2. The calling point of the digital badge cannot be changed back to `colors.surface`, and must be changed to `badgeRingColor`
 * 3. DND red dots are not allowed to have `scrimColor` / white circles
 */
class BadgeRingTest {

    @Test
    fun `白圈常量必须是纯白`() {
        assertEquals(Color.White, BADGE_RING_WHITE)
    }

    /*The unread number badge still displays [badgeRingColor]; the DND red dot has no white circle.*/
    @Test
    fun `数字未读角标的外圈走 badgeRingColor`() {
        val source = readRowSource()
        assertFalse(
            "不许用 colors.surface 做角标外圈（亮色下会失去白圈，红块糊进头像）",
            source.contains("scrimColor = colors.surface"),
        )
        assertEquals(
            "仅数字未读角标保留 scrimColor，且应传 badgeRingColor",
            1,
            Regex("scrimColor = badgeRingColor").findAll(source).count(),
        )
        assertTrue(
            "badgeRingColor 必须按皮肤判断，暗色返回透明",
            source.contains("Skins.isDark(NIMTheme.skin)"),
        )
    }

    @Test
    fun `免打扰红点按UI稿为8dp无白圈并位于头像右上`() {
        assertEquals(8.dp, MUTED_DOT_SIZE)
        assertEquals(2.dp, DOT_INSET)
        assertEquals(2.dp, DOT_TOP)

        val badgeSource = readComponentSource("NIMConversationBadge.kt")
        val mutedDotSource = badgeSource
            .substringAfter("internal fun MutedDot")
            .substringBefore("\n}\n")
        assertTrue(
            "红点本体必须使用 8dp 常量",
            mutedDotSource.contains("size(MUTED_DOT_SIZE)"),
        )
        assertFalse(
            "免打扰红点不能带 scrimColor 白圈",
            mutedDotSource.contains("scrimColor"),
        )
        assertFalse(
            "免打扰红点不能通过 padding 画外圈",
            mutedDotSource.contains("padding("),
        )
    }

    /**
 * Find the source code upwards from the current working directory.
     *
 * The cwd of a single test may be the module directory or the warehouse root, so try upwards step by step.
 * Avoid hard-coding the path and causing it to crash when changing machines.
     */
    private fun readRowSource(): String {
        return readComponentSource("NIMConversationRow.kt")
    }

    private fun readComponentSource(fileName: String): String {
        val relative = "src/main/kotlin/com/netease/yunxin/kit/im/conversation/ui/component/$fileName"
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val candidate = File(dir, relative)
            if (candidate.exists()) return candidate.readText()
            val inModule = File(dir, "ui-conversation/$relative")
            if (inModule.exists()) return inModule.readText()
            dir = dir.parentFile
        }
        error("找不到 $fileName，无法校验角标规则")
    }
}
