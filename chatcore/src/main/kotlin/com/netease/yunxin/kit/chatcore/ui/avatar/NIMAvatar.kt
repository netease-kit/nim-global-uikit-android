/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.ui.avatar

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.bumptech.glide.Glide
import com.netease.yunxin.kit.chatcore.avatar.AvatarPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier

/** Avatar decoding target size (px upper limit to prevent the entire original image from entering the memory; 44dp@3.5x ≈ 154px) */
private const val AVATAR_PX = 192

/**
 * Globally unified round avatar.**Conversation lists, address books, group members, and personal information all use it**.
 *
 * ## Why it must be "the only global implementation"
 *
 * An avatar is a visual identifier of the same person.If you write one set for each place, the same person will appear in the conversation list in blue,
 * The address book is purple - users will think there are two people.So the underlying color palette [AvatarPalette]
 * And all rendering details here are only allowed to have one source.
 *
 * ## Three forms
 *
 * | Situation | Performance |
 * |---|---|
 * | With URL | Glide loads a circular image; displays text color blocks during the first load; when the URL is updated, the old image is retained until the new image is decoded |
 * | No URL | Text color block (old engineering strategy: last 2 characters + color from seven-color wheel) |
 * | Loading failed | Silently roll back the text color block without popping up errors |
 *
 * ## Usage
 *
 * ```kotlin
 * // Session list: pass targetId to get color
 * NIMAvatar(source = NIMAvatarSource.Conversation(item.avatarUrl, targetId, item.title))
 *
 * // Just a color block with a certain color (such as address book members)
 * NIMAvatar(url = "", name = "Zhang San", colorKey = "account_123")
 * ```
 *
 * @param url avatar address, empty string means no avatar
 * @param name display name; if there is no avatar, take the last 2 characters as placeholders
 * @param colorKey takes the color seed and passes the id of "the same object will never change" (targetId / accountId / teamId)
 * @param modifier Size and other external modifications
 * @param size diameter
 * @param backgroundOverride overrides automatic color selection (rarely used; only when the host has brand color requirements)
 */
@Composable
fun NIMAvatar(
    url: String,
    name: String,
    colorKey: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    backgroundOverride: Color? = null,
    /**
     * Placeholder text font size override.
     *
     * Default null = scale proportionally to diameter (`size × 0.32`), suitable for large sizes such as 44 / 56 / 80.
     *
     * But **small sizes cannot be used in equal proportions**: the avatar in the chat message line is only 24dp.
     * The ratio is calculated to be 7.7sp, which is two steps smaller than the 10sp required in the design draft, and the letters are mushy.
     *
     * Design draft screen 31 clearly gives a 24dp avatar with 10px text (ratio 0.42),
     * It’s not the same ratio as 44dp with 14sp (ratio 0.32)——
     * Explain that the design draft has made separate adjustments to the small size and cannot be covered by a formula.
     */
    textSize: TextUnit? = null,
) {
    val background = backgroundOverride ?: Color(AvatarPalette.colorFor(colorKey))
    val placeholder = avatarPlaceholderText(name)

    if (url.isBlank()) {
        AvatarBlock(
            text = placeholder,
            background = background,
            size = size,
            modifier = modifier,
            textSize = textSize,
        )
        return
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        // Placeholder layer: Display text before the picture comes to avoid a blank space
        AvatarText(text = placeholder, size = size, textSize = textSize)
        GlideAvatar(url = url, colorKey = colorKey, modifier = Modifier.fillMaxSize())
    }
}

/**
 * Solid color block without avatar.
 *
 * Expose alone, for use in scenarios with "only color and no name" (such as system notifications and group avatars).
 */
