/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.message.MessageStatus
import com.netease.yunxin.kit.chatcore.message.NIMessage
import com.netease.yunxin.kit.chatcore.message.QuotedMediaPreview
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import com.netease.yunxin.kit.im.chat.ui.bubble.ChatBubble
import com.netease.yunxin.kit.im.chat.ui.bubble.ChatMediaBubble
import com.netease.yunxin.kit.im.chat.ui.bubble.QuotedBlock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import com.netease.yunxin.kit.im.chat.R as ChatRes

/**
 * Companion widgets for message lines：quote block、Send status、Withdraw/center tip、text content、Texture placeholder、emoticon response。
 *
 * ## why from `MessageRow.kt` Take it out
 *
 * `MessageRow.kt` Originally 829 OK，exceed 800 Row limit。But it is actually divided into two groups internally：
 *
 * | Responsibilities | Belong |
 * | --- | --- |
 * | **Row level layout**：Avatar slot、bubble dispatch、Align left and right | `MessageRow.kt` |
 * | **bubble grade parts**：quote block、Status、Tips、text、stickers、respond | this document |
 *
 * After being disassembled, the two will not interfere with each other.：change「How to arrange the rows」Don't touch「What do bubbles look like?」。
 */

/**
 * Bubble content + Optional quote block。
 *
 * ## Why wrap a layer?，Instead of adding it once for each type
 *
 * quote block pair**All content types**Applicable to all：Text can be quoted、Pictures can be quoted、Voice is also available。
 * if every `when` Write once for each branch，In the future, new message types will inevitably miss one.——
 * Shown as「Picture replies can show quotes、File reply cannot」，This kind of bug Extremely difficult to find。
 *
 * After wrapping a layer，There is only one copy of the citation rule：**Yes [NIMessage.quoted] Just draw**。
 *
 * ## Why does the quoted block not participate? `maxWidth` shrink
 *
 * The width of the quote block follows the bubble（Bubble width is determined by the text）。But the text is very short
 * （For example「good」），bubbles only 40 wide，The quotation block is squeezed into one line to display one word, which is ugly。
 * So give the quoted block a**Minimum practical width**：Below it, it will stretch to that width。
 * This is the boundary not covered by the design draft（The sample text in the design draft is very long）。
 *
 * @param content Bubble text
 */
