/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme.token

import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import com.netease.yunxin.kit.chatcore.theme.NIMTheme

/**
 * Semantic Swatches → Material3 ColorScheme.
 *
 * Purpose: Let third-party Material3 components (Switch/Dialog/TextField, etc.) also follow skin and darkness,
 * Instead of showing the M3's default purple color.
 *
 * Note: This is only "base mapping", business components should still read the semantic token of `NIMTheme.colors` first.
 */
internal fun SkinColors.toMaterialColorScheme(isDark: Boolean) = if (isDark) {
    darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryVariant,
        onPrimaryContainer = onPrimary,
        secondary = secondary,
        onSecondary = onSecondary,
        background = background,
        onBackground = onSurface,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        outline = divider,
        error = error,
        onError = onError,
        scrim = NIMTheme.DialogScrim,
    )
} else {
    lightColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryVariant,
        onPrimaryContainer = onPrimary,
        secondary = secondary,
        onSecondary = onSecondary,
        background = background,
        onBackground = onSurface,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        outline = divider,
        error = error,
        onError = onError,
        scrim = NIMTheme.DialogScrim,
    )
}

/**
 * Semantic font → Material3 Typography.
 *
 * The font name of the M3 component does not have a one-to-one correspondence with our semantic name. Minimum mapping is done here.
 * Ensure that the default font size of basic components such as Text/Button follows the skin.
 *
 * Note that [titleLarge] maps to our `titleLarge` (32sp root page large title),
 * Instead of `title` (18sp secondary page title) - the two have different purposes and cannot be mixed.
 */
internal fun SkinTypography.toMaterialTypography() = Typography(
    headlineLarge = titleLarge,
    headlineSmall = title,
    titleLarge = titleLarge,
    titleMedium = title,
    bodyLarge = body,
    bodyMedium = body,
    bodySmall = caption,
    labelLarge = label,
    labelMedium = label,
    labelSmall = caption,
)

/**
 * Semantic Rounded → Material3 Shapes.
 */
internal fun SkinShapes.toMaterialShapes() = Shapes(
    extraSmall = xs,
    small = sm,
    medium = md,
    large = lg,
    extraLarge = xl,
)
