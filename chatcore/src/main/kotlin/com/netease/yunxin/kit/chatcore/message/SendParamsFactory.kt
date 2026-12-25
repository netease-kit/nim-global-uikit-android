/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.v2.message.config.V2NIMMessageConfig
import com.netease.nimlib.sdk.v2.message.params.V2NIMSendMessageParams

/**
 * Construct send parameters (single outlet for send configuration).
 *
 * ## Why it was separated from `MessageService`
 *
 * `MessageService` has about 800 lines (send/withdraw/delete/forward/search all in it),
 * And "What does the sending parameter look like" is an **independent responsibility**: it does not participate in the sending process.
 * Just decide "what abilities this message brings".There is another benefit to putting it here:
 * All entries that need to be sent (ordinary messages, forwarding, resending) can reuse the same configuration.
 * There will be no "forgot to enable a certain ability on a certain path".
 *
 * ## Read receipts must be explicitly turned on
 *
 * SDK's `messageConfig.readReceiptEnabled` **default false**.
 * If not open:
 *
 * 1. If someone else reads my message, the server will not accumulate the number of people who have read it → My badge will always be 0
 * 2. When I read other people’s messages, `ReadReceiptService.sendTeamReceipts`
 *    `isReadReceiptEnabled` conditions cannot be met → **Never report**
 * 3. The old project UI also has `!isReadReceiptEnabled() → not displayed` judgment
 *
 * The superposition of the three = "You can't see the read or unread messages in the group chat at all".
 * This is the phenomenon reported by user 2026-12-14.
 *
 * Align old project `MessageCreator.createSendMessageParam:134-136`:
 * `configBuilder.withReadReceiptEnabled(showRead)`, `showRead` are true by default.
 */
internal object SendParamsFactory {

    /**
     * @param mention @ data; if not empty, with directional push configuration
     * @param readReceiptEnabled Whether to enable read receipts.Default true
     *   (Align the default value of `showRead` in the old project; the new project does not switch, it is always true)
     */
    fun build(
        mention: MentionPayload?,
        readReceiptEnabled: Boolean = true,
    ): V2NIMSendMessageParams {
        // First take the parameter of @, and then add messageConfig based on it.
        //
        // ⚠️ You cannot "create new params": then `targetConfig` will be gone.
        // The performance is "@ someone but the other party did not receive the targeted push".
        val mentionParams = MentionAttachment.buildSendParams(mention)

        val builder = V2NIMSendMessageParams.V2NIMSendMessageParamsBuilder.builder()
        builder.withMessageConfig(
            V2NIMMessageConfig.V2NIMMessageConfigBuilder.builder()
                .withReadReceiptEnabled(readReceiptEnabled)
                .build(),
        )
        mentionParams.pushConfig?.let { builder.withPushConfig(it) }
        return builder.build()
    }
}
