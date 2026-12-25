/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.conversation.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.netease.yunxin.kit.chatcore.i18n.LocaleController
import com.netease.yunxin.kit.im.conversation.R
import com.netease.yunxin.kit.im.conversation.model.ConversationItem
import com.netease.yunxin.kit.im.conversation.model.ConversationPreview
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Conversation summary copywriting.
 *
 * ## Why put it in the UI layer instead of Mapper?
 *
 * The summary should display **localized copy** such as "[Picture]" "[Voice] 12"".
 * Mapper is pure data conversion (no context, single testable).
 * So Mapper only produces the **semantic type** of [ConversationPreview],
 * The real Chinese/English/Arabic copy is spelled here using `stringResource`.
 *
 * ## Prefix for group chat
 *
 * The sender's name is prefixed with "Zhang San: Hello" in group chats, but not in single chats.
 * Use the `senderName` of each branch of [ConversationPreview] to judge.
 */
@Composable
fun previewText(item: ConversationItem): String {
    val p = item.preview

    val body: String = when (p) {
        is ConversationPreview.Text -> p.content.replace("[\\r\\n]+".toRegex(), " ")
        is ConversationPreview.Image -> stringResource(R.string.conv_preview_image)
        is ConversationPreview.Voice ->
            stringResource(R.string.conv_preview_voice)
        is ConversationPreview.Video ->
            stringResource(R.string.conv_preview_video)
        is ConversationPreview.File ->
            stringResource(R.string.conv_preview_file)
        is ConversationPreview.Location ->
            stringResource(R.string.conv_preview_location) + p.title.orEmpty()
        is ConversationPreview.Call ->
            if (p.isVideo) {
                stringResource(R.string.conv_preview_call_video)
            } else {
                stringResource(R.string.conv_preview_call_audio)
            }
        is ConversationPreview.Notification -> stringResource(R.string.conv_preview_notification)
        is ConversationPreview.Tip -> stringResource(R.string.conv_preview_tip)
        is ConversationPreview.Custom -> p.content.ifBlank {
            stringResource(R.string.conv_preview_unknown)
        }
        is ConversationPreview.Revoked -> stringResource(R.string.conv_preview_revoked_other)
        ConversationPreview.Empty -> stringResource(R.string.conv_preview_empty)
    }

    // Group chats add the sender prefix; prompts/notifications/withdrawal categories do not (they already indicate who they are)
    val sender = when (p) {
        is ConversationPreview.Text -> p.senderName
        is ConversationPreview.Image -> p.senderName
        is ConversationPreview.Voice -> p.senderName
        is ConversationPreview.Video -> p.senderName
        is ConversationPreview.File -> p.senderName
        is ConversationPreview.Location -> p.senderName
        is ConversationPreview.Call -> p.senderName
        is ConversationPreview.Custom -> p.senderName
        else -> null
    }

    return if (sender.isNullOrBlank()) {
        body
    } else {
        stringResource(R.string.conv_preview_with_sender, sender, body)
    }
}

/**
 * Session time formatting.
 *
 * Four-stage format (consistent with mainstream IM):
 *
 * | Date | Show |
 * |---|---|
 * | Today | `15:30` |
 * | Yesterday | "Yesterday" copy (retrieved from the resource by the caller, see [yesterdayLabel]) |
 * | Within 7 days | `Wednesday` |
 * | Earlier | `12/01` (same year) / `2025/12/01` (new year) |
 *
 * ⚠️ Use `LocaleController.currentLocale()` instead of fixed Locale,
 * In this way, Arabic numerals and time zone format will be used in Arabic (`NumberFormat` is determined by the system locale).
 *
 * @param yesterdayText The localized copy of "yesterday". **Must be passed in from the Composable side using `stringResource`**,
 * Global variables cannot be written here - global variables will not change when changing languages.
 */
fun formatConversationTime(timestamp: Long, yesterdayText: String): String {
    if (timestamp <= 0L) return ""

    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = timestamp }

    val sameYear = now.get(Calendar.YEAR) == then.get(Calendar.YEAR)
    val sameDay = sameYear &&
        now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)

    if (sameDay) {
        return SimpleDateFormat("HH:mm", LocaleController.currentLocale()).format(Date(timestamp))
    }

    //
    val yesterday = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -1)
    }
    val isYesterday = now.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) &&
        yesterday.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    if (isYesterday) {
        return yesterdayText
    }

    // Show days of the week within 7 days
    val daysDiff = now.get(Calendar.DAY_OF_YEAR) - then.get(Calendar.DAY_OF_YEAR)
    if (sameYear && daysDiff in 2..6) {
        return SimpleDateFormat("EEE", LocaleController.currentLocale()).format(Date(timestamp))
    }

    val pattern = if (sameYear) "MM/dd" else "yyyy/MM/dd"
    return SimpleDateFormat(pattern, LocaleController.currentLocale()).format(Date(timestamp))
}

/*Localized copywriting for "Yesterday" (Composable packaging, guaranteed to follow language and reorganization)*/
@Composable
fun yesterdayLabel(): String = stringResource(R.string.conv_time_yesterday)
