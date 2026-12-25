/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.forward

import com.netease.yunxin.kit.chatcore.message.MessageGrouper

/**
 * Merge forwarding details page status。
 *
 * Corresponds to old projects `ChatForwardMsgViewModel` of `messageLiveData`：
 * Download/Parsed successfully → [Loaded]；failed → [Error]；Downloading → [Loading]。
 */
sealed interface ForwardDetailState {

    /** Download/Parsing*/
    data class Loading(val progress: Int = 0) : ForwardDetailState

    /** Successfully obtained the message list（Sorted by time ascending、Grouped）*/
    data class Loaded(
        val items: List<MessageGrouper.ListItem>,
    ) : ForwardDetailState

    /** Download/parse/Verification failed（old project：Toast then exit）*/
    data object Error : ForwardDetailState
}
