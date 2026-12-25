/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.PathNode
import com.netease.yunxin.kit.chatcore.theme.token.SkinIcons
import com.netease.yunxin.kit.chatcore.theme.token.CommonTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Icon integrity guard.
 *
 * ## Why is this test needed?
 *
 * 2026-12-03 The user’s actual machine acceptance found that the settings page icon did not match the design draft, and the Tab settings icon was an approximate handwritten graphic.
 * The root cause is that **no errors are reported during compilation/Lint/other single tests** when the icon shape is wrong** - no automation can detect such problems.
 *
 * This test uses structural assertions to cover the two most critical points:
 *
 * 1. **Each icon must have a real path drawn**, no empty implementation is allowed (to prevent "placeholder" from getting passed)
 * 2. **Each icon must reach a minimum complexity**. If the path nodes are too few, it can be basically concluded that it is an approximation of handwriting.
 *    (Real design draft icons generally have 10+ nodes, and there are hundreds of complex graphics such as gears)
 *
 * It cannot catch the situation of "wrongly drawn but complex enough", but it can catch the direct root cause of this problem.
 */
class IconIntegrityTest {

    private val icons: List<Pair<String, ImageVector>> = with(CommonTokens.icons) {
        listOf(
            "back" to back.light,
            "arrowRight" to arrowRight.light,
            "search" to search.light,
            "addContact" to addContact.light,
            "tabChat" to tabChat.light,
            "tabContacts" to tabContacts.light,
            "tabSettings" to tabSettings.light,
            "newChat" to newChat.light,
            "shieldCheck" to shieldCheck.light,
            "lock" to lock.light,
            "chatSettings" to chatSettings.light,
            "palette" to palette.light,
            "help" to help.light,
            "bell" to bell.light,
            "globe" to globe.light,
            "info" to info.light,
            "check" to check.light,
            "checkDouble" to checkDouble.light,
            "mute" to mute.light,
            "error" to error.light,
            "send" to send.light,
        )
    }

    /**
     * Get all path nodes of the icon.
     *
     * `NIMIcons.stroke/solid` directly builds the path in the builder, **without the outer package group**,
     * So the first element of `root` is `VectorPath` itself (confirmed by actual testing).
     * This is also compatible with the situation of being "wrapped by a group" to avoid invalidation if the structure is changed in the future.
     */
    private fun nodesOf(icon: ImageVector): List<PathNode> {
        val result = mutableListOf<PathNode>()
        icon.root.forEach { node ->
            when (node) {
                is VectorPath -> result += node.pathData
                is VectorGroup -> node.forEach { child ->
                    if (child is VectorPath) result += child.pathData
                }
                else -> Unit
            }
        }
        return result
    }

    @Test
    fun `每个图标都必须真实绘制了路径`() {
        val empty = icons.filter { (_, icon) -> nodesOf(icon).isEmpty() }
        assertTrue(
            "以下图标是空实现（没有绘制任何路径）：${empty.map { it.first }}",
            empty.isEmpty(),
        )
    }

    @Test
    fun `每个图标都必须达到最低复杂度`() {
        // Actual measured number of nodes of each icon (2026-12-03, all from the real path of the design draft):
        // back/arrowRight/check 1、close/checkDouble 2、error 4、search/help 5、
        // lock 6、sendSolid 7、info 8、chatBubble/chatBubble24/bell/mute 9、
        // globe 10、shieldCheck 11、more 12、palette 18、settings 14、contacts 45
        //
        // Single-segment polylines (return/arrow/hook) and single circles (error) originally have 1 to 4 nodes, and cannot be applied across the board.
        // What can really filter out handwriting approximations are complex graphics, see the separate gear-specific test below.
        val simpleShapes = setOf("back", "arrowRight", "check", "close", "checkDouble", "error")
        val tooSimple = icons
            .filter { (name, _) -> name !in simpleShapes }
            .map { (name, icon) -> name to nodesOf(icon).size }
            .filter { it.second < 5 }

        assertTrue(
            "以下图标过于简单，疑似手写近似而非设计稿路径：$tooSimple",
            tooSimple.isEmpty(),
        )
    }

