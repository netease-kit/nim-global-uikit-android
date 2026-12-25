/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.v2.message.V2NIMMessage

/**
 * Parse the "replyed SDK message" into [QuotedMessage] that can be used directly by the UI.
 *
 * This class is only responsible for pure conversion and is not responsible for querying the original message.The original message is cached by the caller first
 * Prioritize, prepare a batch query after the cache is missing, and then pass in [resolve].This won't happen
 * In a page of messages, the local database is called one by one for each reply.
 */
class QuoteResolver {

    /**
     * Construct a reference block based on the obtained original message.
     *
     * @param raw SDK original object of reply message, used to read threadReply target id
     * @param origin The referenced original message; empty means the original message is no longer in the local library
     * @param conversationType conversation type, determines whether to check the group nickname
     */
    fun resolve(
        raw: V2NIMMessage,
        origin: V2NIMMessage?,
        conversationType: ConversationType,
    ): QuotedMessage? {
        val clientId = raw.threadReply?.messageClientId.orEmpty()
        if (clientId.isBlank()) return null
        return resolve(
            clientId = clientId,
            origin = origin,
            conversationId = raw.conversationId.orEmpty(),
            conversationType = conversationType,
        )
    }

    /** Construct a reference block based on the obtained SDK original message, without executing any query. */
    fun resolve(
        clientId: String,
        origin: V2NIMMessage?,
        conversationId: String,
        conversationType: ConversationType,
    ): QuotedMessage {
        if (origin == null) return QuotedMessage.deleted(clientId)

        val mapped = MessageMapper.map(
            raw = origin,
            selfAccountId = "",
            conversationType = conversationType,
        )
        return quotedMessage(
            clientId = clientId,
            conversationId = conversationId,
            conversationType = conversationType,
            senderId = origin.senderId.orEmpty(),
            content = mapped.content,
        )
    }

    /**
     * Construct a reference block based on the mapped original message.The cache is used when only retaining domain models to avoid references
     * Display the original SDK message again.
     */
    fun resolve(
        clientId: String,
        origin: NIMessage?,
        conversationId: String,
        conversationType: ConversationType,
    ): QuotedMessage? {
        if (clientId.isBlank()) return null
        if (origin == null) return QuotedMessage.deleted(clientId)
        return quotedMessage(
            clientId = clientId,
            conversationId = conversationId,
            conversationType = conversationType,
            senderId = origin.senderId,
            content = origin.content,
        )
    }

    private fun quotedMessage(
        clientId: String,
        conversationId: String,
        conversationType: ConversationType,
        senderId: String,
        content: Content,
    ): QuotedMessage = QuotedMessage(
        clientId = clientId,
        senderName = SenderResolver.displayNameOf(
            accountId = senderId,
            teamId = SenderResolver.teamIdOf(conversationId, conversationType),
        ),
        summary = plainTextOf(content),
        summaryKind = summaryKindOf(content),
        fileName = (content as? Content.File)?.name.orEmpty(),
        preview = quotedMediaPreviewOf(content),
    )
}

private fun quotedMediaPreviewOf(content: Content): QuotedMediaPreview? = when (content) {
    is Content.Image -> QuotedMediaPreview.Image(content.url, content.path, content.width, content.height)
    is Content.Video -> QuotedMediaPreview.Video(content.url, content.path, content.width, content.height)
    is Content.File -> QuotedMediaPreview.File(content.url, content.path, content.name, content.size)
    else -> null
}
