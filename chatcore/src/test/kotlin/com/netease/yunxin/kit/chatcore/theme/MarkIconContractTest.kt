package com.netease.yunxin.kit.chatcore.theme

import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import com.netease.yunxin.kit.chatcore.theme.token.Icons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Frame (6).svg provided by user 2026-12-23: 16×16 mask cropped stroke icon. */
class MarkIconContractTest {

    @Test
    fun `mark 图标使用新 SVG 的 16 视口与 mask 裁剪描边`() {
        val mark = Icons.mark
        assertEquals(16f, mark.viewportWidth, 0.001f)
        assertEquals(16f, mark.viewportHeight, 0.001f)

        val group = mark.root.single() as VectorGroup
        assertTrue("必须保留 SVG 的 mask clip 路径", group.clipPathData.isNotEmpty())
        val path = group.single() as VectorPath
        assertNull("新图标是描边路径，不能退回旧的实心图标", path.fill)
        assertNotNull(path.stroke)
        assertEquals(2f, path.strokeLineWidth, 0.001f)
    }
}
