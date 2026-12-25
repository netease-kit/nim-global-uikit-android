/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

/**
 * The @ draft being edited in the input box.
 *
 * ## Relationship with [MentionData]
 *
 * - [MentionData]: **Read** `yxAitMsg` in the message (read-only, returned by the server after sending)
 * - [AitDraft]: **write** - the variable state when the user types @, selects people, inserts words, or deletes words in the input box
 *
 * Both share the same JSON structure, so if you put it in the same package, you won't only change half of it when changing the format.
 *
 * ## Why must "character offset" be recorded instead of "text"
 *
 * Users may:
 * - The same person was @ twice
 * - Insert text between @ blocks (this block should be invalidated)
 * - Backspace deletes half of the @ block (should also be invalidated)
 *
 * Only recording intervals by `[start, end)` will update accurately after each edit.
 * Using the text `contains("@Zhang San")` to judge will cause errors when "the same name is different for different people" or "the text itself contains @".
 *
 * ## Offset rules copy old projects
 *
 * Boundary judgment of all `onInsertText` / `onDeleteText` **Line by row alignment**
 * Old project `AitBlock.moveRight` / `moveLeft`.This set of logic has been running online,
 * Boundary cases (block forward insertion, block interpolation, block tail deletion, cross-block deletion) have been verified.
 *
 * ## Threads and variability
 *
 * This class is a **mutable object** that only operates on a single thread (main thread) of ViewModel.
 * Without thread-safe packaging - locking will make "multiple calls in one edit" difficult to reason about.
 */
class AitDraft {

    /**
     * The person being @.key = accountId.
     *
     * Use Map instead of List: When the same person is @ multiple times, multiple segments of the same block are shared.
     * Only push one when sending.This is exactly what the old project `AtContactsModel.aitBlocks` did.
     */
    private val blocks = LinkedHashMap<String, DraftBlock>()

    /**
     * A @ person and all their occurrences.
     *
     * @param text The complete text with @, such as `@Zhang San` (**excluding** trailing spaces, spaces alone count as offsets)
     */
    data class DraftBlock(
        val accountId: String,
        val text: String,
        val segments: MutableList<Segment> = mutableListOf(),
    )

    /**
     * The position where an @ appears.
     *
     * @param start starting offset (inclusive)
     * @param end end offset (**inclusive**) - align the semantics of the old project `AitSegment`
     * @param broken is broken by user editing (inserting/deleting words in the block), and will no longer be highlighted or pushed.
     */
    data class Segment(
        var start: Int,
        var end: Int,
        var broken: Boolean = false,
    )

    /** Is there still a valid @ */
    fun hasActive(): Boolean = blocks.values.any { block ->
        block.segments.any { !it.broken }
    }

    /** Valid @ account (used in pushList when sending).In order of insertion */
    fun activeAccountIds(): List<String> =
        blocks.filterValues { block -> block.segments.any { !it.broken } }.keys.toList()

    /**
     * Valid @ range for UI highlighting.
     *
     * @return half-open interval `[start, endExclusive)` - Compose's `addStyle` uses half-open interval.
     *   Internally `end` is inclusive, and the +1 conversion is unified here to avoid the caller from remembering the rules individually.
     */
    fun activeRanges(): List<Range> = blocks.values.flatMap { block ->
        block.segments
            .filter { !it.broken }
            .map { Range(block.accountId, it.start, it.end + 1) }
    }

    /** a highlighted range */
    data class Range(val accountId: String, val start: Int, val endExclusive: Int)

