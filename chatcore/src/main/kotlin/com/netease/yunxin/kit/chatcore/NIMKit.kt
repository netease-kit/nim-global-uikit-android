/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore

import android.content.Context
import android.content.SharedPreferences
import com.netease.yunxin.kit.chatcore.theme.Skin
import com.netease.yunxin.kit.chatcore.theme.Skins
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Skin status holder with dark color.
 *
 * ## Model (finalized by user 2026-12-03: Dark is also a skin)
 *
 * **Data Layer**: Dark is the third complete color scheme ([Skins.Dark]), alongside Default / Warm Sand.
 *
 * **UI layer**: The Appearance page is still composed of two sets of controls: "Theme radio + independent Dark switch"——
 * Because "changing the theme" and "switching dark colors" are two actions in the user's mind.
 *
 * This class is the converter between these two layers:
 *
 * | User operations | Internal status | External performance |
 * | --- | --- | --- |
 * | Theme select Warm Sand | `_skin = WarmSand` | [skin] emits WarmSand, [darkMode] = false |
 * | Turn on the Dark switch | `_skin = Dark`, **remember** the previous skin | [skin] emits Dark, [darkMode] = true |
 * | Turn off Dark switch | `_skin = previously remembered skin` | [skin] recovery, [darkMode] = false |
 *
 * "Remember the previous skin" is the key - otherwise you won't know which skin to return to after turning off the dark color.
 *
 * ## Invariants
 *
 * `darkMode == (skin.id == Skins.ID_DARK)`, the two states are derived from the same field and cannot be inconsistent.
 */
class NIMKit internal constructor() {

    private var prefs: SharedPreferences? = null

    // ---- Status ----

    private val _skin = MutableStateFlow(Skins.Default)

    /**
     * The currently active skin.When dark is on, it is [Skins.Dark].
     *
     * Just pass it to `NIMTheme(skin = ...)` directly.
     */
    val skin: StateFlow<Skin> = _skin.asStateFlow()

    private val _darkMode = MutableStateFlow(false)

    /** Dark switch status.Always equal to "whether the current skin is dark skin" */
    val darkMode: StateFlow<Boolean> = _darkMode.asStateFlow()

    /**
     * The skin id before darkening is turned on.Return to this set when turning off the dark colors.
     */
    private var skinBeforeDark: String = Skins.ID_DEFAULT

    private var initialized = false

    // ----Initialization ----

    /**
     * Initialize state and restore persistent values.Must be called before the UI reads state (usually in Application.onCreate).
     */
    fun initialize(context: Context, config: NIMKitConfig = NIMKitConfig()) {
        if (initialized) return
        initialized = true

        prefs = context.applicationContext
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

        // L3 (user choice) > L2 (host configuration) > L1 (library default)
        val savedSkinId = prefs?.getString(KEY_SKIN_ID, null)
        val savedDark = prefs?.let {
            if (it.contains(KEY_DARK_MODE)) it.getBoolean(KEY_DARK_MODE, false) else null
        }
        skinBeforeDark = prefs?.getString(KEY_SKIN_BEFORE_DARK, null) ?: config.initialSkinId

        val dark = savedDark ?: config.initialDarkMode
        applySkin(
            if (dark) Skins.Dark else Skins.byId(savedSkinId ?: config.initialSkinId),
        )
    }

    // ----Skin switch (Theme radio selection)----

    /**
     * Switch to bright skin.
     *
     * **If the current color is dark, the dark color will be turned off first** - The user selecting the theme means that they want to see that set of colors.
     *
     * @param id Registered skin id; pass [Skins.ID_DARK] which is equivalent to `setDarkMode(true)`
     */
    fun switchSkin(id: String) {
        if (id == Skins.ID_DARK) {
            setDarkMode(true)
            return
        }
        val target = Skins.byId(id)
        skinBeforeDark = target.id
        applySkin(target)

        prefs?.edit()
            ?.putString(KEY_SKIN_ID, target.id)
            ?.putString(KEY_SKIN_BEFORE_DARK, target.id)
            ?.putBoolean(KEY_DARK_MODE, false)
            ?.apply()
    }

    // ---- Dark switch ----

    /**
     * Switch dark color.
     *
     * - Open: switch to [Skins.Dark] and remember the current bright skin
     * - Off: Revert to remembered bright skin
     */
    fun setDarkMode(enabled: Boolean) {
        if (enabled == Skins.isDark(_skin.value)) return // Status unchanged

        if (enabled) {
            // Remember the current skin (if it is not dark), then switch to dark
            if (!Skins.isDark(_skin.value)) {
                skinBeforeDark = _skin.value.id
            }
            applySkin(Skins.Dark)
        } else {
            applySkin(Skins.byId(skinBeforeDark))
        }

        prefs?.edit()
            ?.putBoolean(KEY_DARK_MODE, enabled)
            ?.putString(KEY_SKIN_ID, _skin.value.id)
            ?.putString(KEY_SKIN_BEFORE_DARK, skinBeforeDark)
            ?.apply()
    }

    /** Toggle dark color (convenient method) */
    fun toggleDarkMode() = setDarkMode(!Skins.isDark(_skin.value))

    /** Reset to library defaults (clear persistence records) */
    fun resetToDefaults() {
        skinBeforeDark = Skins.ID_DEFAULT
        applySkin(Skins.Default)
        prefs?.edit()?.clear()?.apply()
    }

    // ---- Internal ----

    /**
     * The only write port - ensuring that [skin] and [darkMode] are always synchronized.
     *
     * Any changes to the skin must be done here, you cannot change one of them individually.
     */
    private fun applySkin(skin: Skin) {
        _skin.value = skin
        _darkMode.value = Skins.isDark(skin)
    }

    companion object {
        private const val PREF_NAME = "nimkit_appearance"
        private const val KEY_SKIN_ID = "skin_id"
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_SKIN_BEFORE_DARK = "skin_before_dark"

        /** Singleton: global state at the library level, read directly by the host */
        val instance: NIMKit by lazy { NIMKit() }
    }
}

/**
 * Host initialization configuration (L2 layer).The user's saved selections (L3) overwrite this.
 */
data class NIMKitConfig(
    val initialSkinId: String = Skins.ID_DEFAULT,
    val initialDarkMode: Boolean = false,
)
