/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * An in-memory message table for session messages.
 *
 * ## Why is it needed?
 *
 * The chat page must respond to changes from 5 sources at the same time: history loading, new message push, sending success,
 * Withdraw notification and progress callback.If each changes the UI state directly, it is easy to overwrite each other.
 *
 * This store maintains "what messages currently exist in each session" in a unified way.
 * The UI only subscribes to one `StateFlow`, no matter how many sources there are, there will be no fight.
 *
 * ## Why divide the table by conversationId
 *
 * `MessageStore` is a singleton (live across pages).If there is only one list,
 * When switching from session A to session B, A's message will first appear on B's page (flash once).
 * After the tables are divided, switching sessions is just a matter of changing tables.
 *
 * ## Thread safety
 *
 * All writes are done within `synchronized(lock)`.
 * Reason: SDK callback may be in any thread (network thread, main thread),
 * The "read-modify-write" of `MutableStateFlow.value = ` is not an atomic operation.
 * Not locking will cause messages to be lost during high-concurrency push - this kind of bug is extremely difficult to reproduce.
 */
class MessageStore {

    private val lock = Any()

    /** conversationId → message list (time ascending order) */
    private val tables = HashMap<String, MutableStateFlow<List<NIMessage>>>()

    /** Whether each session has an earlier history (whether "load more" can still be triggered) */
    private val hasMoreMap = HashMap<String, Boolean>()

    /**
     * Subscribe to messages from a conversation.
     *
     * When there is no message, an empty list of Flow (instead of null) is returned, and the UI does not need to check for null.
     */
    fun observe(conversationId: String): StateFlow<List<NIMessage>> =
        synchronized(lock) { tableOf(conversationId).asStateFlow() }

    /** Current cached snapshot, non-responsive read */
    fun snapshot(conversationId: String): List<NIMessage> =
        synchronized(lock) { tables[conversationId]?.value.orEmpty() }

    /** Is there more history.Default is true (not pulled yet) */
    fun hasMore(conversationId: String): Boolean =
        synchronized(lock) { hasMoreMap[conversationId] ?: true }

    fun setHasMore(conversationId: String, hasMore: Boolean) {
        synchronized(lock) { hasMoreMap[conversationId] = hasMore }
    }

    /**
     * Merge a batch of messages (use it for historical loading and new message push).
     *
     * ## Deduplication and overwriting rules
     *
     * | Situation | Processing |
     * | --- | --- |
     * | The serverId is the same | Overwrite with the new one (status/content may have changed) |
     * | The serverId is empty and the clientId is the same | Overwrite with new one (progress update) |
     * | Old serverId is missing, new serverId is the same, clientId is the same | **Replacement** (the moment the transmission is successful) |
     * | Rest | Insert |
     *
     * "Replacement" is the key: when the sending is successful, the SDK will give a new object with serverId.
     * If you press "Insert", two identical messages will appear in the list.
     *
     * ## ⚠️ "Non-null first" rule for reference fields (2026-12-15 patch)
     *
     * `replyToId` / `quoted` are **asynchronous completion** fields:
     * - threadReply is established asynchronously by the server, and the callback time of each SDK is inconsistent;
     * - `sendText` first uses the local `quoted` to store it in the database, and then
     *   `onSendMessage` event stub (`MessageEventBridge.toStub`)
     *   **Without reference**——If you press normal overwriting, the empty reference will flush out the newly placed reference.
     *   The performance is "the reference block disappears after the reply message is sent" (the root cause of the third rework).
     *
     * Therefore, when overwriting, the reference field takes "the one that is not empty between the old and new":
     * The old one does not exist, the new one does → use the new one; the old one exists → keep it (replace it only when the new value is not empty).
     */
    fun merge(conversationId: String, incoming: List<NIMessage>) {
        if (incoming.isEmpty()) return
        synchronized(lock) {
            val table = tableOf(conversationId)
            val current = table.value.toMutableList()

            incoming.forEach { message ->
                val index = indexOfSameMessage(current, message)
                if (index >= 0) {
                    // The same item already exists (successfully sent/progress updated/repeated push) → overwritten and the position remains unchanged.
                    // References are asynchronous completion fields: it is not allowed to flush existing references with null values (see method comments).
                    current[index] = mergeReplyFields(current[index], message)
                } else {
                    current.add(message)
                }
            }

            table.value = current.sortedWith(MESSAGE_ORDER)
        }
    }

