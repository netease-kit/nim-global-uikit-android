/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.layout.Layout
import com.netease.yunxin.kit.im.chat.ui.ReactionItem
import com.netease.yunxin.kit.im.chat.ui.UnknownReactionItem
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.im.chat.ui.bubble.ImageGroupBubble
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.chatcore.message.NIMessage
import com.netease.yunxin.kit.chatcore.message.QuotedMediaPreview
import com.netease.yunxin.kit.chatcore.sdk.NIMUserService
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.ui.avatar.NIMAvatar
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import com.netease.yunxin.kit.im.chat.ui.bubble.ChatBubble
import com.netease.yunxin.kit.im.chat.ui.bubble.FileBubble
import com.netease.yunxin.kit.im.chat.ui.bubble.ForwardedHistoryBubble
import com.netease.yunxin.kit.im.chat.ui.bubble.LocationBubble
import com.netease.yunxin.kit.im.chat.ui.bubble.VideoBubble
import com.netease.yunxin.kit.im.chat.ui.bubble.TextBubbleContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import com.netease.yunxin.kit.im.chat.ui.bubble.bubbleShape
import androidx.compose.ui.platform.LocalContext

/**
 * of a message**row container**。
 *
 * ## Responsibilities（strictly limited，Don't add more）
 *
 * | tube | No matter |
 * | --- | --- |
 * | Align left and right（Our right / Opponent's left） | Bubble background color（Bubble tube） |
 * | Whether to display the avatar or not + Placeholder | bubble inner distance（Bubble tube） |
 * | Bubble maximum width calculation | Content layout（Content tube） |
 * | Group chat nickname line | Specific text style |
 * | Send status / Read text | |
 *
 * ## why「Even when the avatar is not displayed, the space must be occupied」
 *
 * In a fan group, only the group leader displays the avatar.。If the avatars of the remaining rows**No space occupied**，
 * The bubbles will move to the side of the avatar 52dp（40 + 12），The whole set of bubbles is uneven。
 *
 * So put one when it is not displayed**Equal width empty Box**——visually"No avatar"，
 * But the layout position is exactly the same as when displayed。
 *
 * ## Calculation of maximum bubble width
 *
 * see [bubbleMaxWidth]：No need to write dead pixels，press「available width × Proportion」Calculate，
 * Changing the screen width or large font size will not cause misalignment。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageRow(
    message: NIMessage,
    showAvatar: Boolean,
    showSenderName: Boolean,
    tailCorner: Boolean,
    modifier: Modifier = Modifier,
    /**
     * Whether it is the avatar outside the message**reserved slot**（Whether to draw or not），direction by `isSelf` decide。
     *
     * - Messages from the other party in the group chat → true。Group chat has avatar bit，You have to occupy space when you are not painting，
     *     Otherwise, the left edge of the bubble will be moved to the left compared to other messages. 28dp（User 2026-12-07 feedback）。
     * - Private chat / Myself on the normal chat page → false。No avatar bit，Taking space will only cause the bubble to be pushed away from the edge of the screen unnecessarily.。
     *
     * Merge forwarding details page（`forwardDetail=true`）All messages are slotted and avatars are displayed，
     * Include messages sent by yourself（User 2026-12-22 Confirm：Your own messages on the details page are still on the left according to the receiving style.，
     * But you can’t lose your avatar）。
     */
    reserveAvatarSlot: Boolean = showAvatar,
    onAvatarClick: () -> Unit = {},
    /**
     * Long press callback，take this message with you**Rectangle in screen coordinates**。
     *
     * Why bring location：Long press the menu to pop up near the message，
     * The menu is a floating layer covering the message area.——Must know the exact location of the message on the screen，
     * Only then can you decide whether to bounce up or down.。
     *
     * If you don’t do it here, you have to figure it out yourself.、Instead, the callback is passed out：
     * The line itself should not know「menu」this concept。
     */
    onLongPress: (Rect) -> Unit = {},
    /**
     * In the picture group**The one that was long pressed**news（User 2026-12-17）。
     *
     * The picture group is「Draw the whole group at the end of the group」，`message` It's the one at the end of the group，Unable to distinguish users
     * Which one in the group is the one you long press?。The long-press pop-up window only displays the picture that is long-pressed.，So here it is
     * The specific one will be sent back.；`onLongPress` Still pop up the menu as usual。
     */
    onLongPressImage: (NIMessage) -> Unit = {},
    onResend: () -> Unit = {},
    /**
     * All pictures in the picture group（include yourself），ascending order by time。
     *
     * only in [isImageRunTail] used when——The end of the group is responsible for drawing the entire group at once。
     * Non-picture messaging emptyList That’s it。
     */
    imageRun: List<NIMessage> = emptyList(),
    /**
     * This picture has been merged into the end of the following group，myself**Don't render**。
     *
     * Returns a zero-height placeholder instead of null：`LazyColumn` of item must exist，
     * Otherwise the scroll position will jump。The real height is provided by the last bar of the group。
     */
    hideAsImageContinuation: Boolean = false,
    /**
     * Whether to display「Read」Status。
     *
     * Only to myself、Sending successful messages makes sense。
     * by `MessageList` Passed down after unified judgment，Avoid comparing timestamps on each row yourself。
     */
    showReadStatus: Boolean = false,
    /** Private chat：Has the other party read this?（`createTime <= peerReadTime`）*/
    isRead: Boolean = false,
    /** Whether to group chat。Group chat has been read readCount/unReadCount Calculate progress loop，Don't look [isRead]*/
    isTeam: Boolean = false,
    /** Click the Read icon to view details。null = Not to be clicked（Private chat）。by `MessageList` decide*/
    onReadStatusClick: (() -> Unit)? = null,
    /**
     * Emoticon responses on this message（Aggregated：Index + Number of people + Did I order it?）。
     *
     * empty list = Checked but no response，Do not render corner markers。
     */
    reactions: List<ReactionItem> = emptyList(),
    /** Unknown quick comment original projection；Not participating known count，only keep raw identity。*/
    unknownReactions: List<UnknownReactionItem> = emptyList(),
    onUnknownReactionClick: (Long, String?) -> Unit = { _, _ -> },
    /**
     * Click on an existing emoticon（Design draft `214:1478` Pop-up window entrance）。
     *
     * ## why needed
     *
     * users see「😀 3」，Want to know who ordered it? / I want to cancel my vote。
     * This requires opening an expression details panel（Design draft 214:1478）。
     *
     * @param index Index of clicked emoticons
     */
    onReactionClick: (Long) -> Unit = {},
    /**
     * point「Quick emoticon entry」（The first one in the corner mark area chip）。
     *
     * with [onReactionClick] separate：that is「look/Change something**Already**expression」，
     * This is「**new addition**an expression」。Both open the same expression panel，
     * But the semantics are different——I want to do it on the entrance in the future「Directly play the latest one」and the like
     * When dealing with differentiation，No need to split parameters anymore。
     */
    /** point「+」Open the emoticon panel；Rectangle with bubbles，Ensure that the positioning of the pop-up window is consistent with the long press*/
    onAddReactionClick: (Rect) -> Unit = {},
    /**
     * Click on the withdrawal prompt「Re-edit」。
     *
     * Triggered by `ChatScreen` tune `vm.reeditRevokedMessage(message)`：
     * If successful, fill in the input box，Prompt if timeout occurs「Time Out」。
     *
     * parameter band message：The callback party needs the original text and `revokedAtMs` Do verification。
     */
    onReeditClick: () -> Unit = {},
    /**
     * Is it in multi-select mode?。
     *
     * Multiple selection：
     * - A check mark appears at the beginning of the line
     * - Click on the entire row to toggle selection（instead of「do nothing」）
     * - Long press menu disabled，Avoid accidentally touching operations during the selection process
     */
    selecting: Boolean = false,
    /** Is this item checked?（only [selecting] for true meaningful）*/
    selected: Boolean = false,
    /** Click the entire row to toggle the check*/
    onToggleSelect: () -> Unit = {},
    /**
     * Is this voice being played?。
     *
     * There is only one in the whole page「Now playing」news，by `MessageList` get key after
     * Follow the current line key Comparing。The row itself does not subscribe to the play state——
     * Otherwise one page 30 OK, hang up 30 subscriptions。
     */
    isPlayingAudio: Boolean = false,
    audioProgressMs: Long = 0L,
    fileDownloadProgress: Int = 0,
    /** Click the play button on the speech bubble*/
    onAudioClick: (NIMessage) -> Unit = {},
    /**
     * Click image thumbnail（Whole set of picture messages + subscript）。Messages are used for scenarios such as viewer forwarding that require complete objects.
     */
    onImageClick: (List<NIMessage>, Int) -> Unit = { _, _ -> },
    /** Click the video bubble，Open player*/
    onVideoClick: (NIMessage) -> Unit = {},
    /** Click the file bubble，Download / open*/
    onFileClick: (NIMessage) -> Unit = {},
    onQuoteMediaClick: (NIMessage, QuotedMediaPreview) -> Unit = { _, _ -> },
    /** Click merge forwarding bubble → Open the merge forwarding details page（Nested merge forwarding also goes here）*/
    onForwardedHistoryClick: (NIMessage, Content.ForwardedHistory) -> Unit = { _, _ -> },
    /**
     * Merge forwarding details page mode（Design draft 413:1486）。
     *
     * Each detail page displays a nickname and avatar.、Do not display emoticon response bar、Long press to keep only「Text copy」。
     * After this parameter is turned on：
     * - Uniformly displayed according to the receiving style：Avatar left、content/bubble right（`isSelf` Mandatory as false）；
     * - Leave an avatar slot for yourself and the other party and display the avatar.，Your avatar still uses your own information；
     * - Don't render `SelfStatus`（Read/Send status）；
     * - Do not render emoticon response bar；
     * - `onLongPress` / Clicks are processed by the caller according to the details page rules。
     */
    forwardDetail: Boolean = false,
) {
    // Click on the merge and forward details page「receive style」show，The messages you send are also on the left，
    // However, the avatar slot and avatar are still rendered according to the message's personal data.（User 2026-12-22 Confirm）。
    val isSelf = if (forwardDetail) false else message.isSelf

    // of this message**Bubbles**Position in screen coordinate system。
    //
    // ## ⚠️ Must be a bubble，Cannot be a whole line（2026-12-09 Correction）
    //
    // What was recorded here before was**whole line**rectangle（`fillMaxWidth`，wide = screen width）。
    // And `horizontalPlacement` use `anchor.center.x` judge「Keep left or right」：
    //
    // ```
    // anchorCenterX = screenWidth / 2
    // onRight = anchorCenterX > screenWidth / 2f  → Hengwei false
    // ```
    //
    // result：**No matter whether the message is sent by you or the other party，The menu is always on the left**。
    // User feedback「Click my message，The menu location is exactly the same as receiving messages」，
    // The root cause is here——judge「left and right」The basis is the center of the entire row，And the entire row is always centered。
    //
    // Change to in `MessageBubble` Measure individually，Get the bubble's own rectangle，
    // `center.x` can truly reflect「Is the bubble in the left half of the screen or the right half of the screen?」。
    var bubbleBounds by remember { mutableStateOf(Rect.Zero) }

    // Non-last member of the picture group：Doesn't take up any height at all，Wait for the end of the group to be drawn together。
    //
    // Be careful not to `return` one 0dp of Box Still need to stay padding，
    // Otherwise, there will be an invisible gap between the three pictures.。
    if (hideAsImageContinuation) {
        Spacer(modifier = modifier)
        return
    }

    // Only the prompt will be displayed after withdrawing，Don't show bubbles。
    // The entire logic is extracted `RevokedRow`：Copy generation + 「Re-edit」button 4 display conditions，
    // Nothing to do with bubble rendering，Placing it here would make this document larger than 800 OK（codeGuard access control）。
    if (message.isRevoked) {
        RevokedRow(
            message = message,
            modifier = modifier,
            onReeditClick = onReeditClick,
        )
        return
    }

    // Prompt messages（Join the group、Leave the group, etc.）No avatars or bubbles，A gray text in the center
    val centered = when (message.content) {
        is Content.Tip,
        is Content.Notification,
        -> message.content
        else -> null
    }
    if (centered != null) {
        CenteredTip(
            text = when (centered) {
                is Content.Tip -> centered.text
                // The group notification text is usually empty，The copywriting must be spelled out immediately（see NotificationTextResolver）。
                // Member name by ViewModel Parse it in the background and put it in message.notificationNames，
                // Just look up the table here —— Composable Synchronous member query cannot be done in。
                is Content.Notification -> NotificationTextResolver.resolve(
                    notification = centered,
                    context = LocalContext.current,
                    nameResolver = { id -> message.notificationNames[id] },
                    selfId = NIMUserService.currentAccountId(),
                )
                else -> ""
            },
            modifier = modifier,
            // pass onLongPress：Old project pair Tip/Notification still add Delete action。
            // It has not been posted here before，So there is no response at all when pressing and holding prompt messages.——Problems repeatedly reported by users。
            onLongPress = { if (selecting) onToggleSelect() else onLongPress(bubbleBounds) },
        )
        return
    }

    // The message bubble width is uniformly fixed. UI constant，No more reliance on screen width ratio calculations。
    val maxWidth = ChatMetrics.Row.BUBBLE_MAX_WIDTH

    // Required for both known and unknown quick comments Layout Test one more sub-item；The same judgment must be used when budgeting height。
    val hasReactionRows = reactions.isNotEmpty() || unknownReactions.isNotEmpty()
    val showMark = message.isMarked

    // ⚠️ use `Frame`（= Box + contentAlignment）instead of `Row + Arrangement.End`。
    //
    // ## Why change
    //
    // was before `Row(fillMaxWidth) + horizontalArrangement = End/Start`，
    // Inside again `Column(weight(1f, fill=false))`——Damn「let Column eat up remaining width、
    // Press again End Align」to achieve indirect「Our side is on the right」。
    // The result is**The white space on the left and right sides comes from different sources**：
    //   - the other party：Left padding 12 by Row of padding give，On the right is Column of weight margin；
    //   - Our side：Right padding 12 by padding give，The left side is the margin。
    // The margin calculation paths on both sides are different，Measured left edge of bubble（the other party）and bubble right edge（Our side）
    // The white space relative to the screen is poor. 4~8px，Exactly what users reported「Uneven left and right」。
    //
    // ## Current practice
    //
    // Outer layer `Box` Just try「The whole row is filled + left and right 12 inner distance」；
    // Another inner layer `Box(fillMaxWidth, contentAlignment = TopStart/TopEnd)`，
    // Let the whole body composed of the avatar and bubbles**Stick to the left or right as a whole**。
    // The white space on both sides only comes from**same one** `padding(horizontal = 12)`，
    // Alignment is guaranteed by layout properties，Don't do any width calculations。
    Box(
        modifier = modifier
            .fillMaxWidth()
            // ⚠️ here**Can't**record bounds：whole line `fillMaxWidth`，wide = screen width，
            // The center is always the center of the screen，judged accordingly「Keep left/Keep right」will always be false。
            // The rectangle of the bubble is changed to the bottom `MessageBubble` outer layer measurement，see bubbleBounds。
            .padding(horizontal = ChatMetrics.Row.HORIZONTAL_PADDING)
            .then(
                if (selecting) {
                    Modifier.combinedClickable(
                        onClick = onToggleSelect,
                        onLongClick = onToggleSelect,
                        indication = null,
                        interactionSource = MutableInteractionSource(),
                    )
                } else {
                    Modifier
                },
            ),
    ) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        // Alignment is left entirely to layout：The other party posted start，We posted end。
        // This is exactly what users asked for「Implemented through layout attributes，No complicated self-calculations」。
        contentAlignment = if (isSelf) Alignment.TopEnd else Alignment.TopStart,
    ) {
    Row(
        verticalAlignment = Alignment.Top,
    ) {
        // Multiple choice checkbox：Unified release of first（left side），No matter whether the message is your own or the other party’s。
        //
        // Why don't we distinguish left and right?：Once the check column of the multi-select list follows the direction of the message,，
        // The user’s gaze should jump back and forth between left and right，Scanning a column to select is tiring。
        // WeChat/Telegram The multiple selections are also uniformly left aligned.。
        if (selecting) {
            SelectionCircle(
                selected = selected,
                onClick = onToggleSelect,
            )
            Box(modifier = Modifier.width(SELECTION_GAP))
        }
        // The other party's avatar is on the left，Our side is on the right。
        //
        // ## ⚠️ 「slot」with「content」must be separated
        //
        // here are three facts，If one is missing, it will be wrong：
        //
        // 1. **Group chat on normal chat page**Every message sent to the other party has the location of the avatar.。Is the avatar**draw**by `showAvatar` decide
        //    （from the head of the group > 5 It only takes minutes to draw，see `MessageGrouper.markRestart`）。
        // 2. When not drawing avatar，**Slot must be reserved**，Otherwise the bubble will move to the left 28dp（24 + 4），
        //    It is not aligned with the left edge of the message with the avatar above.——This is exactly what users reported。
        // 3. **Single chat on ordinary chat page**Neither party displays avatars，The whole line should not be left 28dp Empty slot，Otherwise the bubbles will be pushed away from the edge of the screen unnecessarily.。
        //
        // Therefore, the judgment is divided into two layers.：`reserveAvatarSlot` decide**Leave a place or not**，
        // `showAvatar` decide**To draw or not to draw**。
        if (!isSelf && reserveAvatarSlot) {
            // General chat page by showAvatar Decide whether the group leader should draw an avatar；Details page incoming true，
            // All messages from the other party are displayed。showAvatar=false When still retaining empty slots of the same width to align the bubbles within the group。
            val drawAvatar = showAvatar
            if (drawAvatar) {
                if (selecting) {
                    AvatarSlot(message = message, onClick = onToggleSelect)
                } else {
                    AvatarSlot(message = message, onClick = onAvatarClick)
                }
            } else {
                // Placeholder：with AvatarSlot Same width and same height，Guaranteed bubble start x consistent
                Box(modifier = Modifier.size(ChatMetrics.Row.AVATAR_SIZE))
            }
            Box(modifier = Modifier.width(ChatMetrics.Row.AVATAR_GAP))
        }

        // message body（Nickname + Bubbles + Emoticon bar + Mark）。
        // The read icon must be in Layout inner and「Bubbles」Align bottom edge（2026-12-23 User requirements），
        // Cannot be placed on the outer layer Row inside and out Column bottom aligned——There are emoticons like that/Mark When traveling
        // will be pushed to their bottom，instead of the bottom of the bubble。
        Column(
            // no more weight(1f)：Outer layer Box(contentAlignment) Already put「avatar+Bubbles」Whole
            // Post to start/end，If you eat the remaining width here, the bubble will be pulled to the entire line width.，
            // The bubble of the short message will also become full width。Just press the content width。
            horizontalAlignment = if (isSelf) Alignment.End else Alignment.Start,
        ) {
            // group chat：The sender's nickname is displayed above the bubble（Align old projects loadNickAndAvatarForOthers）
            if (showSenderName) {
                Text(
                    text = message.senderName,
                    fontSize = ChatMetrics.Row.SENDER_NAME_FONT_SIZE.sp,
                    color = NIMTheme.colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = ChatMetrics.Row.SENDER_NAME_GAP),
                )
            }

            // ══ Bubbles + Emoticon bar：same width layout ══
            //
            // User 2026-12-11：
            // > 「When adding multiple reply emoticons，The background of the message should be based on the width of the emoticon reply area
            // >   and the maximum value of the emoticon content width to set and refresh」
            //
            // That is：Bubble area width = max(The content of the bubble itself is wide, Emoticon bar width)。
            // No need `widthIn(min=...)` It’s because the width of the emoticon bar can only be known by actual measurement.
            // （it is FlowRow，Number of lines、chip Number affects width）。
            //
            // The bubble content is only measured once（Keep it naturally wide），For background `drawBehind` Draw alone。
            // size.height Contains expression strips，The background is only drawn to the bottom of the bubble，So the bubbles are high
            // by Layout Write during the measurement period bubbleHPx。
            //
            // ## Read icon position（2026-12-23）
            //
            // Icons follow [SelfStatus] into the same Layout，The position is fixed at「Bubble bottom」：
            // `iconY = bubble.height - icon.height`。Emoticon bar、Mark line below bubble，
            // Does not participate in icon position calculation，So the icon will not be pushed down。
            // The bubble area width is still max(bubble width, Emoticon bar width)，The background is only drawn to the bottom of the bubble。
            var bubbleHPx by remember { mutableFloatStateOf(0f) }
            var iconWpx by remember { mutableFloatStateOf(0f) }
            val bubbleBgColor = if (isSelf) {
                NIMTheme.colors.bubbleSelf
            } else {
                NIMTheme.colors.bubbleOther
            }
            val singleEmojiMessage = (message.content as? Content.Text)?.let { text ->
                text.mentions.isEmpty() &&
                    message.translation.isBlank() &&
                    com.netease.yunxin.kit.im.chat.ui.emoji.isSingleEmojiSequence(text.text)
            } == true
            val bubbleShapeRes = bubbleShape(isSelf = isSelf, tailCorner = tailCorner)

            Layout(
                modifier = if (hasReactionRows && !singleEmojiMessage) {
                    Modifier.drawBehind {
                        val h = bubbleHPx
                        if (h > 0f) {
                            // Bubble area（Does not include the read icon column）width
                            val bodyW = size.width - iconWpx
                            // icon on the left（isSelf），The background starts after the icon column；
                            // The other party has no icon，iconWpx=0 Consistent with the original implementation。
                            translate(left = iconWpx) {
                                // Used with ChatBubble Exactly the same shape Paint background，
                                // guarantee「background layer」and「single layer bubble」Rounded corners consistent（Including tail horn）
                                drawOutline(
                                    outline = bubbleShapeRes.createOutline(
                                        size = Size(bodyW, h),
                                        layoutDirection = layoutDirection,
                                        density = this,
                                    ),
                                    color = bubbleBgColor,
                                )
                            }
                        }
                    }
                } else {
                    Modifier
                },
                content = {
                    // Index 0 = Send status/Read icon（Only our messages exist）
                    if (isSelf) {
                        Box {
                            SelfStatus(
                                message = message,
                                onResend = onResend,
                                showReadStatus = showReadStatus,
                                isRead = isRead,
                                isTeam = isTeam,
                                onReadStatusClick = onReadStatusClick,
                            )
                        }
                    }
                    // Bubble content
                    Box(
                        modifier = Modifier.onGloballyPositioned { coords ->
                            bubbleBounds = Rect(
                                offset = coords.positionInWindow(),
                                size = Size(
                                    coords.size.width.toFloat(),
                                    coords.size.height.toFloat(),
                                ),
                            )
                        },
                    ) {
                        MessageBubble(
                            message = message,
                            isSelf = isSelf,
                            tailCorner = tailCorner,
                            maxWidth = maxWidth,
                            // When there is an expression, the background is determined by the outer layer Layout unified painting
                            drawBackground = !hasReactionRows,
                            onLongPress = { if (selecting) onToggleSelect() else onLongPress(bubbleBounds) },
                            onLongPressImage = onLongPressImage,
                            imageRun = imageRun,
                            isPlayingAudio = isPlayingAudio,
                            audioProgressMs = audioProgressMs,
                            fileDownloadProgress = fileDownloadProgress,
                            onAudioClick = onAudioClick,
                            onImageClick = { messages, index ->
                                if (selecting) onToggleSelect() else onImageClick(messages, index)
                            },
                            onVideoClick = { msg ->
                                if (selecting) onToggleSelect() else onVideoClick(msg)
                            },
                            onFileClick = { msg ->
                                if (selecting) onToggleSelect() else onFileClick(msg)
                            },
                            onQuoteMediaClick = onQuoteMediaClick,
                            onForwardedHistoryClick = onForwardedHistoryClick,
                            selecting = selecting,
                            onToggleSelect = onToggleSelect,
                        )
                    }
                    // Known emoticons（only in reactions exists when it is not empty）
                    if (reactions.isNotEmpty()) {
                        ReactionBar(
                            reactions = reactions,
                            onReactionClick = onReactionClick,
                            onAddClick = { onAddReactionClick(bubbleBounds) },
                        )
                    }
                    if (unknownReactions.isNotEmpty()) {
                        UnknownReactionBar(
                            unknowns = unknownReactions,
                            onUnknownClick = onUnknownReactionClick,
                        )
                    }
                },
            ) { measurables, constraints ->
                // ══ each measurable only measure once ══
                var index = 0
                val status = if (isSelf) measurables[index++].measure(constraints) else null
                val bubble = measurables[index++].measure(constraints)
                val bar = if (reactions.isNotEmpty()) measurables[index++].measure(constraints) else null
                val unknownBar = if (unknownReactions.isNotEmpty()) measurables[index].measure(constraints) else null

                // Record the height of the bubble to drawBehind use（The background is only drawn to the bottom of the bubble）
                bubbleHPx = bubble.height.toFloat()

                val gapPx = ChatMetrics.Row.READ_ICON_GAP.toPx().toInt()
                val iconW = status?.let { it.width + gapPx } ?: 0
                iconWpx = iconW.toFloat()

                val bodyW = maxOf(bubble.width, bar?.width ?: 0, unknownBar?.width ?: 0)
                // final width = Read icon column + max(Bubble content width, Known emoticon bar width, Unknown emoticon bar width)
                val width = (iconW + bodyW)
                    .coerceIn(constraints.minWidth, constraints.maxWidth)
                // High press bubble+Emoticon bar，avoid icon（16dp）Raise existing bubble rows；
                // In extreme cases, when the icon is higher than the bubble, use the height of the icon to find out.，Prevent being cropped。
                val bodyHeight = bubble.height +
                    (bar?.height ?: 0) +
                    (unknownBar?.height ?: 0)
                val height = maxOf(bodyHeight, status?.height ?: 0)

                layout(width, height) {
                    // Read/Send status icon：Align to bottom edge of bubble（Don’t follow the emoticons/Mark move down）
                    status?.let {
                        val iconY = (bubble.height - it.height).coerceAtLeast(0)
                        it.placeRelative(
                            x = if (isSelf) (width - bodyW) - iconW else 0,
                            y = iconY,
                        )
                    }
                    // Align bubble content left and right（Paste yourself on the right，The other party sticks to the left）
                    bubble.placeRelative(
                        x = if (isSelf) width - bubble.width else iconW,
                        y = 0,
                    )
                    var y = bubble.height
                    bar?.placeRelative(
                        x = if (isSelf) width - bar.width else iconW,
                        y = y,
                    )
                    if (bar != null) y += bar.height
                    unknownBar?.placeRelative(
                        x = if (isSelf) width - unknownBar.width else iconW,
                        y = y,
                    )
                }
            }

            // Mark OK（User 2026-12-14：below the bubble，When replying with an emoticon, please post it below it）。
            // Don't put it in the top Layout：there is「Bubbles+The maximum width shared by emoticon bars」，
            // And Mark Row requirements and bubble width have no effect on each other。See details `MarkBadge`。
            if (showMark) {
                MarkBadge(
                    operatorName = message.markOperatorName,
                    maxWidth = maxWidth,
                    modifier = Modifier.padding(top = ChatMetrics.MarkBadge.TOP_GAP),
                )
            }
        }
    }
    }
    }
}

