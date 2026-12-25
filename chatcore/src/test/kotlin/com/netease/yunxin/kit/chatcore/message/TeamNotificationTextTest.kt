package com.netease.yunxin.kit.chatcore.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Group notification copywriting splicing.
 *
 * ## Why it is necessary to test
 *
 * `text` of `V2NIM_MESSAGE_TYPE_NOTIFICATION` is usually empty -
 * If you don't spell it, the entire line will be blank.There are 11 types of splicing rules × several sub-branches.
 * All in one `when`, if one is missing, "unknown notification" will be displayed.
 *
 * The old project `TeamNotificationHelper` also has 400 lines of if-else.
 * **Not a single line of tests** -- this one needs to be made up.
 *
 * A fake resource table (key → Chinese) is used here to only check "whether the splicing order is correct".
 * The specific wording is not verified (the wording is in `strings.xml`, changing the copy should not cause the test to fail).
 */
class TeamNotificationTextTest {

    /** Fake resource: Return `[key]` directly. You can see at a glance which copy is used in the assertion. */
    private val res = object : TeamNotificationText.Resources {
        override fun get(key: String): String = "[$key]"
        override fun format(key: String, vararg args: String): String =
            "[$key]" + args.joinToString("｜")
    }

    private fun build(
        type: TeamNotificationText.Type,
        operator: String = "A",
        targets: List<String> = emptyList(),
        updated: TeamNotificationText.UpdatedInfo? = null,
        banned: Boolean = false,
        advanced: Boolean = false,
    ) = TeamNotificationText.build(type, operator, targets, updated, banned, advanced, res).text

    @Test
    fun `本人名称在通知文案中显示为 You`() {
        val t = TeamNotificationText.build(
            type = TeamNotificationText.Type.INVITE,
            operatorName = "me",
            targetNames = listOf("B"),
            updated = null,
            chatBanned = false,
            isAdvancedTeam = false,
            res = res,
            selfName = "me",
        ).text
        assertTrue(t.startsWith("[${K.YOU}] [${K.INVITE}]"))
    }

    private val K = TeamNotificationText.Keys

    @Test
    fun `邀请 - 操作人 + 邀请 + 成员`() {
        val t = build(TeamNotificationText.Type.INVITE, "A", listOf("B", "C"))
        assertEquals("A [${K.INVITE}] B,C [${K.JOIN_TEAM}]", t)
    }

    @Test
    fun `多个被邀请人用逗号连接`() {
        val t = build(TeamNotificationText.Type.INVITE, "A", listOf("B", "C", "D"))
        assertTrue("必须含 B,C,D", t.contains("B,C,D"))
    }

    @Test
    fun `踢人 - 没有操作人`() {
        // Notification of kicking someone from an old project **Operator** ("B has been removed from the group chat")
        val t = build(TeamNotificationText.Type.KICK, "A", listOf("B"))
        assertEquals("B [${K.REMOVED_TEAM}]", t)
        assertTrue("不能出现操作人 A", !t.startsWith("A"))
    }

    @Test
    fun `退群 - 操作人 + 退出`() {
        assertEquals("A [${K.LEFT_TEAM}]", build(TeamNotificationText.Type.LEAVE, "A"))
    }

    @Test
    fun `解散群 - 操作人 + 解散`() {
        assertEquals("A [${K.DISMISS_TEAM}]", build(TeamNotificationText.Type.DISMISS, "A"))
    }

    @Test
    fun `改名 - 带新名字`() {
        val t = build(
            TeamNotificationText.Type.UPDATE_INFO,
            "A",
            updated = TeamNotificationText.UpdatedInfo(name = "新群名"),
        )
        // The name must be brought into the copy, otherwise the user will not see what has been changed.
        assertTrue("必须含新群名", t.contains("新群名"))
        assertTrue("必须用改名模板", t.contains(K.NAME_UPDATE))
    }

    @Test
    fun `更新资料 - 字段优先级 名字最前`() {
        // The name and introduction have been changed at the same time: the name of the old project shall prevail.
        val t = build(
            TeamNotificationText.Type.UPDATE_INFO,
            "A",
            updated = TeamNotificationText.UpdatedInfo(name = "N", intro = "I"),
        )
        assertTrue("名字优先", t.contains(K.NAME_UPDATE))
        assertTrue("不能走介绍分支", !t.contains(K.INTRO_UPDATE))
    }

