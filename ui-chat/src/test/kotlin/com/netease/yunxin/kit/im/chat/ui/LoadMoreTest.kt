package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.im.chat.ui.list.shouldLoadMore
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Load more criteria。
 *
 * ## Why is it necessary to test（2026-12-07）
 *
 * `reverseLayout = true` down「visual top」in**end of array**，The coordinate direction is also reversed。
 * The original judgment reads: `offset + size <= viewportEndOffset`（Compare the top edge to the bottom edge of the screen），
 * in reverseLayout You must be wrong——But**Can't see it on the interface**，
 * Performance is just「It won't load when it reaches the top.」or「Loading before reaching the top」，It is difficult to judge right from wrong with the naked eye。
 *
 * Here, the criterion is extracted into a pure function [shouldLoadMore] Later, they were crucified one by one。
 *
 * ## Coordinate convention（reverseLayout = true）
 *
 * ```
 * ┌─────────────────┐  ← viewportStartOffset（top of screen，usually 0）
 * │  [index 9]      │  ← Visual top，index maximum
 * │  [index 8]      │
 * └─────────────────┘  ← viewportEndOffset（bottom of screen）
 * ```
 *
 * one item「fully visible」= its**top edge**Not beyond the top of the screen → `offset >= viewportStartOffset`。
 */
class LoadMoreTest {

    /** Default parameters for common scenarios：10 item、see last item、viewport top 0*/
    private fun check(
        totalItemsCount: Int = 10,
        lastVisibleIndex: Int? = 9,
        lastVisibleOffset: Int = 0,
        viewportStartOffset: Int = 0,
        hasMore: Boolean = true,
        isLoadingMore: Boolean = false,
    ) = shouldLoadMore(
        totalItemsCount = totalItemsCount,
        lastVisibleIndex = lastVisibleIndex,
        lastVisibleOffset = lastVisibleOffset,
        viewportStartOffset = viewportStartOffset,
        hasMore = hasMore,
        isLoadingMore = isLoadingMore,
    )

    // ─────────────────────────────────────────────
    // Empty state：Shouldn't trigger
    // ─────────────────────────────────────────────

    @Test
    fun `空列表不触发`() {
        assertFalse("totalItemsCount = 0 时没有任何东西可加载", check(totalItemsCount = 0, lastVisibleIndex = null))
    }

    @Test
    fun `没有任何可见项不触发`() {
        assertFalse("还在一帧布局中，visibleItemsInfo 为空", check(lastVisibleIndex = null))
    }

    @Test
    fun `没有更多历史不触发`() {
        assertFalse("hasMore = false 说明已经到底", check(hasMore = false))
    }

    @Test
    fun `正在加载时不重复触发`() {
        assertFalse("isLoadingMore = true 必须挡住，否则一次滚动连发多次请求", check(isLoadingMore = true))
    }

    @Test
    fun `空列表且没有更多 双重条件都不触发`() {
        assertFalse(check(totalItemsCount = 0, lastVisibleIndex = null, hasMore = false))
    }

    // ─────────────────────────────────────────────
    // Location judgment（reverseLayout core）
    // ─────────────────────────────────────────────

    @Test
    fun `最后一项刚好完全可见时触发`() {
        // offset = 0 Indicates that the top edge is exactly at the top of the screen → Entire item is visible
        assertTrue("滑到顶了，应该加载", check(lastVisibleOffset = 0))
    }

    @Test
    fun `最后一项顶边在视口内时触发`() {
        // offset > 0 Indicates that the top edge is below the top of the screen → The entire item is within the viewport
        assertTrue(check(lastVisibleOffset = 120))
    }

    @Test
    fun `最后一项顶边超出屏幕顶部时不触发`() {
        // offset < 0 Indicates that the top edge has slid off the top of the screen → Only part of this item is exposed
        assertFalse("只露出一半就加载，会在手指没滑到位时反复请求", check(lastVisibleOffset = -30))
    }

    @Test
    fun `还没滑到最后一项时不触发`() {
        assertFalse(
            "看到的最后一项是 index 5，说明离顶部还有 4 项",
            check(totalItemsCount = 10, lastVisibleIndex = 5, lastVisibleOffset = 0),
        )
    }

    @Test
    fun `只有一项且完全可见时触发`() {
        assertTrue(check(totalItemsCount = 1, lastVisibleIndex = 0, lastVisibleOffset = 0))
    }

    // ─────────────────────────────────────────────
    // Return：Error criteria for old implementation
    // ─────────────────────────────────────────────

    /**
     * **This is a counterexample written for the old implementation。**
     *
     * old code：`lastVisible.offset + lastVisible.size <= layout.viewportEndOffset`
     *
     * scene：Viewport height 1000、last item offset = 900、size = 150（only exposed 100px）。
     * The old criterion is calculated `900 + 150 = 1050 <= 1000` → false，Not loading。
     * but at this moment，The top edge of that item is within the screen、The bottom edge is outside the screen——What the user sees is「The last item is half exposed」，
     * Exactly the moment it should be loading。
     *
     * The new criterion only looks at the top edge：`900 >= 0` → true，Correct。
     *
     * Note that this use case only verifies「Top edge judgment」this thing，The viewport height does not participate in the calculation。
     */
    @Test
    fun `顶边在视口内就应触发 不看底边`() {
        assertTrue(
            "reverseLayout 下要看顶边是否进了视口，不是看底边是否出了视口",
            check(lastVisibleOffset = 900),
        )
    }

    /**
     * Viewport has top padding（Such as ceiling time bar）time，top edge than `viewportStartOffset` It's completely visible further down.。
     */
    @Test
    fun `有顶部内距时以视口顶为基准`() {
        assertTrue("offset 40 >= 视口顶 32，可见", check(lastVisibleOffset = 40, viewportStartOffset = 32))
        assertFalse("offset 20 < 视口顶 32，被吸顶条遮住了", check(lastVisibleOffset = 20, viewportStartOffset = 32))
    }
}
