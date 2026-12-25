/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.chatcore.message.NIMessage

/**
 * A "Open large image" request.
 *
 * Carrying original [NIMessage]: "Forward" at the top of the viewer requires the complete message object
 * (Forward `MessageForwardService`, check the SDK message according to clientId,
 * Only `Content.Image` is not enough).
 */
internal data class ViewerRequest(
    val message: NIMessage,
)

/**
 * A request to "open video".
 *
 * Same as [ViewerRequest]: forwarding requires a complete message object.
 */
internal data class VideoRequest(
    val message: NIMessage,
)
