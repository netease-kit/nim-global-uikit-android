/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

@file:OptIn(ExperimentalMaterial3Api::class)

package com.netease.yunxin.kit.im.chat.ui.mark

import android.content.Context
import android.os.Build
import android.widget.Toast
import com.netease.yunxin.kit.chatcore.message.MessageAttachmentService
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.im.chat.ui.attachment.openWithSystem
import java.io.File
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.netease.yunxin.kit.im.chat.ui.bubble.FileTypeIcon
import com.netease.yunxin.kit.im.chat.ui.bubble.linkify
import com.netease.yunxin.kit.im.chat.ui.emoji.EmojiText
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netease.yunxin.kit.chatcore.util.formatDurationClock
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.chatcore.ui.component.NIMListEmpty
import com.netease.yunxin.kit.chatcore.ui.component.NIMListLoading
import com.netease.yunxin.kit.chatcore.ui.component.NIMSecondaryNavBar
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import com.netease.yunxin.kit.im.chat.ui.common.NIMMessageTimeDisplay
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.message.MarkedKind
import com.netease.yunxin.kit.im.chat.ui.bubble.LocationBubble
import androidx.compose.runtime.LaunchedEffect

/**
 * Mark message list page.
 *
 * ## Design draft
 *
 * node `341:360` (402×874)
        }, title **Marked**.
 * All card specifications are measured:
 *
 * ```
 * Content area padding 12, gap 12 between cards
 * Card: rounded corners 20 / #F0F2F5 / padding 12 / internal gap 10
 * ├ Head row: 4 left, 24 right, avatar 40 full circle → gap 8 → name + time (vertical gap 4)
 * ├ Divider 1px #C6CAD0
 * └ Text 14sp #333333
 * ```
 *
 * ## User’s ruling on 2026-12-11
 *
 * > "First implement the page according to the UI draft, click to implement it and don't implement it yet"
 *
 * So the "More" button in the upper right corner of the card **renders but does not respond to clicks** (see [MarkedCard]'s comments).
 * The entrance is in **Group Settings** and **Friends Business Card Page**, the function name Mark / Mark is the same.
 *
 * @param conversationId conversation id
 * @param onBack return
 */
private const val FILE_OPEN_TAG = "FileOpenDebug"

