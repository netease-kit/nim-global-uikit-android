/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.v2.message.V2NIMMessageQuickCommentNotification

/**
 * Events extracted from SDK listening callbacks.
 *
 * ## Why do we need to smoke this layer?
 *
 * `V2NIMMessageListener` has 10 callbacks, and exposing them all directly to the UI layer will cause two problems:
 *
 * 1. **UI wants to import SDK type** —— Violates the boundary rules of `:ui-chat`
 * 2. **Omission of subscribing to a certain callback will not report an error** - manifested by hard-to-diagnose bugs such as "withdrawal does not refresh" and "Mark out of sync"
 *
 * After the commission event, the subscription is a `when (event)` and the compiler will force all branches to be processed.
 *
 * ## Use clientId or serverId to locate the message
 *
 * Notifications of withdrawal, deletion, and Mark all carry `MessageRefer`, which contains **two ids**.
 * Here `clientId` is uniformly used as the primary key, because `MessageStore`’s `markRevoked` /
 * `remove` are all located using clientId (serverId may not be available when resending fails).
 */
sealed interface MessageEvent {

    /** The status of the message you sent has changed (SDK’s `onSendMessage`) */
    data class Sent(val message: NIMessage) : MessageEvent

    /** Receive new messages (may be sent by others, or may be sent by yourself on other terminals) */
    data class Received(val messages: List<NIMessage>) : MessageEvent

    /**
     * withdraw.
     *
     * @param conversationId the conversation in which
     * @param clientId The withdrawn message
     * @param tip Tip text to be displayed on the chat page (such as "You withdrew a message"/"The other party withdrew a message")
     */
    data class Revoked(
        val conversationId: String,
        val clientId: String,
        val tip: String,
    ) : MessageEvent

    /** Delete (deleted by other terminals, deleted simultaneously by this terminal) */
    data class Deleted(
        val conversationId: String,
        val clientIds: List<String>,
    ) : MessageEvent

    /** Mark status changes */
    data class MarkChanged(
        val conversationId: String,
        val clientId: String,
        val marked: Boolean,
        /** Mark operator account (`V2NIMMessagePin.operatorId`); old events may be empty */
        val operatorId: String = "",
    ) : MessageEvent

    /**
     * Single chat read receipt update.
     *
     * ## Why bring [timestamp]
     *
     * 2026-12-22 There was only `conversationId` here before, put SDK `onReceiveP2PMessageReadReceipts`
     * The returned `V2NIMP2PMessageReadReceipt.timestamp` is lost.The consumer can only recheck once;
     * Align the old project `ChatP2PViewModel.onP2PMessageReadReceipts`: It inserts the entire receipt into LiveData,
     * Directly use `timestamp` to refresh without sending additional requests.
     *
     * @param conversationId conversation id
     * @param timestamp The timestamp of the other party’s read receipt (milliseconds); 0 means not provided, the caller can go back and check again
     */
    data class ReadReceipt(
        val conversationId: String,
        val timestamp: Long = 0L,
    ) : MessageEvent

    /**
     * Group chat read receipts updated.
     *
     * ## Why bring [receipts] instead of only conversationId
     *
     * 2026-12-14 There was only `conversationId` here before. After receiving it, the consumer can only pull it again**
     * Only by looking at the entire group's receipt list can we know "who has read and how many people have read it."
     *
     * A notification will be pushed every time someone in the group chat reads a message. When 100 people are active
     * One session can trigger hundreds of re-pulls - each re-pull must be checked in batches (50/batch).
     *
     * SDK callback `onReceiveTeamMessageReadReceipts` **originally carries complete data**
     * (`List<V2NIMTeamMessageReadReceipt>`), the bridge layer throws it away and only leaves
     * conversationId.Now bring it as it is, and the consumer will pull it with zero weight.
     *
     * Align old project `ChatTeamViewModel.onTeamMessageReadReceipts`:
     * It also stuffs the entire `List<V2NIMTeamMessageReadReceipt>` into LiveData.
     *
     * @param conversationId conversation id
     * @param receipts Changed receipts (only those messages that have changed this time)
     */
    data class TeamReadReceipt(
        val conversationId: String,
        val receipts: List<TeamReadCount>,
    ) : MessageEvent

    /** The history is cleared (operated by other end) */
    data class HistoryCleared(val conversationId: String) : MessageEvent

    /** The message content is modified (edited), P4 will not process it for the time being, but it must be eaten to avoid the SDK default behavior */
    data class Modified(val messages: List<NIMessage>) : MessageEvent

    /**
     * Offline data synchronization is completed.
     *
     * ## Why is this event necessary?
     *
     * The user presses the Home button to switch the app to the background, or disconnects from the Internet for 5 minutes in the subway.
     * During this period, the messages sent by the other party will not be sent to `onReceiveMessages`**——
     * That callback only pushes real-time messages when the connection is online.
     *
     * After the SDK reconnects, it will perform an "offline data synchronization" and synchronize the messages during this period.
     * Fall into the local library and call back when synchronization is completed.
     * `V2NIMLoginDetailListener.onDataSync(MAIN, COMPLETED)`。
     * The old project `ChatBaseFragment` refreshes the interface here.
     *
     * ## What to do after receiving it
     *
     * **Re-pull a page of history** (or incremental re-pull).Because of the news during this period
     * Only the SDK local library is included, and our `MessageStore` is not included.
     *
     * Performance of not doing this step: The user switches back to the app and looks at the chat page, but the other party
     * None of the three messages just sent appear. You have to exit and re-enter to see them.
     * This is one of the most commonly complained experience issues in IM.
     */
    data object OfflineSynced : MessageEvent

    /**
     * Message emoticon response (QuickComment/Reaction) changes.
     *
     * ## Why must it be forwarded (2026-12-10 Alignment with old projects)
     *
     * This is the only way **other people's** expressions can be displayed on your end in real time.
     * Without it: A clicks ❤ on a message, B will never see it on the same message,
     * Unless you switch pages or re-enter the session (rely on `refreshReactions()` to fully recheck).
     *
     * ## Why does it bring "increment" instead of "the latest list of the entire message"
     *
     * The approach of the old project `ChatBaseFragment.onReactionNotification` is:
     * - ADD → `reactionState.add(comment)` (single insertion)
     * - REMOVE → `reactionState.remove(operatorId, index)` (single removal)
     *
     * Rather than "check this message again."Reason:
     * - The notification itself carries complete information (operatorId + index + operation type)
     * - Rechecking requires a network round trip, and the emoticon will appear with a significant delay.
     * - Pointing emoticons frequently will break the interface
     *
     * So [V2NIMMessageQuickCommentNotification] is passed through as it is here,
     * Incremental updates are made by ViewModel according to ADD / REMOVE.
     *
     * ## What to do when the corresponding message cannot be found
     *
     * The old project uses `loadQuickCommentsForNotification` compensation:
     * The message is not in the current list → use `getMessageListByIds` to pull it back.
     * The new project is currently simplified (ignored, waiting for the next full refresh), see the description of ViewModel.
     */
    data class ReactionChanged(
        val notification: V2NIMMessageQuickCommentNotification,
    ) : MessageEvent
}