    /**
     * Merge reference fields when overwriting the same message: one of the new and old fields is either empty or retained.
     *
     * Only these two fields are processed - the remaining fields (status/progress/text) are still subject to the **new value**:
     * They are synchronized fields, new data must be more true.The reference field is special in "I don't know who is the real one, old or new"
     * (threadReply may not have been established yet), so take the "union of known information".
     */
    private fun mergeReplyFields(old: NIMessage, new: NIMessage): NIMessage {
        if (old.quoted == new.quoted && old.replyToId == new.replyToId) return new
        return new.copy(
            replyToId = new.replyToId.ifBlank { old.replyToId },
            quoted = new.quoted ?: old.quoted,
        )
    }

    /**
     * Insert a local "temporary message" (I just clicked send and the SDK has not responded yet).
     *
     * The difference from [merge]: the temporary message must not exist and is inserted directly.
     * Use clientId as the basis for deduplication to prevent repeated insertion of the same item.
     */
    fun insertLocal(conversationId: String, message: NIMessage) {
        synchronized(lock) {
            val table = tableOf(conversationId)
            val current = table.value
            if (current.none { it.messageClientId == message.messageClientId }) {
                table.value = (current + message).sortedWith(MESSAGE_ORDER)
            }
        }
    }

    /**
     * Successfully sent: replace the local temporary message with the server message.
     *
     * ## Why not use [merge]
     *
     * The serverId of temporary messages is an empty string, and the serverId of server-side messages.
     * `merge` will be processed as "the two are not the same" → insert a new one, resulting in two items appearing in the list.
     *
     * So here press **clientId** to locate and replace in place, **keep the position unchanged**
     * (After replacement, createTime becomes the server time, which may change slightly. Rearrangement will cause the message to "jump").
     */
    fun replaceLocal(conversationId: String, clientId: String, sent: NIMessage) {
        synchronized(lock) {
            val table = tableOf(conversationId)
            val current = table.value.toMutableList()
            val index = current.indexOfFirst { it.messageClientId == clientId }
            if (index < 0) {
                // This article does not exist locally (for example, it will be reissued after the app is restarted) → When ordinary messages are merged
                current.add(sent)
            } else {
                current[index] = sent
            }
            table.value = current.sortedWith(MESSAGE_ORDER)
        }
    }

    /**
     * Update status and progress (Sending → Success/Failure, attachment upload percentage).
     *
     * Use clientId to locate, because the serverId has not been obtained when **failed to resend**.
     */
    fun updateStatus(
        conversationId: String,
        clientId: String,
        status: MessageStatus,
        progress: Int,
    ) {
        synchronized(lock) {
            val table = tableOf(conversationId)
            val current = table.value
            val index = current.indexOfFirst { it.messageClientId == clientId }
            if (index >= 0) {
                val old = current[index]
                if (old.status != status || old.progress != progress) {
                    val updated = current.toMutableList()
                    updated[index] = old.copy(status = status, progress = progress)
                    table.value = updated
                }
            }
        }
    }

