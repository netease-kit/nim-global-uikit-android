/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import java.util.Locale
import kotlin.math.abs

/**
 * Assemble the message list into "list items that can be directly rendered".
 *
 * Two things are done here:
 * 1. **Anchor time separation** (logical alignment of old projects, see below)
 * 2. **Fan fan grouping** (Determine avatar, nickname, sharp corners, line spacing)
 *
 * ## Why put it in the data layer instead of Composable?
 *
 * If each `MessageRow` calculates "whether I am the same person as the previous one",
 * It has to access the entire list → any message change will reorganize **all rows**.
 *
 * It is completed in one traversal here. `MessageRow` only reads its own fields.
 * Compose's smart reorganization can take effect (only changed rows are reorganized).
 *
 * ## Why is it a pure function?
 *
 * Do not touch the SDK, do not touch the database, and do not read `currentTimeMillis` ([now] is passed in by the caller).
 * Therefore, it is possible to directly measure a single test - the boundary condition of time separation (exactly 5 minutes, crossing zero point) is the most likely to be wrong.
 * It must be measurable.
 */
object MessageGrouper {

    /**
     * Threshold for time separation: **5 minutes**.
     *
     * From the old project `ChatKitUIConstant.SHOW_MESSAGE_TIME_DURATION = 300000`.
     *
     * Note that the judgment is **`>` instead of `>=`**: the interval is exactly 300000ms (5 minutes) **not displayed**.
     * This is the semantics of the old project original text `timeDiff > SHOW_MESSAGE_TIME_DURATION`,
     * It takes 1 millisecond to display.Pay attention to this boundary during testing.
     */
    const val TIME_SEPARATOR_THRESHOLD_MS = 300_000L

    /**
     * List item: either a time separation or a message.
     *
     * Time separation is not a "message" - it does not participate in read, count, search, and multi-select.
     * So use a separate type instead of inserting a fake message into the message list.
     */
    sealed interface ListItem {

        /** stable list key */
        val key: String

        /** time separation */
        data class Separator(
            /** Already formatted text, such as `10month12day 10:37` */
            val text: String,
            /** Corresponding message timestamp, used as key (there will only be one separation at the same time) */
            val timestamp: Long,
        ) : ListItem {
            override val key: String get() = "sep:$timestamp"
        }

        /**
         * A message + its visual grouping information.
         *
         * @param showAvatar Whether to display the sender's avatar.
         * @param showSenderName Whether to display the sender's nickname.
         *
         *   ## The two rules are exactly the same (user decision 2026-12-07)
         *
         *   > If the interval between the first and third posts is greater than five minutes, the avatar will be displayed, otherwise it will not be displayed.
         *
         *   Implementation: `group chat + not self + span from group start > 5 minutes（or speaker changes/first item）`.
         *   See [markRestart] for details - **anchor type**, not adjacent comparison.
         *
         *   | Timeline | Avatar | Nickname |
         *   | --- | --- | --- |
         *   | 10:00 (group head) | Show | Show |
         *   | 10:04 | Do not show | Do not show |
         *   | 10:08 (8 minutes from the top of the group) | **Show** | **Show** |
         *
         *   ## Differences from the old project
         *
         *   - Avatar: The old project `ChatBaseMessageViewHolder.setUserInfo()` sets an avatar for each article.
         *   - Nickname: Old project `ChatBaseMessageViewHolder.java:582-589` `VISIBLE` for each item.
         *
         *   Old projects are not grouped and merged (each line is a complete and independent line), so the display of each line does not affect the look and feel.
         *   This project has been divided into fan groups and narrowed down according to the above new rules.
         *
         *   ⚠️ These two differences are **explicit decisions made by the user**, do not change them back on the grounds of "aligning with old projects".
         *
         * @param tailCorner Whether the bubble has "sharp corners" (4dp inner corner).
         *   Only the **last** of the fan group brought it
         * @param tightTop Whether the top spacing is tightened to 4dp (true if not the first article in the fan group).
         *   Use 12dp when crossing groups
         */
        data class Message(
            val message: NIMessage,
            val showAvatar: Boolean,
            val showSenderName: Boolean,
            val tailCorner: Boolean,
            val tightTop: Boolean,
            /**
             * Does this image need to be rendered separately?(false = merged into the end of the group, rendered empty)
             *
             * ## Why is this tag needed?
             *
             * If the user sends 3 pictures at a time, the SDK will send **3 independent picture messages**.
             * If you draw a 200×150 picture for each line, the chat history will become three lumps.
             * It takes up a lot of screen space and is ugly.The design draft draws them into a column of vertically stacked groups.
             *
             * So here, the consecutive fan pictures are marked, and the UI layer only allows **the last one in the group**
             * renders the entire picture group (it looks forward to all `isContinuation`'s brothers),
             * The first few lines are rendered empty.
             *
             * @see imageRun All images in the group, in ascending order of time
             */
            val isContinuation: Boolean = false,
            /**
             * Is this the **group tail** of the picture group it belongs to?
             *
             * The UI only renders the entire vertical image group here; the rest ([isContinuation])
             * Render to a zero-height placeholder so that the key of `LazyColumn` still exists
             * (You can’t really delete it from the list, otherwise the scroll position, read, and search will be misplaced).
             */
            val isImageRunTail: Boolean = true,
            /**
             * All pictures in the picture group (including yourself) where this message is located, in ascending order of time.
             *
             * When the non-picture message or the picture group only has itself, it is a unigram list containing only itself.
             * The UI layer is **not rendered** when [isContinuation] is true,
             * Use this list when rendering at the end of the group.
             */
            val imageRun: List<NIMessage> = emptyList(),
        ) : ListItem {
            override val key: String get() = message.key
        }
    }

