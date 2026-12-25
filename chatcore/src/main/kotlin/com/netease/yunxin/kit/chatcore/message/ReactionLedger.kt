package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.v2.message.V2NIMMessageQuickComment

/**
 * Quick comment's original message quote.
 *
 * This is the minimum key for the protocol ledger, not the UI aggregation model.Any known/unknown projection must start from
 * [RawReactionContribution] is derived and cannot only save wireId or number of people.
 */
data class ReactionMessageRefer(
    val clientId: String,
    val serverId: String = "",
)

/**
 * An original quick comment contribution returned by the server.
 *
 * Normal text Unicode does not go through this model; only Quick Comment Protocol records enter the ledger.
 */
data class RawReactionContribution(
    val messageRefer: ReactionMessageRefer,
    val operatorId: String,
    val rawIndex: Long,
    val serverExtension: String?,
    val createTime: Long,
    val accountId: String,
    val visitId: String,
    val queryGeneration: Long,
) {
    val rawKey: RawReactionKey
        get() = RawReactionKey(messageRefer, operatorId, rawIndex)
}

data class RawReactionKey(
    val messageRefer: ReactionMessageRefer,
    val operatorId: String,
    val rawIndex: Long,
)

sealed interface ReactionResolution {
    data class Known(
        val entry: UnicodeEmojiCatalog.Entry,
        val raw: RawReactionContribution,
    ) : ReactionResolution

    /**
     * Unknown shortcut comments must retain their original identity and cannot guess Unicode based on numbers or image appearance.
     */
    data class Unknown(
        val raw: RawReactionContribution,
        val reason: UnknownReason,
    ) : ReactionResolution
}

enum class UnknownReason {
    UNKNOWN_EXTENSION,
    UNKNOWN_WIRE_ID,
}

enum class ReactionLedgerStatus {
    UNLOADED,
    LOADING,
    READY_COMPLETE,
    FAILED,
    STALE,
}

/**
 * It is only responsible for parsing the raw records of quick comments into known/unknown, and is not responsible for displaying ordinary text.
 */
object ReactionResolver {
    fun fromSdk(
        comment: V2NIMMessageQuickComment,
        accountId: String,
        visitId: String,
        queryGeneration: Long,
    ): RawReactionContribution? {
        val refer = comment.messageRefer ?: return null
        val operatorId = comment.operatorId?.takeIf { it.isNotBlank() } ?: return null
        return RawReactionContribution(
            messageRefer = ReactionMessageRefer(
                clientId = refer.messageClientId.orEmpty(),
                serverId = refer.messageServerId.orEmpty(),
            ),
            operatorId = operatorId,
            rawIndex = comment.index,
            serverExtension = comment.serverExtension,
            createTime = comment.createTime,
            accountId = accountId,
            visitId = visitId,
            queryGeneration = queryGeneration,
        )
    }

    fun resolve(raw: RawReactionContribution): ReactionResolution {
        if (raw.serverExtension == null || raw.serverExtension.isNotEmpty()) {
            return ReactionResolution.Unknown(raw, UnknownReason.UNKNOWN_EXTENSION)
        }
        val entry = UnicodeEmojiCatalog.byWireId(raw.rawIndex)
            ?: return ReactionResolution.Unknown(raw, UnknownReason.UNKNOWN_WIRE_ID)
        return ReactionResolution.Known(entry, raw)
    }
}

/**
 * Derive the UI projection from the original ledger.
 *
 * known deduplication according to canonicalKey + operatorId, but retain all raw alias under the same semantics;
 * unknown is conservatively grouped by rawIndex + extension and will never be merged with known.
 */
data class KnownReactionProjection(
    val entry: UnicodeEmojiCatalog.Entry,
    val operators: Set<String>,
    val contributions: List<RawReactionContribution>,
)

data class UnknownReactionProjection(
    val rawIndex: Long,
    val serverExtension: String?,
    val operators: Set<String>,
    val contributions: List<RawReactionContribution>,
)

data class ReactionLedgerProjection(
    val known: List<KnownReactionProjection>,
    val unknown: List<UnknownReactionProjection>,
)

object ReactionLedgerProjector {
    fun project(contributions: List<RawReactionContribution>): ReactionLedgerProjection {
        val known = linkedMapOf<String, MutableList<ReactionResolution.Known>>()
        val unknown = linkedMapOf<Pair<Long, String?>, MutableList<ReactionResolution.Unknown>>()

        contributions
            .asSequence()
            .filter { it.operatorId.isNotBlank() }
            .distinctBy { it.rawKey }
            .sortedWith(compareBy({ it.createTime }, { it.operatorId }, { it.rawIndex }))
            .map(ReactionResolver::resolve)
            .forEach { resolution ->
                when (resolution) {
                    is ReactionResolution.Known -> {
                        val key = resolution.entry.canonicalKey
                        known.getOrPut(key) { mutableListOf() }.add(resolution)
                    }
                    is ReactionResolution.Unknown -> {
                        val key = resolution.raw.rawIndex to resolution.raw.serverExtension
                        unknown.getOrPut(key) { mutableListOf() }.add(resolution)
                    }
                }
            }

        return ReactionLedgerProjection(
            known = known.values.map { group ->
                val first = group.first()
                KnownReactionProjection(
                    entry = first.entry,
                    operators = group.map { it.raw.operatorId }.toSet(),
                    contributions = group.map { it.raw },
                )
            },
            unknown = unknown.values.map { group ->
                val first = group.first().raw
                UnknownReactionProjection(
                    rawIndex = first.rawIndex,
                    serverExtension = first.serverExtension,
                    operators = group.map { it.raw.operatorId }.toSet(),
                    contributions = group.map { it.raw },
                )
            },
        )
    }
}
