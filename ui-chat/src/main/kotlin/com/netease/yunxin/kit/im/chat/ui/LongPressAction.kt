package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.message.MessageStatus
import com.netease.yunxin.kit.chatcore.message.NIMessage

/**
 * Long press the action item in the message menu.
 *
 * ## Why is it an enumeration instead of a string?
 *
 * The icons, copywriting, usability, and click behavior of each item are different and will be increased or decreased in the future.
 * Using enumerations allows the compiler to force coverage of all branches in `when`——
 * When adding an item in the future, if you forget to handle it, the compilation will fail directly instead of being silently missed.
 *
 * ## 17 items vs 15 items (2026-12-08 user confirmed)
 *
 * The title of lines 138-154 of the v4 function list reads "Message long press menu (17 items)", but it is the same as the file
 * Lines 77–79 of the "Removed Features" table clarify:
 *
 * > Top message bar | [Top] Top message bar display, close the top message bar according to permission control | **Remove top message bar**
 *
 * That is: **The "top message strip" at the top of the group has been removed**.
 *
 * Therefore, there are no longer "Pin/Unpin" items in the menu, which has been reduced from 17 items to 15 items.
 *
 * 2026-12-08 The user decided to **remove "Make a Call"** (the project does not have RTC capabilities,
 * See `p4-chat-architecture.md` section 12.1), so currently **14 items**:
 * Reply / Copy / Withdraw / Multi-select / Delete / Forward / Voice Play / Mark Mark /
 * Collection/Translation/Hide translation/Forward translation/Emoji reply.
 *
 * ⚠️ Two things that are easily confused:
 *
 * - **TopSticky** = The banner at the top of the group chat → **Removed**
 * - **Mark/Unmark** = Personal Bookmark → **Keep**
 *   (Original text "Mark/Cancel Mark, Group Top Bar in Group Top Bar" in line 78 of the table has been removed,
 *   Only the group top bar in the second half of the sentence has been removed, and the mark itself remains)
 *
 * ## The source of fact for filtering logic is the old project
 *
 * Old project `ChatPopActionFactory.getMessageActions()` judges one by one according to message type and status:
 *
 * ```
 * Failed to send/Sending/Invalid
 *   └─ Copy (text only) → Delete → MultiSelect
 * Normal message
 *   ├─ Text is not empty → Copy
 *   ├─ Reply
 *   ├─ Non-speech → Forward
 *   ├─ Mark (the switch is on; if marked, "Cancel Mark" is displayed)
 *   ├─ Delete
 *   ├─ Own message → Recall
 *   ├─ MultiSelect
 *   ├─ Collection (switch)
 *   └─ text + received + non-streaming → Translate
 * ```
 *
 * ⚠️ **Delete old projects are not limited to "own"** - the list says "limited to own news", but old projects
 * Add deletions to any message. Deletion is "delete locally" and is still visible to the other party, so there is no limit.
 * This is implemented according to the old project (fact), and the differences are noted in [isAllowedFor].
 *
 * ## Order
 *
 * The order of the menu from top to bottom is based on [ChatMetrics.LongPressMenu.ACTION_ORDER],
 * Don't arrange it yourself in the UI.
 */
enum class LongPressAction {
    /** Reply (Quote). Use SDK Thread to communicate with historical message strings*/
    Reply,

    /** copy. **Text only** and the text is not empty*/
    Copy,

    /** Withdrawal. **Only self-sent** success messages*/
    Unsend,

    /** Enter multi-select mode*/
    MultiSelect,

    /**
     * Delete (local delete).
     *
     * ⚠️ The v4 manifest description says "limited to own messages", but the old project `ChatPopActionFactory`
     * Add this to all messages. The old project shall prevail - local deletion will not affect the other party.
     * Limiting it to "you can only delete your own" has lost the real need of "cleaning up the spam messages sent by the other party".
     */
    Delete,

    /** Forward. The old voice message project does not support forwarding, see [isAllowedFor]*/
    Forward,

    /** Mark/unmark (personal bookmark, Mark). Controlled by `EnablePinMessage`*/
    Mark,

    /** collect. Controlled by `EnableCollectionMessage`*/
    Collect,

    /** Translation (to current interface language)*/
    Translate,

    /** Hide displayed translations*/
    HideTranslation,

    /** Emoticon reply (emoticon row at the top of the menu)*/
    Reaction,

    /**
     * "More": Expand the secondary menu.
     *
     * ## is not an operation, but a navigation action
     *
     * There are only 5 items in the first-level menu (reply/forward/delete/withdraw/more),
     * The remaining items (copy/mark/multi-select/favorite/translate...) are collected in the second level.
     *
     * So it is **always available** in [isAllowedFor]: as long as the menu can be opened,
     * There must be "more" to click on.
     *
     * ## What exactly is there in Level 2?
     *
     * Determined by [OTHER_ORDER] (see `ChatMetrics.LongPressMenu`),
     * Has nothing to do with this item itself. This item is just the entrance.
     */
    More,
    ;

    /**
     * This item determines whether a certain message **should appear** in the menu.
     *
     * Only the judgment of "appearance or not" is made, not "whether to be grayed out" - the difference between the two:
     * - does not appear = this operation has no meaning for this message (such as displaying "play voice" for text messages)
     * - Appears but grayed out = meaningful but currently **unavailable** (such as the switch is not turned on, no permissions)
     *
     * The judgment of graying out depends on configuration switches and permissions and is not done at the data layer. See [LongPressMenu].
     */
    fun isAllowedFor(message: NIMessage): Boolean {
        // Special status priority: withdrawn / not sent, each has an independent set of options.
        // After extracting the named functions, only distribution is left (see respective comments for details).
        if (message.isRevoked) return allowedForRevoked()
        if (message.status != MessageStatus.SUCCESS) {
            return allowedForNotSent(message)
        }
        return allowedForNormal(message)
    }

