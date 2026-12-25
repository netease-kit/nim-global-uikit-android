/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.list

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.netease.yunxin.kit.im.chat.ui.ReactionItem
import com.netease.yunxin.kit.im.chat.ui.UnknownReactionItem
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.message.ConversationType
import com.netease.yunxin.kit.chatcore.message.MessageStatus
import com.netease.yunxin.kit.chatcore.message.MessageGrouper
import com.netease.yunxin.kit.chatcore.message.NIMessage
import com.netease.yunxin.kit.chatcore.message.QuotedMediaPreview
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.layout.Arrangement

/**
 * Message list。
 *
 * ## adopt `reverseLayout = true`
 *
 * List from**The bottom grows upward**：Index 0 Yes**Latest**news，Visually at the bottom。
 *
 * Reason：IM inside 95% The operation is「See the latest news at the bottom of the post」。
 * Positive sequence layout depends on「Manually for each new message scrollToItem」realize，It shakes when scrolling，
 * Moreover, the position easily jumps when the user swipes up.。Reverse layout lets「Stick to the bottom」become natural state（index 0）。
 *
 * Prices and Countermeasures：
 *
 * | question | Countermeasures |
 * | --- | --- |
 * | Visual order is the opposite of data order | `items` pass `items.reversed()` |
 * | 「at the bottom」= `firstVisibleItemIndex == 0` | see [isAtBottom] |
 * | 「load more」at the top of the visual = end of list | see [onLoadMore] |
 *
 * ## Three rules for automatic bottoming（Architecture documentation 3.5）
 *
 * ```
 * New message arrives：
 *     at the bottom   → Automatically scroll to the latest
 *     not at the bottom → Don't roll，No new message notifications will be displayed either（User 2026-12-22 Request removal）
 *     Posted by myself → No matter what, get to the end
 * ```
 *
 * **Don’t do Article 3**words，Users cannot see the messages they sent after clicking Send.（Because I stopped and read history），
 * You will think it was not sent out。
 *
 * **No judgment「whether at the bottom」Just get lost**words，When a user scrolls through history, a message comes and is dragged back to the bottom.——
 * This is IM The most complained about experience issues。
 *
 * @param items have passed [MessageGrouper] Assembled list items，**time ascending order**
 * @param isLoadingMore Is loading more（for bottom display loading）
 * @param hasMore Is there more history
 * @param onLoadMore Fired when sliding to the top of the visual
 * @param onAvatarClick Head portrait
 * @param onLongPress Long press message
 */
