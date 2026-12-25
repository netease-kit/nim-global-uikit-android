/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.data

import com.netease.nimlib.sdk.v2.conversation.enums.V2NIMConversationType
import com.netease.nimlib.sdk.v2.conversation.model.V2NIMLastMessage
import com.netease.nimlib.sdk.v2.conversation.model.V2NIMLocalConversation

/**
 * Fake session object for testing.
 *
 * ## Why write the implementation by hand instead of using a mock framework?
 *
 * `V2NIMLocalConversation` is an **interface** (decompiled and confirmed). To implement it, you only need to write a few getters.
 * No need to introduce Mockito. There is another benefit to handwritten implementation: **If the method name is written incorrectly, compilation will fail**.
 * Wrong method names in the mock framework may silently return null.
 *
 * ⚠️ Note that the implementation is the **Local** version, not `V2NIMConversation` (cloud version).
 * The latter has more fields (groupIds/serverExtension/lastReadTime) and is not compatible with local services.
 */
object FakeConversations {

    fun emptyName(conversationId: String): V2NIMLocalConversation =
        fake(
            conversationId = conversationId,
            name = "",
            unread = 0,
            muted = false,
        )

    fun withUnread(
        conversationId: String,
        unread: Int,
        muted: Boolean,
    ): V2NIMLocalConversation = fake(
        conversationId = conversationId,
        name = "Test User",
        unread = unread,
        muted = muted,
    )

    private fun fake(
        conversationId: String,
        name: String,
        unread: Int,
        muted: Boolean,
        lastMessage: V2NIMLastMessage? = null,
    ): V2NIMLocalConversation = object : V2NIMLocalConversation {
        override fun getConversationId(): String = conversationId
        override fun getType(): V2NIMConversationType =
            V2NIMConversationType.V2NIM_CONVERSATION_TYPE_P2P
        override fun getName(): String = name
        override fun getAvatar(): String = ""
        override fun isMute(): Boolean = muted
        override fun isStickTop(): Boolean = false
        override fun getLocalExtension(): String = ""
        override fun getLastMessage(): V2NIMLastMessage? = lastMessage
        override fun getUnreadCount(): Int = unread
        override fun getSortOrder(): Long = 0L
        override fun getCreateTime(): Long = 0L
        override fun getUpdateTime(): Long = 1000L
    }
}
