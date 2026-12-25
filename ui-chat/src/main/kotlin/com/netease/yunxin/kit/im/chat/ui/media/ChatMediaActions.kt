/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.media

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.netease.yunxin.kit.im.chat.ui.ChatViewModel
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.attachment.copyUriToCache
import com.netease.yunxin.kit.im.chat.ui.attachment.queryDisplayName
import com.netease.yunxin.kit.im.chat.ui.download.MediaSaver
import com.netease.yunxin.kit.im.chat.ui.picker.NIMImagePicker
import com.netease.yunxin.kit.im.chat.ui.picker.PickedMedia
import com.netease.yunxin.kit.im.chat.ui.picker.NIMImagePickerConfig
import com.netease.yunxin.kit.im.chat.ui.picker.rememberDefaultImagePicker
import com.netease.yunxin.kit.chatcore.util.NIMStorageUtils
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope

/**
 * chat page「media action」collection：Select pictures / take pictures / Video / Send documents / Save to album。
 *
 * ## why from ChatScreen Take it out
 *
 * Before smoking `ChatScreen` Yes 786 OK、single function 546 OK，Manage at the same time：
 *
 * | should have been UI | Actual business that sneaks in |
 * | --- | --- |
 * | header、list、Input field layout | Permission application |
 * | Show or hide the pop-up window | Selector calling and result verification |
 * | Click forward to callback | Storage space check |
 * | — | File copy、Album writing |
 * | — | Recording duration verification |
 *
 * Judgment criteria（`CODE_DESIGN.md` 1.1）：
 * **「Replace with non UI host（Such as test），Do you still need this code?？」** —— need，It should be moved out。
 *
 * ## Why not ordinary class，Rather @Composable factory
 *
 * Must be used here `rememberLauncherForActivityResult`，it**can only be Composable call in**。
 * So the form is「`@Composable fun rememberChatMediaActions(...)` Return a
 * Object that holds all dependencies」。Business logic is in object methods，Not scattered Composable Scope。
 *
 * ## Why not make it ViewModel
 *
 * ViewModel life cycle ratio Composition long，and**Should not hold Activity Context**——
 * It will pop up the permission box、Launch system camera，all depend on Activity。
 * put ViewModel will leak，also violate `NIMViewModel` Only install data positioning。
 *
 * @param onHint Prompt resources。It is up to the caller to decide how to display（Toast / Snackbar），
 *     Only responsible here「Tell the outside world what happened」，How to show irresponsibility。
 */
