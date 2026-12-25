package com.netease.yunxin.kit.chatcore.theme

import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import com.netease.yunxin.kit.chatcore.theme.token.FileTypeIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Conversion guard for six file types SVG provided by user 2026-12-23. */
class FileTypeIconContractTest {

    private val icons = mapOf(
        "PDF" to FileTypeIcons.pdf,
        "XLS" to FileTypeIcons.xls,
        "ppt" to FileTypeIcons.ppt,
        "WORD" to FileTypeIcons.word,
        "Text" to FileTypeIcons.text,
        "all" to FileTypeIcons.all,
    )

    @Test
    fun `六枚文件类型图标使用 46x42 视口并保留页面 mask`() {
        icons.forEach { (name, icon) ->
            assertEquals("$name viewportWidth", 46f, icon.viewportWidth, 0.001f)
            assertEquals("$name viewportHeight", 42f, icon.viewportHeight, 0.001f)
            val page = icon.root.first() as VectorGroup
            assertTrue("$name 缺少页面 mask", page.clipPathData.isNotEmpty())
            assertTrue("$name 缺少四段色带", page.count { it is VectorPath } >= 4)
        }
        assertEquals("六种类型不能复用同一张图", 6, icons.values.toSet().size)
    }
}
