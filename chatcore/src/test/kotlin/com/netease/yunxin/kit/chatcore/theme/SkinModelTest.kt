/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme

import com.netease.yunxin.kit.chatcore.theme.token.CommonTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Invariant testing of skin data models.
 *
 * Model (finalized by user 2026-12-03): **Dark is also a skin** – three complete color schemes side by side.
 *
 * These assertions protect four design decisions:
 * 1. All skins share the same non-color Token
 * 2. The only difference between skins is color
 * 3. Dark is the third set of skins, but **does not appear in the Theme radio selection list** (controlled by the switch)
 * 4. byId can find all three sets
 */
class SkinModelTest {

    @Test
    fun `所有皮肤共用同一份非色彩 Token`() {
        allSkins().forEach { skin ->
            assertSame("${skin.id} typography", CommonTokens.typography, skin.typography)
            assertSame("${skin.id} shapes", CommonTokens.shapes, skin.shapes)
            assertSame("${skin.id} spacing", CommonTokens.spacing, skin.spacing)
            assertSame("${skin.id} icons", CommonTokens.icons, skin.icons)
            assertSame("${skin.id} motion", CommonTokens.motion, skin.motion)
        }
    }

    @Test
    fun `皮肤之间只有颜色不同`() {
        val skins = allSkins()
        // The colors of any two sets must be different (otherwise the skin is meaningless)
        for (i in skins.indices) {
            for (j in i + 1 until skins.size) {
                assertNotEquals(
                    "${skins[i].id} 与 ${skins[j].id} 的主色应不同",
                    skins[i].colors.primary,
                    skins[j].colors.primary,
                )
            }
        }
        // Five groups of non-color Tokens must all have the same reference
        val base = skins.first()
        skins.drop(1).forEach { skin ->
            assertSame(base.typography, skin.typography)
            assertSame(base.shapes, skin.shapes)
            assertSame(base.spacing, skin.spacing)
            assertSame(base.icons, skin.icons)
            assertSame(base.motion, skin.motion)
        }
    }

    @Test
    fun `暗色是第三套皮肤但不进入 Theme 单选列表`() {
        // Data layer: Dark color is a complete set of Skin
        assertEquals(Skins.ID_DARK, Skins.Dark.id)
        assertTrue("暗色肤色板应独立存在", Skins.Dark.colors !== Skins.Default.colors)

        // UI layer: The Theme single selection only lists Default / WarmSand, and the dark color is controlled by the switch.
        assertEquals("Theme 单选应只有 2 项", 2, Skins.selectable.size)
        assertTrue("Theme 单选不应包含暗色", Skins.selectable.none { Skins.isDark(it) })
        assertTrue("Theme 单选应包含默认", Skins.selectable.contains(Skins.Default))
        assertTrue("Theme 单选应包含暖沙", Skins.selectable.contains(Skins.WarmSand))
    }

    @Test
    fun `isDark 只对暗色皮肤为真`() {
        assertTrue(Skins.isDark(Skins.Dark))
        assertTrue(!Skins.isDark(Skins.Default))
        assertTrue(!Skins.isDark(Skins.WarmSand))
    }

    @Test
    fun `byId 能查到全部三套皮肤且未命中时回退默认`() {
        assertSame(Skins.Default, Skins.byId(null))
        assertSame(Skins.Default, Skins.byId("not_exist"))
        assertSame(Skins.Default, Skins.byId(Skins.ID_DEFAULT))
        assertSame(Skins.WarmSand, Skins.byId(Skins.ID_WARM_SAND))
        assertSame(Skins.Dark, Skins.byId(Skins.ID_DARK))
    }

    @Test
    fun `默认皮肤是单选列表第一项`() {
        assertSame(Skins.Default, Skins.selectable.first())
    }

    private fun allSkins() = listOf(Skins.Default, Skins.WarmSand, Skins.Dark)
}