@Composable
fun AvatarBlock(
    text: String,
    background: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    /** Font size override, see [NIMAvatar]'s `textSize` */
    textSize: TextUnit? = null,
) {
    Box(
        modifier = modifier
            .size(size)
            .background(background, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        AvatarText(text = text, size = size, textSize = textSize)
    }
}

/**
 * Avatar placeholder text: Take the **last** 2 characters of the name.
 *
 * ## Why take the end instead of the beginning?
 *
 * Consistent with the old project `ContactAvatarView.loadTvAvatar` (`name.substring(name.length - 2)`).
 *
 * Negative example: Chinese names starting with "Zhang", "Li" and "Wang" will be repeated in a screen, and the distinction will be lost;
 * The ending usually falls on the person's "name" ("Zhang Wei" → "Zhang Wei", "Li Xiaoming" → "Xiao Ming"),
 * Discrimination is significantly higher.
 *
 * The English name is the same: "Noah Wilson" → "on" although it doesn't look good, but this is the established behavior of **old projects**,
 * Changing it will change the text on the avatars of all old users, and the benefits are not worth it.
 */
fun avatarPlaceholderText(name: String): String {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return "?"
    return if (trimmed.length <= AVATAR_NAME_LEN) {
        trimmed
    } else {
        trimmed.substring(trimmed.length - AVATAR_NAME_LEN)
    }
}

/** Consistent with the old project `ContactAvatarView.AVATAR_NAME_LEN` */
private const val AVATAR_NAME_LEN = 2

/**
 * Placeholder text on the avatar.
 *
 * The font size is scaled proportionally to the diameter: fixed 14sp is just right on the 44dp avatar, but
 * The profile picture of 56dp and call history of 36dp will be obviously larger/smaller.
 */
@Composable
private fun AvatarText(text: String, size: Dp, textSize: TextUnit? = null) {
    Text(
        text = text,
        // If there is coverage, use the coverage value; otherwise, 44dp → 14sp is the benchmark (old project look and feel)
        fontSize = textSize ?: (size.value * 0.32f).sp,
        fontWeight = FontWeight.SemiBold,
        color = Color.White,
        maxLines = 1,
    )
}

/**
 * Use Glide to load the round avatar.
 *
 * Why use Glide instead of Coil: Glide already exists in the project (the same model as the old project conversationkit-ui).
 * Introducing another Coil will create an additional memory cache and thread pool, and the benefits are not worth it.
 *
 * ## Pitfalls that have been stepped on (both of them have been encountered in actual testing, don’t change them back)
 *
 * 1. **Hang `BitmapImageViewTarget` and cannot receive callback**
 *    There is no real ImageView involved in the layout, and the target is not in the view tree.
 *    `onResourceReady` / `onLoadFailed` are not triggered, and the picture will never be displayed.
 *    It is more reliable to use `submit()` to get Future directly.
 *
 * 2. **`future.get()` must run in the IO thread**
 *    `LaunchedEffect` defaults to Main scheduler, direct get() will throw
 *    `You must call this method on a background thread`，
 *    The performance is "Requests were sent but none were successful."
 *
 * - `remember(colorKey)` + `LaunchedEffect(url)`: Keep the old image when the URL of the same entity changes.
 *   Replace the new image after decoding is completed; reset immediately when changing to another entity (colorKey changes) to avoid cross-faces
 * - Use Application context to prevent the callback from blowing up after the Activity is destroyed
 * - `submit(w, h)` limits the decoding size, do not put the entire original image into the memory
 */
@Composable
private fun GlideAvatar(url: String, colorKey: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember(colorKey) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(url) {
        // ⚠️ `future.get()` is a **blocking** call and must be executed on the IO thread.
        // Previously, calling it directly in LaunchedEffect (default Main scheduler) would throw
        // `You must call this method on a background thread`——In actual testing, all 8 avatars failed to load.
        val bmp = withContext(Dispatchers.IO) {
            runCatching {
                Glide.with(context.applicationContext)
                    .asBitmap()
                    .load(url)
                    .circleCrop()
                    // Shrink to the actual pixel size of the avatar, do not put the entire original image into memory
                    .submit(AVATAR_PX, AVATAR_PX)
                    .get()
            }.getOrNull()
        }

        // If it fails, keep the text placeholder and avoid errors - avatar loading failure should not interrupt the user.
        bitmap = bmp
    }

    bitmap?.let {
        Image(
            bitmap = it.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    }
}
