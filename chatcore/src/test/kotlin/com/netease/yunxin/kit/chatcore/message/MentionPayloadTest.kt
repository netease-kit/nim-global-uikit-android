/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The **directed push target** of the sent payload converges.
 *
 * ## Why should this piece be measured separately?
 *
 * There is an inconspicuous rule in the old project `AitManager.getAitTeamMember()`:
 * As long as "everyone" is included in @, `pushList` will clear out other people and leave only `ait_all`.
 *
 * The consequence of missing it is not "the function is not implemented", but **repeated push**——
 * When the user @everyone + @Zhang San at the same time, Zhang San will receive two reminders.
 * This kind of problem does not report an error during compilation and cannot be seen with the naked eye. You can only know it by reading the source code of old projects.
 *
 * Note: Convergence only affects "who to push to" and does not affect highlighting.
 * All @ blocks are still intact in `aitJson`.
 */
class MentionPayloadTest {

    private fun draftWith(vararg names: Pair<String, String>): AitDraft {
        val d = AitDraft()
        // Arrange "@name" in the text in sequence, and the positions are accumulated
        var pos = 0
        names.forEach { (account, name) ->
            d.addMember(account, name, pos)
            pos += 1 + name.length + 1 // "@" + name + " "
        }
        return d
    }

    // ── Core Rules: @Everyone takes priority ──

    @Test
    fun `只 @一个普通人 - 推送目标就是他自己`() {
        val d = draftWith("zhangsan" to "张三")
        val payload = MentionPayload.from(d)

        assertNotNull(payload)
        assertEquals(listOf("zhangsan"), payload!!.accountIds)
    }

    @Test
    fun `只 @所有人 - 推送目标只有 ait_all`() {
        val d = draftWith(MentionPayload.ACCOUNT_ALL to "所有人")
        val payload = MentionPayload.from(d)

        assertNotNull(payload)
        assertEquals(listOf(MentionPayload.ACCOUNT_ALL), payload!!.accountIds)
    }

    /**
     * **The most critical one**.
     *
     * User @everyone and @Zhang San → the push target must be only ait_all,
     * Otherwise, Zhang San will be pushed twice (broadcast to the whole group + targeted).
     */
    @Test
    fun `@所有人 + @张三 - 张三被丢弃`() {
        val d = draftWith(
            "zhangsan" to "张三",
            MentionPayload.ACCOUNT_ALL to "所有人",
        )
        val payload = MentionPayload.from(d)

        assertNotNull(payload)
        assertEquals(
            "有 @所有人 时推送目标只留 ait_all",
            listOf(MentionPayload.ACCOUNT_ALL),
            payload!!.accountIds,
        )
    }

    @Test
    fun `@多个普通人 - 全部都推送`() {
        val d = draftWith(
            "zhangsan" to "张三",
            "lisi" to "李四",
        )
        val payload = MentionPayload.from(d)

        assertNotNull(payload)
        assertEquals(2, payload!!.accountIds.size)
        assertEquals(setOf("zhangsan", "lisi"), payload.accountIds.toSet())
    }

    // ── Convergence only affects push, not JSON ──

    /**
     * `aitJson` must preserve **all** @ blocks.
     *
     * If you delete the people in JSON in order to "not push repeatedly",
     * The receiving end won't highlight Zhang San - that's another bug.
     */
    @Test
    fun `@所有人 + @张三 - JSON 里仍保留两人`() {
        val d = draftWith(
            "zhangsan" to "张三",
            MentionPayload.ACCOUNT_ALL to "所有人",
        )
        val payload = MentionPayload.from(d)!!

        // Push targets converge to 1
        assertEquals(1, payload.accountIds.size)
        // But both people are in the JSON
        assert(payload.aitJson.contains("zhangsan")) { "JSON 应含 zhangsan" }
        assert(payload.aitJson.contains(MentionPayload.ACCOUNT_ALL)) { "JSON 应含 ait_all" }
    }

    // ── Empty state ──

    @Test
    fun `没有 @ - 返回 null`() {
        assertNull(MentionPayload.from(AitDraft()))
    }

    @Test
    fun `reset 之后 - 返回 null`() {
        val d = draftWith("zhangsan" to "张三")
        d.reset()
        assertNull(MentionPayload.from(d))
    }

    // ── The convergence function itself ──

    @Test
    fun `simplify - 无 ait_all 时原样返回`() {
        val ids = listOf("a", "b")
        assertEquals(ids, MentionPayload.simplifyPushTargets(ids))
    }

    @Test
    fun `simplify - 有 ait_all 时只剩它`() {
        assertEquals(
            listOf(MentionPayload.ACCOUNT_ALL),
            MentionPayload.simplifyPushTargets(listOf("a", MentionPayload.ACCOUNT_ALL, "b")),
        )
    }

    @Test
    fun `simplify - 空列表原样返回`() {
        assertEquals(emptyList<String>(), MentionPayload.simplifyPushTargets(emptyList()))
    }
}
