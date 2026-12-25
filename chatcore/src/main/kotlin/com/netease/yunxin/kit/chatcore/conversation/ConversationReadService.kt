/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.conversation

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.conversation.V2NIMLocalConversationService
import com.netease.yunxin.kit.chatcore.log.NIMLog
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * SDK operations related to session "read/unread".
 *
 * ## Why is there a separate class instead of MessageService?
 *
 * The responsibility of `MessageService` is the SDK call of **message** (pull history, send, withdraw).
 * Clear unread, assume that the current session operation is **session object**, and there are two lines with the message.
 * Mixing things up will keep that class growing (it's already around 800 lines).
 *
 * ## Why put chatcore
 *
 * Both `ui-chat` (chat page) and `ui-conversation` (conversation list) are used.
 * Placing it in any UI module will cause "another module to be reversely dependent on UI".
 *
 * ## ⚠️ Semantic differences between the three interfaces (stepped into pitfalls)
 *
 * | Interface | Function | Will the corner mark be cleared |
 * | --- | --- | --- |
 * | `markConversationRead(id)` | reports the **read timestamp** (multi-device sync) | **No** |
 * | `clearUnreadCountByIds([id])` | Clear **unread** (the corner mark disappears) | **Will** |
 * | `setCurrentConversation(id)` | Mark "In this conversation" | Not cleared directly, but **Subsequent new messages will not be accumulated** |
 *
 * Only adjust the first one → the corner mark does not move (I have stepped on this pitfall in history).
 * Only adjust the second one → Multi-terminal cannot see the read progress.
 * Therefore, when entering the chat page, the first two must be adjusted, and the third one must be used to receive new messages during the "stay period".
 *
 * ## Alignment with old project
 *
 * Old project `ChatBaseFragment.onCreate → prepareConversation()`:
 * First `getConversationReadTime` + `getConversationUnreadCount` (in order to count the "earliest unread"),
 * Then `clearConversationUnreadCount()` explicitly clears unread, and finally `setChattingAccount()`
 * → `ChatRepo.setCurrentConversationId()`（= `setChattingId`）。
 *
 * There is no "Earliest Unread" reminder bar for new projects, so you can skip the two previous queries and do the last two steps directly.
 */
class ConversationReadService {

    private val service: V2NIMLocalConversationService
        get() = NIMClient.getService(V2NIMLocalConversationService::class.java)

    /**
     * Called when entering the chat page: mark the conversation as read.
     *
     * Do three things in order:
     * 1. `setCurrentConversation(id)` - so that new messages arriving after ** will no longer be accumulated as unread
     * 2. `markConversationRead(id)` - Report read time (multi-terminal synchronization)
     * 3. `clearUnreadCountByIds([id])` - clear the corner mark
     *
     * ## Why set first and then clear?
     *
     * If cleared first and then set, messages arriving in the middle window will still be recorded as unread.
     * So just after clearing the corner mark, another 1 appeared.If you set it first, there will be no such window.
     *
     * ## Failure handling
     *
     * The three steps are independent of each other, and the failure of any step will not affect the other two steps:
     * - Step 1 failed → only affects "no accumulation during stay", the corner mark will still be cleared
     * - Step 2 failed → Multi-end synchronization lags behind, but the local badge will still be cleared
     * - Step 3 failed → the badge was not cleared (this is the only user-visible failure)
     *
     * So all return [Result], it is up to the caller to decide whether to prompt or not.
     *
     * @return The result of step 3 (clearing the subtitles) - the step that the user can actually see
     */
    suspend fun markConversationAsRead(conversationId: String): Result<Unit> {
        if (conversationId.isBlank()) return Result.success(Unit)

        // 1) Take over the current session: subsequent new messages will not be accumulated as unread
        setCurrentConversation(conversationId)

        // 2) Report read time: no blocking if failed (the user wants the icon to disappear, not multi-terminal progress)
        markConversationRead(conversationId)

        // 3) Clear unread readings: This is the step where "the corner mark disappears"
        return clearUnread(conversationId)
    }

    /**
     * Called when leaving the chat page: Remove the "current conversation" mark.
     *
     * ## Why it must be lifted
     *
     * `setCurrentConversation` is the **process-level** state.If it is not lifted,
     * The user has returned to the conversation list, and new messages are still not accumulated as unread——
     * The performance is "the messages received in the list do not have red dots".
     *
     * Pass an empty string (SDK documentation: empty string / null means "not in the chat interface").
     */
    fun clearCurrentConversation() {
        setCurrentConversation("")
    }

    /**
     * Only set the current session, clear and unread.
     *
     * Used for the scenario of "already in the chat page, and new messages come in":
     * Just keep taking over the status, there is no need to clear the corner mark repeatedly (there is no point in clearing it, there is no accumulation in the first place).
     */
    fun setCurrentConversation(conversationId: String) {
        val result = runCatching { service.setCurrentConversation(conversationId) }.getOrNull()
        if (result == null || !result.isSuccess) {
            // Don’t throw: This is not a critical path. If it fails, at most one more unread item will be counted.
            NIMLog.w(
                TAG,
                "setCurrentConversation($conversationId) failed: ${result?.error?.desc}",
            )
        }
    }

    /** Report read timestamp (used for multi-end read synchronization). */
    private suspend fun markConversationRead(conversationId: String) {
        val ok = withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                service.markConversationRead(
                    conversationId,
                    V2NIMSuccessCallback { cont.resume(true) },
                    V2NIMFailureCallback { error: V2NIMError? ->
                        NIMLog.w(TAG, "markConversationRead failed: ${error?.desc}")
                        cont.resume(false)
                    },
                )
            }
        }
        if (ok == null) NIMLog.w(TAG, "markConversationRead timeout: $conversationId")
    }

    /** Clear unread data (the corner mark disappears). */
    private suspend fun clearUnread(conversationId: String): Result<Unit> {
        val result = withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                service.clearUnreadCountByIds(
                    listOf(conversationId),
                    V2NIMSuccessCallback { cont.resume(Result.success(Unit)) },
                    V2NIMFailureCallback { error: V2NIMError? ->
                        cont.resume(
                            Result.failure(
                                IllegalStateException("clearUnread failed: ${error?.code} ${error?.desc}"),
                            ),
                        )
                    },
                )
            }
        }
        return result ?: Result.failure(IllegalStateException("clearUnread timeout"))
    }

    private companion object {
        const val TAG = "ConvRead"

        /**
         * timeout.
         *
         * These three operations are **local library** reading and writing (`V2NIMLocalConversationService`),
         * Normally it is milliseconds.No callback for 5 seconds indicates that the SDK status is abnormal.
         * Rather than letting the coroutine hang permanently (what the user sees is that it is stuck as soon as it enters the chat page), it is better to let go.
         */
        const val TIMEOUT_MS = 5_000L
    }
}
