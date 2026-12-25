package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.message.V2NIMMessage
import com.netease.nimlib.sdk.v2.message.V2NIMMessageService
import com.netease.nimlib.sdk.v2.message.enums.V2NIMMessageType
import com.netease.nimlib.sdk.v2.message.enums.V2NIMSearchDirection
import com.netease.nimlib.sdk.v2.message.enums.V2NIMSearchStrategy
import com.netease.nimlib.sdk.v2.message.params.V2NIMMessageSearchExParams
import com.netease.nimlib.sdk.v2.message.result.V2NIMMessageSearchResult
import com.netease.yunxin.kit.chatcore.sdk.NIMUserService
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** Fixed using the current session message search service in the cloud and aligning with the old project ChatSearchViewModel. */
class MessageSearchService {
    private val service: V2NIMMessageService
        get() = NIMClient.getService(V2NIMMessageService::class.java)

    suspend fun search(query: MessageSearchQuery): Result<MessageSearchPage> {
        val conversationId = query.conversationId.trim()
        if (conversationId.isBlank()) return Result.failure(IllegalArgumentException("conversationId is blank"))
        if (query.limit <= 0) return Result.failure(IllegalArgumentException("limit must be positive"))
        if (query.type == MessageSearchType.TEXT && query.keyword.trim().isBlank()) {
            return Result.success(MessageSearchPage(emptyList(), null))
        }

        val builder = V2NIMMessageSearchExParams.V2NIMMessageSearchExParamsBuilder.builder()
            .withConversationId(conversationId)
            .withSearchDirection(V2NIMSearchDirection.V2NIM_SEARCH_DIRECTION_BACKWARD)
            .withMessageTypes(messageTypes(query.type))
            .withSearchStrategy(V2NIMSearchStrategy.V2NIM_SEARCH_STRATEGY_FTS)
            .withLimit(query.limit)
            .withPageToken(query.pageToken)
        val keyword = query.keyword.trim()
        if (keyword.isNotBlank()) builder.withKeywordList(listOf(keyword))

        val result = withTimeoutOrNull(SEARCH_TIMEOUT_MS) {
            suspendCancellableCoroutine<Result<V2NIMMessageSearchResult?>> { continuation ->
                service.searchCloudMessagesEx(
                    builder.build(),
                    object : V2NIMSuccessCallback<V2NIMMessageSearchResult> {
                        override fun onSuccess(data: V2NIMMessageSearchResult?) {
                            if (continuation.isActive) continuation.resume(Result.success(data))
                        }
                    },
                    object : V2NIMFailureCallback {
                        override fun onFailure(error: V2NIMError?) {
                            if (continuation.isActive) {
                                continuation.resume(Result.failure(SearchException(error?.code ?: -1, error?.desc.orEmpty())))
                            }
                        }
                    },
                )
            }
        } ?: Result.failure(SearchException(-1, "search timeout"))

        return result.map { raw ->
            val messages = raw?.items.orEmpty()
                .flatMap { it.messages.orEmpty() }
                .map(::mapMessage)
                .filterNot { it.isRevoked }
            MessageSearchPage(resolveSenders(messages), raw?.nextPageToken)
        }
    }

    /**
     * Search results and chat pages must use the same set of sender resolution rules: group nicknames take precedence over user nicknames.
     * Fallback account on miss.The search results of old projects are also displayed after being parsed by ChatUserCache.
     * The senderId of the SDK cannot be directly used as the UI name.
     */
    private suspend fun resolveSenders(messages: List<NIMessage>): List<NIMessage> {
        if (messages.isEmpty()) return messages
        val first = messages.first()
        val teamId = SenderResolver.teamIdOf(first.conversationId, first.conversationType)
        val names = SenderResolver.resolveAsync(messages.map { it.senderId }, teamId)
        return messages.map { message ->
            val name = names[message.senderId].orEmpty()
            if (name.isBlank() && message.senderName == message.senderId) {
                message
            } else {
                message.copy(senderName = name.ifBlank { message.senderName })
            }
        }
    }

    private fun messageTypes(type: MessageSearchType): List<V2NIMMessageType> = when (type) {
        MessageSearchType.TEXT -> listOf(V2NIMMessageType.V2NIM_MESSAGE_TYPE_TEXT)
        MessageSearchType.FILE -> listOf(V2NIMMessageType.V2NIM_MESSAGE_TYPE_FILE)
        MessageSearchType.MEDIA -> listOf(
            V2NIMMessageType.V2NIM_MESSAGE_TYPE_IMAGE,
            V2NIMMessageType.V2NIM_MESSAGE_TYPE_VIDEO,
        )
    }

    private fun mapMessage(raw: V2NIMMessage): NIMessage {
        val sender = raw.senderId.orEmpty()
        val type = MessageMapper.mapConversationType(raw.conversationType)
        return MessageMapper.map(
            raw = raw,
            selfAccountId = NIMUserService.currentAccountId().orEmpty(),
            conversationType = type,
            sender = MessageMapper.SenderInfo(sender, sender, ""),
        )
    }

    class SearchException(val code: Int, override val message: String) : Exception(message)

    private companion object {
        const val SEARCH_TIMEOUT_MS = 15_000L
    }
}
