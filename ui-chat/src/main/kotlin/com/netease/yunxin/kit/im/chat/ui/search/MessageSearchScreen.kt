package com.netease.yunxin.kit.im.chat.ui.search

import android.content.Context

import android.widget.ImageView
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.netease.yunxin.kit.chatcore.i18n.LocaleController
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.message.MessageAttachmentService
import com.netease.yunxin.kit.chatcore.message.MessageSearchType
import com.netease.yunxin.kit.chatcore.message.NIMessage
import com.netease.yunxin.kit.chatcore.util.NIMFileUtils
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.attachment.openWithSystem
import com.netease.yunxin.kit.im.chat.ui.bubble.FileTypeIcon
import com.netease.yunxin.kit.im.chat.ui.common.NIMMessageTimeDisplay
import com.netease.yunxin.kit.im.chat.ui.viewer.ImageViewer
import com.netease.yunxin.kit.im.chat.ui.viewer.VideoPlayerScreen
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun MessageSearchScreen(
    conversationId: String,
    initialType: MessageSearchType,
    sessionKey: String,
    onBack: () -> Unit,
    onOpenMessage: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val vm: MessageSearchViewModel = viewModel(
        key = "message_search_$sessionKey",
        factory = MessageSearchViewModelFactory(conversationId, initialType),
    )
    val state by vm.state.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    val types = listOf(MessageSearchType.TEXT, MessageSearchType.FILE, MessageSearchType.MEDIA)
    val labels = listOf(R.string.chat_search_messages, R.string.chat_search_file, R.string.chat_search_photos_videos)
    val fileProgress = remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    val fileDownloading = remember { mutableStateOf<Set<String>>(emptySet()) }
    val context = LocalContext.current
    val attachmentService = remember { MessageAttachmentService() }
    var openedMedia by remember { mutableStateOf<NIMessage?>(null) }
    Box(modifier.fillMaxSize().background(NIMTheme.colors.surface)) {
        Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    NIMTheme.icons.back.resolve(),
                    stringResource(R.string.chat_back),
                    tint = NIMTheme.colors.onSurface,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            SearchField(
                value = input,
                onValueChange = { input = it },
                onSearch = { vm.submit(input) },
                onClear = {
                    input = ""
                    // When clearing the input, clear the keywords and three-Tab results in the VM;
                    // If you are currently in File/Media, press the empty keyword to reload immediately; switching to other Tabs will also load automatically.
                    vm.clearQuery()
                },
                modifier = Modifier.weight(1f),
            )
        }
        SearchTabs(
            types = types,
            labels = labels,
            selectedType = state.selectedType,
            onSelect = vm::selectType,
        )
        val tab = state.tab(state.selectedType)
        when (tab.status) {
            MessageSearchStatus.LOADING -> com.netease.yunxin.kit.chatcore.ui.component.NIMLoadingState(Modifier.fillMaxSize())
            MessageSearchStatus.ERROR -> com.netease.yunxin.kit.chatcore.ui.component.NIMStateView(
                title = stringResource(R.string.chat_search_load_failed), subtitle = tab.error,
                actionText = stringResource(R.string.chat_search_retry), onAction = vm::retry,
                modifier = Modifier.fillMaxSize(),
            )
            MessageSearchStatus.EMPTY -> SearchEmptyState(
                message = stringResource(
                    if (state.selectedType == MessageSearchType.TEXT) {
                        R.string.chat_search_messages_empty
                    } else {
                        R.string.chat_search_empty
                    },
                ),
                modifier = Modifier.fillMaxSize(),
            )
            MessageSearchStatus.IDLE, MessageSearchStatus.CONTENT -> if (
                state.selectedType == MessageSearchType.TEXT &&
                tab.searchedQuery == null
            ) {
                // When you enter the Messages Tab for the first time and have not searched yet, the design draft is displayed in an empty state;
                // Documents / Photos-Videos remain unsearched.
                SearchEmptyState(
                    message = stringResource(R.string.chat_search_messages_empty),
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                when (state.selectedType) {
                    MessageSearchType.TEXT -> TextResults(tab.items, state.query, onOpenMessage, vm::loadMore)
                    MessageSearchType.FILE -> FileResults(
                        items = tab.items,
                        progress = fileProgress.value,
                        downloading = fileDownloading.value,
                        onDownload = { message ->
                            val file = message.content as? Content.File ?: return@FileResults
                            if (file.path.isNotBlank() && File(file.path).exists()) {
                                openWithSystem(context, file.path)
                                return@FileResults
                            }
                            if (message.messageClientId in fileDownloading.value) return@FileResults
                            val target = File(context.cacheDir, "message_files/${message.messageClientId}_${file.name}").apply { parentFile?.mkdirs() }
                            fileDownloading.value = fileDownloading.value + message.messageClientId
                            fileProgress.value = fileProgress.value + (message.messageClientId to 0)
                            attachmentService.download(
                                url = file.url,
                                path = target.absolutePath,
                                onProgress = { value -> fileProgress.value = fileProgress.value + (message.messageClientId to value) },
                                onSuccess = { path ->
                                    fileDownloading.value = fileDownloading.value - message.messageClientId
                                    fileProgress.value = fileProgress.value + (message.messageClientId to 100)
                                    openWithSystem(context, path)
                                },
                                onFailure = {
                                    fileDownloading.value = fileDownloading.value - message.messageClientId
                                    fileProgress.value = fileProgress.value - message.messageClientId
                                    Toast.makeText(context, R.string.chat_search_download_failed, Toast.LENGTH_SHORT).show()
                                },
                            )
                        },
                        onOpenMessage = onOpenMessage,
                        onLoadMore = vm::loadMore,
                    )
                    MessageSearchType.MEDIA -> MediaResults(
                        items = tab.items,
                        onOpen = onOpenMessage,
                        onLoadMore = vm::loadMore,
                        onOpenMedia = { openedMedia = it },
                    )
                }
            }
        }
        }
        openedMedia?.let { message ->
            when (val content = message.content) {
                is Content.Image -> ImageViewer(
                    image = content,
                    onDismiss = { openedMedia = null },
                    modifier = Modifier.fillMaxSize(),
                )
                is Content.Video -> VideoPlayerScreen(
                    video = content,
                    onDismiss = { openedMedia = null },
                    modifier = Modifier.fillMaxSize(),
                )
                else -> Unit
            }
        }
    }
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(NIMTheme.colors.surfaceVariant)
            .padding(start = 15.dp, end = if (value.isEmpty()) 15.dp else 4.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                NIMTheme.icons.search.resolve(),
                stringResource(R.string.chat_search_hint),
                tint = NIMTheme.colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = TextStyle(color = NIMTheme.colors.onSurface, fontSize = 13.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                text = stringResource(R.string.chat_search_hint),
                                color = NIMTheme.colors.onSurfaceVariant,
                                fontSize = 13.sp,
                                maxLines = 1,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            if (value.isNotEmpty()) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        NIMTheme.icons.clearInput.resolve(),
                        stringResource(R.string.chat_search_clear),
                        tint = Color.Unspecified,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchTabs(
    types: List<MessageSearchType>,
    labels: List<Int>,
    selectedType: MessageSearchType,
    onSelect: (MessageSearchType) -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        // Draw the dividing line below the Tab first; draw the Tab row later, and the selection indicator line covers the dividing line.
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(0.5.dp)
                .background(NIMTheme.colors.divider),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            types.forEachIndexed { index, type ->
                val selected = type == selectedType
                Column(
                    modifier = Modifier
                        .height(48.dp)
                        .clickable { onSelect(type) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text(
                        text = stringResource(labels[index]),
                        color = if (selected) NIMTheme.colors.onSurface else NIMTheme.colors.onSurfaceVariant,
                        fontSize = 13.sp,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(9.dp))
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(1.5.dp))
                            .background(if (selected) NIMTheme.colors.onSurface else Color.Transparent),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchEmptyState(message: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        androidx.compose.foundation.Image(
            painter = painterResource(R.drawable.nim_search_empty),
            contentDescription = null,
            modifier = Modifier.size(width = 122.dp, height = 91.dp),
            contentScale = ContentScale.Fit,
        )
        Text(
            text = message,
            color = NIMTheme.colors.onSurfaceVariant,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
private fun TextResults(items: List<NIMessage>, keyword: String, onOpen: (String, String) -> Unit, onLoadMore: () -> Unit) {
    val listState = rememberLazyListState()
    val context = LocalContext.current
    LoadMoreEffect(listState, items.size, onLoadMore)
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        itemsIndexed(
            items,
            key = { index, message -> message.key.ifBlank { "msg_$index" } },
        ) { _, message ->
            SearchRow(message, message.content.asSearchText(context), keyword) { onOpen(message.conversationId, message.messageClientId) }
        }
    }
}

@Composable
private fun FileResults(
    items: List<NIMessage>,
    progress: Map<String, Int>,
    downloading: Set<String>,
    onDownload: (NIMessage) -> Unit,
    onOpenMessage: (String, String) -> Unit,
    onLoadMore: () -> Unit,
) {
    val listState = rememberLazyListState()
    LoadMoreEffect(listState, items.size, onLoadMore)
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        itemsIndexed(
            items,
            key = { index, message -> message.key.ifBlank { "msg_$index" } },
        ) { _, message ->
            FileSearchRow(
                message = message,
                progress = progress[message.messageClientId] ?: 0,
                downloading = message.messageClientId in downloading,
                onClick = { onDownload(message) },
            )
        }
    }
}

@Composable
private fun FileSearchRow(
    message: NIMessage,
    progress: Int,
    downloading: Boolean,
    onClick: () -> Unit,
) {
    val content = message.content as? Content.File ?: return
    val meta = fileSearchMeta(
        sizeText = NIMFileUtils.formatSize(content.size),
        senderName = message.senderName,
        senderId = message.senderId,
        sentAt = NIMMessageTimeDisplay.text(message.createTime),
    )
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DownloadableFileIcon(content.name, downloading, progress, Modifier.size(40.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                content.name,
                color = NIMTheme.colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
            Text(
                text = meta,
                color = NIMTheme.colors.onSurfaceVariant,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = {}, enabled = false) {
            Icon(NIMTheme.icons.headerMore.resolve(), null, tint = NIMTheme.colors.onSurfaceVariant)
        }
    }
}

/** Files result side information order: size · sender sent time (only space between sender and time).*/
internal fun fileSearchMeta(
    sizeText: String,
    senderName: String,
    senderId: String,
    sentAt: String,
): String {
    val senderTime = listOf(senderName.ifBlank { senderId }, sentAt)
        .filter { it.isNotBlank() }
        .joinToString(" ")
    return listOf(sizeText, senderTime)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
}

@Composable
private fun DownloadableFileIcon(name: String, downloading: Boolean, progress: Int, modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        FileTypeIcon(
            name = name,
            modifier = Modifier.fillMaxSize(),
        )
        if (downloading) {
            val arcColor = NIMTheme.colors.primary
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize().padding(2.dp)) {
                drawArc(
                    color = arcColor,
                    startAngle = -90f,
                    sweepAngle = progress.coerceIn(0, 100) * 3.6f,
                    useCenter = false,
                    style = Stroke(width = 3.dp.toPx()),
                )
            }
        }
    }
}

@Composable
private fun LoadMoreEffect(listState: androidx.compose.foundation.lazy.LazyListState, size: Int, onLoadMore: () -> Unit) {
    LaunchedEffect(listState, size) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .collect { index -> if (index != null && size > 0 && index >= size - 5) onLoadMore() }
    }
}

private data class MediaMonth(val key: String, val title: String, val items: List<NIMessage>)

@Composable
private fun MediaResults(items: List<NIMessage>, onOpen: (String, String) -> Unit, onLoadMore: () -> Unit, onOpenMedia: (NIMessage) -> Unit) {
    val listState = rememberLazyListState()
    LoadMoreEffect(listState, items.size, onLoadMore)
    val months = remember(items) { groupMediaByMonth(items) }
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        months.forEach { month ->
            item(key = "month_${month.key}") {
                Text(month.title, color = NIMTheme.colors.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp))
                month.items.chunked(MEDIA_COLUMNS).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { message ->
                            MediaThumbnail(message, onOpenMedia, onOpen, Modifier.weight(1f).aspectRatio(1f))
                        }
                        repeat(MEDIA_COLUMNS - row.size) { Spacer(Modifier.weight(1f).aspectRatio(1f)) }
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

private const val MEDIA_COLUMNS = 4
private const val IMAGE_THUMB_SIZE = 360

@Composable
private fun MediaThumbnail(message: NIMessage, onOpenMedia: (NIMessage) -> Unit, onOpen: (String, String) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val content = message.content
    val source = when (content) {
        is Content.Image -> content.path.ifBlank { content.url }
        is Content.Video -> content.path.ifBlank { content.url }.let { if (content.path.isBlank()) videoThumbUrl(it) else it }
        else -> ""
    }
    Box(
        modifier = modifier.clip(RoundedCornerShape(2.dp)).background(NIMTheme.colors.surfaceVariant)
            .clickable { onOpenMedia(message) },
    ) {
        if (source.isNotBlank()) {
            AndroidView(
                factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.CENTER_CROP } },
                update = { view ->
                    Glide.with(context.applicationContext).load(source).diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                        .override(IMAGE_THUMB_SIZE).centerCrop().into(view)
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (content is Content.Video) {
            Text("▶", color = Color.White, fontSize = 18.sp, modifier = Modifier.align(Alignment.Center))
        }
    }
}

private fun videoThumbUrl(url: String): String = if (url.contains("?")) "$url&vframe=1" else "$url?vframe=1"

private fun groupMediaByMonth(items: List<NIMessage>): List<MediaMonth> {
    val locale = LocaleController.currentLocale()
    val nowYear = Calendar.getInstance().get(Calendar.YEAR)
    val monthFormat = SimpleDateFormat("yyyy-MM", locale)
    val dayFormat = SimpleDateFormat("yyyy-MM-dd", locale)
    val monthTitleFormat = SimpleDateFormat("MMMM", locale)
    val monthTitleWithYear = SimpleDateFormat("yyyy MMMM", locale)
    val dayTitleFormat = SimpleDateFormat("MM-dd", locale)
    val dayTitleWithYear = SimpleDateFormat("yyyy-MM-dd", locale)
    return items.groupBy { monthFormat.format(Date(it.createTime)) }.toSortedMap(reverseOrder()).map { (monthKey, monthItems) ->
        val monthDate = monthFormat.parse(monthKey) ?: Date()
        val monthTitle = if (Calendar.getInstance().apply { time = monthDate }.get(Calendar.YEAR) == nowYear) monthTitleFormat.format(monthDate) else monthTitleWithYear.format(monthDate)
        MediaMonth(monthKey, monthTitle, monthItems.sortedByDescending { it.createTime })
    }
}

@Composable
private fun SearchRow(message: NIMessage, text: String, keyword: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        NIMAvatar(url = message.senderAvatar, name = message.senderName, colorKey = message.senderId, modifier = Modifier.size(36.dp), size = 36.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(message.senderName, color = NIMTheme.colors.onSurface, fontSize = 13.sp, maxLines = 1)
            Text(
                text = searchPreview(text, keyword, NIMTheme.colors.primary),
                color = NIMTheme.colors.onSurfaceVariant,
                fontSize = 12.sp,
                maxLines = 1,
                softWrap = false,
                overflow = androidx.compose.ui.text.style.TextOverflow.Clip,
            )
        }
    }
}

private fun searchPreview(text: String, keyword: String, highlightColor: Color): AnnotatedString {
    val normalizedKeyword = keyword.trim()
    if (normalizedKeyword.isEmpty()) {
        return AnnotatedString(text)
    }
    val matchIndex = text.indexOf(normalizedKeyword, ignoreCase = true)
    if (matchIndex < 0) {
        return AnnotatedString(text)
    }
    val end = (matchIndex + normalizedKeyword.length).coerceAtMost(text.length)
    val contextLength = 24
    val start = (matchIndex - contextLength).coerceAtLeast(0)
    val finish = (end + contextLength).coerceAtMost(text.length)
    val prefix = if (start > 0) "…" else ""
    val suffix = if (finish < text.length) "…" else ""
    return buildAnnotatedString {
        append(prefix)
        append(text.substring(start, matchIndex))
        val highlightStart = length
        append(text.substring(matchIndex, end))
        addStyle(
            SpanStyle(color = highlightColor, fontWeight = FontWeight.Medium),
            highlightStart,
            length,
        )
        append(text.substring(end, finish))
        append(suffix)
    }
}

private fun Content.asSearchText(context: Context): String = when (this) {
    is Content.Text -> text
    is Content.File -> name
    is Content.Image -> context.getString(R.string.chat_preview_image)
    is Content.Video -> context.getString(R.string.chat_preview_video)
    else -> ""
}