@Composable
fun MessageList(
    listItems: List<MessageGrouper.ListItem>,
    modifier: Modifier = Modifier,
    isLoadingMore: Boolean = false,
    hasMore: Boolean = true,
    onLoadMore: () -> Unit = {},
    onAvatarClick: (NIMessage) -> Unit = {},
    /**
     * Long press message。The second parameter is the rectangle of this message on the screen。
     *
     * The reason for the rectangle is that the long press menu will pop up near the message.，
     * The menu is a floating layer，Must know the exact location of the message。
     */
    onLongPress: (NIMessage, Rect, List<NIMessage>, NIMessage?) -> Unit = { _, _, _, _ -> },
    /**
     * Click the emoticon icon below the message。
     *
     * Return message and expression index：Open the emoticon panel for the message and highlight「Which one did I order?」。
     * with [onLongPress] Separated because of different semantics——Long press yes「operate this message」，
     * The dot mark is「look/Change the emoticon of this message」，Shouldn't share the same entrance。
     */
    onReactionClick: (NIMessage, Long) -> Unit = { _, _ -> },
    /** Click the first one in the message corner area「Quick emoticon entry」，With complete picture group for pop-up preview reuse*/
    onAddReactionClick: (NIMessage, Rect, List<NIMessage>) -> Unit = { _, _, _ -> },
    /**
     * Click on the withdrawal prompt「Re-edit」。
     *
     * bring message：The caller needs the original text and `revokedAtMs` Verify 2 minute aging。
     */
    onReeditClick: (NIMessage) -> Unit = {},
    /**
     * Click on the withdrawal prompt「Re-edit」。
     *
     * bring message：The caller needs the original text and `revokedAtMs` Verify 2 minute aging。
     */
    /** Whether to use multiple selection mode*/
    selecting: Boolean = false,
    /** Checked messages clientId*/
    selectedIds: Set<String> = emptySet(),
    /** Click the entire row to toggle the check*/
    onToggleSelect: (NIMessage) -> Unit = {},
    onResend: (NIMessage) -> Unit = {},
    /** 「whether at the bottom」change callback（Used to decide whether to automatically bottom out）。*/
    onAtBottomChange: (Boolean) -> Unit = {},
    /**
     * Whether to display「Read/unread」Status。
     *
     * Shown in both single chat and group chat，But the semantics are different：
     * - Private chat：Did the other party read it?（binary，double hook）
     * - group chat：N How many of you have read it?（progress loop → Full read becomes double check）
     *
     * Group chat still requires cooperation [isTeam] Only then will you enter the degree loop branch。
     */
    showReadStatus: Boolean = false,
    /**
     * Whether to group chat。
     *
     * decide「Read」Which expression to use：`true` → progress loop，`false` → double hook。
     * A single parameter instead of from `conversationType` inference：
     * This component does not hold session context，Receive only the boolean values required for rendering。
     */
    isTeam: Boolean = false,
    /**
     * Click the group message read icon → View read details。
     *
     * Only effective in group chat（No single chat「who read」Details can be seen）。
     * Default empty implementation，Can be ignored if the caller does not care。
     */
    onReadStatusClick: (clientId: String) -> Unit = {},
    /** news actually coming in LazyColumn Callback when the combination area is visible，Used for group read receipts。*/
    onMessageVisible: (NIMessage) -> Unit = {},
    /** The timestamp that the other party has read；0 Indicates unknown*/
    peerReadTime: Long = 0L,
    /** Private chat SDK `isPeerRead` Calibration results（clientId → Has it been read?）；Empty means not calibrated yet*/
    peerReadStates: Map<String, Boolean> = emptyMap(),
    /** Emoticon responses on every message，key = messageClientId*/
    reactions: Map<String, List<ReactionItem>> = emptyMap(),
    /** Unknown quick comment original projection on each message，key = messageClientId*/
    unknownReactions: Map<String, List<UnknownReactionItem>> = emptyMap(),
    onUnknownReactionClick: (NIMessage, Long, String?) -> Unit = { _, _, _ -> },
    /** Voice message currently playing key；null means no*/
    playingAudioKey: String? = null,
    audioProgressMs: Long = 0L,
    fileDownloadProgress: Map<String, Int> = emptyMap(),
    /** Click speech bubble*/
    onAudioClick: (NIMessage) -> Unit = {},
    /** Click image thumbnail（Whole set of picture messages + subscript）。Messages are used for scenarios such as viewer forwarding that require complete objects.*/
    onImageClick: (List<NIMessage>, Int) -> Unit = { _, _ -> },
    /** Click the video bubble*/
    onVideoClick: (NIMessage) -> Unit = {},
    /** Click the file bubble*/
    onFileClick: (NIMessage) -> Unit = {},
    onQuoteMediaClick: (NIMessage, QuotedMediaPreview) -> Unit = { _, _ -> },
    /** Click merge forwarding bubble → Open the merge forwarding details page（Nested merge forwarding also goes here）*/
    onForwardedHistoryClick: (NIMessage, Content.ForwardedHistory) -> Unit = { _, _ -> },
    /**
     * Number of historical pages successfully loaded。
     *
     * Only shown when multiple pages of history have been loaded「no more news」；
     * Initially only one page and `hasMore = false` Do not display this prompt when。
     */
    historyPageCount: Int = 0,

    /**
     * Merge forwarding details page mode（Design draft 413:1486）。
     *
     * - All messages display nickname and avatar；Uniformly displayed according to the receiving style：Avatar left、content/bubble right，
     *     The messages you send are also on the left（User 2026-12-22 Confirm）；
     * - `showAvatar/showSenderName` pass true，All messages have reserved avatar slots，
     *     The messages you send must also display your avatar.；
     * - Do not render emoticon response bar（`reactions` pass empty）。
     *
     * ## 2026-12-22 Correction：Your profile picture should also be displayed on your messages
     *
     * previously `MessageRow(forwardDetail=true)` force `isSelf=false`、Everyone keep left，
     * But the message I sent because `reserveAvatarSlot` Use truth isSelf Calculate and lose the avatar slot。
     * Now keep the details page uniformly receiving the left and right layout of the style，All messages（including myself）All slots display avatars。
     */
    forwardDetail: Boolean = false,
) {
    val listState = rememberLazyListState()

    // Is there「bottom」= reverseLayout down firstVisibleItemIndex == 0
    val isAtBottom by remember {
        derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 }
    }

    // put「whether at the bottom」Report to outer layer（Used for automatic bottoming judgment）
    LaunchedEffect(isAtBottom) {
        onAtBottomChange(isAtBottom)
    }

    // The latest news key，used to judge「Is there any new news coming in?」
    val newestKey = listItems.lastOrNull()?.key

    // New messages sent by myself vs Posted by someone else：Damn isSelf distinguish
    val newestIsSelf = (listItems.lastOrNull() as? MessageGrouper.ListItem.Message)
        ?.message?.isSelf == true

    AutoScrollToBottom(
        listState = listState,
        newestKey = newestKey,
        newestIsSelf = newestIsSelf,
        isAtBottom = isAtBottom,
    )

    // Slide to the top of the visual（= end of list）load more
    LoadMoreEffect(
        listState = listState,
        itemCount = listItems.size,
        hasMore = hasMore,
        isLoadingMore = isLoadingMore,
        onLoadMore = onLoadMore,
    )

    KeepPositionOnPrepend(
        listState = listState,
        listItems = listItems,
        isLoadingMore = isLoadingMore,
    )

    // When the list is empty and history is still considered，Trigger a load at the bottom。
    //
    // ## why this
    //
    // Just rely on「scroll stopped」Trigger has a fatal weakness：**When there is no message in the list，
    // Users have nothing to scroll through**，`isScrollInProgress` never from true change false，
    // So once the first load fails（Or haven't come back yet），The page is pure white and never moves。
    // Actual cold start log：`itemCount=0` → No more triggers after that。
    //
    // v4 List no「Chat page is empty」This item，There is no empty screen in the design draft either.，
    // So here**Don’t create your own copywriting**，Only make up for one pull opportunity。
    LaunchedEffect(listItems.isEmpty(), hasMore, isLoadingMore) {
        if (listItems.isEmpty() && hasMore && !isLoadingMore) {
            onLoadMore()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        // reverse layout：index 0 at the bottom
        reverseLayout = true,
        // ⚠️ reverseLayout = true the default Arrangement.Top Yes「Reverse layout top」
        // = Vision**bottom**，As a result, when there are few messages, all messages are posted to the bottom.。
        //
        // To be aligned with the visual top，Must be specified explicitly `Arrangement.Top`（Semantics on the reverse axis
        // Yes「Arrange from starting point」= Vision from top to bottom）。User 2026-12-10：
        // > 「If only a few messages are retrieved，Messages should be displayed at the top of the chat page」
        verticalArrangement = Arrangement.Top,
    ) {
        // reverseLayout down items Pass it in reverse，Otherwise, the visual order will be completely wrong.
        val display = listItems.asReversed()

        // visual top（The earliest history）loading prompt。
        // this list reverseLayout=true，visual top correspondence list the tail of；Therefore the prompt must
        // Declared after the message item，to appear at the top，instead of the bottom of the fold。
        items(
            items = display,
            key = { it.key },
            contentType = { listItem -> contentTypeOf(listItem) },
        ) { listItem ->
            when (listItem) {
                is MessageGrouper.ListItem.Separator ->
                    TimeSeparator(text = listItem.text)

                is MessageGrouper.ListItem.Message -> {
                    LaunchedEffect(listItem.message.messageClientId) {
                        onMessageVisible(listItem.message)
                    }
                    // The one in the picture group that was long-pressed，Used for pop-up window preview（User 2026-12-17）
                    var pressedImageRef by remember { mutableStateOf<NIMessage?>(null) }
                    MessageRow(
                        message = listItem.message,
                        showAvatar = if (forwardDetail) true else listItem.showAvatar,
                        showSenderName = if (forwardDetail) true else listItem.showSenderName,
                        tailCorner = listItem.tailCorner,
                        // General chat page：Leave group chat messages for each other（Whether to paint or not is another matter），Private chat/Don't keep it for yourself。
                        // Merge forwarding details page：All messages are slotted and avatars are displayed，including myself。
                        reserveAvatarSlot = if (forwardDetail) {
                            true
                        } else {
                            !listItem.message.isSelf &&
                                listItem.message.conversationType == ConversationType.TEAM
                        },
                        forwardDetail = forwardDetail,
                        modifier = Modifier.padding(
                            // Items that have been merged into the picture group（isContinuation）Does not take up any space，
                            // The spacing must also be 0——Otherwise, there will be invisible gaps between the three pictures.。
                            top = when {
                                listItem.isContinuation -> 0.dp
                                listItem.tightTop -> ChatMetrics.Row.GROUP_ITEM_GAP
                                else -> ChatMetrics.Row.GROUP_GAP
                            },
                        ),
                        onAvatarClick = { onAvatarClick(listItem.message) },
                        // MessageRow Only return location，The message itself is added here——
                        // Should you know yourself or not?「Which message is it?」，That's a list thing
                        // The one in the picture group that was long-pressed（User 2026-12-17：The pop-up window only displays this one）
                        onLongPress = { bounds ->
                            onLongPress(listItem.message, bounds, listItem.imageRun, pressedImageRef)
                        },
                        onLongPressImage = { img -> pressedImageRef = img },
                        reactions = if (forwardDetail) emptyList() else {
                            reactions[listItem.message.messageClientId].orEmpty()
                        },
                        unknownReactions = if (forwardDetail) emptyList() else {
                            unknownReactions[listItem.message.messageClientId].orEmpty()
                        },
                        onReactionClick = { index -> onReactionClick(listItem.message, index) },
                        onUnknownReactionClick = { rawIndex, extension ->
                            onUnknownReactionClick(listItem.message, rawIndex, extension)
                        },
                        onAddReactionClick = { bounds ->
                            onAddReactionClick(listItem.message, bounds, listItem.imageRun)
                        },
                        onReeditClick = { onReeditClick(listItem.message) },
                        selecting = if (forwardDetail) false else selecting,
                        selected = listItem.message.messageClientId in selectedIds,
                        onToggleSelect = { onToggleSelect(listItem.message) },
                        onResend = { onResend(listItem.message) },
                        imageRun = listItem.imageRun,
                        hideAsImageContinuation = listItem.isContinuation,
                        // The read judgment is placed here and calculated uniformly.：only「Private chat + Posted by myself + Successfully」
                        // only have「Did the other party read it?」this matter。
                        //
                        // Why not pass it on peerReadTime let MessageRow Compare yourself：
                        // Then each row must access this number，any time peerReadTime
                        // Changes will reorganize all rows。Calculate the Boolean value here，
                        // The parameters of unread lines remain unchanged.，There will be no reorganization。
                        // Align old projects ChatBaseMessageViewHolder：Not turned on readReceiptEnabled of
                        // Messages are not displayed as read/unread corner mark（historical news、Messages may be forwarded without acknowledgment）。
                        showReadStatus = showReadStatus &&
                            listItem.message.isSelf &&
                            listItem.message.status == MessageStatus.SUCCESS &&
                            listItem.message.readReceiptEnabled,
                        // Single chat has been read：priority use SDK `isPeerRead` Calibration results（peerReadStates），
                        // Messages not calibrated to are inherited `createTime <= peerReadTime` timestamp judgment。
                        isRead = peerReadStates[listItem.message.messageClientId]
                            ?: (peerReadTime > 0 &&
                                listItem.message.createTime <= peerReadTime),
                        isTeam = isTeam,
                        // Only group chats will give click callbacks：The single chat has been read「Did the other party read it?」，
                        // No「Details」Can be seen，Giving a callback only caused the user to click without any response.。
                        onReadStatusClick = if (isTeam) {
                            { onReadStatusClick(listItem.message.messageClientId) }
                        } else {
                            null
                        },
                        // The playback status is converted into a Boolean value here and then distributed.，Same reason isRead：
                        // pass key going down will make every row access it，key A total reorganization
                        isPlayingAudio = playingAudioKey == listItem.message.key,
                        audioProgressMs = if (playingAudioKey == listItem.message.key) audioProgressMs else 0L,
                        fileDownloadProgress = fileDownloadProgress[listItem.message.messageClientId] ?: 0,
                        onAudioClick = onAudioClick,
                        onImageClick = onImageClick,
                        onVideoClick = onVideoClick,
                        onFileClick = onFileClick,
                        onQuoteMediaClick = onQuoteMediaClick,
                        onForwardedHistoryClick = onForwardedHistoryClick,
                    )
                }
            }
        }

        // The loading hint at the top of the visual must be placed after the message item：
        // reverseLayout The top of the lower visual corresponds to the tail of the list，If you put it in front, it will go to the bottom of the home screen.。
        // group chat/The discussion group is no longer displayed「no more news」end prompt；Only keep the hint when loading more。
        if (isLoadingMore) {
            item(key = "loading_header") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = ChatMetrics.Time.VERTICAL_PADDING),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.chat_sending),
                        fontSize = 12.sp,
                        color = NIMTheme.colors.messageTimeText,
                    )
                }
            }
        }
    }

    }
}

