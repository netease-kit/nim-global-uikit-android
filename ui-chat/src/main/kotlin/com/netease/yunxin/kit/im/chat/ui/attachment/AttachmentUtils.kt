/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.attachment

import com.netease.yunxin.kit.chatcore.log.NIMLog
import android.content.Context
import android.content.ActivityNotFoundException
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.core.content.FileProvider
import com.netease.yunxin.kit.im.chat.R
import java.io.File

/**
 * MIME accepted by the file selector.
 *
 * `* / *`: File types cannot be exhaustively enumerated. Adding filtering will make it easier to hide files that users want.
 * (For example, `.7z` may be filtered out if it is not in the standard MIME table), consistent with the old project, no restrictions are imposed.
 */
const val FILE_MIME_TYPES = "*/*"

/**
 * Video metadata.
 *
 * @param durationMs duration (milliseconds); read failure is 0
 * @param width width (pixels); read failure is 0
 * @param height height (pixels); read failure is 0
 */
data class VideoMeta(val durationMs: Long, val width: Int, val height: Int) {
    companion object {
        /** Default value when read fails. Bubbles occupy space according to 16:9*/
        val EMPTY = VideoMeta(durationMs = 0L, width = 0, height = 0)
    }
}

/**
 * Read video metadata (duration + width and height).
 *
 * ## Why should we read it separately instead of letting the SDK guess by itself?
 *
 * `createVideoMessage(path, name, sceneName, duration, width, height)`
 * These three values are required. The SDK **won't** parse the file by itself - pass 0 in and the other party will receive it.
 * Video bubbles have no duration and cannot occupy proportional space.
 *
 * ## Will always return 0 on failure.
 *
 * Unsupported encoding, corrupted files, and DRM protection will all fail here.
 * Return 0 to let the UI degrade to "16:9 occupancy + no duration", which is better than crashing or not being able to send the entire message.
 */
fun readVideoMeta(path: String): VideoMeta = runCatching {
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(path)
        val duration = retriever
            .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull() ?: 0L
        val width = retriever
            .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            ?.toIntOrNull() ?: 0
        val height = retriever
            .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            ?.toIntOrNull() ?: 0
        VideoMeta(durationMs = duration, width = width, height = height)
    } finally {
        // API 21 does not have close(), only release()
        retriever.release()
    }
}.getOrDefault(VideoMeta.EMPTY)

/**
 * Check the original file name of the SAF URI.
 *
 * ## Why can’t we get `uri.lastPathSegment` directly?
 *
 * The lastPathSegment of `content://media/external/video/media/1234` is `1234`,
 * is not a file name. The real name should be checked from `OpenableColumns.DISPLAY_NAME`.
 *
 * If null is not found, the caller returns to lastPathSegment.
 */
fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index < 0) null else cursor.getString(index)
        }
}.getOrNull()

/**
 * Copy the SAF URI to the application private cache and return the local absolute path.
 *
 * ## Why must we copy
 *
 * 1. SDK needs to read by **file path** (`createFileMessage(path, ...)`) and does not accept URI
 * 2. The temporary authorization given by the system to the URI becomes invalid after the page is destroyed.
 *    If you don’t copy, you may not be able to read the file during the upload.
 *
 * ## Why keep the original extension?
 *
 * The extension determines "what application to open it with". Previously, the image was written in `.jpg` format.
 * If you use the file/video set, you will get a pdf of `xxx.jpg`, and the system will open it as a picture and fail.
 *
 * @param subDir cache subdirectory, distinguish pictures/videos/files for easy cleaning
 * @return local path; returns null on failure
 */
fun copyUriToCache(
    context: Context,
    uri: Uri,
    subDir: String,
    fallbackName: String,
): String? = runCatching {
    val dir = File(context.cacheDir, subDir).apply { mkdirs() }
    val name = queryDisplayName(context, uri)?.takeIf { it.isNotBlank() } ?: fallbackName
    // Add timestamp prefix to prevent duplicate names: files with the same name will overwrite each other if selected twice in a row.
    val target = File(dir, "${System.currentTimeMillis()}_$name")
    context.contentResolver.openInputStream(uri)?.use { input ->
        target.outputStream().use { output -> input.copyTo(output) }
    } ?: return@runCatching null
    target.absolutePath
}.getOrNull()

/**
 * Open local files with system applications.
 *
 * ## Why use FileProvider
 *
 * Starting from Android 7.0 (API 24), it is forbidden to pass `file://` URI to other applications (FileUriExposedException).
 * Must use `content://` + FileProvider. Project minSdk 21, both paths need to be covered:
 * Use FileProvider for API 24+, and file:// for API 21~23. It is also safe.
 *
 * ## Silent on failure
 *
 * When there is no application of this type that can be opened, `startActivity` will throw ActivityNotFoundException.
 * Swallowed here - no application can be opened when the user clicks on a .xxx file, and the crash is meaningless.
 *
 * @return Whether initiated successfully
 */
