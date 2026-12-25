/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.forward

import android.content.Context
import com.netease.nimlib.sdk.v2.message.V2NIMMessage
import com.netease.nimlib.sdk.v2.message.V2NIMMessageCreator
import com.netease.nimlib.sdk.v2.message.V2NIMMessageConverter
import com.netease.nimlib.sdk.v2.message.enums.V2NIMMessageSendingState
import com.netease.nimlib.sdk.v2.message.enums.V2NIMMessageType
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.chatcore.message.MessageService
import com.netease.yunxin.kit.chatcore.message.MultiForwardService
import com.netease.yunxin.kit.chatcore.message.NIMessage
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.im.chat.R
import kotlinx.coroutines.delay
import org.json.JSONObject
import org.json.JSONArray

/**
 * Forwarding method。
 *
 * - [SINGLE]：Long press on a single item「forward」，Forward to multiple destinations one by one；Called for each original message
 *     `V2NIMMessageCreator.createForwardMessage`，P.S. Send by target。
 * - [MULTI_SINGLE]：Multiple choice「forward one by one」，with SINGLE The same set of interfaces for forwarding the original message，
 *     But the selected messages are sent one by one in forward order.。
 * - [MULTI_MERGE]：Multiple choice「merge forward」，Different from item-by-item forwarding interface：Use
 *     `V2NIMMessageCreator.createCustomMessage` generate type=101 Chat history attachment。
 */
enum class ForwardMode {
    SINGLE,
    MULTI_SINGLE,
    MULTI_MERGE,
}

/**
 * Merge domain-side information required for forwarding message construction。
 *
 * The message model of the new project does not hold SDK object，Therefore, when constructing merged and forwarded attachments, you need to
 * of the original messages that participated in the merge `messageSerialization`、Nickname and summary ready。
 */
data class ForwardMessageMeta(
    val conversationId: String,
    val senderId: String,
    val senderName: String,
    val content: String,
)

/**
 * message forwarding。
 *
 * ## Behavior strictly aligned with old projects `MessageHelper.sendForwardMessage`（:1782）
 *
 * The old project is executed for each target session：
 *
 * ```java
 * V2NIMMessage forwardMessage = V2NIMMessageCreator.createForwardMessage(msg);
 * MessageHelper.clearAitAndReplyInfo(forwardMessage);
 * forwardMessageImpl(forwardMessage, conversationId, ...);   // ① Forward the original message first
 * sendNoteMessage(inputMsg, singletonList(conversationId), ...);  // ② Post a postscript again
 * ```
 *
 * three o'clock**Must do it**，Otherwise the behavior will be inconsistent with the old project：
 *
 * 1. **Forward the original message first，Post a postscript again**。Not the other way around。
 * 2. **P.S. delay 500ms send**（old project `postDelayed(…, 500)`，Comment「delay 500ms send」），
 *       Ensure that the original message is dropped into the database first。
 * 3. **Empty postscript or failure to send will not affect the original message.**。old project `sendNoteMessage` only
 *       `if (empty) return`，Failure means failure，The original message has been sent。
 *
 * ## Why do I need to clear it before forwarding? Ait / Reply to quote
 *
 * old project `clearAitAndReplyInfo` from `serverExtension` delete from `yxAitMsg` / `yxReplyMsg`。
 *
 * If it’s unclear，The forwarded copy will carry「@ someone」or「quoted a message」meta information，
 * There is no such person in the target conversation、There is no quoted message either.，Rendered as a bad reference block。
 *
 * ## Why do you need to check back? SDK message object
 *
 * `NIMessage` Yes**domain model**，Not held SDK object（Architecturally not allowed SDK type outflow）。
 * And `createForwardMessage` Must get it `V2NIMMessage`。
 * So use it first `messageClientId` Check back once。
 *
 * ## Why can’t we reuse the original message object?
 *
 * The original message is available `clientId` / `serverId`，If you send it again directly, it will be SDK treat as duplicate message。
 * Must use `V2NIMMessageCreator.createForwardMessage` make a copy。
 *
 * ## SDK hard constraints（sources jar Original text）
 *
 * > The forwarded message type cannot be：`NOTIFICATION`、`ROBOT`、`TIPS`、`AVCHAT`
 * > The forwarded message must be**Sent successfully**news
 */
