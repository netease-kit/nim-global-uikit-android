package com.netease.yunxin.kit.im.chat.ui.viewer

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.bumptech.glide.Glide
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.chat.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Full screen image viewer: Image viewport is separated from the top chrome to avoid inset/TitleBar changing image measurements.*/
@Composable
fun ImageViewer(
    image: Content.Image,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onForward: () -> Unit = {},
    onSave: (Content.Image) -> Unit = {},
) {
    BackHandler(onBack = onDismiss)
    val hostView = LocalView.current
    val colors = NIMTheme.colors
    // The initial display is raw 1x; 1/16x is just the minimum allowed gesture range.
    var scale by remember(image) { mutableFloatStateOf(1f) }
    var barsVisible by remember(image) { mutableStateOf(true) }
    val controller = remember(hostView) {
        WindowCompat.getInsetsController(
            (hostView.context as? Activity)?.window ?: return@remember null,
            hostView,
        )
    }
    val density = LocalDensity.current
    val statusBarHeight = with(density) { WindowInsets.statusBars.getTop(this).toDp() }

    SideEffect {
        (hostView.context as? Activity)?.window?.let { window ->
            val color = colors.surface.toArgb()
            window.statusBarColor = if (barsVisible) color else AndroidColor.TRANSPARENT
            window.navigationBarColor = if (barsVisible) color else AndroidColor.TRANSPARENT
        }
        controller?.let {
            val bars = WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars()
            // The system bar only follows the chrome status switch; the image viewport is always full screen and does not participate in inset rearrangement.
            if (barsVisible) it.show(bars) else it.hide(bars)
            it.systemBarsBehavior = if (barsVisible) {
                WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            } else {
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            controller?.show(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
        }
    }

    Box(modifier = modifier.fillMaxSize().background(colors.surface)) {
        ZoomableImage(
            source = image.path.ifBlank { image.url },
            scale = scale,
            onScaleChange = { next ->
                scale = next
                barsVisible = next == 1f
            },
            onToggleChrome = { barsVisible = !barsVisible },
            modifier = Modifier.fillMaxSize().zIndex(0f),
        )
        if (barsVisible) {
            Column(modifier = Modifier.fillMaxWidth().zIndex(1f)) {
                Spacer(Modifier.fillMaxWidth().height(statusBarHeight).background(colors.surface))
                ViewerTopBar(
                    onDismiss = onDismiss,
                    onForward = onForward,
                    onSave = { onSave(image) },
                )
            }
        }
    }
}

@Composable
private fun ViewerTopBar(
    onDismiss: () -> Unit,
    onForward: () -> Unit,
    onSave: () -> Unit,
) {
    val m = com.netease.yunxin.kit.im.chat.ui.ChatMetrics.ViewerTopBar
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(m.HEIGHT)
            .background(NIMTheme.colors.surface)
            .padding(horizontal = m.PADDING_H, vertical = m.PADDING_V),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MediaCloseButton(onClick = onDismiss)
        Row(horizontalArrangement = Arrangement.spacedBy(m.ACTION_GAP)) {
            MediaActionButton(iconRes = R.drawable.nim_ic_media_share, contentDescription = stringResource(R.string.chat_action_forward), onClick = onForward)
            MediaActionButton(iconRes = R.drawable.nim_ic_media_download, contentDescription = stringResource(R.string.chat_image_save), onClick = onSave)
        }
    }
}

@Composable
private fun ZoomableImage(
    source: String,
    scale: Float,
    onScaleChange: (Float) -> Unit,
    onToggleChrome: () -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    var bitmap by remember(source) { mutableStateOf<Bitmap?>(null) }
    var loading by remember(source) { mutableStateOf(true) }
    var retryKey by remember(source) { mutableIntStateOf(0) }
    var offset by remember(source) { mutableStateOf(Offset.Zero) }
    val currentScale by rememberUpdatedState(scale)

    LaunchedEffect(source, retryKey) {
        loading = true
        bitmap = if (source.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching { Glide.with(context.applicationContext).asBitmap().load(source).submit().get() }.getOrNull()
            }
        }
        loading = false
    }

    Box(
        modifier = modifier
            .pointerInput(source) { detectTapGestures(onTap = { onToggleChrome() }) }
            .pointerInput(source) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val next = (currentScale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)
                    onScaleChange(next)
                    offset = clampOffset(offset + pan, next, size.width, size.height)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        when {
            loading -> CircularProgressIndicator(color = NIMTheme.colors.onSurface)
            bitmap != null -> Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().graphicsLayer(
                    scaleX = currentScale,
                    scaleY = currentScale,
                    translationX = offset.x,
                    translationY = offset.y,
                ),
            )
            else -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.chat_image_load_failed), color = NIMTheme.colors.onSurface, fontSize = 14.sp)
                TextButton(onClick = { retryKey++ }) { Text(stringResource(R.string.chat_media_retry)) }
            }
        }
    }
}

private fun clampOffset(offset: Offset, scale: Float, width: Int, height: Int): Offset {
    val extraX = (width * (scale - 1f) / 2f).coerceAtLeast(0f)
    val extraY = (height * (scale - 1f) / 2f).coerceAtLeast(0f)
    return Offset(offset.x.coerceIn(-extraX, extraX), offset.y.coerceIn(-extraY, extraY))
}

private const val MIN_SCALE = 1f / 16f
private const val MAX_SCALE = 16f
