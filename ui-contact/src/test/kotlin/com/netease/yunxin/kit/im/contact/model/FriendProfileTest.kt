/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Friend profile model.
 *
 * The **visual** of the data page must be installed and confirmed. Only purely logical invariants such as "value rules" are covered here.
 */
class FriendProfileTest {

    @Test
    fun `有备注时备注优先作为展示名`() {
        val profile = FriendProfile(
            accountId = "123",
            alias = "老板",
            nickname = "张三",
        )
        assertEquals("老板", profile.displayName)
    }

    @Test
    fun `没有备注时用昵称`() {
        val profile = FriendProfile(accountId = "123", alias = "", nickname = "张三")
        assertEquals("张三", profile.displayName)
    }

    @Test
    fun `备注和昵称都没有时用账号`() {
        val profile = FriendProfile(accountId = "123", alias = "", nickname = "")
        assertEquals("123", profile.displayName)
    }

    @Test
    fun `备注为空时原样返回空串`() {
        // The "Remarks" row in the data page is always displayed, and the right side is left blank when there is no value.
        // The model layer must retain the empty string as it is, and cannot insert placeholders such as "unset" here——
        // Once it is blocked, the interface cannot distinguish between "the user did not fill in the words" and "the user really filled in these words."
        val profile = FriendProfile(accountId = "123", alias = "")
        assertEquals("", profile.alias)
    }

    @Test
    fun `头像占位优先用昵称`() {
        // The words on the avatar use the real name, not the remarks I gave the person:
        // The remark is "What is my name?" and the avatar should reflect "What is his name?"
        val profile = FriendProfile(accountId = "123", alias = "老板", nickname = "张三")
        assertEquals("张三", profile.avatarName)
    }

    @Test
    fun `非好友标记默认为 false`() {
        assertFalse(FriendProfile(accountId = "123").isFriend)
        assertTrue(FriendProfile(accountId = "123", isFriend = true).isFriend)
    }
}
