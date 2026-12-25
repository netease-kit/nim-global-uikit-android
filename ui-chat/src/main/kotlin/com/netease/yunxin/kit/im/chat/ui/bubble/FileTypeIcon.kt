/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.bubble

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.chatcore.util.NIMFileUtils

/**
 * Six types of file message icons.
 *
 * One-to-one correspondence with the 6 SVGs provided by user 2026-12-23;
 * [All] is a catch-all for other/unknown extensions, not a unified icon for all files.
 */
internal enum class FileIconType {
    Pdf,
    Xls,
    Ppt,
    Word,
    Text,
    All,
}

/** Select the type according to the last extension, which is not case-sensitive; no extension and unknown extension belong to [FileIconType.All].*/
internal fun fileIconTypeOf(fileName: String): FileIconType =
    when (NIMFileUtils.extensionOf(fileName).lowercase()) {
        "pdf" -> FileIconType.Pdf
        "xls", "xlsx" -> FileIconType.Xls
        "ppt", "pptx" -> FileIconType.Ppt
        "doc", "docx" -> FileIconType.Word
        "txt" -> FileIconType.Text
        else -> FileIconType.All
    }

/**
 * Type icon for file messages (color SVG provided by user 2026-12-23).
 *
 * These icons have their own colors and must be `tint = Color.Unspecified`, and cannot be combined with theme and background scenery.
 * The icon is a decoration: the specific file name is right next to it, and the screen reading will not be repeated.
 */
@Composable
fun FileTypeIcon(
    name: String,
    modifier: Modifier = Modifier,
) {
    val icon = when (fileIconTypeOf(name)) {
        FileIconType.Pdf -> NIMTheme.icons.filePdf.resolve()
        FileIconType.Xls -> NIMTheme.icons.fileXls.resolve()
        FileIconType.Ppt -> NIMTheme.icons.filePpt.resolve()
        FileIconType.Word -> NIMTheme.icons.fileWord.resolve()
        FileIconType.Text -> NIMTheme.icons.fileText.resolve()
        FileIconType.All -> NIMTheme.icons.fileAll.resolve()
    }
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = Color.Unspecified,
        modifier = modifier,
    )
}

/**
 * Compatible with old caller signatures.
 *
 * The old version is "background color block + extension abbreviation", these style parameters are no longer valid;
 * Please use `FileTypeIcon(name, modifier)` for new code. Overloading is reserved only so as not to break external access.
 */
@Deprecated("Use FileTypeIcon(name, modifier); legacy badge parameters no longer apply")
@Composable
@Suppress("UNUSED_PARAMETER")
fun FileTypeIcon(
    name: String,
    isSelf: Boolean,
    progress: Int,
    uploading: Boolean,
    textColor: Color,
    unknownBadge: String = "",
    modifier: Modifier = Modifier,
) {
    FileTypeIcon(name = name, modifier = modifier)
}
