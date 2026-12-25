package com.netease.yunxin.kit.im.chat.ui.bubble

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import com.bumptech.glide.Glide
import com.netease.yunxin.kit.chatcore.message.QuotedMediaPreview
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.util.NIMFileUtils
import com.netease.yunxin.kit.im.chat.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val PREVIEW_SIZE = 32.dp
private val PREVIEW_CORNER = 4.dp

@Composable
internal fun QuotedMediaPreviewRow(
    preview: QuotedMediaPreview,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val clickModifier = if (onClick == null) Modifier else Modifier.clickableNoRipple(onClick)
    Row(
        modifier = modifier
            .wrapContentWidth(Alignment.Start)
            .then(clickModifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (preview) {
            is QuotedMediaPreview.Image -> {
                QuotedImageThumb(preview, Modifier.size(PREVIEW_SIZE))
                PreviewLabel(R.string.chat_preview_image)
            }
            is QuotedMediaPreview.Video -> {
                Box(modifier = Modifier.size(PREVIEW_SIZE)) {
                    QuotedImageThumb(preview, Modifier.fillMaxWidth().fillMaxHeight())
                    PlayMark()
                }
                PreviewLabel(R.string.chat_preview_video)
            }
            is QuotedMediaPreview.File -> {
                FileTypeIcon(
                    name = preview.name,
                    modifier = Modifier.size(PREVIEW_SIZE),
                )
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = preview.name.ifBlank { stringResource(R.string.chat_preview_file) },
                        color = NIMTheme.colors.onSurface,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (preview.size > 0L) {
                        Text(
                            text = NIMFileUtils.formatSize(preview.size),
                            color = NIMTheme.colors.onSurfaceVariant,
                            fontSize = 11.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewLabel(@androidx.annotation.StringRes resId: Int) {
    Text(
        text = stringResource(resId),
        color = NIMTheme.colors.onSurface,
        fontSize = 12.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun QuotedImageThumb(
    preview: QuotedMediaPreview.Image,
    modifier: Modifier = Modifier,
) = QuotedImageThumb(preview.path, preview.url, modifier)

@Composable
private fun QuotedImageThumb(
    preview: QuotedMediaPreview.Video,
    modifier: Modifier = Modifier,
) = QuotedImageThumb(preview.path, preview.url, modifier)

@Composable
private fun QuotedImageThumb(
    path: String,
    url: String,
    modifier: Modifier = Modifier,
) {
    val source = path.ifBlank { url }
    val context = LocalContext.current
    var bitmap by remember(source) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(source) {
        bitmap = if (source.isBlank()) null else withContext(Dispatchers.IO) {
            runCatching {
                Glide.with(context.applicationContext)
                    .asBitmap()
                    .load(source)
                    .submit(64, 64)
                    .get()
            }.getOrNull()
        }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(PREVIEW_CORNER))
            .background(NIMTheme.colors.bubbleImagePlaceholder),
        contentAlignment = Alignment.Center,
    ) {
        bitmap?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun PlayMark() {
    Canvas(modifier = Modifier.size(14.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.35f, size.height * 0.2f)
            lineTo(size.width * 0.75f, size.height * 0.5f)
            lineTo(size.width * 0.35f, size.height * 0.8f)
            close()
        }
        drawPath(path, color = Color.White)
    }
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    clickable(
        indication = null,
        interactionSource = androidx.compose.foundation.interaction.MutableInteractionSource(),
        onClick = onClick,
    )
