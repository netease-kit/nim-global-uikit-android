/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

/**
 * Behavioral testing of [MessageGrouper].
 *
 * ## What is the value of this test?
 *
 * The time separation rule is not self-made, it is aligned with the old project `ChatUtils.updateShowTimeText`.
 * Therefore, each use case here corresponds to a branch of the old engineering algorithm. If it runs through, it means "consistent with the old engineering".
 *
 * The most critical use case is [anchorStyleNotAdjacentStyle]:
 * The adjacent formula and the anchor point formula have different results on `[10:00, 10:04, 10:08]`.
 * Only after passing this can you confirm that the anchor point style is implemented.
 */
class MessageGrouperTest {

    private val patterns = MessageTimeFormatter.Patterns(
        formatYear = "yyyy-MM-dd HH:mm",
        formatOtherDay = "MM-dd HH:mm",
    )

    /** 2026-12-04 12:00, as "now" */
    private val now = time(12, 0)

    /** Construct a time on 2026-12-04 (or a specified day) */
    private fun time(hour: Int, minute: Int, second: Int = 0, day: Int = 4): Long =
        Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, day, hour, minute, second)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun msg(
        id: String,
        at: Long,
        sender: String = "user_a",
        self: Boolean = false,
        type: ConversationType = ConversationType.P2P,
    ) = NIMessage(
        key = "s:$id",
        messageClientId = "c_$id",
        messageServerId = id,
        conversationId = if (type == ConversationType.TEAM) "team_1" else "p2p_1",
        conversationType = type,
        senderId = sender,
        senderName = sender,
        senderAvatar = "",
        createTime = at,
        isSelf = self,
        status = MessageStatus.SUCCESS,
        progress = 100,
        content = Content.Text("m$id"),
    )

    /** Simplified calling: fixed now/locale/patterns, tests only care about message list */
    private fun groupOf(vararg messages: NIMessage): List<MessageGrouper.ListItem> =
        MessageGrouper.group(
            messages = messages.toList(),
            now = now,
            locale = Locale.SIMPLIFIED_CHINESE,
            patterns = patterns,
        )

    private fun messagesOf(items: List<MessageGrouper.ListItem>) =
        items.filterIsInstance<MessageGrouper.ListItem.Message>()

    private fun separatorsOf(items: List<MessageGrouper.ListItem>) =
        items.filterIsInstance<MessageGrouper.ListItem.Separator>()

    /**
     * Returns the time (in minutes of the day) of the message immediately following the break,
     * Used to assert "which messages have time".
     */
    private fun minutesWithSeparator(items: List<MessageGrouper.ListItem>): List<Int> {
        val result = mutableListOf<Int>()
        var pending = false
        items.forEach { item ->
            when (item) {
                is MessageGrouper.ListItem.Separator -> pending = true
                is MessageGrouper.ListItem.Message -> if (pending) {
                    val cal = Calendar.getInstance()
                    cal.timeInMillis = item.message.createTime
                    result += cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                    pending = false
                }
            }
        }
        return result
    }

    // ---- Time separation ----

    @Test
    fun singleMessageAlwaysHasSeparator() {
        val items = groupOf(msg("1", time(10, 0)))
        assertEquals(1, separatorsOf(items).size)
    }

    @Test
    fun withinFiveMinutesNoSeparator() {
        // 10:00 / 10:04 (4 minutes apart) → only one separation
        val items = groupOf(
            msg("1", time(10, 0)),
            msg("2", time(10, 4)),
        )
        assertEquals(listOf(600), minutesWithSeparator(items))
    }

    /**
     * **The most critical one**: Anchor style vs adjacent style.
     *
     * The interval between `[10:00, 10:04, 10:08]` is 4 minutes.
     * - Adjacent → Only shown at 10:00
     * - Anchor style (old project) → both 10:00 and 10:08 are displayed
     */
    @Test
    fun anchorStyleNotAdjacentStyle() {
        val items = groupOf(
            msg("1", time(10, 0)),
            msg("2", time(10, 4)),
            msg("3", time(10, 8)),
        )
        assertEquals(listOf(600, 608), minutesWithSeparator(items))
    }

    /** The interval is exactly 5 minutes (300000ms) **not displayed** - the old project uses `>` not `>=` */
    @Test
    fun exactlyFiveMinutesDoesNotShow() {
        val base = time(10, 0)
        val items = groupOf(
            msg("1", base),
            msg("2", base + 300_000L),
        )
        assertEquals(listOf(600), minutesWithSeparator(items))
    }

    /** Interval 5 minutes 01 seconds → display */
    @Test
    fun justOverFiveMinutesShows() {
        val base = time(10, 0)
        val items = groupOf(
            msg("1", base),
            msg("2", base + 300_001L),
        )
        assertEquals(2, minutesWithSeparator(items).size)
    }

    // ----Fan grouping ----

    @Test
    fun samePersonContinuousIsOneGroup() {
        val items = messagesOf(
            groupOf(
                msg("1", time(10, 0), type = ConversationType.TEAM),
                msg("2", time(10, 1), type = ConversationType.TEAM),
                msg("3", time(10, 2), type = ConversationType.TEAM),
            ),
        )

        assertEquals(3, items.size)
        // Avatar/Nickname: Within 5 minutes from the group capital → Only the group capital is displayed
        // (User decision 2026-12-07: The span of the first and third items is > 5 minutes before they are re-displayed)
        assertTrue(items[0].showAvatar)
        assertFalse("同人组第 2 条不显示头像", items[1].showAvatar)
        assertFalse("同人组第 3 条不显示头像", items[2].showAvatar)
        // The sharp corners are only at the end of the group
        assertFalse(items[0].tailCorner)
        assertFalse(items[1].tailCorner)
        assertTrue(items[2].tailCorner)
        // The spacing between non-first lines in the group is tightened
        assertFalse(items[0].tightTop)
        assertTrue(items[1].tightTop)
        assertTrue(items[2].tightTop)
    }

    @Test
    fun differentSenderBreaksGroup() {
        val items = messagesOf(
            groupOf(
                msg("1", time(10, 0), sender = "a", type = ConversationType.TEAM),
                msg("2", time(10, 1), sender = "b", type = ConversationType.TEAM),
            ),
        )

        assertTrue(items[0].showAvatar)
        assertTrue("换人了，重新显示头像", items[1].showAvatar)
        assertTrue(items[0].tailCorner)
        assertTrue(items[1].tailCorner)
    }

    @Test
    fun longGapBreaksGroup() {
        // Same person, but 10 minutes apart → divided into two groups
        val items = messagesOf(
            groupOf(
                msg("1", time(10, 0), type = ConversationType.TEAM),
                msg("2", time(10, 10), type = ConversationType.TEAM),
            ),
        )

        assertTrue(items[0].showAvatar)
        assertTrue(items[1].showAvatar)
    }

    // ----Anchor type: first vs third (user decision 2026-12-07)----

    /**
     * **Core Rules Use Case**: User’s original words
     * > If the interval between the first and third posts is greater than five minutes, the avatar will be displayed, otherwise it will not be displayed.
     *
     * 10:00 / 10:04 / 10:08, the adjacent intervals are all 4 minutes, but the period from the beginning of the group to the 3rd item is 8 minutes → the 3rd item needs to be displayed.
     *
     * ⚠️ This use case specifically catches the incorrect implementation of "adjacent expression":
     * If one day someone changes [MessageGrouper.markRestart] back to `isSameGroup(prev, cur)`,
     * Item 3 will not be displayed, and this use case will fail immediately.
     */
    @Test
    fun avatarReappearsWhenSpanFromGroupStartExceedsFiveMinutes() {
        val items = messagesOf(
            groupOf(
                msg("1", time(10, 0), sender = "a", type = ConversationType.TEAM),
                msg("2", time(10, 4), sender = "a", type = ConversationType.TEAM),
                msg("3", time(10, 8), sender = "a", type = ConversationType.TEAM),
            ),
        )

        assertTrue("组首显示", items[0].showAvatar)
        assertFalse("距组首 4 分钟，不显示", items[1].showAvatar)
        assertTrue("距组首 8 分钟 > 5，必须显示（相邻式会错判为不显示）", items[2].showAvatar)
        // Nickname same rules
        assertTrue(items[0].showSenderName)
        assertFalse(items[1].showSenderName)
        assertTrue("昵称与头像同规则", items[2].showSenderName)
    }

    /**
     * Bounds: spans **exactly** 5 minutes → no redisplay (determined to be strictly greater than `>`).
     */
    @Test
    fun exactFiveMinuteSpanDoesNotRestart() {
        val items = messagesOf(
            groupOf(
                msg("1", time(10, 0), sender = "a", type = ConversationType.TEAM),
                msg("2", time(10, 5), sender = "a", type = ConversationType.TEAM),
            ),
        )

        assertTrue(items[0].showAvatar)
        assertFalse("正好 5 分钟不重新显示", items[1].showAvatar)
    }

    /**
     * After redisplaying, the anchor point will be moved to the new one.
     *
     * 10:00 / 10:04 / 10:08 / 10:10：
     * Article 3 is 8 minutes from the beginning of the original group → redisplayed and becomes the new anchor;
     * Item 4 is only 2 minutes away from the new anchor point → not shown.
     */
    @Test
    fun restartMovesAnchorToTheRestartedMessage() {
        val items = messagesOf(
            groupOf(
                msg("1", time(10, 0), sender = "a", type = ConversationType.TEAM),
                msg("2", time(10, 4), sender = "a", type = ConversationType.TEAM),
                msg("3", time(10, 8), sender = "a", type = ConversationType.TEAM),
                msg("4", time(10, 10), sender = "a", type = ConversationType.TEAM),
            ),
        )

        assertTrue(items[0].showAvatar)
        assertFalse(items[1].showAvatar)
        assertTrue("重新显示", items[2].showAvatar)
        assertFalse("距新锚点仅 2 分钟，不显示", items[3].showAvatar)
    }

    /** Single chat: No matter how big the time span is, both parties will not display their avatars and nicknames. */
    @Test
    fun p2pNeverShowsAvatarOrNameEvenWithLongSpan() {
        val items = messagesOf(
            groupOf(
                msg("1", time(10, 0), sender = "a"),
                msg("2", time(11, 0), sender = "a"),
            ),
        )

        assertFalse(items[0].showAvatar)
        assertFalse(items[1].showAvatar)
        assertFalse(items[0].showSenderName)
        assertFalse(items[1].showSenderName)
    }

    /** Group chat's own messages: not displayed even if they are long after the group leader. */
    @Test
    fun teamSelfNeverShowsAvatarOrName() {
        val items = messagesOf(
            groupOf(
                msg("1", time(10, 0), sender = "me", self = true, type = ConversationType.TEAM),
                msg("2", time(10, 30), sender = "me", self = true, type = ConversationType.TEAM),
            ),
        )

        assertFalse(items[0].showAvatar)
        assertFalse(items[1].showAvatar)
        assertFalse(items[0].showSenderName)
        assertFalse(items[1].showSenderName)
    }

    /**
     * Real machine reproduction scene: A sends 2 messages in a row → B interrupts → A sends again.
     *
     * The second paragraph of A must re-display the avatar and nickname (the person has been replaced, it is a new continuous speech),
     * Even if A has only 1 minute since he last spoke.
     */
    @Test
    fun speakerReturningAfterInterruptionShowsAvatarAgain() {
        val items = messagesOf(
            groupOf(
                msg("1", time(10, 0), sender = "a", type = ConversationType.TEAM),
                msg("2", time(10, 1), sender = "a", type = ConversationType.TEAM),
                msg("3", time(10, 2), sender = "b", type = ConversationType.TEAM),
                msg("4", time(10, 3), sender = "a", type = ConversationType.TEAM),
            ),
        )

        assertTrue("A 组首", items[0].showAvatar)
        assertFalse("A 组内第 2 条", items[1].showAvatar)
        assertTrue("换人 B", items[2].showAvatar)
        assertTrue("A 回来 → 新组首，必须再显示", items[3].showAvatar)
        assertTrue(items[3].showSenderName)
    }

    /**
     * Real machine reproduction scene: multiple fan stories in a row, and the span gradually accumulates.
     *
     * 10:00 / 10:03 / 10:06：
     * Article 2 is 3 minutes from the beginning of the group → not displayed;
     * Article 3 6 minutes from first set → shown.This is what the user originally described as "Items 1 and 3".
     */
    @Test
    fun thirdMessageRestartsWhenSpanCrossesFiveMinutes() {
        val items = messagesOf(
            groupOf(
                msg("1", time(10, 0), sender = "a", type = ConversationType.TEAM),
                msg("2", time(10, 3), sender = "a", type = ConversationType.TEAM),
                msg("3", time(10, 6), sender = "a", type = ConversationType.TEAM),
            ),
        )

        assertTrue(items[0].showAvatar)
        assertFalse("距组首 3 分钟", items[1].showAvatar)
        assertTrue("距组首 6 分钟 > 5，重新显示", items[2].showAvatar)
    }

    // ---- Group chat nickname ----

    /**
     * Group chat nickname: **Only the group leader is displayed for fan groups** (User decision 2026-12-07).
     *
     * Different from the old project: the old project `ChatBaseMessageViewHolder.java:582-589` is set for each item.
     * Because the old projects are not grouped and merged (each line is a complete and independent line).
     * This project has grouped fandoms and narrowed them to the head of the group according to the new rules specified by the user.
     *
     * ⚠️ Do not use the excuse of "aligning old projects" to change back to displaying every item - that is a solution that the user explicitly rejects.
     */
    @Test
    fun teamShowsSenderNameOnlyOnGroupFirst() {
        val items = messagesOf(
            groupOf(
                msg("1", time(10, 0), sender = "a", type = ConversationType.TEAM),
                msg("2", time(10, 1), sender = "a", type = ConversationType.TEAM),
                msg("3", time(10, 2), sender = "a", type = ConversationType.TEAM),
            ),
        )

        assertTrue("组首显示昵称", items[0].showSenderName)
        assertFalse("组内第 2 条不显示昵称", items[1].showSenderName)
        assertFalse("组内第 3 条不显示昵称", items[2].showSenderName)
    }

    /**
     * Substitution → The nickname will be displayed again at the head of the new group.
     *
     * Complementary to [teamShowsSenderNameOnlyOnGroupFirst]: narrow to group first,
     * But you can't get "the entire list is only displayed once".
     */
    @Test
    fun teamShowsSenderNameAgainOnNewSender() {
        val items = messagesOf(
            groupOf(
                msg("1", time(10, 0), sender = "a", type = ConversationType.TEAM),
                msg("2", time(10, 1), sender = "a", type = ConversationType.TEAM),
                msg("3", time(10, 2), sender = "b", type = ConversationType.TEAM),
                msg("4", time(10, 3), sender = "me", self = true, type = ConversationType.TEAM),
                msg("5", time(10, 4), sender = "a", type = ConversationType.TEAM),
            ),
        )

        assertTrue("A 组首", items[0].showSenderName)
        assertFalse("A 组内第 2 条", items[1].showSenderName)
        assertTrue("换人 B → 新组首显示", items[2].showSenderName)
        assertFalse("自己永不显示", items[3].showSenderName)
        assertTrue("自己之后的 A → 新组首显示", items[4].showSenderName)
    }

    /**
     * Avatar Rules (User Decision 2026-12-07).
     *
     * | Scenario | Result | Basis |
     * | --- | --- | --- |
     * | Private chat·Person | Do not show | User decision |
     * | Chat alone | Do not display | User decision-making |
     * | Group chat·Partner | **Display** | v4 list line 55 "Display the sender's avatar in the message avatar area to distinguish members" |
     * | Group chat·Self | Do not display | User decision-making |
     */
    @Test
    fun p2pShowsNoAvatarForEitherSide() {
        val items = messagesOf(
            groupOf(
                msg("1", time(10, 0), sender = "a"),
                msg("2", time(10, 1), sender = "me", self = true),
            ),
        )
        assertFalse("单聊对方不显示头像", items[0].showAvatar)
        assertFalse("单聊自己不显示头像", items[1].showAvatar)
    }

    @Test
    fun teamShowsAvatarForOthersButNotSelf() {
        val items = messagesOf(
            groupOf(
                msg("1", time(10, 0), sender = "a", type = ConversationType.TEAM),
                msg("2", time(10, 5), sender = "me", self = true, type = ConversationType.TEAM),
            ),
        )
        assertTrue("群聊对方显示头像", items[0].showAvatar)
        assertFalse("群聊自己不显示头像", items[1].showAvatar)
    }

    @Test
    fun p2pNeverShowsSenderName() {
        val items = messagesOf(groupOf(msg("1", time(10, 0), sender = "a")))
        assertFalse("单聊不显示对方昵称", items[0].showSenderName)
    }

    @Test
    fun teamNeverShowsSenderNameForSelf() {
        val items = messagesOf(
            groupOf(
                msg("1", time(10, 0), sender = "me", self = true, type = ConversationType.TEAM),
            ),
        )
        assertFalse("自己的消息不显示昵称", items[0].showSenderName)
    }

    // ---- Boundary ----

    @Test
    fun emptyListReturnsEmpty() {
        assertTrue(groupOf().isEmpty())
    }

    @Test
    fun separatorKeysAreUnique() {
        val items = groupOf(
            msg("1", time(10, 0)),
            msg("2", time(11, 0)),
        )
        val keys = items.map { it.key }
        assertEquals("key 必须唯一，否则 LazyColumn 会崩", keys.size, keys.toSet().size)
    }

    // ---- Merge forwarding details page (forwardDetail=true, design draft 413:1486)----

    @Test
    fun forwardDetail_showsAvatarAndNameForEveryone() {
        // The details page requires all messages to display avatar + nickname (the same for self/other party, single chat/group chat, and continuous messages from the same person)
        val items = messagesOf(
            MessageGrouper.group(
                messages = listOf(
                    msg("1", time(10, 0), sender = "me", self = true, type = ConversationType.TEAM),
                    msg("2", time(10, 1), sender = "user_a", self = false, type = ConversationType.TEAM),
                    msg("3", time(10, 2), sender = "user_a", self = false, type = ConversationType.P2P),
                ),
                now = now,
                locale = Locale.SIMPLIFIED_CHINESE,
                patterns = patterns,
                forwardDetail = true,
            ),
        )
        assertEquals(3, items.size)
        items.forEach {
            assertTrue("详情页所有消息都显示头像", it.showAvatar)
            assertTrue("详情页所有消息都显示昵称", it.showSenderName)
        }
    }

    @Test
    fun forwardDetail_stillShowsSeparators() {
        val items = MessageGrouper.group(
            messages = listOf(
                msg("1", time(10, 0)),
                msg("2", time(12, 0)),
            ),
            now = now,
            locale = Locale.SIMPLIFIED_CHINESE,
            patterns = patterns,
            forwardDetail = true,
        )
        assertTrue("详情页仍显示时间分隔", separatorsOf(items).isNotEmpty())
    }
}
