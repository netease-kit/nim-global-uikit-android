package com.netease.yunxin.kit.im.chat.ui.bubble

import org.junit.Assert.assertEquals
import org.junit.Test

/** User 2026-12-23 Confirmed file type icon mapping。*/
class FileTypeIconTest {

    @Test
    fun `扩展名映射到六种文件图标`() {
        assertEquals(FileIconType.Pdf, fileIconTypeOf("report.pdf"))
        assertEquals(FileIconType.Xls, fileIconTypeOf("sheet.xls"))
        assertEquals(FileIconType.Xls, fileIconTypeOf("sheet.xlsx"))
        assertEquals(FileIconType.Ppt, fileIconTypeOf("slides.ppt"))
        assertEquals(FileIconType.Ppt, fileIconTypeOf("slides.pptx"))
        assertEquals(FileIconType.Word, fileIconTypeOf("letter.doc"))
        assertEquals(FileIconType.Word, fileIconTypeOf("letter.docx"))
        assertEquals(FileIconType.Text, fileIconTypeOf("notes.txt"))
    }

    @Test
    fun `类型判断忽略大小写并取最后一个扩展名`() {
        assertEquals(FileIconType.Pdf, fileIconTypeOf("REPORT.PDF"))
        assertEquals(FileIconType.Text, fileIconTypeOf("archive.pdf.txt"))
        assertEquals(FileIconType.All, fileIconTypeOf("archive.tar.gz"))
    }

    @Test
    fun `未知类型和无扩展名统一使用 all`() {
        assertEquals(FileIconType.All, fileIconTypeOf("archive.zip"))
        assertEquals(FileIconType.All, fileIconTypeOf("clip.mp4"))
        assertEquals(FileIconType.All, fileIconTypeOf("contract.csv"))
        assertEquals(FileIconType.All, fileIconTypeOf("notes.md"))
        assertEquals(FileIconType.All, fileIconTypeOf("README"))
        assertEquals(FileIconType.All, fileIconTypeOf(".gitignore"))
        assertEquals(FileIconType.All, fileIconTypeOf(""))
    }
}
