package com.netease.yunxin.kit.im.contact.selector.multi

import org.junit.Assert.assertEquals
import org.junit.Test

class MultiPickerMetricsTest {
    @Test
    fun `转发人员选择器高度占屏幕百分之八十`() {
        assertEquals(0.8f, MultiPickerMetrics.SHEET_HEIGHT_RATIO, 0.0001f)
    }

    @Test
    fun `tab 选中横线保持原宽度而非选中横线宽度减半`() {
        assertEquals(1f, MultiPickerMetrics.TAB_INDICATOR_HEIGHT.value, 0.01f)
        assertEquals(0.5f, MultiPickerMetrics.TAB_INDICATOR_UNSELECTED_HEIGHT.value, 0.01f)
    }

    @Test
    fun `最近转发区块的垂直间距由外层统一控制`() {
        // Recently forwarded subcomponents no longer come with top/bottom margin; their top and bottom spacing uses SHEET_GAP.
        // Avoid overlapping with the outer spacing of the search box/Tab to cause excessive visual size.
        assertEquals(16f, MultiPickerMetrics.SHEET_GAP.value, 0.01f)
    }
}
