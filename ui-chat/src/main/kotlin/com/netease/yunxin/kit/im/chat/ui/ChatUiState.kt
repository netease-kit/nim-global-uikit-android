/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import com.netease.yunxin.kit.chatcore.message.ConversationType
import com.netease.yunxin.kit.chatcore.message.MessageGrouper
import com.netease.yunxin.kit.chatcore.message.NIMessage
import androidx.compose.ui.geometry.Rect

/**
 * UI status of the chat page.
 *
 * ##Why [items] is an "assembled" list item rather than the original message
 *
 * Time separation, avatar visibility, sharp corners, and line spacing all depend on adjacent messages**.
 * If calculated in Composable, each row must access the entire list →
 * Any message change will reorganize all rows.
 *
 * Count once in ViewModel, `MessageRow` only reads its own fields.
 * Compose's intelligent reorganization can take effect.
 *
 * @param title Main title of the title bar (single chat = nickname of the other party, group chat = group name)
 * @param subtitle Title bar subtitle (group chat = number of members; single chat is not available because the SDK does not support "typing")
 * @param avatarUrl title bar avatar
 * @param items assembled message list items (**ascending time**, including time separation)
 * @param isLoading Loading for the first time
 * @param isLoadingMore Loading more history
 * @param hasMore whether there is more history
 * @param historyPageCount The number of history pages that have been successfully loaded (used to distinguish only one page from multiple pages of history)
 * @param loadFailed Loading failed (first load)
 */
