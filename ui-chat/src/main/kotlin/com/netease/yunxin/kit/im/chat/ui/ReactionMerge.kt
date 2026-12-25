package com.netease.yunxin.kit.im.chat.ui

/**
 * **Remote incremental merge** rules for expression responses (Reaction).
 *
 * ## Why extract it separately?
 *
 * This logic was originally written in `ChatViewModel`, but it:
 * - Do not read or write any ViewModel fields
 * - Does not touch the SDK / Android runtime
 * - only do pure calculations of "list + a change → new list"
 *
 * The advantage of extracting it is that it is **measured** (not dependent on Application/Service) and **you can see the rules clearly at a glance**.
 *
 * ## Core: precise addition and deletion according to operatorId, not numerical addition and subtraction
 *
 * The bottom layer of the old project `MessageReactionState` is `LinkedHashSet<operatorId>`:
 * ```java
 * add(comment): comments.add(comment) // Press (operatorId,index) first to remove duplicates
 * remove(operatorId, index): Delete the one that matches both
 * summarize(): operatorId set size of each index = number of people
 * ```
 *
 * Reason for this: **Just adding and subtracting numbers will miscalculate when notifications are lost**.
 * ```
 * Both A and B are clicked ❤ → The local number should be count=2, operators={A,B}
 * If ADD of B is missed → local count=1, operators={A}
 * Cancel after receiving A → Delete A → operators={} → Expression disappears ✅ Correct
 *                   If count-1 → 0 → is used, it will also disappear, but the reason is different.
 * And if the missing ADD is A, receive B and cancel → delete B (it didn’t exist in the first place) → unchanged ✅
 *                   If you use count-1 → subtract your own ❌
 * ```
 *
 * ## Cooperation with local optimistic updates
 *
 * The expression of this endpoint is optimistically added first (plugging itself into operators), and the SDK will push back the ADD notification later.
 * If you are notified to stuff yourself again, `Set` will naturally remove duplicates → **No additional judgment of `bySelf && mine`** is required.
 * This is also an incidental benefit obtained by using Set in old projects.
 */
internal object ReactionMerge {

    /**
     * Merge a remote change into the current aggregate list.
     *
     * @param current The aggregation result of the current message
     * @param index changed expression index
     * @param operatorId Who triggered the change (`operatorId` in SDK notification)
     * @param added true = ADD notification, false = REMOVE notification
     * @return new aggregate list (no modification of input parameters)
     */
    fun apply(
        current: List<ReactionItem>,
        index: Long,
        operatorId: String,
        added: Boolean,
    ): List<ReactionItem> {
        if (operatorId.isBlank()) return current
        val existing = current.firstOrNull { it.index == index }

        if (added) return applyAdd(current, existing, index, operatorId)
        return applyRemove(current, existing, index, operatorId)
    }

    private fun applyAdd(
        current: List<ReactionItem>,
        existing: ReactionItem?,
        index: Long,
        operatorId: String,
    ): List<ReactionItem> {
        if (existing == null) {
            //
            return current + ReactionItem(index = index, operators = setOf(operatorId))
        }
        // Set naturally deduplicates: duplicate ADD (own optimistic update + notification echo) will not change
        if (operatorId in existing.operators) return current
        return current.map {
            if (it.index == index) {
                it.copy(operators = it.operators + operatorId)
            } else {
                it
            }
        }
    }

    private fun applyRemove(
        current: List<ReactionItem>,
        existing: ReactionItem?,
        index: Long,
        operatorId: String,
    ): List<ReactionItem> {
        if (existing == null) return current
        // This person was not in the set to begin with: either his own cancellation echo (deleted in the optimistic update),
        // Or not receiving his ADD at all. In both cases, one should not touch others.
        if (operatorId !in existing.operators) return current

        val next = existing.operators - operatorId
        return if (next.isEmpty()) {
            // "❤ 0" should not appear on the interface
            current.filterNot { it.index == index }
        } else {
            current.map {
                if (it.index == index) it.copy(operators = next) else it
            }
        }
    }
}
