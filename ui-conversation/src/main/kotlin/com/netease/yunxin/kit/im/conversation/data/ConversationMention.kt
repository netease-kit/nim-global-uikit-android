/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.data

import com.netease.yunxin.kit.chatcore.message.MentionData
import com.netease.yunxin.kit.chatcore.message.MentionPayload

/**
 * Whether this message @ the current account (or @ everyone).
 *
 * Consistent with the old project `AitService.parseMessage`: only look at `serverExtension.yxAitMsg`
 * The structured accountId does not require text regularization; `ait_all` can also be used to remind the current account.
 */
internal fun messageMentionsAccount(serverExtension: String?, accountId: String): Boolean {
    if (accountId.isBlank()) return false
    return MentionData.parse(serverExtension).any { span ->
        span.accountId == accountId || span.accountId == MentionPayload.ACCOUNT_ALL
    }
}