/**
 * avatar。**Called only when the caller confirms that it is to be displayed**（Not responsible for hiding/Placeholder）。
 *
 * There was one here before `show: Boolean`，false Place empty boxes of the same width to occupy space。
 * That placeholder is「Neither party displays avatars」In single chat, the bubble will be pushed away from the edge of the screen.，
 * Deleted：Whether to display or not is determined by the caller，If it is not displayed, it will not participate in the layout at all.。
 */
@Composable
private fun AvatarSlot(
    message: NIMessage,
    onClick: () -> Unit,
) {
    NIMAvatar(
        url = message.senderAvatar,
        name = message.senderName,
        colorKey = message.senderId,
        size = ChatMetrics.Row.AVATAR_SIZE,
        // 24dp Placeholder text for avatar 10sp（Design draft screen 31），Can't go NIMAvatar proportional
        textSize = ChatMetrics.Row.AVATAR_TEXT_SIZE.sp,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
    )
}

/** Bubbles + content。press [message.content] type assignment。*/
@Composable
private fun MessageBubble(
    message: NIMessage,
    isSelf: Boolean,
    tailCorner: Boolean,
    maxWidth: Dp,
    /** Whether to draw bubble background yourself（When replying with an expression, it will be drawn uniformly by the outer layer，see ChatBubble.drawBackground）*/
    drawBackground: Boolean,
    onLongPress: () -> Unit,
    onLongPressImage: (NIMessage) -> Unit = {},
    imageRun: List<NIMessage>,
    isPlayingAudio: Boolean,
    audioProgressMs: Long = 0L,
    fileDownloadProgress: Int = 0,
    onAudioClick: (NIMessage) -> Unit,
    onImageClick: (List<NIMessage>, Int) -> Unit,
    onVideoClick: (NIMessage) -> Unit,
    onFileClick: (NIMessage) -> Unit,
    onQuoteMediaClick: (NIMessage, QuotedMediaPreview) -> Unit,
    onForwardedHistoryClick: (NIMessage, Content.ForwardedHistory) -> Unit = { _, _ -> },
    selecting: Boolean = false,
    onToggleSelect: () -> Unit = {},
) {
    // Click the entire bubble to toggle the check box in the multi-select state，instead of opening media/File/General click behavior such as voice。
    val bubbleClick: (() -> Unit) = if (selecting) onToggleSelect else { { } }
    val bubbleLongPress: () -> Unit = if (selecting) onToggleSelect else onLongPress
    // Long press to hang on each type of bubble（Only the bubble itself should respond，Clicking on a blank space does not bring up the menu）
    when (val content = message.content) {
        // Description：All bubbles respond to the selection uniformly in multi-select mode，Avoid media’s own click preemption of selection events。
        is Content.Text -> {
            val singleEmojiText = content.mentions.isEmpty() &&
                message.translation.isBlank() &&
                com.netease.yunxin.kit.im.chat.ui.emoji.isSingleEmojiSequence(content.text)
            ChatBubble(
                isSelf = isSelf,
                tailCorner = tailCorner,
                modifier = Modifier.longPressable(
                    onLongPress = bubbleLongPress,
                    onClick = bubbleClick,
                ),
                drawBackground = drawBackground && !singleEmojiText,
                paddingH = if (singleEmojiText) 0.dp else ChatMetrics.Bubble.PADDING_H,
                paddingV = if (singleEmojiText) 0.dp else ChatMetrics.Bubble.PADDING_V,
            ) {
                BubbleWithQuote(
                    message = message,
                    isSelf = isSelf,
                    maxWidth = maxWidth,
                    onQuoteMediaClick = { preview -> onQuoteMediaClick(message, preview) },
                ) {
                    TextBubbleContent(
                        text = content.text,
                        isSelf = isSelf,
                        maxWidth = maxWidth,
                        // If there is a translation, add a translation area below the original text.（Old engineering fellow）
                        translation = message.translation,
                        // @ The interval comes from serverExtension.yxAitMsg（see MentionData）
                        mentions = content.mentions,
                    )
                }
            }
        }

        // Known rich media types：P4-3 Achieve realistic rendering。
        // Show before**typed placeholder**（Size/The proportions should be as close to the real picture as possible），
        // instead of「Not supported」——users see"Not supported"Will think the news is bad。
        // pictures：One message, one picture，But several consecutive pictures are combined into a vertical stack（Design draft screen 02）
        is Content.Image -> {
            // Single picture（No group）：The callback still needs to bring the message list，keep「whole group + subscript」Unification of signatures
            val group = if (imageRun.isNotEmpty()) imageRun else listOf(message)
            val groupImages = group.mapNotNull { it.content as? Content.Image }
            ImageGroupBubble(
                images = groupImages,
                modifier = Modifier,
                onImageClick = { index -> if (selecting) onToggleSelect() else onImageClick(group, index) },
                onLongPress = { index ->
                    if (selecting) {
                        onToggleSelect()
                    } else {
                        // The pop-up preview only shows the one that was long-pressed（User 2026-12-17）
                        group.getOrNull(index)?.let(onLongPressImage)
                        onLongPress()
                    }
                },
            )
        }

        // Voice：Width changes over time（Design draft screen 04），waveform message key Make seeds to ensure stability
        is Content.Audio -> AudioMessageBubble(
            message = message,
            audio = content,
            isSelf = isSelf,
            tailCorner = tailCorner,
            maxWidth = maxWidth,
            isPlayingAudio = isPlayingAudio,
            audioProgressMs = audioProgressMs,
            drawBackground = drawBackground,
            onAudioClick = { if (selecting) onToggleSelect() else onAudioClick(message) },
            onLongPress = bubbleLongPress,
            onQuoteMediaClick = onQuoteMediaClick,
        )

        // video：thumbnail（local first frame）+ play button + duration
        is Content.Video -> VideoBubble(
            content = content,
            // Click to play + The long-press pop-up menu is uniformly taken over by the outer layer.
            modifier = Modifier.longPressable(
                onLongPress = bubbleLongPress,
                onClick = { if (selecting) onToggleSelect() else onVideoClick(message) },
            ),
            onPlayClick = if (selecting) onToggleSelect else null,
        )

        // File：icon + file name + size/Progress
        is Content.File -> ChatBubble(
            isSelf = isSelf,
            tailCorner = tailCorner,
            drawBackground = drawBackground,
            // different from other bubbles：The inner spacing of file bubbles is managed by the content itself
            // （FileBubble There is inside 12/8），Here for 0 avoid overlapping 24/16
            paddingH = 0.dp,
            paddingV = 0.dp,
            modifier = Modifier.longPressable(
                onLongPress = bubbleLongPress,
                onClick = { if (selecting) onToggleSelect() else onFileClick(message) },
            ),
        ) {
            FileBubble(
                content = content,
                isSelf = isSelf,
                status = message.status,
                progress = message.progress,
                downloadProgress = fileDownloadProgress,
                // File bubble width usage FileBubble Internal fixed constant，No more runtime transmission maxWidth。
            )
        }

        // ══ System prompt / Group notification（Align old projects ChatTipsMessageViewHolder）══
        //
        // ⚠️ before**There are no these two branches**，Falling to the end `else` →
        // show「This message is not supported」。And they are very common types
        // （Withdrawal prompt、Group membership changes、Group name modification…），It means that all these messages are displayed as"Not supported"。
        //
        // old engineering style：**center、gray #999999、12sp、No bubble background**。
        is Content.Tip -> SystemTipText(content.text)
        is Content.Notification -> SystemTipText(content.text)

        is Content.Sticker ->
            StickerPlaceholder(isSelf = isSelf, tailCorner = tailCorner, onLongPress = bubbleLongPress)

        // call sheet：Copywritten by kind + status generate（raw.text usually empty）
        is Content.Call -> CallMessageBubble(
            message = message,
            call = content,
            isSelf = isSelf,
            tailCorner = tailCorner,
            maxWidth = maxWidth,
            drawBackground = drawBackground,
            onLongPress = bubbleLongPress,
            onQuoteMediaClick = onQuoteMediaClick,
        )

        // map（location）news：Show only、Not supported for sending；The layout is based on the old project normal Layout，
        // color/Text color button new project bubble token（Same background as text message）。
        is Content.Location -> LocationBubble(
            content = content,
            isSelf = isSelf,
            tailCorner = tailCorner,
            drawBackground = drawBackground,
            modifier = Modifier.longPressable(
                onLongPress = bubbleLongPress,
                onClick = bubbleClick,
            ),
        )

        // merge forward（Chat history）：gray bubbles + vertical strips + Title/Summary。
        // Filleted by ChatBubble press isSelf Process（corner mirror，Same rules as text bubbles）。
        // Clicking to enter the details page is a follow-up task（User 2026-12-15 Confirm not to do this at this stage），
        // So it's perfectly aligned with the style of this bubble（New design draft 413:2673）。
        is Content.ForwardedHistory -> ChatBubble(
            isSelf = isSelf,
            tailCorner = tailCorner,
            // Click to enter the merge and forward details page（Nested merge forwarding also goes here，User confirmation）
            modifier = Modifier.longPressable(
                onLongPress = bubbleLongPress,
                onClick = { if (selecting) onToggleSelect() else onForwardedHistoryClick(message, content) },
            ),
            drawBackground = drawBackground,
            // Align left edge of text to text：12 - (vertical strips 2 + spacing 8) = 2dp；
            // Replenish the inner right side 10dp，Make sure the right margin to the bubble edge is still 12dp。
            paddingH = ChatMetrics.ForwardedHistoryBubble.OUTER_PADDING_H,
        ) {
            ForwardedHistoryBubble(
                content = content,
                isSelf = isSelf,
            )
        }

        // true unknown type（News only available in the new version）Only show「Not supported」
        else -> BubbleText(
            isSelf = isSelf,
            tailCorner = tailCorner,
            text = stringResource(R.string.chat_unsupported_message),
            muted = true,
            drawBackground = drawBackground,
            onLongPress = bubbleLongPress,
        )
    }
}

