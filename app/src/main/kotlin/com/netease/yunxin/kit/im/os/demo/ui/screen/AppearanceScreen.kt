/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.ui.screen

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.NIMKit
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.Skin
import com.netease.yunxin.kit.chatcore.theme.Skins
import com.netease.yunxin.kit.im.os.demo.ui.component.SecondaryNavBar
import com.netease.yunxin.kit.im.os.demo.ui.skinLabel
import com.netease.yunxin.kit.im.os.demo.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier

/**
 * Appearance settings page (design draft screen 03D).
 *
 * ## Structure (strictly according to the design draft)
 *
 * ```
 * ┌ Theme ─────────────────────┐
 * │ ○ Default [Two-color preview] │ ← Line height 56
 * │ ○ Warm Sand [Two-color preview] │
 * │ ○ Dark [Two-color preview] │
 * ├────────────────────────────┤
 * │ Description text (no background card) │
 * └────────────────────────────┘
 * ```
 *
 * ## Data layer (User 2026-12-03 finalized "Darkness is also a skin")
 *
 * Dark color, like other skins, is a single-select list item; this page calls `NIMKit.switchSkin` uniformly.
 *
 * ## Two-color preview block
 *
 * The key design of the design draft: a 26dp circle on the right side of each line, **left half page background color, right half bubble color**,
 * Users can see the difference without having to click through.
 */
@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val colors = NIMTheme.colors

    val currentSkin by NIMKit.instance.skin.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface),
    ) {
        SecondaryNavBar(
            title = stringResource(R.string.setting_appearance),
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            // ==== Theme section ====
            AppearanceSection(title = stringResource(R.string.appearance_theme)) {
                // Dark colors are juxtaposed with other skins, uniformly using the skin single selection model.
                Skins.selectable.forEachIndexed { index, skin ->
                    ThemeRow(
                        skin = skin,
                        selected = skin.id == currentSkin.id,
                        onSelect = { NIMKit.instance.switchSkin(skin.id) },
                        isLast = index == Skins.selectable.lastIndex,
                    )
                }
            }

            // ==== Description text (no background, this is the design draft) ====
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.onSurfaceVariant)) {
                        append(stringResource(R.string.appearance_hint_prefix))
                    }
                    withStyle(
                        SpanStyle(
                            color = colors.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    ) {
                        append(stringResource(R.string.appearance_hint_emphasis))
                    }
                    withStyle(SpanStyle(color = colors.onSurfaceVariant)) {
                        append(stringResource(R.string.appearance_hint_suffix))
                    }
                },
                style = NIMTheme.typography.settingSubtitle,
                modifier = Modifier.padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 14.dp,
                    bottom = 14.dp,
                ),
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * Grouping: subtitle + rounded card container.
 *
 * Specifications (design draft `.ap-sec` / `.ap-sec-t` / `.ap-grp`):
 * -Group spacing 22
 * - title 13sp / 600 / `onSurfaceVariant`
 * - Card: `surfaceVariant` bottom + 14 rounded corners
 */
@Composable
private fun AppearanceSection(
    title: String,
    content: @Composable () -> Unit,
) {
    val colors = NIMTheme.colors

    Column(modifier = Modifier.padding(top = 22.dp)) {
        Text(
            text = title,
            style = NIMTheme.typography.sectionHeader,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceVariant),
        ) {
            content()
        }
    }
}

/**
 * Theme single selection row.
 *
 * Specifications (design draft `.ap-row`): row height 56 ​​/ padding 14 / radio circle 22 / name 16sp / preview block 26dp.
 */
@Composable
private fun ThemeRow(
    skin: Skin,
    selected: Boolean,
    onSelect: () -> Unit,
    isLast: Boolean,
) {
    val colors = NIMTheme.colors

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .selectable(selected = selected, onClick = onSelect)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RadioDot(selected = selected)

            Text(
                text = skinLabel(skin),
                style = NIMTheme.typography.body,
                color = colors.onSurface,
                modifier = Modifier.weight(1f),
            )

            // Two-color preview: left half page background color, right half page bubble color
            SkinSwatch(
                background = skin.colors.surface,
                bubble = skin.colors.bubbleSelf,
            )
        }

        if (!isLast) {
            // Dividing line within the group: starting from the text (skipping the radio circle width)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 48.dp, end = 14.dp)
                    .height(1.dp)
                    .background(colors.divider),
            )
        }
    }
}

/**
 * Custom radio circle (22dp).
 *
 * RadioButton without Material3 - the design draft is 22dp, border 1.5px, selected 2px + green,
 * M3 default size and style are not consistent.
 */
@Composable
private fun RadioDot(selected: Boolean) {
    val colors = NIMTheme.colors
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .border(
                width = if (selected) 2.dp else 1.5.dp,
                color = if (selected) colors.success else colors.inputHint,
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(colors.success),
            )
        }
    }
}

/**
 * Two-color preview block (26dp circle).
 *
 * Design draft `linear-gradient(90deg, bg 0 50%, bubble 50% 100%)`——hard cut in the middle.
 * Compose uses two identical stops of `Brush.horizontalGradient` to achieve the same effect.
 */
@Composable
private fun SkinSwatch(background: Color, bubble: Color) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(
                Brush.horizontalGradient(
                    0.0f to background,
                    0.5f to background,
                    0.5f to bubble,
                    1.0f to bubble,
                ),
            )
            // Design draft: inset 1dp stroke rgba (0,0,0,.10) to prevent light-colored skin from blending with the card base
            .border(1.dp, Color.Black.copy(alpha = 0.10f), CircleShape),
    )
}
