/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Behavioral testing of [MessageStore].
 *
 * Focus on covering "will the message be repeated in the list/will the position jump"——
 * This is the bug most easily perceived by users in IM lists.
 */
class MessageStoreTest {

    private lateinit var store: MessageStore
    private val cid = "p2p_1"

    @Before
    fun setUp() {
        store = MessageStore()
    }

    private fun msg(
        clientId: String,
        serverId: String,
        time: Long,
        status: MessageStatus = MessageStatus.SUCCESS,
        progress: Int = 100,
    ) = NIMessage(
        key = MessageMapper.buildKey(serverId, clientId),
        messageClientId = clientId,
        messageServerId = serverId,
        conversationId = cid,
        conversationType = ConversationType.P2P,
        senderId = "user_a",
        senderName = "A",
        senderAvatar = "",
        createTime = time,
        isSelf = false,
        status = status,
        progress = progress,
        content = Content.Text("hi"),
    )

    // ---- key rules ----

    @Test
    fun keyPrefersServerIdThenFallsBackToClientId() {
        assertEquals("s:100", MessageMapper.buildKey("100", "c1"))
        assertEquals("c:c1", MessageMapper.buildKey("", "c1"))
    }

    // ---- "Non-null first" merge of reference fields (2026-12-15 Reply message race return anchor) ----

    /**
     * Competition background: After `sendText` uses replaceLocal to put the message with quoted,
     * The SDK `onSendMessage` event pushes the same stub (no reference).
     * Do not flush out existing references when overwriting - this is the root cause of "the reference block disappears after the reply message is sent".
     */
    @Test
    fun mergeDoesNotOverwriteExistingQuoteWithBlankStub() {
        val quoted = QuotedMessage(
            clientId = "orig1",
            senderName = "Lucas",
            summary = "hello",
            summaryKind = SummaryKind.Plain,
        )
        store.insertLocal(cid, msg("c1", "", 1000).copy(replyToId = "orig1", quoted = quoted))

        // Event stub: Same as clientId, with serverId, but the reference field is empty
        store.merge(cid, listOf(msg("c1", "s1", 1000)))

        val merged = store.snapshot(cid).single()
        assertEquals("replyToId 不能被空值冲掉", "orig1", merged.replyToId)
        assertEquals("quoted 不能被空值冲掉", "Lucas", merged.quoted?.senderName)
    }

    @Test
    fun mergePrefersNewQuoteWhenPresent() {
        store.insertLocal(cid, msg("c9", "", 1000))

        val newer = msg("c9", "s9", 1000).copy(
            replyToId = "orig9",
            quoted = QuotedMessage(
                clientId = "orig9",
                senderName = "Mike",
                summary = "new",
                summaryKind = SummaryKind.Plain,
            ),
        )
        store.merge(cid, listOf(newer))

        val merged = store.snapshot(cid).single()
        assertEquals("新值有引用时用新值", "orig9", merged.replyToId)
        assertEquals("Mike", merged.quoted?.senderName)
    }

    @Test
    fun mergeKeepsOldQuoteWhenNewHasOnlyReplyId() {
        val quoted = QuotedMessage(
            clientId = "orig1",
            senderName = "Lucas",
            summary = "old",
            summaryKind = SummaryKind.Plain,
        )
        store.insertLocal(cid, msg("c1", "", 1000).copy(replyToId = "orig1", quoted = quoted))

        // The new values are only replyToId and quoted are null (the event stub is filled with the id but not the block)
        store.merge(cid, listOf(msg("c1", "s1", 1000).copy(replyToId = "orig1")))

        val merged = store.snapshot(cid).single()
        assertEquals("s1 应被新值更新", "s1".let { MessageMapper.buildKey(it, "c1") }, merged.key)
        assertEquals("quoted 仍用旧值", "Lucas", merged.quoted?.senderName)
    }

    // ---- Merge and remove duplicates ----

    @Test
    fun mergeDeduplicatesByServerId() {
        store.merge(cid, listOf(msg("c1", "s1", 1000)))
        store.merge(cid, listOf(msg("c1", "s1", 1000)))

        assertEquals("同一条消息推两次不能变成两条", 1, store.snapshot(cid).size)
    }

    @Test
    fun mergeKeepsAscendingOrder() {
        store.merge(cid, listOf(msg("c2", "s2", 2000)))
        store.merge(cid, listOf(msg("c1", "s1", 1000)))
        store.merge(cid, listOf(msg("c3", "s3", 3000)))

        assertEquals(
            listOf("s1", "s2", "s3"),
            store.snapshot(cid).map { it.messageServerId },
        )
    }

    // ----Temporary message replacement (the most critical scenario)----