    /**
     * Assemble the list.
     *
     * @param messages message list, **must be in ascending order** ([MessageStore] guaranteed)
     * @param now current time, used for time formatting
     * @param locale The language selected by the user
     * @param patterns time format string
     * @param forwardDetail Merge forwarding detail page mode.
     *
     *   Each detail page displays an avatar and nickname (alignment design draft 413:1486: avatar column + nickname row + bubble),
     *   It is different from the rules of "group chat partners + 5-minute grouping" on the chat page, so it is overridden with a switch here.
     *   [ListItem.Message.showAvatar]/[showSenderName] is true.
     *   The left and right layout of the details page is unified according to the receiving style (avatar left + content right), and the messages you send are also on the left;
     *   The `forwardDetail` switch for `MessageRow` forces `isSelf=false` to take care of this.
     */
    fun group(
        messages: List<NIMessage>,
        now: Long,
        locale: Locale,
        patterns: MessageTimeFormatter.Patterns,
        forwardDetail: Boolean = false,
    ): List<ListItem> {
        if (messages.isEmpty()) return emptyList()

        // First mark which messages require "time separation" and which ones are "group head/group tail".
        // Three linear scans are much more readable than one pass of stuffing all the judgments (and are not slow when N is large).
        val showTime = markTimeSeparators(messages)
        // Avatar/Nickname: Anchor type, compared with the "head of the group who speaks continuously this time" (user decision 2026-12-07)
        val restart = markRestart(messages)
        // Sharp corners/line spacing: adjacent, spaced apart from the "previous" one
        val groupFirst = markGroupFirst(messages)
        val groupLast = markGroupLast(messages)
        val imageRuns = markImageRuns(messages)

        val result = ArrayList<ListItem>(messages.size + 8)
        messages.forEachIndexed { index, message ->
            if (showTime[index]) {
                result += ListItem.Separator(
                    text = MessageTimeFormatter.format(
                        timestamp = message.createTime,
                        now = now,
                        locale = locale,
                        patterns = patterns,
                    ),
                    timestamp = message.createTime,
                )
            }

            val isFirst = groupFirst[index]
            val isSelf = message.isSelf
            // The avatar/nickname is only displayed in group chat messages; it is not displayed in individual chats or by yourself.
            // All messages on the details page (forwardDetail) display avatar + nickname without going through the above filtering.
            val showIdentity = forwardDetail ||
                (!isSelf &&
                    message.conversationType == ConversationType.TEAM &&
                    restart[index])

            result += ListItem.Message(
                message = message,
                // Avatar: group chat partner + will not be displayed repeatedly when the span from the beginning of the group is ≤ 5 minutes
                // (Original text of the rule "If the interval between the first and third items is greater than five minutes, the avatar will be displayed, otherwise it will not be displayed.")
                showAvatar = showIdentity,
                // Nickname: Same rule as avatar (user decision 2026-12-07)
                showSenderName = showIdentity,
                tailCorner = groupLast[index],
                // Not the first item in the group → Tighten the spacing
                tightTop = !isFirst,
                isContinuation = imageRuns[index].isContinuation,
                isImageRunTail = imageRuns[index].isRunTail,
                imageRun = imageRuns[index].run,
            )
        }
        return result
    }

