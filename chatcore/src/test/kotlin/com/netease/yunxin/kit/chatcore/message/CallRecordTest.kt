package com.netease.yunxin.kit.chatcore.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * CDR raw JSON parsing.
 *
 * ## Why it is necessary to test
 *
 * 2026-12-11 The root cause of the online problem "call message cannot be displayed":
 * The new project only judges `attachment is V2NIMMessageCallAttachment`,
 * However, the **real bill is a custom message + raw JSON**, and the judgment will never be established → "Not supported" will be displayed.
 *
 * Real format (same model as old project `NERTCCallAttachment.parseData`):
 * ```json
 * {"type": 1, "status": 1, "durations": [{"accid": "a", "duration": 30}]}
 * ```
 */
class CallRecordTest {

    @Test
    fun `音频通话-完成`() {
        val info = CallRecord.parse(
            """{"type":1,"status":1,"durations":[{"accid":"a","duration":30}]}""",
        )
        assertNotNull("这是话单，必须能解析", info)
        assertEquals(CallRecord.Kind.AUDIO, info!!.kind)
        assertEquals(CallRecord.Status.COMPLETE, info.status)
        assertEquals(30_000L, info.durationMs)
    }

    @Test
    fun `视频通话-拒绝`() {
        val info = CallRecord.parse(
            """{"type":2,"status":3,"durations":[]}""",
        )
        assertEquals(CallRecord.Kind.VIDEO, info!!.kind)
        assertEquals(CallRecord.Status.REJECTED, info.status)
        assertEquals("没接通，时长为 0", 0L, info.durationMs)
    }

    @Test
    fun `取最长 duration - 不取第一条`() {
        // When disconnected and reconnected, only part of the duration of one side may be lost. Taking the maximum value is more stable.
        val info = CallRecord.parse(
            """{"type":1,"status":1,"durations":[
                {"accid":"a","duration":5},
                {"accid":"b","duration":42}
            ]}""",
        )
        assertEquals(42_000L, info!!.durationMs)
    }

    @Test
    fun `status 全覆盖`() {
        fun st(v: Int) = CallRecord.parse("""{"type":1,"status":$v}""")!!.status
        assertEquals(CallRecord.Status.COMPLETE, st(1))
        assertEquals(CallRecord.Status.CANCELED, st(2))
        assertEquals(CallRecord.Status.REJECTED, st(3))
        assertEquals(CallRecord.Status.TIMEOUT, st(4))
        assertEquals(CallRecord.Status.BUSY, st(5))
        assertEquals("未知状态兜底", CallRecord.Status.UNKNOWN, st(99))
    }

    @Test
    fun `非通话 type 不算话单`() {
        // The call note type is only 1 audio/2 video; other types are other customized messages.
        // It cannot be used as a call ticket (the root cause of the misjudgment of merged and forwarded 101 on 2026-12-16).
        assertNull(CallRecord.parse("""{"type":9,"status":1}"""))
    }

    @Test
    fun `合并转发 type101 不被话单误判`() {
        // Real merge forwarding raw (taken from demo database): must return null,
        // Let mapCustom proceed with ForwardedHistoryRecord.parse.
        val raw = """{"type":101,"data":{"sessionId":"s","sessionName":"项目群","abstracts":[]}}"""
        assertNull("101 是合并转发，不是话单", CallRecord.parse(raw))
    }

    @Test
    fun `缺 type 字段不算话单`() {
        assertNull(
            "没有 type 就不是话单，不能误伤普通自定义消息",
            CallRecord.parse("""{"foo":"bar"}"""),
        )
    }

    @Test
    fun `空与坏 JSON 返回 null 不崩`() {
        assertNull(CallRecord.parse(null))
        assertNull(CallRecord.parse(""))
        assertNull(CallRecord.parse("   "))
        assertNull(CallRecord.parse("not json"))
        assertNull(CallRecord.parse("{"))
    }

    @Test
    fun `没有 durations 字段时长为 0`() {
        val info = CallRecord.parse("""{"type":1,"status":1}""")
        assertEquals(0L, info!!.durationMs)
    }

    // ══ fromAttachment (SDK strongly typed path, **main path**) ════════

    @Test
    fun `fromAttachment - 音频完成`() {
        val info = CallRecord.fromAttachment(
            type = 1,
            status = 1,
            durations = listOf("a" to 30),
        )
        assertEquals(CallRecord.Kind.AUDIO, info.kind)
        assertEquals(CallRecord.Status.COMPLETE, info.status)
        assertEquals(30_000L, info.durationMs)
    }

    @Test
    fun `fromAttachment - 视频拒绝`() {
        val info = CallRecord.fromAttachment(type = 2, status = 3, durations = emptyList())
        assertEquals(CallRecord.Kind.VIDEO, info.kind)
        assertEquals(CallRecord.Status.REJECTED, info.status)
        assertEquals(0L, info.durationMs)
    }

    @Test
    fun `fromAttachment - 取最长 duration`() {
        val info = CallRecord.fromAttachment(
            type = 1,
            status = 1,
            durations = listOf("a" to 5, "b" to 42),
        )
        assertEquals(42_000L, info.durationMs)
    }

    @Test
    fun `fromAttachment - durations 为 null 时长为 0`() {
        val info = CallRecord.fromAttachment(type = 1, status = 1, durations = null)
        assertEquals(0L, info.durationMs)
    }

    @Test
    fun `fromAttachment - type 未知时 kind 为 UNKNOWN`() {
        val info = CallRecord.fromAttachment(type = 9, status = 1, durations = null)
        assertEquals(CallRecord.Kind.UNKNOWN, info.kind)
    }

    @Test
    fun `fromAttachment - type 必须被读取 否则没有图标`() {
        // Regression: This failure indicates that mapCall only reads durations again.
        // The user will see "only [Call] without icon".
        val audio = CallRecord.fromAttachment(type = 1, status = 1, durations = null)
        val video = CallRecord.fromAttachment(type = 2, status = 1, durations = null)
        assertEquals("type=1 必须是音频", CallRecord.Kind.AUDIO, audio.kind)
        assertEquals("type=2 必须是视频", CallRecord.Kind.VIDEO, video.kind)
    }

    @Test
    fun `fromAttachment - status 必须被读取 否则没有文案`() {
        // Regression: This failure indicates that mapCall only reads durations again.
        // Users will see "Only [Call] without status copy".
        assertEquals(
            CallRecord.Status.CANCELED,
            CallRecord.fromAttachment(type = 1, status = 2, durations = null).status,
        )
        assertEquals(
            CallRecord.Status.BUSY,
            CallRecord.fromAttachment(type = 1, status = 5, durations = null).status,
        )
    }
}
