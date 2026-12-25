package com.netease.yunxin.kit.im.chat.ui.media

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** User 2026-12-24：The photo entrance supports taking photos/Video，Press return MIME Send corresponding type；Album videos can no longer be sent as pictures。*/
class CameraMediaDispatchTest {

    @Test
    fun `相机返回 MIME 优先决定媒体类型 缺失时才用入口兜底`() {
        assertTrue(isVideoCaptureMime("video/mp4", fallbackIsVideo = false))
        assertTrue(isVideoCaptureMime("VIDEO/MP4", fallbackIsVideo = false))
        assertFalse(isVideoCaptureMime("image/jpeg", fallbackIsVideo = true))
        assertTrue(isVideoCaptureMime(null, fallbackIsVideo = true))
        assertFalse(isVideoCaptureMime(null, fallbackIsVideo = false))
        assertTrue(isVideoCaptureMime("application/octet-stream", fallbackIsVideo = true))
    }

    @Test
    fun `拍照入口先选择拍照或录像`() {
        val composer = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/ChatComposerArea.kt",
        )
        assertTrue(composer.contains("captureChoiceVisible = true"))
        assertTrue(composer.contains("ChatCaptureChoiceSheet("))
        assertTrue(composer.contains("media.takePhoto()"))
        assertTrue(composer.contains("media.recordVideo()"))
    }

    @Test
    fun `相机返回结果经统一分派按 MIME 发图片或视频`() {
        val camera = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/media/CameraCapture.kt",
        )
        assertTrue(camera.contains("ActivityResultContracts.CaptureVideo()"))
        assertFalse(camera.contains("ActivityResultContracts.TakeVideo()"))
        assertTrue(camera.contains("context.contentResolver.getType(uri)"))
        assertTrue(camera.contains("fallbackIsVideo = false"))
        assertTrue(camera.contains("fallbackIsVideo = true"))
        assertTrue(camera.contains("vm.sendVideo(path = path, durationMs = durationMs, width = 0, height = 0)"))
        assertTrue(camera.contains("vm.sendImages(listOf(path))"))
    }

    @Test
    fun `相册保留 MediaInfo 类型并把视频送 sendVideo`() {
        val album = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/media/AlbumPicker.kt",
        )
        val actions = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/media/ChatMediaActions.kt",
        )
        assertTrue(album.contains("onPick: (List<PickedMedia>) -> Unit"))
        assertTrue(album.contains("it.toPickedMedia()"))
        assertFalse("相册不能只回传路径", album.contains("onPick(paths)"))
        assertFalse("相册不能再一律走 sendImages", actions.contains("onPick = vm::sendImages"))
        assertTrue(actions.contains("sendAlbumPicked(picked, vm, onHint)"))
        assertTrue(actions.contains("if (images.isNotEmpty())"))
        assertTrue(actions.contains("vm.sendVideo("))
        assertTrue(actions.contains("it.durationMs"))
    }

    @Test
    fun `视频时长按毫秒透传 SDK 不能 ceil 成秒`() {
        val service = readSource(
            "android/chatcore/src/main/kotlin/com/netease/yunxin/kit/chatcore/message/MessageService.kt",
        )
        assertTrue(service.contains("durationMs.toInt()"))
        assertFalse(service.contains("ceilToSecond(durationMs)"))
    }

    @Test
    fun `Android 13 相册权限同时检查图片与视频`() {
        val album = readSource(
            "android/ui-chat/src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/media/AlbumPicker.kt",
        )
        assertTrue(album.contains("Manifest.permission.READ_MEDIA_IMAGES"))
        assertTrue(album.contains("Manifest.permission.READ_MEDIA_VIDEO"))
        assertTrue(album.contains("READ_MEDIA_IMAGES) ==\n            PackageManager.PERMISSION_GRANTED &&"))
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
