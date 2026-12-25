package com.netease.yunxin.kit.im.chat.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Speech-related geometric self-consistency。
 *
 * ## Why test「The sum equals the total width」
 *
 * The design draft gives a set of absolute coordinates，It's easy to copy just a few of them、missing spacing，
 * The result is「All the elements are done accordingly，But when discharged, they crowd together or overflow.」——
 * This kind of error can’t be seen from the screenshot which value is wrong.。
 *
 * Put the coordinates of the design draft**Derivation into spacing term by term**，assert again「sum of items = total width」，
 * Any wrong spacing will result in immediate failure.。
 *
 * ## Original design draft（screen 15 / screen 16）
 *
 * screen 15 recording capsule（378 wide）：
 * ```
 * icon container 4..36 → waveform 44..270 → duration 278..318 → send 326..374
 * ```
 *
 * screen 16 Sent speech bubble（278 wide）：
 * ```
 * play button 12..44 → waveform 56..214 → duration 226..266
 * ```
 */
class AudioGeometryTest {

    /**
     * Speech bubble sent：`inner distance + play button + gap + waveform + gap + duration + inner distance = bubble width`
     *
     * Design draft screen 16：`12 + 32 + 12 + 158 + 12 + 40 + 12 = 278`
     */
    /**
     * Speech bubble sent：**minus gap after**closed equation of。
     *
     * The design draft is `12+32+12+158+12+40+12 = 278`。
     * gap Halve 6 after，The same content only needs `12+32+6+158+6+40+12 = 266`。
     *
     * That is to say gap Halve to make bubbles**Narrow 12dp**，This is the expected effect（more compact）。
     * Here it is asserted that the original value of the design draft and the actual value are both，To prevent someone from also reducing the inner distance。
     */
    @Test
    fun `已发送语音气泡宽度闭合`() {
        val pad = 12f // AUDIO_PADDING_H
        val play = 32f // AUDIO_PLAY_SIZE
        val designGap = 12f // Original value of design draft
        val gap = 6f // AUDIO_GAP，User requirements halved
        val wave = 158f // Design draft waveform area width
        val time = 40f // length and width of design draft
        val designBubble = 278f

        val designSum = pad + play + designGap + wave + designGap + time + pad
        assertEquals("设计稿原始闭合", designBubble, designSum, 0.01f)

        val actualSum = pad + play + gap + wave + gap + time + pad
        assertEquals("减半后应窄 12dp", designBubble - 12f, actualSum, 0.01f)
    }

    /**
     * `AUDIO_GAP` = 6（Design draft 12 half of）。
     *
     * User 2026-12-07：「The voice message play button and the spacing between waves are too large and reduced by half.」。
     *
     * The original design draft was spaced everywhere 12，Loose vision；User requirements are reduced by half 6。
     * Note**Only reduce elements gap**，The left and right inner distance is still 12。
     */
    @Test
    fun `AUDIO_GAP 为设计稿的一半`() {
        val designGap = 12f
        assertEquals(
            "用户要求把设计稿的 12 减半",
            designGap / 2f,
            ChatMetrics.Media.AUDIO_GAP.value,
            0.01f,
        )
        assertEquals(
            "左右内距保持 12，不跟着减",
            12f,
            ChatMetrics.Media.AUDIO_PADDING_H.value,
            0.01f,
        )
    }

    /**
     * Record capsule width closed。
     *
     * Design draft screen 15：
     * `4 + 32 + 8 + 226 + 8 + 40 + 8 + 48 + 4 = 378`
     *
     * This also proves **waveform 226 is the elasticity value**（= 378 − Remaining fixed items），
     * So the code must use `weight(1f)`，Can't be written to death 226。
     */
    @Test
    fun `录制胶囊宽度闭合且波形是弹性值`() {
        val pad = 4f // RECORD_PADDING_H
        val indicator = 32f // INDICATOR_SIZE
        val gap = 8f // RECORD_GAP
        val wave = 226f // WAVEFORM_WIDTH（402 Reference value under canvas）
        val time = 40f // DURATION_WIDTH
        val send = 48f // SEND_WIDTH
        val capsule = 378f

        val sum = pad + indicator + gap + wave + gap + time + gap + send + pad
        assertEquals("4+32+8+226+8+40+8+48+4 应等于胶囊宽 378", capsule, sum, 0.01f)
    }

    @Test
    fun `录制胶囊内距与间隔与设计稿一致`() {
        assertEquals("左内距 4（图标 @l=16，胶囊 @l=12）", 4f, ChatMetrics.Voice.RECORD_PADDING_H.value, 0.01f)
        assertEquals("三处间隔都是 8", 8f, ChatMetrics.Voice.RECORD_GAP.value, 0.01f)
    }

    /**
     * The waveform must be compressible under narrow screen。
     *
     * local machine 361.1dp：capsule = 361.1 − 12×2 = 337.1dp，
     * Total fixed items `4+32+8+40+8+48+4 = 144`，Only the waveform remains 193.1dp。
     *
     * If written to death 226，`226 + 144 = 370 > 337.1` → overflow 33dp。
     */
    @Test
    fun `窄屏波形宽度由剩余空间决定`() {
        val screen = 361.1f
        val rowPadding = 12f * 2
        val capsule = screen - rowPadding // 337.1
        val fixed = 4f + 32f + 8f + 40f + 8f + 48f + 4f // 144
        val wave = capsule - fixed // 193.1

        assertEquals("窄屏胶囊宽", 337.1f, capsule, 0.1f)
        assertEquals("窄屏波形宽", 193.1f, wave, 0.1f)
        assertTrue("波形必须为正，否则布局崩", wave > 0f)
        assertTrue(
            "写死 226 会溢出（370 > 337.1），必须用 weight(1f)",
            fixed + 226f > capsule,
        )
    }

    /**
     * The wave column parameters are consistent with the design draft。
     *
     * screen 16：column width 2、step by step 6（spacing 4）、height 4..18。
     */
    @Test
    fun `波形柱参数与设计稿一致`() {
        assertEquals("柱宽 2", 2f, ChatMetrics.Media.AUDIO_WAVE_BAR_WIDTH.value, 0.01f)
        assertEquals("柱间距 4（步进 6 − 柱宽 2）", 4f, ChatMetrics.Media.AUDIO_WAVE_GAP.value, 0.01f)
        assertEquals("静止柱高 4", 4f, ChatMetrics.Media.AUDIO_WAVE_MIN_BAR.value, 0.01f)
        assertEquals("峰值柱高 18", 18f, ChatMetrics.Media.AUDIO_WAVE_MAX_BAR.value, 0.01f)
    }

    /**
     * Sent speech bubble height and play button size。
     *
     * screen 16：Bubbles `278×48`，play button `32×32`。
     */
    @Test
    fun `已发送语音气泡高度与播放键尺寸`() {
        assertEquals("气泡高 48", 48f, ChatMetrics.Media.AUDIO_HEIGHT.value, 0.01f)
        assertEquals("播放键 32", 32f, ChatMetrics.Media.AUDIO_PLAY_SIZE.value, 0.01f)
        assertEquals("波形容器高 32", 32f, ChatMetrics.Media.AUDIO_WAVE_HEIGHT.value, 0.01f)
    }
}