@Composable
fun MarkedListScreen(
    conversationId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MarkedListViewModel = viewModel(
        key = "marked_$conversationId",
        factory = markedListViewModelFactory(conversationId),
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playingAudioKey by viewModel.playingAudioKey.collectAsStateWithLifecycle()
    val audioProgressMs by viewModel.audioProgressMs.collectAsStateWithLifecycle()
    var readingText by rememberSaveable(conversationId) { mutableStateOf<String?>(null) }
    var menuItemId by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val attachmentService = remember { MessageAttachmentService() }
    var downloadingFileIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var fileProgress by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    val currentItems = (state as? MarkedUiState.Content)?.items.orEmpty()
    readingText?.let { text ->
        MarkTextReaderDialog(
            text = text,
            onDismiss = { readingText = null },
            onLongClick = {
                clipboardManager.setText(AnnotatedString(text))
                Toast.makeText(context, R.string.chat_action_copied, Toast.LENGTH_SHORT).show()
            },
        )
    }
    menuItemId?.let { selectedId ->
        val selected = currentItems.firstOrNull { it.messageClientId == selectedId }
        if (selected == null) {
            menuItemId = null
        } else {
            MarkActionSheet(
                item = selected,
                onCopy = {
                    if (selected.kind == MarkedKind.TEXT && selected.summaryText.isNotBlank()) {
                        clipboardManager.setText(AnnotatedString(selected.summaryText))
                        Toast.makeText(context, R.string.chat_action_copied, Toast.LENGTH_SHORT).show()
                    }
                    menuItemId = null
                },
                onUnmark = {
                    viewModel.unmark(selected.messageClientId)
                    menuItemId = null
                },
                onForward = { menuItemId = null },
                onDismiss = { menuItemId = null },
            )
        }
    }

    // ⚠️ Forced re-pull every time you enter the page (requested by user 2026-12-11).
    //
    // Under normal circumstances, ViewModel is destroyed and rebuilt with the page, and has been pulled once in `init`.
    // But the routing layer uses `rememberSaveableStateHolder` + `viewModel(key=...)`:
    // As long as the key remains unchanged and the VM has not been recycled, it is possible to reuse the same instance - then `init`
    // It will not be executed again, and the user will see the old data from the last time he entered the page.
    //
    // `LaunchedEffect(conversationId)` on every entry (Composable re-enters the combination)
    // Executed once every time, overwriting the "VM is reused" path.
    // Use conversationId as key: the same session will still be repulsed if repeated in and out (meets the requirements).
    // It will also be pulled again when changing sessions (it should be pulled new in the first place).
    LaunchedEffect(conversationId) {
        viewModel.load()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NIMTheme.colors.background),
    ) {
        NIMSecondaryNavBar(
            title = stringResource(R.string.marked_title),
            onBack = onBack,
        )

        when (val s = state) {
            MarkedUiState.Loading -> NIMListLoading()

            MarkedUiState.Empty -> NIMListEmpty(
                message = stringResource(R.string.marked_empty),
            )

            is MarkedUiState.Content -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // key: messageClientId comes from SDK message (orEmpty), exception/local message may be empty,
                // Multiple empty entries will trigger the LazyColumn "Key "" was already used" crash (2026-12-23).
                itemsIndexed(
                    s.items,
                    key = { index, item -> item.messageClientId.ifBlank { "marked_$index" } },
                ) { _, item ->
                    MarkedCard(
                        item = item,
                        isPlayingAudio = item.kind == MarkedKind.AUDIO && playingAudioKey == item.messageClientId,
                        audioProgressMs = if (playingAudioKey == item.messageClientId) audioProgressMs else 0L,
                        onAudioClick = { viewModel.playAudio(item) },
                        onReadText = { text ->
                            if (item.kind == MarkedKind.TEXT) readingText = text
                        },
                        onMore = { menuItemId = item.messageClientId },
                        fileDownloading = item.messageClientId in downloadingFileIds,
                        fileProgress = fileProgress[item.messageClientId] ?: 0,
                        onFileClick = {
                            NIMLog.i(FILE_OPEN_TAG, "file card click clientId=${item.messageClientId} kind=${item.kind}")
                            openMarkedFile(
                                item = item,
                                context = context,
                                attachmentService = attachmentService,
                                downloadingIds = downloadingFileIds,
                                fileProgress = fileProgress,
                                onDownloading = { downloadingFileIds = it },
                                onProgress = { progress -> fileProgress = progress },
                            )
                        },
                    )
                }
            }
        }
    }
}

/**
 * A Mark card.
 *
 * ## Why is the text not made into bubbles?
 *
 * The main text in the design draft is a piece of text laid directly on the card, with no bubble background and no distinction between sender/receiver.
 * Because the Mark page is a "review list" and not a "dialogue", the bubbles in the left and right columns will make it impossible to fit a few items on one screen.
 */
