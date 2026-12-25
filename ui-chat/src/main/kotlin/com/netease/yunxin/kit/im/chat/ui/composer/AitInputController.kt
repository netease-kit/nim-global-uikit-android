/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.composer

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.netease.yunxin.kit.chatcore.message.AitDraft
import com.netease.yunxin.kit.chatcore.message.MentionPayload

/**
 * Editing controller for @ in the input box.
 *
 * ## What problem does it solve?
 *
 * `onValueChange` of `BasicTextField` **Only gives the final text, not "what was inserted/deleted"**.
 * What [AitDraft] wants is incremental information such as "at which position and how long it was inserted."
 * Therefore, you must compare the two texts before and after to restore the editing operation.
 *
 * ## Why is a single class not written into ViewModel?
 *
 * `ChatViewModel` already has 2700 rows (far exceeding the upper limit of 800). This logic is **pure string operation**,
 * Does not depend on any business objects. After independence:
 * - Single test can be done directly (just construct [TextFieldValue] twice)
 * - Does not increase the size of ViewModel
 *
 * ## Determination of editing type
 *
 * | Situation | Determination | Processing |
 * | --- | --- | --- |
 * | The new text is longer | Insert | Find the common paragraph from the end forward to get the insertion position and length |
 * | New text is shorter | Delete | Same as above, get the deletion interval |
 * | Same length but different content | Replacement | Process by "Delete first, then insert" |
 * | Identical | No changes | Return directly |
 *
 * ## Input method combination state
 *
 * When inputting Pinyin, the letters will first enter the buffer in a "combined state" and then appear on the screen at once.
 * During this period `onValueChange` may give changes to **insert multiple characters at once**.
 * The above "find common suffix" algorithm naturally supports this situation - it doesn't care how many are inserted at a time.
 */
