/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme.token

/**
 * Five sets of non-color tokens shared by all skins.
 *
 * **Why they are shared**: Product positioning "multi-skin only changes the color and background, the icon/font size/rounded corners/spacing/layout remain basically unchanged",
 * So these Tokens only need to be defined once, and all [com.netease.yunxin.kit.chatcore.theme.Skin] refer to the same instance.
 *
 * **Benefits**:
 * - Only one color table is written for new skins, so there is no risk of omissions such as "six sets of data need to be modified simultaneously";
 * - If there is indeed a difference in a certain set of skins, just overwrite the corresponding set and the structure will remain unchanged.
 *
 * Here is the `val` singleton. The default parameters of `Skin` directly refer to this object, which is guaranteed to be the same reference.
 */
object CommonTokens {
    val typography: SkinTypography = SkinTypography()
    val shapes: SkinShapes = SkinShapes()
    val spacing: SkinSpacing = SkinSpacing()
    val icons: SkinIcons = SkinIcons()
    val motion: SkinMotion = SkinMotion()
}
