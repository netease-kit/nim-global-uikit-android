package com.netease.yunxin.kit.im.contact.ui.avatar

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.netease.yunxin.kit.chatcore.avatar.NIMAvatarLoader
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.common.picturechoose.ImageCallback
import com.netease.yunxin.kit.common.picturechoose.LanguageType
import com.netease.yunxin.kit.common.picturechoose.MediaInfo
import com.netease.yunxin.kit.common.picturechoose.PictureChoose
import com.netease.yunxin.kit.im.contact.R
import com.netease.yunxin.kit.im.contact.ui.avatar.NIMAvatarChoiceSheetDefaults.DEFAULT_AVATARS
import com.netease.yunxin.kit.im.contact.ui.avatar.NIMAvatarChoiceSheetDefaults.MAX_NAME_LENGTH
import java.io.File

/**
 * Pop-up window at the bottom of universal avatar selection.
 *
 * The structure is retained according to the latest design draft and review samples:
 * - Bottom sheet with a height of approximately 70% of the page, and a top rounded corner of 20;
 * - Cancel / Done；
 * - 136 × 136 current avatar + 38 × 38 photo entry;
 * - Default avatar grid (40 × 40).
 *
 * The `Enter avatar text` input box and shortcut avatar line have been removed according to user confirmation.
 * The avatar selection capability remains the same as the chat page: PictureChoose single picture selection + system camera.
 * The caller only passes in the current avatar address and name, and gets back [NIMAvatarChoiceResult] after confirmation.
 */
object NIMAvatarChoiceSheetDefaults {
    const val MAX_NAME_LENGTH = 30
    const val GROUP_NAME_MAX_LENGTH = 15
    const val MAX_AVATAR_BYTES = 10 * 1024 * 1024

    /**
 * Default avatar order: PNG continues to be used for bottom lists and creation/uploads, SVG/Vector only for large avatar previews.
     *
 * The correspondence is fixed by the dominant color/order of the original user-supplied SVG and the current PNG:
     * default_1(Group 118) / default_2(Group 123) / default_3(Group 120) / default_4(Group 124)
     * / default_5(Group 121) / default_6(Group 122) / default_7(Group 117) / default_8(Group 119)
     */
    val DEFAULT_AVATARS = listOf(
        R.drawable.nim_group_default_1,
        R.drawable.nim_group_default_2,
        R.drawable.nim_group_default_3,
        R.drawable.nim_group_default_4,
        R.drawable.nim_group_default_5,
        R.drawable.nim_group_default_6,
        R.drawable.nim_group_default_7,
        R.drawable.nim_group_default_8,
    )

    /*The vector preview resource corresponding to [DEFAULT_AVATARS] one-to-one is only used for large avatars to avoid the problem of PNG enlargement distortion.*/
    val DEFAULT_AVATAR_SVGS = listOf(
        R.drawable.nim_group_default_svg_1,
        R.drawable.nim_group_default_svg_2,
        R.drawable.nim_group_default_svg_3,
        R.drawable.nim_group_default_svg_4,
        R.drawable.nim_group_default_svg_5,
        R.drawable.nim_group_default_svg_6,
        R.drawable.nim_group_default_svg_7,
        R.drawable.nim_group_default_svg_8,
    )

    fun defaultAvatarSvgRes(pngRes: Int?): Int? {
        val index = DEFAULT_AVATARS.indexOf(pngRes)
        return if (index >= 0) DEFAULT_AVATAR_SVGS[index] else null
    }

    /*Write the default avatar resources to the local cache file for reuse when uploading avatars.*/
    fun cacheDefaultAvatar(context: Context, defaultAvatarRes: Int): String = runCatching {
        val target = File(context.cacheDir, "group_default_avatar_$defaultAvatarRes.png")
        if (!target.exists() || target.length() == 0L) {
            context.resources.openRawResource(defaultAvatarRes).use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
        }
        target.absolutePath
    }.getOrDefault("")
}

/*Avatar selection results that can be reused on any page.*/
data class NIMAvatarChoiceResult(
    val avatarPath: String,
    val defaultAvatarRes: Int?,
    val selectedName: String,
    /*Whether the user actually selected the avatar; used to avoid Done directly returning to the default avatar when editing an existing avatar.*/
    val hasSelection: Boolean = false,
)