    /**
     * Mark which messages need to display time separation.
     *
     * ## ⚠️ This is the "anchor type", not the "adjacent type"
     *
     * The algorithm of the old project `ChatUtils.updateShowTimeText` is:
     * **Compare the interval with "the one that last displayed the time"**, not with the "previous one".
     *
     * Example: message time `[10:00, 10:04, 10:08]`, the interval between each two is 4 minutes.
     *
     * | Method | 10:00 | 10:04 | 10:08 |
     * | --- | --- | --- | --- |
     * | Adjacent (wrong) | Show | Do not show | **Do not show** (only 4 minutes from 10:04) |
     * | Anchor (pair) | Show | Don't show | **Show** (8 minutes since last shown) |
     *
     * The problem with the adjacent type is: as the user scrolls down, the "last visible time" will become older and older.
     * The most recent stamp next to the message at 10:08 still stops at 10:00, losing the sense of time.
     *
     * So anchor point style must be used.
     */
    private fun markTimeSeparators(messages: List<NIMessage>): BooleanArray {
        val show = BooleanArray(messages.size)
        // The timestamp of the last **display time** message; -1 means there is no anchor yet
        var anchor = -1L

        messages.forEachIndexed { index, message ->
            val createTime = message.createTime
            val needShow = anchor == -1L ||
                abs(createTime - anchor) > TIME_SEPARATOR_THRESHOLD_MS

            show[index] = needShow
            if (needShow) anchor = createTime
        }
        return show
    }

    /**
     * Indicate whether each message is "the first in a fangroup".
     *
     * Judgment of group: **same sender** and **interval from previous message ≤ 5 minutes**.
     *
     * Why do we need to include time conditions: what the same person said half an hour ago and what he said just now,
     * They should not be merged into one group (there may be other people’s messages in between, or they simply haven’t spoken for a long time).
     */
    private fun markGroupFirst(messages: List<NIMessage>): BooleanArray {
        val first = BooleanArray(messages.size)
        messages.forEachIndexed { index, message ->
            first[index] = index == 0 || !isSameGroup(messages[index - 1], message)
        }
        return first
    }

    /**
     * Picture group information: whether this item is a continuation and all pictures in the group it belongs to.
     */
    private class ImageRunInfo(
        /** It is a continuation bar in the group except the first bar → the UI is rendered empty */
        val isContinuation: Boolean,
        /** You are the end of the group → UI renders the entire image group here */
        val isRunTail: Boolean,
        /** All pictures in the group, in ascending order of time */
        val run: List<NIMessage>,
    )

    /**
     * Group **consecutive fan picture messages** into a group.
     *
     * ## Why merge?
     *
     * The SDK can only send one image at a time.If the user selects 3 pictures to send, 3 picture messages will be generated.
     * The timestamps are almost the same and the senders are the same.If each draws his own picture, the screen will be
     * Three 200×150 blocks are stacked together with a 12dp grouping spacing in between——
     * It's a waste of screen, and you can't tell that "this is a one-time post."
     *
     * The design draft draws them as a column of vertically stacked groups (`b-vstack` in Screen 02).
     *
     * ## Judgment conditions (all four must be met)
     *
     * 1. Both are picture messages
     * 2. Same sender, same direction (self/other party)
     * 3. Time adjacent (≤ 5 minutes, multiplexing grouping threshold)
     * 4. **No one else interrupted** - naturally guaranteed by conditions 2 and 3:
     *    As long as another message is inserted in the middle, `messages[i-1]` is no longer a picture.
     *
     * ## The difference with "fan grouping"
     *
     * Fan grouping is **visually loose** (avatars are merged and spacing is tightened);
     * Image combination merging is **structural merging** (multiple messages are drawn into one component).
     * The latter is more radical, so the conditions must be stricter - it must be a "continuous picture",
     * It cannot be "continuous text folder pictures".
     */
    private fun markImageRuns(messages: List<NIMessage>): List<ImageRunInfo> {
        val result = ArrayList<ImageRunInfo>(messages.size)

        var runStart = 0
        while (runStart < messages.size) {
            if (!messages[runStart].content.isImage()) {
                // Non-picture: In a group of its own, only you are in the group
                result += ImageRunInfo(isContinuation = false, isRunTail = true, run = listOf(messages[runStart]))
                runStart++
                continue
            }

            var runEnd = runStart
            while (runEnd + 1 < messages.size &&
                continuesImageRun(messages[runEnd], messages[runEnd + 1])
            ) {
                runEnd++
            }

            val run = messages.subList(runStart, runEnd + 1).toList()
            for (offset in run.indices) {
                result += ImageRunInfo(
                    // Everything except the first group is rendered as empty placeholders.
                    //
                    // Note: The group header also counts as `isContinuation = true` - this is the same as the field name
                    // The literal meaning is slightly different, but the semantic meaning is "this article is not rendered separately."
                    // The real picture group is drawn uniformly by **group tail** (isRunTail),
                    // If you draw one at the beginning of the group and draw the whole group at the end, the pictures will be repeated.
                    isContinuation = offset < run.lastIndex,
                    // Only the end of the group actually renders the entire image group
                    isRunTail = offset == run.lastIndex,
                    run = run,
                )
            }
            runStart = runEnd + 1
        }
        return result
    }

