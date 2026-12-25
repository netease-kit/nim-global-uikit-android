/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.picker

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.luck.picture.lib.config.PictureMimeType
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.chatcore.i18n.LocaleController
import com.netease.yunxin.kit.common.picturechoose.ImageCallback
import com.netease.yunxin.kit.common.picturechoose.LanguageType
import com.netease.yunxin.kit.common.picturechoose.MediaInfo
import com.netease.yunxin.kit.common.picturechoose.PictureChoose

/**
 * Based on the default selector implementation of the old project `common-picturechoose`.
 *
 * ## Reuse rather than rewrite
 *
 * Four troublesome problems have been solved in this layer of the old project. To rewrite it would be to go through the pits all over again:
 *
 * | Capabilities | Old Engineering Practices |
 * | --- | --- |
 * | Sandbox adaptation | `FileEngine` handles Android 10+ partition storage |
 * | Image compression | `ImageFileCompressEngine`, skip, skip GIF under 100KB |
 * | Five-language title | `LanguageType` 12 languages |
 * | Uniform style | `PictureSelectorStyle` white background + main color emphasis |
 *
 * ## Why `forResult(callback)` instead of `forResult(launcher)`
 *
 * The path of `launcher` needs to register `ActivityResultLauncher` in Composable.
 * What you get in the callback is `Intent`, and you have to call it again.
 * `PictureSelector.obtainSelectorList()` parsed. One more layer of coupling,
 * And the parsing result is still the third-party `LocalMedia`, so it has to be transferred again.
 *
 * Directly use the callback version: `LocalMedia` has been converted to
 * `MediaInfo`, we just need to convert it to our own `PickedMedia`.
 *
 * @param context It is recommended to pass Activity (the selector needs to play Activity, the host context is required)
 */
class PictureChooseEngine(private val context: Context) : NIMImagePicker {

    override fun pick(config: NIMImagePickerConfig, onResult: (List<PickedMedia>) -> Unit) {
        val picker = runCatching {
            PictureChoose(
                context,
                languageTypeOf(LocaleController.currentLocale().language),
                // The order of the construction parameters of PictureChoose is consistent with the original interface:
                // (context, type, onlyImage, limit, originalImage)
                config.onlyImage,
                config.maxSelectCount,
                config.originalImage,
            )
        }.onFailure {
            NIMLog.e(TAG, "create picker failed: ${it.message}")
        }.getOrNull()

        if (picker == null) {
            // Callback empty list when creation fails: the caller does not need to distinguish between "cancel" and "failure".
            // Both of them "didn't get anything" about the business.
            onResult(emptyList())
            return
        }

        picker.forResult(object : ImageCallback {
            override fun onResult(result: ArrayList<MediaInfo>) {
                onResult(result.mapNotNull { it.toPickedMedia() })
            }

            override fun onCancel() {
                onResult(emptyList())
            }
        })
    }

    private companion object {
        const val TAG = "PictureChooseEngine"
    }
}

/**
 * `MediaInfo` → [PickedMedia].
 *
 * ## Why use `availablePath` instead of `path`
 *
 * - `path`: original path, under Android 10+ partition storage **may not have read permission**
 * - `availablePath`: The old project has been processed - the sandbox path will be returned first,
 *   Secondly compress the path, and finally the original path (see `MediaInfo.getAvailablePath()`)
 *
 * If you use the wrong one, the real machine will display "Failed to upload the image after selecting it, and the log will report
 * FileNotFoundException", while everything is fine on the simulator.
 *
 * @return conversion result; returns null when the path is empty or the type cannot be determined
 */
internal fun MediaInfo.toPickedMedia(): PickedMedia? {
    val available = availablePath
    if (available.isNullOrBlank()) return null

    val mime = mimeType.orEmpty()
    val isVideo = PictureMimeType.isHasVideo(mime)

    return PickedMedia(
        path = available,
        width = width,
        height = height,
        // MediaInfo.getDuration() returns **milliseconds** (PictureSelector's convention)
        durationMs = duration,
        isVideo = isVideo,
        // Original file name. Empty scenes (the MediaInfo returned by a few albums lacks file names)
        // Degenerated into the end of the path, at least the extension can be seen
        fileName = fileName?.takeIf { it.isNotBlank() }
            ?: available.substringAfterLast('/'),
    )
}

/**
 * In-app language → `LanguageType` for the selector.
 *
 * Standalone function instead of inlining when in [pick], since it is a **pure map**,
 * It can be tested individually; it cannot be verified if it is placed in the Composable/IO process.
 *
 * The project supports Chinese/English/French/Japanese/Arabic, and PictureSelector covers these five languages.
 * The remaining languages fall back to English.
 */
internal fun languageTypeOf(languageTag: String): LanguageType = when (languageTag) {
    "zh" -> LanguageType.CHINESE
    "fr" -> LanguageType.FRANCE
    "ja" -> LanguageType.JAPAN
    "ar" -> LanguageType.AR
    else -> LanguageType.ENGLISH
}

/**
 * Take an available default selector implementation.
 *
 * ## Why `remember` is needed
 *
 * `PictureChooseEngine` holds a `Context`. If a new instance is created for each reorganization,
 * Will hold a bunch of short-term objects (not messy, but unnecessary). `remember` makes the whole
 * There is only one Composable in its life cycle.
 *
 * ## Why create in Composable instead of injecting
 *
 * The host can ignore this completely - just call `ChatScreen` to use the default selector.
 * When you need to switch to self-developed implementation, just change this (or change it to parameter injection).
 */
@Composable
fun rememberDefaultImagePicker(): NIMImagePicker {
    val context = LocalContext.current
    return remember(context) { PictureChooseEngine(context) }
}