fun openWithSystem(context: Context, path: String): Boolean {
    return try {
        val file = File(path)
        NIMLog.i("FileOpenDebug", "openWithSystem start path=$path exists=${file.exists()} size=${file.length()} ext=${file.extension}")
        if (!file.exists()) return false
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val mimeType = mimeOf(file.extension)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            // The old project ChatUtils.openFileWithApp also grants read and write URI permissions.
            // Some document viewers require write permission to open; you cannot grant read permission only.
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        NIMLog.i("FileOpenDebug", "openWithSystem launch uri=$uri mime=$mimeType")
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        NIMLog.e("FileOpenDebug", "openWithSystem activity not found path=$path error=${e.message}")
        Toast.makeText(context, R.string.chat_search_download_failed, Toast.LENGTH_SHORT).show()
        false
    } catch (e: Exception) {
        NIMLog.e("FileOpenDebug", "openWithSystem failed path=$path error=${e.message}")
        false
    }
}

/**
 * extension → MIME.
 *
 * Only covers common types; use `* / *` for unknown types to let the system choose its own application
 * (Better than hardcoding a wrong MIME: a wrong MIME will cause no app to open).
 */
private fun mimeOf(extension: String): String = when (extension.lowercase()) {
    "jpg", "jpeg" -> "image/jpeg"
    "png" -> "image/png"
    "gif" -> "image/gif"
    "webp" -> "image/webp"
    "mp4" -> "video/mp4"
    "3gp" -> "video/3gpp"
    "mp3" -> "audio/mpeg"
    "amr" -> "audio/amr"
    "aac" -> "audio/aac"
    "pdf" -> "application/pdf"
    "doc" -> "application/msword"
    "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    "xls" -> "application/vnd.ms-excel"
    "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    "ppt" -> "application/vnd.ms-powerpoint"
    "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    "txt" -> "text/plain"
    "csv" -> "text/csv"
    "zip" -> "application/zip"
    "rar" -> "application/x-rar-compressed"
    "7z" -> "application/x-7z-compressed"
    "apk" -> "application/vnd.android.package-archive"
    else -> "*/*"
}

/**
 * Prepare a writable `content://` output address for the camera to take pictures.
 *
 * ## Why build before `launch`
 *
 * The callback of `ActivityResultContracts.TakePicture` only tells you "whether the picture was taken successfully".
 * Not telling you where to save the photo - the camera writes it to the URI we passed in.
 * Therefore, you must first create an empty file in the cache, save the URI, and then read from this URI after shooting.
 *
 * @return Writable URI; returns null if creation fails
 */
fun createCameraOutputUri(context: Context): Uri? = runCatching {
    val dir = File(context.cacheDir, CAMERA_CACHE_DIR).apply { mkdirs() }
    val file = File(dir, "shot_${System.currentTimeMillis()}.jpg")
    // Create an empty file first: some camera applications require that the target already exists
    file.createNewFile()
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}.getOrNull()

/** Camera output directory, consistent with `nim_images` of `nim_file_paths.xml`*/
private const val CAMERA_CACHE_DIR = "chat_image"

/**
 * Prepare a writable `content://` output address for recording.
 *
 * ## The difference between taking pictures
 *
 * | | Take photos | Video |
 * | --- | --- | --- |
 * | Contract | `TakePicture` | `CaptureVideo` |
 * | Extension | `.jpg` | `.mp4` |
 * | Processing after taking photos/videos | Take pictures directly | **Reading time required**, if exceeded, rejection will be made |
 *
 * ## Why do we need reading time?
 *
 * The system recording interface ** does not support ** the upper limit of the incoming duration (`MediaStore.EXTRA_DURATION_LIMIT`
 * Ignored for some ROMs). So it can only be verified after the user takes the photo.
 * Prompt to re-record when timeout occurs, instead of sending a long video and being rejected by the server.
 *
 * @return Writable URI; returns null if creation fails
 */
fun createVideoOutputUri(context: Context): Uri? = runCatching {
    val dir = File(context.cacheDir, VIDEO_CAPTURE_CACHE_DIR).apply { mkdirs() }
    val file = File(dir, "record_${System.currentTimeMillis()}.mp4")
    file.createNewFile()
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}.getOrNull()

/**
 * Reading video duration (milliseconds).
 *
 * Use `MediaMetadataRetriever` to parse, and return 0 on failure.
 *
 * ## Why not use `MediaPlayer`
 *
 * `MediaMetadataRetriever` only reads metadata, does not decode, much faster;
 * `MediaPlayer` needs to go through the complete prepare process for a duration of reading.
 */
fun readVideoDurationMs(context: Context, uri: Uri): Long {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull() ?: 0L
    } catch (e: Exception) {
        NIMLog.e("AttachmentUtils", "readVideoDuration failed: ${e.message}")
        0L
    } finally {
        runCatching { retriever.release() }
    }
}

/** Video output directory, consistent with `nim_videos` of `nim_file_paths.xml`*/
private const val VIDEO_CAPTURE_CACHE_DIR = "chat_video"