    /**
     * Withdrawn: Mark as withdrawn.
     *
     * ## 2026-12-10 Correction
     *
     * The old implementation only wrote `revokedTip`, and `isRevoked` was judged by `tip.isNotEmpty()`.
     * When someone else withdraws, tip passes an empty string → judged as false → **The interface has not changed at all**.
     *
     * Now explicitly write `revoked = true`, tip only as optional additional information (the withdrawer's nickname).
     *
     * ## Why is the timestamp passed by the caller?
     *
     * `chatcore` does not depend on android API (module boundary rules) and cannot be obtained
     * `SystemClock.elapsedRealtime()`.Passed in from the UI layer, in line with "chatcore does not touch Context/R/android".
     *
     * @param tip Nickname of the withdrawer (for group chat); just pass empty string in single chat
     * @param revokedAtMs Revocation time (`SystemClock.elapsedRealtime()`).
     *   Passing 0 means "do not record time" - at this time, the "Re-edit" button will never be displayed (strict judgment).
     */
    fun markRevoked(
        conversationId: String,
        clientId: String,
        tip: String = "",
        revokedAtMs: Long = 0L,
    ) {
        synchronized(lock) {
            val table = tableOf(conversationId)
            val current = table.value
            val index = current.indexOfFirst { it.messageClientId == clientId }
            if (index >= 0) {
                val updated = current.toMutableList()
                updated[index] = current[index].copy(
                    revoked = true,
                    revokedTip = tip,
                    revokedAtMs = revokedAtMs,
                )
                table.value = updated
            }
        }
    }

    /**
     * Mark/Unmark a message.
     *
     * Only change [NIMessage.isMarked] of the local image, **do not initiate network requests**——
     * ViewModel is responsible for SDK calls, and the UI will be updated only after success.
     * In this way, the list will not display "marked" and then roll back when the request fails.
     */
    fun setMarked(conversationId: String, clientId: String, marked: Boolean) {
        synchronized(lock) {
            val table = tableOf(conversationId)
            val current = table.value
            val index = current.indexOfFirst { it.messageClientId == clientId }
            if (index >= 0 && current[index].isMarked != marked) {
                val updated = current.toMutableList()
                updated[index] = current[index].copy(isMarked = marked)
                table.value = updated
            }
        }
    }

    /**
     * Use the Mark set returned by the server to **fully align** the local image.
     *
     * ## Why is it needed (instead of looping [setMarked])
     *
     * [setMarked] can only "set true" or "set false" for a single item and cannot be expressed.
     * "The server said that only these 3 items are Mark, and the rest are not."
     *
     * When entering a session, pull the server Mark list once, and you must also clear out the local true values:
     * Mark has been canceled on other terminals, but the local mirror still retains true, looping `setMarked(true)`
     * It will only make the situation more and more dirty.
     *
     * ## Division of labor with [setMarked]
     *
     * | Scene | Who to use |
     * | --- | --- |
     * | User long press to mark/cancel, single bar | [setMarked] |
     * | Align according to the server list when entering the session | This method |
     *
     * @param markedClientIds The server confirms the clientId collection of messages in the Mark state.
     *   Passing an empty set = clear all Mark tags in this session (when the server does not have any)
     */
    fun applyMarkedSet(conversationId: String, markedClientIds: Set<String>) {
        synchronized(lock) {
            val table = tableOf(conversationId)
            val current = table.value

            // The target collection may be "current collection + no change". First determine whether it is necessary to update.
            // Avoid needlessly replacing the entire table and triggering a reorganization every time you enter a session.
            val needsUpdate = current.any { it.isMarked != (it.messageClientId in markedClientIds) }
            if (!needsUpdate) return

            table.value = current.map { msg ->
                val shouldMark = msg.messageClientId in markedClientIds
                if (msg.isMarked == shouldMark) msg else msg.copy(isMarked = shouldMark)
            }
        }
    }