/**
 * Long press gesture。
 *
 * ## Why smoke one alone? Modifier Expand
 *
 * The message types are 10 species，Each category must be able to long press to pop up the menu.。If you write it everywhere
 * `combinedClickable(onClick={}, onLongClick={})`，will appear：
 *
 * - Someone forgot to add（There is no response when long pressing certain types of messages，Extremely difficult to find）
 * - Someone give `onClick` wrote something（One click triggers strange behavior）
 *
 * centralized into one extension，Change it once and it will take effect。
 *
 * ## why onClick is empty
 *
 * ## ⚠️ 2026-12-10 Correction：must be taken over at the same time onClick
 *
 * Original implementation `onClick` pass empty，Count on「Child components handle clicks themselves」。this pair
 * **There is inside `.clickable` subcomponent of**is fatal：
 *
 * ```
 * Outer layer combinedClickable(onLongClick=...)
 *     └─ inner layer clickable(onClick=Play voice)      ← Inner first consumption event
 *               → Long press will never receive → Voice/Video long press without menu
 * ```
 *
 * Compose The gesture is**Inner layer first**：inner layer `clickable` Consumed down event，
 * Outer layer `onLongClick` I can’t wait for long press to judge。
 *
 * So change it to：**The outer layer unified takes over the click + Long press**，Subcomponents no longer hang by themselves `clickable`。
 * This way there is only one gesture node，no competition。
 *
 * @param onClick Click（Play voice/Play video/See big picture etc.）。null = No action on click
 * @param onLongPress Long press popup menu
 */
@OptIn(ExperimentalFoundationApi::class)
internal fun Modifier.longPressable(
    onLongPress: () -> Unit,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
): Modifier =
    this.combinedClickable(
        enabled = enabled,
        onClick = { if (enabled) onClick?.invoke() },
        onLongClick = { if (enabled) onLongPress() },
        // Remove click water ripples：The chat page bubble should not have a circle of ripples
        indication = null,
        interactionSource = MutableInteractionSource(),
    )

/** Mark background color。✅ Design draft `214:2072`：`#F0F2F5`*/
private val REACTION_CHIP_BG = Color(0xFFF0F2F5)

/** corner mark stroke color。✅ Design draft `214:2072`：`strokes #FFFFFF`*/
private val REACTION_CHIP_STROKE = Color(0xFFFFFFFF)

/** 「I clicked」background transparency：You can see the difference without eye-catching*/
private const val MINE_BG_ALPHA = 0.10f
