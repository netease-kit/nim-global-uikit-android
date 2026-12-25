/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.bubble

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.material3.Text
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bumptech.glide.Glide
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier

/**
 * Vertical picture group.
 *
 * ## Format source
 *
 * ✅ Design draft "Screen 02" `b-vstack`:
 *
 * ```
 * Group width 200, card radius 20, card spacing 8
 * ┌──────────┐ ← v1 150
 * ├──────────┤ ← gap 8
 * │ │ v2 150
 * ├──────────┤ ← gap 8
 * │ │ v3 219
 * └──────────┘
 *          Total 535
 * ```
 *
 * ## Why the 3rd picture is 219 instead of 150
 *
 * The third picture in the design draft is an **uncropped vertical picture** (original picture 199×296, container height 219,
 * Part of the bottom is cut off). The first two are horizontal compositions with the horizontal image cropped to a height of 150 feet.
 *
 * So this height reflects the intention of "retaining more vertical information in the last picture".
 * Not a clerical error. I calculated it according to `Group Height - First Two - Spacing` to ensure that the whole is exactly 535.
 *
 * ## Processing with different number of sheets
 *
 * | Number of sheets | Layout |
 * |---|---|
 * | 1 | According to the original image proportion, no cropping, upper limit [ChatMetrics.Media.MAX_HEIGHT] |
 * | 2 | 150 each, spacing 8 |
 * | 3 | 150 / 150 / 219 |
 * | ≥4 | Only draw the first 3 pictures, the remaining number will be displayed in the lower right corner of the third picture |
 *
 * ⚠️ Only 3 drawings of the design draft were made. 1 picture, 2 pictures, ≥4 pictures is **my inference**:
 * It is common sense not to crop one picture (there is no need to crop a single picture), and the two pictures are of equal height and symmetry.
 * It is a common practice for IM to use "+N" for ≥4 cards.
 *
 * @param images All pictures in the group, in ascending order by time
 */
@Composable
fun ImageGroupBubble(
    images: List<Content.Image>,
    modifier: Modifier = Modifier,
    /** Click on a certain picture to view the picture; the parameter is the subscript of this picture in [images]*/
    onImageClick: (index: Int) -> Unit = {},
    /**
     * Long press is recognized by the picture card itself to avoid competition with outer message gestures.
     *
     * The parameter is the ** subscript in [images] of the image that is long pressed - only the long press pop-up window is displayed
     * The one that is long-pressed will no longer put the entire group into the pop-up window (user 2026-12-17).
     */
    onLongPress: (index: Int) -> Unit = {},
) {
    val shown = images.take(MAX_VISIBLE)
    val corner = ChatMetrics.Media.CARD_CORNER

    // Thumbnails are arranged vertically, without stacking.
    //
    // When stacking "three pictures of the same picture", no difference in the number of pictures can be seen, and the suppressed picture cannot be clicked by the user;
    // Each picture in the vertical arrangement is complete and clickable, and the "+N" corner mark can also express "there are a few more pictures."
    Column(
        modifier = modifier.width(ChatMetrics.Media.GROUP_WIDTH),
        verticalArrangement = Arrangement.spacedBy(ChatMetrics.Media.CARD_GAP),
    ) {
        shown.forEachIndexed { index, image ->
            ImageCard(
                image = image,
                height = cardHeight(index = index, count = shown.size, image = image),
                corner = corner,
                // The number of remaining pictures is marked only on the last one.
                moreCount = if (index == shown.lastIndex) images.size - shown.size else 0,
                onClick = { onImageClick(index) },
                onLongPress = { onLongPress(index) },
            )
        }
    }
}

/**
 * Up to several thumbnails can be displayed at the same time. The 4th picture is replaced by the "+N" corner mark.
 *
 * Why is it 3: There are only 3 drawings in the design draft, and the 3 drawings 150+150+219 have filled the viewing area of the screen.
 * Any more and a single message will take up the entire screen.
 */
private const val MAX_VISIBLE = 3

/**
 * The height of each card.
 *
 * The order here cannot be messed up: the height rules of the three formats of 1 sheet, 2 sheets, and 3 sheets are completely different.
 * Written in an expression would make the rule "when there are 3 cards, the 3rd card is 219" difficult to read.
 */