/**
 * divided by content type `contentType`。
 *
 * This is `LazyColumn` The reuse pool is grouped by：**Same contentType of item Will reuse the same set of combinations**。
 *
 * if not given（Or give them all the same value），Text lines and image lines will reuse each other，
 * Causes flickering when switching、And the reuse pool is full of「Mismatch」combination。
 */
private fun contentTypeOf(item: MessageGrouper.ListItem): String = when (item) {
    is MessageGrouper.ListItem.Separator -> "sep"
    is MessageGrouper.ListItem.Message -> when (val content = item.message.content) {
        is Content.Text -> "text"
        is Content.Image -> "image"
        is Content.Audio -> "audio"
        is Content.Video -> "video"
        is Content.File -> "file"
        is Content.Sticker -> "sticker"
        is Content.Call -> "call"
        is Content.Location -> "location"
        is Content.ForwardedHistory -> "forward"
        is Content.Tip -> "tip"
        is Content.Notification -> "notice"
        // Only truly unknown types fall under other。
        // Listed above category by category（rather than a sentence else）This is to allow new types to be added
        // The compiler reports an error reminder here——Otherwise the new type will silently reuse the wrong combination。
        is Content.Unsupported -> "unsupported:${content.rawType}"
    }
}

/**
 * When loading more**maintain visual position**。
 *
 * ## why needed
 *
 * `reverseLayout = true` down，Newly inserted old messages are in the list**tail**（above visual top）。
 * Compose of LazyColumn Although using stable `key` Can recognize「Still the same batch of items」，
 * But the anchor point is「first visible item」——Once the user is stopping at the top、Old messages are inserted before it，
 * anchor item index changed，The list will be shifted as a whole。
 *
 * ## practice
 *
 * remember「The one at the top before loading key + offset」，Use after loading is complete
 * `scrollToItem(newIndexOfKey, sameOffset)` Move it back to its original screen position。
 * This is RecyclerView of `stackFromEnd` Ideas，Just handwriting here，because
 * LazyList no equivalent API。
 *
 * @param itemCount Current total number of entries（Changes are deemed to be「Something new comes in」）
 */
