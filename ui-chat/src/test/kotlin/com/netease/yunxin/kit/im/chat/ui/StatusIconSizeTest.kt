package com.netease.yunxin.kit.im.chat.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Message status area（spin in circles / failed / Read double check）icon size constraints。
 *
 * ## Why is this test needed?
 *
 * User 2026-12-14：
 * > 「Sending failed icon is too big，Keep the same size as the read and unread icons」
 *
 * These three icons appear one after another in the same column（Send transit circle → Successful double hook / Failure exclamation mark），
 * **If the size is inconsistent, the position will be obviously misaligned.**——Users can see it at a glance「That red dot is bigger than the next one」。
 *
 * The previous failure icon was taken from the old project 20dp，And this project goes around in circles、Both hooks are 16dp，
 * So the icon will suddenly become larger when it fails.。this is not「Old project pair/New project wrong」，
 * Rather**Old engineering 20dp Established in its own layout，move to 16dp The layout is awkward**。
 *
 * This test「The three must be equal」pin，Anyone who changes one of them in the future will fail.。
 */
class StatusIconSizeTest {

    /**
     * The three status icons must be the same size。
     *
     * If it really needs to be different in the future（For example, the design draft clearly requires），
     * It needs to be changed together with this test，and write down the reason in the comments——
     * This is at least「change consciously」，Rather than being careful again。
     */
    @Test
    fun `转圈 失败 已读 三个图标尺寸一致`() {
        val status = ChatMetrics.Row.STATUS_ICON_SIZE.value
        val failed = ChatMetrics.Row.FAILED_ICON_SIZE.value
        val read = ChatMetrics.Row.READ_ICON_SIZE.value

        assertEquals("发送中转圈 与 已读双勾 应同尺寸", status, read, 0.01f)
        assertEquals("发送失败叹号 与 已读双勾 应同尺寸", failed, read, 0.01f)
    }

    /**
     * Take the size 16dp explicit confirmation of。
     *
     * Assert values individually，avoid「Change all three to 20 also passed」。
     * 16dp source：old project `chat_base_message_view_holder.xml` of
     * `messageStatus` Yes 16dp，with user-provided `icon/read.svg`（viewBox 16）consistent。
     */
    @Test
    fun `状态图标基准尺寸为 16dp`() {
        assertEquals(16f, ChatMetrics.Row.READ_ICON_SIZE.value, 0.01f)
        assertEquals(16f, ChatMetrics.Row.STATUS_ICON_SIZE.value, 0.01f)
        assertEquals(16f, ChatMetrics.Row.FAILED_ICON_SIZE.value, 0.01f)
    }
}