    /**
     * Can two adjacent pictures be merged into the same picture group?
     *
     * Three conditions are indispensable: they are all pictures, the same sender is in the same direction, and the time is adjacent.
     *
     * "No one else interrupts" is naturally guaranteed - this function only compares **adjacent** two items,
     * Once a text message is inserted in the middle, it doesn't get here.
     */
    private fun continuesImageRun(previous: NIMessage, current: NIMessage): Boolean {
        if (!previous.content.isImage() || !current.content.isImage()) return false
        if (previous.senderId != current.senderId) return false
        if (previous.isSelf != current.isSelf) return false
        return abs(current.createTime - previous.createTime) <= TIME_SEPARATOR_THRESHOLD_MS
    }

    /** Mark whether each message is the "last one in the group" - only the last one has a bubble tip */
    private fun markGroupLast(messages: List<NIMessage>): BooleanArray {
        val last = BooleanArray(messages.size)
        messages.forEachIndexed { index, message ->
            last[index] = index == messages.lastIndex ||
                !isSameGroup(message, messages[index + 1])
        }
        return last
    }

    /**
     * Mark whether the **avatar and nickname** are displayed (the two have the same rules, user decision 2026-12-07).
     *
     * ## Rules (original text)
     *
     * > If the interval between the first and third posts is greater than five minutes, the avatar will be displayed, otherwise it will not be displayed.
     *
     * Refined into an algorithm: ** compares the time with "the leader of the group who spoke continuously this time", and if the span is > 5 minutes, it will be redisplayed **.
     *
     * ## ⚠️ This must be "anchor type", not "adjacent type"
     *
     * The old implementation is `isSameGroup(previous item, current item)` - compare two adjacent ones.This misses long spans:
     *
     * | Message | Time | Adjacent (False) | Anchor (True) |
     * | --- | --- | --- | --- |
     * | Group leader | 10:00 | Show | Show |
     * | Article 2 | 10:04 | Not shown (4 points behind) | Not shown (4 points behind group leader) |
     * | Article 3 | 10:08 | **Does not show** (4 points from Article 2) | **Shows** (8 points from top of group) |
     *
     * The user's original words were "Article 1 and Article 3" - clearly ** and the group leader vs. **, so Article 3 must be displayed.
     *
     * Note that the judgment is that **`>` is strictly greater than**: the span is exactly 5 minutes **does not redisplay**.
     * This is consistent with the semantics of [TIME_SEPARATOR_THRESHOLD_MS] on time separations (shown only for `>`).
     *
     * @return Whether each message "restarts a continuous speech" (= to display avatar and nickname)
     */
    private fun markRestart(messages: List<NIMessage>): BooleanArray {
        val restart = BooleanArray(messages.size)
        var anchor: NIMessage? = null

        messages.forEachIndexed { index, message ->
            if (index == 0) {
                restart[0] = true
                anchor = message
                return@forEachIndexed
            }

            val previous = messages[index - 1]
            // Substitution/Change of direction → Must be a new continuous speech segment
            val switchedSpeaker = previous.senderId != message.senderId ||
                previous.isSelf != message.isSelf

            if (switchedSpeaker) {
                restart[index] = true
                anchor = message
                return@forEachIndexed
            }

            // Same person: more than 5 minutes from **group first** → redisplay
            val groupStart = anchor ?: message
            val sinceAnchor = abs(message.createTime - groupStart.createTime)
            if (sinceAnchor > TIME_SEPARATOR_THRESHOLD_MS) {
                restart[index] = true
                anchor = message
            } else {
                restart[index] = false
            }
        }
        return restart
    }

    /**
     * Whether two adjacent items belong to the same group (only used for **bubble corners and line spacing**).
     *
     * ⚠️ Different from the caliber of avatar/nickname: [markRestart] is an anchor point (compared with the first one in the group).
     * Here is the adjacent formula (compared to the previous one).The two are deliberately inconsistent -
     * The sharp corners and spacing describe "whether the two are close to each other", and they should be considered adjacent;
     * The avatar/nickname describes "whether this continuous speech needs to be re-labeled." It depends on how far away from the group leader it is.
     */
    private fun isSameGroup(previous: NIMessage, current: NIMessage): Boolean {
        if (previous.senderId != current.senderId) return false
        // The left and right directions of "self vs other party" in single chat are different, even if the senderId is the same, it will not happen.
        // However, the situation where the same person sends messages continuously in a group chat is the scenario that needs to be merged, and the direction must be the same.
        if (previous.isSelf != current.isSelf) return false
        return abs(current.createTime - previous.createTime) <= TIME_SEPARATOR_THRESHOLD_MS
    }
}