@Composable
private fun MarkedCard(
    item: MarkedItem,
    isPlayingAudio: Boolean,
    audioProgressMs: Long,
    onAudioClick: () -> Unit,
    onReadText: (String) -> Unit,
    onMore: () -> Unit,
    fileDownloading: Boolean,
    fileProgress: Int,
    onFileClick: () -> Unit,
) {
    val colors = NIMTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MarkedMetrics.CARD_CORNER))
            .background(colors.surfaceVariant)
            .padding(MarkedMetrics.CARD_PADDING),
        verticalArrangement = Arrangement.spacedBy(MarkedMetrics.CARD_GAP),
    ) {
        // ──Head: avatar + name/time + more in the upper right corner──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // The design draft is "Left 4/Right 24". The right side 24 was originally a breath left for words,
                // Now there is a 44-wide hot zone in the lower right corner, which is replaced by the button's own inner spacing. Only 0 is left here.
                .padding(start = MarkedMetrics.HEAD_PADDING_START),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MarkedMetrics.HEAD_GAP),
        ) {
            NIMAvatar(
                url = item.senderAvatar,
                name = item.senderName,
                colorKey = item.senderId,
                size = MarkedMetrics.AVATAR_SIZE,
                modifier = Modifier.clip(CircleShape),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MarkedMetrics.META_GAP),
            ) {
                Text(
                    text = item.senderName,
                    fontSize = MarkedMetrics.NAME_FONT_SIZE.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = NIMMessageTimeDisplay.text(item.createTime),
                    fontSize = MarkedMetrics.TIME_FONT_SIZE.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            // "More" in the upper right corner: **Same** as the upper right corner of the page (44 hot spots / 24 icons).
            //
            // ⚠️ User 2026-12-11: "Click to implement but don't implement it yet".
            // So here it only renders but does not respond - **deliberately not adding clickable**.
            // Adding `clickable {}` will cause the water to ripple but nothing will happen, which is more confusing than not responding at all.
            Box(
                modifier = Modifier
                    .size(MarkedMetrics.MORE_SIZE)
                    .clip(CircleShape)
                    .clickable(onClick = onMore),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = NIMTheme.icons.headerMore.resolve(),
                    contentDescription = null,
                    tint = colors.onSurface,
                    modifier = Modifier.size(MarkedMetrics.MORE_ICON_SIZE),
                )
            }
        }

        // ── dividing line ──
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(MarkedMetrics.DIVIDER_HEIGHT)
                .background(colors.divider),
        )

        // ── Text ──
        //
        // Thumbnails are used for pictures/videos, map bubbles on the receiving side of the chat page are used for location messages, and text is used for other types.
        // User 2026-12-11: "Pictures and video messages are now not displayed according to the style of the design draft"——
        // Previously, it was all marked as `[Picture]`, but I couldn’t identify which picture it was marked on.
        when (item.kind) {
            MarkedKind.IMAGE, MarkedKind.VIDEO -> MarkedMediaThumb(
                kind = item.kind,
                url = item.mediaUrl,
                videoSeconds = item.summarySeconds,
            )

            MarkedKind.TEXT -> MarkedRichText(
                text = item.summaryText,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = item.summaryText.isNotBlank()) {
                        onReadText(item.summaryText)
                    },
                maxLines = 3,
                color = colors.onSurface,
            )

            MarkedKind.LOCATION -> LocationBubble(
                content = Content.Location(
                    title = item.summaryText,
                    address = item.summaryAddress,
                    latitude = 0.0,
                    longitude = 0.0,
                ),
                // The messages in the Mark list are displayed according to the "receiving side" and are not switched according to the current user identity.
                isSelf = false,
                modifier = Modifier,
            )

            MarkedKind.FILE -> markedFileContent(item, fileDownloading, fileProgress, onFileClick)
            MarkedKind.AUDIO -> markedAudioContent(
                item = item,
                isPlaying = isPlayingAudio,
                playbackMs = audioProgressMs,
                onClick = onAudioClick,
            )

            else -> Text(
                text = markedBodyText(item),
                fontSize = MarkedMetrics.BODY_FONT_SIZE.sp,
                lineHeight = MarkedMetrics.BODY_LINE_HEIGHT.sp,
                color = colors.onSurface,
            )
        }
    }
}

@Composable
private fun MarkActionSheet(
    item: MarkedItem,
    onCopy: () -> Unit,
    onUnmark: () -> Unit,
    onForward: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val actions = buildList {
        if (item.kind == MarkedKind.TEXT && item.summaryText.isNotBlank()) add(0)
        add(1)
        if (item.kind != MarkedKind.AUDIO) add(2)
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        scrimColor = NIMTheme.DialogScrim,
        containerColor = NIMTheme.colors.surfaceVariant,
        // The mark more action pop-up window does not require a title, icon and drag bar, and the height of the top area is 0.
        dragHandle = { },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 0.dp, bottom = 12.dp),
        ) {
            actions.forEachIndexed { index, action ->
                when (action) {
                    0 -> MarkSheetAction(stringResource(R.string.chat_action_copy), NIMTheme.colors.primary, onCopy)
                    1 -> MarkSheetAction(stringResource(R.string.chat_action_unmark), NIMTheme.colors.error, onUnmark)
                    else -> MarkSheetAction(stringResource(R.string.chat_action_forward), NIMTheme.colors.primary, onForward)
                }
                if (index != actions.lastIndex) MarkSheetDivider()
            }
        }
    }
}

@Composable
private fun MarkSheetAction(label: String, color: Color, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(text = label, color = color)
    }
}

