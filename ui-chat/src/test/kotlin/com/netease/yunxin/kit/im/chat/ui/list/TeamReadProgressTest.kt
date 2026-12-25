package com.netease.yunxin.kit.im.chat.ui.list

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Boundary test of group read progress。
 *
 * ## why -1 and 0 Must distinguish
 *
 * `readCount` / `unReadCount` use **-1 express「Haven't checked yet/Query failed」**，0 express「indeed 0 people」。
 * 2026-12-23 Align old projects `ChatBaseMessageViewHolder`：unknown（-1）or total number of people <=0 Do not display
 * corner mark（Return null），avoid putting「Not found」Misrepresented as「0 People have read」；true 0/8 Still showing empty ring。
 */
class TeamReadProgressTest {

    @Test
    fun unknownCountsHideStatus() {
        // -1 = Haven't checked yet/Query failed：Align old projects all>0 Just show，The unknown does not draw a hollow ring
        assertEquals(null, teamReadProgress(readCount = -1, unReadCount = -1))
        assertEquals(null, teamReadProgress(readCount = -1, unReadCount = 5))
        assertEquals(null, teamReadProgress(readCount = 3, unReadCount = -1))
    }

    @Test
    fun nobodyReadIsZeroNotHidden() {
        // 0 is a legal value：Just sent out，No one read it。To show empty rings
        assertEquals(0f, teamReadProgress(readCount = 0, unReadCount = 8)!!, 0.001f)
    }

    @Test
    fun allReadIsOne() {
        assertEquals(1f, teamReadProgress(readCount = 8, unReadCount = 0)!!, 0.001f)
    }

    @Test
    fun partialReadIsRatio() {
        // 3 / (3+5) = 0.375
        assertEquals(0.375f, teamReadProgress(readCount = 3, unReadCount = 5)!!, 0.001f)
    }

    @Test
    fun emptyGroupHidesStatus() {
        // Member data is not synchronized/No receipt data：total number of people <=0 Do not display（Align old projects all<=0 Do not display）
        assertEquals(null, teamReadProgress(readCount = 0, unReadCount = 0))
    }

    @Test
    fun singleMemberRead() {
        // Apart from myself, the only person in the group is 1 people，and read
        assertEquals(1f, teamReadProgress(readCount = 1, unReadCount = 0)!!, 0.001f)
    }

    @Test
    fun largeGroupRatio() {
        // 99 crowd，50 People have read
        val p = teamReadProgress(readCount = 50, unReadCount = 49)!!
        assertEquals(50f / 99f, p, 0.001f)
    }
}
