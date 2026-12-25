/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme.token

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * Rounded Token.**Does not change with skin and darkness**——This project only changes the color of multiple skins.
 * Rounded corners are shared by all skins using the same instance (see [CommonTokens]).
 *
 * **Value source**: `im-design/v2/stage.py` actual measurement, checked and confirmed with the designer on 2026-12-03.
 *
 * ⚠️ **The bubbles are not "sharp corners" but "rounded corners"** (clarified by the designer on 2026-12-02, verified):
 * The bubble has 18px rounded corners overall, with only one corner narrowed to 6px.So there is no need to draw a self-drawn Path to draw sharp corners.
 * Just use [RoundedCornerShape] to give different values to the four corners.start/end of Compose under RTL
 * It will be automatically mirrored, no additional code is required.
 */
data class SkinShapes(
    /** Universal rounded step ladder */
    val xs: RoundedCornerShape = RoundedCornerShape(4.dp),
    val sm: RoundedCornerShape = RoundedCornerShape(8.dp),
    val md: RoundedCornerShape = RoundedCornerShape(12.dp),
    val lg: RoundedCornerShape = RoundedCornerShape(16.dp),
    val xl: RoundedCornerShape = RoundedCornerShape(24.dp),

    /** Capsule shape (search box, avatar, label, Tab selection block, design draft `--r-full`) */
    val pill: RoundedCornerShape = RoundedCornerShape(999.dp),

    /** Dialog box (design draft `.dialog` 14px) */
    val dialog: RoundedCornerShape = RoundedCornerShape(14.dp),

    /**
     * Own message bubble: 18px rounded corners, **narrow the corners at the "bottom outside"**.
     *
     * Under LTR, own messages are displayed to the right, so the lower right is narrowed (`bottomEnd`).
     * Under RTL, Compose automatically mirrors to narrow the lower left (still "outer and lower").
     */
    val bubbleSelf: CornerBasedShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomEnd = 6.dp,
        bottomStart = 18.dp,
    ),

    /**
     * The other party's message bubble: 18px rounded corners, narrowing the corners at the "outer bottom".
     *
     * Under LTR, the other party's message is displayed to the left, so the lower left is narrowed (`bottomStart`).RTL automatic mirroring.
     */
    val bubbleOther: CornerBasedShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomEnd = 18.dp,
        bottomStart = 6.dp,
    ),

    /**
     * The "upper corner" of the self-bubble for continuous messages in the group - the side where the avatar is posted is also narrowed by 6px.
     * Make the whole group look connected (design draft `.msg.group-mid`).
     */
    val bubbleSelfGrouped: CornerBasedShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 6.dp,
        bottomEnd = 6.dp,
        bottomStart = 18.dp,
    ),

    /** Opponent bubble for continuous messages in the group */
    val bubbleOtherGrouped: CornerBasedShape = RoundedCornerShape(
        topStart = 6.dp,
        topEnd = 18.dp,
        bottomEnd = 18.dp,
        bottomStart = 6.dp,
    ),
)