/*A simple draft of the avatar selection pop-up window for unified reuse by GroupCreateScreen and other pages.*/
@Composable
fun NIMAvatarChoiceSheet(
    selectedAvatarUrl: String,
    selectedDisplayName: String,
    onCancel: () -> Unit,
    onDone: (NIMAvatarChoiceResult) -> Unit,
    modifier: Modifier = Modifier,
    initialDefaultRes: Int? = null,
    allowPhotoCapture: Boolean = true,
) {
    val context = LocalContext.current
    var pendingAvatarPath by remember { mutableStateOf("") }
    var pendingDefaultRes by remember { mutableStateOf(initialDefaultRes) }
    var permissionDenied by remember { mutableStateOf(false) }
    var avatarSourceMenuVisible by remember { mutableStateOf(false) }

    val chosenDefault = pendingDefaultRes
    val hasLocalPhoto = pendingAvatarPath.isNotBlank()

    val pictureChoose = remember(context) {
        PictureChoose(
            context,
            LanguageType.ENGLISH,
            /* onlyImage = */ true,
            /* limit = */ 1,
            /* originalImage = */ false,
        )
    }

    val openAlbum = {
        pictureChoose.forResult(object : ImageCallback {
            override fun onResult(result: ArrayList<MediaInfo>) {
                val path = result.firstOrNull()?.let { info ->
                    info.realPath?.takeIf { it.isNotBlank() }
                        ?: info.availablePath?.takeIf { it.isNotBlank() }
                        ?: info.path?.takeIf { it.isNotBlank() }
                }.orEmpty()
                if (path.isNotBlank()) {
                    pendingAvatarPath = path
                    pendingDefaultRes = null
                }
            }

            override fun onCancel() = Unit
        })
    }

    val albumPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = result[Manifest.permission.READ_MEDIA_IMAGES] == true ||
            result[Manifest.permission.READ_EXTERNAL_STORAGE] == true
        if (granted) openAlbum() else permissionDenied = true
    }

    fun launchAlbumWithPermission() {
        permissionDenied = false
        if (hasAlbumPermission(context)) {
            openAlbum()
        } else {
            albumPermissionLauncher.launch(requiredAlbumPermissions())
        }
    }

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCameraUri ?: return@rememberLauncherForActivityResult
        pendingCameraUri = null
        if (success) {
            val path = copyUriToAvatarCache(context, uri)
            if (path != null) {
                pendingAvatarPath = path
                pendingDefaultRes = null
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val uri = createAvatarCameraUri(context)
            if (uri != null) {
                pendingCameraUri = uri
                takePictureLauncher.launch(uri)
            }
        } else {
            permissionDenied = true
        }
    }

    val launchCamera = {
        if (!allowPhotoCapture) {
            Unit
        } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            val uri = createAvatarCameraUri(context)
            if (uri != null) {
                pendingCameraUri = uri
                takePictureLauncher.launch(uri)
            }
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }
    val launchCameraSafe = {
        runCatching { launchCamera() }
            .onFailure { permissionDenied = true }
    }

    val previewDefaultSvgRes = if (!hasLocalPhoto && chosenDefault != null) {
        NIMAvatarChoiceSheetDefaults.defaultAvatarSvgRes(chosenDefault)
    } else {
        null
    }
    val previewSource = when {
        hasLocalPhoto -> Uri.fromFile(File(pendingAvatarPath)).toString()
        previewDefaultSvgRes != null -> ""
        chosenDefault != null -> "android.resource://${context.packageName}/${chosenDefault}"
        else -> selectedAvatarUrl
    }
    val fallbackDefaultRes = initialDefaultRes ?: DEFAULT_AVATARS.first()

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(NIMTheme.DialogScrim)
                .padding(top = 240.dp),
        ) {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .height(640.dp)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(NIMTheme.colors.surface)
                    .padding(top = 12.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.avatar_choice_cancel),
                        color = NIMTheme.colors.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable(onClick = onCancel),
                    )
                    Text(
                        text = stringResource(R.string.avatar_choice_done),
                        color = NIMTheme.colors.primary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable {
                            val resultPath = pendingAvatarPath
                            val resultDefault = pendingDefaultRes ?: if (resultPath.isBlank()) fallbackDefaultRes else null
                            onDone(
                                NIMAvatarChoiceResult(
                                    avatarPath = resultPath,
                                    defaultAvatarRes = resultDefault,
                                    selectedName = selectedDisplayName.take(MAX_NAME_LENGTH),
                                    hasSelection = resultPath.isNotBlank() || pendingDefaultRes != null,
                                ),
                            )
                        },
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(modifier = Modifier.size(136.dp)) {
                        if (previewDefaultSvgRes != null) {
                            Image(
                                painter = painterResource(previewDefaultSvgRes),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(136.dp)
                                    .clip(CircleShape),
                            )
                        } else {
                            AvatarPreview(
                                source = previewSource,
                                modifier = Modifier
                                    .size(136.dp)
                                    .clip(CircleShape),
                            )
                        }
                        Box(modifier = Modifier.align(Alignment.BottomEnd)) {
                            Image(
                                painter = painterResource(R.drawable.nim_group_avatar_camera),
                                contentDescription = stringResource(R.string.avatar_choice_camera),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .clickable { avatarSourceMenuVisible = true },
                            )
                            DropdownMenu(
                                expanded = avatarSourceMenuVisible,
                                onDismissRequest = { avatarSourceMenuVisible = false },
                                modifier = Modifier
                                    .width(160.dp)
                                    .height(114.dp),
                                containerColor = NIMTheme.colors.surface,
                                tonalElevation = 0.dp,
                                shadowElevation = 8.dp,
                            ) {
                                AvatarSourceMenuItem(
                                    text = stringResource(R.string.avatar_choice_photo),
                                    icon = painterResource(R.drawable.nim_avatar_source_camera),
                                    onClick = {
                                        avatarSourceMenuVisible = false
                                        launchCameraSafe()
                                    },
                                )
                                AvatarSourceMenuItem(
                                    text = stringResource(R.string.avatar_choice_album),
                                    icon = painterResource(R.drawable.nim_avatar_source_album),
                                    onClick = {
                                        avatarSourceMenuVisible = false
                                        launchAlbumWithPermission()
                                    },
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.avatar_choice_select_icon),
                        color = NIMTheme.colors.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 22.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                    )
                    // The title is spaced 20dp from the default avatar grid.
                    Spacer(Modifier.height(20.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        // Fixed 6 columns: Use 40dp fixed cells item by item, and the empty space in the second row also fills the correct column width.
                        // Prevents the last item from being measured to a smaller size by the remaining width of the Row.
                        DEFAULT_AVATARS.take(12).chunked(6).forEach { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                repeat(6) { index ->
                                    val res = row.getOrNull(index)
                                    Box(
                                        modifier = Modifier.width(40.dp).height(40.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (res != null) {
                                            DefaultAvatarItem(
                                                res = res,
                                                selected = chosenDefault == res && !hasLocalPhoto,
                                                onClick = {
                                                    pendingDefaultRes = res
                                                    pendingAvatarPath = ""
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (permissionDenied) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.avatar_choice_permission_denied),
                            color = NIMTheme.colors.error,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AvatarSourceMenuItem(
    text: String,
    icon: androidx.compose.ui.graphics.painter.Painter,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = text,
                color = NIMTheme.colors.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
        },
        leadingIcon = {
            Image(
                painter = icon,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
            )
        },
        onClick = onClick,
    )
}

@Composable
private fun AvatarPreview(source: String, modifier: Modifier) {
    val context = LocalContext.current
    var bitmap by remember(source) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(source) {
        bitmap = loadAvatarBitmap(context, source)
    }
    bitmap?.let {
        Image(
            bitmap = it.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } ?: Box(modifier = modifier.background(NIMTheme.colors.surfaceVariant))
}

@Composable
private fun DefaultAvatarItem(
    res: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(res),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .then(
                    if (selected) {
                        Modifier.border(2.dp, NIMTheme.colors.primary, CircleShape)
                    } else {
                        Modifier
                    },
                ),
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = 4.dp, y = 4.dp)
                    .clip(CircleShape)
                    .background(NIMTheme.colors.primary),
                contentAlignment = Alignment.Center,
            ) {
                Text("✓", color = Color.White, fontSize = 10.sp, lineHeight = 10.sp)
            }
        }
    }
}

private fun hasAlbumPermission(context: Context): Boolean {
    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_IMAGES
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

private fun requiredAlbumPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

private suspend fun loadAvatarBitmap(context: Context, source: String): Bitmap? =
    NIMAvatarLoader.load(context, source)
private fun createAvatarCameraUri(context: Context): Uri? = runCatching {
    val dir = File(context.cacheDir, "chat_image").apply { mkdirs() }
    val file = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
    file.createNewFile()
    androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}.getOrNull()

private fun copyUriToAvatarCache(context: Context, uri: Uri): String? = runCatching {
    val dir = File(context.cacheDir, "nim_avatar").apply { mkdirs() }
    val target = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
    context.contentResolver.openInputStream(uri)?.use { input ->
        target.outputStream().use { output -> input.copyTo(output) }
    } ?: return@runCatching null
    if (target.length() > NIMAvatarChoiceSheetDefaults.MAX_AVATAR_BYTES) {
        target.delete()
        null
    } else {
        target.absolutePath
    }
}.getOrNull()
