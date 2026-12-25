/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.i18n

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Runtime language switching.
 *
 * `setApplicationLocales` based on AppCompat 1.6.1 - it comes with a compatible implementation in API 21+
 * (Internally done through Activity recreate + override configuration), no manual management required.
 *
 * ## Supported languages
 *
 * Chinese (baseline, `values/`), English (`values-en/`), French (`values-fr/`),
 * Japanese (`values-ja/`), Arabic (`values-ar/`).
 *
 * ## Switching method
 *
 * - [setLanguage]: Specify language
 * - [followSystem]: restore the follow system
 *
 * Activity will be rebuilt after switching (this is the mechanism of AppCompat), and the page status needs to pass
 * `rememberSaveable` / ViewModel save, see `design.md` §3.5.
 */
object LocaleController {

    /**
     * Supported languages.The null language code means "follow the system".
     *
     * **Do not put display name here**: The language name is the localized resource (`R.string.language_*`),
     * Hard-coding in the enumeration will result in "the language is changed but the items in the list remain unchanged".
     * The name of the language itself is usually written in that language (English / Français / Japanese / العربية not translated),
     * Only the "following system" needs to follow the current interface language, so it is provided by the host resource.
     */
    enum class Language(val code: String?) {
        SYSTEM(null),
        CHINESE("zh"),
        ENGLISH("en"),
        FRENCH("fr"),
        JAPANESE("ja"),
        ARABIC("ar"),
    }

    private val RTL_LANGUAGES = setOf("ar", "he", "fa", "ur")

    private const val PREFS_NAME = "nim_locale_preferences"
    private const val KEY_EXPLICIT_LANGUAGE = "explicit_language"
    private const val SYSTEM_LANGUAGE = "system"

    private val _current = MutableStateFlow(Language.ENGLISH)
    private var applicationContext: Context? = null

    /** Current language (used to set interface echo) */
    val current: StateFlow<Language> = _current.asStateFlow()

    /**
     * Initialization: Read the saved language of AppCompat; default to English when starting for the first time without language preference.
     * Should be called in Application.onCreate.
     *
     * @param context is used to read the first-time startup default language and the user's selected language preference.
     */
    fun initialize(context: Context) {
        applicationContext = context.applicationContext
        val locales = AppCompatDelegate.getApplicationLocales()
        val languageTag = locales.toLanguageTags()
        val code = languageTag.substringBefore('-').takeIf { it.isNotBlank() }
        if (code != null) {
            _current.value = Language.entries.firstOrNull { it.code == code } ?: Language.ENGLISH
            return
        }

        val preferences = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        when (preferences.getString(KEY_EXPLICIT_LANGUAGE, null)) {
            SYSTEM_LANGUAGE -> _current.value = Language.SYSTEM
            null -> {
                _current.value = Language.ENGLISH
                preferences.edit().putString(KEY_EXPLICIT_LANGUAGE, Language.ENGLISH.code).apply()
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(Language.ENGLISH.code))
            }
            else -> {
                val savedCode = preferences.getString(KEY_EXPLICIT_LANGUAGE, Language.ENGLISH.code)
                _current.value = Language.entries.firstOrNull { it.code == savedCode } ?: Language.ENGLISH
            }
        }
    }

    /**
     * Switch language.The activity is rebuilt, which is expected behavior.
     *
     * @param language target language; [Language.SYSTEM] indicates recovery follow system
     */
    fun setLanguage(language: Language) {
        _current.value = language
        val locales = if (language.code == null) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(language.code)
        }
        applicationContext
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_EXPLICIT_LANGUAGE, language.code ?: SYSTEM_LANGUAGE)
            ?.apply()
        AppCompatDelegate.setApplicationLocales(locales)
    }

    /** Restore following system */
    fun followSystem() = setLanguage(Language.SYSTEM)

    /**
     * The Locale actually used by the current App.
     *
     * ## Why can’t we use `Locale.getDefault()` directly?
     *
     * This project uses AppCompat’s per-app language (users can select the language individually within the app).
     * If the user switches the App to English but the system is in Chinese,
     * `Locale.getDefault()` will return Chinese - the time format and number format will be inconsistent with the interface text.
     *
     * Value order:
     * 1. AppCompat’s actual effective language list (only has value if selected by the user)
     * 2. Neither is set (follow the system) → use the system default
     *
     * Purpose: Chat message time formatting must pass this instead of `Locale.getDefault()`.
     */
    fun currentLocale(): Locale {
        val locales = AppCompatDelegate.getApplicationLocales()
        if (!locales.isEmpty) {
            locales[0]?.let { return it }
        }
        return Locale.getDefault()
    }

    /**
     * Whether the current language is RTL (Arabic, etc.).
     *
     * Note: Layout mirroring itself is automatically handled by Compose’s `LocalLayoutDirection`.
     * This method is only used in scenarios that require explicit judgment of direction (such as self-drawn components, icon mirroring).
     * **Should** not be used for layout mirroring - always use `start`/`end` for layout.
     */
    fun isRtl(locale: Locale = Locale.getDefault()): Boolean =
        locale.language in RTL_LANGUAGES
}