@Composable
private fun KeepPositionOnPrepend(
    listState: LazyListState,
    listItems: List<MessageGrouper.ListItem>,
    isLoadingMore: Boolean,
) {
    // record「The moment loading is initiated」anchor point
    var pendingAnchor by remember { mutableStateOf<Anchor?>(null) }

    // Start loading：Grab the one at the top of the current visual field
    LaunchedEffect(isLoadingMore) {
        if (!isLoadingMore) return@LaunchedEffect
        val layout = listState.layoutInfo
        // reverseLayout down「visual top」is among the visible items index the biggest one
        val topVisible = layout.visibleItemsInfo.maxByOrNull { it.index } ?: return@LaunchedEffect
        pendingAnchor = Anchor(topVisible.index, topVisible.offset)
    }

    // Loading ends：press key Retrieve the same article，restore its index with offset
    LaunchedEffect(listItems.size, isLoadingMore) {
        if (isLoadingMore) return@LaunchedEffect
        val anchor = pendingAnchor ?: return@LaunchedEffect
        pendingAnchor = null

        val display = listItems.asReversed()
        // The anchor item is in the old list index（reverseLayout semantically = display subscript）
        val key = runCatching { display[anchor.index].key }.getOrNull() ?: return@LaunchedEffect
        val newIndex = display.indexOfFirst { it.key == key }
        if (newIndex >= 0 && newIndex != anchor.index) {
            // use scrollTo（No animation）instead of animate：The displacement is「Make up for the original position」，It's dazzling when you move
            listState.scrollToItem(newIndex, anchor.offset)
        }
    }
}