    @Test
    fun replaceLocalKeepsSingleItem() {
        // 1. Insert a temporary message locally first
        store.insertLocal(cid, msg("c1", "", 1000, MessageStatus.SENDING, 0))
        assertEquals(1, store.snapshot(cid).size)

        // 2. If sent successfully, replace it with the server message
        store.replaceLocal(cid, "c1", msg("c1", "s1", 1000))

        val list = store.snapshot(cid)
        assertEquals("替换后不能变成两条", 1, list.size)
        assertEquals("s1", list[0].messageServerId)
        assertEquals(MessageStatus.SUCCESS, list[0].status)
    }

    @Test
    fun mergeAfterReplaceDoesNotDuplicate() {
        // Real timing: temporary message → replaced by server message → received my own push again
        store.insertLocal(cid, msg("c1", "", 1000, MessageStatus.SENDING, 0))
        store.replaceLocal(cid, "c1", msg("c1", "s1", 1000))
        store.merge(cid, listOf(msg("c1", "s1", 1000)))

        assertEquals("服务端推送自己的消息不能重复", 1, store.snapshot(cid).size)
    }

    @Test
    fun insertLocalDoesNotDuplicateSameClientId() {
        store.insertLocal(cid, msg("c1", "", 1000, MessageStatus.SENDING, 0))
        store.insertLocal(cid, msg("c1", "", 1000, MessageStatus.SENDING, 0))

        assertEquals(1, store.snapshot(cid).size)
    }

    // ---- Status and Progress ----

    @Test
    fun updateStatusUpdatesProgress() {
        store.insertLocal(cid, msg("c1", "", 1000, MessageStatus.SENDING, 0))
        store.updateStatus(cid, "c1", MessageStatus.SENDING, 45)

        assertEquals(45, store.snapshot(cid)[0].progress)
    }

    @Test
    fun updateStatusToFailed() {
        store.insertLocal(cid, msg("c1", "", 1000, MessageStatus.SENDING, 0))
        store.updateStatus(cid, "c1", MessageStatus.FAILED, 0)

        assertEquals(MessageStatus.FAILED, store.snapshot(cid)[0].status)
    }

    // ----Withdraw/Delete ----

    @Test
    fun markRevokedSetsTip() {
        store.merge(cid, listOf(msg("c1", "s1", 1000)))
        store.markRevoked(cid, "c1", "你撤回了一条消息")

        val message = store.snapshot(cid)[0]
        assertTrue(message.isRevoked)
        assertEquals("你撤回了一条消息", message.revokedTip)
    }

    @Test
    fun removeSingleMessage() {
        store.merge(cid, listOf(msg("c1", "s1", 1000), msg("c2", "s2", 2000)))
        store.remove(cid, "c1")

        assertEquals(1, store.snapshot(cid).size)
    }

    @Test
    fun removeAllBatch() {
        store.merge(
            cid,
            listOf(msg("c1", "s1", 1000), msg("c2", "s2", 2000), msg("c3", "s3", 3000)),
        )
        store.removeAll(cid, setOf("c1", "c3"))

        assertEquals(listOf("s2"), store.snapshot(cid).map { it.messageServerId })
    }

    // ----Multi-session isolation----

    @Test
    fun conversationsAreIsolated() {
        store.merge("p2p_1", listOf(msg("c1", "s1", 1000)))
        store.merge("p2p_2", listOf(msg("c9", "s9", 1000)))

        assertEquals(1, store.snapshot("p2p_1").size)
        assertEquals("s1", store.snapshot("p2p_1")[0].messageServerId)
        assertEquals("s9", store.snapshot("p2p_2")[0].messageServerId)
    }

    // ---- hasMore ----

    @Test
    fun hasMoreDefaultsTrueThenCanBeSet() {
        assertTrue(store.hasMore(cid))
        store.setHasMore(cid, false)
        assertFalse(store.hasMore(cid))
    }

    // ---- Sorting stability ----

    @Test
    fun sameCreateTimeIsStableByKey() {
        // For two items of the same millisecond, the sorting must be stable, otherwise the list will jump back and forth.
        store.merge(cid, listOf(msg("c2", "s2", 1000), msg("c1", "s1", 1000)))

        val first = store.snapshot(cid).map { it.messageServerId }
        // Merge again, the order cannot be changed
        store.merge(cid, listOf(msg("c2", "s2", 1000)))
        val second = store.snapshot(cid).map { it.messageServerId }

        assertEquals(first, second)
    }

    // ----Customize the message (aligned with the old project "default as text message")----

    @Test
    fun unknownCustomWithTextRendersAsText() {
        // Appeared in real data: subType=0, text="[Chat record] related phone calls"
        // The old project treated it as text rendering and could not display "not supported"
        val content = MessageMapper.resolveCustom(subType = 0, text = "hello custom")
        assertTrue(
            "有正文的未知自定义消息必须按文本渲染",
            content is Content.Text && content.text == "hello custom",
        )
    }

