/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.data

import com.netease.yunxin.kit.im.conversation.model.ConversationPreview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Purely logical test of [ConversationMapper].
 *
 * ## Why these tests make sense
 *
 * Mapper is a **pure function** (does not rely on Android Context or access SDK),
 * So it can be tested directly on the JVM. Once this part of the logic is wrong,
 * The display of the entire conversation list will be wrong (for example, the retraction is displayed as the original text), and it is difficult to find it on a real machine.
 *
 * ⚠️ These tests **cannot** verify what the UI looks like, only the data conversion.
 * The vision still needs to be installed and confirmed - I won't pretend to cover it here.
 */
class ConversationMapperTest {

    // ---- Avatar color ----

    @Test
    fun `同一个会话 id 每次算出同一个颜色`() {
        val a = ConversationMapper.avatarColorFor("p2p_12345")
        val b = ConversationMapper.avatarColorFor("p2p_12345")
        assertEquals(a, b)
    }

    @Test
    fun `不同会话 id 尽量落在不同颜色`() {
        // There is no guarantee that there will be no collision, but at least the verification algorithm is not constant.
        val colors = (1..8).map { ConversationMapper.avatarColorFor("conv_$it") }.toSet()
        assertTrue("8 个 id 至少应产生 3 种以上颜色，实际 ${colors.size}", colors.size >= 3)
    }

    @Test
    fun `取色结果始终落在七色盘内`() {
        // Old project AvatarColor: abs(char value of the last character) % 7
        val palette = setOf(
            0xFF60CFA7,
            0xFF53C3F3,
            0xFF537FF4,
            0xFF854FE2,
            0xFFBE65D9,
            0xFFE9749D,
            0xFFF9B751,
        )
        for (i in 1..200) {
            val color = ConversationMapper.avatarColorFor("key_$i")
            assertTrue("颜色 $color 不在七色盘内", color in palette)
        }
    }

    @Test
    fun `取色只看最后一个字符（与老工程一致）`() {
        // The old project used charAt(length - 1), if the ends are the same, the color will be the same.
        assertEquals(
            ConversationMapper.avatarColorFor("user_1"),
            ConversationMapper.avatarColorFor("admin_1"),
        )
        //
        assertNotEquals(
            ConversationMapper.avatarColorFor("user_1"),
            ConversationMapper.avatarColorFor("user_2"),
        )
    }

    @Test
    fun `hashCode 为负的 id 不会算出负数颜色索引`() {
        // This is the easiest place to crash: hashCode() may be negative, and the index after taking the modulo is negative → the array is out of bounds
        var negativeFound = false
        for (i in 1..200) {
            val id = "neg_test_$i"
            if (id.hashCode() < 0) negativeFound = true
            // Pass without throwing exception
            val color = ConversationMapper.avatarColorFor(id)
            assertTrue("颜色应是不透明的，实际 $color", color != 0L)
        }
        assertTrue("200 个样本里应当出现过负 hashCode", negativeFound)
    }

    // ---- Avatar placeholder text (consistent with the old project ContactAvatarView: take the last 2 characters)----

    @Test
    fun `长名字取末尾两个字符`() {
        // legacy project loadTvAvatar: name.substring(name.length - 2)
        assertEquals("计组", ConversationMapper.initialsOf("产品设计组"))
        assertEquals("李", ConversationMapper.initialsOf("李"))
        assertEquals("小明", ConversationMapper.initialsOf("李小明"))
    }

    @Test
    fun `英文名同样取末尾两个字符`() {
        // Deliberately retaining the "unsightly but consistent" behavior of the old project:
        // Changing it will change the text on the avatars of all old users, and the benefits are not worth it.
        assertEquals("on", ConversationMapper.initialsOf("Noah Wilson"))
        assertEquals("ct", ConversationMapper.initialsOf("Product"))
    }

    @Test
    fun `刚好两个字符时原样返回`() {
        assertEquals("产品", ConversationMapper.initialsOf("产品"))
        assertEquals("AB", ConversationMapper.initialsOf("AB"))
    }

    @Test
    fun `空名字返回问号`() {
        assertEquals("?", ConversationMapper.initialsOf(""))
        assertEquals("?", ConversationMapper.initialsOf("   "))
    }

    // ---- Summary ----

    @Test
    fun `没有最后一条消息时摘要为空`() {
        val preview = ConversationMapper.toPreview(null, "me")
        assertEquals(ConversationPreview.Empty, preview)
    }

    // ---- Session conversion ----

    @Test
    fun `名字为空时用会话 id 兜底`() {
        val conv = FakeConversations.emptyName("p2p_abc")
        val item = ConversationMapper.toItem(conv, "me")
        assertEquals("p2p_abc", item.title)
    }

    @Test
    fun `未读数超过 100 显示 99+`() {
        val conv = FakeConversations.withUnread("p2p_a", unread = 150, muted = false)
        val item = ConversationMapper.toItem(conv, "me")
        assertEquals("99+", item.unreadText)
        assertTrue(item.showUnreadBadge)
    }

    @Test
    fun `未读小于 100 显示数字`() {
        val conv = FakeConversations.withUnread("p2p_b", unread = 12, muted = false)
        val item = ConversationMapper.toItem(conv, "me")
        assertEquals("12", item.unreadText)
    }

    @Test
    fun `免打扰时不显示数字只显示圆点`() {
        val conv = FakeConversations.withUnread("p2p_c", unread = 5, muted = true)
        val item = ConversationMapper.toItem(conv, "me")
        assertEquals("", item.unreadText)
        assertTrue("免打扰应显示小圆点", item.showMutedDot)
        assertNotEquals("是否显示数字角标", true, item.showUnreadBadge)
    }

    @Test
    fun `未读为 0 时不显示任何角标`() {
        val conv = FakeConversations.withUnread("p2p_d", unread = 0, muted = false)
        val item = ConversationMapper.toItem(conv, "me")
        assertEquals("", item.unreadText)
        assertNotEquals(true, item.showUnreadBadge)
        assertNotEquals(true, item.showMutedDot)
    }
}