class ChatMediaActions internal constructor(
    private val context: Context,
    private val vm: ChatViewModel,
    private val picker: NIMImagePicker,
    private val onHint: (Int) -> Unit,
    private val scope: CoroutineScope,
    private val launchCamera: () -> Unit,
    private val launchVideo: () -> Unit,
    private val launchFile: () -> Unit,
    private val ensureMicPermission: () -> Unit,
    /**
     * Open photo album（Including permission application）。
     *
     * by `rememberAlbumPicker` structure——It first pops up the system permissions box internally，
     * Rejected Toast Do not jump to the settings page（See the description of this function）。
     */
    private val launchAlbum: () -> Unit,
) {

    /** Select a picture to send to the conversation（Multiple selections possible）*/
    fun pickImages() {
        picker.pick(NIMImagePickerConfig.CHAT_IMAGES) { picked ->
            if (picked.isEmpty()) return@pick

            val images = picked.filterNot { it.isVideo }
            // Align old projects sendImageMessage：If you select an unsupported type, you must be prompted.，
            // Silent discarding will make users think「Selected but not sent out」Yes bug
            if (images.size < picked.size) {
                onHint(R.string.chat_message_type_not_support)
            }
            if (images.isEmpty()) return@pick

            if (!NIMStorageUtils.hasEnoughSpaceForWrite()) {
                onHint(R.string.chat_storage_not_enough)
                return@pick
            }
            // The selector returns an available path（sandbox/Compressed）
            vm.sendImages(images.map { it.path })
        }
    }

    /** Open the selector to post a video（Pick from photo album）*/
    fun pickVideoFromGallery() {
        picker.pick(NIMImagePickerConfig.CHAT_VIDEO) { picked ->
            if (picked.isEmpty()) return@pick
            val video = picked.firstOrNull { it.isVideo } ?: return@pick
            if (!NIMStorageUtils.hasEnoughSpaceForWrite()) {
                onHint(R.string.chat_storage_not_enough)
                return@pick
            }
            vm.sendVideo(
                path = video.path,
                durationMs = video.durationMs,
                width = video.width,
                height = video.height,
            )
        }
    }

    /** Video（Walk system camera，`onRecordResult` verification time）*/
    fun recordVideo() = launchVideo()

    /** take pictures（Walk system camera）*/
    fun takePhoto() = launchCamera()

    /** Select file（Go to system file selector）*/
    fun pickFile() = launchFile()

    /**
     * Select picture/video（photo album）。
     *
     * realized now [rememberAlbumPicker]：Apply for permission first（System native pop-up window），
     * Open again PictureSelector。Stop letting its default policy throw us into the settings page。
     */
    fun pickAlbum() = launchAlbum()

    /** Voice：Confirm microphone permission first，Start recording again*/
    fun startVoice() = ensureMicPermission()

    /**
     * save image/Video to album。
     *
     * @param source local path or remote URL
     * @param isVideo true = video，Affects the target album directory and MIME
     */
    fun saveMedia(source: String, isVideo: Boolean) {
        if (source.isBlank()) return
        scope.launch {
            val bytes = MediaSaver.readBytes(context, source) ?: run {
                onHint(R.string.chat_save_failed)
                return@launch
            }
            val stamp = System.currentTimeMillis()
            val fileName = source.substringAfterLast('/').ifBlank {
                if (isVideo) "video_$stamp.mp4" else "image_$stamp.jpg"
            }
            val mime = if (isVideo) "video/mp4" else "image/jpeg"
            val saved = if (isVideo) {
                MediaSaver.saveVideo(context, fileName, mime, bytes)
            } else {
                MediaSaver.saveImage(context, fileName, mime, bytes)
            }
            onHint(if (saved != null) R.string.chat_save_success else R.string.chat_save_failed)
        }
    }
}

/**
 * Create [ChatMediaActions]，and register all required ActivityResult launcher。
 *
 * ## launcher Reasons why you must register here
 *
 * `rememberLauncherForActivityResult` can only be Composable call in，
 * and**Must be called unconditionally**（cannot be placed if inside），Otherwise, the registration order will be messed up during reorganization.。
 * Concentrate registration in this function，Fixed order，less likely to cause problems。
 *
 * ## each launcher Boundaries of responsibility
 *
 * | launcher | Trigger time | What to do in callback |
 * | --- | --- | --- |
 * | camera | Click to take a photo | copy to cache → Post pictures |
 * | file | click file | copy to cache → Send documents |
 * | videoCapture | Click video | Reading time → Verify 60 seconds → Copy → Send video |
 * | videoPermission | First time recording | Start recording after authorization |
 * | micPermission | Press and hold voice | Recording will not be automatically opened after authorization（see KDoc） |
 *
 * @param onHint Prompt callback，see [ChatMediaActions]
 */
@Composable
fun rememberChatMediaActions(
    vm: ChatViewModel,
    onHint: (Int) -> Unit,
): ChatMediaActions {
    val context = LocalContext.current
    val picker = rememberDefaultImagePicker()
    val scope = rememberCoroutineScope()

    // take pictures + Video（launcher、Permissions、Duration verification）All are there `CameraCapture.kt` inside。
    // The reason for taking it out：The total of these two actions 100+ OK，Leaving it in this function will make
    // `rememberChatMediaActions` exceed 150 OK（codeGuard access control）。
    val camera = rememberCameraCapture(context = context, vm = vm, onHint = onHint)
    // ── File ─────────────────────────────────────────
    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val name = queryDisplayName(context, uri) ?: "file_${System.currentTimeMillis()}"
        val path = copyUriToCache(
            context = context,
            uri = uri,
            subDir = FILE_CACHE_DIR,
            fallbackName = name,
        ) ?: return@rememberLauncherForActivityResult
        vm.sendFile(path = path, fileName = name)
    }

    // ── Voice permissions ─────────────────────────────────────
    val ensureMicPermission = rememberMicPermissionRequester(context, vm, onHint)

    // ── photo album（Apply with permission）─────────────────────────────
    val launchAlbum = rememberAlbumPicker(
        context = context,
        onHint = onHint,
        onPick = { picked -> sendAlbumPicked(picked, vm, onHint) },
    )

    // No set remember：The construction itself is just a few field assignments，Cost is negligible；
    // And remember Local functions cannot be referenced in a block（::launchCamera），Compilation will fail。
    return ChatMediaActions(
        context = context,
        vm = vm,
        picker = picker,
        onHint = onHint,
        scope = scope,
        launchCamera = camera.takePhoto,
        launchVideo = camera.recordVideo,
        launchFile = { fileLauncher.launch(FILE_MIME_TYPES) },
        ensureMicPermission = ensureMicPermission,
        launchAlbum = launchAlbum,
    )
}

