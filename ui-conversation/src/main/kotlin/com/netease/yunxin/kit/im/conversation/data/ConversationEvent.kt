/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.data

import com.netease.nimlib.sdk.v2.conversation.model.V2NIMLocalConversation
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType

/*session change event*/
sealed interface ConversationEvent {
    /*SDK starts synchronization (first login to pull full volume)*/
    data object SyncStarted : ConversationEvent

    /** conversationdatasynchronization completed */
    data object SyncFinished : ConversationEvent

    /**
 * **Master data** synchronization is completed (old project `onDataSync(MAIN, COMPLETED)`).
     *
 * The difference with [SyncFinished]: This is the "master data" after login (conversation/message/friends, etc.)
 * The signal of all pulls is later and more complete than the session's own `onSyncFinished`.
     *
 * The old project `ConversationViewModel.loginDetailListener` is triggered by it.
 * The same caliber is added here to ensure that the timing of "pull the full amount after logging in for the first time" is aligned.
     */
    data object MainDataSynced : ConversationEvent

    /*Sync failed*/
    data class SyncFailed(val code: Int) : ConversationEvent

    /**
 * Some conversations have changed (new/updated/read time).
     *
 * Bring the **changed session itself** and let the upper layer do incremental merging instead of repulsing the entire table.
 * This is the approach of `ConversationViewModel.onConversationChanged` in the old project:
 * After receiving `changeList`, only those few items are updated, and the UI side merges + rearranges them.
     *
 * @param conversations Changed conversations; empty means only deletions have occurred (see [Deleted])
     */
    data class Changed(val conversations: List<V2NIMLocalConversation>) : ConversationEvent

    /**
 * The read time of a certain session is updated (multi-end read synchronization).
     *
 * The SDK callback only gives the id and not the entity, so it is a single event.
 * The upper layer will check which one by id.
     */
    data class ReadTimeUpdated(val conversationId: String) : ConversationEvent

    /**
 * The session was deleted.
     *
 * A single event instead of stuffed into [Changed]: to delete, just remove by id,
 * There is no need to rearrange the entire table, and no read/unread calculations are involved.
     */
    data class Deleted(val conversationIds: List<String>) : ConversationEvent

    /*total unread changes*/
    data class UnreadChanged(val total: Int) : ConversationEvent

    /*Group disbandment/being kicked out/actively leaving the group: The corresponding group session needs to be deleted from the session list.*/
    data class TeamEnded(val teamId: String, val teamType: V2NIMTeamType?) : ConversationEvent
}

/*Session operation exception*/
class ConversationException(val code: Int, val desc: String?) :
    Exception("code=$code, desc=$desc")
