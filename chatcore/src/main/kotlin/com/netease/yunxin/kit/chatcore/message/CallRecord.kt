package com.netease.yunxin.kit.chatcore.message

/**
 * `attachment.raw` parsing of call records (RTC call records).
 *
 * ## Why not use SDK’s `V2NIMMessageCallAttachment`
 *
 * The real online bill message is not the CALL type of the SDK, but a custom message.
 * Business data is placed in JSON in `attachment.raw`:
 *
 * ```json
 * {
 *   "type": 1, // 1 = audio call, 2 = video call
 *   "status": 1, // 1 completed / 2 canceled / 3 rejected / 4 timed out / 5 busy
 *   "durations": [{"accid": "a", "duration": 30}] // One for each participant, in seconds
 * }
 * ```
 *
 * This is how the old project `NERTCCallAttachment` is parsed (read `type`/`status`/`durations`),
 * Don't touch `V2NIMMessageCallAttachment` at all.
 *
 * Before the new project, only `att is V2NIMMessageCallAttachment` was judged, which will never be true for the real bill.
 * → All fall to `Content.Unsupported("CALL(no attachment)")`.
 *
 * ## Why handwriting parsing instead of `org.json`
 *
 * `org.json` is an Android platform class, which is an empty implementation in **JVM single test** (returns null/throws an exception).
 * It can't be tested in a single test at all, and this logic is exactly the key path of "if it is wrong, the entire type of message will not be displayed".
 *
 * ## Fault-tolerant design (pits that have been stepped on)
 *
 * 1. **Field order is irrelevant**: `durations` may be ranked before `type` in the real CDR.
 *    You cannot "scan only before the first `[`".
 * 2. **Escape compatible**: `raw` is occasionally a twice-encoded string (`"{\"type\":1}"`),
 *    You need to remove the outer quotes and restore the escaping first.
 * 3. **`type` will not be recognized if it is missing**: avoid accidentally damaging other custom messages.
 */
object CallRecord {

    /** call type */
    enum class Kind { AUDIO, VIDEO, UNKNOWN }

    /** Call result */
    enum class Status { COMPLETE, CANCELED, REJECTED, TIMEOUT, BUSY, UNKNOWN }

    /**
     * Parse the results.
     *
     * @param kind audio / video
     * @param status call result
     * @param durationMs call duration (take the longest one in durations)
     */
    data class Info(
        val kind: Kind,
        val status: Status,
        val durationMs: Long,
    )

    /**
     * Constructed from the SDK's strongly typed attachment (**preferred path**).
     *
     * `V2NIMMessageCallAttachment` has parsed the raw, just read the getter directly:
     * ```java
     * int getType(); // 1 audio / 2 video
     * int getStatus(); // 1 completed / 2 canceled / 3 rejected / 4 timed out / 5 busy
     * List<V2NIMMessageCallDuration> getDurations(); // Each item {accountId, duration(seconds)}
     * ```
     *
     * ## ⚠️ The new project only read `durations` before
     *
     * Consequences of missing `type` and `status`: `kind` / `status` are always UNKNOWN,
     * If the UI cannot get the type, it will not display the icon, and it cannot match any status copy.
     * → The user only sees a lone `[Call]`.**This is the root cause of "just display [Call]".**
     *
     * @param type attachment.getType()
     * @param status attachment.getStatus()
     * @param durations Each item is (accountId, seconds); take the maximum value as the call duration
     */
    fun fromAttachment(
        type: Int,
        status: Int,
        durations: List<Pair<String, Int>>?,
    ): Info {
        val kind = when (type) {
            1 -> Kind.AUDIO
            2 -> Kind.VIDEO
            else -> Kind.UNKNOWN
        }
        val st = statusOf(status)
        // The duration of both parties is usually the same; when disconnected and reconnected, only part of the duration of one side may be lost. Taking the maximum value is more stable.
        val maxSec = durations?.maxOfOrNull { it.second } ?: 0
        return Info(kind = kind, status = st, durationMs = maxSec * 1000L)
    }