@Composable
internal fun BubbleWithQuote(
    message: NIMessage,
    isSelf: Boolean,
    maxWidth: Dp,
    /**
     * The message type**The effective left padding of the content**（vertical bar alignment datum，2026-12-15 User requirements：
     * 「This spacing should be unified across all messages」）。
     *
     * ## why it is needed——Reverse application of the iron law of coordinate systems
     *
     * QuotedBlock Sit with the text ChatBubble of padding coordinate system，But**Some types
     * The body text does not come from the bubble padding start**：
     *
     * | Type | Bubbles paddingH | Content comes with horizontal padding | actual left margin of content | This parameter |
     * |---|---|---|---|---|
     * | text/call sheet | 12（Default） | 0 | 12 | 0（Default，Stick bubbles padding Correct） |
     * | Voice | **0** | AudioBubble Bring your own 12 | **12** | **12**（Want to pass） |
     * | File | **0** | FileBubble Bring your own 12 | **12** | **12**（Want to pass） |
     * | pictures/video | 0 | welt map | 0 | 0（Default） |
     *
     * Vertical bars and bubbles when not transmitting padding Align（text/The picture is correct）；Voice/File class
     * You must bring your own content 12 Pass in，Vertical bar ability and play button/file name**Align left edge**。
     */
    contentInsetsStart: Dp = 0.dp,
    onQuoteMediaClick: ((QuotedMediaPreview) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val quote = message.quoted
    if (quote == null) {
        content()
        return
    }

    Column {
        QuotedBlock(
            quote = quote,
            isSelf = isSelf,
            maxWidth = maxWidth,
            stripeOffset = contentInsetsStart,
            onClick = quote.preview?.let { preview ->
                onQuoteMediaClick?.let { click -> { click(preview) } }
            },
        )
        Spacer(modifier = Modifier.height(ChatMetrics.Quote.BLOCK_TO_TEXT_GAP))
        content()
    }
}

/**
 * Our delivery status（stick in bubble**left side、bottom aligned**，see `MessageRow`）。
 *
 * - SENDING → spin in circles / Percentage
 * - FAILED → red exclamation mark，Click to resend
 * - SUCCESS → Private chat：Read/Unread double check；group chat：Read progress ring / Read all double check
 *
 * ⚠️ here**without any top padding**：The position is determined by the outer layer `Row(verticalAlignment = Bottom)`
 * control。It turns out that each branch adds `padding(top = READ_STATUS_GAP)`，It's for Column inside
 * Move down——Now change it to「Align bottom left」after，Delete all those offsets，Otherwise the icon will be lower than the bubble 2dp。
 *
 * ## The difference between group chat and individual chat（2026-12-14）
 *
 * old project `ChatBaseMessageViewHolder:897-955` Treat both separately：
 *
 * | | Private chat | group chat |
 * | --- | --- | --- |
 * | data | The timestamp the other party has read | `readCount` / `unReadCount` |
 * | performance | double hook（gray=unread/green=Read） | progress loop → Full read becomes double check |
 *
 * Can't share one set：Single chat only「Read or not」binary，Group chat has N personal。
 */
@Composable
internal fun SelfStatus(
    message: NIMessage,
    onResend: () -> Unit,
    /** Whether to show read status。Private chat、Shown in all group chats，Determined by the caller by session type*/
    showReadStatus: Boolean = false,
    /** Private chat：Has the other party read it?。only if [showReadStatus] for true meaningful*/
    isRead: Boolean = false,
    /** group chat：Whether to use「progress loop」instead of double hook*/
    isTeam: Boolean = false,
    /** group chat：Click the read icon to view details。null = Not to be clicked（Private chat、or no permission）*/
    onReadStatusClick: (() -> Unit)? = null,
) {
    when (message.status) {
        MessageStatus.SENDING -> {
            // progress circle：0~100 The number between is only displayed in real uploads。
            //
            // ⚠️ Previously, it was displayed directly here `${progress}%`，Appeared on the real machine
            // a solitary one「100」hanging outside the bubble（Text sending without progress concept，
            // progress Hengwei 0 or 100）。Now only 1..99 displayed between。
            if (message.progress in 1..99) {
                Text(
                    text = "${message.progress}%",
                    fontSize = ChatMetrics.Row.PROGRESS_FONT_SIZE.sp,
                    color = NIMTheme.colors.onSurfaceVariant,
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(ChatMetrics.Row.STATUS_ICON_SIZE),
                    strokeWidth = 2.dp,
                    color = NIMTheme.colors.messageTimeText,
                )
            }
        }

        MessageStatus.FAILED -> {
            // Repost with a red exclamation mark（v4 Checklist「Click red exclamation mark to resend if failed」）
            //
            // ## Icon source and size
            //
            // icon：old project `R.drawable.ic_error`（round + Exclamation mark，`#FC596A`）。
            // Used before `NIMTheme.icons.error` Yes**A solid circle has no exclamation mark**，
            // What the user sees is「a red dot」，Can't tell if it's a failure or another sign。
            //
            // Size：**16dp，and read/Unread double tick consistent**。
            // User 2026-12-14：「Sending failed icon is too big，Keep the same size as the read and unread icons」。
            // The old project is 20dp，But that's a fixed value in its own layout；The status area of this project is
            // 「spin in circles 16 → double hook 16」a row 16dp icon，Insert one 20dp It will be obviously abrupt。
            Icon(
                imageVector = NIMTheme.icons.sendFailed.resolve(),
                contentDescription = stringResource(R.string.chat_send_failed),
                tint = NIMTheme.colors.sendFailed,
                modifier = Modifier
                    .size(ChatMetrics.Row.FAILED_ICON_SIZE)
                    .clickable(onClick = onResend),
            )
        }

        MessageStatus.SUCCESS -> {
            // Read/unread icon（v4 Checklist【return receipt】）。
            //
            // ## Why is it an icon and not text?（2026-12-07 User requirements）
            //
            // It turns out that it is shown here「Read / unread」two kanji，Occupies a wider horizontal space than a bubble，
            // And Chinese/English/The difference in word count in Arabic will cause the layout to jump。
            // Now unified into**Double tick icon**：
            //
            // | Status | graphics | color |
            // | --- | --- | --- |
            // | Read | double hook | `colors.success` = #34C759 |
            // | unread | double hook（same graphic） | `colors.onSurfaceVariant` = #999999 |
            //
            // User's original words：「Unread you change the color of the icon to9999gray check mark」
            // —— shape unchanged，Just change the color。
            //
            // Only chatting alone、And it will be displayed on the messages you send.：The other party doesn't need to know
            // 「Did I read his message?」，That's privacy。
            if (showReadStatus) {
                ReadStatusIcon(
                    isTeam = isTeam,
                    isRead = isRead,
                    readCount = message.readCount,
                    unReadCount = message.unReadCount,
                    onClick = onReadStatusClick,
                )
            }
        }
    }
}

/**
 * Centered reminder for withdrawn messages，Can be brought「Re-edit」button。
 *
 * ## Align old projects `normal_chat_message_revoked_normal_view.xml`
 *
 * ```xml
 * <LinearLayout orientation="horizontal">
 *     <TextView id="messageText" text="Message recalled" />
 *     <TextView id="tv_action" text="Re-edit"
 *                         textColor="#007aff"
 *                         drawableEndCompat="ic_right_arrow_blue"
 *                         visibility="gone" />   ← Hidden by default，Show by condition
 * </LinearLayout>
 * ```
 * Gray text on the left + right blue「Re-edit ›」。
 *
 * ## ⚠️ Deliberately**Does not support long press**（2026-12-10 User Adjudication）
 *
 * old project `ChatBaseFragment.onMessageLongClick`：
 * ```java
 * if (messageBean.isRevoked() || messageBean.AIMessageStreaming()) {
 *     return false;   // No menu at all
 * }
 * ```
 * So here is the connection `onLongPress` No parameters are given——The possibility of long press is excluded from the type.。
 * `tools/verify-longpress-coverage.py` There are reverse assertions to guard this。
 *
 * @param onReeditClick point「Re-edit」。null = Don't show this button
 *     （Display conditions are determined by the caller：Posted by myself + text + 2 within minutes）
 */
@Composable
internal fun RevokedTip(
    tip: String,
    modifier: Modifier = Modifier,
    onReeditClick: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = ChatMetrics.Row.HORIZONTAL_PADDING * 3,
                vertical = ChatMetrics.Time.VERTICAL_PADDING,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = tip,
                fontSize = 12.sp,
                color = NIMTheme.colors.onSurfaceVariant,
            )
            if (onReeditClick != null) {
                // Old project layout：`layout_marginStart = 6dp`、Font size 16、color #007aff。
                // Right arrow pressed user 2026-12-24 Request removal，Only keep the blue text entrance。
                Spacer(modifier = Modifier.width(ChatMetrics.Revoke.REEDIT_GAP))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(ChatMetrics.Revoke.REEDIT_CORNER))
                        .clickable(onClick = onReeditClick)
                        .padding(
                            horizontal = ChatMetrics.Revoke.REEDIT_PADDING_H,
                            vertical = ChatMetrics.Revoke.REEDIT_PADDING_V,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(ChatRes.string.chat_revoke_reedit),
                        fontSize = ChatMetrics.Revoke.REEDIT_FONT_SIZE.sp,
                        color = NIMTheme.colors.primary,
                    )
                }
            }
        }
    }
}

