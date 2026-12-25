/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.chatcore.message.NIMessage

/**
 * Long press menu action distribution.
 *
 * ## Close policy (user 2026-12-09)
 *
 * > "Long press in the pop-up window, whether it is an expression or a menu when operating inside,
 * > After clicking, the operation is successful and the pop-up window disappears automatically"
 *
 * Here, `when` is used to express "which ones are not closed" instead of filling in `onCloseMenu()` one by one -
 * Every item added in the latter may be missed, while the new items in the former are closed by default.
 *
 * ## Why become an independent function?
 *
 * The processing of each branch in `when` has business meaning (reply requires closing the menu, deletion cannot be undone),
 * Placing it in the lambda of `ChatScreen` will cause the main layout to be interrupted by a 20-line branch.
 *
 * ## Why not use else to tell the truth?
 *
 * Actions not yet implemented (forwarding, translation, multi-select, etc.) are explicitly listed. In this way, when accessing in the future,
 * The `when` is the **only change** - the compiler will directly report an error when adding an enumeration value.
 *
 * @param onCopy writes text to the clipboard. Provided by the caller - ViewModel cannot be touched
 *   `Context` (will leak Activity), the clipboard must be done by the UI layer
 * @param onCloseMenu Called when the menu needs to be closed at the same time (reply scene)
 */
internal fun handleMenuAction(
    vm: ChatViewModel,
    message: NIMessage?,
    action: LongPressAction,
    onCopy: (String) -> Unit,
    onCloseMenu: () -> Unit,
    /** Pop up the confirmation box before withdrawing: only "messages to be withdrawn" are registered here*/
    pendingRevoke: (NIMessage) -> Unit,
    /** Pop up the confirmation box before deleting: only "messages to be deleted" are registered here*/
    pendingDelete: (NIMessage) -> Unit,
    /** Forward: first pull up the selector, and then pop up the confirmation box*/
    onForward: (NIMessage) -> Unit,
) {
    if (message == null) return

    when (action) {
        // "More" is not an operation, it is to expand the secondary menu. The menu itself cannot be closed.
        LongPressAction.More -> {
            vm.toggleMenuMore()
            return
        }
        // Items that have not yet been connected: clicking has no effect, but closing the menu makes the user think "success"
        LongPressAction.Reaction,
        -> return
        else -> Unit // The remaining items follow the implementation below and are closed uniformly after completion.
    }

    when (action) {
        // Deletion requires a second confirmation (old project showDeleteConfirmDialog). Only messages to be deleted are registered here.
        LongPressAction.Delete -> pendingDelete(message)
        // Revocation requires a second confirmation (old project showRevokeConfirmDialog). Only messages to be withdrawn are registered here.
        LongPressAction.Unsend -> {
            pendingRevoke(message)
            vm.closeMenu()
            onCloseMenu()
            return
        }
        LongPressAction.Reply -> {
            vm.startReply(message)
            vm.closeMenu()
            onCloseMenu()
            return
        }
        LongPressAction.Copy -> {
            // When there is no text to copy, isAllowedFor has been blocked and will not go to else here.
            val text = vm.textToCopy(message)
            if (text != null) onCopy(text)
        }
        LongPressAction.Mark -> vm.toggleMark(message)
        LongPressAction.Translate -> vm.translateMessage(message)
        LongPressAction.HideTranslation -> vm.hideTranslation(message)
        LongPressAction.Collect -> vm.collectMessage(message)
        LongPressAction.MultiSelect -> {
            vm.startSelecting(message)
        }
        LongPressAction.Forward -> {
            // Close the menu first and then pull up the selector, otherwise the menu will still be hanging when you return.
            vm.closeMenu()
            onCloseMenu()
            onForward(message)
            return
        }
        // The items that have been returned above + all situations are covered, and we will not go far here.
        LongPressAction.More,
        LongPressAction.Reaction,
        -> return
    }

    // Unified shutdown: No matter which branch is taken, the mask will be closed after the operation is initiated.
    vm.closeMenu()
    onCloseMenu()
}
