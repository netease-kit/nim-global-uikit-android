package com.netease.yunxin.kit.im.chat.ui.list

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.message.CallRecord
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.netease.yunxin.kit.chatcore.message.NIMessage
import com.netease.yunxin.kit.chatcore.message.QuotedMediaPreview
import com.netease.yunxin.kit.im.chat.ui.bubble.ChatBubble
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.im.chat.ui.bubble.AudioBubble
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import com.netease.yunxin.kit.chatcore.theme.token.resolve

/**
 * Voice message bubble。
 *
 * Same as call sheet，Take it out just for control `MessageBubble` length。
 *
 * ## Why is the inner distance 0
 *
 * The pitch of the speech is「left and right 12、up and down 0」：
 * bubbles high 48 = wave container 32 + Up and down 8，Damn Row Center alignment implementation，
 * So here the vertical padding is given by 0，Otherwise it will last until 64。
 */
@Composable
internal fun AudioMessageBubble(
    message: NIMessage,
    audio: Content.Audio,
    isSelf: Boolean,
    tailCorner: Boolean,
    maxWidth: Dp,
    isPlayingAudio: Boolean,
    audioProgressMs: Long = 0L,
    drawBackground: Boolean,
    onAudioClick: (NIMessage) -> Unit,
    onLongPress: () -> Unit,
    onQuoteMediaClick: (NIMessage, QuotedMediaPreview) -> Unit = { _, _ -> },
) {
    ChatBubble(
        isSelf = isSelf,
        tailCorner = tailCorner,
        drawBackground = drawBackground,
        paddingH = 0.dp,
        paddingV = 0.dp,
        // Click to play + The long-press pop-up menu is uniformly taken over by the outer layer.
        modifier = Modifier.longPressable(
            onLongPress = onLongPress,
            onClick = { onAudioClick(message) },
        ),
    ) {
        // speech bubble paddingH=0（Wave welt design），play button/The actual left edge of the waveform =
        // AudioBubble Comes with it AUDIO_PADDING_H(12)。The vertical bar must be aligned with this，
        // Otherwise, the quotation block is attached to the bubble edge.、Shallower than the content below 12dp（2026-12-15 User error correction）。
        BubbleWithQuote(
            message = message,
            isSelf = isSelf,
            maxWidth = maxWidth,
            contentInsetsStart = ChatMetrics.Media.AUDIO_PADDING_H,
            onQuoteMediaClick = { preview -> onQuoteMediaClick(message, preview) },
        ) {
            Column {
                AudioBubble(
                    durationMs = audio.durationMs,
                    seed = message.key,
                    isSelf = isSelf,
                    isPlaying = isPlayingAudio,
                    playbackMs = audioProgressMs,
                    onPlayClick = { onAudioClick(message) },
                )
            }
        }
    }
}

/**
 * call ticket bubble（Bubble shell），supply `MessageRow` of `when` branch call。
 *
 * The independent function of extraction is only**control `MessageBubble` length**（that when Already 12 branches），
 * The logic itself is exactly the same as text bubbles：same one `ChatBubble` + `BubbleWithQuote`，
 * Just replace the content with [CallBubbleContent]。
 */
@Composable
internal fun CallMessageBubble(
    message: NIMessage,
    call: Content.Call,
    isSelf: Boolean,
    tailCorner: Boolean,
    maxWidth: Dp,
    drawBackground: Boolean,
    onLongPress: () -> Unit,
    onQuoteMediaClick: (NIMessage, QuotedMediaPreview) -> Unit = { _, _ -> },
) {
    ChatBubble(
        isSelf = isSelf,
        tailCorner = tailCorner,
        // Old engineering phone bill outer layer：`paddingStart/End = 12dp`、text `paddingVertical = 12dp`。
        // Horizontal 12dp with `ChatBubble` Consistent by default；vertically explicit 12dp（The default is 8dp）。
        // height = 12 + 24（Icon high） + 12 = 48。
        paddingV = ChatMetrics.Bubble.PADDING_H,
        modifier = Modifier.longPressable(onLongPress),
        drawBackground = drawBackground,
    ) {
        BubbleWithQuote(
            message = message,
            isSelf = isSelf,
            maxWidth = maxWidth,
            onQuoteMediaClick = { preview -> onQuoteMediaClick(message, preview) },
        ) {
            CallBubbleContent(call = call, isSelf = isSelf)
        }
    }
}