    /**
     * The Chat, Contacts and Settings icons in the bottom tab must be complete solid paths.
     *
     * Return of the old single bubble stroke, double linear and gear linear icons is prohibited.
     */
    @Test
    fun `Tab 图标必须是完整实心图标`() {
        val chatNodes = nodesOf(CommonTokens.icons.tabChat.light)
        val contactsNodes = nodesOf(CommonTokens.icons.tabContacts.light)
        val settingsNodes = nodesOf(CommonTokens.icons.tabSettings.light)
        assertTrue(
            "Chat 图标节点数过少：${chatNodes.size}，疑似被替换成近似图形",
            chatNodes.size >= 10,
        )
        assertTrue(
            "Chat 图标必须是两个独立闭合气泡",
            chatNodes.count { it is PathNode.Close } >= 2,
        )
        assertTrue(
            "通讯录图标节点数过少：${contactsNodes.size}，疑似被替换成近似图形",
            contactsNodes.size >= 20,
        )
        assertTrue(
            "设置图标节点数过少：${settingsNodes.size}，疑似被替换成近似图形",
            settingsNodes.size >= 10,
        )
        assertEquals(
            "底部 Tab 三个图标不能复用同一条路径",
            3,
            listOf(chatNodes, contactsNodes, settingsNodes).distinct().size,
        )
    }

    /** The four items in the plus menu must use independent and complete icon paths. */
    @Test
    fun `加号菜单图标必须是四个独立图形`() {
        val menuIcons = listOf(
            "addFriend" to CommonTokens.icons.addFriend.light,
            "joinGroup" to CommonTokens.icons.joinGroup.light,
            "discussionGroup" to CommonTokens.icons.discussionGroup.light,
            "advancedGroup" to CommonTokens.icons.advancedGroup.light,
        )
        val paths = menuIcons.map { (name, icon) -> name to nodesOf(icon) }
        assertTrue(
            "加号菜单存在空图标：${paths.filter { it.second.isEmpty() }.map { it.first }}",
            paths.all { it.second.isNotEmpty() },
        )
        assertTrue(
            "加号菜单新图标路径过于简单：${paths.filter { it.second.size < 20 }.map { it.first }}",
            paths.drop(1).all { it.second.size >= 20 },
        )
        assertEquals(
            "加号菜单图标存在复用：${paths.map { it.first to it.second.size }}",
            menuIcons.size,
            paths.map { it.second }.distinct().size,
        )
    }

    /** The 8 icons on the settings page must be 8 different graphics and cannot be repeated. */
    @Test
    fun `设置页图标不允许重复`() {
        val settingIcons = listOf(
            "shieldCheck" to CommonTokens.icons.shieldCheck.light,
            "lock" to CommonTokens.icons.lock.light,
            "bell" to CommonTokens.icons.bell.light,
            "chatSettings" to CommonTokens.icons.chatSettings.light,
            "palette" to CommonTokens.icons.palette.light,
            "globe" to CommonTokens.icons.globe.light,
            "help" to CommonTokens.icons.help.light,
            "info" to CommonTokens.icons.info.light,
        )
        val paths = settingIcons.map { (name, icon) -> name to nodesOf(icon) }
        val distinct = paths.map { it.second }.distinct()

        assertEquals(
            "设置页 8 个图标存在重复（同一个图形被复用给多个条目）：$paths",
            settingIcons.size,
            distinct.size,
        )
    }

    /** The icon must be a 24x24 viewport (unified specification for design drafts) */
    @Test
    fun `所有图标使用 24x24 视口`() {
        val bad = icons.filter { (_, icon) ->
            icon.viewportWidth != 24f || icon.viewportHeight != 24f
        }
        assertTrue("以下图标视口不是 24x24：${bad.map { it.first }}", bad.isEmpty())
    }

    /** Settings page icon collection (for [SkinIcons] sanity check) */
    @Suppress("unused")
    private fun settingIconNames() = SkinIcons()
}
