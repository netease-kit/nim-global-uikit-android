package com.netease.yunxin.kit.im.chat.ui.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics

/**
 * System prompt text (TIP / NOTIFICATION).
 *
 * Align old project `ChatTipsMessageViewHolder.bindData`:
 * ```java
 * messageTipText.setGravity(Gravity.CENTER);
 * setTextColor(R.color.color_999999); // #999999
 * setTextSize(12); // 12sp
 * ```
 *
 * **No bubble background** - it does not belong to any party, just a line of gray text in the center.
 * Empty content is not rendered directly (old project `baseRoot.setVisibility(GONE)`).
 *
 * ## Why separate files?
 *
 * `MessageRow.kt` is approaching the 800-line limit. This tip has nothing to do with the layout logic of the message line
 * (Does not participate in any measurement of bubbles/expressions/avatars), independent and clearer.
 */
@Composable
internal fun SystemTipText(text: String) {
    if (text.isBlank()) return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = ChatMetrics.Row.AVATAR_GAP,
                vertical = ChatMetrics.Row.SENDER_NAME_GAP,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = ChatMetrics.Row.SYSTEM_TIP_FONT_SIZE.sp,
            color = NIMTheme.colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