class AitInputController(
    private val draft: AitDraft = AitDraft(),
) {

    /**
     * Handle an input change.
     *
     * @param previous input box state before change
     * @param current The changed state of the input box
     * @return The result of this edit. The caller decides based on this whether to pop up the window and whether to delete the entire block.
     */
    fun onInputChanged(previous: TextFieldValue, current: TextFieldValue): EditResult {
        val oldText = previous.text
        val newText = current.text

        if (oldText == newText) return EditResult.None

        val diff = diff(oldText, newText)
        return when (diff) {
            is Diff.Insert -> {
                draft.onInsertText(diff.start, diff.length)
                // The window will pop up only if "insert exactly one @".
                //
                // Why not "contains @": Pasting a piece of text with @ should not pop up.
                // Only when the user** takes the initiative to type @** does it mean "I want to mention someone".
                // Align old project `s.toString().equals("@")`.
                if (diff.length == 1 && newText.getOrNull(diff.start) == AT_CHAR) {
                    EditResult.AtTyped(atIndex = diff.start)
                } else {
                    EditResult.TextChanged
                }
            }

            is Diff.Delete -> {
                // Before backspace, check first: Is the cursor exactly at the end of an @ block?
                // If so, delete the entire block instead of character by character.
                //
                // The criterion comes from the old project `deleteSegment`: it is only triggered when **single character backspace** occurs.
                // Multi-character deletion (selection deletion) does not count - the user explicitly selected the range and simply complied with it.
                val isSingleBackspace = diff.length == 1 && current.selection.collapsed
                val segment = if (isSingleBackspace) {
                    // ⚠️ What is passed is the **right boundary** of the deleted interval, not the left boundary.
                    //
                    // In the old project `deleteSegment(before, count)`
                    // `before = start + count`, the judgment is `segment.end == before - 1`.
                    // If the left boundary is passed, "the cursor is deleting words in the middle of the block" will be misjudged as "the cursor is deleting words at the end of the block".
                    // As a result, the user wanted to change a word, and the entire @ block disappeared.
                    draft.findSegmentEndingAt(diff.start + diff.length)
                } else {
                    null
                }

                if (segment != null) {
                    // Delete the entire block: the text has changed, and then the caller writes the entire paragraph back to the input box
                    draft.removeSegment(segment)
                    EditResult.RemoveSegment(
                        start = segment.start,
                        end = segment.end + 1, // DraftSegment.end is inclusive
                    )
                } else {
                    draft.onDeleteText(diff.start, diff.length)
                    EditResult.TextChanged
                }
            }
        }
    }

    /**
     * The user selects a member from the pop-up window.
     *
     * @param accountId The account named by @
     * @param displayName display name
     * @param atIndex `@` character position in the input box
     * @return the new input box state (`@name` has replaced the original `@`, and the cursor is behind it)
     */
    fun selectMember(
        accountId: String,
        displayName: String,
        atIndex: Int,
        current: TextFieldValue,
    ): TextFieldValue {
        // `@name` —— There must be a space at the end (old project behavior, the user also confirmed Q6):
        // Otherwise, if the user continues typing, it will become `@Zhang San Hello`, and the @ block boundary and subsequent text will be stuck together.
        //
        // Spaces are also counted within the range of this @ block (see the comments on `AitDraft.addMember`),
        // Therefore, the length of the string inserted here must be exactly the same as that of the draft record.
        // The copywriting of @everyone resource itself is "@everyone", and the copywriting of ordinary members is their name without @.
        // Remove the @ at the beginning of the display name first, and then add the only @ from here to avoid selection
        // @everyone becomes "@@everyone".
        val normalizedName = if (accountId == MentionPayload.ACCOUNT_ALL) {
            displayName.removePrefix(AT_CHAR.toString())
        } else {
            displayName
        }
        val inserted = AT_CHAR + normalizedName + " "
        draft.addMember(accountId, normalizedName, atIndex)

        val text = current.text
        // Replace `@` (1 character) with `@name `
        val safeStart = atIndex.coerceIn(0, text.length)
        val safeEnd = (safeStart + 1).coerceAtMost(text.length)
        val newText = text.substring(0, safeStart) + inserted + text.substring(safeEnd)

        return TextFieldValue(
            text = newText,
            selection = TextRange(safeStart + inserted.length),
        )
    }

    /** Clear draft (called after successful sending)*/
    fun reset() = draft.reset()

    /** Current draft (assembled when sending [com.netease.yunxin.kit.chatcore.message.MentionPayload])*/
    fun draft(): AitDraft = draft

    /** The current @ highlight interval for input box rendering*/
    fun activeRanges(): List<AitDraft.Range> = draft.activeRanges()

    /** Is it still valid @*/
    fun hasActive(): Boolean = draft.hasActive()

    // ────────────────────────────────────────────────────────────
    // diff
    // ────────────────────────────────────────────────────────────

    /** Incremental description of one edit*/
    internal sealed interface Diff {
        /** [length] characters inserted at [start]*/
        data class Insert(val start: Int, val length: Int) : Diff

        /** Removed [length] characters starting from [start]*/
        data class Delete(val start: Int, val length: Int) : Diff
    }

    /**
     * Count an edit from [old] to [new].
     *
     * ## Algorithm: Find common prefix + common suffix
     *
     * ```
     * old: hello world
     * new: Hello XX world
     *      ↑prefix=2, suffix=2 → insert(start=2, length=2)
     * ```
     *
     * Much simpler than "character-by-character edit distance" and sufficient for this scenario:
     * One `onValueChange` will only produce **one** continuous change (input method on the screen,
     * Backspace and delete selection are both continuous intervals).
     *
     * ⚠️ The sum of the prefix and suffix lengths cannot exceed the length of the shorter string:
     * When `old="ab", new="ba"` prefix=0, suffix=0, calculate "delete 2 and insert 2",
     * Not handling boundaries will result in out-of-bounds values like `start=2`.
     */
    internal fun diff(old: String, new: String): Diff {
        if (old == new) {
            // Theoretically, it will not go to the upper level (the upper level has been judged), and the defense will be retained.
            return Diff.Insert(0, 0)
        }

        var prefix = 0
        val minLen = minOf(old.length, new.length)
        while (prefix < minLen && old[prefix] == new[prefix]) prefix++

        var suffix = 0
        // ⚠️ Suffix cannot overlap with prefix
        while (
            suffix < minLen - prefix &&
            old[old.length - 1 - suffix] == new[new.length - 1 - suffix]
        ) {
            suffix++
        }

        val removed = old.length - prefix - suffix
        val added = new.length - prefix - suffix

        return when {
            added > 0 && removed == 0 -> Diff.Insert(prefix, added)
            removed > 0 && added == 0 -> Diff.Delete(prefix, removed)
            // Replacement: According to "delete first and then insert", the deletion is handled by draft, and the insertion is completed by the text box itself.
            // Delete is returned here because the draft needs to "make room" first;
            // If replacement is used as Insert, the old interval will be calculated incorrectly.
            removed > 0 -> Diff.Delete(prefix, removed)
            else -> Diff.Insert(prefix, added)
        }
    }

    /** Impact of one edit on UI/business*/
    sealed interface EditResult {
        /** No change*/
        data object None : EditResult

        /** Only the text has changed, no @ related actions*/
        data object TextChanged : EditResult

        /**
         * The user typed an `@` and needed to play the member selector.
         *
         * @param atIndex `@` position in the text
         */
        data class AtTyped(val atIndex: Int) : EditResult

        /**
         * Backspace deletes an entire @ block.
         *
         * The caller needs to delete the `[start, end)` section in the input box** again**——
         * Because the user only pressed backspace once, but we want it to disappear the entire `@name` at once.
         *
         * @param start block start (inclusive)
         * @param end The end of the block (**not included**, has been converted into a half-open interval)
         */
        data class RemoveSegment(val start: Int, val end: Int) : EditResult
    }

    private companion object {
        const val AT_CHAR = '@'
    }
}
