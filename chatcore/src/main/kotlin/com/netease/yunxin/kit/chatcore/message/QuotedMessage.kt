/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

/**
 * The message being quoted (replied to) is used to render the quote block.
 *
 * ## Why model separately instead of directly storing `NIMessage`
 *
 * The quote block only displays three things: **who said it**, **a summary of what was said**, and **click to jump to where**.
 * Saving the entire [NIMessage] will cause two problems:
 *
 * 1. The original message may have been cleared from the local database (the roaming period has expired), and the complete object cannot be obtained at this time.
 *    But the line "Lucas Reed: xxx" still needs to be displayed - the downgraded state must be expressible
 * 2. The reference block does not need the sending status, progress, and reaction of the original message, and it will bring noise.
 *    It will also cause the reference block to be needlessly reorganized as the status of the original message changes.
 *
 * ## Downgrade semantics
 *
 * When the original message cannot be found, instead of returning null, [deleted] is returned:
 * The quote block still takes up the 40 height, but the text changes to "Message has been deleted".
 * Returning null will cause the bubble height to jump (120 with reference, 94 without reference), which is a visual mutation.
 *
 * @property clientId The clientId of the referenced message, used to locate the original message when clicking on the reference block
 * @property senderName display name (group nickname > user nickname > account), aligned with the old project `getReplySenderName()`
 * @property summary Text summary, single line, truncated by UI if too long
 * @property deleted The original message no longer exists (deleted or exceeded the roaming period)
 */
data class QuotedMessage(
    val clientId: String,
    val senderName: String,
    val summary: String,
    val deleted: Boolean = false,
    /** Lightweight media preview field; does not hold the complete NIMessage to avoid binding the original message state to the reference block. */
    val preview: QuotedMediaPreview? = null,
    /**
     * Summary type.When not [SummaryKind.Plain], the UI layer should ignore [summary],
     * Use the five-language copy corresponding to this type instead ("[Picture]" "[Voice]"...).
     *
     * Default [SummaryKind.Plain].The default value in the class allows the most common case of "text reply"
     * No need to pass it explicitly, the call point is shorter.
     */
    val summaryKind: SummaryKind = SummaryKind.Plain,
    /** File name, only [SummaryKind.File] has a value; UI is spelled after "[File]" */
    val fileName: String = "",
) {
    companion object {
        /**
         * The downgrade object when the original message cannot be found.
         *
         * [summary] Leave it blank and change it from the UI layer to the text "Message has been deleted"——
         * The copywriter needs to go. `stringResource` supports five languages, and the data layer cannot be hard-coded.
         */
        fun deleted(clientId: String): QuotedMessage = QuotedMessage(
            clientId = clientId,
            senderName = "",
            summary = "",
            deleted = true,
        )
    }
}

/** Reference area-specific lightweight media data.path takes precedence, url is used for remote loading. */
sealed interface QuotedMediaPreview {
    data class Image(
        val url: String,
        val path: String,
        val width: Int,
        val height: Int,
    ) : QuotedMediaPreview

    data class Video(
        val url: String,
        val path: String,
        val width: Int,
        val height: Int,
    ) : QuotedMediaPreview

    data class File(
        val url: String,
        val path: String,
        val name: String,
        val size: Long,
    ) : QuotedMediaPreview
}

/**
 * Summary placeholder copy for the message type (such as "[Picture]" "[Voice]").
 *
 * ## Why is it provided by the caller instead of hard-coded here?
 *
 * These are **user visible copy**, which must go to `stringResource` and supports Chinese/English/French/Japanese/Arabic.
 * The data layer (`:chatcore`) should not rely on UI resources, so here we only declare "which sentence is required",
 * The specific string to be taken is determined by the UI layer.
 *
 * This is to leave the mapping of "type → copywriting" in the data layer (to ensure that all callers make consistent decisions).
 * Leave the "copywriting content" to the resource layer (guaranteed to be translatable), and each side will take care of one thing.
 */
enum class SummaryKind {
    /** Display the original text directly (text/prompt/notification) */
    Plain,

    /** 「[Picture]」 */
    Image,

    /** 「[Voice]」 */
    Audio,

    /** "[Video]" */
    Video,

    /** "[File] file name" */
    File,

    /** 「[expression]」 */
    Sticker,

    /** "[Call]" */
    Call,

    /** "[Chat record]" - placeholder when merging forwarded messages as referenced/summary objects */
    ForwardedHistory,

    /** "[Geographical Location]" - placeholder for map information as a referenced/summary object */
    Location,

    /** "[Message not supported by the current version]" */
    Unsupported,
}

/**
 * Categorize message content into summary types.
 *
 * @return summary type; when [Plain], the caller should directly use the return value of [plainTextOf]
 */
fun summaryKindOf(content: Content): SummaryKind = when (content) {
    is Content.Text -> SummaryKind.Plain
    is Content.Tip -> SummaryKind.Plain
    is Content.Notification -> SummaryKind.Plain
    is Content.Image -> SummaryKind.Image
    is Content.Audio -> SummaryKind.Audio
    is Content.Video -> SummaryKind.Video
    is Content.File -> SummaryKind.File
    is Content.Sticker -> SummaryKind.Sticker
    is Content.Call -> SummaryKind.Call
    is Content.ForwardedHistory -> SummaryKind.ForwardedHistory
    is Content.Location -> SummaryKind.Location
    is Content.Unsupported -> SummaryKind.Unsupported
}

/**
 * Get the original text in the [SummaryKind.Plain] case.
 *
 * Non-Plain types return an empty string - the caller should have accessed the copy resource and should not have read this.
 */
fun plainTextOf(content: Content): String = when (content) {
    is Content.Text -> content.text
    is Content.Tip -> content.text
    is Content.Notification -> content.text
    else -> ""
}
