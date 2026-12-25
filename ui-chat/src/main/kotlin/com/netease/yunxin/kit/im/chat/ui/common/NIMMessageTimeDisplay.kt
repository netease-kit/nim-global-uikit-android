package com.netease.yunxin.kit.im.chat.ui.common

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.netease.yunxin.kit.chatcore.i18n.LocaleController
import com.netease.yunxin.kit.chatcore.message.MessageTimeFormatter
import com.netease.yunxin.kit.im.chat.R

/**
 * Global message time display entrance。
 *
 * Three-level rules, five-language format resources and App languages are only combined here; message list, merge and forwarding details,
 * Unified calls are made for tag pages and search results to avoid display rules drifting due to self-assembly.
 */
object NIMMessageTimeDisplay {
    fun patterns(context: Context): MessageTimeFormatter.Patterns = MessageTimeFormatter.Patterns(
        formatYear = context.getString(R.string.time_format_y_m_d_h_m),
        formatOtherDay = context.getString(R.string.time_format_m_d_h_m),
    )

    fun text(context: Context, timestamp: Long, now: Long = System.currentTimeMillis()): String =
        MessageTimeFormatter.format(
            timestamp = timestamp,
            now = now,
            locale = LocaleController.currentLocale(),
            patterns = patterns(context),
        )

    @Composable
    fun text(timestamp: Long): String = text(LocalContext.current, timestamp)
}
