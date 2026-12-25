/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.conversation.V2NIMLocalConversationService
import com.netease.yunxin.kit.chatcore.log.NIMLog

/**
 * Read the real session type from **Session object**.
 *
 * ## Why can’t we rely on news learning?
 *
 * The previous approach of `ChatViewModel` was "wait for the first message to arrive and look at its `conversationType`".
 * There is an inevitable window period:
 *
 * ```
 * Enter the group chat → Messages are still being pulled → Unknown type → Default P2P
 *                              ↑ During this period, the title bar, read judgment, and @ ability can all be clicked to chat.
 * ```
 *
 * The performance is "There was no read icon when I first entered the group chat, and it suddenly appeared after a second", or
 * "The text "read" is displayed in the group chat" (that is the semantics of single chat, the group chat should display "read by N people").
 * This type of problem only occurs occasionally during cold start and weak network conditions, and is extremely difficult to reproduce.
 *
 * The session object can be read synchronously as soon as you enter the page (local library), and there is no window period.
 *
 * ## Why use Local instead of Cloud service
 *
 * Consistent with `ConversationDataSource`: the cloud session is closed during SDK initialization
 * (`enableV2CloudConversation = false`), calling the cloud service will directly report an error.
 *
 * ## What to do when you can’t read it?
 *
 * Returns null, default value determined by the caller.**No guessing here**——
 * Guessing rules are business judgments and should not be hidden in data reading.
 */
object ConversationTypeResolver {

    private const val TAG = "ConversationTypeResolver"
    private const val LIB_TAG = "chatcore"

    private val service: V2NIMLocalConversationService
        get() = NIMClient.getService(V2NIMLocalConversationService::class.java)

    /**
     * Read session type.
     *
     * @param conversationId conversation id
     * @return true type; returns null if the session does not exist or the read fails
     */
    fun resolve(conversationId: String): ConversationType? {
        if (conversationId.isBlank()) return null
        return runCatching {
            val raw = service.getConversation(conversationId).data ?: return@runCatching null
            MessageMapper.mapConversationType(raw.type)
        }.onFailure {
            NIMLog.w(TAG, "resolve failed: ${it.message}")
        }.getOrNull()
    }
}
