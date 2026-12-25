/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.netease.yunxin.kit.chatcore.i18n.LocaleController
import com.netease.yunxin.kit.im.os.demo.R

/**
 * Language → Display name.
 *
 * The display name is placed in the **demo resource** instead of the `LocaleController` enumeration:
 * The language code is the data and the display name is the multilingual resource.
 *
 * ## Why not translate them all
 *
 * `English` / `Français` / `日本语` / `العربية` **leave as is** - the convention for language lists is
 * Write in the language itself so native users can find theirs even if they don't recognize the current interface language.
 *
 * Only "Follow System" follows the current interface language translation (it is a function item, not a language name).
 */
@Composable
fun languageLabel(language: LocaleController.Language): String = when (language) {
    LocaleController.Language.SYSTEM -> stringResource(R.string.language_system)
    // The language name is written in the language itself by convention and is not translated - see the file header description.
    LocaleController.Language.CHINESE -> "简体中文" // guard:allow visual language; keep the native language name
    LocaleController.Language.ENGLISH -> "English"
    LocaleController.Language.FRENCH -> "Français"
    LocaleController.Language.JAPANESE -> "日本語" // guard:allow visual language; keep the native language name
    LocaleController.Language.ARABIC -> "العربية"
}
