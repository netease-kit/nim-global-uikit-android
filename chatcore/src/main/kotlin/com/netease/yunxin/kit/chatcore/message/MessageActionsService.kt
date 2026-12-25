/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.message.V2NIMMessage
import com.netease.nimlib.sdk.v2.message.V2NIMCollection
import com.netease.nimlib.sdk.v2.message.V2NIMMessageService
import com.netease.nimlib.sdk.v2.message.V2NIMMessageConverter
import com.netease.nimlib.sdk.v2.message.params.V2NIMAddCollectionParams
import com.netease.nimlib.sdk.v2.message.params.V2NIMTextTranslateParams
import com.netease.nimlib.sdk.v2.message.result.V2NIMTextTranslationResult
import com.netease.yunxin.kit.chatcore.log.NIMLog
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * "Lightweight actions" on a single message: mark, unmark, translate.
 *
 * ## Why should we separate it from [MessageService]?
 *
 * `MessageService` was originally responsible for three things: **pulling history/sending messages/single actions**.
 * The first two items are core links (involving local construction, mapping, and progress callbacks),
 * The third thing is "give an ID, make a request, and return success or failure" - the form is completely different.
 *
 * When mixed together, the file grew to 880 lines (exceeding the 800-line limit of codeGuard).
 * And every time you add an action to the menu, you have to add methods to the already crowded class.
 *
 * After taking it apart:
 * - [MessageService] Only handles the message flow (loading, sending, withdrawing, deleting)
 * - This class only deals with **additional operations** on a single existing message (marking, translation)
 *
 * ## Why do we still need to overload clientId?
 *
 * The UI only has [NIMessage] (without `V2NIMMessage`, see the design description of this type),
 * The SDK requires raw objects.So here press clientId to retrieve it from the local library,
 * Consistent with [MessageService.delete] / [MessageService.revoke].
 *
 * ## Why must the timeout be added?
 *
 * `suspendCancellableCoroutine` As long as one callback branch is not triggered, the coroutine will hang forever:
 * No error is reported, no crash occurs, and the log cannot be seen. It behaves like "no response when clicked".
 * So each callback is wrapped in `withTimeoutOrNull`.
 */
class MessageActionsService {

    private val service: V2NIMMessageService
        get() = NIMClient.getService(V2NIMMessageService::class.java)

    /**
     * Mark a message.
     *
     * Return false when no message is found (instead of success like delete):
     * Marking a non-existent message should have failed. Successful silence will cause the menu to display "Marked".
     * But there is nothing in the list.
     */
    suspend fun mark(clientId: String, conversationId: String): Boolean {
        val message = queryMessage(clientId, conversationId) ?: return false
        return mark(message, conversationId)
    }

    /** Unmark.The semantics are the same as [mark]. */
    suspend fun unmark(clientId: String, conversationId: String): Boolean {
        val message = queryMessage(clientId, conversationId) ?: return false
        return unmark(message, conversationId)
    }

