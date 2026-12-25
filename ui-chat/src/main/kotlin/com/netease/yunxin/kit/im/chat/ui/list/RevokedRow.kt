package com.netease.yunxin.kit.im.chat.ui.list

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.message.NIMessage
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import android.os.SystemClock

/**
 * Rendering of the line of the withdrawn message: copy + optional "Re-edit" button.
 *
 * ##Why a separate file
 *
 * `MessageRow.kt` is approaching 800 lines (codeGuard gated). Undo row with bubble rendering
 * Completely unrelated - it's "a centered hint" and shouldn't be squeezed in with the bubble layout.
 *
 * ## Source of copywriting (2026-12-10)
 *
 * Previously `REVOKED_TIP = "revoked"` was directly displayed as copywriting, and English appeared on the interface
 * The word "revoked". Now press `isSelf` to distinguish yourself/other party, taken from five language resources.
 *
 * When someone else withdraws, the universal text "A message was recalled" will be displayed, and the nickname of the person who withdraws will no longer be distinguished.
 *
 * ## Display conditions of the "Re-edit" button (old project `MessageHelper.revokeMsgIsEdit`)
 *
 * ```java
 * !isReceivedMessage(data) // ① Sent by myself
 * && canRevokeEdit(message) // ② Text
 * && (elapsedRealtime() - revokeMsgTime < 2min) // ③ Within 2 minutes
 * && data.revokeMsgEdit // ④ mark bit
 * ```
 * ④ This project does not have the concept of flag bit, which is equivalent to "withdrawn" - already within this function.
 */
@Composable
internal fun RevokedRow(
    message: NIMessage,
    modifier: Modifier = Modifier,
    onReeditClick: () -> Unit = {},
) {
    val tip = if (message.isSelf) {
        stringResource(R.string.chat_revoke_tip_self)
    } else {
        stringResource(R.string.chat_revoke_tip_other)
    }

    val canReedit = message.isSelf &&
        message.content is Content.Text &&
        message.revokedAtMs > 0L &&
        SystemClock.elapsedRealtime() - message.revokedAtMs <
        ChatMetrics.Revoke.REEDIT_WINDOW_MS

    RevokedTip(
        tip = tip,
        modifier = modifier,
        // null = Do not display the button (even the element does not exist when the condition is not met)
        onReeditClick = if (canReedit) onReeditClick else null,
    )
}
