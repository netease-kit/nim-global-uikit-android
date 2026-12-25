package com.netease.yunxin.kit.chatcore.ui.avatar

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 2026-12-24: When the avatar URL of the same entity is updated, the old image cannot be dropped into a text placeholder first and then the new image is loaded. */
class NIMAvatarUrlChangeTest {

    @Test
    fun `头像 URL 变更按实体保留旧图直到新图解码完成`() {
        val source = readSource(
            "android/chatcore/src/main/kotlin/com/netease/yunxin/kit/chatcore/ui/avatar/NIMAvatar.kt",
        )
        assertTrue(source.contains("GlideAvatar(url = url, colorKey = colorKey, modifier = Modifier.fillMaxSize())"))
        assertTrue(source.contains("var bitmap by remember(colorKey) { mutableStateOf<Bitmap?>(null) }"))
        assertTrue("URL 变化仍要触发重新加载", source.contains("LaunchedEffect(url)"))
        assertFalse("不能按 URL 重置 bitmap，否则会闪出文字占位", source.contains("remember(url)"))
    }

    private fun readSource(relativePath: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            if (File(dir, "RULES.md").exists()) return File(dir, relativePath).readText()
            dir = dir.parentFile
        }
        error("找不到仓库根目录")
    }
}
