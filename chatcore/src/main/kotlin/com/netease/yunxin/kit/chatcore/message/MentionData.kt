package com.netease.yunxin.kit.chatcore.message

/**
 * @ mentions in messages (`serverExtension.yxAitMsg`).
 *
 * ## Data source: Server-side extended field, **not text regular**
 *
 * The reading path of the old project `MessageHelper.getAitBlockFromMsg`:
 * ```java
 * Map<String,Object> remoteExt = parseJsonStringToMap(message.getServerExtension());
 * Object aitData = remoteExt.get("yxAitMsg");     // AIT_REMOTE_EXTENSION_KEY
 * AtContactsModel.parseFromJson(new JSONObject((Map) aitData));
 * ```
 *
 * Structure (`AitBlock.toJson`):
 * ```json
 * "yxAitMsg": {
 *   "zhangsan": { // key = accountId of the person being @
 *     "text": "@Zhang San",
 *     "accountId": "zhangsan",
 *     "segments": [{"start": 0, "end": 3, "broken": false}]
 *   }
 * }
 * ```
 *
 * The server-side historical data will also put the account in the outer key and block using `accid`:
 * ```json
 * "yxAitMsg": {"uikit90": {"accid": "uikit90", "text": "@duikit90 ", ...}}
 * ```
 * This is consistent with the rule for the old project `AtContactsModel.getAtTeamMember()` to obtain the outer key, and must be compatible during parsing.
 *
 * ## Why segments must be used instead of regular
 *
 * `segments` is the **exact character offset** (recorded by `AtContactsModel` on input):
 * - Nicknames containing spaces/special symbols can also be segmented accurately
 * - The email address `a@b.com` in the text will not be misjudged
 * - Different people with the same name can be distinguished by `accountId`
 *
 * ## Is `end` "included" or "not included"?
 *
 * The old project `AitBlock.addSegment(start, end)` directly saves `end`.
 * The overload of `addSegment(int start)` counts `start + text.length() - 1`
 * ——Explanation **`end` is inclusive**.
 *
 * But the criterion for `identifyAtExpression` is `segment.end < content.length()`,
 * If `end` is exactly equal to the length, the last @ will be missed.Here it is uniformly converted into
 * **Compose is accustomed to the half-open interval `[start, endExclusive)`** to avoid this pitfall.
 */
object MentionData {

    /** The key of @ data in the server-side extension field is aligned with the old project `AIT_REMOTE_EXTENSION_KEY` */
    const val EXTENSION_KEY = "yxAitMsg"

    /** Opening curly brace.Extract constants to avoid writing literals in `when` (which will be misjudged by the statically checked bracket count) */
    private const val OBJ_OPEN = '{'

    /** right curly brace */
    private const val OBJ_CLOSE = '}'

    /**
     * An @ interval.
     *
     * @param start starting index (inclusive)
     * @param endExclusive End subscript (**exclusive**).Derived from the inclusive end + 1 of the old project
     * @param accountId The account of the person being @
     * @param text Original text with @, such as `@Zhang San`
     */
    data class Span(
        val start: Int,
        val endExclusive: Int,
        val accountId: String,
        val text: String,
    )

    /**
     * Parse out all @ intervals from `serverExtension`.
     *
     * @param serverExtension The serverExtension raw JSON string of the message
     * @return a list of intervals in ascending order by start; if there is no @ data, an empty list is returned
     *
     * ## Why not throw an exception?
     *
     * The extension field is **external data**: it may be written in an old version and may be contaminated by other access parties.
     * Failure to parse only means "this message is not @ highlighted" and should never fail to render the message.
     */
    fun parse(serverExtension: String?): List<Span> {
        if (serverExtension.isNullOrBlank()) return emptyList()

        val aitJson = extractAitJson(serverExtension) ?: return emptyList()
        return parseAitJson(aitJson)
    }

    /**
     * Extract the `yxAitMsg` JSON text from the entire serverExtension.
     *
     * Do not use `org.json` to parse the outer layer: it is an empty implementation in the JVM unit test (see the description of `CallRecord`),
     * And this logic must be testable.Here, bracket pairing is used to scan, and only the `"yxAitMsg":{...}` section is recognized.
     *
     * @return `yxAitMsg` corresponding object JSON text (including first and last curly braces), if not found, return null
     */
    internal fun extractAitJson(serverExtension: String): String? {
        val objStart = findAitValueStart(serverExtension) ?: return null
        val objEnd = matchBrace(serverExtension, objStart) ?: return null
        return serverExtension.substring(objStart, objEnd + 1)
    }

    /**
     * Finds the starting `{` index of the `"yxAitMsg"` value object.
     *
     * It is separated out so that [extractAitJson] can only do one thing: "extract string".
     */
    private fun findAitValueStart(serverExtension: String): Int? {
        val keyIdx = serverExtension.indexOf("\"$EXTENSION_KEY\"")
        if (keyIdx < 0) return null
        // The first left curly brace after key is the starting point of the value
        val objStart = serverExtension.indexOf(OBJ_OPEN, keyIdx + EXTENSION_KEY.length + 2)
        return if (objStart < 0) null else objStart
    }