    @Test
    fun stickerSubTypeMapsToSticker() {
        val content = MessageMapper.resolveCustom(subType = 1001, text = "https://x/sticker.png")
        assertTrue(content is Content.Sticker)
    }

    @Test
    fun unknownCustomWithoutTextIsUnsupported() {
        val content = MessageMapper.resolveCustom(subType = 0, text = "")
        assertTrue("连正文都没有才算不支持", content is Content.Unsupported)
    }

    // ----Mark and translation (2026-12-08 long press menu connection)----

    @Test
    fun setMarkedUpdatesOnlyTargetMessage() {
        store.merge(cid, listOf(msg("c1", "s1", 1000), msg("c2", "s2", 2000)))

        store.setMarked(cid, "c1", true)

        val list = store.snapshot(cid)
        assertTrue("目标消息应变为已标记", list.first { it.messageClientId == "c1" }.isMarked)
        assertFalse("其他消息不受影响", list.first { it.messageClientId == "c2" }.isMarked)
    }

    @Test
    fun setMarkedFalseCancelsMark() {
        store.merge(cid, listOf(msg("c1", "s1", 1000)))
        store.setMarked(cid, "c1", true)
        store.setMarked(cid, "c1", false)

        assertFalse(store.snapshot(cid).single().isMarked)
    }

    @Test
    fun setMarkedOnMissingMessageDoesNotThrow() {
        // The message may have just been deleted; the mark callback cannot crash when it arrives late.
        store.merge(cid, listOf(msg("c1", "s1", 1000)))
        store.setMarked(cid, "nope", true)
        assertEquals(1, store.snapshot(cid).size)
    }

    // ---- Full alignment according to server collection (2026-12-14 into session backfill mark)----

    @Test
    fun applyMarkedSetMarksListedMessages() {
        store.merge(cid, listOf(msg("c1", "s1", 1000), msg("c2", "s2", 2000)))

        store.applyMarkedSet(cid, setOf("c1"))

        val list = store.snapshot(cid)
        assertTrue(list.first { it.messageClientId == "c1" }.isMarked)
        assertFalse("不在集合里的一律不是 Mark", list.first { it.messageClientId == "c2" }.isMarked)
    }

    @Test
    fun applyMarkedSetClearsStaleLocalMarks() {
        // Key scenario: The other end cancels Mark, but the local mirror is still true.
        // Just doing "set true" increment will never clear it, only the full amount alignment can clear it.
        store.merge(cid, listOf(msg("c1", "s1", 1000), msg("c2", "s2", 2000)))
        store.setMarked(cid, "c1", true)
        store.setMarked(cid, "c2", true)

        store.applyMarkedSet(cid, setOf("c2"))

        val list = store.snapshot(cid)
        assertFalse("服务端没有 c1，本地必须清掉", list.first { it.messageClientId == "c1" }.isMarked)
        assertTrue(list.first { it.messageClientId == "c2" }.isMarked)
    }

    @Test
    fun applyMarkedSetWithEmptySetClearsAll() {
        store.merge(cid, listOf(msg("c1", "s1", 1000)))
        store.setMarked(cid, "c1", true)

        store.applyMarkedSet(cid, emptySet())

        assertFalse("服务端一条都没有时本地也不能留", store.snapshot(cid).single().isMarked)
    }

    @Test
    fun applyMarkedSetIgnoresUnknownClientIds() {
        // There may be messages (pagination) in the collection that have not been loaded on this page, and rows cannot be created out of thin air.
        store.merge(cid, listOf(msg("c1", "s1", 1000)))

        store.applyMarkedSet(cid, setOf("c1", "not-loaded-yet"))

        assertEquals(1, store.snapshot(cid).size)
        assertTrue(store.snapshot(cid).single().isMarked)
    }

    @Test
    fun applyMarkedSetDoesNotReorderMessages() {
        // If you rebuild the list order during full replacement, the message will jump position - the most sensitive type of bug to users
        store.merge(cid, listOf(msg("c1", "s1", 1000), msg("c2", "s2", 2000), msg("c3", "s3", 3000)))
        val before = store.snapshot(cid).map { it.messageClientId }

        store.applyMarkedSet(cid, setOf("c2"))

        assertEquals(before, store.snapshot(cid).map { it.messageClientId })
    }

    // ---- Group read count (2026-12-14)----

