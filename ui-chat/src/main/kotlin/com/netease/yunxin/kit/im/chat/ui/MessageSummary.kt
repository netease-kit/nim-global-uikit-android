/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.netease.yunxin.kit.chatcore.message.QuotedMessage
import com.netease.yunxin.kit.chatcore.message.SummaryKind
import com.netease.yunxin.kit.im.chat.R

/**
 * Render [QuotedMessage] into a line of displayable text.
 *
 * ## Why does the data layer only provide types and not copywriting?
 *
 * "[Picture]" "[Voice]" is **user-visible copy** and must be a five-language resource.
 * `:chatcore` should not rely on `Context` / `R`, so the convention is:
 *
 * - The data layer answers "Which category is this?" (`QuotedMessage.summaryKind`)
 * - This layer answers "What is this type called?" (`R.string.*`)
 *
 * In such a judgment and copy, there will be no "citation note [picture],
 * The session list writes "[Photo]", which is inconsistent.
 *
 * ## Two entrances
 *
 * - [quotedTextOf]: Composable
 * - [quotedTextOfBlocking]: used by ViewModel (when taking the summary and inserting it into QuotedMessage)
 *
 * The reason why two are needed is because `stringResource` can only be adjusted in Composable.
 * When the ViewModel clicks "Reply", it also counts a summary.
 */
@Composable
fun quotedTextOf(quote: QuotedMessage): String = if (quote.deleted) {
    stringResource(R.string.chat_quote_deleted)
} else {
    prefixOf(quote.summaryKind) + bodyOf(quote)
}

/** ViewModel side entry. Pass `applicationContext`, do not pass Activity (to avoid leaks)*/
fun quotedTextOfBlocking(quote: QuotedMessage, context: Context): String = if (quote.deleted) {
    context.getString(R.string.chat_quote_deleted)
} else {
    context.getString(prefixResOf(quote.summaryKind)) + bodyOf(quote)
}

/**
 * Text part.
 *
 * For text type, use the original text directly; for file type, add the file name (otherwise, the message summaries of several files will be the same);
 * The rest of the type text is empty - the prefix is all content.
 */
private fun bodyOf(quote: QuotedMessage): String = when (quote.summaryKind) {
    SummaryKind.Plain -> quote.summary
    SummaryKind.File -> if (quote.fileName.isNotBlank()) " ${quote.fileName}" else ""
    else -> ""
}

/** Prefix copywriting. The text class has no prefix and returns an empty string.*/
@Composable
private fun prefixOf(kind: SummaryKind): String = when (kind) {
    SummaryKind.Plain -> ""
    SummaryKind.Image,
    SummaryKind.Audio,
    SummaryKind.Video,
    SummaryKind.File,
    SummaryKind.Sticker,
    SummaryKind.Call,
    SummaryKind.ForwardedHistory,
    SummaryKind.Location,
    SummaryKind.Unsupported,
    -> stringResource(prefixResOf(kind))
}

/** Non-Plain type → prefix string resource. `Plain` will never get here*/
private fun prefixResOf(kind: SummaryKind): Int = when (kind) {
    SummaryKind.Image -> R.string.chat_preview_image
    SummaryKind.Audio -> R.string.chat_preview_audio
    SummaryKind.Video -> R.string.chat_preview_video
    SummaryKind.File -> R.string.chat_preview_file
    SummaryKind.Sticker -> R.string.chat_preview_sticker
    SummaryKind.Call -> R.string.chat_preview_call
    SummaryKind.ForwardedHistory -> R.string.chat_preview_forwarded_history
    SummaryKind.Location -> R.string.chat_preview_location
    SummaryKind.Unsupported -> R.string.chat_unsupported_message

    // The Plain branch is blocked in advance by prefixOf / quotedTextOfBlocking and cannot reach this point.
    SummaryKind.Plain -> R.string.chat_input_hint
}