class MessageForwardService(
    private val messageService: MessageService = MessageService(),
    private val multiForwardService: MultiForwardService = MultiForwardService(),
) {

    /**
     * Perform forwarding。
     *
     * Note：caller**No need to wait**Postscript finished——P.S. delay 500ms Only then，When this method returns
     * P.S. May still be on the way。This is consistent with the old project（Old projects are also asynchronous `postDelayed`）。
     *
     * @param message original news（domain model）
     * @param conversationIds target session，Can be multiple
     * @param postscript P.S.，Blank means no
     */
    suspend fun forward(
        message: NIMessage,
        conversationIds: List<String>,
        postscript: String,
        /** old project `MessageHelper.sendForwardMessage(..., showRead)`：Default true。*/
        showRead: Boolean = true,
    ): ForwardResult {
        if (conversationIds.isEmpty()) {
            return ForwardResult(0, 0, ForwardError.NO_TARGET)
        }
        if (message.revoked) {
            return ForwardResult(0, conversationIds.size, ForwardError.UNSUPPORTED_TYPE)
        }

        // Check back SDK news
        val sdkMessage = messageService.queryMessageByClientId(
            conversationId = message.conversationId,
            clientId = message.messageClientId,
        )
        if (sdkMessage == null) {
            NIMLog.w(TAG, "forward: sdk message not found clientId=${message.messageClientId}")
            return ForwardResult(0, conversationIds.size, ForwardError.MESSAGE_NOT_FOUND)
        }

        // Type / status check。If not verified createForwardMessage will return null，
        // Shown as「Forwarding fails silently」，Users only see a vague error。
        if (!canForward(sdkMessage)) {
            NIMLog.w(TAG, "forward: unsupported type=${sdkMessage.messageType}")
            return ForwardResult(0, conversationIds.size, ForwardError.UNSUPPORTED_TYPE)
        }

        var success = 0
        var failed = 0
        val pendingPostscripts = mutableListOf<String>()
        for (conversationId in conversationIds) {
            val forwarded = forwardMessageTo(sdkMessage, conversationId, showRead)
            if (forwarded) {
                success++
                // ⚠️ Align old projects sequentially：Post the postscript after sending the original message（Actual unification outside the loop 500ms Late onset），
                // The sending result does not affect the original message。
                pendingPostscripts += conversationId
            } else {
                // The original message was not sent out，You shouldn’t post a p.s.（Otherwise, the other party will only receive a sentence without beginning or end.）。
                // This is consistent with the old project：old project `sendNoteMessage` Follow closely within the same loop body
                // `forwardMessageImpl`，But `forwardMessageImpl` It is asynchronous and has no return value.，
                // So it's impossible to judge。We are synchronized here await，Just be able to judge**An extra layer of protection**——
                // This is the only active deviation，See instructions below。
                failed++
            }
        }

        if (pendingPostscripts.isNotEmpty()) {
            sendPostscript(postscript, pendingPostscripts, showRead)
        }
        NIMLog.d(TAG, "forward done success=$success failed=$failed")
        return ForwardResult(success, failed, null)
    }

    /**
     * Forward the original message to a single conversation。
     *
     * @return Whether sent successfully
     */
    private suspend fun forwardMessageTo(
        sdkMessage: V2NIMMessage,
        conversationId: String,
        showRead: Boolean = true,
    ): Boolean {
        val forwarded = V2NIMMessageCreator.createForwardMessage(sdkMessage)
        if (forwarded == null) {
            NIMLog.w(TAG, "forward: createForwardMessage null conv=$conversationId")
            return false
        }
        // Align old projects `clearAitAndReplyInfo`：clear @ and reply quotes
        clearAitAndReplyInfo(forwarded)
        return messageService.send(forwarded, conversationId, readReceiptEnabled = showRead) != null
    }

    /**
     * Send P.S.（text message）。
     *
     * Behavior Alignment Old Project `MessageHelper.sendNoteMessage`：
     * - Empty content is skipped directly
     * - **delay [POSTSCRIPT_DELAY_MS] send**，Let the original message be stored first
     * - failed**Just keep a log**，Does not affect the original message that has been sent
     */
    private suspend fun sendPostscript(
        postscript: String,
        conversationIds: List<String>,
        showRead: Boolean = true,
    ) {
        if (postscript.isBlank()) return
        delay(POSTSCRIPT_DELAY_MS)
        conversationIds.forEach { conversationId ->
            val text = V2NIMMessageCreator.createTextMessage(postscript)
            if (text == null) {
                NIMLog.w(TAG, "forward: createTextMessage null conv=$conversationId")
                return@forEach
            }
            val sent = messageService.send(text, conversationId, readReceiptEnabled = showRead) != null
            if (!sent) {
                // Align old projects：P.S. No retry on failure、Does not affect the original message，Just keep a log
                NIMLog.w(TAG, "forward: postscript failed conv=$conversationId")
            }
        }
    }

    /**
     * Multiple selection and forwarding one by one。
     *
     * Align old projects `MessageHelper.sendForwardMessages`：for each selected message、every goal
     * session call `V2NIMMessageCreator.createForwardMessage`，clean up extension Send later。
     * Audio message old projects will prompt and skip；Audio is also skipped here，Avoid voice messages being forwarded incorrectly。
     */
    suspend fun forwardMultiSingle(
        messages: List<NIMessage>,
        conversationIds: List<String>,
        postscript: String,
        /** old project `MessageHelper.sendForwardMessages(..., showRead)`：Default true。*/
        showRead: Boolean = true,
    ): ForwardResult {
        if (conversationIds.isEmpty()) return ForwardResult(0, 0, ForwardError.NO_TARGET)
        if (messages.isEmpty()) return ForwardResult(0, 0, ForwardError.NO_TARGET)
        var success = 0
        var failed = 0
        // Record whether at least one message was successfully sent for each target session；P.S. can only be sent to
        // The destination to which the original message was successfully delivered，Don’t send a meaningless message to a failed target.。
        val succeededConversations = linkedSetOf<String>()
        // old project `ChatMsgCache.getMessageList()` Is a reverse order cache，The loop traverses from the end forward, that is,
        // time forward（old -> new）；The list of new engineering areas has been sorted in reverse chronological order/The positive sequence is not fixed，Click here
        // createTime Sorting in ascending order is equivalent to forwarding the old project one by one.。
        messages.sortedBy { it.createTime }.forEach { message ->
            if (message.revoked) return@forEach
            if (message.content is Content.Audio) {
                failed += conversationIds.size
                return@forEach
            }
            val sdkMessage = messageService.queryMessageByClientId(message.conversationId, message.messageClientId)
            if (sdkMessage == null || !canForward(sdkMessage)) {
                failed += conversationIds.size
                return@forEach
            }
            conversationIds.forEach { conversationId ->
                if (forwardMessageTo(sdkMessage, conversationId, showRead)) {
                    success++
                    succeededConversations += conversationId
                } else {
                    failed++
                }
            }
        }
        if (succeededConversations.isNotEmpty()) {
            sendPostscript(postscript, succeededConversations.toList(), showRead)
        }
        return ForwardResult(success, failed, null)
    }

    /**
     * Multiple selection merge forwarding。
     *
     * Align old projects `MessageOperateUtils.sendMultiForwardMessage`：Upload the chat history first
     * File，again `V2NIMMessageCreator.createCustomMessage` generate type=101 Attachment message，
     * Finally send to each target；The postscript is still by [sendPostscript] delayed delivery。
     *
     * current chatcore Only messaging infrastructure is provided，Chat history file upload/Serialization via
     * [buildMergedMessage] callback injection，avoid UI The module directly depends on the old Java UI layer。
     */
    suspend fun forwardMultiMerge(
        messages: List<NIMessage>,
        conversationIds: List<String>,
        postscript: String,
        /** session display name（Merge and forward attachments sessionName）。*/
        conversationName: String,
        /** old project `MessageOperateUtils.sendMultiForwardMessage(..., showRead)`：Default true。*/
        showRead: Boolean = true,
        /** Generate merge forward custom message the text and attachment raw。*/
        previewContext: Context? = null,
        buildMergedMessage: suspend (List<V2NIMMessage>, List<NIMessage>) -> Pair<String, String>? = { sdkMessages, domainMessages ->
            buildMergedMessage(sdkMessages, domainMessages, conversationName, previewContext)
        },
    ): ForwardResult {
        if (conversationIds.isEmpty()) return ForwardResult(0, 0, ForwardError.NO_TARGET)
        if (messages.isEmpty()) return ForwardResult(0, 0, ForwardError.NO_TARGET)
        // old project `ChatMsgCache.getMessageList()` Is a reverse order cache，`sendMultiForwardMessage`
        // Pass the list directly to `createMultiForwardMsg`（Press session internally/Type filtering）。
        // The order of the list of new engineering areas is not fixed，Here, follow the same filtering rules after stabilizing in ascending order of time.。
        val mergeableMessages = messages.sortedBy { it.createTime }.filter { !it.revoked }
        val sdkMessages = mergeableMessages.mapNotNull { message ->
            messageService.queryMessageByClientId(message.conversationId, message.messageClientId)
        }.filter { canForward(it) }
        if (sdkMessages.isEmpty()) return ForwardResult(0, conversationIds.size, ForwardError.UNSUPPORTED_TYPE)
        // Align old projects `createForwardMessageListFileDetail`：Only keep messages from the same conversation as the first one
        // （old project「Not from the same session，Do not add」）。new project select It was the same conversation，
        // Keep the same rule here to avoid generating bad files when the caller passes in cross-session messages.。
        val sourceConversation = sdkMessages.first().conversationId
        val sameConversationSdk = sdkMessages.filter { it.conversationId == sourceConversation }
        val sameConversationDomain = mergeableMessages.filter { it.conversationId == sourceConversation }
        if (sameConversationSdk.isEmpty()) {
            return ForwardResult(0, conversationIds.size, ForwardError.UNSUPPORTED_TYPE)
        }
        val built = buildMergedMessage(sameConversationSdk, sameConversationDomain)
            ?: return ForwardResult(0, conversationIds.size, ForwardError.UNSUPPORTED_TYPE)
        val (text, attachment) = built
        var success = 0
        var failed = 0
        val succeededConversations = linkedSetOf<String>()
        conversationIds.forEach { conversationId ->
            val custom = V2NIMMessageCreator.createCustomMessage(text, attachment)
            if (custom != null && messageService.send(custom, conversationId, readReceiptEnabled = showRead) != null) {
                success++
                succeededConversations += conversationId
            } else {
                failed++
            }
        }
        if (succeededConversations.isNotEmpty()) {
            sendPostscript(postscript, succeededConversations.toList(), showRead)
        }
        return ForwardResult(success, failed, null)
    }

    /**
     * According to old project `MessageHelper.createMultiForwardMsg` Construct a default merge forward attachment。
     *
     * The online agreement is Custom type=101：
     * `header JSON + "\n" + per message V2NIMMessageConverter.messageSerialization`。
     *
     * Align old projects `MessageOperateUtils.sendMultiForwardMessage`：
     * 1. to every message serverExtension write `mergedMessageNickKey` / `mergedMessageAvatarKey`，
     *       and clear `yxAitMsg` / `yxReplyMsg`（Forwarding copies should not include @/Quote）；
     * 2. Serialized file content → upload NOS → take url；
     * 3. `md5 = md5(file)`；
     * 4. Restore original message serverExtension（Does not affect the original message）；
     * 5. Accessory strap url / md5 / depth（Nested depth = sub-message maximum depth + 1）。
     */
    private suspend fun buildMergedMessage(
        sdkMessages: List<V2NIMMessage>,
        domainMessages: List<NIMessage>,
        conversationName: String,
        previewContext: Context? = null,
    ): Pair<String, String>? {
        if (sdkMessages.isEmpty()) return null
        val sourceConversation = sdkMessages.first().conversationId ?: ""

        // 1. Write nickname/avatar + clear @/Reply（Save the original value first，Restore later）
        val originals = sdkMessages.map { it.serverExtension }
        sdkMessages.forEachIndexed { index, sdk ->
            val domain = domainMessages.getOrNull(index)
            writeMergeIdentity(sdk, domain)
            clearAitAndReplyInfo(sdk)
        }

        // 2. serialization（Align old projects buildBody：One line per entry）
        val serialized = sdkMessages.mapNotNull { sdk ->
            runCatching { V2NIMMessageConverter.messageSerialization(sdk) }.getOrNull()
                ?.takeIf { it.isNotBlank() }
        }

        // 3. Restore original message extension（Do not modify the original message）
        sdkMessages.forEachIndexed { index, sdk ->
            runCatching { sdk.serverExtension = originals.getOrNull(index) }
        }

        if (serialized.isEmpty()) return null
        val content = MultiForwardService.buildForwardFileContent(serialized)
        if (content.isBlank()) return null

        // 4. Upload the chat history file and get it url + md5（Align old projects writeLocalFileAndUploadNOS + EncryptUtils.md5）
        val upload = multiForwardService.uploadForwardFile(
            content = content,
            key = sdkMessages.first().messageClientId.orEmpty(),
        )
        if (upload == null) {
            NIMLog.w(TAG, "buildMergedMessage: upload forward file failed")
            return null
        }
        val (url, md5) = upload

        // Align old projects `MessageOperateUtils.sendMultiForwardMessage`：
        // message body text use `getMultiTransmitContent`（Text gets the main text，File/pictures/Video attachment name，
        // location taken address，Other options getMsgBrief）。
        val text = multiTransmitContent(domainMessages.firstOrNull(), previewContext)
        val abstracts = JSONArray()
        domainMessages.take(ABSTRACT_LIMIT).forEach { msg ->
            abstracts.put(
                JSONObject().apply {
                    put("senderNick", msg.senderName.ifBlank { msg.senderId })
                    put("content", forwardPreview(msg.content, previewContext))
                    put("userAccId", msg.senderId)
                },
            )
        }
        // depth：Get the largest sub-message when nested merge forwarding depth + 1（Old engineering fellow）
        val maxChildDepth = domainMessages.mapNotNull { msg ->
            (msg.content as? Content.ForwardedHistory)?.depth
        }.maxOrNull() ?: 0
        val data = JSONObject().apply {
            put("sessionId", sourceConversation)
            put("sessionName", conversationName)
            put("url", url)
            put("md5", md5)
            put("depth", maxChildDepth + 1)
            put("abstracts", abstracts)
        }
        val attachment = JSONObject().apply {
            put("type", 101)
            put("data", data)
        }.toString()
        return text to attachment
    }

    /**
     * For forwarding messages serverExtension Write the nickname for merge forwarding/avatar。
     *
     * Align old projects `MessageHelper.createMultiForwardMsg`：
     * - key Name and [MultiForwardService.KEY_MERGE_NICK] / [MultiForwardService.KEY_MERGE_AVATAR] consistent；
     * - Fallback when nickname is empty senderId，The avatar is an empty string。
     */
    private fun writeMergeIdentity(sdk: V2NIMMessage, domain: NIMessage?) {
        val extension = sdk.serverExtension
        val json = if (extension.isNullOrBlank()) {
            JSONObject()
        } else {
            runCatching { JSONObject(extension) }.getOrNull() ?: JSONObject()
        }
        val nick = domain?.senderName?.takeIf { it.isNotBlank() }
            ?: sdk.senderId.orEmpty()
        val avatar = domain?.senderAvatar.orEmpty()
        json.put(MultiForwardService.KEY_MERGE_NICK, nick)
        json.put(MultiForwardService.KEY_MERGE_AVATAR, avatar)
        sdk.serverExtension = json.toString()
    }

    /**
     * Align old projects `MessageHelper.getMultiTransmitContent`：
     * Merge and forward message body text Also follow「Get the display text of the first message first」：
     * File/pictures/Video attachment name，Text gets the main text，location taken address，Other options msgBrief。
     *
     * new project `Content.File` There is a file name；pictures/The video is not alone name Field，According to the old project attachment
     * `getName()`（The new engineering model does not retain this field）downgrade to type placeholder，Get text from text message。
     */
    private fun multiTransmitContent(message: NIMessage?, context: Context? = null): String {
        val content = message?.content ?: return ""
        return when (content) {
            is Content.Text -> content.text
            is Content.File -> content.name
            is Content.Image -> previewText(R.string.forward_preview_image, context)
            is Content.Video -> previewText(R.string.forward_preview_video, context)
            is Content.Audio -> previewText(R.string.forward_preview_audio, context)
            is Content.ForwardedHistory -> previewText(R.string.forward_preview_forwarded_history, context)
            // old project `getMultiTransmitContent`：location message fetch `attachment.address`
            is Content.Location -> content.address
            else -> forwardPreview(content, context)
        }
    }

    private fun forwardPreview(content: Content, context: Context? = null): String = when (content) {
        is Content.Text -> content.text
        is Content.Image -> previewText(R.string.forward_preview_image, context)
        is Content.Audio -> previewText(R.string.forward_preview_audio, context)
        is Content.Video -> previewText(R.string.forward_preview_video, context)
        is Content.File -> previewText(R.string.forward_preview_file, context)
        is Content.ForwardedHistory -> previewText(R.string.forward_preview_forwarded_history, context)
        is Content.Location -> previewText(R.string.forward_preview_location, context)
        else -> previewText(R.string.forward_preview_other, context)
    }

    /**
     * Preview five-language resources for occupying places。
     *
     * Only single test/No host（[context] for null）Returns an empty string，Tell the truth without writing in Chinese——
     * If you tell the truth in Chinese, you will be punished「Hardcoded Chinese」Standard inspection determined to be in violation。
     */
    private fun previewText(resId: Int, context: Context?): String =
        context?.getString(resId).orEmpty()

    /**
     * Clear the message @ quote with reply。
     *
     * Align old projects `MessageHelper.clearAitAndReplyInfo`（:988）——
     * from `serverExtension` of JSON delete from `yxAitMsg` / `yxReplyMsg` two key。
     *
     * Just move `serverExtension`，Don't touch `localExtension`：
     * Only old projects are processed `getServerExtension()`，Local expansion does not affect the rendering of the other party。
     *
     * @param message Messages to be cleaned（Modify in place）
     */
    private fun clearAitAndReplyInfo(message: V2NIMMessage) {
        val extension = message.serverExtension
        if (extension.isNullOrBlank()) return
        // Extension is not legal JSON Leave it as is：Would rather go with a quote，Don't throw away the entire extension either
        val json = runCatching { JSONObject(extension) }.getOrNull() ?: return
        val removed = json.remove(EXTENSION_KEY_REPLY) != null
        val removedAit = json.remove(EXTENSION_KEY_AIT) != null
        if (removed || removedAit) {
            message.serverExtension = json.toString()
            NIMLog.d(TAG, "clearAitAndReplyInfo: reply=$removed ait=$removedAit")
        }
    }

    /**
     * Can this message be forwarded?。
     *
     * supply UI at point「forward」judge in advance，Avoid going through the entire process and then failing。
     */
    fun canForward(sdkMessage: V2NIMMessage): Boolean {
        // 「Sent successfully」use sendingState Judgment（Align new projects `MessageMapper.mapStatus` with
        // old project `ChatMessageBean.hasErrorCode` of `SENDING_STATE_SUCCEEDED`）：
        // ⚠️ Used `messageStatus.errorCode == 0` Judgment successful——this is wrong。In the old project
        // `getErrorCode() != 200` It means there is an error，success message errorCode Yes 200（No 0），
        // As a result, all forwardable messages are misjudged as「Forwarding is not supported」，Performance is「Click to send cannot be sent」。
        val success =
            sdkMessage.sendingState == V2NIMMessageSendingState.V2NIM_MESSAGE_SENDING_STATE_SUCCEEDED
        if (!success) return false
        return sdkMessage.messageType !in UNSUPPORTED_TYPES
    }

    private companion object {
        const val TAG = "ForwardService"

        /**
         * P.S. delay。
         *
         * old project `MessageHelper.sendNoteMessage` inside `postDelayed(…, 500)`，
         * Comments indicate「delay 500ms send」。Take the same value（See the comments for the reason：
         * Let the forwarded messages sent first be dropped into the database first.，Avoid two messages out of order）。
         */
        const val POSTSCRIPT_DELAY_MS = 500L

        /** Maximum number of merged and forwarded summaries，Align old projects `CHAT_FORWARD_ABSTRACTS_LIMIT = 3`。*/
        const val ABSTRACT_LIMIT = 3

        /** Reply to quote in `serverExtension` inside key（old project `ChatKitUIConstant`）*/
        const val EXTENSION_KEY_REPLY = "yxReplyMsg"

        /** @ information in `serverExtension` inside key（old project `ChatKitUIConstant`）*/
        const val EXTENSION_KEY_AIT = "yxAitMsg"

        /**
         * SDK Make it clear that forwarding types are not supported。
         *
         * Original document：「The forwarded message type cannot be：NOTIFICATION / ROBOT / TIP / AVCHAT」
         */
        val UNSUPPORTED_TYPES = setOf(
            V2NIMMessageType.V2NIM_MESSAGE_TYPE_NOTIFICATION,
            V2NIMMessageType.V2NIM_MESSAGE_TYPE_ROBOT,
            V2NIMMessageType.V2NIM_MESSAGE_TYPE_TIPS,
            V2NIMMessageType.V2NIM_MESSAGE_TYPE_AVCHAT,
        )
    }
}

/** Overall reason for forwarding failure。*/
enum class ForwardError {
    /** No target session*/
    NO_TARGET,

    /** Can't find back SDK news（may have been deleted）*/
    MESSAGE_NOT_FOUND,

    /** Message type does not support forwarding*/
    UNSUPPORTED_TYPE,
}

/**
 * Forward results。
 *
 * @param successCount Number of successful sessions
 * @param failedCount Number of failed sessions
 * @param error overall failure reason；null Indicates that it has been implemented step by step（May partially fail）
 */
data class ForwardResult(
    val successCount: Int,
    val failedCount: Int,
    val error: ForwardError?,
) {
    val allSuccess: Boolean get() = error == null && failedCount == 0 && successCount > 0
}
