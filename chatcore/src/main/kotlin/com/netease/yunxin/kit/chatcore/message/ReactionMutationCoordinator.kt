package com.netease.yunxin.kit.chatcore.message

/**
 * Quick comment The raw key of mutation is exclusive and the token life cycle.
 *
 * This class does not call the SDK, nor does it save the UI overlay; it only guarantees that the old callback cannot release the lock held by the new operation.
 */
class ReactionMutationCoordinator {
    class Token internal constructor(val value: Long) {
        override fun toString(): String = "ReactionMutationToken($value)"
    }

    private var nextToken = 0L
    private val active = linkedMapOf<Token, Set<RawReactionKey>>()

    /** An operation must occupy all raw keys as a whole and cannot be partially successful. */
    @Synchronized
    fun tryAcquire(rawKeys: Set<RawReactionKey>): Token? {
        if (rawKeys.isEmpty()) return null
        if (active.values.any { held -> held.any(rawKeys::contains) }) return null
        val token = Token(++nextToken)
        active[token] = rawKeys.toSet()
        return token
    }

    /** The lock is released only when the token itself is still active. */
    @Synchronized
    fun release(token: Token): Boolean = active.remove(token) != null

    @Synchronized
    fun isActive(token: Token): Boolean = token in active

    @Synchronized
    fun activeRawKeys(): Set<RawReactionKey> = active.values.flatten().toSet()
}
