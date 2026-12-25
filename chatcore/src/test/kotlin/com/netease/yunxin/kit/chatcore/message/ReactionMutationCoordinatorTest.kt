package com.netease.yunxin.kit.chatcore.message

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReactionMutationCoordinatorTest {
    private val key = RawReactionKey(
        messageRefer = ReactionMessageRefer("m1", "s1"),
        operatorId = "u1",
        rawIndex = 2_000_001L,
    )

    @Test
    fun `same raw key cannot be acquired twice`() {
        val coordinator = ReactionMutationCoordinator()
        val first = coordinator.tryAcquire(setOf(key))
        assertNotNull(first)
        assertFalse(coordinator.tryAcquire(setOf(key)) != null)
    }

    @Test
    fun `old token release cannot release new token`() {
        val coordinator = ReactionMutationCoordinator()
        val old = coordinator.tryAcquire(setOf(key))!!
        assertTrue(coordinator.release(old))
        val current = coordinator.tryAcquire(setOf(key))!!
        assertFalse(coordinator.release(old))
        assertTrue(coordinator.isActive(current))
    }

    @Test
    fun `multiple keys are acquired atomically`() {
        val coordinator = ReactionMutationCoordinator()
        val secondKey = key.copy(rawIndex = 2_000_002L)
        val first = coordinator.tryAcquire(setOf(key, secondKey))!!
        assertFalse(coordinator.tryAcquire(setOf(secondKey)) != null)
        assertTrue(coordinator.release(first))
    }
}