/** Load more position anchors*/
private data class Anchor(val index: Int, val offset: Int)

/**
 * Automatic bottoming。Implement architecture documentation 3.5 three rules of。
 *
 * use `LaunchedEffect(newestKey)` Instead of listening to the entire list：
 * only「The latest one has changed」It is possible to trigger scrolling，Withdraw、Status updates should not trigger。
 */
@Composable
private fun AutoScrollToBottom(
    listState: LazyListState,
    newestKey: String?,
    newestIsSelf: Boolean,
    isAtBottom: Boolean,
) {
    // use a State record「last time newestKey」，Avoid making judgments every time you reorganize
    val lastKey = remember { mutableStateOf<String?>(null) }

    LaunchedEffect(newestKey) {
        val previous = lastKey.value
        lastKey.value = newestKey

        // first time entry：Directly to the bottom（No animation required，Avoid seeing the scrolling process）
        if (previous == null) {
            if (listState.layoutInfo.totalItemsCount > 0) {
                listState.scrollToItem(0)
            }
            return@LaunchedEffect
        }

        // not new news（Just a status change of the same article）→ Not moving
        if (previous == newestKey) return@LaunchedEffect

        // rules 1 & 3：at the bottom，Or send it yourself → Get to the bottom
        if (isAtBottom || newestIsSelf) {
            listState.animateScrollToItem(0)
        }
        // rules 2：Not at the bottom and posted by someone else → Don't roll，No new message notifications will be displayed either
    }
}

