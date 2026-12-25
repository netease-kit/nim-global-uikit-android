/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.download

import java.net.HttpURLConnection
import java.net.URL
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.netease.yunxin.kit.chatcore.log.NIMLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Save pictures/videos to system album.
 *
 * ## Why there are two paths according to version (minSdk 21)
 *
 * | Android version | Writing method | Permissions |
 * | --- | --- | --- |
 * | 29 (Q) and above | `MediaStore` + `IS_PENDING` | **Permission-free** |
 * | 21 ~ 28 | Directly write `Environment.DIRECTORY_DCIM` | Requires `WRITE_EXTERNAL_STORAGE` |
 *
 * Scoped Storage will be forced to take effect starting from 29. At this time, public directories cannot be written directly.
 * However, there are still a large number of models of 21~28 models, so we cannot just make new systems.
 *
 * ## Why `IS_PENDING`
 *
 * After the entry is created in `MediaStore` and before the bytes are written, a photo will appear in the album.
 * Cracked image (other media scanners may read the file in half). `IS_PENDING = 1` means
 * "Writing, do not display", set to 0 after writing.
 *
 * ## Why not use `MediaScannerConnection.scanFile`
 *
 * That is the final action of paths 21~28 (to allow the album to recognize new files), not the main writing method.
 * 29+ will be indexed by the system itself after going to MediaStore, no manual scanning is required.
 */
object MediaSaver {

    private const val TAG = "MediaSaver"

    /**
     * Save a picture.
     *
     * @param fileName Target file name (including extension). Duplicate names will automatically add suffixes
     * @param mimeType such as `image/jpeg`; pass wildcard when unknown (image plus slash plus asterisk)
     * @param bytes Image bytes. **The caller is responsible for preparing the IO thread**
     * @return the saved `content://` or `file://` address; return null on failure
     */
    suspend fun saveImage(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
    ): Uri? = save(context, fileName, mimeType, bytes, isVideo = false)

    /**
     * Save a video.
     *
     * Share the same set of version branch logic with pictures, the only difference is the target collection of `MediaStore`
     * (`Images` vs `Video`) and the default directory (`Pictures` vs `Movies`).
     */
    suspend fun saveVideo(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
    ): Uri? = save(context, fileName, mimeType, bytes, isVideo = true)

    private suspend fun save(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        isVideo: Boolean,
    ): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveViaMediaStore(context, fileName, mimeType, bytes, isVideo)
            } else {
                saveViaLegacyDir(context, fileName, bytes, isVideo)
            }
        }.onFailure {
            NIMLog.e(TAG, "save failed: ${it.message}")
        }.getOrNull()
    }

    /** 29+：MediaStore + IS_PENDING*/
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveViaMediaStore(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        isVideo: Boolean,
    ): Uri? {
        val resolver = context.contentResolver
        val collection = if (isVideo) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val relativePath = if (isVideo) {
            "${Environment.DIRECTORY_MOVIES}/NIM"
        } else {
            "${Environment.DIRECTORY_PICTURES}/NIM"
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            // Writing mark: The album will not be displayed first, and will be set to 0 after writing.
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val uri = resolver.insert(collection, values) ?: return null
        return try {
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: run {
                    resolver.delete(uri, null, null)
                    return null
                }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } catch (e: Exception) {
            // If writing fails, half of the entries must be deleted, otherwise a 0-byte file will be left in the album.
            NIMLog.e(TAG, "write bytes failed: ${e.message}")
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }

    /** 21~28: Directly write DCIM / Movies, and then notify the album to scan*/
    @Suppress("DEPRECATION") // WRITE_EXTERNAL_STORAGE is deprecated on new systems, but this path is only taken in 28 and below
    private fun saveViaLegacyDir(
        context: Context,
        fileName: String,
        bytes: ByteArray,
        isVideo: Boolean,
    ): Uri? {
        val baseDir = if (isVideo) {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        } else {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        }
        val dir = File(baseDir, "NIM").apply { mkdirs() }
        val target = uniqueFile(dir, fileName)

        FileOutputStream(target).use { it.write(bytes) }

        // Notify the album to index new files, otherwise you will have to wait until the next time you turn on the phone to see them in the album
        MediaScannerConnection.scanFile(
            context,
            arrayOf(target.absolutePath),
            null,
            null,
        )
        return Uri.fromFile(target)
    }

    /**
     * Generate files with non-duplicate names.
     *
     * When `photo.jpg` already exists, try `photo(1).jpg`, `photo(2).jpg`...
     * Directly overwriting a user's existing photo is not acceptable.
     */
    private fun uniqueFile(dir: File, fileName: String): File {
        val base = fileName.substringBeforeLast('.', fileName)
        val ext = fileName.substringAfterLast('.', "").let { if (it.isBlank()) "" else ".$it" }

        var candidate = File(dir, fileName)
        var index = 1
        // Upper limit 999: avoid infinite loops under abnormal circumstances
        while (candidate.exists() && index < MAX_DEDUP) {
            candidate = File(dir, "$base($index)$ext")
            index++
        }
        return candidate
    }

    /**
     * Read a local path or remote URL into bytes.
     *
     * ## Why read it yourself instead of giving it to Glide?
     *
     * The purpose of Glide is to "display after decoding" and cannot get the original byte stream.
     * What you need to save is the **original file**. After decoding and then encoding, the image quality will be lost.
     *
     * ## Risks of large files
     *
     * Read the entire file into memory, only suitable for pictures and short videos. If you want to download large files in the future,
     * Should be changed to streaming writing (not done here, because currently there are only two scenes of picture/video).
     *
     * @return byte array; returns null on failure
     */
    suspend fun readBytes(context: Context, source: String): ByteArray? = withContext(Dispatchers.IO) {
        if (source.isBlank()) return@withContext null
        runCatching {
            val local = File(source)
            if (local.exists() && local.isFile) {
                local.readBytes()
            } else {
                // Remote: read directly using URL. Do not reference OkHttp to avoid adding dependencies for a download
                // Use as? instead of as: the URL supports protocols such as ftp/file,
                // Forced conversion to HttpURLConnection will cause ClassCastException on non-http(s) addresses.
                // If it cannot be transferred, it will be treated as "cannot be read", and the failure branch will be taken instead of crashing.
                val connection = URL(source).openConnection() as? HttpURLConnection
                    ?: return@runCatching null
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                try {
                    connection.inputStream.use { it.readBytes() }
                } finally {
                    connection.disconnect()
                }
            }
        }.onFailure {
            NIMLog.e(TAG, "readBytes failed: ${it.message}")
        }.getOrNull()
    }

    /** Network connection timeout (milliseconds)*/
    private const val CONNECT_TIMEOUT_MS = 10_000

    /** Network read timeout (milliseconds)*/
    private const val READ_TIMEOUT_MS = 30_000

    /** Maximum number of attempts for duplicate name suffixes*/
    private const val MAX_DEDUP = 1000
}