    /**
     * Batch write group message read count.
     *
     * ## Why batch instead of item by item?
     *
     * A maximum of 200 messages (4 batches × 50) must be backfilled at a time when entering a session.
     * Calling one by one will trigger `table.value = ...` 200 times,
     * Each time is a StateFlow emission → list reorganization.It manifests itself as "the list flashes wildly when entering a session".
     *
     * This replaces the entire table at once and only fires it once.
     *
     * ## Only change read fields
     *
     * Other fields (Content, Status, Mark) remain unchanged.Use `copy` instead of rebuilding the object,
     * It is guaranteed that the missed message is the same reference, and Compose's stability judgment will not misjudge it as "changed".
     *
     * @param counts clientId → count.Messages not in the map are not affected
     */
    fun applyReadCounts(conversationId: String, counts: Map<String, TeamReadCount>) {
        if (counts.isEmpty()) return
        synchronized(lock) {
            val table = tableOf(conversationId)
            val current = table.value

            var changed = false
            val updated = current.map { msg ->
                val c = counts[msg.messageClientId]
                if (c == null) {
                    msg
                } else if (c.readCount < msg.readCount) {
                    // Align old projects ChatTeamFragment: Network disorder/old query results will cause the already larger
                    // The read coverage is small; only the receipts for the number of people who have read are discarded, and the number of unread people does not follow.
                    msg
                } else if (msg.readCount == c.readCount && msg.unReadCount == c.unReadCount) {
                    msg
                } else {
                    changed = true
                    msg.copy(readCount = c.readCount, unReadCount = c.unReadCount)
                }
            }
            // If nothing changes, do not replace it to avoid unnecessary StateFlow emission.
            if (changed) table.value = updated
        }
    }

    /**
     * Write/clear translations.
     *
     * @param translation translation; passing an empty string means hiding the translation (not deleting it, the original text is still there)
     */
    fun markTranslation(conversationId: String, clientId: String, translation: String) {
        synchronized(lock) {
            val table = tableOf(conversationId)
            val current = table.value
            val index = current.indexOfFirst { it.messageClientId == clientId }
            if (index >= 0 && current[index].translation != translation) {
                val updated = current.toMutableList()
                updated[index] = current[index].copy(translation = translation)
                table.value = updated
            }
        }
    }

    /** Delete (single item) */
    fun remove(conversationId: String, clientId: String) {
        synchronized(lock) {
            val table = tableOf(conversationId)
            val current = table.value
            if (current.any { it.messageClientId == clientId }) {
                table.value = current.filterNot { it.messageClientId == clientId }
            }
        }
    }

    /** Delete (for batch, multi-select deletion) */
    fun removeAll(conversationId: String, clientIds: Set<String>) {
        if (clientIds.isEmpty()) return
        synchronized(lock) {
            val table = tableOf(conversationId)
            table.value = table.value.filterNot { it.messageClientId in clientIds }
        }
    }

    /** Clear the entire session's messages (optional call when exiting the session to release memory) */
    fun clear(conversationId: String) {
        synchronized(lock) {
            tables.remove(conversationId)
            hasMoreMap.remove(conversationId)
        }
    }

    /** Clear all message memory tables held by this ViewModel. */
    fun clearAll() {
        synchronized(lock) {
            tables.clear()
            hasMoreMap.clear()
        }
    }

    // ---- Internal ----

    private fun tableOf(conversationId: String): MutableStateFlow<List<NIMessage>> =
        tables.getOrPut(conversationId) { MutableStateFlow(emptyList()) }

    /**
     * Find the position "the same as [target]" in the new list.
     *
     * Judgment order:
     * 1. Prioritize serverId (fastest, most accurate)
     * 2. When serverId is empty, clientId (temporary message)
     * 3. The clientId is the same but one party has serverId → it is also considered the same (the moment it is sent successfully)
     */
    private fun indexOfSameMessage(list: List<NIMessage>, target: NIMessage): Int {
        if (target.messageServerId.isNotBlank()) {
            val byServer = list.indexOfFirst { it.messageServerId == target.messageServerId }
            if (byServer >= 0) return byServer
        }
        return list.indexOfFirst { it.messageClientId == target.messageClientId }
    }

    private companion object {
        /**
         * Message sorting: ascending time order.
         *
         * Use `key` when the time is the same - otherwise the two sorting results may be different.
         * "The same message jumps back and forth in two locations" will appear in the list.
         *
         * Why not use clientId? The ID generated by the client is messed up during multi-terminal synchronization.
         * (Both sides are generated independently, there is no sequential relationship).
         */
        val MESSAGE_ORDER: Comparator<NIMessage> = compareBy({ it.createTime }, { it.key })
    }
}
