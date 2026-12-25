/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.avatar

/**
 * A secret color matching strategy when there is no avatar.
 *
 * ## Why is it exactly the same as the old project?
 *
 * An avatar is something that "should look the same to the same user everywhere."conversation list, address book,
 * If group members and personal information pages each use a set of color selection rules, the same person will have different colors on different pages.
 * Users will think "these two are not the same person."So here **Copy the old project** `AvatarColor`,
 * Ensure that the colors seen by old users remain unchanged after the upgrade.
 *
 * ## Algorithm (old project `AvatarColor.avatarColor(String)`)
 *
 * ```
 * seed = char value of the **last character** of targetId
 * index = abs(seed) % 7
 * ```
 *
 * Taking the last character instead of the entire hash is to allow "the same batch of consecutive accounts"
 * (such as user001 / user002) try to fall on different colors——
 * Under algorithms such as FNV, the low-order change of the entire string hash is not obvious when there is only one digit difference at the end.
 *
 * ## color palette
 *
 * The old project `default_avatar_bg_0..6` has seven color values, the order cannot be changed:
 * Changing this will cause the avatar colors of all historical users to be misaligned.
 */
object AvatarPalette {

    /**
     * The seven-color palette corresponds one-to-one with the old project `default_avatar_bg_0..6`.
     *
     * All are colors with high saturation and medium lightness, ensuring that white text is readable.
     */
    private val COLORS = longArrayOf(
        0xFF60CFA7, // bg_0 green
        0xFF53C3F3, // bg_1 sky blue
        0xFF537FF4, // bg_2 blue
        0xFF854FE2, // bg_3 purple
        0xFFBE65D9, // bg_4 magenta
        0xFFE9749D, // bg_5 powder
        0xFFF9B751, // bg_6 orange
    )

    /** Color wheel size.Consistent with the old project `ContactAvatarView.SIZE` */
    val size: Int get() = COLORS.size

    /**
     * Choose the base color according to the logo.
     *
     * @param key A stable identifier for picking colors.The session passes targetId, and the user passes accountId.
     *   Group transmission teamId - are all fields of "the same object always has the same value".
     * @return ARGB color value (`Long`, used with `Color(...)`)
     */
    fun colorFor(key: String?): Long {
        if (key.isNullOrEmpty()) return COLORS[0]
        // Old project: content.charAt(content.length() - 1)
        val seed = key[key.length - 1].code
        val index = (seed and 0x7FFFFFFF) % COLORS.size
        return COLORS[index]
    }
}