private fun cardHeight(index: Int, count: Int, image: Content.Image): Dp = when {
    // Single image: According to the proportion of the original image, the upper limit is MAX_HEIGHT, no cropping
    count == 1 -> {
        val ratio = image.ratio
        if (ratio > 0f) {
            val natural = ChatMetrics.Media.GROUP_WIDTH / ratio
            if (natural > ChatMetrics.Media.MAX_HEIGHT) ChatMetrics.Media.MAX_HEIGHT else natural
        } else {
            // Unknown ratio (SDK does not provide width and height): fall back to 4:3
            ChatMetrics.Media.GROUP_WIDTH * 0.75f
        }
    }

    // 2 pictures: equal height
    count == 2 -> ChatMetrics.Media.FIRST_CARD_HEIGHT

    // 3 pictures: the last one is higher
    index == 2 -> ChatMetrics.Media.LAST_CARD_HEIGHT

    else -> ChatMetrics.Media.FIRST_CARD_HEIGHT
}

/**
 * Single picture card.
 *
 * ## Why do the placeholder blocks have the same size as the real image?
 *
 * The placeholder block is fixed at `width × height`. After the image is loaded, the **size remains unchanged**, but the content changes from
 * The gray block turns into a picture. Otherwise, the height of the entire row will jump the moment the loading is completed, and the list will shake.
 *
 * ## Why must the override size be passed?
 *
 * The design is 200dp wide, which is 700px on a 3.5x screen. If decoding according to the original image size,
 * A 4000×3000 photo will occupy 48MB of memory, and several consecutive photos will cause OOM.
 * So when decoding, it is reduced to the display size × 2 (leaving a little margin for high-density screens).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ImageCard(
    image: Content.Image,
    height: Dp,
    corner: Dp,
    moreCount: Int,
    onClick: () -> Unit,
    onLongPress: () -> Unit = {},
) {
    val context = LocalContext.current
    val width = ChatMetrics.Media.GROUP_WIDTH

    // Source priority local path: The picture I just posted has not been uploaded yet, and the URL is empty.
    val source = image.path.ifBlank { image.url }

    var bitmap by remember(source, width, height) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(source, width, height) {
        if (source.isBlank()) return@LaunchedEffect
        bitmap = loadScaled(context.applicationContext, source, width, height)
    }

    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(corner))
            .background(NIMTheme.colors.bubbleImagePlaceholder)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongPress,
                indication = null,
                interactionSource = MutableInteractionSource(),
            ),
    ) {
        bitmap?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
                // All pictures in the group should be cropped and filled - this is how the design draft is done (`object-fit: cover`)
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(height),
            )
        }

        if (moreCount > 0) {
            MoreBadge(
                count = moreCount,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }
    }
}

/**
 * "N more" corner mark.
 *
 * ⚠️ The corresponding design draft is `b-expand` (79×32, rounded corners 20,
 * `#F3F3F3` Bottom, 14sp). The same visual language is used here,
 * However, the lower right corner of the image requires a lighter background color to be seen clearly, so white text on a translucent black background is used.
 *
 * There is no example of "vertical grouping with corner marks" in the design draft, and the style is an inference.
 */
@Composable
private fun MoreBadge(count: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(12.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(NIMTheme.colors.scrim)
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Text(
            text = "+$count",
            fontSize = 14.sp,
            color = NIMTheme.colors.surface,
        )
    }
}

/**
 * Decode pictures according to display size.
 *
 * Returns null on failure - **Silent fallback to the placeholder** without popping up the error.
 * Failure to load images should not interrupt users from viewing chat history.
 */
private suspend fun loadScaled(
    appContext: Context,
    source: String,
    width: Dp,
    height: Dp,
): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val density = appContext.resources.displayMetrics.density
        // ×2 leaves a margin for high-density screens without decoding the original image.
        val px = (width.value * density).toInt() * 2
        val py = (height.value * density).toInt() * 2
        Glide.with(appContext)
            .asBitmap()
            .load(source)
            .submit(px, py)
            .get()
    }.getOrNull()
}
