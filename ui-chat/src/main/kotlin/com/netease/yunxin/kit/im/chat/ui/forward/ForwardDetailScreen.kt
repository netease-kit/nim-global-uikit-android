/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.forward

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.File
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.message.NIMessage
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.chatcore.ui.component.NIMErrorState
import com.netease.yunxin.kit.chatcore.ui.component.NIMLoadingState
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import com.netease.yunxin.kit.im.chat.ui.VideoRequest
import com.netease.yunxin.kit.im.chat.ui.ViewerRequest
import com.netease.yunxin.kit.im.chat.ui.attachment.openWithSystem
import com.netease.yunxin.kit.im.chat.ui.list.MessageList
import com.netease.yunxin.kit.im.chat.ui.download.MediaSaver
import com.netease.yunxin.kit.im.chat.ui.viewer.ImageViewer
import com.netease.yunxin.kit.im.chat.ui.viewer.VideoPlayerScreen
import kotlinx.coroutines.launch

/**
 * Merge forwarding details page（Design draft `413:1486`）。
 *
 * ## Page structure
 *
 * ```text
 * ┌──────────────────────────────────┐
 * │ Return   Group Chat Conversation    │  ← top bar（high 60）：Return + Title（sessionName）
 * │ ───────────────────────────────── │
 * │ Message list（Reuse chat page message body）       │
 * │  - All messages unified：Avatar left + Content right      │
 * │  - Display avatar for each post/Nickname/time separation        │
 * │  - Do not show read/Send status/emoticon response     │
 * │  - Long press：Text copy only                 │
 * │  - Click：Picture view/video playback/file open │
 * │          /Nested merge forwarding continues for details    │
 * └──────────────────────────────────┘
 * ```
 *
 * Align old projects `ChatForwardBaseActivity`：
 * - top title = fixed copy「Chat history / Chat history」（`R.string.chat_forward_detail_title`）
 * - No input field
 * - Long press to copy only text
 *
 * @param url chat history file url（Attachment field）
 * @param md5 Accessories md5
 * @param sessionId source session id
 * @param sessionName Source session name（Attachment field，Keep passthrough；The title is fixed according to the old project copywriting）
 * @param messageClientId Source information clientId（Cache file name）
 * @param onBack Return to previous page
 * @param onOpenForwardDetail Click nested merge forwarding → Continue to details
 */
