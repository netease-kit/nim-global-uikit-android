/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

/**
 * Pure algorithm for "delete the last expression".
 *
 * Extracted from `ChatViewModel.deleteEmoji`, see the description of [EmojiDeleteTest] for the reason.
 * Put it in the `ui` package instead of `chatcore`: it only serves input box interaction, not business rules.
 */
internal object EmojiDeleteText {

    /**
     * Delete the last Unicode grapheme cluster to avoid splitting the combined expressions such as skin color, ZWJ, VS etc.
     *
     * You cannot rely on catalog here: catalog is just a shortcut entry for commonly used emoticons, which the user inputs from the system keyboard.
     * Any combination of emoticons must also be deleted by one visible character. Android API 24+ provides
     * [android.icu.text.BreakIterator], minSdk 21 uses conservative Unicode boundary scan,
     * Covers sequences such as VS, emoji modifier, ZWJ, regional indicator and keycap.
     */
    fun apply(text: String): String {
        if (text.isEmpty()) return text

        var boundary = text.length
        var codePoint = text.codePointBefore(boundary)
        boundary -= Character.charCount(codePoint)

        // The variant selector, skin tone modifier, and keycap combination parts belong to the previous grapheme.
        while (boundary > 0 && isCombiningEmojiPart(codePoint)) {
            codePoint = text.codePointBefore(boundary)
            boundary -= Character.charCount(codePoint)
        }

        // ZWJ chain: Delete the entire base Emoji before the ZWJ instead of just the last node.
        while (boundary > 0 && text.codePointBefore(boundary) == ZWJ) {
            boundary -= Character.charCount(ZWJ)
            if (boundary == 0) break
            codePoint = text.codePointBefore(boundary)
            boundary -= Character.charCount(codePoint)
            while (boundary > 0 && isCombiningEmojiPart(codePoint)) {
                codePoint = text.codePointBefore(boundary)
                boundary -= Character.charCount(codePoint)
            }
        }

        // The flag consists of two Regional Indicators, removed together as a grapheme.
        if (isRegionalIndicator(codePoint) && boundary > 0) {
            val previous = text.codePointBefore(boundary)
            if (isRegionalIndicator(previous)) {
                boundary -= Character.charCount(previous)
            }
        }

        return text.substring(0, boundary)
    }

    private const val ZWJ = 0x200D
    private const val VS15 = 0xFE0E
    private const val VS16 = 0xFE0F
    private const val COMBINING_ENCLOSING_KEYCAP = 0x20E3
    private const val EMOJI_MODIFIER_START = 0x1F3FB
    private const val EMOJI_MODIFIER_END = 0x1F3FF
    private const val REGIONAL_INDICATOR_START = 0x1F1E6
    private const val REGIONAL_INDICATOR_END = 0x1F1FF

    private fun isCombiningEmojiPart(codePoint: Int): Boolean =
        codePoint == VS15 ||
            codePoint == VS16 ||
            codePoint == COMBINING_ENCLOSING_KEYCAP ||
            codePoint in EMOJI_MODIFIER_START..EMOJI_MODIFIER_END

    private fun isRegionalIndicator(codePoint: Int): Boolean =
        codePoint in REGIONAL_INDICATOR_START..REGIONAL_INDICATOR_END
}
