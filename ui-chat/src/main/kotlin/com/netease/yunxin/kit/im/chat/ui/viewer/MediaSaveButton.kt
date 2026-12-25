package com.netease.yunxin.kit.im.chat.ui.viewer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.im.chat.R

/**
 * Viewer top action button (44dp click area + 24dp icon).
 *
 * The top bar icon is dark by default #111111: Picture page (413:4849 white background) and video page (413:5097
 * The top bar icons of the design draft (white gradient top bar) are all dark (413:4865/413:5114/413:5121).
 * tint is reserved as a parameter: if there are controls stacked on the screen in the future that need to be white, they can be passed in explicitly.
 */
@Composable
internal fun MediaActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color(0xFF111111),
) {
    Box(
        modifier = modifier.size(ACTION_SIZE).clickableNoRipple(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(ICON_SIZE))
    }
}

@Composable
internal fun MediaActionButton(
    iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color(0xFF111111),
) {
    Box(
        modifier = modifier.size(ACTION_SIZE).clickableNoRipple(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(ICON_SIZE),
        )
    }
}

/** Picture/video viewer top bar sharing: left close button (Union X 13.87, design draft 413:4882/413:5100).*/
@Composable
internal fun MediaCloseButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(ACTION_SIZE).clickableNoRipple(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.nim_ic_media_close),
            contentDescription = null,
            tint = Color(0xFF111111),
            modifier = Modifier.size(CLOSE_ICON_SIZE),
        )
    }
}

/**
 * No ripple click: The button on the top bar of the viewer does not provide press feedback (the design draft does not draw ripples),
 * Ripples on full screen media can break immersion.
 */
@Composable
internal fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    this.clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick,
    )

private val ACTION_SIZE = 44.dp
private val ICON_SIZE = 24.dp

/** Turn off X icon size. Design Draft 413:4882/413:5100 Union = 13.87*/
private val CLOSE_ICON_SIZE = 13.87.dp