/** Album multi-select results are assigned according to the actual type：Send pictures in batches，Video takes video message link。*/
private fun sendAlbumPicked(
    picked: List<PickedMedia>,
    vm: ChatViewModel,
    onHint: (Int) -> Unit,
) {
    if (picked.isEmpty()) return
    if (!NIMStorageUtils.hasEnoughSpaceForWrite()) {
        onHint(R.string.chat_storage_not_enough)
        return
    }
    val videos = picked.filter { it.isVideo }
    if (videos.any { it.durationMs > NIMImagePickerConfig.DEFAULT_MAX_VIDEO_SEC * 1000L }) {
        onHint(R.string.chat_video_too_long)
        return
    }
    val images = picked.filterNot { it.isVideo }
    if (images.isNotEmpty()) {
        vm.sendImages(images.map { it.path })
    }
    videos.forEach { video ->
        vm.sendVideo(
            path = video.path,
            durationMs = video.durationMs,
            width = video.width,
            height = video.height,
        )
    }
}

/** Image cache subdirectory*/
private const val IMAGE_CACHE_DIR = "chat_image"

/** Video cache subdirectory*/
private const val VIDEO_CACHE_DIR = "chat_video"

/** File cache subdirectory*/
private const val FILE_CACHE_DIR = "chat_file"

/** File picker accepts MIME。Wildcards are used to allow users to select any file*/
private val FILE_MIME_TYPES = arrayOf("*/*")

/**
 * Microphone permission requester。
 *
 * ## why「Press and hold to apply」
 *
 * The permission box pops up when entering the page, which will scare you.「Just want to see the news」of users。Wait until you really want to speak before applying，
 * Clear intention，Higher pass rate。
 *
 * ## Why doesn’t recording start automatically after authorization is successful?（2026-12-07 Correction）
 *
 * The user's finger was raised when the permission box popped up（or forced to leave the button to click「allow」），
 * Automatically start recording and it will be quiet，Just send one out 0 second voice。
 *
 * ## ⚠️ But feedback must be given，Otherwise it is「No response when pressed」
 *
 * The old implementation had nothing in the permission callback**Don't do it**，User experience is：
 *
 * ```
 * Hold to speak → Pop up permission box → point「allow」→ Return to interface，nothing happened
 * ```
 *
 * Users will think the button is broken（2026-12-07 User's original words「No response when clicking now」）。
 *
 * Now after successful authorization, a prompt will pop up.「Microphone permission granted，Please hold down to speak」，
 * Tell users clearly「What to do next」——Neither records empty audio，Not confusing either。
 *
 * @param onHint pop up prompt（Resources ID）
 * @return The call is「Check and apply」function
 */
@Composable
private fun rememberMicPermissionRequester(
    context: Context,
    vm: ChatViewModel,
    onHint: (Int) -> Unit,
): () -> Unit {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        // Only care about the microphone；Other permissions have nothing to do with this office
        val granted = result[Manifest.permission.RECORD_AUDIO] == true
        if (granted) {
            // No automatic recording（Finger has been raised，What was recorded was mute），But tell users「Now you can press」
            onHint(R.string.chat_mic_granted_retry)
        } else {
            onHint(R.string.chat_permission_mic_denied)
        }
    }

    return {
        val granted =
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        if (granted) {
            vm.startRecording()
        } else {
            launcher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
        }
    }
}
