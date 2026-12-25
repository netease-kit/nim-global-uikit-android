/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.netease.yunxin.kit.chatcore.theme.Skin
import com.netease.yunxin.kit.chatcore.theme.Skins
import com.netease.yunxin.kit.im.os.demo.R

/**
 * skin id → localized display name.
 *
 * The display name is placed in **demo's resource** instead of `chatcore`'s `Skin`:
 * The skin identifier (id) is data, and the display name is a multilingual resource. The life cycles of the two are different——
 * The library should not rely on host resources for multi-language, and the host should not change the library just to change its name.
 *
 * When adding a new skin, just add a `when` branch here.
 */
@Composable
fun skinLabel(skin: Skin): String = when (skin.id) {
    Skins.ID_WARM_SAND -> stringResource(R.string.skin_warm_sand)
    Skins.ID_DARK -> stringResource(R.string.skin_dark)
    else -> stringResource(R.string.skin_default)
}

/**
 * The subtitle of the "Appearance" item on the settings page: `Default` / `Warm Sand` / `Dark`.
 *
 * The dark skin itself is an optional skin, and the skin name is directly displayed.
 */
@Composable
fun appearanceSummary(skin: Skin): String = skinLabel(skin)