@Composable
private fun MarkSheetDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(MarkedMetrics.SHEET_DIVIDER_HEIGHT)
            .background(NIMTheme.colors.divider),
    )
}

/** Short articles are centered in the available reading area; long articles naturally increase in height and scroll from the top without cutting the original content.*/
@Composable
private fun MarkTextReaderDialog(
    text: String,
    onDismiss: () -> Unit,
    onLongClick: () -> Unit,
) {
    val isDark = NIMTheme.isDark
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val dialogView = LocalView.current
        SideEffect {
            val window = (dialogView.parent as? DialogWindowProvider)?.window
                ?: return@SideEffect
            window.statusBarColor = AndroidColor.TRANSPARENT
            window.navigationBarColor = AndroidColor.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
            }
            window.decorView.setBackgroundColor(AndroidColor.WHITE)
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
        Box(modifier = Modifier.fillMaxSize().background(NIMTheme.DialogScrim)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .clickable(onClick = onDismiss),
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 12.dp)
                            .size(22.dp)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = NIMTheme.icons.close.resolve(),
                            contentDescription = stringResource(R.string.mark_reader_close),
                            tint = Color(0xFF333333),
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp)) {
                    val viewportHeight = maxHeight
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .clickable(onClick = onDismiss),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth().heightIn(min = viewportHeight),
                            contentAlignment = Alignment.Center,
                        ) {
                            MarkedRichText(
                                text = text,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = onDismiss,
                                        onLongClick = onLongClick,
                                    ),
                                fontSize = 18,
                                lineHeight = 28,
                                textAlign = TextAlign.Center,
                                color = Color(0xFF333333),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Card body text (non-media type).
 *
 * Copywriting uses resources (five languages), and the data layer only provides "type + parameters".
 * See the comments of `MarkedSummary`: chatcore cannot depend on R, so the assembly is put here.
 */
@Composable
private fun MarkedRichText(
    text: String,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    fontSize: Int = MarkedMetrics.BODY_FONT_SIZE,
    lineHeight: Int = MarkedMetrics.BODY_LINE_HEIGHT,
    textAlign: TextAlign = TextAlign.Start,
    color: Color = NIMTheme.colors.onSurface,
) {
    EmojiText(
        text = text,
        annotated = linkify(text, color.copy(alpha = 0.9f)),
        color = color,
        fontSize = fontSize,
        lineHeight = lineHeight,
        textAlign = textAlign,
        modifier = modifier,
        maxLines = maxLines,
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
    )
}

@Composable
private fun markedBodyText(item: MarkedItem): String = when (item.kind) {
    MarkedKind.TEXT -> item.summaryText
    MarkedKind.IMAGE -> stringResource(R.string.marked_kind_image)
    MarkedKind.VIDEO -> stringResource(R.string.marked_kind_video, item.summarySeconds)
    MarkedKind.FILE -> item.summaryText
    MarkedKind.AUDIO -> ""
    MarkedKind.LOCATION ->
        if (item.summaryText.isBlank()) {
            stringResource(R.string.marked_kind_location)
        } else {
            // Map message title + address (both are sometimes spliced ​​with "address·title")
            if (item.summaryAddress.isBlank()) {
                item.summaryText
            } else {
                "${item.summaryText} ${item.summaryAddress}"
            }
        }
    MarkedKind.UNSUPPORTED -> stringResource(R.string.marked_kind_unsupported)
}

@Composable
private fun markedFileContent(
    item: MarkedItem,
    downloading: Boolean,
    progress: Int,
    onClick: () -> Unit,
) {
    // The mark card has an independent file message body style to ensure decoupling from the chat page style.
    // The content block itself uses 12dp left padding and falls within the card content area aligned with the left edge of the text.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MarkedMetrics.CARD_CORNER))
            .background(NIMTheme.colors.bubbleOther)
            .clickable(
                onClick = {
                    NIMLog.i(FILE_OPEN_TAG, "file row click clientId=${item.messageClientId}")
                    onClick()
                },
            )
            .padding(vertical = MarkedMetrics.BODY_PADDING_V),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center) {
            FileTypeIcon(
                name = item.summaryText,
                modifier = Modifier.size(MarkedMetrics.FILE_ICON_SIZE),
            )
            if (downloading) {
                val progressColor = NIMTheme.colors.primary
                Canvas(Modifier.size(MarkedMetrics.FILE_ICON_SIZE).padding(2.dp)) {
                    drawArc(
                        color = progressColor,
                        startAngle = -90f,
                        sweepAngle = progress.coerceIn(0, 100) * 3.6f,
                        useCenter = false,
                        style = Stroke(width = 3.dp.toPx()),
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = MarkedMetrics.FILE_ICON_GAP),
            verticalArrangement = Arrangement.spacedBy(MarkedMetrics.FILE_META_GAP),
        ) {
            Text(
                text = item.summaryText,
                fontSize = MarkedMetrics.FILE_NAME_FONT_SIZE.sp,
                lineHeight = MarkedMetrics.FILE_NAME_LINE_HEIGHT.sp,
                color = NIMTheme.colors.onBubbleOther,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (downloading) {
                Text(
                    text = "${progress.coerceIn(0, 100)}%",
                    fontSize = MarkedMetrics.FILE_META_FONT_SIZE.sp,
                    lineHeight = MarkedMetrics.FILE_META_LINE_HEIGHT.sp,
                    color = NIMTheme.colors.onBubbleOther.copy(alpha = MarkedMetrics.FILE_META_ALPHA),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (item.fileSize > 0L) {
                Text(
                    text = com.netease.yunxin.kit.chatcore.util.NIMFileUtils.formatSize(item.fileSize),
                    fontSize = MarkedMetrics.FILE_META_FONT_SIZE.sp,
                    lineHeight = MarkedMetrics.FILE_META_LINE_HEIGHT.sp,
                    color = NIMTheme.colors.onBubbleOther.copy(alpha = MarkedMetrics.FILE_META_ALPHA),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun markedAudioContent(
    item: MarkedItem,
    isPlaying: Boolean,
    playbackMs: Long,
    onClick: () -> Unit,
) {
    val durationMs = item.audioDurationMs.takeIf { it > 0L } ?: item.summarySeconds * 1000L
    val durationText = formatDurationClock(durationMs)
    val timeText = if (isPlaying) {
        // During playback, the number of seconds played is rounded up. After clicking, 0:01 is displayed immediately and advanced by seconds.
        val elapsedSeconds = ((playbackMs.coerceAtLeast(1L) + 999L) / 1000L)
        formatDurationClock((elapsedSeconds * 1000L).coerceAtMost(durationMs))
    } else durationText
    // The mark card has an independent voice message body style to ensure decoupling from the chat page style; the play state reuses the chat play/pause semantics.
    val bubbleWidth = ChatMetrics.Media.audioWidth(durationMs)
    Row(
        modifier = Modifier
            .width(bubbleWidth)
            .height(MarkedMetrics.AUDIO_HEIGHT)
            .clip(RoundedCornerShape(MarkedMetrics.CARD_CORNER))
            .background(NIMTheme.colors.bubbleOther)
            .clickable(onClick = onClick)
            .padding(horizontal = MarkedMetrics.AUDIO_PADDING_H),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MarkedMetrics.AUDIO_GAP),
    ) {
        MarkedAudioPlayIcon(
            isPlaying = isPlaying,
            modifier = Modifier.size(MarkedMetrics.AUDIO_PLAY_SIZE),
        )
        MarkedAudioWaveform(
            seed = item.messageClientId,
            bubbleWidth = bubbleWidth,
            durationText = timeText,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = timeText,
            fontSize = MarkedMetrics.AUDIO_TIME_FONT_SIZE.sp,
            lineHeight = MarkedMetrics.AUDIO_TIME_LINE_HEIGHT.sp,
            color = NIMTheme.colors.onBubbleOther,
            maxLines = 1,
            modifier = Modifier.padding(end = MarkedMetrics.AUDIO_TEXT_PADDING_END),
        )
    }
}

@Composable
private fun MarkedAudioPlayIcon(isPlaying: Boolean, modifier: Modifier = Modifier) {
    val imageVector: ImageVector = if (isPlaying) {
        NIMTheme.icons.audioPause.resolve()
    } else {
        NIMTheme.icons.audioPlay.resolve()
    }
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        tint = NIMTheme.colors.onBubbleOther,
        modifier = modifier,
    )
}

@Composable
private fun MarkedAudioWaveform(
    seed: String,
    bubbleWidth: androidx.compose.ui.unit.Dp,
    durationText: String,
    modifier: Modifier = Modifier,
) {
    val color = NIMTheme.colors.onBubbleOther
    val timeWidth = durationText.length * 7f
    // Same as chat AudioBubble: width is calculated by audioWidth(durationMs) in proportion to minimum width + duration,
    // Then deduct the padding, play button, two gaps and duration text from the bubble width to get the number of waveform bars.
    val available = (
        bubbleWidth.value -
            MarkedMetrics.AUDIO_PADDING_H.value * 2 -
            MarkedMetrics.AUDIO_PLAY_SIZE.value -
            MarkedMetrics.AUDIO_GAP.value * 2 -
            timeWidth
        ).coerceAtLeast(0f)
    val barCount = (
        available /
            (MarkedMetrics.AUDIO_WAVE_BAR_WIDTH.value + MarkedMetrics.AUDIO_WAVE_GAP.value)
        ).toInt().coerceAtLeast(1)
    Canvas(modifier = modifier) {
        val width = size.width
        val bars = generateMarkedAudioBars(seed, barCount)
        val barWidth = MarkedMetrics.AUDIO_WAVE_BAR_WIDTH.toPx()
        val step = barWidth + MarkedMetrics.AUDIO_WAVE_GAP.toPx()
        val totalWidth = (bars.size - 1) * step + barWidth
        val startX = ((width - totalWidth) / 2f).coerceAtLeast(0f)
        val centerY = size.height / 2f
        bars.forEachIndexed { index, hDp ->
            val height = hDp.toFloat()
            drawRoundRect(
                color = color,
                topLeft = Offset(startX + index * step, centerY - height / 2f),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(1f, 1f),
            )
        }
    }
}

private fun generateMarkedAudioBars(seed: String, count: Int): List<Int> {
    val min = 4
    val max = 18
    val range = max - min
    var state = seed.hashCode().let { if (it == 0) 1 else it }
    var previous = range / 2f
    return List(count) {
        state = state xor (state shl 13)
        state = state xor (state ushr 17)
        state = state xor (state shl 5)
        val raw = kotlin.math.abs(state % 1000) / 1000f
        val smoothed = (raw + previous) / 2f
        previous = smoothed
        min + (smoothed * range).toInt()
    }
}

private fun openMarkedFile(
    item: MarkedItem,
    context: Context,
    attachmentService: MessageAttachmentService,
    downloadingIds: Set<String>,
    fileProgress: Map<String, Int>,
    onDownloading: (Set<String>) -> Unit,
    onProgress: (Map<String, Int>) -> Unit,
) {
    NIMLog.i(
        FILE_OPEN_TAG,
        "openMarkedFile start clientId=${item.messageClientId} name=${item.summaryText} path=${item.mediaSourcePath} url=${item.mediaSourceUrl}",
    )
    fun tryOpenExisting(): Boolean {
        val candidates = buildList {
            item.mediaSourcePath.takeIf { it.isNotBlank() }?.let(::add)
            add(markedFileCachePath(context, item))
        }.distinct()
        val existing = candidates.firstOrNull { path -> File(path).isFile }
        NIMLog.i(FILE_OPEN_TAG, "openMarkedFile candidates=$candidates existing=$existing")
        if (existing != null && openWithSystem(context, existing)) return true
        return false
    }
    if (tryOpenExisting()) return
    if (item.mediaSourceUrl.isBlank()) {
        NIMLog.w(FILE_OPEN_TAG, "openMarkedFile no url clientId=${item.messageClientId}")
        Toast.makeText(context, R.string.chat_search_download_failed, Toast.LENGTH_SHORT).show()
        return
    }
    if (item.messageClientId in downloadingIds) {
        NIMLog.i(FILE_OPEN_TAG, "openMarkedFile already downloading clientId=${item.messageClientId}")
        return
    }
    val target = File(markedFileCachePath(context, item)).apply { parentFile?.mkdirs() }
    NIMLog.i(FILE_OPEN_TAG, "openMarkedFile downloading clientId=${item.messageClientId} target=${target.absolutePath}")
    onDownloading(downloadingIds + item.messageClientId)
    onProgress(fileProgress + (item.messageClientId to 0))
    attachmentService.download(
        url = item.mediaSourceUrl,
        path = target.absolutePath,
        onProgress = { progress ->
            val clamped = progress.coerceIn(0, 100)
            onProgress(fileProgress + (item.messageClientId to clamped))
            NIMLog.d(FILE_OPEN_TAG, "openMarkedFile progress clientId=${item.messageClientId} progress=$clamped")
        },
        onSuccess = { path ->
            onDownloading(downloadingIds - item.messageClientId)
            onProgress(fileProgress + (item.messageClientId to 100))
            val finalPath = path.ifBlank { target.absolutePath }
            NIMLog.i(FILE_OPEN_TAG, "openMarkedFile download success clientId=${item.messageClientId} path=$finalPath")
            val success = openWithSystem(context, finalPath)
            if (!success) {
                NIMLog.e(FILE_OPEN_TAG, "openMarkedFile system open failed path=$finalPath")
                Toast.makeText(context, R.string.chat_search_download_failed, Toast.LENGTH_SHORT).show()
            }
        },
        onFailure = { error ->
            onDownloading(downloadingIds - item.messageClientId)
            onProgress(fileProgress - item.messageClientId)
            NIMLog.e(FILE_OPEN_TAG, "openMarkedFile download failed clientId=${item.messageClientId} error=$error")
            Toast.makeText(context, R.string.chat_search_download_failed, Toast.LENGTH_SHORT).show()
        },
    )
}

private fun markedFileCachePath(context: Context, item: MarkedItem): String {
    val safeName = item.summaryText.ifBlank { "file" }
    return File(context.cacheDir, "message_files/${item.messageClientId}_$safeName").absolutePath
}

/**
 * Mark page size constant. All come from the design draft `341:360` actual measurement.
 */
private object MarkedMetrics {
    val CARD_CORNER = 20.dp
    val CARD_PADDING = 12.dp
    val CARD_GAP = 10.dp

    val HEAD_PADDING_START = 4.dp
    val HEAD_GAP = 8.dp

    val AVATAR_SIZE = 40.dp
    val META_GAP = 4.dp

    val NAME_FONT_SIZE = 15
    val TIME_FONT_SIZE = 12

    /** Same buttons as `NIMSecondaryNavBar`: 44 hotspots / 24 icons*/
    val MORE_SIZE = 44.dp
    val MORE_ICON_SIZE = 24.dp

    val DIVIDER_HEIGHT = 1.dp
    val SHEET_DIVIDER_HEIGHT = 1.dp

    val BODY_FONT_SIZE = 14
    val BODY_LINE_HEIGHT = 21
    val BODY_PADDING_V = 8.dp

    val FILE_ICON_SIZE = 44.dp
    val FILE_ICON_GAP = 8.dp
    val FILE_META_GAP = 2.dp
    const val FILE_NAME_FONT_SIZE = 14
    const val FILE_NAME_LINE_HEIGHT = 20
    const val FILE_META_FONT_SIZE = 11
    const val FILE_META_LINE_HEIGHT = 16
    const val FILE_META_ALPHA = 0.6f

    val AUDIO_HEIGHT = 48.dp
    val AUDIO_PADDING_H = 12.dp
    val AUDIO_GAP = 6.dp
    val AUDIO_PLAY_SIZE = 32.dp
    val AUDIO_WAVE_BAR_WIDTH = 2.dp
    val AUDIO_WAVE_GAP = 4.dp
    const val AUDIO_TIME_FONT_SIZE = 12
    const val AUDIO_TIME_LINE_HEIGHT = 16
    val AUDIO_TEXT_PADDING_END = 12.dp

}

/**
 * Create a factory for [MarkedListViewModel].
 *
 * `MarkedListViewModel` requires `conversationId` and cannot be constructed without parameters.
 * Implement `Factory` directly instead of using initializer DSL:
 * The name of the latter has changed between different lifecycle versions, and the direct implementation is the most stable.
 */
@Composable
internal fun markedListViewModelFactory(conversationId: String): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MarkedListViewModel(conversationId) as T
    }