    /** Start matching from the left curly brace of `objStart` and return the matching right curly brace subscript */
    private fun matchBrace(s: String, objStart: Int): Int? {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in objStart until s.length) {
            val c = s[i]
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
            } else {
                when (c) {
                    '"' -> inString = true
                    OBJ_OPEN -> depth++
                    OBJ_CLOSE -> {
                        depth--
                        if (depth == 0) return i
                    }
                }
            }
        }
        return null
    }

    /**
     * Parse `yxAitMsg` object: `{ "<accountId>": {text, accountId, segments:[...]}, ... }`
     */
    private fun parseAitJson(aitJson: String): List<Span> {
        val result = mutableListOf<Span>()
        // Fetch block by block: find each "{...}" object (block layer)
        var i = 0
        while (i < aitJson.length) {
            val blockStart = aitJson.indexOf('{', i)
            if (blockStart < 0) break
            // The first { is the root object itself, skip it
            if (blockStart == 0) {
                i = 1
                continue
            }
            val blockEnd = matchBrace(aitJson, blockStart) ?: break
            val block = aitJson.substring(blockStart, blockEnd + 1)
            // The old project `AtContactsModel.getAtTeamMember()` takes the outer key of yxAitMsg;
            // The actual data sent by the server also puts the account number in the key.You cannot read only the accountId within the block.
            parseBlock(block, keyBeforeBlock(aitJson, blockStart))?.let { result.addAll(it) }
            i = blockEnd + 1
        }
        return result.sortedBy { it.start }
    }

    /**
     * Get the JSON key in front of the block value.
     *
     * `uikit90` in `{"uikit90":{...}}` is the @ account (including `ait_all`).
     * When the read fails, null is returned, and the field inside the block takes care of it.
     */
    private fun keyBeforeBlock(json: String, blockStart: Int): String? {
        var i = blockStart - 1
        while (i >= 0 && json[i].isWhitespace()) i--
        if (i < 0 || json[i] != ':') return null
        i--
        while (i >= 0 && json[i].isWhitespace()) i--
        if (i < 0 || json[i] != '"') return null
        val end = i
        i--
        while (i >= 0) {
            if (json[i] == '"') {
                var backslashes = 0
                var j = i - 1
                while (j >= 0 && json[j] == '\\') {
                    backslashes++
                    j--
                }
                if (backslashes % 2 == 0) {
                    return unescape(json.substring(i + 1, end))
                }
            }
            i--
        }
        return null
    }

    /** Parse one block: {text, accountId, segments:[{start, end, broken?}]}. */
    private fun parseBlock(block: String, blockKey: String? = null): List<Span>? {
        // Only blocks with segments are processed (the root object has no segments)
        val segIdx = block.indexOf("\"segments\"")
        if (segIdx < 0) return null

        val text = stringField(block, "text") ?: return null
        // The old project is based on the outer key of yxAitMsg; the inner accountId is the field of the current client.
        // Some servers/old clients actually issue accid.Both are for back-up purposes only and are compatible with existing samples.
        val accountId = blockKey?.takeIf { it.isNotBlank() }
            ?: stringField(block, "accountId")?.takeIf { it.isNotBlank() }
            ?: stringField(block, "accid").orEmpty()

        val arrStart = block.indexOf('[', segIdx)
        if (arrStart < 0) return null
        val arrEnd = block.indexOf(']', arrStart)
        if (arrEnd < 0) return null
        val segArray = block.substring(arrStart + 1, arrEnd)

        val spans = mutableListOf<Span>()
        var i = 0
        while (i < segArray.length) {
            val s = segArray.indexOf('{', i)
            if (s < 0) break
            val e = segArray.indexOf('}', s)
            if (e < 0) break
            val seg = segArray.substring(s, e + 1)
            val start = intField(seg, "start")
            val end = intField(seg, "end")
            // The broken segment is damaged by editing during input, and the server side always sends false
            val broken = seg.contains("\"broken\"") && seg.contains("true")
            if (start != null && end != null && !broken && end >= start) {
                spans.add(
                    Span(
                        start = start,
                        // The end of the old project is included → converted into a half-open interval
                        endExclusive = end + 1,
                        accountId = accountId,
                        text = text,
                    ),
                )
            }
            i = e + 1
        }
        return spans.ifEmpty { null }
    }

    /** Get a string field in JSON (only simple unescaped values are processed, enough for nicknames) */
    private fun stringField(json: String, name: String): String? {
        val regex = Regex(""""$name"\s*:\s*"((?:[^"\\]|\\.)*)"""")
        val raw = regex.find(json)?.groupValues?.getOrNull(1) ?: return null
        return unescape(raw)
    }

    private fun unescape(raw: String): String = raw.replace("\\\"", "\"").replace("\\\\", "\\")

    /** Get an integer field in JSON */
    private fun intField(json: String, name: String): Int? {
        val regex = Regex(""""$name"\s*:\s*(-?\d+)""")
        return regex.find(json)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }
}
