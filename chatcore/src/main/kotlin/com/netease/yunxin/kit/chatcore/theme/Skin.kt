/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme

import com.netease.yunxin.kit.chatcore.theme.token.CommonTokens
import com.netease.yunxin.kit.chatcore.theme.token.SkinColors
import com.netease.yunxin.kit.chatcore.theme.token.SkinIcons
import com.netease.yunxin.kit.chatcore.theme.token.SkinMotion
import com.netease.yunxin.kit.chatcore.theme.token.SkinShapes
import com.netease.yunxin.kit.chatcore.theme.token.SkinSpacing
import com.netease.yunxin.kit.chatcore.theme.token.SkinTypography

/**
 * One skin set = one swatch + five sets of shared tokens.
 *
 * **Skin difference positioning of this project**: For multiple skins, only the color and background are mainly changed, and the icon, font size, rounded corners, spacing, and layout remain basically unchanged.
 * Therefore, the new skin only needs to provide [colors], and the other five groups directly reference the same instance of [CommonTokens].
 *
 * The six groups of Token structures are retained - if there are indeed differences in a certain set of skins in the future (such as changing icons for holiday skins),
 * Just cover the corresponding group without changing the structure.
 *
 * @see CommonTokens
 * @see com.netease.yunxin.kit.chatcore.theme.Skins.Dark
 */
data class Skin(
    /** Skin unique identifier, used for persistence and [Skins.byId] lookup */
    val id: String,
    /** Swatches for this skin (the only one) */
    val colors: SkinColors,
    val typography: SkinTypography = CommonTokens.typography,
    val shapes: SkinShapes = CommonTokens.shapes,
    val spacing: SkinSpacing = CommonTokens.spacing,
    val icons: SkinIcons = CommonTokens.icons,
    val motion: SkinMotion = CommonTokens.motion,
)
