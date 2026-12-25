/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import com.netease.yunxin.kit.chatcore.i18n.LocaleController
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.os.demo.ui.component.SecondaryNavBar
import com.netease.yunxin.kit.im.os.demo.ui.languageLabel
import com.netease.yunxin.kit.im.os.demo.R
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier

/**
 * Language selection page.
 *
 * Five languages ​​+ following system. Activity reconstruction after switching (AppCompat mechanism),
 * The page status is saved by `rememberSaveable` and will not return to the home page.
 *
 * ⚠️ After switching to Arabic, the entire App becomes RTL, and the return arrow/right arrow will be automatically mirrored.
 */
@Composable
fun LanguageScreen(onBack: () -> Unit) {
    val colors = NIMTheme.colors
    val spacing = NIMTheme.spacing
    val current by LocaleController.current.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        SecondaryNavBar(
            title = stringResource(R.string.setting_language),
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.surface)
                .verticalScroll(rememberScrollState())
        ) {
            LocaleController.Language.entries.forEach { language ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(spacing.settingRowHeight)
                        .selectable(
                            selected = language == current,
                            onClick = { LocaleController.setLanguage(language) }
                        )
                        .padding(horizontal = spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    RadioButton(
                        selected = language == current,
                        onClick = { LocaleController.setLanguage(language) }
                    )
                    Text(
                        text = languageLabel(language),
                        style = NIMTheme.typography.body,
                        color = colors.onSurface
                    )
                }
            }
        }
    }
}