/**
 * Call record bubble content：**icon + copywriting**。
 *
 * ## Layout alignment with old projects `normal_chat_message_call_view_holder.xml`
 *
 * ```
 * The other party's message：  [icon] [copywriting]
 * own news：  [copywriting] [icon]
 * ```
 *
 * Old projects use two ImageView（`icon_in` / `icon_out`）Choose one：
 * The other party displays the left `icon_in`，Show yourself on the right `icon_out`。
 * Use one here `Row` + Conditional order expresses the same effect。
 *
 * ## Size（Actual measurement of old projects）
 *
 * | item | value |
 * |---|---|
 * | icon | 24dp × 24dp |
 * | Icon and text spacing | 8dp |
 * | text | 16sp，`maxLines = 1`，Overlong omission |
 *
 * ## Copywriting rules（Align old projects `ChatCallMessageViewHolder.loadData`）
 *
 * | status | copywriting |
 * |---|---|
 * | COMPLETE | `Call duration 00:30` |
 * | CANCELED / REJECTED / TIMEOUT / BUSY | One sentence of fixed copy for each |
 * | Others/unknown | rollback `content.text`，If empty, press kind Show call type |
 *
 * ## Icon source
 *
 * Use existing ones in new projects `NIMTheme.icons.audioCall` / `videoCall`
 * （User 2026-12-11：「The icon is used in our new project」）。
 */
@Composable
internal fun CallBubbleContent(
    call: Content.Call,
    isSelf: Boolean,
) {
    val icons = NIMTheme.icons
    // unknown type（raw of type No 1/2）no icon，Avoid showing the wrong
    val icon = when (call.kind) {
        CallRecord.Kind.AUDIO -> icons.audioCall.resolve()
        CallRecord.Kind.VIDEO -> icons.videoCall.resolve()
        CallRecord.Kind.UNKNOWN -> null
    }
    val tint = if (isSelf) NIMTheme.colors.onBubbleSelf else NIMTheme.colors.onBubbleOther

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ChatMetrics.Call.ICON_GAP),
    ) {
        // myself：Text in front, icon in back；the other party：Icon in front, text in back（Align old projects）
        if (isSelf) {
            CallText(call = call, tint = tint)
            CallIcon(icon = icon, tint = tint)
        } else {
            CallIcon(icon = icon, tint = tint)
            CallText(call = call, tint = tint)
        }
    }
}

/** CDR icon。`icon == null` Don't draw anything（Unknown call type）。*/
@Composable
private fun CallIcon(icon: ImageVector?, tint: Color) {
    if (icon == null) return
    Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(ChatMetrics.Call.ICON_SIZE),
        tint = tint,
    )
}

/** Call note copy。*/
@Composable
private fun CallText(call: Content.Call, tint: Color) {
    Text(
        text = callText(call),
        fontSize = ChatMetrics.Call.TEXT_SIZE.sp,
        color = tint,
        // old project `maxLines="1" ellipsize="end"`
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * press kind + status Generate call copy。
 *
 * Take a commission `@Composable` It’s because we need to read string resources（Five languages）。
 */
@Composable
private fun callText(call: Content.Call): String {
    // Complete：Display duration
    if (call.status == CallRecord.Status.COMPLETE) {
        val d = formatCallDuration(call.durationMs)
        return stringResource(R.string.chat_call_duration, d)
    }

    // Other status：One sentence of fixed copy for each
    call.status.let { st ->
        val id = when (st) {
            CallRecord.Status.CANCELED -> R.string.chat_call_canceled
            CallRecord.Status.REJECTED -> R.string.chat_call_declined
            CallRecord.Status.TIMEOUT -> R.string.chat_call_no_answer
            CallRecord.Status.BUSY -> R.string.chat_call_busy
            else -> null
        }
        if (id != null) return stringResource(id)
    }

    // unknown status：Give priority to text（Some access parties will write the copy in text inside）
    if (call.text.isNotBlank()) return call.text

    // Finally get the bottom of things：press kind Show call type
    return when (call.kind) {
        CallRecord.Kind.AUDIO -> stringResource(R.string.chat_call_audio)
        CallRecord.Kind.VIDEO -> stringResource(R.string.chat_call_video)
        CallRecord.Kind.UNKNOWN -> stringResource(R.string.chat_preview_call)
    }
}

/**
 * Call duration formatting：`00:05` / `01:23` / `1:02:03`。
 *
 * For old projects `ChatUtils.formatCallTime`，The rule is
 * 「Insufficient 1 hours `mm:ss`，Otherwise `h:mm:ss`」，consistent with here。
 */
internal fun formatCallDuration(durationMs: Long): String {
    val totalSec = (durationMs / 1000).coerceAtLeast(0)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) {
        "%d:%02d:%02d".format(h, m, s)
    } else {
        "%02d:%02d".format(m, s)
    }
}
