/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.picker

/**
 * Picture/video picker configuration.
 *
 * ## Why make it a "matchable object" instead of a bunch of parameters?
 *
 * The old project `MediaChooseConfig` has only 3 fields, but when constructing `PictureChoose`
 * There are also implicit dependencies such as language and compression strategy. The call point is written as
 * `PictureChoose(ctx, lang, onlyImage, limit, original)`
 * In this way of writing 5 positional parameters, adding a configuration item requires changing all call points.
 * And I can never remember "whether the third parameter is onlyImage or limit".
 *
 * After changing to data class:
 * - Pass parameters by name, no need to check the signature when reading the code
 * - `copy()` can change only one item, and the rest will inherit the default
 * - The default values are concentrated in one place, which is exactly the same as the default value of the old project `MediaChooseConfig`
 *
 * ## The default value is aligned with the old project
 *
 * | Item | Old project default | Basis |
 * | --- | --- | --- |
 * | Maximum number of pictures 9 | `maxSelectCount = 9` | `MediaChooseConfig` |
 * | Allow videos | `onlyImage = false` | Same as above (false = image + video) |
 * | Optional original image | `originalImage = true` | Same as above |
 * | Display camera entry | `isDisplayCamera(false)` | `PictureChoose` is hard-coded to close in the structure |
 * | Maximum video duration | 60 seconds (NIM upper limit) | SDK single video limit |
 *
 * @property maxSelectCount The maximum number of options available. `1` automatically switches to radio mode
 * @property onlyImage Select only images. false = image + video mix
 * @property originalImage Whether to allow users to check "original image"
 * @property showCamera Whether to display the camera entrance in the selector
 * @property maxVideoDurationSec Maximum video duration (seconds). Only works for videos
 */
data class NIMImagePickerConfig(
    val maxSelectCount: Int = DEFAULT_MAX_SELECT,
    val onlyImage: Boolean = false,
    val originalImage: Boolean = true,
    val showCamera: Boolean = false,
    val maxVideoDurationSec: Int = DEFAULT_MAX_VIDEO_SEC,
) {

    init {
        // Use require instead of coerce: If the configuration is wrong, it will explode during the development period.
        // Instead of quietly changing it to another value to make developers think it has taken effect.
        require(maxSelectCount >= 1) { "maxSelectCount must be >= 1, got $maxSelectCount" }
        require(maxVideoDurationSec > 0) {
            "maxVideoDurationSec must be > 0, got $maxVideoDurationSec"
        }
    }

    companion object {
        /** Consistent with the old project `MediaChooseConfig.maxSelectCount`*/
        const val DEFAULT_MAX_SELECT = 9

        /**
         * Video default limit is 60 seconds.
         *
         * The NIM server has a limit of 60 seconds for a single video message. If it exceeds the limit, it will be rejected.
         * It is better to get stuck in the selector than to let the user finish selecting and then fail to send.
         */
        const val DEFAULT_MAX_VIDEO_SEC = 60

        /** Select one (such as setting avatar)*/
        val SINGLE = NIMImagePickerConfig(maxSelectCount = 1, onlyImage = true)

        /** Only select pictures, up to 9 pictures (commonly used on chat pages)*/
        val CHAT_IMAGES = NIMImagePickerConfig(onlyImage = true)

        /** Only select videos, 1 (video posted on chat page)*/
        val CHAT_VIDEO = NIMImagePickerConfig(maxSelectCount = 1, onlyImage = false)
    }
}

/**
 * Selected results.
 *
 * ## Why not use `MediaInfo` (model of PictureSelector)
 *
 * `MediaInfo` is the type of third-party library. If you expose it to the public API of `:ui-chat`,
 * If you change the selector library in the future (such as changing to a self-developed page), you will need to change all call points.
 *
 * This class only retains the 5 fields really needed by the business, which is a stable contract of the module.
 *
 * @param path available path (sandbox/compression has been processed and can be directly uploaded to the SDK)
 * @param width width (pixels); unreadable is 0
 * @param height height (pixels); unreadable is 0
 * @param durationMs duration (milliseconds). Pictures are 0
 * @param isVideo Whether it is a video
 * @param fileName original file name
 */
data class PickedMedia(
    val path: String,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val isVideo: Boolean,
    val fileName: String,
)

/**
 * Selector engine interface.
 *
 * ## Why interface + injection instead of directly calling `PictureChoose`
 *
 * This is the original design of the old project (`IPictureChooseEngine`), the reason for copying it:
 *
 * 1. **Replaceable**: The accessing party can use its own selector (one with stronger photo album function, or one that does not want to trigger
 *    PictureSelector), just implement this interface
 * 2. **Testable**: Inject a fake implementation that returns fixed data into the single test.
 *    No need to use real selector Activity
 * 3. **Configurable**: The value of `NIMImagePickerConfig` is given by the caller according to the scenario.
 *
 * See [PictureChooseEngine] for the default implementation.
 */
fun interface NIMImagePicker {

    /**
     * Open the selector.
     *
     * @param config The configuration selected this time
     * @param onResult selected result; when the user cancels, an empty list is passed (not null,
     *   Prevent the caller from testing null every time)
     */
    fun pick(config: NIMImagePickerConfig, onResult: (List<PickedMedia>) -> Unit)
}
