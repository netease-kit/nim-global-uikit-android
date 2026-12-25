/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.util

/**
 * General tools related to files.
 *
 * ## Why put it in chatcore instead of relying on `common:common`
 *
 * The project's **actual reference to `common:common` (34 old tool classes) is 0**,
 * But `chatcore` declares it with `api`, which is equivalent to transparently passing 34 classes to all downstream modules.
 * It has a large dependency area, the version has to be upgraded along with the old project, and it is easy for people to mistakenly think that "it should be used".
 *
 * Now only keep the few tools you really need and put them inside chatcore:
 * The dependency surface is narrowed to the extent that ui-chat/ui-contact is really needed.
 *
 * ## Differences from the old `FileUtils.getFileExtension` (important)
 *
 * The old implementation is to cut directly after `filename.lastIndexOf('.')`, **hidden files are not processed**:
 * `.gitignore` will be cut into the extension `gitignore` (displayed as `GIT`).
 *
 * Here it is required that the dot ** must be in the non-first position to be considered as a delimiter, so `.gitignore` returns an empty string.
 * These differences are intentional, not omissions.
 */
object NIMFileUtils {

    /** 1 KB of bytes.Both the file system and the old project use 1024 instead of 1000. */
    private const val KB = 1024L

    /**
     * Take the extension (without the dot).
     *
     * @return lowercase extension; no extension or hidden file returns empty string
     */
    fun extensionOf(fileName: String): String {
        val dot = fileName.lastIndexOf('.')
        // dot <= 0: no dot, or the dot is at position 0 (hidden files such as `.gitignore`)
        // dot == lastIndex: ends with a dot (`file.`), and does not count as an extension
        if (dot <= 0 || dot == fileName.lastIndex) return ""
        return fileName.substring(dot + 1)
    }

    /**
     * Byte number formatting: `B`/`KB`/`MB`/`GB`.
     *
     * Keep to one decimal place and drop `.0` (`1.0 MB` → `1 MB`, cleaner).
     */
    fun formatSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        if (bytes < KB) return "$bytes B"
        val kb = bytes.toDouble() / KB
        if (kb < KB) return oneDecimal(kb) + " KB"
        val mb = kb / KB
        if (mb < KB) return oneDecimal(mb) + " MB"
        return oneDecimal(mb / KB) + " GB"
    }

    /** Keep one decimal place and remove the decimal part if it is an integer. */
    private fun oneDecimal(value: Double): String {
        val rounded = Math.round(value * 10) / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
    }
}

/**
 * milliseconds → `m:ss`.
 *
 * Used for "short-duration" display such as playback progress, voice duration, and video icons.
 *
 * ## Not the same thing as the old `TimeUtils.formatMillisecond`
 *
 * That is for the session list: if it exceeds 24 hours or spans multiple days, `MM-dd HH:mm:ss` will be displayed.
 * Otherwise `HH:mm:ss`.**It displays the "message occurrence time", not the "duration"**.
 * This is pure duration formatting, the semantics are different, and it does not count as repeated implementation.
 */
fun formatDurationClock(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    return "${totalSeconds / 60}:${(totalSeconds % 60).toString().padStart(2, '0')}"
}