    /**
     * Insert an @ member at [start].
     *
     * ## Semantics of [start]
     *
     * That character already exists when the user types `@`.Once a member is selected, `@name ` wants to **overwrite** it,
     * So what is passed here is "the location of `@`", and the internal replacement starts from this position.
     *
     * Align old project `AitManager.insertAitMemberInner`:
     * ```java
     * int index = needInsertAitInText ? start : start - 1; // Overwrite the entered @
     * ```
     *
     * ## Parameter semantics (easy to make mistakes, be sure to follow this)
     *
     * - After the user inputs `@`, the cursor is at the **next digit** of `@`
     * - This method receives the position of the **`@` character itself** (= cursor position - 1)
     * - The caller is responsible for decrementing the value by 1. This method will not decrement it twice.
     *
     * In the old project `insertAitMemberInner(account, name, start, ...)`
     * `start` transmits `curPos` (cursor position), and internally `start - 1`.
     * Here, the responsibility of "decrement by 1" is placed on the caller. The advantage is that the `start` of this method
     * It is the same coordinate system as the `start` returned by [activeRanges],
     * There will be no confusion about "one bit difference" in both the single test and the UI.
     *
     * @param accountId The account named by @
     * @param name display name (group nickname takes precedence)
     * @param start `@` character position (not cursor position)
     * @return The number of characters that need to be replaced starting from `start` (overwriting the `@` entered by the user)
     */
    fun addMember(accountId: String, name: String, start: Int): Int {
        // ⚠️ Range must **include trailing spaces**.
        //
        // Old project `AitManager.insertAitMemberInner`:
        // ```java
        // name = name + " "; // fill in spaces first
        // atContactsModel.addAtMember(account, name, index); // Then use name with spaces to define the range
        // ```
        // So `AitBlock.text` is `"@Zhang San "` (4 characters), covering spaces.
        //
        // I initially missed the spaces, and the range was only `@Zhang San` (3 characters), and the consequences were:
        // When the user backspaces in a space, `after == segment.end` determines it as "delete to the middle of the block" →
        // **@ block was mistakenly invalidated**, but only the spaces outside the block were actually deleted.
        val text = "@$name "
        val block = blocks.getOrPut(accountId) { DraftBlock(accountId, text) }

        val realStart = start.coerceAtLeast(0)
        block.segments.add(Segment(realStart, realStart + text.length - 1))
        return text.length
    }

    /**
     * After inserting text, move all ranges to the right.
     *
     * ## Three situations (aligning old project `AitBlock.moveRight`)
     *
     * ```
     * Original text: Hello [@Zhang San] are you there?
     *                ↑block
     *
     * ① Insert words before the block (start <= segment.start) → shift the entire block to the right
     *    Hello [@Zhang San] are you there?
     *
     * ② Insert words into the block (segment.start < start <= segment.end) → the block is invalidated and only end is extended
     *    Hello [@Zhang X San] Are you there ← The name has been changed and can no longer be counted @Zhang San
     *
     * ③ Insert words after the block (start > segment.end) → do not move
     * ```
     *
     * @param start insertion position
     * @param length The number of characters inserted
     */
    fun onInsertText(start: Int, length: Int) {
        if (length <= 0) return
        blocks.values.forEach { block ->
            block.segments.forEach { seg ->
                when {
                    // ② insert text inside the block → invalidate
                    start > seg.start && start <= seg.end -> {
                        seg.end += length
                        seg.broken = true
                    }

                    // ① Insert words before the block (including the beginning of the block) → move the entire block to the right
                    start <= seg.start -> {
                        seg.start += length
                        seg.end += length
                    }

                    // ③ Behind the block → not moving
                }
            }
        }
        dropInvalid()
    }

    /**
     * After deleting the text, move/invalidate/remove all ranges to the left.
     *
     * ## Four situations (aligning old project `AitBlock.moveLeft`)
     *
     * ```
     * Original text: Hello [@Zhang San] are you there?
     *
     * ① Delete the interval completely before the block (start <= segment.start) → shift the entire block to the left
     * ② Delete the entire block (after <= segment.start) → remove the segment
     * ③ delete to the middle of the block（after <= segment.end）→ invalidate，end move end back
     * ④ The deleted interval is completely after the block → does not move
     * ```
     *
     * @param start Delete the end position (delete the right boundary of the interval, excluding)
     * @param length number of characters to delete
     */
    fun onDeleteText(start: Int, length: Int) {
        if (length <= 0) return
        val after = start - length
        blocks.values.forEach { block ->
            val it = block.segments.iterator()
            while (it.hasNext()) {
                // Return true to indicate that this paragraph should be deleted from the list
                if (applyDelete(it.next(), start, after, length)) it.remove()
            }
        }
        dropInvalid()
    }

    /**
     * Applies deletion effects to a segment.
     *
     * It is extracted because there are two layers in `onDeleteText`: `when` + `while` + `forEach`
     * The stacking exceeds the number of nesting levels allowed by the specification, and this judgment itself is an "independent rule" and deserves a separate name.
     *
     * @param start deletes the right boundary of the interval
     * @param after delete the left boundary of the interval (= start - length)
     * @return true indicates that the segment should be removed
     */
    private fun applyDelete(
        seg: Segment,
        start: Int,
        after: Int,
        length: Int,
    ): Boolean {
        // ① Delete the interval completely before the block → shift the entire block to the left
        if (start <= seg.start) {
            seg.start -= length
            seg.end -= length
            return false
        }

        // The following is start > seg.start, that is, the deleted interval intersects with the block (deleted within the block or the entire block)

        // ② Delete the entire block → Remove
        if (after <= seg.start) return true

        // ③ Delete to the middle of the block → invalidate + end move forward
        if (after <= seg.end) {
            seg.broken = true
            seg.end -= length
        }

        // ④ The deleted interval is completely after the block → does not move
        return false
    }

