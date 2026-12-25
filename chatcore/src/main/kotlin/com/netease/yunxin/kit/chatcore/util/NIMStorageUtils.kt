/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.util

import android.os.Environment
import android.os.StatFs
import java.io.File

/**
 * Storage space check.
 *
 * ## Why is this needed (aligning old projects)
 *
 * The first sentence of the old project `ChatBaseFragment.startCaptureVideo()` is:
 *
 * ```java
 * if (!StorageUtil.hasEnoughSpaceForWrite(StorageType.TYPE_VIDEO)) {
 *     return; // Block directly if there is insufficient space.
 * }
 * ```
 *
 * The consequences of missing this step: **Recording/sending silently fails when there is insufficient space**.
 * `MediaRecorder.start()` may throw an exception, or may fail halfway through writing.
 * What users see is “No response after clicking” - this type of problem is the most difficult to troubleshoot because there is no feedback.
 *
 * ## The threshold is consistent with the old project
 *
 * | constant | value | purpose |
 * | --- | --- | --- |
 * | `THRESHOLD_MIN_SPACE` | 20 MB | Below this value, no file will be created |
 * | `THRESHOLD_WARNING_SPACE` | 100 MB | The remaining space must be greater than this to allow starting |
 *
 * Why not just judge "whether it's enough to write this time": the duration of recording/video recording is unpredictable.
 * We can only make a conservative judgment based on "how much is left."100MB is about enough to record 1 minute of 720p.
 */
object NIMStorageUtils {

    private const val K: Long = 1024
    private const val M: Long = K * 1024

    /** Minimum space for writing files.Give up directly if the value is lower than this */
    const val THRESHOLD_MIN_SPACE: Long = 20 * M

    /** Required space before starting recording/sending.Below this value, the user is prompted to clean up */
    private const val THRESHOLD_WARNING_SPACE: Long = 100 * M

    /**
     * Is there still enough space to write?
     *
     * @param requiredBytes The number of additional bytes required for this operation.Default 0 (judged by warning line)
     * @return false indicates that external storage is unavailable or there is insufficient space
     */
    fun hasEnoughSpaceForWrite(requiredBytes: Long = 0L): Boolean {
        val available = availableBytes() ?: return false
        if (available < THRESHOLD_MIN_SPACE) return false
        return available >= THRESHOLD_WARNING_SPACE + requiredBytes
    }

    /**
     * Number of bytes remaining in external storage.
     *
     * ## Why read `getExternalStorageDirectory` instead of `context.filesDir`
     *
     * Media files are written to external storage（gallery / DCIM），that is the storage area that should be checked。
     * `filesDir` is on internal storage，the capacities can differ greatly。
     *
     * @return remaining bytes; returns null
     */
    fun availableBytes(): Long? = runCatching {
        @Suppress("DEPRECATION") // API 21 does not have getAllocatableBytes，must use StatFs
        val path: File = Environment.getExternalStorageDirectory()
        if (!path.exists()) return null
        val stat = StatFs(path.absolutePath)
        // Use availableBlocks instead of freeBlocks:
        // freeBlocks includes system-reserved blocks and cannot all be written
        stat.availableBlocksLong * stat.blockSizeLong
    }.getOrNull()
}