/**
 * Trigger loading more when sliding to the top of the visual。
 *
 * ## Align old projects `ChatMessageListView.onScrollStateChanged`
 *
 * The criterion for old projects is：
 * ```java
 * if (state == SCROLL_STATE_IDLE) {
 *     int firstPosition = layoutManager.findFirstCompletelyVisibleItemPosition();
 *     if (firstPosition <= 0 && hasMoreForwardMessages) {
 *         loadHandler.loadMoreForward(messageAdapter.getFirstMessage());
 *     }
 * }
 * ```
 *
 * two key points，Never done it before：
 *
 * 1. **Only evaluated when scrolling stops**（`SCROLL_STATE_IDLE`）。
 *       Used before `snapshotFlow` monitor index，Condition hit repeatedly during scrolling → Swipe up once and send multiple requests in succession。
 * 2. **Requirement No. 1「fully visible」**（`firstCompletelyVisibleItemPosition`），
 *       instead of「Almost the end」（`index >= total - 3`）。
 *       in advance 3 The article is loaded，Users are stuffed with old messages before they even scroll to the top.，The list will suddenly jump down。
 *
 * reverseLayout down「visual top」is a list**tail**，So look here
 * Whether the last visible item is fully visible and is the last item。
 *
 * ## Why use `interactionSource` instead of `snapshotFlow`
 *
 * `snapshotFlow + collect` in `isScrollInProgress` by true→false will also be triggered when，
 * but it can't get it「Whether the user actively scrolled to the bottom」；and collect will always hang。
 * use `LaunchedEffect` inside `awaitEachGesture`-free of `interactionSource.interactions`
 * collect DragInteraction.Stop / FlingInteraction.Cancel，Semantics closest to SCROLL_STATE_IDLE。
 */