    @Test
    fun applyReadCountsWritesCounts() {
        store.merge(cid, listOf(msg("c1", "s1", 1000), msg("c2", "s2", 2000)))

        store.applyReadCounts(
            cid,
            mapOf("c1" to TeamReadCount("c1", readCount = 3, unReadCount = 7)),
        )

        val list = store.snapshot(cid)
        val c1 = list.first { it.messageClientId == "c1" }
        assertEquals(3, c1.readCount)
        assertEquals(7, c1.unReadCount)
        assertEquals("未被写入的消息保持 -1（未知）", -1, list.first { it.messageClientId == "c2" }.readCount)
    }

    @Test
    fun zeroReadCountIsWrittenNotTreatedAsUnknown() {
        // 0 is a legal value (no one reads it as soon as it is sent) and cannot be skipped as "not found".
        store.merge(cid, listOf(msg("c1", "s1", 1000)))

        store.applyReadCounts(cid, mapOf("c1" to TeamReadCount("c1", 0, 8)))

        val m = store.snapshot(cid).single()
        assertEquals("0 人已读要如实写入", 0, m.readCount)
        assertEquals(8, m.unReadCount)
    }

    @Test
    fun applyReadCountsKeepsOtherFieldsIntact() {
        store.merge(cid, listOf(msg("c1", "s1", 1000)))
        store.setMarked(cid, "c1", true)

        store.applyReadCounts(cid, mapOf("c1" to TeamReadCount("c1", 2, 3)))

        val m = store.snapshot(cid).single()
        assertTrue("Mark 状态不能被已读写回冲掉", m.isMarked)
        assertEquals(2, m.readCount)
    }

    @Test
    fun applyReadCountsDoesNotReorder() {
        store.merge(cid, listOf(msg("c1", "s1", 1000), msg("c2", "s2", 2000), msg("c3", "s3", 3000)))
        val before = store.snapshot(cid).map { it.messageClientId }

        store.applyReadCounts(
            cid,
            mapOf(
                "c1" to TeamReadCount("c1", 1, 2),
                "c3" to TeamReadCount("c3", 2, 1),
            ),
        )

        assertEquals(before, store.snapshot(cid).map { it.messageClientId })
    }

    @Test
    fun applyReadCountsIgnoresUnknownClientId() {
        // Messages that are not loaded into the page cannot be created out of thin air when writing back.
        store.merge(cid, listOf(msg("c1", "s1", 1000)))

        store.applyReadCounts(
            cid,
            mapOf(
                "c1" to TeamReadCount("c1", 1, 1),
                "not-loaded" to TeamReadCount("not-loaded", 5, 5),
            ),
        )

        assertEquals(1, store.snapshot(cid).size)
    }

    @Test
    fun applyReadCountsIgnoresSmallerReadCount() {
        // Network out-of-order/old query results cannot overwrite the read count from 5 back to 2 (aligning the old project ChatTeamFragment).
        store.merge(cid, listOf(msg("c1", "s1", 1000)))
        store.applyReadCounts(cid, mapOf("c1" to TeamReadCount("c1", 5, 3)))

        store.applyReadCounts(cid, mapOf("c1" to TeamReadCount("c1", 2, 6)))

        val m = store.snapshot(cid).single()
        assertEquals(5, m.readCount)
        assertEquals(3, m.unReadCount)
    }

    @Test
    fun applyReadCountsAllowsEqualReadCountToUpdateUnreadCount() {
        // The old project only blocks "read data shrinking"; updates to the number of unread users caused by changes in the number of users must still be accepted.
        store.merge(cid, listOf(msg("c1", "s1", 1000)))
        store.applyReadCounts(cid, mapOf("c1" to TeamReadCount("c1", 5, 3)))

        store.applyReadCounts(cid, mapOf("c1" to TeamReadCount("c1", 5, 4)))

        val m = store.snapshot(cid).single()
        assertEquals(5, m.readCount)
        assertEquals(4, m.unReadCount)
    }

    @Test
    fun markTranslationWritesAndClears() {
        store.merge(cid, listOf(msg("c1", "s1", 1000)))

        store.markTranslation(cid, "c1", "Hello")
        assertEquals("Hello", store.snapshot(cid).single().translation)

        // Empty string = hide the translation (the original text is still there)
        store.markTranslation(cid, "c1", "")
        assertEquals("", store.snapshot(cid).single().translation)
        assertTrue(
            "隐藏译文不能把原文也清掉",
            store.snapshot(cid).single().content is Content.Text,
        )
    }

    @Test
    fun markTranslationKeepsOtherMessagesIntact() {
        store.merge(cid, listOf(msg("c1", "s1", 1000), msg("c2", "s2", 2000)))
        store.markTranslation(cid, "c1", "Bonjour")

        val list = store.snapshot(cid)
        assertEquals("Bonjour", list.first { it.messageClientId == "c1" }.translation)
        assertEquals("", list.first { it.messageClientId == "c2" }.translation)
    }
}
