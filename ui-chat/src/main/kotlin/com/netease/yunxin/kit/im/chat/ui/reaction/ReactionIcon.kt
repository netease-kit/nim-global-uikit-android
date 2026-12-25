package com.netease.yunxin.kit.im.chat.ui.reaction

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.message.UnicodeEmojiCatalog

/**
 * Render quick comment emoticons according to Unicode encoding.
 *
 * The panel directory is only responsible for providing the selection entrance for commonly used expressions; the wireId of known quick comments needs to be passed
 * The catalog is parsed into complete Unicode and then handed over to the system font for drawing. This component does not load PNG and does not press
 * Old index derived expressions. Unknown protocol records cannot be guessed here as other Unicode and should be replaced by unknown
 * projection provides dedicated placeholder rendering and original rawIndex operation entry.
 */
@Composable
fun ReactionIcon(
    index: Long,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val entry = UnicodeEmojiCatalog.byWireId(index) ?: return
    // The panel cell size is dp, and the system font scaling cannot continue to enlarge the Emoji font size.
    // Otherwise, the actual glyph of Text will exceed 26dp under large font settings, resulting in truncation and off-center.
    // Use display density to calculate sp to ensure that the visual side length of the Emoji rendered here is always size.
    val density = LocalDensity.current
    val emojiDensity = Density(density.density, fontScale = 1f)
    val fontSize = with(emojiDensity) { size.toSp() }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = entry.unicode,
            fontSize = fontSize,
            lineHeight = fontSize,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
            modifier = Modifier.wrapContentSize(unbounded = true),
        )
    }
}