/**
 * judge「Whether it has slid to the top of the visual、Time to load more」。
 *
 * ## ⚠️ Why extract it separately into a pure function?（2026-12-07）
 *
 * `reverseLayout = true` down「visual top」and「end of list」It's the same thing，
 * But**The coordinate direction is reversed**。The original judgment used `viewportEndOffset`（bottom edge of screen），
 * in reverseLayout semantic error。After extracting it, use a single test to nail the boundary，
 * No need to rely on the naked eye to find it on a real machine「Why is it still not loading after reaching the top?」。
 *
 * ## Coordinate convention（reverseLayout = true）
 *
 * ```
 * ┌─────────────────┐  ← viewportStartOffset（top of screen）
 * │  [index 9]      │  ← Visual top，index maximum
 * │  [index 8]      │
 * │  [index 7]      │
 * └─────────────────┘  ← viewportEndOffset（bottom of screen）
 * ```
 *
 * - `visibleItemsInfo` press **index Ascending order**Return，So `last()` It’s the one at the top of the visual
 * - of that item `offset` is it**top edge**Position relative to the top of the viewport
 * - 「fully visible」= The top edge is no earlier than the top of the viewport → `offset >= viewportStartOffset`
 *
 * ## why request「fully visible」instead of「Load as soon as it appears」
 *
 * Triggered when the head is exposed, the request will be repeated before the finger slides in place.，One scroll may result in bursts 3 times。
 * Require the entire item to be visible = The user actually saw the top line，More accurate semantics。
 */
internal fun shouldLoadMore(
    totalItemsCount: Int,
    lastVisibleIndex: Int?,
    lastVisibleOffset: Int,
    viewportStartOffset: Int,
    hasMore: Boolean,
    isLoadingMore: Boolean,
): Boolean {
    // No data / no more / Loading → Never trigger
    if (totalItemsCount == 0) return false
    if (!hasMore || isLoadingMore) return false
    if (lastVisibleIndex == null) return false

    // must be「last item」（reverseLayout down = The item at the top of the visual）
    if (lastVisibleIndex != totalItemsCount - 1) return false

    // reverseLayout：The top edge is no earlier than the top of the viewport = The entire item is within the viewport
    return lastVisibleOffset >= viewportStartOffset
}

@Composable
private fun LoadMoreEffect(
    listState: LazyListState,
    itemCount: Int,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
) {
    // `isScrollInProgress` by true → false That is「scroll stopped」，Equivalent to old projects IDLE
    LaunchedEffect(listState, itemCount, hasMore, isLoadingMore) {
        if (!hasMore || isLoadingMore || itemCount == 0) return@LaunchedEffect

        snapshotFlow { listState.isScrollInProgress }
            .collect { scrolling ->
                if (scrolling) return@collect

                val layout = listState.layoutInfo
                val lastVisible = layout.visibleItemsInfo.lastOrNull()

                if (
                    shouldLoadMore(
                        totalItemsCount = layout.totalItemsCount,
                        lastVisibleIndex = lastVisible?.index,
                        lastVisibleOffset = lastVisible?.offset ?: 0,
                        viewportStartOffset = layout.viewportStartOffset,
                        hasMore = hasMore,
                        isLoadingMore = isLoadingMore,
                    )
                ) {
                    onLoadMore()
                }
            }
    }
}

/** time separation。Design draft：11sp、center、`messageTimeText` color*/
@Composable
private fun TimeSeparator(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = ChatMetrics.Time.VERTICAL_PADDING),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = ChatMetrics.Time.FONT_SIZE.sp,
            color = NIMTheme.colors.messageTimeText,
        )
    }
}
