package com.netease.yunxin.kit.chatcore.avatar

import android.content.Context
import android.graphics.Bitmap
import com.bumptech.glide.Glide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Avatar image loader.
 *
 * Shares Glide and the same circular cropping specification with `NIMAvatar`; it can be reused by external components such as avatar selection pop-ups.
 * Avoid introducing a separate image loading implementation for each module.
 */
object NIMAvatarLoader {
    suspend fun load(
        context: Context,
        source: String,
        width: Int = 272,
        height: Int = 272,
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            Glide.with(context.applicationContext)
                .asBitmap()
                .load(source)
                .circleCrop()
                .submit(width, height)
                .get()
        }.getOrNull()
    }
}
