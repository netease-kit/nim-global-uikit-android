/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.media

import com.netease.yunxin.kit.chatcore.message.Content

/**
 * media display aspect ratio（Message bubbles share the same rules as the viewer）。
 *
 * ## Why must we share（User 2026-12-15 Confirm）
 *
 * 「Width and height calculation mode for displaying images and videos in the viewer，Want to message with pictures and videos in messages
 * Keep the same calculation rules」——Write one copy in each place and sooner or later it will drift away（The picture bubble has changed its fallback ratio、
 * The viewer is not following），So draw it here，Message bubbles and viewers both take their values from here。
 *
 * ## Rule ontology
 *
 * - Known media width and height → Use true proportions；
 * - Picture unknown → 4:3（with [com.netease.yunxin.kit.im.chat.ui.bubble.ImageGroupBubble]
 *     single card「Unknown ratio fallback 4:3」consistent）；
 * - Video unknown → 16:9（with VideoBubble Fixed 200×112 of 16:9 consistent）。
 */
fun Content.Image.displayAspectRatio(): Float =
    if (ratio > 0f) ratio else IMAGE_FALLBACK_RATIO

/** Family rules，see [displayAspectRatio] description*/
fun Content.Video.displayAspectRatio(): Float =
    if (width > 0 && height > 0) width.toFloat() / height else VIDEO_FALLBACK_RATIO

/** Unknown image ratio and fallback：4:3（Same style as message bubble single card）*/
private const val IMAGE_FALLBACK_RATIO = 4f / 3f

/** Unknown video ratio fallback：16:9（video message bubble 200×112 Same style）*/
private const val VIDEO_FALLBACK_RATIO = 16f / 9f
