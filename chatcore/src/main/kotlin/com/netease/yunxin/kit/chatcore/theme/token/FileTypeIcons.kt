/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme.token

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Six file message types icons.
 *
 * Source: `Property 1=PDF/XLS/ppt/WORD/Text/all.svg` provided by user 2026-12-23
 * (Both are 46×42 viewBox).Four colored strips, mask page outline, white text and XLS thin gradient line
 * All are converted according to the original SVG: the mask is equivalently implemented using `clipPathData`, and no manual changes are made.
 *
 * These icons have their own colors, and the caller must be `tint = Color.Unspecified`, and the theme color cannot be applied.
 * The backdrop blur / filter projection included with Figma export does not convert to vector geometry.
 */
internal object FileTypeIcons {

    private const val PAGE_PATH =
        "M15.2002 5.15329C15.2002 3.41178 16.612 2 18.3535 2H35.5914C40.2355 2 44.0002 5.76473 44.0002 10.4088V34.8467C44.0002 36.5882 42.5884 38 40.8469 38H23.609C18.9649 38 15.2002 34.2353 15.2002 29.5912V5.15329Z"

    private val pagePath: List<PathNode> = nodes(PAGE_PATH)

    /** Original SVG of `<rect x="8" y="12" width="20" height="20" rx="6">`. */
    private val badgePath: List<PathNode> = nodes(
        "M14 12H22a6 6 0 0 1 6 6V26a6 6 0 0 1 -6 6H14a6 6 0 0 1 -6 -6V18a6 6 0 0 1 6 -6Z",
    )

    private val bandPaths: List<List<PathNode>> = listOf(
        nodes("M7 -3H51V10H7Z"),
        nodes("M7 10H51V20H7Z"),
        nodes("M7 20H51V30H7Z"),
        nodes("M7 30H51V39H7Z"),
    )

    private fun nodes(d: String): List<PathNode> = PathParser().parsePathString(d).toNodes()

    /** `Property 1=PDF.svg`。 */
    val pdf: ImageVector = fileIcon(
        name = "file_pdf",
        bandColors = listOf(0xFFFD7D60, 0xFFF07053, 0xFFE76445, 0xFFDF583A),
        badgeColor = 0xFFDF583A,
        fillGlyphs = listOf(
            "M21.9193 22.3363C21.3846 22.3186 20.8158 22.3607 20.1696 22.4441C19.3134 21.8994 18.737 21.1509 18.3275 20.0518C18.3373 20.0099 18.3578 19.9232 18.3649 19.8926C18.3816 19.8215 18.3955 19.762 18.4087 19.7042C18.56 19.0453 18.6418 18.5646 18.666 18.0799C18.6842 17.7138 18.6646 17.376 18.6016 17.0632C18.4854 16.3878 18.0217 15.9928 17.4379 15.9684C16.8936 15.9456 16.3931 16.2588 16.2651 16.7451C16.0567 17.5305 16.1787 18.5647 16.6203 20.3277C16.0577 21.7108 15.3146 23.3318 14.8159 24.2359C14.1503 24.5899 13.6316 24.912 13.1965 25.269C12.6219 25.7402 12.2633 26.2244 12.1644 26.7338C12.1166 26.9693 12.1888 27.2777 12.3533 27.5301C12.5399 27.8164 12.8213 28.0022 13.1587 28.0292C14.0098 28.0975 15.0557 27.1925 16.2102 25.1489C16.3263 25.1093 16.4491 25.0668 16.5988 25.0148C16.6806 24.9863 16.9675 24.8862 17.0185 24.8685C17.2835 24.7761 17.4759 24.71 17.6661 24.6462C18.4906 24.3696 19.1143 24.1945 19.6822 24.0951C20.668 24.6393 21.8078 24.9963 22.5754 24.9963C23.209 24.9963 23.637 24.6576 23.7917 24.1246C23.9276 23.6563 23.8197 23.1134 23.5283 22.8133C23.2267 22.5076 22.672 22.3614 21.9193 22.3363ZM13.1802 27.0033V26.9903L13.1846 26.978C13.2295 26.8537 13.2959 26.7233 13.382 26.587C13.5329 26.348 13.7405 26.0964 13.9977 25.8287C14.1358 25.685 14.2797 25.5453 14.4484 25.3883C14.4862 25.3531 14.7272 25.1317 14.7722 25.0885L15.1661 24.7103L14.8799 25.1803C14.4456 25.894 14.0532 26.4079 13.7165 26.7431C13.5929 26.8662 13.4839 26.9576 13.3962 27.0159C13.36 27.0399 13.3286 27.0575 13.3041 27.0676C13.2897 27.0736 13.2769 27.0774 13.2643 27.0786C13.2509 27.0802 13.2373 27.0782 13.2249 27.0728C13.2116 27.0671 13.2003 27.0574 13.1923 27.0451C13.1844 27.0327 13.1801 27.0182 13.1802 27.0033ZM17.6182 19.0711L17.5385 19.2167L17.4895 19.0573C17.3798 18.7001 17.2997 18.1618 17.2775 17.6765C17.2523 17.1242 17.2948 16.7925 17.4638 16.7925C17.7013 16.7925 17.8103 17.1853 17.8189 17.7757C17.8265 18.2946 17.7474 18.8347 17.6182 19.0711ZM17.4134 21.1958L17.4675 21.0486L17.5411 21.1865C17.953 21.9586 18.4876 22.6026 19.0754 23.0514L19.2021 23.1481L19.0477 23.181C18.4723 23.3035 17.9361 23.4883 17.2032 23.793C17.2798 23.7612 16.4412 24.1151 16.2292 24.1989L16.0441 24.2721L16.1429 24.0948C16.5781 23.3136 16.9802 22.3749 17.4134 21.1958ZM22.9683 23.9672C22.6911 24.08 22.0951 23.9792 21.0452 23.517L20.7788 23.3998L21.0677 23.3777C21.8886 23.3151 22.4705 23.3617 22.8094 23.4896C22.9535 23.5441 23.0498 23.6128 23.0926 23.6915C23.1388 23.7763 23.1176 23.8663 23.0446 23.9208C23.0288 23.9363 23.0039 23.9527 22.9683 23.9672Z",
        ),
    )