/**
 * Centered gray text（Withdraw、Tips、Group notification sharing）。
 *
 * ## ⚠️ Must support long press（2026-12-09 Correction）
 *
 * Repeated feedback from users「Many message types have no response when long pressed」。The root cause is here：
 * This component before**No `onLongPress` parameters**，And `MessageRow` Yes
 * Tip / Notification / The withdrawn message is**in advance return** Take this component，
 * So these three types of news**Can't long press at all**，Users can neither see the menus nor delete them。
 *
 * old project `ChatPopActionFactory.getMessageActions` Yes TIP class message
 * Will still add `Delete` action，That is「Long press to clear this prompt」。
 *
 * @param onLongPress Long press callback。The default empty implementation is to allow「Scenarios that don’t require a long press」
 *     （For example, in the future, you only want to display copywriting somewhere）No need to pass parameters。
 */
@Composable
internal fun CenteredTip(
    text: String,
    modifier: Modifier = Modifier,
    onLongPress: () -> Unit = {},
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = ChatMetrics.Row.HORIZONTAL_PADDING * 3,
                vertical = ChatMetrics.Time.VERTICAL_PADDING,
            )
            // Long press to hang on the entire row（Contains padding area），Easier to hit than just hanging on text
            .longPressable(onLongPress),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            color = NIMTheme.colors.onSurfaceVariant,
        )
    }
}

