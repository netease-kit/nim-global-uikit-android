/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

/**
 * `attachment.raw` parsing of merged forwarded (chat history) messages.
 *
 * ## Online form (old project `MultiForwardAttachment` fact)
 *
 * Custom message type=101, data in JSON of `attachment.raw`:
 *
 * ```json
 * { "type": 101, "data": {
 *     "sessionId": "...", "sessionName": "...",
 *     "url": "...", "md5": "...", "depth": 1,
 *     "abstracts": [ {"senderNick": "...", "content": "...", "userAccId": "..."} ]
 * } }
 * ```
 *
 * The JSON key is verbatim the same as the old project `ChatKitUIConstant.KEY_MULTI_TRANSMIT_*`:
 * `sessionId / sessionName / url / md5 / depth / abstracts /
 *  senderNick / content / userAccId`。
 *
 * ## Why handwriting parsing instead of `org.json`
 *
 * Same as [CallRecord]: `org.json` is an empty implementation in JVM single test. This logic is
 * The critical path of "if parsing fails, the entire type of message will be displayed bad" must be runnable in a single test.
 *
 * ## Fault-tolerant design
 *
 * 1. **`type` is not equal to 101 and is not recognized**: `data` structure may crash, and type is the only hard criterion.
 *    (Old projects also register type=101 before using MultiForwardAttachment resolution.)
 * 2. **Field order is irrelevant**: Regular matching is based on "field name + colon + value" in the entire JSON range.
 * 3. **`abstracts` is missing/empty → empty summary list**: the bubble can still display the title (the same as in the old project:
 *    `abstractsList` is initialized to an empty ArrayList before trying to populate it).
 * 4. **Nickname default fallback accId**: old project `optString(SEND_NICK, userAccId)`.
 */
object ForwardedHistoryRecord {

    /** Custom type value for old projects: MULTI_FORWARD_ATTACHMENT = 101 */
    const val TYPE = 101

    /**
     * Parse the results.
     *
     * @param sessionId merged session ID
     * @param sessionName The merged session name
     * @param url chat record file address
     * @param md5 check value
     * @param depth nesting depth
     * @param abstracts abstract (up to the data itself, default 3 on the sending side)
     */
    data class Info(
        val sessionId: String,
        val sessionName: String,
        val url: String,
        val md5: String,
        val depth: Int,
        val abstracts: List<Content.ForwardedHistory.Abstract>,
    )

    /**
     * Parse from raw JSON.
     *
     * @return null indicates that the message is not merged and forwarded (type ≠ 101 or JSON is illegal)
     */
    fun parse(raw: String?): Info? {
        if (raw.isNullOrBlank()) return null
        val json = unescape(raw)
        // type is a hard criterion: there are other members such as call records (type=1) in the custom message pool.
        // Only 101 is recognized, the rest are returned to mapCustom and fall to Unsupported / other parsers.
        val type = intField(json, "type") ?: return null
        if (type != TYPE) return null

        val data = jsonObjectField(json, "data") ?: json

        val sessionId = stringField(data, "sessionId").orEmpty()
        val sessionName = stringField(data, "sessionName").orEmpty()
        val url = stringField(data, "url").orEmpty()
        val md5 = stringField(data, "md5").orEmpty()
        val depth = intField(data, "depth") ?: 1
        val abstracts = parseAbstracts(data)

        return Info(sessionId, sessionName, url, md5, depth, abstracts)
    }

