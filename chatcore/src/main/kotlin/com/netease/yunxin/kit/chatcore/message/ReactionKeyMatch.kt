package com.netease.yunxin.kit.chatcore.message

/**
 * **key matching rules** for expression query results (pure function, single testable).
 *
 * ## Why extract it separately?
 *
 * SDK's `getQuickCommentList` returns `Map<String, List<Comment>>`,
 * But **key may be clientId or serverId** in different versions/implementations.
 * (Original comments from the old project `ChatBaseViewModel.findQuickComments`:
 * "The keys of the Map returned by the SDK may use the message client ID or server ID in different implementation versions").
 *
 * Previously, the new project only wrote `map[serverId]` → Once the SDK uses clientId as the key,
 * **Can never get emoticons** (shown as "all emoticons disappear after restarting the APP").
 *
 * Here, the candidate order of "first clientId, then serverId" is solidified into testable logic.
 */
internal object ReactionKeyMatch {

    /**
     * Take the value of the first hit in key order.
     *
     * Sequence: clientId → serverId (consistent with the old project)
     *
     * @return null means that neither key is hit (the caller will use refer again)
     */
    fun <T> byKeys(
        map: Map<String, T>,
        clientId: String,
        serverId: String,
    ): T? {
        if (clientId.isNotBlank()) map[clientId]?.let { return it }
        if (serverId.isNotBlank()) map[serverId]?.let { return it }
        return null
    }
}
