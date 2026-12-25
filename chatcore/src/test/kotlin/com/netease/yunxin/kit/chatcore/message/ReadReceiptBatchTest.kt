package com.netease.yunxin.kit.chatcore.message

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Test of group read batching logic.
 *
 * ## Why it is necessary to measure the "number of batches"
 *
 * SDK `getTeamMessageReceipts` Single limit **50**, if exceeded, `191001` will be returned
 * (Wrong usage posture).This restriction cannot be discovered without looking at the code, but once stepped on:
 * - When the message list exceeds 50 messages, **all messages after the 51st message will have no read status**
 * - The performance is "the first 50 items have been read, but none of the following items have been read", which looks like they were lost randomly.
 *
 * Boundaries such as `size % 50` are most easily written incorrectly as `size / 50`
 * (100 items will be counted as 2 batches correct, but 101 items will be counted as 2 batches and 1 item will be missed).
 *
 * So here are four key boundaries fixed.
 */
class ReadReceiptBatchTest {

    private val service = ReadReceiptService()

    @Test
    fun emptyNeedsNoBatch() {
        assertEquals("没有消息不该发请求", 0, service.splitBatches(0))
    }

    @Test
    fun negativeIsTreatedAsEmpty() {
        // Defensive: The caller should not pass a negative number, but it cannot crash if it does.
        assertEquals(0, service.splitBatches(-1))
    }

    @Test
    fun singleMessageIsOneBatch() {
        assertEquals(1, service.splitBatches(1))
    }

    @Test
    fun exactlyFiftyIsOneBatch() {
        // It's exactly equal to the upper limit, so we shouldn't allocate more batches.
        assertEquals(1, service.splitBatches(50))
    }

    @Test
    fun fiftyOneNeedsTwoBatches() {
        // The most typical boundary: if there is one more item, you have to send another request
        // Writing size/50 will get 1 - item 51 will never get read
        assertEquals(2, service.splitBatches(51))
    }

    @Test
    fun oneHundredIsTwoBatches() {
        assertEquals(2, service.splitBatches(100))
    }

    @Test
    fun oneHundredOneIsThreeBatches() {
        assertEquals(3, service.splitBatches(101))
    }

    @Test
    fun twoHundredIsFourBatches() {
        // Common historical message magnitudes for one session
        assertEquals(4, service.splitBatches(200))
    }
}