@Composable
fun ForwardDetailScreen(
    url: String,
    md5: String,
    sessionId: String,
    sessionName: String,
    messageClientId: String,
    onBack: () -> Unit,
    onOpenForwardDetail: (NIMessage, Content.ForwardedHistory) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val vm: ForwardDetailViewModel = viewModel(
        key = "forward_detail_$messageClientId",
        factory = forwardDetailViewModelFactory(
            context = context,
            url = url,
            md5 = md5,
            sessionId = sessionId,
            sessionName = sessionName,
            messageClientId = messageClientId,
        ),
    )
    val state by vm.state.collectAsStateWithLifecycle()

    // Viewer status（Same as the chat page：Picture view、video playback）
    var viewer by remember { mutableStateOf<ViewerRequest?>(null) }
    var playingVideo by remember { mutableStateOf<VideoRequest?>(null) }
    val scope = rememberCoroutineScope()

    // ⚠️ 2026-12-16 repair：navigation layer AppNavHost Already added statusBarsPadding，
    // Originally added here again → The head of the details page is moved downward by one height of the status bar.，The title area is squeezed out
    // normal position（User feedback「The title of the merge details page is missing」）。with ChatScreen Consistent agreement：
    // The page itself does nothing inset avoid。
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NIMTheme.colors.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // top bar：Return + Fixed title（Align old projects ChatForwardBaseActivity：Titled
            // 「Chat history / Chat history」，sessionName Only for merge forwarding bubbles）；
            // No icon required on the right（User confirmation）
            ForwardDetailHeader(
                title = stringResource(R.string.chat_forward_detail_title),
                onBack = onBack,
            )

            when (val s = state) {
                // Universal loading animation（Conversation list same style：Loading + Three dots that jump in sequence）
                is ForwardDetailState.Loading -> NIMLoadingState()

                // General error status（Loading failure prompt + Try again）
                is ForwardDetailState.Error -> NIMErrorState(
                    onRetry = vm::retry,
                )

                is ForwardDetailState.Loaded -> {
                    MessageList(
                        listItems = s.items,
                        // The details page loads the complete chat history at once，Do not display「no more news」Tips。
                        hasMore = false,
                        isLoadingMore = false,
                        forwardDetail = true,
                        onAtBottomChange = {},
                        // No details page has been read/Send status
                        showReadStatus = false,
                        isTeam = false,
                        // Details page：Long press to copy only text（User confirmation）
                        onLongPress = { message, _, _, _ ->
                            val text = message.content as? Content.Text
                            if (text != null) {
                                copyToClipboard(context, text.text)
                                Toast.makeText(
                                    context,
                                    R.string.chat_action_copied,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                        onImageClick = { messages, index ->
                            messages.getOrNull(index)?.let { msg ->
                                if (msg.content is Content.Image) viewer = ViewerRequest(msg)
                            }
                        },
                        onVideoClick = { message ->
                            if (message.content is Content.Video) {
                                playingVideo = VideoRequest(message)
                            }
                        },
                        onFileClick = { message ->
                            val file = message.content as? Content.File
                            if (file != null && file.path.isNotBlank() &&
                                File(file.path).exists()
                            ) {
                                openWithSystem(context, file.path)
                            }
                        },
                        onAudioClick = {},
                        // Details page：Nested merge forwarding → Continue to details（User confirmation）
                        onForwardedHistoryClick = { message, content -> onOpenForwardDetail(message, content) },
                        // Details page does not respond to avatar/Read clicks
                        onAvatarClick = {},
                        onReadStatusClick = {},
                    )
                }
            }
        }

        // Picture viewer（Full screen overlay）
        viewer?.let { request ->
            val image = request.message.content as? Content.Image
            if (image != null) {
                ImageViewer(
                    image = image,
                    onDismiss = { viewer = null },
                    onForward = {},
                    onSave = { saved ->
                        scope.launch {
                            val bytes = MediaSaver.readBytes(
                                context,
                                saved.path.ifBlank { saved.url },
                            )
                            if (bytes != null) {
                                MediaSaver.saveImage(
                                    context,
                                    "image_${System.currentTimeMillis()}.jpg",
                                    "image/jpeg",
                                    bytes,
                                )
                            }
                        }
                    },
                )
            }
        }

        // Video play page（Full screen overlay）
        playingVideo?.let { request ->
            val video = request.message.content as? Content.Video
            if (video != null) {
                VideoPlayerScreen(
                    video = video,
                    onDismiss = { playingVideo = null },
                    onForward = {},
                    onSave = { saved ->
                        scope.launch {
                            val bytes = MediaSaver.readBytes(
                                context,
                                saved.path.ifBlank { saved.url },
                            )
                            if (bytes != null) {
                                MediaSaver.saveVideo(
                                    context,
                                    "video_${System.currentTimeMillis()}.mp4",
                                    "video/mp4",
                                    bytes,
                                )
                            }
                        }
                    },
                )
            }
        }
    }
}

/**
 * Details page top bar：back button + Fixed title，No icon on the right。
 *
 * ## Why is the title fixed?「Chat history」instead of sessionName（2026-12-16 repair）
 *
 * old project `ChatForwardBaseActivity.initView()`：
 * ```java
 * String title = getString(R.string.msg_multi_detail_title);   // Chat history / Chat history
 * viewBinding.forwardPageTitle.setTitle(title);
 * viewBinding.forwardPageTitle.getTitleTextView().setEllipsize(TextUtils.TruncateAt.MIDDLE);
 * ```
 * `sessionName` Yes `MultiForwardAttachment` attachment field，used for**Merge forwarding bubbles**of
 * 「from X 's chat history」（see `ForwardedHistoryBubble`），Not the title of the details page。
 *
 * Previous details page `sessionName` when the title（User previously confirmed「Title=in the data sessionName」），
 * But in the actual list `sessionName` mostly empty string（tripartite/When sending old projects `displayName` Can be null），
 * The real machine behaves as「The title of the merge details page is missing」。Now click on the old project to change back to the fixed title + Omit the middle。
 *
 * Size alignment design draft `413:1562`：high 60，Return to hot zone 44×44。
 */
@Composable
private fun ForwardDetailHeader(
    title: String,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ChatMetrics.Screen.HEADER_HEIGHT)
            .background(NIMTheme.colors.surface)
            .padding(
                start = ChatMetrics.Screen.HEADER_PADDING_START,
                end = ChatMetrics.Screen.HEADER_PADDING_H,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .requiredSize(ChatMetrics.Screen.HEADER_ACTION_SIZE)
                .clip(CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = NIMTheme.icons.back.resolve(),
                contentDescription = stringResource(R.string.chat_back),
                tint = NIMTheme.colors.onSurface,
                modifier = Modifier.size(NIMTheme.spacing.iconSize),
            )
        }
        Spacer(modifier = Modifier.size(4.dp))
        Text(
            text = title,
            fontSize = ChatMetrics.Screen.HEADER_TITLE_FONT_SIZE.sp,
            fontWeight = FontWeight.SemiBold,
            color = NIMTheme.colors.onSurface,
            maxLines = 1,
            // old project TruncateAt.MIDDLE：Before and after long titles are retained、Omit the middle
            overflow = TextOverflow.MiddleEllipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** copy to clipboard（The details page is only for text and long press.）。*/
private fun copyToClipboard(context: Context, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        ?: return
    manager.setPrimaryClip(ClipData.newPlainText("message", text))
}

/**
 * structure [ForwardDetailViewModel] of Factory。
 *
 * with `ChatScreen.viewModelFactory` Same writing method：Direct implementation `ViewModelProvider.Factory`。
 */
@Composable
private fun forwardDetailViewModelFactory(
    context: Context,
    url: String,
    md5: String,
    sessionId: String,
    sessionName: String,
    messageClientId: String,
): androidx.lifecycle.ViewModelProvider.Factory {
    val application = context.applicationContext as Application
    return remember(url, md5, sessionId, sessionName, messageClientId) {
        object : androidx.lifecycle.ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
                ForwardDetailViewModel(
                    application = application,
                    url = url,
                    md5 = md5,
                    sessionId = sessionId,
                    sessionName = sessionName,
                    messageClientId = messageClientId,
                ) as T
        }
    }
}