    /** Tag (SDK raw object version, for use by callers that already hold `V2NIMMessage`) */
    suspend fun mark(message: V2NIMMessage, conversationId: String): Boolean =
        withTimeoutOrNull(MARK_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                service.pinMessage(
                    message,
                    conversationId,
                    object : V2NIMSuccessCallback<Void> {
                        override fun onSuccess(data: Void?) {
                            if (cont.isActive) cont.resume(true)
                        }
                    },
                    object : V2NIMFailureCallback {
                        override fun onFailure(error: V2NIMError?) {
                            NIMLog.e(TAG, "mark failed: ${error?.desc}")
                            if (cont.isActive) cont.resume(false)
                        }
                    },
                )
            }
        } ?: false

    /** Unmark (SDK original object version) */
    suspend fun unmark(message: V2NIMMessage, conversationId: String): Boolean =
        withTimeoutOrNull(MARK_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                // V2NIMMessage itself implements V2NIMMessageRefer, which can be passed directly
                service.unpinMessage(
                    message,
                    conversationId,
                    object : V2NIMSuccessCallback<Void> {
                        override fun onSuccess(data: Void?) {
                            if (cont.isActive) cont.resume(true)
                        }
                    },
                    object : V2NIMFailureCallback {
                        override fun onFailure(error: V2NIMError?) {
                            NIMLog.e(TAG, "unmark failed: ${error?.desc}")
                            if (cont.isActive) cont.resume(false)
                        }
                    },
                )
            }
        } ?: false

    /**
     * Save a message.
     *
     * ## Why should we serialize messages into JSON?
     *
     * Yunxin's collection is a **message-independent object** (`V2NIMCollection`),
     * It will not disappear when the message is deleted.So you can't just save one ID - you really need to be able to "select it from the collection"
     * "Resend", the message body must be serialized and stored.
     *
     * How to use the old project `MessageHelper.createCollectionParams`:
     * ```
     * type = messageType + 1000 // Distinguish the type of collection object
     * data   = JSON{ message, senderName, avatar, conversationName }
     * unique = messageServerId // The same message will not be collected repeatedly
     * ```
     *
     * `uniqueId` uses serverId instead of clientId: clientId is only unique at the sending end.
     * The local clientId may change after changing devices under the same account, resulting in duplicate collections.
     *
     * @param senderName The display name of the sender, the collection list should display "from whom"
     * @param conversationName conversation name, the collection list should display "from which conversation"
     * @return true means it has been collected
     */
    suspend fun collect(
        clientId: String,
        conversationId: String,
        senderName: String,
        conversationName: String,
    ): Boolean {
        val message = queryMessage(clientId, conversationId) ?: return false
        val params = buildCollectionParams(message, senderName, conversationName)
            ?: return false
        return withTimeoutOrNull(COLLECT_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                service.addCollection(
                    params,
                    object : V2NIMSuccessCallback<V2NIMCollection> {
                        override fun onSuccess(data: V2NIMCollection?) {
                            if (cont.isActive) cont.resume(true)
                        }
                    },
                    object : V2NIMFailureCallback {
                        override fun onFailure(error: V2NIMError?) {
                            NIMLog.e(TAG, "addCollection failed: ${error?.desc}")
                            if (cont.isActive) cont.resume(false)
                        }
                    },
                )
            }
        } ?: false
    }

    /**
     * Construct collection parameters.
     *
     * Returns null when serialization fails (`V2NIMMessageConverter` returns null)——
     * There is no point in collecting an empty shell with no content. It is better to fail and let the higher-ups prompt you.
     */
    private fun buildCollectionParams(
        message: V2NIMMessage,
        senderName: String,
        conversationName: String,
    ): V2NIMAddCollectionParams? = runCatching {
        val data = V2NIMMessageConverter.messageSerialization(message)
        if (data.isNullOrBlank()) return null

        val json = JSONObject().apply {
            put("message", data)
            put("senderName", senderName)
            put("avatar", "")
            put("conversationName", conversationName)
        }

        V2NIMAddCollectionParams.V2NIMAddCollectionParamsBuilder
            .builder(
                message.messageType.value + COLLECTION_TYPE_START,
                json.toString(),
            )
            .withUniqueId(message.messageServerId)
            .build()
    }.onFailure {
        NIMLog.e(TAG, "buildCollectionParams failed: ${it.message}")
    }.getOrNull()

    /**
     * Translate a text into [targetLanguage].
     *
     * ## Why send text instead of message id?
     *
     * The translation interface of the SDK is **text level** (`V2NIMTextTranslateParams.builder(text, lang)`).
     * The message object is not recognized.Old projects also use `message.getText()` first and then adjust it.
     *
     * This is actually cleaner: the data layer only does "give me a piece of text and I will send a request."
     * Translation caching and display are managed by ViewModel/UI.
     *
     * ## Language code format
     *
     * Just two lowercase language codes (`zh` / `en` / `ja` / `ar` / `fr`),
     * **Do not bring the region** (`zh-CN` will be rejected by the server).
     * The caller can get it from `LocaleController.currentLocale().language`.
     *
     * @return translation; returns null if failure, timeout, or original text is empty.
     */
    suspend fun translate(text: String, targetLanguage: String): String? {
        if (text.isBlank() || targetLanguage.isBlank()) return null
        return withTimeoutOrNull(TRANSLATE_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                val params = V2NIMTextTranslateParams.V2NIMTextTranslateParamsBuilder
                    .builder(text, targetLanguage)
                    .build()
                service.translateText(
                    params,
                    object : V2NIMSuccessCallback<V2NIMTextTranslationResult> {
                        override fun onSuccess(data: V2NIMTextTranslationResult?) {
                            if (cont.isActive) cont.resume(data?.translatedText)
                        }
                    },
                    object : V2NIMFailureCallback {
                        override fun onFailure(error: V2NIMError?) {
                            NIMLog.e(TAG, "translate failed: ${error?.desc}")
                            if (cont.isActive) cont.resume(null)
                        }
                    },
                )
            }
        }
    }

    /**
     * Check back the SDK message object from the **local library** by clientId.
     *
     * Only check the local area (the semantics of `getMessageListByIds`) and do not send network requests——
     * The tagged/translated message must already be in the library (the user is looking at it).
     */
    private fun queryMessage(clientId: String, conversationId: String): V2NIMMessage? =
        runCatching {
            if (clientId.isBlank()) return null
            service.getMessageListByIds(listOf(clientId), conversationId).data?.firstOrNull()
        }.onFailure {
            NIMLog.e(TAG, "queryMessage failed: ${it.message}")
        }.getOrNull()

    private companion object {
        const val TAG = "MessageActionsService"

        const val MARK_TIMEOUT_MS = 8_000L

        /**
         * Translation timed out.
         *
         * Longer than Mark’s 8s: Translation requires a third-party NLP service, and the first cold start occasionally takes 10s+.
         * Give 15s because "slow but successful" is better than "fast but fail" - User who failed to translate
         * You will think the function is broken.
         */
        const val TRANSLATE_TIMEOUT_MS = 15_000L

        /** Collection timed out.Write operation, same level as Mark */
        const val COLLECT_TIMEOUT_MS = 8_000L

        /**
         * The type offset of the collection object.
         *
         * Old project `CollectionBean.COLLECTION_TYPE_START = 1000`.
         * Collection type = message type value + 1000 to avoid confusion with the message type itself.
         */
        const val COLLECTION_TYPE_START = 1000
    }
}
