package com.netease.yunxin.kit.im.chat.ui.media

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import com.netease.yunxin.kit.common.picturechoose.ImageCallback
import com.netease.yunxin.kit.common.picturechoose.LanguageType
import com.netease.yunxin.kit.common.picturechoose.MediaInfo
import com.netease.yunxin.kit.common.picturechoose.PictureChoose
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.picker.PickedMedia
import com.netease.yunxin.kit.im.chat.ui.picker.toPickedMedia

/**
 * Album selector：**Apply for permission yourself first，Open the old project again PictureSelector**。
 *
 * ## Why do I have to apply for permission myself first?（2026-12-10 User feedback fix）
 *
 * User's original words：「Why click on the photo album to enter the settings page?？If you need permission, just pop up the window to apply for permission.」
 *
 * The root cause is PictureSelector：its**The default permission denial policy is to jump to the system settings page**。
 * `common-picturechoose` inside `setPermissionDeniedListener(...)` That line is
 * commented out（see `PictureChoose.java`），So take the default behavior。
 *
 * So what users see is「Click on the photo album → Go directly to settings」，Totally confused。
 *
 * ## current process（User decision to go A：System native pop-up window）
 *
 * ```
 * Click on the photo album
 *     → Check permissions
 *     ├─ granted → Open directly PictureSelector
 *     └─ not granted → System native permission pop-up window（RequestMultiplePermissions）
 *                           ├─ Agree → open PictureSelector
 *                           └─ reject → Toast「Album permission required」，**Do not jump to the settings page**
 * ```
 *
 * ## Permission differences（Android version branch）
 *
 * | version | need | Description |
 * |---|---|---|
 * | Android 13+ (API 33) | `READ_MEDIA_IMAGES` + `READ_MEDIA_VIDEO` | Refine media permissions |
 * | Android 12- (API 21~32) | `READ_EXTERNAL_STORAGE` | Old broad storage permissions |
 *
 * ## Why use `RequestMultiplePermissions` instead of `RequestPermission`
 *
 * Android 13+ Need two permissions（pictures + video，Because videos will also be displayed in the album）。
 * `RequestMultiplePermissions` Granted，Both asked to pop up the box only once。
 *
 * @param onHint Failure prompt（Permission denied / Resource loading failed）
 * @param onPick Full media results after selection（Contains isVideo、duration、width and height；Can't just return the path）
 */
@Composable
internal fun rememberAlbumPicker(
    context: Context,
    onHint: (Int) -> Unit,
    onPick: (List<PickedMedia>) -> Unit,
): () -> Unit {
    // open PictureSelector actual actions
    val launchGallery: () -> Unit = remember(context) {
        {
            val choose = PictureChoose(
                context,
                LanguageType.ENGLISH,
                false,
                9,
                true,
            )
            choose.forResult(
                object : ImageCallback {
                    override fun onResult(result: ArrayList<MediaInfo>) {
                        if (result.isEmpty()) return
                        // Can't just return the path：must be retained isVideo / duration / width and height，
                        // Only the sending end can deliver the video to sendVideo、Picture to sendImages。
                        val picked = result.mapNotNull { it.toPickedMedia() }
                        if (picked.isEmpty()) {
                            onHint(R.string.chat_message_type_resource_error)
                            return
                        }
                        onPick(picked)
                    }

                    override fun onCancel() = Unit
                },
            )
        }
    }

    // System native permission pop-up window
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            result[Manifest.permission.READ_MEDIA_IMAGES] == true &&
                result[Manifest.permission.READ_MEDIA_VIDEO] == true
        } else {
            result[Manifest.permission.READ_EXTERNAL_STORAGE] == true
        }
        if (granted) {
            launchGallery()
        } else {
            // ⚠️ Do not jump to the settings page。User just rejected，Throwing him into the settings page will only make it more confusing。
            onHint(R.string.chat_permission_album_denied)
        }
    }

    return remember(context, launchGallery) {
        {
            if (hasAlbumPermission(context)) {
                launchGallery()
            } else {
                permissionLauncher.launch(requiredAlbumPermissions())
            }
        }
    }
}

/**
 * Whether the photo album reading permission is currently obtained。
 *
 * Android 13+ to have at the same time `READ_MEDIA_IMAGES` and `READ_MEDIA_VIDEO` can guarantee
 * The video on the page is readable（Album already allows video selection，You can no longer just judge image permissions）；
 * Lower version judgment `READ_EXTERNAL_STORAGE`。
 */
private fun hasAlbumPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) ==
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) ==
            PackageManager.PERMISSION_GRANTED
    }
    return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
        PackageManager.PERMISSION_GRANTED
}

/** Give the permission group to be applied for according to the system version*/
private fun requiredAlbumPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
        )
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