    @Test
    fun `更新资料 - 无名字时走介绍`() {
        val t = build(
            TeamNotificationText.Type.UPDATE_INFO,
            "A",
            updated = TeamNotificationText.UpdatedInfo(intro = "I"),
        )
        assertTrue(t.contains(K.INTRO_UPDATE))
    }

    @Test
    fun `更新资料 - 无任何字段返回空串`() {
        val t = build(
            TeamNotificationText.Type.UPDATE_INFO,
            "A",
            updated = TeamNotificationText.UpdatedInfo(),
        )
        assertEquals("没有可展示的变更时应返回空串，而不是空模板", "", t)
    }

    @Test
    fun `更新资料 - updated 为 null 返回空串`() {
        assertEquals("", build(TeamNotificationText.Type.UPDATE_INFO, "A", updated = null))
    }

    @Test
    fun `入群审核 - 开关文案不同`() {
        val off = build(
            TeamNotificationText.Type.UPDATE_INFO, "A",
            updated = TeamNotificationText.UpdatedInfo(joinModeFree = true),
        )
        val on = build(
            TeamNotificationText.Type.UPDATE_INFO, "A",
            updated = TeamNotificationText.UpdatedInfo(joinModeFree = false),
        )
        assertTrue("自由加入 = 关闭审核", off.contains(K.ALLOW_ANYONE_JOIN))
        assertTrue("需要审核", on.contains(K.NEED_AUTH))
    }

    @Test
    fun `群禁言 - 不带操作人`() {
        // Old project: `chat_team_full_mute` without the sender in front
        val on = build(
            TeamNotificationText.Type.UPDATE_INFO, "A",
            updated = TeamNotificationText.UpdatedInfo(chatBanned = true),
        )
        assertEquals("[${K.FULL_MUTE}]", on)
    }

    @Test
    fun `入群申请通过 - 自由加入用另一套文案`() {
        val free = build(
            TeamNotificationText.Type.APPLY_PASS, targets = listOf("B"),
            updated = TeamNotificationText.UpdatedInfo(joinModeFree = true),
        )
        val need = build(
            TeamNotificationText.Type.APPLY_PASS, targets = listOf("B"),
            updated = TeamNotificationText.UpdatedInfo(joinModeFree = false),
        )
        assertTrue(free.contains(K.JOIN_APPLICATION))
        assertTrue(need.contains(K.MANAGER_PASS_APPLY))
    }

    @Test
    fun `转让群主 - 操作人 + 目标`() {
        val t = build(TeamNotificationText.Type.OWNER_TRANSFER, "A", listOf("B"))
        assertEquals("A [${K.TRANSFER_OWNER}] B", t)
    }

    @Test
    fun `设置管理员 - 只有目标，没有操作人`() {
        val t = build(TeamNotificationText.Type.ADD_MANAGER, "A", listOf("B"))
        assertEquals("[${K.APPOINT_MANAGER}]B", t)
    }

    @Test
    fun `取消管理员`() {
        val t = build(TeamNotificationText.Type.REMOVE_MANAGER, "A", listOf("B"))
        assertEquals("[${K.REMOVE_MANAGER}]B", t)
    }

    @Test
    fun `接受邀请 - 操作人 + 邀请人`() {
        val t = build(TeamNotificationText.Type.INVITE_ACCEPT, "A", listOf("B"))
        assertEquals("A [${K.ACCEPT_INVITE}]B", t)
    }

    @Test
    fun `成员禁言与解禁文案相反`() {
        val mute = build(
            TeamNotificationText.Type.BANNED_MEMBER, targets = listOf("B"), banned = true,
        )
        val unmute = build(
            TeamNotificationText.Type.BANNED_MEMBER, targets = listOf("B"), banned = false,
        )
        assertTrue(mute.contains(K.MUTE))
        assertTrue(unmute.contains(K.UN_MUTE))
        assertTrue("两者不能相同", mute != unmute)
    }

    @Test
    fun `未知类型 - 操作人 + 未知通知`() {
        val t = build(TeamNotificationText.Type.UNKNOWN, "A")
        assertEquals("A : [${K.UNKNOWN}]", t)
    }

    @Test
    fun `被操作人为空时不会留下多余逗号`() {
        val t = build(TeamNotificationText.Type.INVITE, "A", emptyList())
        assertTrue("不能出现连续逗号", !t.contains(",,"))
        assertTrue("不能以逗号结尾", !t.trimEnd().endsWith(","))
    }
}