data class ChatUiState(
    val title: String = "",
    val subtitle: String = "",
    val avatarUrl: String = "",
    val items: List<MessageGrouper.ListItem> = emptyList(),
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val historyPageCount: Int = 0,
    val loadFailed: Boolean = false,
    /** Whether to stop at the bottom of the list (reported by MessageList)*/
    val isAtBottom: Boolean = true,
    /**
     * The **timestamp** that the other party has read (single chat).
     *
     * ## Why store the timestamp instead of the Boolean value of each message?
     *
     * The SDK gives you "the time point when the other party read it", not whether it has been read item by item.
     * Save a number and use `message.createTime <= peerReadTime` to judge when rendering.
     * There is no need to add fields to each message, and there is no need to recalculate in batches whenever the message changes.
     *
     * 0 means "unknown" (not read, or query failed).
     *
     * ## Not applicable to group chat
     *
     * The group chat has been read is "how many people have read it", it depends on the readReceipt of each message. P4-6 Do it again.
     */
    val peerReadTime: Long = 0L,
    /** Single chat SDK `isPeerRead` calibration result (clientId → whether it has been read); empty means it has not been calibrated yet*/
    val peerReadStates: Map<String, Boolean> = emptyMap(),
    /** Session type. Read text is only displayed for single chats, so the UI needs to know*/
    val conversationType: ConversationType = ConversationType.P2P,
    /**
     * Whether the current account is banned in the group chat.
     *
     * Align old projects `ChatUtils.isMute(currentMember, teamInfo)`: only ordinary members will be affected by group ban.
     * Group owners/admins are not affected. Synchronized from shared group profile + member role by `ChatViewModel`.
     */
    val isTeamMuted: Boolean = false,
    /**
     * Reasons for group chat failure: group disbanded/kicked/voluntarily left the group/group does not exist.
     *
     * null means normal; when it is not null, the chat page should pop up and prohibit sending, and the page should be closed after confirmation.
     */
    val teamInvalidReason: TeamInvalidReason? = null,
    /**
     * Long press message (null means no menu is opened).
     *
     * ## Why store the entire message instead of the id?
     *
     * Long press in the menu to **redraw this message** (the blue bubble in the middle of the design draft screen 15),
     * So complete `content`, `isSelf` and other information are required.
     * If only the id is stored, the UI has to go back to the list to find it - one more traversal will make it easier to find it.
     *
     * ## Why not change it to `isMenuOpen`
     *
     * There must be messages in the menu. The two are the same fact, and sooner or later they will be out of sync if split into two fields.
     */
    val menuMessage: NIMessage? = null,
    /**
     * The rectangle in the **screen coordinate system** of the long-pressed message is used to determine where the menu pops up.
     *
     * Store screen coordinates instead of coordinates relative to the list: the list will scroll,
     * The relative coordinates are incorrect after scrolling; and the menu is a floating layer covering the message area.
     * The conversion must use the same coordinate system.
     */
    val menuAnchor: Rect = Rect.Zero,
    /**
     * When the picture group message is long-pressed, it will be sent to the floating layer preview to reuse the complete picture group.
     *
     * Picture groups are uniformly rendered by the group tail in the message list; long-press the pop-up window and cannot regroup it with a single message.
     * Otherwise, the multi-image message will degenerate into a single image, and the size will be inconsistent with the list.
     */
    val menuImageRun: List<NIMessage> = emptyList(),
    /**
     * The message in the picture group that was long pressed (user 2026-12-17).
     *
     * The pop-up preview only shows this one, not the entire `menuImageRun` group——
     * "Two pictures in a row, long press one of them, both pictures will appear in the pop-up window".
     * null means it is not a picture group (or not uploaded), and the preview returns to single rendering by `menuMessage`.
     */
    val menuPressedImage: NIMessage? = null,
    /**
     * Emoticon responses on every message.
     *
     * key is `messageClientId` (not serverId)——
     * Because the message just sent locally does not yet have a serverId, the response must also be displayed on the interface.
     *
     * An empty list of values means "checked, no response", which is distinguished from "not checked":
     * The former does not display the emoticon line, and the latter displays a blank placeholder (to avoid jumping during loading).
     */
    val reactions: Map<String, List<ReactionItem>> = emptyMap(),

    /**
     * Only used for raw projections of records unknown to the Quick Comment protocol.
     *
     * The Unicode of ordinary message text does not exist unknown; unknown extension / wireId is reserved here
     * The raw identity will never be guessed as a certain Unicode, nor will it participate in the number of known emoticons.
     */
    val unknownReactions: Map<String, List<UnknownReactionItem>> = emptyMap(),

    /**
     * Collection of selected message clientIds in multi-select mode.
     *
     * ##Why use Set instead of List
     *
     * Check/cancel has the semantics of "have or not", and Set naturally removes duplication:
     * Clicking the same message twice should not result in two messages.
     *
     * ## Empty set ≠ Not entered into multiple selections
     *
     * When you first enter the multi-select, the set is empty (not checked yet). Therefore, "whether in multi-select mode" must
     * Using a Boolean ([isSelecting]) alone cannot rely on "the collection is not empty" to judge.
     */
    val selectedIds: Set<String> = emptySet(),

    /**
     * Whether it is in multi-select mode.
     *
     * Entry method: Long press the menu and click "Multiple Select".
     * Exit method: Click "Cancel" at the top or press Return after clearing.
     *
     * ## Reason for separation from [selectedIds]
     *
     * See the description of [selectedIds] - the empty set may be "just entered" or
     * "Cancel all", cannot be distinguished by looking at the collection alone.
     */
    val isSelecting: Boolean = false,

    /**
     * Whether the secondary menu expanded by long pressing "More" in the menu is displayed.
     *
     * ## Level 1/Level 2 division (2026-12-08 user specified)
     *
     * | Level | Item |
     * |---|---|
     * | Level 1 (visible by default) | Reply / Forward / Delete / Withdraw / More |
     * | Level 2 (replace level 1 after clicking "More") | Copy / Mark / Multi-select / Favorite / + Others |
     *
     * User's original words: "In the long press menu, the order is: reply, forward, delete, withdraw, more,
     * Click more to show copy mark multiple selection and collection.
     *
     * ## Why is it "replacement" instead of "append"
     *
     * Appending will make the panel grow from 5 items to 10 items, double the height, and extend beyond the space above the anchor point,
     * It can only be moved down as a whole - the "reply" position that the user just saw clearly will jump. Replacement only replaces the content,
     * Panel geometry is completely unchanged.
     *
     * ## Why put it in UI state instead of Composable local
     *
     * The menu must be reset when it is closed. Put it in state, `closeMenu()` will clean everything;
     * Put it in Composable and reset it with `LaunchedEffect(message)`,
     * Then "long pressing the same message again" will not trigger a reset (the key has not changed).
     */
    val menuMoreExpanded: Boolean = false,
    /**
     * Whether the current floating layer **only displays emoticons** and does not display operation items.
     *
     * ## The difference between the two entrances (aligned with the old project)
     *
     * | Operation | Old Project | This Field |
     * |---|---|---|
     * | Long press on message | `showMessagePopMenu` → full menu | false |
     * | Click "+" below the bubble | `showEmojiOnlyPopMenu` → Only emoticons | **true** |
     *
     * Old projects are marked with `ChatPopMenu.reactionOnly` and added in `showEmojiOnly`
     * Set `recyclerView` to GONE.
     */
    val menuEmojiOnly: Boolean = false,
    /**
     * After the expression reply panel is expanded, it is the cumulative downward movement amount (pixels) left above the expression panel.
     *
     * User 2026-12-17: When expanding the emoticon list, if there is insufficient space above it, long press the entire floating layer
     * (Emoji Bar/Message/Operation Panel) Move down to fully display the emoticon panel; keep this after collapsing
     * The accumulated position remains unchanged until cleared when the menu is closed or reopened.
     */
    val menuEmojiPanelShiftDownPx: Int = 0,
)

