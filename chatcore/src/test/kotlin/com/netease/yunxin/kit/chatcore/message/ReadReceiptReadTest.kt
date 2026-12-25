package com.netease.yunxin.kit.chatcore.message

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Test for read determination.
 *
 * ## Why this judgment must be tested
 *
 * The rule has only one line, `createTime <= readTime`, but both boundaries are error-prone:
 *
 * 1. Write `<`: messages with the same millisecond as yourself will be judged as unread
 * 2. Forgot to judge `readTime > 0`: unread session (readTime=0) will make
 *    All `createTime > 0`'s messages were misjudged as... Wait, in fact, they were all judged as unread,
 *    But on the other hand, if it is written as `createTime >= readTime`, it will all be judged as read.
 *
 * This type of error appears as "the read text never appears" or "all have been read".
 * It is difficult to tell whether it is an SDK data problem or a judgment logic problem just by looking at the interface.
 */
class ReadReceiptReadTest {

    private val service = ReadReceiptService()

    @Test
    fun earlierMessageIsRead() {
        // The message is read before the other party’s read time →
        assertTrue(service.isRead(messageCreateTime = 1_000, peerReadTime = 2_000))
    }

    @Test
    fun exactSameMillisecondIsRead() {
        // Bounds: The same millisecond must be counted as read.
        // The server-side timestamp accuracy is milliseconds. Using `<` will miss the last one that is read.
        assertTrue(service.isRead(messageCreateTime = 2_000, peerReadTime = 2_000))
    }

    @Test
    fun laterMessageIsUnread() {
        // Message after read time → unread
        assertFalse(service.isRead(messageCreateTime = 3_000, peerReadTime = 2_000))
    }

    @Test
    fun unknownReadTimeMeansUnread() {
        // readTime = 0 means "not read" or "query failed".
        // At this time, no message can be displayed as read - it would rather be displayed as unread than to deceive users.
        assertFalse(service.isRead(messageCreateTime = 1_000, peerReadTime = 0))
        assertFalse(service.isRead(messageCreateTime = 0, peerReadTime = 0))
    }

    @Test
    fun realWorldTimestamps() {
        // Use real-magnitude timestamps to confirm that there are no issues such as digit overflow.
        val now = 1_764_000_000_000L
        assertTrue(service.isRead(now - 60_000, now))
        assertFalse(service.isRead(now + 1, now))
    }
}
