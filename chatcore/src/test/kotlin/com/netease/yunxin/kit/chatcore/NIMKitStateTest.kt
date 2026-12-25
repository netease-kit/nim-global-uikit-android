/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore

import com.netease.yunxin.kit.chatcore.theme.Skins
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Skin/dark state machine testing for NIMKit.
 *
 * Model（user 2026-12-03 finalized「dark mode is also a skin」）：
 * - Data layer: Dark color is the third set `Skin`
 * - UI layer: Theme radio + independent Dark switch
 *
 * This verifies the conversion between the two——especially「turning off dark mode returns to the original skin」。
 *
 * does not depend on Android Context（`initialize` when not called `prefs` is null，state logic works as usual），
 * therefore this is a pure JVM test and does not require Robolectric。
 */
class NIMKitStateTest {

    private lateinit var kit: NIMKit

    @Before
    fun setUp() {
        kit = NIMKit()
    }

    // ---- Basic status ----

    @Test
    fun `初始状态是默认皮肤且暗色关闭`() {
        assertEquals(Skins.ID_DEFAULT, kit.skin.value.id)
        assertFalse(kit.darkMode.value)
    }

    @Test
    fun `切换皮肤不影响暗色开关`() {
        kit.switchSkin(Skins.ID_WARM_SAND)
        assertEquals(Skins.ID_WARM_SAND, kit.skin.value.id)
        assertFalse("切皮肤不应打开暗色", kit.darkMode.value)
    }

    // ---- Dark switch core logic ----

    @Test
    fun `打开暗色切到暗色皮肤`() {
        kit.setDarkMode(true)
        assertEquals(Skins.ID_DARK, kit.skin.value.id)
        assertTrue(kit.darkMode.value)
    }

    @Test
    fun `关掉暗色回到打开前的皮肤`() {
        // ⭐ Key case：Warm Sand → enable dark mode → disable dark mode，should return to Warm Sand instead of Default
        kit.switchSkin(Skins.ID_WARM_SAND)
        kit.setDarkMode(true)
        assertEquals(Skins.ID_DARK, kit.skin.value.id)

        kit.setDarkMode(false)
        assertEquals(
            "关掉暗色应回到打开前的暖沙，而不是默认",
            Skins.ID_WARM_SAND,
            kit.skin.value.id,
        )
        assertFalse(kit.darkMode.value)
    }

    @Test
    fun `从默认皮肤开暗色再关掉回到默认`() {
        kit.setDarkMode(true)
        kit.setDarkMode(false)
        assertEquals(Skins.ID_DEFAULT, kit.skin.value.id)
    }

    @Test
    fun `暗色开启时切换皮肤会退出暗色`() {
        kit.setDarkMode(true)
        assertEquals(Skins.ID_DARK, kit.skin.value.id)

        // userselecting a theme = means wanting to see those colors，so dark mode should be exited
        kit.switchSkin(Skins.ID_WARM_SAND)
        assertEquals(Skins.ID_WARM_SAND, kit.skin.value.id)
        assertFalse("选主题应退出暗色", kit.darkMode.value)
    }

    @Test
    fun `switchSkin 传暗色 id 等同于开暗色`() {
        kit.switchSkin(Skins.ID_DARK)
        assertEquals(Skins.ID_DARK, kit.skin.value.id)
        assertTrue(kit.darkMode.value)
    }

    @Test
    fun `重复设置同一暗色状态不改变选中皮肤`() {
        kit.switchSkin(Skins.ID_WARM_SAND)
        kit.setDarkMode(false) // It is already off and there should be no action.

        assertEquals(
            "已是关闭态时再关一次，不应重置皮肤",
            Skins.ID_WARM_SAND,
            kit.skin.value.id,
        )
        assertFalse(kit.darkMode.value)
    }

    @Test
    fun `toggleDarkMode 在开与关之间切换并保留皮肤记忆`() {
        kit.switchSkin(Skins.ID_WARM_SAND)

        kit.toggleDarkMode() // open
        assertEquals(Skins.ID_DARK, kit.skin.value.id)

        kit.toggleDarkMode() // close
        assertEquals(Skins.ID_WARM_SAND, kit.skin.value.id)
    }

    // ---- Invariant ----

    @Test
    fun `darkMode 恒等于当前皮肤是否为暗色`() {
        // Invariant: two states are derived from the same field and cannot be inconsistent
        val cases: List<() -> Unit> = listOf(
            { kit.switchSkin(Skins.ID_DEFAULT) },
            { kit.switchSkin(Skins.ID_WARM_SAND) },
            { kit.setDarkMode(true) },
            { kit.setDarkMode(false) },
            { kit.toggleDarkMode() },
            { kit.switchSkin(Skins.ID_DARK) },
        )
        cases.forEach { action ->
            action()
            assertEquals(
                "darkMode 应恒等于 skin 是否为暗色",
                Skins.isDark(kit.skin.value),
                kit.darkMode.value,
            )
        }
    }

    @Test
    fun `重置回到默认且关闭暗色`() {
        kit.switchSkin(Skins.ID_WARM_SAND)
        kit.setDarkMode(true)

        kit.resetToDefaults()
        assertEquals(Skins.ID_DEFAULT, kit.skin.value.id)
        assertFalse(kit.darkMode.value)
    }

    @Test
    fun `切换到不存在的皮肤 id 时回退默认`() {
        kit.switchSkin("not_exist")
        assertEquals(Skins.ID_DEFAULT, kit.skin.value.id)
        assertFalse(kit.darkMode.value)
    }
}
