/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme

import com.netease.yunxin.kit.chatcore.theme.skin.DarkColors
import com.netease.yunxin.kit.chatcore.theme.skin.DefaultColors
import com.netease.yunxin.kit.chatcore.theme.skin.WarmSandColors

/**
 * Skin Registry.
 *
 * ## Model (finalized by user 2026-12-03: Dark is also a skin)
 *
 * Three complete color schemes juxtaposed:
 *
 * | id | name | description |
 * | --- | --- | --- |
 * | [ID_DEFAULT] | Default | Cool White (Basic Skin) |
 * | [ID_WARM_SAND] | Warm Sand | Warm Sand |
 * | [ID_DARK] | Dark | Dark color |
 *
 * ## The relationship between UI layer and data layer
 *
 * - **UI**: The Appearance page has three skin options: Default / Warm Sand / Dark
 * - **Data**: The dark color is the third set of `Skin`, switched through the same `switchSkin` entry as other skins
 *
 * The three skins share the same set of selection models to avoid the UI maintaining two states of skin and dark switch at the same time.
 *
 * ## Add new skin
 *
 * Just add a `Skin` instance to [all] (only one copy of `colors` is needed, five groups of non-color Tokens are automatically shared
 * [com.netease.yunxin.kit.chatcore.theme.token.CommonTokens]），
 * There are zero changes to the code of public components and three UI modules.
 */
object Skins {

    const val ID_DEFAULT = "default"
    const val ID_WARM_SAND = "warm_sand"
    const val ID_DARK = "dark"

    /** Base skin (default): cool white */
    val Default: Skin = Skin(id = ID_DEFAULT, colors = DefaultColors)

    /** Warm sand skin: warm tone, forming a discernible difference between warm and cold at a glance from the default */
    val WarmSand: Skin = Skin(id = ID_WARM_SAND, colors = WarmSandColors)

    /** Dark Skins: A Complete Set of Dark Color Matches */
    val Dark: Skin = Skin(id = ID_DARK, colors = DarkColors)

    /**
     * All skins available for selection on the Appearance page.
     *
     * The order is the display order of the skin list, with dark colors juxtaposed with other skins.
     */
    val selectable: List<Skin> = listOf(Default, WarmSand, Dark)

    /** All skins (including dark) for [byId] lookup */
    private val all: List<Skin> = selectable + Dark

    /** Search by id; fall back to default skin if not found (to avoid crashes caused by dirty data) */
    fun byId(id: String?): Skin = all.firstOrNull { it.id == id } ?: Default

    /** Whether you have dark skin */
    fun isDark(skin: Skin): Boolean = skin.id == ID_DARK
}
