/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.netease.yunxin.kit.chatcore.theme.token.SkinColors
import com.netease.yunxin.kit.chatcore.theme.token.SkinIcons
import com.netease.yunxin.kit.chatcore.theme.token.SkinMotion
import com.netease.yunxin.kit.chatcore.theme.token.SkinShapes
import com.netease.yunxin.kit.chatcore.theme.token.SkinSpacing
import com.netease.yunxin.kit.chatcore.theme.token.SkinTypography
import com.netease.yunxin.kit.chatcore.theme.token.toMaterialColorScheme
import com.netease.yunxin.kit.chatcore.theme.token.toMaterialShapes
import com.netease.yunxin.kit.chatcore.theme.token.toMaterialTypography

/**
 * Unified injection point in the skin.
 *
 * ## Model (finalized by user 2026-12-03: Dark is also a skin)
 *
 * **Dark is not an overlay mode, but a complete color scheme**, alongside [Skins.Default] / [Skins.WarmSand].
 *
 * ## UI layer vs data layer
 *
 * - **UI**: The Appearance page is composed of two sets of controls: "Theme radio + independent Dark switch"
 * - **Data**: switch dark = select [Skins.Dark]; turn off = return to previous skin
 *
 * [NIMKit] is responsible for this layer of conversion (`skin` / `darkMode` / `setDarkMode`),
 * This class is only responsible for injecting the "currently effective skin" into the combination tree.
 *
 * ## Usage
 *
 * ```kotlin
 * val skin by NIMKit.instance.skin.collectAsState()
 * NIMTheme(skin = skin) { AppNavHost() }
 * ```
 *
 * Business code read-only semantic entry ([colors] / [isDark] / [typography], etc.),
 * Direct access to `Skin.colors` is prohibited.
 */
object NIMTheme {

    /**
     * The entire project pop-up window has a unified mask color: #00000066.
     *
     * All new pop-up windows/bottom pop-up layers no longer define mask transparency respectively. Please use this constant directly when adding new ones;
     * If you need to adjust the pop-up window mask of the entire project later, you only need to modify it here.
     */
    val DialogScrim: Color = Color(0x66000000)

    private val LocalSkin = staticCompositionLocalOf<Skin> {
        error("NIMTheme must be applied at the root of the composable tree")
    }

    private val LocalDarkMode = staticCompositionLocalOf { false }

    /** The skin currently in effect (maybe a dark skin) */
    val skin: Skin
        @Composable
        @ReadOnlyComposable
        get() = LocalSkin.current

    /** Currently active color palette */
    val colors: SkinColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSkin.current.colors

    /** Do you currently have dark skin? */
    val isDark: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalDarkMode.current

    val typography: SkinTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalSkin.current.typography

    val shapes: SkinShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalSkin.current.shapes

    val spacing: SkinSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalSkin.current.spacing

    val icons: SkinIcons
        @Composable
        @ReadOnlyComposable
        get() = LocalSkin.current.icons

    val motion: SkinMotion
        @Composable
        @ReadOnlyComposable
        get() = LocalSkin.current.motion

    /**
     * @param skin The currently effective skin (may be dark skin)
     */
    @Composable
    operator fun invoke(
        skin: Skin,
        content: @Composable () -> Unit,
    ) {
        val isDark = Skins.isDark(skin)

        CompositionLocalProvider(
            LocalSkin provides skin,
            LocalDarkMode provides isDark,
        ) {
            // Material3 only implements the base as a component; its color palette/font scale is mapped by the current skin.
            // Ensure that third-party M3 components also follow the skin
            MaterialTheme(
                colorScheme = skin.colors.toMaterialColorScheme(isDark),
                typography = skin.typography.toMaterialTypography(),
                shapes = skin.shapes.toMaterialShapes(),
                content = content,
            )
        }
    }
}