/** The reason for the group chat failure is used to select the prompt copy corresponding to the old project.*/
enum class TeamInvalidReason {
    DISMISSED,
    KICKED,
    LEFT,
    NO_LONGER_EXISTS,
}

/**
 * An emoticon response on a message (after aggregation).
 *
 * ## Why do we need to aggregate instead of using QuickComment of SDK directly?
 *
 * The SDK provides **one by one**: `{operatorId, index, createTime}`.
 * Three people clicked the same 😂, and the SDK returned three records, but only "😂 3" should be displayed on the interface.
 *
 * ## ⚠️ The operatorId set must be kept, not just count.
 *
 * The bottom layer of the old project `MessageReactionState` is
 * `List<V2NIMMessageQuickComment>` + `LinkedHashSet<operatorId>`.
 *
 * Saving only count will cause miscalculation when "someone else cancels":
 * ```
 * A and B are both clicked ❤ → local count=2
 * If the ADD notification of B is missed (such as disconnection), the local count is still 2 but the collection only has {A}
 * Received A Cancel → count-1 = 1 ← Error! It should be 0 (B is not counted at all)
 * ```
 * The reverse situation is more common: the local count is already too small, and deleting others will also reduce your own.
 *
 * You can never go wrong with collections: cancel = delete the operatorId, and count is the collection size.
 *
 * @param index Stable wireId in UnicodeEmojiCatalog
 * @param operators A collection of accounts that have clicked on this expression (same model in old projects)
 * @param selfId current logged in user, used to count [mine]
 */
data class ReactionItem(
    val index: Long,
    val operators: Set<String>,
    val selfId: String = "",
) {
    /** Number of people = set size, not stored separately to avoid two truths*/
    val count: Int get() = operators.size

    /** Did I order or not?*/
    val mine: Boolean get() = selfId.isNotBlank() && selfId in operators

    /**
     * Convenience construct: only index/count/mine, for testing.
     *
     * Support count placeholder accounts; when mine = true, one of them is replaced by [SELF_PLACEHOLDER].
     * The production code does not use this structure (the real operatorId cannot be obtained).
     */
    constructor(index: Long, count: Int, mine: Boolean) : this(
        index = index,
        operators = when {
            count <= 0 -> emptySet()
            mine -> buildSet {
                add(SELF_PLACEHOLDER)
                repeat(count - 1) { n -> add("u" + n) }
            }
            else -> buildSet { repeat(count) { n -> add("u" + n) } }
        },
        selfId = SELF_PLACEHOLDER,
    )

    private companion object {
        /** "Self" placeholder id for testing/optimistic updates*/
        const val SELF_PLACEHOLDER = "__self"
    }
}

/**
 * Conservative projection of records unknown to Quick Review protocol.
 *
 * Does not carry Unicode guesses; rawIndex + serverExtension are keys that retain original identity.
 */
data class UnknownReactionItem(
    val rawIndex: Long,
    val serverExtension: String?,
    val operators: Set<String>,
    val selfId: String = "",
) {
    val count: Int get() = operators.size
    val mine: Boolean get() = selfId.isNotBlank() && selfId in operators
}