    /**
     * When the cursor is at [cursor], does it happen to be at the end of an @ block?
     *
     * When the user backspaces with the cursor at the end of `@Zhang San`, the entire block should be deleted at once.
     * Instead of deleting character by character.Align old project `AitManager.deleteSegment`.
     *
     * @param cursor current cursor position (position after `@Zhang San`)
     * @return the hit range; if not hit, return null
     */
    fun findSegmentEndingAt(cursor: Int): Segment? {
        val target = cursor - 1
        blocks.values.forEach { block ->
            block.segments.forEach { seg ->
                // Old project criterion: `!broken && segment.end == pos`
                if (!seg.broken && seg.end == target) return seg
            }
        }
        return null
    }

    /** Delete a range (used when backspacing the entire block) */
    fun removeSegment(segment: Segment) {
        blocks.values.forEach { it.segments.remove(segment) }
        dropInvalid()
    }

    /**
     * Empty.
     *
     * Must be called after successful sending - otherwise the next message will inherit the @ of the previous one,
     * `aitManager.reset()` in the old project `ChatBaseFragment` has this function.
     */
    fun reset() = blocks.clear()

    /**
     * Convert to **JSON string** of `yxAitMsg`.
     *
     * ## Why spell the string manually instead of using `org.json.JSONObject`
     *
     * In the Android unit test, `org.json` is an empty shell (stub).
     * All methods of the object obtained by calling `JSONObject()` return the default value null.
     * As a result, this part of the logic cannot be tested alone.
     *
     * The parsing side of [MentionData] is also pure handwritten string parsing (see its `parseAitJson`),
     * The same style is used here, and both reading and writing can be run in the JVM single test.
     *
     * ## Structure (exactly the same as [MentionData] parsed)
     *
     * ```json
     * {"zhangsan":{"text":"@Zhang San","accountId":"zhangsan",
     *  "segments":[{"start":0,"end":2,"broken":false}]}}
     * ```
     *
     * **Only export valid ranges**: Invalid @ should not be pushed to anyone.
     *
     * Field names are not escaped except in quotes - accountId is guaranteed by the SDK
     * Alphanumeric underscores and quotation marks in text will be escaped by [escape].
     */
    fun toJsonString(): String {
        val sb = StringBuilder("{")
        var first = true
        blocks.forEach { (accountId, block) ->
            val valid = block.segments.filter { !it.broken }
            if (valid.isEmpty()) return@forEach

            if (!first) sb.append(',')
            first = false

            sb.append('"').append(escape(accountId)).append("\":{")
            sb.append("\"text\":\"").append(escape(block.text)).append("\",")
            sb.append("\"accountId\":\"").append(escape(accountId)).append("\",")
            sb.append("\"segments\":[")
            valid.forEachIndexed { index, seg ->
                if (index > 0) sb.append(',')
                sb.append("{\"start\":").append(seg.start)
                    .append(",\"end\":").append(seg.end)
                    .append(",\"broken\":false}")
            }
            sb.append("]}")
        }
        sb.append('}')
        return sb.toString()
    }

    /** Clear blocks with "no segment" to avoid infinite growth of Map */
    private fun dropInvalid() {
        blocks.entries.removeAll { it.value.segments.isEmpty() }
    }
}

/**
 * JSON string escaping.
 *
 * Only characters that must be escaped are processed.`accountId` won't actually contain these,
 * But `text` (nickname) may have quotation marks - for example, the nickname is `He said "hi"`.
 * If not escaped, the generated JSON will have a direct syntax error, the server will fail to parse, and @ will be lost.
 */
private fun escape(value: String): String {
    val sb = StringBuilder(value.length)
    value.forEach { ch ->
        when (ch) {
            '"' -> sb.append("\\\"")
            '\\' -> sb.append("\\\\")
            '\n' -> sb.append("\\n")
            '\r' -> sb.append("\\r")
            '\t' -> sb.append("\\t")
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}