    /**
     * Parse the `abstracts` array.
     *
     * Form: `"abstracts":[{...},{...},...]`, items is a string field.
     * Use [stringFieldOf] to obtain values object-by-object, and object boundaries are scanned using the brace depth counter.
     */
    private fun parseAbstracts(json: String): List<Content.ForwardedHistory.Abstract> {
        val result = mutableListOf<Content.ForwardedHistory.Abstract>()
        val key = "\"abstracts\""
        val keyIdx = json.indexOf(key)
        if (keyIdx < 0) return result
        val arrStart = json.indexOf('[', keyIdx)
        if (arrStart < 0) return result
        // Find matching `]`: skip escapes and brackets in strings
        var depth = 0
        var end = -1
        var i = arrStart
        while (i < json.length) {
            when (json[i]) {
                '[' -> depth++
                ']' -> {
                    depth--
                    if (depth == 0) {
                        end = i
                    }
                }
            }
            if (end >= 0) break
            i++
        }
        if (end < 0) return result
        val arrayBody = json.substring(arrStart + 1, end)

        // Scan by `{...}` object
        var objStart = arrayBody.indexOf('{')
        while (objStart >= 0) {
            var objDepth = 0
            var j = objStart
            var objEnd = -1
            while (j < arrayBody.length) {
                when (arrayBody[j]) {
                    '{' -> objDepth++
                    '}' -> {
                        objDepth--
                        if (objDepth == 0) objEnd = j
                    }
                }
                if (objEnd >= 0) break
                j++
            }
            if (objEnd < 0) break
            val obj = arrayBody.substring(objStart, objEnd + 1)
            val accId = stringFieldOf(obj, "userAccId").orEmpty()
            // Old project: Fallback for missing nickname accId
            val nick = stringFieldOf(obj, "senderNick")?.takeIf { it.isNotBlank() } ?: accId
            val content = stringFieldOf(obj, "content").orEmpty()
            result.add(
                Content.ForwardedHistory.Abstract(
                    senderNick = nick,
                    content = content,
                    senderId = accId,
                ),
            )
            objStart = arrayBody.indexOf('{', objEnd + 1)
        }
        return result
    }

    /**
     * Remove possible **outer** secondary encoding packaging.
     *
     * ## ⚠️ Only strip the outer quotation marks, do not do global anti-escaping
     *
     * Copy the previous writing method [CallRecord.unescape] and put **all** `\"` in JSON
     * Global reversion to bare quotes - escaped quotes inside string values are removed early,
     * Subsequent `stringField` truncates at bare quotes (single test
     * `summary containing escaped quotes` recurrence).
     *
     * Correct order: After the outer packaging is peeled off, the escape sequence within the field remains intact,
     * Use [stringField] to unescape the value after matching the original value.
     */
    private fun unescape(raw: String): String {
        var s = raw.trim()
        if (s.length > 1 && s.first() == '"' && s.last() == '"') {
            // It is only processed when the outer layer is a secondary encoding package; here only the escape is restored to enter the inner JSON
            s = s.substring(1, s.length - 1)
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")
        }
        return s
    }

    /** Get the top-level integer field.Not found returns null. */
    private fun intField(json: String, name: String): Int? {
        val m = Regex("\"$name\"\\s*:\\s*(-?\\d+)").find(json) ?: return null
        return m.groupValues[1].toIntOrNull()
    }

    /**
     * Get the top-level string field (supports JSON string escaping).Not found returns null.
     *
     * ## ⚠️ Must restore `\/`
     *
     * In the attach JSON issued by the server, the slashes in the URL are escaped.
     * (`"https:\/\/nim-nosdn.yunxinsvr.com\/..."`).Only restore `\"` / `\\`
     * will cause the parsed url to contain backslashes, and `downloadFile` will fail to download directly.
     * (Real machine performance: The merged forwarding details always "failed to load").
     *
     * Here the complete rules for JSON string escaping are restored: `\" \\ \/ \b \f \n \r \t`.
     */
    private fun stringField(json: String, name: String): String? {
        val m = Regex("\"$name\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(json) ?: return null
        return unescapeJsonString(m.groupValues[1])
    }

    /** Restore escape sequences in JSON string values. */
    private fun unescapeJsonString(s: String): String {
        if (s.indexOf('\\') < 0) return s
        val out = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c != '\\' || i + 1 >= s.length) {
                out.append(c)
                i++
                continue
            }
            when (val next = s[i + 1]) {
                '"' -> out.append('"')
                '\\' -> out.append('\\')
                '/' -> out.append('/')
                'b' -> out.append('\b')
                'f' -> out.append('\u000C')
                'n' -> out.append('\n')
                'r' -> out.append('\r')
                't' -> out.append('\t')
                else -> {
                    // Unknown escape: leave it as is (no characters lost)
                    out.append('\\').append(next)
                }
            }
            i += 2
        }
        return out.toString()
    }

    /** Same as [stringField], named differently to keep semantics clear at the call site. */
    private fun stringFieldOf(obj: String, name: String): String? = stringField(obj, name)

    /** Get the original text of the object segment of `"name":{...}`.Not found returns null. */
    private fun jsonObjectField(json: String, name: String): String? {
        val key = "\"$name\""
        val keyIdx = json.indexOf(key)
        if (keyIdx < 0) return null
        val start = json.indexOf('{', keyIdx)
        if (start < 0) return null
        var depth = 0
        var i = start
        while (i < json.length) {
            when (json[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return json.substring(start, i + 1)
                }
            }
            i++
        }
        return null
    }
}
