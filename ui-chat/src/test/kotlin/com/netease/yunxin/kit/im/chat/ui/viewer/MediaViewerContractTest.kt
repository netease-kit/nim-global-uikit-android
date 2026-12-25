package com.netease.yunxin.kit.im.chat.ui.viewer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Regression contract for viewer fix。
 *
 * The viewer has no injectable UI test host，Three connections are locked here that cannot be rolled back.：
 * - Full screen floating layer only in life cycle effect Register once，Clean up on exit；
 * - The video page consumes the safe area by itself and displays the loading/buffer indication；
 * - Progress polling is not paused/Finished isPlaying Judgment of early termination。
 */
class MediaViewerContractTest {

    @Test
    fun `视频准备中或缓冲中显示加载指示`() {
        assertTrue(shouldShowVideoLoading(isPrepared = false, isBuffering = false, hasError = false))
        assertTrue(shouldShowVideoLoading(isPrepared = true, isBuffering = true, hasError = false))
        assertFalse(shouldShowVideoLoading(isPrepared = true, isBuffering = false, hasError = false))
        assertFalse(shouldShowVideoLoading(isPrepared = false, isBuffering = true, hasError = true))
    }

    @Test
    fun `全屏浮层按生命周期注册并在离开时清理`() {
        val screen = readSource("android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/ChatScreen.kt")
        assertTrue(screen.contains("rememberUpdatedState(floatLayersComposable)"))
        assertTrue(screen.contains("DisposableEffect(Unit)"))
        assertTrue(screen.contains("clearFullScreenOverlay?.invoke()"))
        assertFalse(
            "不得在组合期间直接再次 show，否则会持续写宿主状态",
            screen.contains("fullScreenOverlay(floatLayersComposable)"),
        )

        val demo = readSource("android/imkit-os-demo/src/main/kotlin/com/netease/yunxin/kit/im/os/demo/route/AppNavHost.kt")
        assertTrue(demo.contains("clearFullScreenOverlay = { fullScreenOverlay.dismiss() }"))
    }

    @Test
    fun `视频页消费安全区并展示加载指示`() {
        val screen = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/viewer/VideoPlayerScreen.kt",
        )
        assertTrue(screen.contains("safeDrawingPadding()"))
        assertTrue(screen.contains("CircularProgressIndicator"))
        assertTrue(screen.contains("shouldShowVideoLoading(state.isPrepared, state.isBuffering, state.hasError)"))
    }

    @Test
    fun `视频缓冲监听与长生命周期进度轮询`() {
        val state = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/viewer/VideoPlayerState.kt",
        )
        assertTrue(state.contains("var isBuffering"))
        assertTrue(state.contains("MEDIA_INFO_BUFFERING_START"))
        assertTrue(state.contains("MEDIA_INFO_BUFFERING_END"))
        assertFalse(state.contains("while (isActive && isPlaying)"))
        assertTrue(state.contains("while (isActive)"))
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
