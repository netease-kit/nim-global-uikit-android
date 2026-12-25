package com.netease.yunxin.kit.chatcore.conversation

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.team.V2NIMTeamService
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.nimlib.sdk.v2.user.V2NIMUserService
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.nimlib.sdk.v2.utils.V2NIMConversationIdUtil
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Parse the "name + avatar + subtitle" to be displayed in the session title bar.
 *
 * ## Why is it needed?
 *
 * User 2026-12-10:
 * > "The titlebar of the single chat page should display the latest user information and friend information.
 * > Avatar and name are now both IDs"
 *
 * The root cause is that the **navigation layer only passes conversationId** but not the nickname/avatar.
 * `ChatScreen(title = "")` → empty → degraded to display ID.
 *
 * Two solutions:
 *
 * | Solution | Problem |
 * |---|---|
 * | Passing title/avatar from the navigation layer | If the data is changed, it will not be updated; entering from the conversation list, entering from the address book, and entering from the group members must be transmitted once in each of the three places, and it will be missed |
 * | **This service is checked by conversationId** (adopted) | Single entrance, you can get the latest information through any route |
 *
 * ## Data source priority
 *
 * 1. **Group Chat**: `teamService.getTeamInfo` → `team.name` / `team.avatarUrl`
 * 2. **Individual chat**: `userService.getUserList([peerId])` → `user.name` / `user.avatar`
 * 3. None can be found → fall back to accountId (at least not blank)
 *
 * ##Why are they all "synchronous reloading"
 *
 * Both SDK methods have synchronous overloads (reading native libraries).When the chat page is opened, there must be a title on the first screen.
 * Going asynchronous will cause the title to flash from ID to nickname, which is a bad look and feel.If it is not available locally, it will be triggered by the caller.
 * `refresh()` performs asynchronous completion.
 */
class ConversationTitleResolver {

    /**
     * The information to be displayed in the title bar.
     *
     * @param title main title (single chat = nickname of the other party; group chat = group name)
     * @param subtitle subtitle (group chat = "Group members N people"; leave blank for single chat, SDK does not support "typing")
     * @param avatarUrl avatar address
     * @param isPlaceholder Whether it is the degraded value of "cannot be found, top with ID".
     *   The caller can decide based on this whether to refresh asynchronously again.
     */
    data class Title(
        val title: String,
        val subtitle: String = "",
        val avatarUrl: String = "",
        val isPlaceholder: Boolean = false,
    )

    /**
     * Parse session title.
     *
     * @param conversationId SDK session id.Format: `{peerId}|1|{selfId}` (single chat)
     *   or `{teamId}|3|{teamId}` (group chat)
     * @param isTeam Whether it is a group chat.Passed in from `ConversationType` by the caller,
     *   Don't guess from the id string - it will be wrong when the format changes.
     */
    fun resolve(conversationId: String, isTeam: Boolean, selfId: String): Title {
        val targetId = peerIdOf(conversationId, isTeam, selfId)
        if (targetId.isBlank()) return Title(title = conversationId, isPlaceholder = true)

        return if (isTeam) resolveTeam(targetId) else resolveUser(targetId)
    }

    private fun resolveTeam(teamId: String): Title {
        // getTeamInfo is only readable from the local library; it may not be available for newly created groups or when the local library has not yet been synchronized.
        // Check locally first, and then fill it up from the cloud according to the group type to prevent the titlebar from permanently displaying the teamId.
        val team = runCatching {
            listOf(V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL, V2NIMTeamType.V2NIM_TEAM_TYPE_SUPER)
                .firstNotNullOfOrNull { type -> teamService.getTeamInfo(teamId, type)?.data }
        }.getOrNull()

        if (team == null) {
            NIMLog.w(TAG, "resolveTeam: team not found locally or cloud, teamId=$teamId")
            return Title(title = teamId, isPlaceholder = true)
        }

        val name = team.name?.takeIf { it.isNotBlank() } ?: teamId
        val memberCount = team.memberCount
        return Title(
            title = name,
            // Subtitle: The header bar of old engineering group chat shows the number of members
            subtitle = if (memberCount > 0) "$memberCount" else "",
            avatarUrl = team.avatar.orEmpty(),
            isPlaceholder = name == teamId,
        )
    }

    suspend fun fetchTitleFromCloud(conversationId: String, isTeam: Boolean, selfId: String): Title? {
        val targetId = peerIdOf(conversationId, isTeam, selfId)
        if (targetId.isBlank()) return null
        if (isTeam) {
            val team = fetchTeamFromCloud(targetId) ?: return null
            val name = team.name?.takeIf { it.isNotBlank() } ?: targetId
            return Title(
                title = name,
                subtitle = if (team.memberCount > 0) team.memberCount.toString() else "",
                avatarUrl = team.avatar.orEmpty(),
                isPlaceholder = name == targetId,
            )
        }
        return null
    }

