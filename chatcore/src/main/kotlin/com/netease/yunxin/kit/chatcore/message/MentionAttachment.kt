/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.v2.message.V2NIMMessage
import com.netease.nimlib.sdk.v2.message.config.V2NIMMessagePushConfig
import com.netease.nimlib.sdk.v2.message.params.V2NIMSendMessageParams

/**
 * An auxiliary function that attaches @ data to the message and parameters when sending.
 *
 * ## Why it was separated from `MessageService`
 *
 * `MessageService` has more than 800 lines (send/withdraw/delete/forward/search are all in it).
 * Although @'s mounting logic only has a few dozen lines, it is **semantically independent** - it only
 * "Put [MentionPayload] into two places" and do not participate in the sending process itself.
 * Separate files not only make room for the main class, but also give this logic a clear ownership.
 *
 * ## Why are there two functions instead of one?
 *
 * The **objects** used by the two are different**, and the calling timing is also different:
 * - [attachMentionToMessage] changes the message object and must be before `sendMessage`
 * - [buildSendParams] build send parameters, which are the input parameters of `sendMessage`
 *
 * To synthesize one, you must get both message and builder in the function, which makes the coupling tighter.
 */
internal object MentionAttachment {

    /**
     * Write the @ data into `serverExtension` of the message.
     *
     * ## Why `serverExtension` instead of `localExtension`
     *
     * `localExtension` is only valid locally and will not be synchronized to the receiver.
     * @Highlighting requires the other party to be able to parse it (`MentionData.parse` reads this field),
     * So `serverExtension` must be used.
     *
     * ## Why is "merge" rather than "overwrite"
     *
     * `serverExtension` is a public field, and other content may have been written in the business.
     * Directly `setServerExtension(json)` will flush them away.
     *
     * Merging method: remove `}` at the end → add one item → replace `}`.
     * Don’t use `org.json`: it is an empty shell in the Android single test (see the description of `AitDraft.toJsonString` for details).
     * Moreover, only one layer of tiled objects is processed here, so there is no need to introduce a complete parser.
     *
     * For fields with the same name, the **new one shall prevail** - the @ just edited by the user is the current intention.
     */
    fun attachMentionToMessage(message: V2NIMMessage, payload: MentionPayload) {
        val existing = message.serverExtension.orEmpty().trim()
        val key = MentionData.EXTENSION_KEY

        val merged = if (existing.isEmpty() || existing == "{}") {
            """{"$key":${payload.aitJson}}"""
        } else {
            val body = existing.removeSuffix("}").removeSuffix(",")
            """$body,"$key":${payload.aitJson}}"""
        }
        message.setServerExtension(merged)
    }

    /**
     * Construct sending parameters, and bring @-directed push as needed.
     *
     * ## Why build TargetConfig only when @
     *
     * When not building, the SDK takes the default behavior (push to the whole group), which is exactly the desired effect of ordinary messages.
     * Passing an empty `receiverIds` may cause the server to interpret it as "do not push to anyone".
     *
     * The corresponding logic of the old project: `pushList` is not empty until `pushList = aitManager.getAitTeamMember()`
     * ——It is also set only if it has a value.
     */
    fun buildSendParams(mention: MentionPayload?): V2NIMSendMessageParams {
        val builder = V2NIMSendMessageParams.V2NIMSendMessageParamsBuilder.builder()
        if (mention != null && !mention.isEmpty) {
            // `ait_all` is a special overall reminder mark for old projects and cannot be entered as an ordinary account.
            // targetConfig.receiverIds: The SDK will verify based on ordinary accounts, causing the entire message to fail to be sent.
            // The old project uses forcePushAccountIds, which maintains the same sending parameter semantics.
            builder.withPushConfig(
                V2NIMMessagePushConfig.V2NIMMessagePushConfigBuilder.builder()
                    .withForcePush(true)
                    .withForcePushAccountIds(mention.accountIds)
                    .build(),
            )
        }
        return builder.build()
    }
}