    /** status value → enumeration (shared by both paths to avoid duplication of when) */
    private fun statusOf(status: Int): Status = when (status) {
        1 -> Status.COMPLETE
        2 -> Status.CANCELED
        3 -> Status.REJECTED
        4 -> Status.TIMEOUT
        5 -> Status.BUSY
        else -> Status.UNKNOWN
    }

    /**
     * Parse bill from raw JSON.
     *
     * @return null means this is not a CDR (`type` field is missing or parsing failed)
     */
    fun parse(raw: String?): Info? {
        if (raw.isNullOrBlank()) return null
        val json = unescape(raw)
        // `type` is a required field of the call record: without it, it is not a call record.
        // You can't just rely on "the message is a custom type" to guess, otherwise ordinary custom messages will be accidentally damaged.
        val type = intField(json, "type") ?: return null
        // ⚠️ 2026-12-16 Online problem: The merged and forwarded message type=101 was misjudged as a bill.
        //
        // Previously, I only looked at "whether there is a type" and customized messages (chat history 101,
        // Rich text 102...) As long as there is type, it returns non-null → mapCustom takes the single branch first
        // Return Content.Call in advance → never arrives ForwardedHistoryRecord.parse
        // → The interface displays "chat history" content by text.
        //
        // There are only two types of call notes: 1 audio and 2 video (old project NERTCCallAttachment).
        // All other types are not CDRs, and null will be returned to subsequent parsers.
        if (type != 1 && type != 2) return null
        val status = intField(json, "status") ?: 0

        val kind = when (type) {
            1 -> Kind.AUDIO
            2 -> Kind.VIDEO
            else -> Kind.UNKNOWN
        }
        val st = statusOf(status)

        return Info(kind = kind, status = st, durationMs = maxDurationSeconds(json) * 1000L)
    }

    /**
     * Remove possible secondary encoding wrappers.
     *
     * There are two forms in actual measurement:
     * - `{"type":1,...}` (normal)
     * - `"{\"type\":1,...}"` (re-encoded as a string)
     */
    private fun unescape(raw: String): String {
        var s = raw.trim()
        // The outer layer is surrounded by quotation marks → remove the first and last quotation marks
        if (s.length > 1 && s.first() == '"' && s.last() == '"') {
            s = s.substring(1, s.length - 1)
        }
        // Anti-escape common sequences.These are the only ones that will appear in JSON, which are enough.
        return s.replace("\\\"", "\"").replace("\\\\", "\\")
    }

    /**
     * Get the value of an integer field in JSON.
     *
     * ⚠️ You cannot "scan only before the first `[`": `durations` may be ranked in the real call list
     * `type`/`status` front (field order is determined by the accessing party implementation).
     * Here, we search in the entire JSON and rely on exact pattern matching of "field name + `:` + number";
     * The field names in the array are `duration` (singular) and `accid`, which will not collide with the top level.
     */
    private fun intField(raw: String, name: String): Int? {
        val regex = Regex(""""$name"\s*:\s*(-?\d+)""")
        return regex.find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    /**
     * Get the largest `duration` (seconds) among `durations`.
     *
     * The old project traverses `durationList`; here the maximum value is taken instead of the first one:
     * The duration of both parties is usually the same, but when disconnected and reconnected, only part of the duration of one side may be lost.
     */
    private fun maxDurationSeconds(raw: String): Long {
        val arrStart = raw.indexOf("[")
        if (arrStart < 0) return 0L
        val arr = raw.substring(arrStart)
        val regex = Regex(""""duration"\s*:\s*(\d+)""")
        return regex.findAll(arr)
            .mapNotNull { it.groupValues.getOrNull(1)?.toLongOrNull() }
            .maxOrNull() ?: 0L
    }
}
