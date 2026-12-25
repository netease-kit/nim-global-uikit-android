package com.netease.yunxin.kit.im.chat.ui.media

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.netease.yunxin.kit.chatcore.util.NIMStorageUtils
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.ChatViewModel
import com.netease.yunxin.kit.im.chat.ui.attachment.copyUriToCache
import com.netease.yunxin.kit.im.chat.ui.attachment.createCameraOutputUri
import com.netease.yunxin.kit.im.chat.ui.attachment.createVideoOutputUri
import com.netease.yunxin.kit.im.chat.ui.attachment.readVideoDurationMs
import com.netease.yunxin.kit.im.chat.ui.picker.NIMImagePickerConfig

/**
 * Taking photos and videos：launcher + Permissions + Result verification。
 *
 * ## Why a single file
 *
 * The total of these two things 100+ OK（two launcher、Two permission requesters、Duration verification、
 * Cache directory constants）。put in `rememberChatMediaActions` will make that function
 * exceed 150 OK（codeGuard access control），It is also not conducive to clearly seeing responsibilities at a glance。
 *
 * ## Permissions（2026-12-10 supplement）
 *
 * Taking pictures ever**No inspection permission at all**：`ActivityResultContracts.TakePicture`
 * Does not crash when there is no permission，Rather**Return silently success=false**，
 * Performance is「When I clicked to take a photo, nothing happened.」。
 *
 * Now there are two requesters：
 * - Just take pictures `CAMERA`
 * - Video recording required `CAMERA + RECORD_AUDIO`（`RequestMultiplePermissions` Automatically skip granted）
 */
internal class CameraCapture(
    val takePhoto: () -> Unit,
    val recordVideo: () -> Unit,
)

/**
 * structure [CameraCapture]。
 *
 * @param onHint Failure prompt（Not enough space / Permission denied / Video is too long）
 */
@Composable
internal fun rememberCameraCapture(
    context: Context,
    vm: ChatViewModel,
    onHint: (Int) -> Unit,
): CameraCapture {
    // ── take pictures ──
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCameraUri ?: return@rememberLauncherForActivityResult
        pendingCameraUri = null
        if (!success) return@rememberLauncherForActivityResult
        dispatchCapturedMedia(
            context = context,
            vm = vm,
            uri = uri,
            fallbackIsVideo = false,
            onHint = onHint,
        )
    }

    fun launchCamera() {
        if (!NIMStorageUtils.hasEnoughSpaceForWrite()) {
            onHint(R.string.chat_storage_not_enough)
            return
        }
        val uri = createCameraOutputUri(context) ?: run {
            onHint(R.string.chat_action_mark_failed)
            return
        }
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    // ── Video ──
    var pendingVideoUri by remember { mutableStateOf<Uri?>(null) }
    val videoCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo(),
    ) { success ->
        // Cannot be used TakeVideo：it only Intent The thumbnail in is used as the return value，many systems
        // The video recorder was sent EXTRA_OUTPUT But does not return thumbnail，It will also be returned if the recording is successful. null，
        // Will be mistaken for user cancellation（Real machine：Not sent after clicking Done）。CaptureVideo press
        // resultCode==RESULT_OK Return Boolean，Just save it to EXTRA_OUTPUT symbol of success。
        val uri = pendingVideoUri ?: return@rememberLauncherForActivityResult
        pendingVideoUri = null
        if (!success) return@rememberLauncherForActivityResult
        dispatchCapturedMedia(
            context = context,
            vm = vm,
            uri = uri,
            fallbackIsVideo = true,
            onHint = onHint,
        )
    }

    fun launchVideo() {
        if (!NIMStorageUtils.hasEnoughSpaceForWrite()) {
            onHint(R.string.chat_storage_not_enough)
            return
        }
        val uri = createVideoOutputUri(context) ?: run {
            onHint(R.string.chat_action_mark_failed)
            return
        }
        pendingVideoUri = uri
        videoCaptureLauncher.launch(uri)
    }

    // ── Permissions ──
    // Just take a photo CAMERA
    val cameraPermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) launchCamera() else onHint(R.string.chat_permission_camera_denied)
    }

    /**
     * Recording permission：CAMERA + RECORD_AUDIO One application。
     *
     * Start recording only after both camera and microphone are authorized，Avoid recording silent videos silently when microphone permission is missing。
     */
    val videoPermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        if (result[Manifest.permission.CAMERA] == true && result[Manifest.permission.RECORD_AUDIO] == true) {
            launchVideo()
        } else if (result[Manifest.permission.CAMERA] != true) {
            onHint(R.string.chat_permission_camera_denied)
        } else {
            onHint(R.string.chat_permission_mic_denied)
        }
    }

    fun requestCameraPermission() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) launchCamera() else cameraPermission.launch(Manifest.permission.CAMERA)
    }

    fun requestVideoPermission() {
        val cameraGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        val microphoneGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (cameraGranted && microphoneGranted) {
            launchVideo()
        } else {
            videoPermission.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO),
            )
        }
    }

    return CameraCapture(
        takePhoto = ::requestCameraPermission,
        recordVideo = ::requestVideoPermission,
    )
}

/**
 * After the system camera returns, it will be dispatched according to the actual media type.：picture walk sendImages，Video to go sendVideo。
 *
 * take pictures、Each video still uses standard TakePicture / CaptureVideo contract（Android No
 * A contract that returns images or videos at the same time in a single call）。get URI Later still with ContentResolver of
 * MIME Subject to，MIME Only use the entrance mode to find out if it is missing.，prevent individual ROM The return is inconsistent with the entry
 * The media is sent as error message type。
 */
private fun dispatchCapturedMedia(
    context: Context,
    vm: ChatViewModel,
    uri: Uri,
    fallbackIsVideo: Boolean,
    onHint: (Int) -> Unit,
) {
    val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
    if (isVideoCaptureMime(mime, fallbackIsVideo)) {
        val durationMs = readVideoDurationMs(context, uri)
        if (durationMs > NIMImagePickerConfig.DEFAULT_MAX_VIDEO_SEC * 1000L) {
            onHint(R.string.chat_video_too_long)
            return
        }
        val path = copyUriToCache(
            context = context,
            uri = uri,
            subDir = VIDEO_CACHE_DIR,
            fallbackName = "record_${System.currentTimeMillis()}.mp4",
        ) ?: run {
            onHint(R.string.chat_action_mark_failed)
            return
        }
        vm.sendVideo(path = path, durationMs = durationMs, width = 0, height = 0)
    } else {
        val path = copyUriToCache(
            context = context,
            uri = uri,
            subDir = IMAGE_CACHE_DIR,
            fallbackName = "shot_${System.currentTimeMillis()}.jpg",
        ) ?: run {
            onHint(R.string.chat_action_mark_failed)
            return
        }
        vm.sendImages(listOf(path))
    }
}

/** camera return URI of MIME Priority；MIME If missing, use the contract type activated this time to cover up the problem.。*/
internal fun isVideoCaptureMime(mimeType: String?, fallbackIsVideo: Boolean): Boolean {
    val mime = mimeType?.trim()?.lowercase().orEmpty()
    return when {
        mime.startsWith("video/") -> true
        mime.startsWith("image/") -> false
        else -> fallbackIsVideo
    }
}

/** Image cache subdirectory*/
private const val IMAGE_CACHE_DIR = "chat_image"

/** Video cache subdirectory*/
private const val VIDEO_CACHE_DIR = "chat_video"
