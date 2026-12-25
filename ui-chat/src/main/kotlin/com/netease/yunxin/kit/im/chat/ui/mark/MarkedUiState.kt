/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.mark

/**
 * A card on the Mark page.
 *
 * ## Field source
 *
 * All analyzed by SDK message + sender, **no new status**:
 * - [senderName] / [senderAvatar] walks `SenderResolver`
 * - [summary] Go to `MarkedMessageService.summarize`
 */
data class MarkedItem(
    /** Message client id. List key and future "click to jump" will all use it*/
    val messageClientId: String,
    /** Sender account*/
    val senderId: String,
    /** Sender display name (group nickname > user nickname > account)*/
    val senderName: String,
    /** Sender's avatar, empty string means none*/
    val senderAvatar: String,
    /** Message creation time (milliseconds). What is shown on the card is the **message time**, not the Mark time*/
    val createTime: Long,
    /** Summary type, the UI layer selects copywriting accordingly*/
    val kind: com.netease.yunxin.kit.chatcore.message.MarkedKind,
    /** The text that needs to be displayed as it is (Text / File name / Tip original text)*/
    val summaryText: String,
    /** Location message address (only LOCATION has a value)*/
    val summaryAddress: String = "",
    /** Video duration (seconds)*/
    val summarySeconds: Int,
    /** Original duration of voice (milliseconds)*/
    val audioDurationMs: Long = 0L,
    /** Image/video address (for thumbnails). Other types are empty*/
    val mediaUrl: String = "",
    /** Image/video original width and height (pixels). 0 means unknown*/
    val mediaWidth: Int = 0,
    val mediaHeight: Int = 0,
    /** File size (bytes, used by file messages)*/
    val fileSize: Long = 0L,
    /** File/voice remote address*/
    val mediaSourceUrl: String = "",
    /** File/voice local path*/
    val mediaSourcePath: String = "",
)

/**
 * Mark page status.
 *
 * Only three states: loading / empty / with data.
 * **No Error state**: Returns an empty list when the data layer fails (see `MarkedMessageService`
 * method annotation), because to the user "cannot find Mark" and "no Mark" are the same thing,
 * Creating an error page alone will add one more click.
 */
sealed interface MarkedUiState {
    data object Loading : MarkedUiState

    data object Empty : MarkedUiState

    data class Content(val items: List<MarkedItem>) : MarkedUiState
}