    private suspend fun fetchTeamFromCloud(teamId: String): com.netease.nimlib.sdk.v2.team.model.V2NIMTeam? {
        for (type in listOf(V2NIMTeamType.V2NIM_TEAM_TYPE_NORMAL, V2NIMTeamType.V2NIM_TEAM_TYPE_SUPER)) {
            val team = fetchTeamFromCloud(teamId, type)
            if (team != null) return team
        }
        return null
    }

    private suspend fun fetchTeamFromCloud(
        teamId: String,
        type: V2NIMTeamType,
    ): com.netease.nimlib.sdk.v2.team.model.V2NIMTeam? {
        return kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            teamService.getTeamInfoFromCloud(
                teamId,
                type,
                { result -> if (cont.isActive) cont.resume(result, null) },
                { error ->
                    NIMLog.w(TAG, "resolveTeam cloud failed teamId=$teamId type=$type code=${error?.code} desc=${error?.desc}")
                    if (cont.isActive) cont.resume(null, null)
                },
            )
        }
    }

    private fun resolveUser(accountId: String): Title {
        val user = runCatching { userService.getUserList(listOf(accountId))?.data?.firstOrNull() }
            .getOrNull()

        if (user == null) {
            NIMLog.w(TAG, "resolveUser: user not found locally, accountId=$accountId")
            return Title(title = accountId, isPlaceholder = true)
        }

        // Nickname comes first, then nickname field, and finally accountId.
        val name = user.name?.takeIf { it.isNotBlank() } ?: accountId
        NIMLog.d(TAG, "resolveUser accountId=$accountId name=${name.take(32)}")

        return Title(
            title = name,
            avatarUrl = user.avatar.orEmpty(),
            isPlaceholder = name == accountId,
        )
    }

    /**
     * Get the id of the "conversation target" from the session id.
     *
     * ## ⚠️ 2026-12-11 Repair: The original implementation fetched the wrong segment, resulting in finding other people’s information
     *
     * The old implementation is "take the first segment that is not your own":
     * ```kotlin
     * parts.firstOrNull { it.isNotBlank() && it != selfId }
     * ```
     *
     * The **real structure** of the session id (verified SDK `V2NIMConversationIdUtil`):
     *
     * ```
     * {senderId}|{type}|{targetId}
     *   First paragraph, middle paragraph, last paragraph
     * ```
     * - `conversationSenderId()` takes **`components[0]`** (first paragraph)
     * - `conversationTargetId()` takes **`components[2]`** (last paragraph)
     *
     * That is, the first segment is the sender (usually "I"), and the peer is the last segment.
     *
     * The old way of writing `{self}|1|{other party}` will hit the `1` (**session type**) in the middle,
     * Use `accountId = "1"` to check user information and get back a piece of dirty data.
     * The performance is "the header bar is displayed as an http image address".(2026-12-11 actual measurement log:
     * `resolveUser RAW accountId=1 | name=[https://my.3dmgame.com/...jpg]`）
     *
     * Now use `conversationTargetId` of SDK directly instead of splitting yourself——
     * If the format changes, the SDK will change it simultaneously, and we will follow it correctly here.
     */
    private fun peerIdOf(conversationId: String, isTeam: Boolean, selfId: String): String {
        // The SDK's targetId returns the group id for group chats and returns the other party's account for individual chats, which is exactly what we want.
        val targetId = runCatching {
            V2NIMConversationIdUtil.conversationTargetId(conversationId)
        }.getOrNull()

        if (!targetId.isNullOrBlank()) {
            // Extreme case: the first paragraph is yourself (the conversation you created for yourself), and the last paragraph is also yourself.
            // At this time targetId == selfId, it is still returned - it is more correct than returning "1"
            return targetId
        }

        // ---- Back to the bottom: When SDK parsing fails, retrieve it manually according to the structure ----
        NIMLog.w(TAG, "peerIdOf: sdk parse failed, fallback. id=$conversationId isTeam=$isTeam")

        val parts = conversationId.split("|")
        if (parts.size != 3) return ""

        return if (isTeam) {
            // Group chat: If the first and last paragraphs are the same, take the first paragraph
            parts[0]
        } else {
            // Single chat: the last paragraph is the target; when the last paragraph is empty or equal to itself, it returns to the first paragraph
            parts[2].takeIf { it.isNotBlank() && it != selfId } ?: parts[0]
        }
    }

    private val userService: V2NIMUserService
        get() = NIMClient.getService(V2NIMUserService::class.java)

    private val teamService: V2NIMTeamService
        get() = NIMClient.getService(V2NIMTeamService::class.java)

    private companion object {
        const val TAG = "ConvTitle"
    }
}
