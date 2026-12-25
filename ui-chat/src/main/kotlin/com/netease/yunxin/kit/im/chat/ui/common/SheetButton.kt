package com.netease.yunxin.kit.im.chat.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme

/**
 * Action buttons in the bottom pop-up window: solid for the primary button and stroked for the secondary button.
 *
 * ## Why draw common?
 *
 * Originally a private function in `TeamInfoEditSheet`. Withdraw confirmation popup
 * (`RevokeConfirmSheet`) also needs to use the same set of buttons. Copying a copy will cause
 * The rounded corners/heights/colors of the two pop-up windows have evolved independently, and the visuals are gradually inconsistent.
 *
 * ## ⚠️ No need for `Surface(onClick = ...)`
 *
 * The node it generates `clickable=false` is measured on a real machine and cannot be clicked (it does not respond even if enabled is true).
 * Use `Box + Modifier.clickable` instead, the semantics are directly hung on the node, and the click is reliable.
 *
 * @param filled true = primary button (main color solid); false = secondary button (light bottom stroke)
 */
@Composable
internal fun SheetButton(
    text: String,
    filled: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val bg = if (filled && enabled) NIMTheme.colors.primary else NIMTheme.colors.surfaceVariant
    val fg = if (filled && enabled) NIMTheme.colors.onPrimary else NIMTheme.colors.onSurface

    Box(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(bg)
            .then(
                if (enabled) Modifier.clickable(onClick = onClick) else Modifier,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = fg,
        )
    }
}