    /**
     * Available items for withdrawn messages: **give nothing**.
     *
     * ## Completely align old projects (2026-12-10 user ruling)
     *
     * Old project `ChatBaseFragment.onMessageLongClick`:
     * ```java
     * // There is no menu when long pressing to withdraw a message or a message being output
     * if (messageBean.isRevoked() || messageBean.AIMessageStreaming()) {
     *   return false;
     * }
     * ```
     * That means **not pop up the menu at all**.
     *
     * I have reserved "Delete" (the reason is "to allow users to clear this prompt"), that is **my inference**.
     * User 2026-12-10 made it clear to "keep the old project consistent", so it was changed to not display all.
     *
     * ## Associated effects
     *
     * After returning all false, `primaryActionsFor` gets an empty table,
     * `LongPressMenu` will not render any clickable items - behaves like "long press does not respond",
     * The same feeling as the old project `return false`.
     *
     * `MessageRow` will still call `onLongPress` (mount points are not type-sensitive),
     * But there are no options in the menu, which means it won’t play. If you want to be consistent with "not triggering",
     * Should not pass `onLongPress` in the undo branch of `MessageRow`.
     */
    private fun allowedForRevoked(): Boolean = false

    /**
     * Available items for unsent messages (Sending/Failed): **Copy/Delete/Multiple Select**.
     *
     * ## Old project basis
     *
     * ```java
     * } else if (sendingState == FAILED || sendingState == SENDING || viewType == INVALID) {
     *   addCopyActionIfNeed(...); // Only text is not empty
     *   actions.add(getDeleteAction(...));
     *   actions.add(getMultiSelectAction(...));
     *   // ← None More / Reply / Forward / Mark / Recall / Collect
     * }
     * ```
     *
     * ## Why is there no "more"
     *
     * Second-level items (marks/collections) have no meaning for a message that has not been sent yet.
     * `otherActionsFor` will filter them all out - clicking "More" will only see an empty panel.
     */
    private fun allowedForNotSent(message: NIMessage): Boolean = when (this) {
        Copy -> (message.content as? Content.Text)?.text?.isNotBlank() == true
        // Delete/MultiSelect has been classified into the "More" secondary menu; if there are no more entries,
        // The sending/failed message will lose the ability to delete, so More is retained here.
        Delete, MultiSelect, More -> true
        else -> false
    }

    /**
     * The items available for normal messages (successfully sent) are based on the `getMessageActions` of the old project one by one.
     *
     * See the comments of each branch for the comparison table; `LongPressMenuAllTypesTest` is guarded by type.
     */
    private fun allowedForNormal(message: NIMessage): Boolean {
        val content = message.content
        return when (this) {
            // ══ Reply: Only call messages are excluded ══
            //
            // Old project `ChatPopActionFactory.getMessageActions` Right
            // **TIP / Notification messages are not judged separately**, they go to the "other" branch,
            // Therefore `getReplyAction` will also be added.
            //
            // 2026-12-09 The user clearly "referred to the logic in the old project", so let go
            // Tip / Notification (it was blocked by pressing "Replying to system prompts is meaningless" before.
            // That's my inference, not old engineering behavior).
            //
            // Calls are still excluded: netcall takes an independent branch and only adds Delete/MultiSelect.
            Reply -> content !is Content.Call

            // Old project addCopyActionIfNeed: only text and rich text
            Copy -> content is Content.Text && content.text.isNotBlank()

            // Only those sent by yourself can be withdrawn (old project: !isReceivedMessage)
            Unsend -> message.isSelf

            // Multi-select: Unconditional `actions.add(getMultiSelectAction(...))` in old projects,
            // Added to all normal messages, including TIP/notifications.
            MultiSelect -> true

            // Deletion is also open to tip categories: old projects still add deletion items for Tip
            Delete -> true

            // Voice does not support forwarding (old project: forwarding is added only when viewType != audio)
            Forward ->
                content !is Content.Tip &&
                    content !is Content.Notification &&
                    content !is Content.Audio &&
                    content !is Content.Call

            // The notification class has no meaning of "marking"
            Mark -> content !is Content.Tip && content !is Content.Notification

            // Collection: v4 list "non-notification only" (old projects allow notifications, get the list)
            Collect -> content !is Content.Tip && content !is Content.Notification

            // The translation branch remains intact, but the item has been removed from the menu by the user (see REMOVED_ORDER)
            Translate -> content is Content.Text && content.text.isNotBlank() && !message.isSelf

            HideTranslation -> content is Content.Text && !message.isSelf

            Reaction -> content !is Content.Tip && content !is Content.Notification

            // Delete has been moved to the second level. The second level of any normal message contains at least Delete/MultiSelect.
            More -> true
        }
    }

    /**
     * Whether the copy changes with the state (the same item displays different text in different states).
     *
     * - [Mark]: "Mark" is displayed if it is not marked, and "Unmark" is displayed if it is marked.
     * - [TopSticky] / [UnTopSticky]: are **two independent items**, determined by the UI layer according to the current
     *   Whether there is a choice of two pinned messages to add to the menu (the old project also has two actions with two different copywriting)
     */
    val hasDynamicLabel: Boolean
        get() = this == Mark
}