/**
 * Calculate the maximum width of the bubble。
 *
 * ## formula（Architecture documentation 3.2）
 *
 * ```
 * available width = screen width - Line left and right padding×2 - avatar - Avatar spacing
 * maximum width = available width × BUBBLE_MAX_WIDTH_RATIO
 * ```
 *
 * **Don’t write dead pixels**reason：in the design draft 331dp Yes 375dp Actual measured value under the screen，
 * switch to 393dp When the screen or user enlarges the font size, it will immediately become incorrect.。
 *
 * use `LocalConfiguration.screenWidthDp` instead of `BoxWithConstraints`：
 * The latter introduces an additional layout stage，Doing this once for each row in a long list is expensive。
 */
@Composable
internal fun bubbleMaxWidth(): Dp = ChatMetrics.Row.BUBBLE_MAX_WIDTH

/**
 * text bubble（P4-3 Previous transition implementation）。
 *
 * for speech、File、Call etc.「The content is a text description」type。
 * with [TextBubbleContent] The difference：Link highlighting is not handled here，Because the content is not a real text message。
 */
@Composable
internal fun BubbleText(
    isSelf: Boolean,
    tailCorner: Boolean,
    text: String,
    muted: Boolean = false,
    drawBackground: Boolean = true,
    onLongPress: () -> Unit = {},
) {
    ChatBubble(
        isSelf = isSelf,
        tailCorner = tailCorner,
        modifier = Modifier.longPressable(onLongPress),
        drawBackground = drawBackground,
    ) {
        Text(
            text = text,
            fontSize = ChatMetrics.Bubble.TEXT_FONT_SIZE.sp,
            lineHeight = ChatMetrics.Bubble.TEXT_LINE_HEIGHT.sp,
            color = if (muted) {
                NIMTheme.colors.onSurfaceVariant
            } else if (isSelf) {
                NIMTheme.colors.onBubbleSelf
            } else {
                NIMTheme.colors.onBubbleOther
            },
        )
    }
}

/** Texture placeholder：Fixed 48dp container*/
@Composable
internal fun StickerPlaceholder(
    isSelf: Boolean,
    tailCorner: Boolean,
    onLongPress: () -> Unit = {},
) {
    ChatMediaBubble(
        isSelf = isSelf,
        tailCorner = tailCorner,
        modifier = Modifier.longPressable(onLongPress),
    ) {
        Box(
            modifier = Modifier
                .size(ChatMetrics.Media.STICKER_SIZE)
                .background(NIMTheme.colors.bubbleImagePlaceholder),
        )
    }
}
