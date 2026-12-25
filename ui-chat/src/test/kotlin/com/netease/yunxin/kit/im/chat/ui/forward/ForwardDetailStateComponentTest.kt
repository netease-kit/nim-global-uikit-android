/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.forward

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The merge and forward details page is loading / If the loading fails, the common status component of the project must be reused.。
 *
 * User 2026-12-16：「list of conversations loading Animation as a common project loading Effects and page error effects，
 * Extract it as a common component so that other pages can directly reuse it.」+「Prompt data loading failed」。
 *
 * Two things are locked here：
 * 1. Details page Loading/Error branch to go `NIMLoadingState` / `NIMErrorState`，No more spelling out copywriting by yourself；
 * 2. Common components in chatcore，And the loading animation is the same as the session list「text + three jumping dots」。
 */
class ForwardDetailStateComponentTest {

    @Test
    fun `合并转发详情页使用通用加载与错误组件`() {
        val source = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/forward/ForwardDetailScreen.kt",
            "ui-chat",
        )
        assertTrue(
            "Loading 分支必须复用 NIMLoadingState（会话列表同款通用动效）",
            source.contains("is ForwardDetailState.Loading -> NIMLoadingState()"),
        )
        assertTrue(
            "Error 分支必须复用 NIMErrorState（通用加载失败 + 重试）",
            source.contains("is ForwardDetailState.Error -> NIMErrorState("),
        )
        assertTrue(
            "错误态点击重试要调用 ViewModel.retry",
            source.contains("onRetry = vm::retry"),
        )
        assertFalse(
            "详情页不应再自己拼旧的加载/失败文案",
            source.contains("chat_forward_detail_loading") ||
                source.contains("chat_forward_detail_load_error"),
        )
    }

    @Test
    fun `通用加载组件包含会话列表同款跳动圆点动效`() {
        val source = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/chatcore/ui/component/NIMListStates.kt",
            "chatcore",
        )
        assertTrue("通用 loading 必须是文字 + 三点", source.contains("fun NIMLoading("))
        assertTrue("三点共用一条无限循环动画", source.contains("rememberInfiniteTransition"))
        assertTrue("波浪相位由 bounceOffset 计算", source.contains("private fun bounceOffset("))
        assertTrue("整页加载入口 NIMLoadingState", source.contains("fun NIMLoadingState("))
        assertTrue("通用错误态入口 NIMErrorState", source.contains("fun NIMErrorState("))
        assertTrue("空态/错误态骨架 NIMStateView", source.contains("fun NIMStateView("))
        assertTrue(
            "默认文案走五语资源，不在组件里写死中文",
            source.contains("R.string.state_loading") &&
                source.contains("R.string.state_error_title") &&
                source.contains("R.string.state_error_retry"),
        )
    }

    @Test
    fun `会话列表也复用通用组件不再自己实现动效`() {
        val source = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/conversation/ui/ConversationListContent.kt",
            "ui-conversation",
        )
        assertTrue("会话列表 Loading 走 NIMLoadingState", source.contains("NIMLoadingState()"))
        assertTrue("会话列表 Error 走 NIMErrorState", source.contains("NIMErrorState("))
        assertFalse("会话列表不再保留自己的跳动圆点实现", source.contains("private fun LoadingView"))
        assertFalse("会话列表不再保留自己的出错页实现", source.contains("private fun ErrorView"))
    }

    // ══════════════════════════════════════════════════════════════
    // 2026-12-16 User feedback：The title of the merge details page is missing、The maximum message width is inconsistent with the chat page
    // ══════════════════════════════════════════════════════════════

    @Test
    fun `详情页标题按老工程固定为聊天记录且不再重复状态栏避让`() {
        val source = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/forward/ForwardDetailScreen.kt",
            "ui-chat",
        )
        assertTrue(
            "标题走固定文案资源（老工程 R.string.msg_multi_detail_title = 聊天记录），不再用 sessionName 当标题",
            source.contains("R.string.chat_forward_detail_title"),
        )
        assertFalse(
            "ForwardDetailHeader 不应再把 sessionName 当 title 传入",
            source.contains("ForwardDetailHeader(") && source.contains("title = sessionName"),
        )
        assertFalse(
            "导航层 AppNavHost 已统一 statusBarsPadding，详情页不能再加（否则头部下移一截状态栏、标题异常）",
            source.contains("import androidx.compose.foundation.layout.statusBarsPadding") ||
                source.contains(".statusBarsPadding()"),
        )
    }

    @Test
    fun `详情页头部标题使用中间省略并与老工程一致`() {
        val source = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/forward/ForwardDetailScreen.kt",
            "ui-chat",
        )
        assertTrue(
            "标题省略方式对齐老工程 TextUtils.TruncateAt.MIDDLE",
            source.contains("TextOverflow.MiddleEllipsis"),
        )
    }

    @Test
    fun `详情页标题五语文案存在且值对齐老工程`() {
        val pairs = mapOf(
            "values" to "Chat history",
            "values-en" to "Chat history",
            "values-fr" to "Historique de chat",
            "values-ja" to "チャット履歴",
            "values-ar" to "سجل المحادثة",
        )
        for ((dir, value) in pairs) {
            val strings = readSource(
                "src/main/res/$dir/strings.xml",
                "ui-chat",
            )
            assertTrue(
                "$dir 缺少 chat_forward_detail_title 或值不对（应为 $value）",
                strings.contains("<string name=\"chat_forward_detail_title\">$value</string>"),
            )
        }
    }

    @Test
    fun `详情页统一按接收样式左对齐并保留自己的头像`() {
        val listSource = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/list/MessageList.kt",
            "ui-chat",
        )
        // Remove the comment line before asserting：The old writing method is mentioned in the comments.（Historical Notes），Can’t be misjudged as code
        val listCode = listSource.lines()
            .filterNot { it.trim().startsWith("//") || it.trim().startsWith("*") }
            .joinToString("\n")
        assertTrue(
            "详情页所有消息都预留头像槽（含自己）",
            listCode.replace(Regex("\\s+"), " ").contains(
                "reserveAvatarSlot = if (forwardDetail) { true } else {",
            ),
        )
        assertTrue(
            "普通聊天页仍只在非自己 + TEAM 时留槽",
            listSource.contains("!listItem.message.isSelf") &&
                listSource.contains("listItem.message.conversationType == ConversationType.TEAM"),
        )
        val rowSource = readSource(
            "src/main/kotlin/com/netease/yunxin/kit/im/chat/ui/list/MessageRow.kt",
            "ui-chat",
        )
        assertTrue(
            "详情页复用消息行时仍统一走接收样式左对齐（isSelf 强制 false）",
            rowSource.contains("val isSelf = if (forwardDetail) false else message.isSelf"),
        )
        assertTrue(
            "头像走左侧槽位，自己的消息也通过 reserveAvatarSlot 显示头像",
            rowSource.contains("if (!isSelf && reserveAvatarSlot)") &&
                rowSource.contains("AvatarSlot(message = message, onClick = onAvatarClick)"),
        )
        assertFalse(
            "详情页不应再有自己的右侧头像分支",
            rowSource.contains("if (isSelf && reserveAvatarSlot)"),
        )
    }

    /**
     * Find the source code from the current working directory upwards（Don’t write the absolute path，It can run even if you change the machine）。
     */
    private fun readSource(relativePath: String, module: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val direct = File(dir, relativePath)
            if (direct.exists()) return direct.readText()
            val inModule = File(dir, "$module/$relativePath")
            if (inModule.exists()) return inModule.readText()
            dir = dir.parentFile
        }
        error("找不到 $relativePath")
    }
}