    /** `Property 1=XLS.svg`。 */
    val xls: ImageVector = fileIcon(
        name = "file_xls",
        bandColors = listOf(0xFF0EBC00, 0xFF0CB000, 0xFF0CA101, 0xFF0A8F00),
        badgeColor = 0xFF0A8F00,
        hasSpreadsheetGrid = true,
        fillGlyphs = listOf(
            "M13.752 26.8834L16.461 22.4482L13.941 18.2398H15.9318L17.721 21.289H17.7588L19.4724 18.2398H21.249L18.792 22.423L21.4254 26.8834H19.4346L17.5194 23.6326H17.469L15.5664 26.8834H13.752Z",
        ),
    )

    /** `Property 1=ppt.svg`。 */
    val ppt: ImageVector = fileIcon(
        name = "file_ppt",
        bandColors = listOf(0xFFFFC26B, 0xFFFFAF3E, 0xFFFF9F18, 0xFFFF9500),
        badgeColor = 0xFFFF9500,
        fillGlyphs = listOf(
            "M14.882 26.8834V18.2398H18.0824C20.1866 18.2398 21.2198 19.1344 21.2198 20.8732C21.2198 22.7128 20.0606 23.746 18.158 23.746H16.6712V26.8834H14.882ZM16.6712 22.4356H17.843C18.9392 22.4356 19.355 21.9442 19.355 20.9488C19.355 19.8652 18.914 19.588 17.8682 19.588H16.6712V22.4356Z",
        ),
    )

    /** `Property 1=WORD.svg`。 */
    val word: ImageVector = fileIcon(
        name = "file_word",
        bandColors = listOf(0xFF3F9AFF, 0xFF218AFF, 0xFF0078FF, 0xFF1861DF),
        badgeColor = 0xFF1861DF,
        fillGlyphs = listOf(
            "M14.3184 26.8834L12.2268 18.2398H14.0286L15.402 24.3634H15.4524L17.0904 18.2398H18.5646L20.1774 24.3634H20.2278L21.6264 18.2398H23.214L21.135 26.8834H19.3206L17.7834 20.8606H17.7456L16.1202 26.8834H14.3184Z",
        ),
    )

    /** `Property 1=Text.svg`。 */
    val text: ImageVector = fileIcon(
        name = "file_text",
        bandColors = listOf(0xFF8483E3, 0xFF5C5AD0, 0xFF3D3AD0, 0xFF211ED8),
        badgeColor = 0xFF221FD8,
        fillGlyphs = listOf(
            "M16.6712 26.8834V19.588H14.2646V18.2398H20.8796V19.588H18.4478V26.8834H16.6712Z",
        ),
    )

    /** `Property 1=all.svg`。 */
    val all: ImageVector = fileIcon(
        name = "file_all",
        bandColors = listOf(0xFFBBBBBB, 0xFF999999, 0xFF777777, 0xFF555555),
        badgeColor = 0xFF333333,
        strokeGlyphs = listOf(
            "M15 19.5L13 22L15 24.5",
            "M21 24.5L23 22L21 19.5",
            "M19 18L17 26",
        ),
    )

    private fun fileIcon(
        name: String,
        bandColors: List<Long>,
        badgeColor: Long,
        hasSpreadsheetGrid: Boolean = false,
        fillGlyphs: List<String> = emptyList(),
        strokeGlyphs: List<String> = emptyList(),
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 46.dp,
        defaultHeight = 42.dp,
        viewportWidth = 46f,
        viewportHeight = 42f,
    ).apply {
        // The mask of SVG is a four-segment color band that only retains the part within the outline of the page; it is equivalent to using group clip.
        addGroup(name = "pageClip", clipPathData = pagePath)
        bandColors.forEachIndexed { index, color ->
            addPath(pathData = bandPaths[index], fill = SolidColor(Color(color)))
        }
        if (hasSpreadsheetGrid) {
            val gridBrush = Brush.linearGradient(
                colors = listOf(Color(0xFF0FB602), Color(0xFF087700)),
                start = Offset(34.6001f, 2f),
                end = Offset(34.6001f, 38.9f),
            )
            addPath(
                pathData = nodes("M34.1001 2V38.9"),
                fill = null,
                stroke = gridBrush,
                strokeAlpha = 0.6f,
                strokeLineWidth = 0.6f,
            )
            addPath(
                pathData = nodes("M24.2002 2V38.9"),
                fill = null,
                stroke = gridBrush,
                strokeAlpha = 0.6f,
                strokeLineWidth = 0.6f,
            )
        }
        clearGroup()

        // Rounded corners for `<rect rx=6 fill=... fill-opacity=0.7>`.
        addPath(
            pathData = badgePath,
            fill = SolidColor(Color(badgeColor).copy(alpha = 0.7f)),
        )
        fillGlyphs.forEach { glyph ->
            addPath(pathData = nodes(glyph), fill = SolidColor(Color.White))
        }
        strokeGlyphs.forEach { glyph ->
            addPath(
                pathData = nodes(glyph),
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.5f,
            )
        }
    }.build()
}
