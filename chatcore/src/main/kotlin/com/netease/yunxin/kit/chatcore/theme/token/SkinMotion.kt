/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme.token

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing

/**
 * Animation Token.It does not change with skin and darkness, all skins share the same instance.
 *
 * [enableMotion] is used for accessibility (reduced animations) and degradation on low-performance devices.
 */
data class SkinMotion(
    /** Instantaneous (0ms), no animation */
    val durationInstant: Int = 0,
    /** Short (150ms), button feedback, icon switching */
    val durationShort: Int = 150,
    /** Medium (250ms), page switching, expansion and collapse */
    val durationMedium: Int = 250,
    /** Long (350ms), complex transition */
    val durationLong: Int = 350,

    /** Standard easing */
    val easingStandard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f),
    /** Slow down (entry) */
    val easingDecelerate: Easing = LinearOutSlowInEasing,
    /** Accelerate (appear) */
    val easingAccelerate: Easing = FastOutLinearInEasing,

    /** Master switch: false when all animation effects are reduced to instantaneous */
    val enableMotion: Boolean = true,
)
