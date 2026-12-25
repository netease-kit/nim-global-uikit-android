package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.im.chat.ui.composer.AttachAction
import com.netease.yunxin.kit.im.chat.ui.media.ChatMediaActions

/**
 * Action distribution for attachment panels.
 *
 * ##Why a separate file
 *
 * It only does the mapping of "enumeration → specific action" and has nothing to do with the layout of the chat page.
 * Placing it in `ChatScreen.kt` would make that file longer than 800 lines (codeGuard gated).
 *
 * ## 2026-12-10 Streamlined
 *
 * Users requested "more area panels to remove audio and video call buttons and photo buttons", but there are only two items left here.
 * New destination for the original `Camera` / `VideoCall`:
 *
 * | Original item | New entrance |
 * |---|---|
 * | Take photo | Camera icon on the left side of the input field (`Composer.onAttachClick` → `media.takePhoto()`) |
 * | Video call | Button on the right side of the title bar (`ChatHeader.showCallActions`) |
 *
 * @param onHint Failure prompt (the two current prompts have been processed internally and are not used yet)
 */
internal fun handleAttachAction(
    action: AttachAction,
    media: ChatMediaActions,
    onHint: (Int) -> Unit,
) {
    when (action) {
        // Photo album: Use the old project `common-picturechoose` (PictureSelector package),
        // Apply for permission internally before opening it, see `rememberAlbumPicker`
        AttachAction.Album -> media.pickAlbum()
        AttachAction.File -> media.pickFile()
    }
}
