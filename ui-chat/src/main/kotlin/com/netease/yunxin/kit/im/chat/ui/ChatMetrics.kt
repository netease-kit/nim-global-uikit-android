/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.message.NIMessage

/**
 * **All size constants** for chat pages.
 *
 * ## Why is the whole collection concentrated in this file?
 *
 * The design draft will be added in batches. If the dimensions are scattered among various Composables,
 * Every time you make up a design draft, you have to search for numbers throughout the project and make changes one by one, which is also easy to miss.
 *
 * After concentration: **Update the design draft = Only change this file**, not a single line of structure or logic will be changed.
 *
 * ## Each constant is marked with its source
 *
 * | Mark | Meaning |
 * | --- | --- |
 * | ✅ Design draft | Measured from the absolute coordinates/style of `messages.html`, you can directly letter |
 * | ⚠️ Speculation | The design draft is not drawn, it is derived according to general specifications or derivation, **it will be reviewed when the design draft comes** |
 *
 * The constants of ⚠️ should not be used as the basis for judging the "reduction degree" during the acceptance of real machines——
 * We haven’t gotten the benchmark yet, so we can’t talk about deviations.
 *
 * ## Basis for grouping
 *
 * Sort by "who is responsible", rather than by interface from top to bottom:
 * - [Row] manages the skeleton of the message row (avatar, margin, maximum width)
 * - [Bubble] controls the bubble itself (rounded corners, inner spacing)
 * - [Compose] controls the input field
 *
 * In this way, the corresponding Composable can be directly located when making changes.
 */
object ChatMetrics {

    // ══════════════════════════════════════════════════════════════
    // Message row skeleton (MessageRow)
    // ══════════════════════════════════════════════════════════════

    object Row {

        /**
         * Line left and right margins. ✅ Design draft screen 31: avatar `x=12`, and the right margin of your own bubble is also 12.
         *
         * Previously written 8 is "estimate" - `left:8px` in the design draft is the inner spacing of the container.
         * is not line margin, I read the wrong level. Screen 31 gives 12 directly.
         */
        val HORIZONTAL_PADDING: Dp = 12.dp

        /**
         * The avatar diameter of the message line. ✅ Design draft screen 31: `24×24`, rounded corners 90 (full circle)
         *
         * ## ⚠️ It was 40 before, wrong 16dp
         *
         * 40 is the avatar size of **conversation list** (`conv-ava`), not the message line.
         * The message line is only 24, which is much smaller than the list - because the chat page needs to fit more than a dozen messages on one screen,
         * If the avatar is too large, it will overwhelm the image.
         *
         * ## This value is only used for message lines
         *
         * Confirmed all reference points of `ChatMetrics.Row.AVATAR_SIZE` / `AVATAR_GAP`
         * All inside `MessageRow.kt`; conversation list (44), address book (40),
         * The settings pages (40) each have their own constants and are not affected.
         *
         * So the value can be changed directly here without splitting it into multiple constants according to the scenario.
         */
        val AVATAR_SIZE: Dp = 24.dp

        /**
         * The horizontal distance between the avatar and the bubble. ✅ Design draft screen 31: avatar x=12 width 24 → right edge 36;
         * Bubble x=40 → Spacing = 40 - 36 = **4**
         *
         * The previous 12 was an estimate, causing the bubble to be shifted overall to the right by 8dp.
         */
        val AVATAR_GAP: Dp = 4.dp

        /**
         * The font size of the avatar placeholder text. ✅ Design draft screen 31: 24dp avatar with `fs=10px`
         *
         * ## Why must it be given separately and not in equal proportions?
         *
         * `NIMAvatar` is calculated as `size × 0.32` by default (44dp → 14sp, old project look and feel).
         * The 24dp set of this formula is only 7.7sp - two steps smaller than the design draft, and the letters are squeezed into a ball.
         *
         * Convert the two dimensions of the design draft:
         * - 24dp avatar → 10px, scale **0.42**
         * - 44dp avatar → 14sp, scale 0.32
         *
         * The proportions are different, indicating that the design has been adjusted separately for small avatars (small characters must be relatively larger to be seen clearly).
         * So 10sp is given explicitly here, not as a proportion formula.
         */
        val AVATAR_TEXT_SIZE: Int = 10

        /**
         * Vertical spacing of messages in the same group (sent by the same person consecutively).
         *
         * ✅ Design draft: `b-voice124 { gap: 4px }` - The gap between two voices is 4.
         */
        val GROUP_ITEM_GAP: Dp = 4.dp

        /**
         * Vertical spacing across sets (substitutions, or intervals of more than 5 minutes).
         *
         * ⚠️ Speculation. The block spacing of design draft screen 01 is 183-39-112 = 32,
         * 299-183-112 = 4...the values are inconsistent (because the block heights are different),
         * Unable to reversely solve for uniform group spacing. Temporarily take 12.
         */
        val GROUP_GAP: Dp = 12.dp

        /**
         * The ratio of the maximum bubble width to the "available width".
         *
         * ## 0.94 is calculated by reverse solution, not estimated.
         *
         * Design draft screen 31 (canvas 402dp):
         *
         * ```
         * Available width = 402 - 12(left padding) - 24(avatar) - 4(spacing) - 12(right padding) = 350
         * Measured longest opponent bubble = 330
         * 330 / 350 = 0.943
         * ```
         *
         * So long text takes up to 94% of the available width, leaving 6% on the right (about 20dp).
         * That 20dp is the space left for the sending status icon/read text——
         * If 1.0 is achieved, the right side of the bubble will be squeezed together with the status icon.
         *
         * ## Why not 0.78 (previous value)
         *
         * 0.78 There is no basis for this. It was my original conjecture that was "consistent with WeChat".
         * Consequence: 350 × 0.78 = 273dp, 57dp narrower than the design draft,
         * If a paragraph can fit in two lines in the design draft, it actually needs three lines.
         */
        val BUBBLE_MAX_WIDTH_RATIO: Float = 0.94f

        /**
         * Message bubble has a fixed maximum width.
         *
         * 2026-12-16 Users requested not to continue to use dynamic calculation of screen width/ratio;
         * The unified maximum width is successively set to 330 → 300 → 268 → 288 (user requested 288 on 2026-12-16),
         * All reused from text, quotation, voice, bill, file, merge and forwarding, etc.
         */
        val BUBBLE_MAX_WIDTH: Dp = 288.dp

        /**
         * Send status icon size (circle/red exclamation point on failure).
         *
         * ⚠️ Speculation. The design draft only shows the delivered message, not the sending/failed status.
         */
        val STATUS_ICON_SIZE: Dp = 16.dp

        /**
         * The size of the failed sending icon.
         *
         * ## Value: 16dp, consistent with the read/unread double tick (finally confirmed by user 2026-12-14)
         *
         * Original words from the user: "The failed sending icon is too big, so it needs to be the same size as the read and unread icons."
         *
         * ## Why not 20dp of the old project?
         *
         * The old project `drawable/ic_error.xml` is indeed 20dp, and 20 was taken accordingly in the last round.
         * But ** the status area of the new project is a row of 16dp icons** of "circle → double tick",
         * The failure icon is inserted a circle larger than its neighbor, which is visually very abrupt.
         *
         * This is **User Decision Change**: changed from "Same as the old project (20)" to
         * "Same as the status icon of this project (16)".
         * The 20dp of the old project is established in its own layout and cannot be copied out of context.
         *
         * Now the three are unified: [STATUS_ICON_SIZE] / [FAILED_ICON_SIZE] / [READ_ICON_SIZE] are all 16dp.
         */
        val FAILED_ICON_SIZE: Dp = 16.dp

        /** The distance between the status icon and the bubble. ⚠️ Speculation*/
        val STATUS_GAP: Dp = 6.dp

        /**
         * Read/unread double tick icon size.
         *
         * ✅ `messageStatus` of old project `chat_base_message_view_holder.xml`
         * It is `16dp × 16dp`, consistent with the `icon/read.svg` (viewBox 16) provided by the user.
         */
        val READ_ICON_SIZE: Dp = 16.dp

        /**
         * The distance between the read icon and the message.
         *
         * ✅ Old project: `layout_marginEnd = 3dp` (the right edge of the icon is 3dp from the left edge of the message body).
         */
        val READ_ICON_GAP: Dp = 3.dp

        /**
         * Font size for upload progress percentage.
         *
         * ⚠️ Speculation. The design draft is not in the status of being uploaded.
         * Just the same height as `STATUS_ICON_SIZE` (16) - it occupies the same slot.
         */
        val PROGRESS_FONT_SIZE: Int = 10

        /**
         * The font size of the nickname line in the group chat.
         *
         * ⚠️ Speculation. The design draft is all about single chat, and there is no nickname line for group chat.
         */
        val SENDER_NAME_FONT_SIZE: Int = 12

        /** The distance between the group chat nickname and the bubble. ⚠️ Speculation*/
        val SENDER_NAME_GAP: Dp = 4.dp

        /**
         * System prompt (TIP / NOTIFICATION) font size.
         * ✅ Old project `ChatTipsMessageViewHolder`: `setTextSize(12)`
         */
        const val SYSTEM_TIP_FONT_SIZE: Int = 12
    }

    // ══════════════════════════════════════════════════════════════
    // Bubble
    // ══════════════════════════════════════════════════════════════

    object Bubble {

        /** Bubble fillets. ✅ Design draft: `border-radius: 20px`*/
        val CORNER: Dp = 20.dp

        /**
         * The inner corner radius of the "sharp corner" side.
         *
         * ✅ Design draft: `b-blue { border-radius: 20px 20px 4px 20px }`
         * ——The lower right corner of our bubble is 4, and the other triangles are 20.
         *
         * Note that the design draft is the **lower right corner** (not the upper right corner). Written in the original annotation
         * "The corner where the bubble ends" refers to the position of the "tail" in the direction of the conversation.
         */
        val TAIL_CORNER: Dp = 4.dp

        /** Bubble horizontal spacing. ✅ Design draft: `b-bubble { padding: 8px 12px }`*/
        val PADDING_H: Dp = 12.dp

        /** Longitudinal spacing of bubbles. ✅ Design draft: Same as above*/
        val PADDING_V: Dp = 8.dp

        /** Text font size. ✅ Design draft: `b-bubble { font-size: 14px }`*/
        val TEXT_FONT_SIZE: Int = 14

        /**
         * Text line height.
         *
         * ✅ Design draft: `line-height: 24px`.
         * Use sp instead of dp - when the user enlarges the font size, the line height should also increase.
         * Otherwise multiple lines of text will be crowded together.
         */
        val TEXT_LINE_HEIGHT: Int = 24
    }

    // ══════════════════════════════════════════════════════════════
    // Rich media (pictures/videos/textures) - P4-3 for realistic rendering
    // ══════════════════════════════════════════════════════════════

    object Media {

        // ──────────────────────────────────────────────────────────
        // Picture group (vertical arrangement) - ✅ Design draft "Screen 02" `b-vstack`
        //
        // The design draft only shows 3 pictures, but the real news may be 1 to 9 pictures.
        // Therefore, the following distinguishes between "actual measured values ​​at 3 cards" and "general rules":
        //   1 picture → According to the proportion of the original picture, the maximum size is GROUP_HEIGHT
        //   2 sheets → each FIRST_CARD_HEIGHT, spacing CARD_GAP
        //   3 → FIRST / FIRST / LAST_CARD_HEIGHT
        //   >3 pictures → only render the first 3 pictures, and the remaining number is displayed in the lower right corner
        // ──────────────────────────────────────────────────────────

        /**
         * The overall width of the picture group.
         *
         * ✅ Design draft: `b-vstack { width: 200px }`
         *
         * Note that it is narrower than the maximum width of the text bubble - this is intentional,
         * Leave a right margin for vertical groups, otherwise long images will look boring.
         */
        val GROUP_WIDTH: Dp = 200.dp

        /**
         * The overall height of the picture group at "3 pictures".
         *
         * ✅ Design draft: `b-vstack { height: 535px }`
         *
         * **This value is not a fixed height**, it is just the result of 3 pictures:
         * 150 + 8 + 150 + 8 + 219 = 535.
         * For 1 and 2 pictures, the height is adaptive according to the content.
         */
        val GROUP_HEIGHT: Dp = 535.dp

        /**
         * Height of the 1st and 2nd cards.
         *
         * ✅ Design draft: `b-vcard.v1 { height: 150px }`, `v2 { height: 150px }`
         */
        val FIRST_CARD_HEIGHT: Dp = 150.dp

        /**
         * Height of the 3rd card.
         *
         * ✅ Design draft: `b-vcard.v3 { height: 219px }`
         *
         * ⚠️ 69 higher than the previous two, **not a typo**. The 3rd picture in the design draft is a
         * Uncropped vertical image (original image 199×296, container 219 high, part of the bottom is cropped),
         * The height is based on the proportion of that picture.
         *
         * Implement "3rd picture = group height - first two pictures - spacing" to ensure that the overall value is exactly 535.
         * Instead of hardcoding 219, so that it will not be misaligned when changing the spacing.
         */
        val LAST_CARD_HEIGHT: Dp = 219.dp

        /**
         * Vertical spacing between cards.
         *
         * ✅ Design draft: v1 bottom 150 → v2 top 158, difference **8**;
         * v2 bottom 308 → v3 top 316, difference **8**.
         */
        val CARD_GAP: Dp = 8.dp

        /**
         * Rounded corners for individual cards.
         *
         * ✅ Design draft: `b-vcard { border-radius: 20px }`
         *
         * Note that **every picture has** rounded corners, not just the outermost layer——
         * The three cards in the design draft are three independent rounded rectangles stacked one on top of the other.
         */
        val CARD_CORNER: Dp = 20.dp

        /**
         * Maximum height of a single image (not a group).
         *
         * ⚠️ Presumably, use 260 from the previous version.
         * The design draft does not have the standard of "single superelevation image". The reason for taking 260 is to avoid
         * A long picture takes up the entire screen (actually a 1179×1572 picture takes up 381dp).
         */
        val MAX_HEIGHT: Dp = 260.dp

        // ──────────────────────────────────────────────────────────
        // Voice message —— ✅ Design draft "Screen 04" `b-voice`
        // ──────────────────────────────────────────────────────────

        /**
         * Speech bubble height. ✅ Design draft: `b-voice { height: 48px }`
         */
        val AUDIO_HEIGHT: Dp = 48.dp

        /**
         * Speech bubble **minimum width**: just enough to fit "play button + 8 waveforms + duration".
         *
         * ## Why is it calculated, not copied (2026-12-07 User Decision)
         *
         * User's original words: "Set a minimum width that can display the time button wave according to the elements we want to display.
         * Then calculate the length of different durations in proportion to the maximum and minimum width."
         *
         * So add up the element widths item by item:
         *
         * ```
         * Gap 12 + play button 32 + gap 12 + waveform 44 + gap 12 + duration 22 + gutter 12 = 146
         * ```
         *
         * - **Waveform 44** = 8 bars `(2+4) × 8 − 4 = 44`.
         *   Why 8: less is "not like a waveform"——
         *   ⚠️ The first version provides 4 wires (waveform 24, minimum width 118), but only 2 wires can be drawn on the real machine.
         *   The bubble looks like "play button + a large blank space", which means no waveform is drawn.
         * - **Duration 22** = `0:07` Approximately 22dp (monospaced digits 4 characters) at 14sp
         *
         * This value ensures that ** even the shortest voice can be seen as a "voice bar" ** and will not be crowded into a ball.
         */
        val AUDIO_MIN_WIDTH: Dp = 146.dp

        /**
         * Fixed maximum width of speech bubbles.
         *
         * 2026-12-16 Convergence of the same strategy based on file bubbles: no longer calculated based on screen width ratio.
         * Voice width is mapped between `AUDIO_MIN_WIDTH` and fixed `AUDIO_MAX_WIDTH` only by duration.
         */
        val AUDIO_MAX_WIDTH: Dp = Row.BUBBLE_MAX_WIDTH

        /**
         * The **width limit ratio** of the speech bubble (relative to the maximum width of the text bubble).
         *
         * ## Why no longer use the fixed 327dp (2026-12-07 user decision)
         *
         * User's original words: "Set an upper limit so that the maximum width of the text bubble is not exceeded."
         *
         * It turns out that `AUDIO_MAX_WIDTH = 327.dp` was hard-coded, and the comments also gave the derivation:
         * > `327 = 375 (canvas width) - 8 (line margin) × 2 - 40 (avatar) - 12 (avatar spacing) `
         *
         * The derivation itself is **miscalculated**: `375-8*2-40-12 = 307`, not 327.
         * And all the constants it uses are inconsistent with this project (this project is 402 canvas, 12 lines of margin,
         * 24 avatars, 4 spacing). The result is that the voice can be drawn to 327dp,
         * It is 36dp wider than the maximum width of the native text bubble (290.6dp) and will reach the edge of the screen.
         *
         * In the early days, `bubbleMaxWidth()` was used to obtain the ratio when running; 2026-12-16 according to user requirements
         * Unified to fixed UI constant `AUDIO_MAX_WIDTH = 330dp`, no longer dependent on screen width.
         */
        const val AUDIO_MAX_WIDTH_RATIO: Float = 1.0f

        /** Speech bubble padding (left and right). ✅ Design draft: `padding: 0 12px`*/
        val AUDIO_PADDING_H: Dp = 12.dp

        /**
         * The spacing between play keys, waveforms and duration.
         *
         * ## The design draft is 12, and the user requirement is halved → 6 (2026-12-07)
         *
         * User's original words: "The distance between the voice message play button and the wave is too large and should be reduced by half."
         *
         * Original derivation of design draft screen 16 (bubble 278 wide):
         * ```
         * Play button 12..44 → Waveform 56..214 → Duration 226..266
         * 44→56 = 12, 214→226 = 12, 266→278 = 12, 12 everywhere
         * ```
         * It is really loose visually. The user requested to reduce it by half, so we took **6**.
         *
         * ⚠️ Only reduce the gap** between the elements, and the left and right inner distance [AUDIO_PADDING_H] remains unchanged at 12——
         * The padding is the breath from the edge of the bubble to the content. If it is shrunk, the top edge of the content will appear.
         */
        val AUDIO_GAP: Dp = 6.dp

        /** Play button ** Container ** size (click hot area). ✅ Design draft: `b-vplay { width:32px; height:32px }`*/
        val AUDIO_PLAY_SIZE: Dp = 32.dp

        /**
         * Play button ** icon ** size.
         *
         * ## is 32, not 20 (corrected on 2026-12-08)
         *
         * The viewBox of `audio_message_play.svg` is 32×32, and the triangle is drawn in
         * `x 6.25..25, y 6.25..25.75`, that is, the graphic occupies 59%×61% of the viewBox.
         *
         * **This 59% is not "blank space", it is the padding of the icon design itself** ——
         * This is the same as the fact that graphics only account for 18 out of 24 Material icons.
         * So when the viewBox is rendered at its original size of 32, the triangle naturally falls at 18.75×19.5.
         *
         * ⚠️ Before writing 20, the original meaning is "determine the size according to the actual range of the figure",
         * As a result, the triangle is only 11.7dp, which is 40% smaller than the design draft and looks like a small dot.
         */
        val AUDIO_PLAY_ICON_SIZE: Dp = 32.dp

        /** Height of corrugated container. ✅ Design draft: `b-vwave { height: 32px }`*/
        val AUDIO_WAVE_HEIGHT: Dp = 32.dp

        /** Width of a single wave bar. ✅ Design draft: `b-vwave i { width: 2px }`*/
        val AUDIO_WAVE_BAR_WIDTH: Dp = 2.dp

        /** The spacing between wave columns. ✅ Design draft: `b-vwave { gap: 4px }`*/
        val AUDIO_WAVE_GAP: Dp = 4.dp

        /** Minimum height of corrugated column. ✅ The height of the design draft is 4~18*/
        val AUDIO_WAVE_MIN_BAR: Dp = 4.dp

        /** Maximum height of corrugated column. ✅The upper limit of design draft column height is 18*/
        val AUDIO_WAVE_MAX_BAR: Dp = 18.dp

        /**
         * Duration text font size.
         *
         * ✅ Original speech bubble text for design draft screen 16/17:
         * `font-size: 14px; line-height: 26px; color: #FFFFFF`
         * The original number 12 was copied from elsewhere and is too small.
         */
        val AUDIO_TIME_FONT_SIZE: Int = 14

        /**
         * Speech bubble width: **Linear mapping between [minimum width, maximum width] according to duration**.
         *
         * ## The 278 in the design draft is just a display value (2026-12-07 user clear)
         *
         * User’s original words:
         * > "The only anchor point of the design draft is 7 seconds = 278 is locked, and it reaches the upper limit in about 8 seconds.
         * > The design draft only gives you a display UI, not business logic.
         * > Now set a minimum width that can display the time button wave according to the element we want to display,
         * > Then calculate the lengths of different durations in proportion to the maximum and minimum widths. "
         *
         * So no longer take 7 seconds = 278 to reverse the solution slope (in this case, 8 seconds will reach the upper limit, and long speech will have the same width,
         * No distinction at all). Change to business rules:
         *
         * ```
         * t = clamp(seconds / 60, 0, 1) // The duration is normalized, 60 seconds is full
         * width = minimum width + (maximum width - minimum width) × t
         * ```
         *
         * ##Why is 60 seconds the full scale?
         *
         * `ChatMetrics.Voice.MAX_DURATION_MS = 60_000` - the recording limit is 60 seconds
         * (see `ChatMetrics.Voice`). Use the upper limit as a full scale to ensure that any legal length of speech is guaranteed
         * It can all be reflected in the width**, and there will be no "40 seconds and 60 seconds are the same width".
         *
         * ## Both ends come from actual element measurements
         *
         * - Minimum: [AUDIO_MIN_WIDTH] = 118, which can fit the play button + 4 waveforms + duration
         * - Maximum: the maximum width of the text bubble `bubbleMaxWidth()`, without overflowing the screen
         *
         * No more hard-coded anchor points in the middle - change either end and the entire curve will automatically change.
         *
         * @param durationMs duration (milliseconds)
         * @param maxWidth maximum width, pass `bubbleMaxWidth()`
         */
        fun audioWidth(durationMs: Long, maxWidth: Dp = AUDIO_MAX_WIDTH): Dp {
            // Rounded to seconds: 4.6 seconds and 5.0 seconds should look the same width,
            // Sub-second interpolation is visually indistinguishable
            val seconds = ((durationMs + 500) / 1000).coerceAtLeast(1)

            val min = AUDIO_MIN_WIDTH.value
            val max = maxWidth.value * AUDIO_MAX_WIDTH_RATIO

            // When the upper limit is smaller than the lower limit (extremely narrow screen), return directly to the lower limit to avoid calculating negative growth.
            if (max <= min) return AUDIO_MIN_WIDTH

            // Normalization: **1 second and less → minimum**, full scale → maximum.
            //
            // Use (full scale - 1) instead of full scale in the denominator: let 1 second fall exactly on the minimum width.
            // If you use sec/60, you get 121.5 for 1 second (3.5dp more than the minimum width),
            // Visually, the "shortest voice" is a little fatter than the "shortest width", which is meaningless.
            val t = ((seconds - 1f) / (AUDIO_FULL_SCALE_SECONDS - 1f)).coerceIn(0f, 1f)
            return (min + (max - min) * t).dp
        }

        /**
         * The full-scale duration of the width map in seconds.
         *
         * Take the recording upper limit of 60 seconds: In this way, "how long it can be recorded" and "how wide it can be drawn" are in the same range.
         * Every second difference can be seen in width.
         */
        private const val AUDIO_FULL_SCALE_SECONDS = 60f

        // ──────────────────────────────────────────────────────────
        // stickers
        // ──────────────────────────────────────────────────────────

        /** Texture container size. ✅ Design draft: `b-sticker { width: 48px; height: 48px }`*/
        val STICKER_SIZE: Dp = 48.dp
    }

    // ══════════════════════════════════════════════════════════════
    // Time Separator
    // ══════════════════════════════════════════════════════════════

    object Time {

        /** Time text font size. ✅ Design draft: `b-date { font-size: 11px }`*/
        val FONT_SIZE: Int = 11

        /**
         * Leave space above and below the time separation.
         *
         * ⚠️ Speculation. The design draft `b-date` has `line-height: 18.7px`,
         * But the upper and lower margin/padding are not directly marked.
         */
        val VERTICAL_PADDING: Dp = 8.dp
    }

    // ══════════════════════════════════════════════════════════════
    // Page structure (ChatScreen)
    // ══════════════════════════════════════════════════════════════

    object Screen {

        /** Header height. ✅ Design draft messages-standalone screen 01: head t=61 h=60*/
        val HEADER_HEIGHT: Dp = 60.dp

        /**
         * Click hotspot for the header button (Back/More).
         *
         * ✅ Design draft: `FRAME 44×44`, return key `@ l=16`, more key `@ l=342`.
         *
         * ⚠️ When using this value, `requiredSize` must be configured, but `size` cannot be configured:
         * `size(44.dp)` will be expanded by Compose's minimum touch target (48dp),
         * The measured hot zone on the real machine has changed to 48dp, the right inner distance has shrunk from 16 to 14, and the entire button has moved 2dp to the left.
         */
        val HEADER_ACTION_SIZE: Dp = 44.dp

        /**
         * The space between the two buttons "Audio Call/Video Call" in the single chat title bar.
         *
         * ## Change History
         *
         * - initially 8 (common spacing between adjacent icon buttons in Material)
         * - 2026-12-11: "The distance between the two buttons on the right is also set to 0" → **0**
         *
         * ## 0 Consequence Description
         *
         * The two hot zones become adjacent 44+44 = 88dp contiguous areas.
         * The hot zone itself is round, but the **click area is square** - two square hot zones are connected,
         * The dividing line falls exactly in the gap between the two circles, and the actual probability of accidental contact is very low.
         */
        val HEADER_CALL_GAP: Dp = 0.dp

        /**
         * The diameter of the avatar to the left of the header column title.
         *
         * ✅ Design draft screen 01: `INSTANCE 40×40 @ l=72`.
         *
         * ⚠️ It was once written as 44 - that was using the **hot area** of the return key as the avatar.
         * In the design draft, the two are adjacent but different: return hot area `l=16 w=44` (right edge 60),
         * Avatar `l=72 w=40` (left edge 72), 12dp spaced in the middle.
         */
        val HEADER_AVATAR_SIZE: Dp = 40.dp

        /** The font size of the header column title. ✅ Design draft: `conv-name { font-size: 14px; font-weight: 600 }`*/
        val HEADER_TITLE_FONT_SIZE: Int = 14

        /**
         * Horizontal padding of header bar.
         *
         * ⚠️ From 2026-12-11 **only for right side** (call/more button).
         * Use [HEADER_PADDING_START] on the left instead, see below.
         * This name is retained so as not to change the existing behavior on the right side - right side welt 16 is correct.
         */
        val HEADER_PADDING_H: Dp = 16.dp

        /**
         * Left padding of header bar = **Left padding of return button**.
         *
         * ## User 2026-12-11 Article 2
         *
         * > "The distance between the return button on the chat page and the left margin is uniformly set to the same left margin as the avatar receiving messages**"
         *
         * The left margin of the receiving message avatar is `ChatMetrics.Row.HORIZONTAL_PADDING` (= 12dp).
         * So the same value is taken here, ** is not a coincidence, it is the same number **:
         * The return button in the header bar and the avatar in the message line should be on the same vertical line, and the left edge of the entire page should be aligned.
         *
         * ##Why no longer reuse HEADER_PADDING_H
         *
         * That value is 16, and the right side must be retained; when the left and right share a constant, changing the left side will necessarily move the right side.
         */
        val HEADER_PADDING_START: Dp = Row.HORIZONTAL_PADDING

        /**
         * The distance between the right edge of the return button (hot area) → the left edge of the avatar.
         *
         * ## Change history (this value has been changed four times, be sure to read it clearly)
         *
         * - initially 12
         * - 2026-12-11 AM: "The distance between the avatar and the return button is 24dp" → 24
         * - 2026-12-11 PM: "Reduce the spacing by half" → 12
         * - 2026-12-11 PM: "Set spacing to 0" → **0**
         *
         * ## Why 0 is reasonable
         *
         * The returned hotspot itself is 44dp wide and the icon 24dp **centered**,
         * So there is (44-24)/2 = 10dp of white space on either side of the hot zone.
         * When passing 0, there is still about 10dp of breath visually from "arrow to avatar".
         * They will not really stick together; while the click hot areas are connected, there will be no dead areas that cannot be clicked.
         *
         * This record is kept because this value has been adjusted repeatedly.
         * Next time someone moves it, you can see at a glance that the current value has been confirmed.
         */
        val HEADER_BACK_TO_AVATAR_GAP: Dp = 0.dp

        /**
         * The space between the bottom edge of the message list and the top edge of the input area.
         *
         * User 2026-12-07 requested: 16dp.
         *
         * Function: The last message should not be close to the input box, leaving visual breathing space for "typing".
         */
        val LIST_TO_COMPOSER_GAP: Dp = 16.dp
    }

    // ══════════════════════════════════════════════════════════════
    // Input field (Composer, P4-3 implementation)
    // ══════════════════════════════════════════════════════════════

    object Composer {

        /** The total height of the input field (single line). ✅ Design draft: `composer { height: 72px }`*/
        val HEIGHT: Dp = 72.dp

        /**
         * The actual value of the total height of the input field (single-line) minus the bottom reduction.
         *
         * ## 62dp = 72 − 10 (2026-12-08 user requested "minus 10dp from the bottom")
         *
         * ⚠️ Cannot use the writing method of "keep 72 + add padding(bottom)".
         * Actual measurement: `heightIn(min = 72)` will first expand the container to 72,
         * The capsule is vertically centered in it, and then stacking padding will only push the entire input area higher.
         * The distance from the capsule to the bottom of the screen has not changed at all (the actual measurement is still 54.6dp).
         *
         * The correct way is to directly reduce min by 10: the container is 62 high and the capsule is 40 in the center →
         * The upper and lower parts are 11 each, 5+5 less than the original, plus the less part at the bottom,
         * There is exactly 10dp less from the bottom of the capsule to the bottom of the screen.
         *
         * Only the visual position of the bottom is changed, and the breathing feeling of the top is not changed: the top is still affected by
         * [Screen.LIST_TO_COMPOSER_GAP] 16 protection.
         */
        val HEIGHT_COMPACT: Dp = 62.dp

        /** Capsule input box size. ✅ Design draft: `comp-pill { width: 351px; height: 40px }`*/
        val PILL_HEIGHT: Dp = 40.dp

        /** Capsules have rounded corners. ✅ Design draft: `border-radius: 20px`*/
        val PILL_CORNER: Dp = 20.dp

        /** Capsule inner distance. ✅ Design draft: `padding: 0 4px`*/
        val PILL_PADDING_H: Dp = 4.dp

        /** The left and right margins of the input field. ✅ Design draft: `composer { padding: 0 12px }`*/
        val PADDING_H: Dp = 12.dp

        /** Send key size (input state). ✅ Design draft: `width: 48px; height: 32px`*/
        val SEND_BUTTON_WIDTH: Dp = 48.dp

        /** Send key height. ✅ Design draft: Same as above*/
        val SEND_BUTTON_HEIGHT: Dp = 32.dp

        /** Diameter of left emoticon key. ✅ Design draft: `comp-emoji { width: 32px; height: 32px }`*/
        val EMOJI_BUTTON_SIZE: Dp = 32.dp

        /** Icon size inside the emoticon button. ✅ Design draft screen 01: 20×20 centered on 32 circles*/
        val EMOJI_ICON_SIZE: Dp = 20.dp

        /** Enter text font size. ✅ Design draft: `comp-hint { font-size: 14px }`*/
        val TEXT_FONT_SIZE: Int = 14

        /** Send key rounded corners. ✅ Design draft: `border-radius: 20px`*/
        val SEND_BUTTON_CORNER: Dp = 20.dp

        /** Enter the text line height. ✅ Design draft: `comp-hint { line-height: 24px }`*/
        val TEXT_LINE_HEIGHT: Int = 24

        /**
         * The upper and lower padding of the text area in the capsule.
         *
         * User 2026-12-15: "The distance between the text and the border is too close after the message is wrapped."
         *
         * Derivation basis: single row capsule 40dp, row height 24dp, natural white space = (40−24)/2 = **8dp**.
         * After the line break, the capsule is raised by the text, and this 8dp disappears → multi-line text is attached to the lower edge.
         * Add the same 8dp to the input area, and the visual breathing of single line/multiple lines should be consistent.
         *
         * Overflow check: 5 rows full height = 24×5 + 8×2 = 136 = [maxPillHeight], no overflow.
         */
        val PILL_PADDING_V: Dp = 8.dp

        /**
         * Horizontal spacing of the three icons on the right.
         *
         * ✅ Design draft screen 01 actual measurement: attachment container 286..310, voice 322..346, plus sign 358..382,
         * The distance between the inner edges of adjacent containers is **12**.
         *
         * ⚠️ The previously written 18 was calculated from "visual center to center"; after the container was changed back to the 24 width of the design draft,
         * The edge spacing is 12, and the two cannot be mixed.
         */
        val ACTION_ICON_GAP: Dp = 12.dp

        /**
         * The **hot zone container** size for the single icon on the right.
         *
         * ✅ v4 new draft screen 01/12/18: three 24×24 containers in the icon group,
         * Relative to group starting point l = 4 / 40 / 76 (step 36),
         * 8 above and below the capsule (exactly centered in a 40 high capsule).
         *
         * ⚠️ Cannot use 32 width or 40 height: 32 width will move the whole group to the left,
         * 40 high will make the icon bottom instead of centered.
         */
        val ACTION_ICON_BOX: Dp = 24.dp

        /**
         * The icon group on the right and the blank space on the right inner side of the capsule.
         *
         * ## 16dp (v4 new draft actual test, revised on 2026-12-08)
         *
         * ✅ v4 new draft screen 01/12/18 **Three screens are completely consistent** Actual measurement values:
         * ```
         * Capsule 378×40 @ l=12 → right edge 390
         * Icon group 104×32 @ l=270 → right edge 374
         * Right padding = 390 − 374 = 16
         * ```
         *
         * ## There are **three** 24×24 icons in the group
         * ```
         * l=4 → 4..28
         * l=40 → 40..64 steps 36 = 24 + 12 pitches
         * l=76 → 76..100 group width 104 = 100 + 4 right margin
         * ```
         *
         * ⚠️ I wrote 8 before, based on the "right group right edge 382" of the old draft. The new draft changed it to 374.
         */
        val ACTION_GROUP_END_PADDING: Dp = 16.dp

        /**
         * The space between the placeholder text and the emoticon button.
         *
         * ✅ Design draft screen 01: The right edge of the expression container is relative to the capsule 36, and the left edge of the placeholder text is 40 → interval 4.
         */
        val HINT_START_GAP: Dp = 4.dp

        /**
         * The display width and height of the attachment icon.
         *
         * ✅ Design draft: `comp-right .comp-act:nth-child(1) { width: 20px; height: 18px }`
         * And the icon viewBox is 19 × 18.19 - the aspect ratio is close to 1, and it is displayed as 20 × 18.
         */
        val ATTACH_ICON_WIDTH: Dp = 20.dp

        /** Attachment icon display height. ✅ Design draft: Same as above*/
        val ATTACH_ICON_HEIGHT: Dp = 18.dp

        /** Voice icon display width. ✅ Design draft: `nth-child(2) { width: 16px; height: 19px }`*/
        val VOICE_ICON_WIDTH: Dp = 16.dp

        /** Voice icon display height. ✅ Design draft: Same as above*/
        val VOICE_ICON_HEIGHT: Dp = 19.dp

        /** Add icon size. ✅ Design draft: `nth-child(3) { width: 20px; height: 20px }`*/
        val PLUS_ICON_SIZE: Dp = 20.dp

        /**
         * The maximum number of rows of capsules when inputting multiple rows.
         *
         * ⚠️ Speculation. The design draft gives two heights of 92 and 100 (corresponding to different numbers of rows).
         * But "maximum number of lines" is not marked. Taking 5 rows is common practice.
         */
        val MAX_LINES: Int = 5

        /**
         * Maximum height of capsules: 40 per row + number of extra rows × row height.
         *
         * Why write it as a function instead of a constant:
         * It depends on [MAX_LINES] and [TEXT_LINE_HEIGHT],
         * Written as a function to ensure that the result will automatically change when any one of them is changed.
         */
        fun maxPillHeight(): Dp =
            PILL_HEIGHT + ((MAX_LINES - 1) * TEXT_LINE_HEIGHT).toFloat().dp
    }

    // ══════════════════════════════════════════════════════════════
    // Expression panel (P4-4d)
    // ══════════════════════════════════════════════════════════════

    /**
     * Long press the menu "+" to expand the complete expression panel (design draft screen 18).
     *
     * ## Geometry (all from the first sub-block in the `378×656` container of screen 18)
     *
     * ```
     * Panel 378×240 rounded corners 28 white background
     *  ├ Top shortcut row 354×40 @ (12,8) ← 6 commonly used expressions + right close button
     *  ├ Divider 354×0 @ (12,56)
     *  └ Grid 354×168 @ (12,64)
     *      7 columns × 8 rows = 56, slot 40×40, icon 32×32 centered (offset 4)
     *      Column step 52, row step 52 (slot 40 + spacing 12)
     * ```
     *
     * NOTE: The panel only holds **56**, not all 112.
     * Rest by scrolling (grid area height 168 = 3 rows visible, rest by scrolling).
     * This is the actual measurement of screen 18: the grid container 354×168 only holds 3 rows, but there are 8 rows of data in the node
     * → Description is a **scrollable** 8 lines of content.
     */
    object EmojiPanel {

        // ── Panel body ─────────────────────────────────────────
        // ✅ Design draft HTML screen 18: `378×240, border-radius:28px, background:#FFFFFF`

        /** Panel width*/
        val WIDTH: Dp = 378.dp

        /**
         * Panel height.
         *
         * ## 180dp (2026-12-08 user request)
         *
         * Original 240 = top padding 4 + shortcut line 40 + gap 8 + divider 1 + gap 7 + grid 168 + bottom margin 12.
         *
         * User request: "Remove the shortcut emoticons in the first row, the icons behind them, and the dividing line below.
         * The height also removes the height of this part."
         *
         * Removed part: 4 (shortcut line top) + 40 (shortcut line) + 8 (to divider) + 1 (separator) + 7 (to grid)
         * = **60**, so 240 − 60 = **180**.
         *
         * The visible height of the grid subsequently changed from 168 → 180 - leaving white space at the top and bottom, revealing nearly half a row more.
         */
        val HEIGHT: Dp = 180.dp

        /** Panel rounded corners*/
        /** Panel rounded corners. ✅ Design draft HTML screen 18: `border-radius: 28px` (not affected by the adjustment on 2026-12-09)*/
        val CORNER: Dp = 28.dp

        /** Content left and right padding. ✅ Screen 18: Content area `@ l=12`, width 354 = 378 - 24*/
        val CONTENT_PADDING_H: Dp = 12.dp

        // ──Shortcut ─────────────────────────────────────────

        /**
         * The distance between the shortcut row and the top edge of the panel.
         *
         * ## 4dp (2026-12-08 user request halved)
         *
         * ✅ Screen 18 was originally `@ t=8`.
         * User's original words: "The distance between the emoji panel and more panels and the input box has been reduced by half."
         * 8 → **4**.
         */
        val QUICK_ROW_TOP: Dp = 4.dp

        /**
         * Put a few emoticons in the shortcut bar.
         *
         * ✅Screen 18: Quick row 354 widened by 7 spaces (40 wide, step 52.33),
         * The last box is "More", so the number of expressions is **6**.
         */
        const val QUICK_SLOT_COUNT = 6

        // ── Divider line ─────────────────────────────────────────

        /** The gap between the shortcut line and the separator line. ✅ Screen 18: Shortcut line `@ t=8` Height 40 → Divider `@ t=56`*/
        val DIVIDER_TOP_GAP: Dp = 8.dp

        /** Divider line thickness*/
        val DIVIDER_HEIGHT: Dp = 1.dp

        /** The gap between the divider and the grid area. ✅ Screen 18: Divider t=56 → Grid `@ t=64`*/
        val GRID_TOP_GAP: Dp = 7.dp

        // ── Grid ────────────────────────────────────────────

        /** Number of columns. ✅ Screen 18: `354` widened by 7 blocks, `(354-40)/6 = 52.33` step*/
        const val COLUMNS = 7

        /** Number of rows. ✅Screen 18: grid area height 168, `(168+2)/42 = 4` rows*/
        const val ROWS = 4

        /** Single size*/
        val SLOT_SIZE: Dp = 40.dp

        /** Grid rounded corners (feedback bottom of selected/clicked state)*/
        val SLOT_CORNER: Dp = 8.dp

        /**
         * Grid **Row Step** (grid 40 + row spacing).
         *
         * ## 52dp (v4 new draft, revised on 2026-12-08)
         *
         * ✅ v4 new draft screen 18 measured grid top value:
         * ```
         * 468 → 520 → 572 → 624
         * The difference is always 52
         * ```
         *
         * Inverse: grid 40 + **line spacing 12 = 52**.
         *
         * ⚠️ In the last round, I wrote `ROW_GAP = 2` according to the old draft, which flattened the entire panel:
         * 4 rows only occupy 166 height (should be 3×52 + 40 = 196),
         * And it is completely inconsistent with the `354×168` grid area of the design draft.
         *
         * Note: **The line spacing of 12 is the same as the column spacing of 12** (column step is also 52),
         * Description is for a standard 12dp grid.
         */
        val ROW_STEP: Dp = 52.dp

        /** Line spacing = row step − cell height. The reverse result is 12; on 2026-12-16, the line spacing is halved to 6.*/
        val ROW_GAP: Dp = 6.dp

        /**
         * Column spacing.
         *
         * ✅ v4 new draft screen 18: Column l = 0, 52, 104 ... step 52, grid 40 → **Column spacing 12**.
         *
         * Same as [ROW_GAP], forming a standard 12dp grid.
         */
        val COLUMN_GAP: Dp = 12.dp

        /**
         * Total height of grid area.
         *
         * ✅ v4 new draft screen 18: `left:12px; top:64px; width:354px; height:168px`
         *
         * Calculation: 4 rows = `40 + 52×3 = 196`? Not equal to 168.
         * Description 168 is the **visual area height**, part of the 4th row is cut off (scrolling container),
         * The `overflow:hidden` of the design draft is exactly for this purpose.
         * In the code, [ROWS] × [ROW_STEP] is used to calculate the actual content height, and then the visual height of 168 is applied.
         */
        /**
         * Grid visible height.
         *
         * ## 119 = 180 − 4 (top padding) − 1 (separator) − 56 (tab)
         *
         * ⚠️ It turns out that writing 148 is **wrong**: 4 + 148 + 1 + 56 = 209 > 180,
         * The grid will be cropped by the panel by 29dp, leaving only half of row 3 exposed. Single test
         * `The height of the expression panel must accommodate the grid and bottom tab`.
         */
        val GRID_HEIGHT: Dp = 139.dp

        /**
         * The distance of the grid area from the top edge of the panel.
         *
         * After the shortcut lines are removed, the grid will be directly pushed to the upper edge of the panel - but a little sense of breathing needs to be retained.
         * Take the top padding of the original shortcut line **4dp** (not 0).
         */
        val GRID_TOP_PADDING: Dp = 4.dp

        // ── Bottom tab (2026-12-08 user request, refer to screen 16)────────────

        /**
         * Bottom tab bar height.
         *
         * ✅ Screen 16: Three tab icons 24×24 located at `x=28 / 92 / 156`, `y=16` (relative to the tab bar).
         * Icons 16~40, leaving 16 at the top and bottom → **Bar height 56** (consistent with the bottom bar of the common IM input area).
         *
         * ⚠️ There is only one tab left, the icon is not centered but to the left (x=28 is the first position)——
         * This is intentional: there is no need to rearrange when adding stickers/more tabs in the future, and the starting point of the icon remains unchanged.
         */
        val TAB_BAR_HEIGHT: Dp = 36.dp

        /** tab icon size. ✅ Screen 16: 24×24*/
        val TAB_ICON_SIZE: Dp = 24.dp

        /** The distance of the first tab from the left. ✅ Screen 16: icon `x=28`, icon 24 wide → center 40*/
        val TAB_FIRST_START: Dp = 28.dp

        /** Step between tabs. ✅ Screen 16: `28 → 92 → 156`, step 64*/
        val TAB_STEP: Dp = 64.dp

        // ── Elements in the grid ────────────────────────────────────────

        /** Emoticon rendering size (grid 40, leaving 4 margins → 32)*/
        val EMOJI_SIZE: Dp = 26.dp

        /** Emoticon font size. `EmojiText` pushes the side length according to lineHeight, 32 is aligned with EMOJI_SIZE*/
        const val EMOJI_FONT_SIZE = 26

        /** "More" key icon size. ✅ Screen 18: `26.17×26.17`*/
        val MORE_ICON_SIZE: Dp = 26.dp

        /** Font size of delete key ⌫*/
        const val DELETE_FONT_SIZE = 20

        // ══════════════════════════════════════════════════════
        // The following fields serve **Emoji Panel for long press menu** (reaction system, `menu/EmojiPanel.kt`)
        //
        // ⚠️ and the input area emoticon panel are **two different things**:
        // - Input area and quick comments: share UnicodeEmojiCatalog, system font drawing
        // Both share the geometry set of "378 width / 240 height / 28 rounded corners / 7 columns / 40 cells".
        // So they are placed in the same object; but the internal spacing is different, and each uses its own field.
        // ══════════════════════════════════════════════════════

        /** Long press the horizontal padding of the menu panel*/
        val PADDING_H: Dp = 12.dp

        /** Long press the shortcut row height at the top of the menu*/
        val QUICK_ROW_HEIGHT: Dp = 40.dp

        /** Long press the offset of the shortcut row at the top of the menu relative to the top of the panel*/
        val TOP_OFFSET: Dp = 89.dp

        /** Long press to shrink the menu panel horizontally relative to the screen*/
        val HORIZONTAL_INSET: Dp = 12.dp

        /** Long press the menu grid step (grid + spacing)*/
        val SLOT_STEP: Dp = 52.dp

        /** Long press the icon size in the menu grid*/
        val ICON_SIZE: Dp = 32.dp
    }

    // ══════════════════════════════════════════════════════════════

    /**
     * Full screen video playback page.
     *
     * ## ⚠️ The design draft does not have this screen
     *
     * messages-standalone 33 There is no "video playback page" on the screen.
     * The v4 list marks "Send Video" as [Basic], and playback is an integral half of it——
     * If you can post it but can't read it, it means you haven't done it yet.
     *
     * ## Business behavior alignment old project `SimpleVideoPlayer`
     *
     * Player logic of the old project (rewritten with Compose, not copying the code):
     *
     * | Behavior | Old Project | Here |
     * | --- | --- | --- |
     * | Play/Pause | `playVideo` / `resumeVideo` / `pauseVideo` | [VideoPlayer] Concept of the same name |
     * | Progress bar | `videoProgress` + `videoTotalTime` | Same as |
     * | Control automatically hides | `playerProgressAutoHide` (3 seconds) | Same as |
     * | Finished | Show replay button | Same as |
     * | Full screen | `initVideoSize` (adapted according to video ratio) | Same as |
     *
     * ## The layout is derived based on the project Token
     *
     * The playback page is full-screen with black background, and the controls are in white. Just change this object when you design the screen.
     */
    /**
     * The special size of the **expression panel** (`ReactionDetailPanel`) expanded in the long press menu.
     *
     * ## Why not reuse [EmojiPanel]
     *
     * [EmojiPanel] is also used by the `ComposerEmojiPanel` of the **input field**.
     * 2026-12-09 The user only requested to reduce the expression "inside the pop-up window".
     * Directly changing the shared constant will also change the input field panel - that is not what the user wants.
     *
     * So here is a separate set: the container size (width/height/rounded corners/padding) is consistent with [EmojiPanel],
     * **Only reduce the emoticon slot and icon to 2/3**.
     *
     * ## Reduced value (design draft × 2/3, rounded)
     *
     * | item | design draft | now |
     * |---|---|---|
     * | slot | 40 | **27** |
     * | icon | 32 | **21** |
     * | Quick row height | 40 | **27** |
     *
     * After the slot is reduced to 27, **8 columns** can be placed in the same row (27×8 + spacing×7 = 328 < content width 354),
     * Denser than the original 7 columns, in line with the user's intuition of "the expression becomes smaller".
     */
    object ReactionPanel {

        /** Panel width (consistent with [EmojiPanel.WIDTH])*/
        /**
         * The left and right margins of the pop-up window (from the edge of the pop-up window to the edge of the screen).
         *
         * ## 6dp (user 2026-12-09 "The left and right spacing of multi-line expressions is reduced by half")
         *
         * The original implementation borrows `EmojiPanel.HORIZONTAL_INSET = 12`, but the width is fixed at 378,
         * 30dp beyond right on 360 screens.
         *
         * Now the width is changed to adaptive:
         * ```
         * Width = screen width − 6×2 = screen width − 12
         * 360 screen → 348, leaving 6dp on each side
         * ```
         */
        val HORIZONTAL_INSET: Dp = 12.dp

        /**
         * Pop-up window **Design Basis** width (378dp @ 402dp screen).
         *
         * ## ⚠️ Actual width changed to adaptive (2026-12-09)
         *
         * Previously, 378 was used as a fixed width. On a 360dp screen, **the right side exceeds 30dp**
         * (378 > 360), a piece of the pop-up window is cut off.
         *
         * Now actual width = `screen width − 2 × HORIZONTAL_INSET`,
         * This constant is only used as the "return value when there is no constraint".
         */
        val WIDTH: Dp = 354.dp

        /** Panel height (consistent with [EmojiPanel.HEIGHT])*/
        val HEIGHT: Dp = 180.dp

        /** Panel rounded corners*/
        /**
         * The emoticon list pop-up window has rounded corners.
         *
         * ## 28 → **4** (User 2026-12-09 "The rounded corners of the emoticon list are too large, changed to 4dp")
         *
         * 28 is the large rounded corner of the design draft (the pop-up window looks very round when it is 378×180).
         * Now unified with the single-line emoticon bar in the menu to 4dp.
         *
         * ⚠️ Note the distinction: `EmojiPanel.CORNER` is the emoticon panel of the **input field**.
         * The 28dp of the design draft is still maintained and is not within the scope of this adjustment.
         */
        /**
         * The emoticon list pop-up window has rounded corners.
         *
         * ## 28 → 4 → **8** (user 2026-12-09 third round)
         *
         * Consistent with the single-line emoticon bar in the menu (same as 8dp).
         * ⚠️ `EmojiPanel.CORNER` (input field panel) is not affected and is still 28dp.
         */
        val CORNER: Dp = 14.dp

        /** Left and right inner distance*/
        val CONTENT_PADDING_H: Dp = 12.dp

        /** Side length of expression slot (design draft 40 × 2/3 ≈ 27)*/
        /**
         * Pop-up grid slot size.
         *
         * ## 27 → **32** (with icon 21 → 26)
         *
         * Original scale: slot 27 − icon 21 = 6dp (retracted 3dp on each side).
         * Icon changed to 26 to keep the same 6dp difference: slot = 26 + 6 = 32.
         *
         * ## 7 Column capacity verification
         * ```
         * Pop-up window inner width 354 = 378 − 12×2
         * 7×32 + 6×12 = 224 + 72 = 296 ≤ 354 ✔
         * ```
         * There is still 58dp margin, and the 7-column layout is not affected.
         */
        val SLOT_SIZE: Dp = 32.dp

        /** Groove fillet*/
        val SLOT_CORNER: Dp = 8.dp

        /** Side length of emoticon icon (design draft 32 × 2/3 ≈ 21)*/
        /**
         * The size of the emoticons in the pop-up grid.
         *
         * ## 21 → **26** (User 2026-12-09 "The emoticon list pop-up window has also been changed to the same size")
         *
         * Equivalent to shortcut bar [ChatMetrics.LongPressMenu.EMOJI_ICON_SIZE]:
         * The emoticons that users see in the shortcut bar are still the same size after expanding the pop-up window.
         * There will be no jumping feeling like "Why did it suddenly become smaller?"
         */
        val EMOJI_SIZE: Dp = 26.dp

        /** The size of the "More/Collapse" icon on the far right side of the shortcut bar: remains the same size as the expanded emoticon.*/
        val MORE_ICON_SIZE: Dp = EMOJI_SIZE

        /** Number of grid columns (after the slot is reduced to 27, 8 columns can be placed in one row)*/
        const val COLUMNS = 8

        /** Grid line spacing*/
        /**
         * Grid line spacing (between icons, up and down).
         *
         * ## 12 → **8** (User 2026-12-09 "Keep the top and bottom spacing and left and right spacing the same")
         *
         * Equal to [COLUMN_GAP]. The icons are equidistantly arranged square arrays in the grid.
         * Inconsistent horizontal and vertical spacing will make the whole look "squashed".
         */
        val ROW_GAP: Dp = 4.dp

        /** Grid column spacing (the slots narrow when they become smaller, consistent with the row spacing)*/
        /**
         * Grid column spacing.
         *
         * ## 12 → **10** (adapted to 320dp small screen)
         *
         * After the pop-up window is changed to adaptive width, the narrowest scene is a 320dp screen:
         * ```
         * Pop-up window 308 − Padding 24 = Padding 284
         * 7×32 + 6×10 = 224 + 60 = 284 ← Just put it down
         * ```
         * If 12 is still used, 296 > 284 is required, and the last column will be squeezed out.
         */
        /**
         * Grid column spacing (between icons, left and right direction).
         *
         * ## 12 → 10 → **8** (User 2026-12-09 "Reduce the spacing by 2dp")
         *
         * Same as [ROW_GAP], making the horizontal and vertical rhythm of the grid consistent.
         *
         * ## Narrow screen capacity verification
         * ```
         * 320 screen: pop-up window 308 − inner spacing 24 = inner width 284
         * 7×32 + 6×8 = 224 + 48 = 272 ≤ 284 ✔ Remainder 12
         * ```
         */
        val COLUMN_GAP: Dp = 4.dp

        /** Quick line spacing*/
        val QUICK_ROW_TOP: Dp = 4.dp

        /** Shortcut row height (= slot height)*/
        val QUICK_ROW_HEIGHT: Dp = SLOT_SIZE

        /** Spacing between lines*/
        val DIVIDER_TOP_GAP: Dp = 8.dp

        /** Divider height*/
        val DIVIDER_HEIGHT: Dp = 1.dp

        /** Spacing on the grid*/
        val GRID_TOP_GAP: Dp = 7.dp

        /**
         * Grid visible height.
         *
         * Panel 180 − Shortcut line top spacing 4 − Shortcut line 27 − Divider line spacing 8
         * − Divider line 1 − Grid distance 7 = **133**.
         * Higher than the original design (119 at slot 40) because emotes are smaller to make room.
         */
        val GRID_HEIGHT: Dp = 133.dp
    }

    /**
     * Top action bar shared by image/video viewers (Draft 413:4856 / 413:5097).
     *
     * The top bars of pictures and videos are the same: height 60, left and right 16, top and bottom 8,
     * The close button on the left is 44×44, the forward and download keys on the right are 44×44 each, and the spacing is 12.
     */
    object ViewerTopBar {

        /** Top bar height. Design draft 413:4856/413:5097 = 60*/
        val HEIGHT: Dp = 60.dp

        /** Top column left and right padding*/
        val PADDING_H: Dp = 16.dp

        /** Top bar top and bottom padding (60 − 8×2 = 44 buttons)*/
        val PADDING_V: Dp = 8.dp

        /** The distance between the two keys on the right side. Design draft 413:4857 group within = 12*/
        val ACTION_GAP: Dp = 12.dp

        /** Close icon size on the left. Design Draft 413:4882/413:5100 Union = 13.87*/
        val CLOSE_ICON_SIZE: Dp = 13.87.dp
    }

    /**
     * Shared display area for image/video viewers (Draft Baseline 413:4854 / 413:5138).
     *
     * Design draft baseline: top distance 116 (top column 60 + spacing 56), bottom distance 36.
     * User 2026-12-15 confirmed the adjustment: **The upper and lower spacing between the two pages has been reduced and the overall movement has been moved up 40**
     * ——Top distance 116 → 76 (the view is closer to the top bar), bottom distance 36 → 16.
     * Pictures and videos share the same set of values ​​(the user confirms that the display areas on both pages are unified).
     */
    object ImageViewer {

        /** Avoidance at the top of the display area: Baseline 116, after user confirmation moves up 40 = 76*/
        val CONTENT_TOP_INSET: Dp = 76.dp

        /** Avoidance at the bottom of the display area: base 36, after the user confirms that the distance is reduced = 16*/
        val CONTENT_BOTTOM_INSET: Dp = 16.dp
    }

    object VideoPlayer {

        /**
         * Bottom control bar height. Design draft 413:5130 = 48 (upper and lower padding 8 + content 32).
         * Old value 56 was a guess from the time when there was no design draft, corrected by 413:5130.
         */
        val CONTROLS_HEIGHT: Dp = 48.dp

        /**
         * Control the horizontal padding of the bar. Design draft 413:5129: container width 402, inner strip 378,
         * 12 on each side. The old value of 16 is a guess, corrected.
         */
        val CONTROLS_PADDING_H: Dp = 12.dp

        /** Control bar rounded corners. Design Draft 413:5130 cornerRadius=4*/
        val CONTROLS_CORNER: Dp = 4.dp

        /** Controls the bar background black mask opacity. The design draft control bar is a dark bar superimposed on the video*/
        const val CONTROLS_SCRIM_ALPHA = 0.4f

        /**
         * Control the spacing within the bar. Design Draft 413:5130 itemSpacing=20
         *(play key 32 + spacing 20 + progress area + spacing 20 + time text)
         */
        val CONTROLS_ITEM_GAP: Dp = 20.dp

        /**
         * Play key container size. Design draft 413:5135 = 32 (internal icon 24 @413:5136)
         */
        val PLAY_BUTTON_SIZE: Dp = 32.dp

        /** Play button icon size. Design Draft 413:5136 = 24*/
        val PLAY_ICON_SIZE: Dp = 24.dp

        /**
         * Progress line thickness. Design Draft 413:5134 stroke=6, white opacity 0.8.
         * Old value 2 from old implementation, fixed.
         */
        val PROGRESS_HEIGHT: Dp = 6.dp

        /** Progress bar rounded corners. stroke 6 completely rounded*/
        val PROGRESS_CORNER: Dp = 3.dp

        /** The height of the draggable area of ​​the progress bar (larger than the visual height, making it easier to hold down with fingers)*/
        val PROGRESS_TOUCH_HEIGHT: Dp = 24.dp

        /** Progress dot diameter. Design draft 413:5133 = 19.5, white*/
        val PROGRESS_THUMB_SIZE: Dp = 19.5.dp

        /**
         * Time text font size. Design Draft 413:5131 = 15sp Semibold White.
         * The old value of 12 is an estimate and has been corrected.
         */
        val TIME_FONT_SIZE: Int = 15

        /**
         * Control automatically hides delay.
         *
         * Old project `playerProgressAutoHide` takes 3 seconds. Be consistent -
         * If it is too short (1.5s), the progress bar will disappear before the user can find it; if it is too long (5s), it will block the screen.
         */
        const val CONTROLS_AUTO_HIDE_MS = 3_000L
    }

    /**
     * File message bubble.
     *
     * ## ⚠️ Source: old project, **the design draft does not have these two screens**
     *
     * messages-standalone 33 There are no "File Messages" or "Video Messages" bubbles on the screen.
     * The v4 manifest marks FILE / VIDEO as [Basic] and must be implemented, so:
     *
     * - **Format** is derived based on the existing Token of the project (same width and rounded corners as the picture message, keeping the same bubble family)
     * - **Structure** Align old project `chat_file_message`: left icon + file name + size/progress
     *
     * When designing to supplement these two screens, just change this object, and the components do not need to be moved.
     */
    /**
     * Accessories panel (plus sign pops up).
     *
     * ## Design draft: screen 33 measured geometry
     *
     * ```
     * Panel 402×280 rounded corners 24/24/0/0
     * ├ Row 1 y=20: grid 64×64, rounded corners 20, x = 20 / 119 / 218
     * │ The copy is below the grid y=70, 14sp #111111
     * └ Line 2 y=148: Same as above
     * ```
     *
     * Column spacing = 119 - 20 - 64 = **35**; row spacing = 148 - (20+64+16) = **48** (16 is the copy height).
     *
     * ## The height is changed to be calculated according to the content (2026-12-07 user request)
     *
     * The design draft is 2 lines, 6 boxes, 280 in height. This issue only has **1 row and 3 boxes**,
     * The user clearly requested "reserve the space to display only two rows of buttons, and reduce the upper and lower spacing by half."
     *
     * So `HEIGHT` is no longer fixed, and the upper and lower padding `PADDING_V` is changed from the original `PADDING_TOP = 20`
     * **Halved to 10**. Panel height = 10 + 64 + 6 + copy height + 10, naturally supported by Column.
     */
    object AttachPanel {

        /** Rounded corners at top of panel. Design draft screen 19: `20px`*/
        val CORNER: Dp = 24.dp

        /** Single grid (icon base) size.*/
        val CELL_SIZE: Dp = 64.dp

        /** Checkered rounded corners. Design draft: `20px`*/
        val CELL_CORNER: Dp = 20.dp

        /** Icon size within grid*/
        val ICON_SIZE: Dp = 36.dp

        /**
         * Panel left and right inner spacing.
         *
         * ## 2026-12-10 Changed to align with the input box (explicitly requested by the user)
         *
         * User's original words: "The left and right margins of the more panel buttons are aligned with the left and right margins of the input box."
         *
         * The original value of 20dp was determined independently in the early days; the input field uses `Composer.PADDING_H = 12dp`
         * (Design draft `composer { padding: 0 12px }`).
         * The difference between the two is 8dp. Visually, the panel grid and the left edge of the input capsule are not on the same vertical line.
         *
         * Now refers directly to `Composer.PADDING_H` - **single numeric source**,
         * In the future, when the padding of the input field is adjusted, the panel will automatically follow and will no longer be misaligned.
         */
        val PADDING_H: Dp
            get() = Composer.PADDING_H

        /**
         * Panel **upper and lower inner distance** (input the distance from the bottom edge of the capsule → the top edge of the first grid of the panel).
         *
         * ## 2.5dp (2026-12-08 users requested halving again)
         *
         * User's original words: "The distance between the emoji panel and more panels and the input box has been reduced by half."
         *
         * Evolution: 10 → 5 (halved in 12-07) → **2.5** (halved again in 12-08).
         *
         * ⚠️ 2.5 is not an integer, but Compose’s dp supports decimals, and the rendering will be aligned by pixels.
         * No half-pixel flashing (2.5dp = 8.75px → 9px at density 3.5).
         */
        val PADDING_V: Dp = 2.5.dp

        /** Horizontal spacing between cells in the same row*/
        val COLUMN_GAP: Dp = 35.dp

        /** Spacing between icon and copy*/
        val LABEL_GAP: Dp = 6.dp

        /** Copywriting font size*/
        val LABEL_FONT_SIZE: Int = 14

        /**
         * Copywriting height.
         *
         * Chinese line height for 14sp is about 20dp. The purpose of writing here is to make **empty lines also occupy the full height**,
         * Ensure that the height of the two rows is constant (no jumping when turning pages).
         */
        val LABEL_HEIGHT: Dp = 20.dp

        /**
         * Fixed number of lines per page.
         *
         * User 2026-12-07: "The panel size can be fixed and displayed according to the two rows of buttons."
         * Fixed 2 rows, the excess items are slid horizontally to the next page by [HorizontalPager].
         */
        const val ROWS_PER_PAGE: Int = 2

        /**
         * How many spaces can be placed in each row.
         *
         * 402 canvas: left and right padding 12×2 (aligned with the input field), leaving 378;
         * 64 per square, 4 squares + 3 gaps = `64×4 + 40.7×3 ≈ 378` → **4 columns** is just right.
         */
        const val COLUMNS_PER_ROW: Int = 4

        /**
         * Standard spacing under the design draft canvas (when 4 spaces are filled).
         *
         * `(402 - 12×2 - 64×4) / 3 = (402 - 24 - 256) / 3 = 40.67dp`
         */
        private const val DESIGN_ROW_GAP_DP: Float = 40.67f

        /**
         * Calculate **what spacing** to use for this line based on the available width.
         *
         * ## Why is dynamic calculation needed?
         *
         * There is tension between the two requirements of users:
         * - "Four buttons are **fixed size**" → The grid must be 64dp and cannot be scaled
         * - "Align with the left and right margins of the input box" → 12dp on the left and right
         *
         * After the grid and inner spacing are fixed, **the spacing is the only adjustable variable**:
         * ```
         * available width = screen width - 24
         * Spacing = (usable width - 64 × 4) / 3
         * ```
         *
         * ## Why set an upper limit?
         *
         * When the screen is very wide (600dp for tablet), the spacing will reach 106dp according to the above formula, and the grid will be extremely scattered.
         * Loss of the visual connection of "a set of buttons". Therefore, the design draft value is capped at 40.67dp.
         * Extra space is left blank on the right side.
         *
         * ## Why only look at 4 cells and not the actual number of cells in the row?
         *
         * User 2026-12-10: "Shouldn't 4 be aligned to the left?"
         *
         * If calculated based on the actual number of cells in the row (the denominator becomes 1 when there are 2 cells), the spacing of 2 cells will be twice as large as that of 4 cells.
         * Inconsistent visual rhythm. All calculations are based on "4 spaces are filled".
         * When there are 2 squares, it is "two squares on the left + blank space on the right".
         *
         * @param availableWidth The available width of the row (the left and right padding of the panel has been deducted)
         * @param columns The maximum number of cells in this row (fixed 4)
         */
        fun rowGapFor(availableWidth: Dp, columns: Int = COLUMNS_PER_ROW): Dp {
            if (columns <= 1) return 0.dp
            val usedByCells = CELL_SIZE * columns
            val spare = availableWidth - usedByCells
            // If it cannot fit, give 0 (Block will be tightly attached due to `spacedBy(0)` and will not overflow the screen)
            if (spare <= 0.dp) return 0.dp
            val fit = spare / (columns - 1)
            val cap = DESIGN_ROW_GAP_DP.dp
            return if (fit > cap) cap else fit
        }

        /** Vertical spacing between two lines*/
        val ROW_GAP: Dp = 16.dp

        /** Total height of a single box: 64 boxes + 6 copy spacing + 20 copy height = 90.*/
        val CELL_HEIGHT: Dp = 90.dp

        /** Take the panel height according to the number of rows: 1 row 90dp, 2 rows 196dp.*/
        fun pageHeightFor(rows: Int): Dp {
            val safeRows = rows.coerceIn(1, ROWS_PER_PAGE)
            return CELL_HEIGHT * safeRows + ROW_GAP * (safeRows - 1)
        }

        /**
         * Maximum height allowed on a page = two lines.
         *
         * The height of the panel page is calculated based on the actual number of rows:
         * - 1 row = CELL_HEIGHT
         * - 2 rows = CELL_HEIGHT × 2 + ROW_GAP
         */
        val PAGE_HEIGHT: Dp = pageHeightFor(ROWS_PER_PAGE)

        // ── Page indicator (only displayed when horizontal scrolling is required)──

        /** Indicator point diameter*/
        val INDICATOR_DOT: Dp = 6.dp

        /** The width of the indicator point on the current page (elongated bar, easier to identify than pure dots)*/
        val INDICATOR_ACTIVE_W: Dp = 16.dp

        /** Indicates the spacing between points*/
        val INDICATOR_GAP: Dp = 6.dp

        /** The distance between the indicator and the grid*/
        val INDICATOR_TOP_GAP: Dp = 8.dp

        /** Distance between indicator and bottom edge of panel*/
        val INDICATOR_BOTTOM_GAP: Dp = 4.dp
    }

    object FileBubble {

        /** The minimum width of the file bubble is fixed and does not change with the screen width.*/
        val MIN_WIDTH: Dp = 210.dp

        /** The maximum width of file bubbles is unified to the global message maximum width of 300dp.*/
        val MAX_WIDTH: Dp = Row.BUBBLE_MAX_WIDTH

        // 2026-12-16: The file bubble is no longer dynamically calculated according to the screen width, but is changed to a fixed minimum value of 210dp.
        // Fixed maximum value of 330dp; filenames scale naturally between the two.

        /** File type icon size on the left (color SVG provided by user 2026-12-23 inherits this slot).*/
        val ICON_SIZE: Dp = 44.dp

        /** Spacing between icon and text. The old project layout is 8*/
        val ICON_GAP: Dp = 8.dp

        /** Vertical spacing between file name and size*/
        val LINE_GAP: Dp = 2.dp

        /** File name number. Consistent with the text, the file name is the main information*/
        val NAME_FONT_SIZE: Int = 14

        /** Size/Progress text font size. Secondary information, one file smaller than the main text*/
        val META_FONT_SIZE: Int = 11

        /** Bubble spacing (horizontally). Consistent with text bubble 12*/
        val PADDING_H: Dp = 12.dp

        /** Bubble spacing (longitudinal). Consistent with text bubble 8*/
        val PADDING_V: Dp = 8.dp
    }

    /**
     * Video message bubbles.
     *
     * ## There is also no design draft
     *
     * The structure is consistent with the picture message (thumbnail + central play button + duration in the lower right corner),
     * This is a common practice in IM and also in old projects.
     */
    object VideoBubble {

        /** Bubbles are wide. Same width as picture group*/
        val WIDTH: Dp = 200.dp

        /**
         * Thumbnail height.
         *
         * 16:9 = 200 × 112.5 → Take 112. Most videos are horizontal.
         * Cropping to 16:9 covers most of the content without wasting height.
         */
        val HEIGHT: Dp = 112.dp

        /** Rounded corners. Consistent with picture bubbles*/
        val CORNER: Dp = 20.dp

        /**
         * Center play button size.
         *
         * 44 is the minimum clickable area of Material, and it is also eye-catching enough.
         */
        val PLAY_SIZE: Dp = 44.dp

        /** The size of the triangle within the play button*/
        val PLAY_TRIANGLE_SIZE: Dp = 16.dp

        /** Duration text font size*/
        val DURATION_FONT_SIZE: Int = 11

        /** Padding of duration label*/
        val DURATION_PADDING_H: Dp = 6.dp
        val DURATION_PADDING_V: Dp = 2.dp

        /** The distance between the duration label and the lower right corner*/
        val DURATION_MARGIN: Dp = 8.dp
    }

    /**
     * Merge forwarded (chat history) message bubbles. Design Draft 413:2673.
     *
     * Structure: gray background bubble → content block (2dp orange vertical bar on the left + text column).
     * Bubble bottoms and rounded corners are processed uniformly by the ChatBubble system according to isSelf (TL4/TR4 sharp corner mirroring),
     * Only the size of the content block matters here.
     */
    object ForwardedHistoryBubble {

        /**
         * Content block horizontal padding.
         *
         * ⚠️ Merge forward outer layer `ChatBubble` pressed `ChatMetrics.Bubble.PADDING_H = 12dp`
         * The left and right inner distances are given. If added here, it will become 12+12=24 (user feedback 2026-12-16
         * "The left and right spacing of merged forwarding is getting bigger and bigger, and it is not aligned with the text").
         * Therefore the inner layer must be 0.
         */
        val PADDING_H: Dp = 0.dp

        /** Content block vertical padding. Design Draft 413:2674 padding T4 B4*/
        val PADDING_V: Dp = 4.dp

        /** Spacing between vertical bars and text columns. Design Draft 413:2674 gap=8*/
        val BAR_GAP: Dp = 8.dp

        /** Vertical bar width. Design Draft 413:2681 width=2*/
        val BAR_WIDTH: Dp = 2.dp

        /** Vertical bars with rounded corners. Design Draft 413:2681 cornerRadius=4*/
        val BAR_CORNER: Dp = 4.dp

        /**
         * Compensation for merge forwarding "left edge of text" and alignment of text messages.
         *
         * Text message text left edge = bubble edge 12dp (ChatBubble paddingH).
         * There is also `BAR_WIDTH(2) + BAR_GAP(8) = 10dp` placeholder inside merge forwarding,
         * If the outer layer is still given 12, the left edge of the text = 12+2+8 = 22dp, which is 10dp more than the text.
         * Therefore, the paddingH of the outer ChatBubble needs to be subtracted by 10dp when merging and forwarding it.
         * Add 10dp to the right side to ensure that the left and right text/content distance from the bubble edge is consistent with the text at 12dp.
         */
        val BAR_TOTAL_LEFT: Dp = BAR_WIDTH + BAR_GAP

        /** Merge and forward the horizontal padding of the outer ChatBubble = 12 - (vertical bar 2 + spacing 8) = 2dp*/
        val OUTER_PADDING_H: Dp = ChatMetrics.Bubble.PADDING_H - BAR_TOTAL_LEFT

        /** Merge and forward the inner right side compensation = 12 - 2 = 10dp to ensure that the right side is still 12dp from the bubble edge*/
        val OUTER_RIGHT_COMPENSATE: Dp = ChatMetrics.Bubble.PADDING_H - OUTER_PADDING_H

        /** Title font size. Design Draft 413:2677 fontSize=15 / line height 150%*/
        val TITLE_FONT_SIZE: Int = 15

        /** Title row height (150%)*/
        val TITLE_LINE_HEIGHT: Int = 22

        /** See implementation for title color: #111111 assumed by NIMTheme.colors.onSurface (same value as Default)*/

        /** Summary font size/line height. Design Draft 413:2679 fontSize=12, line height 16px*/
        val ABSTRACT_FONT_SIZE: Int = 12
        val ABSTRACT_LINE_HEIGHT: Int = 16

        /** The distance between the title and the first abstract. Design Draft 413:2675 gap=4*/
        val TITLE_TO_ABSTRACT_GAP: Dp = 4.dp

        /** Maximum number of lines for summary. User 2026-12-15 Confirmation: 3 lines (default 3 summaries on the sending side of the old project)*/
        const val ABSTRACT_MAX_LINES = 3

        /**
         * Combined forwarding bubble width.
         *
         * 2026-12-16 User request: The maximum width of all messages is unified to [Row.BUBBLE_MAX_WIDTH] (288dp).
         * Merge and forward the original fixed width of 298dp (design draft 413:2679: abstract 284 + vertical bar 2 + spacing 8 + padding 4),
         * The unified maximum width of 288 is still < 298, and the upper limit of combined forwarding must be ≤ 288, otherwise min>max does not hold.
         * The minimum width is the smaller value of "original fixed width" and "unified maximum width" to avoid min>max.
         */
        val CONTENT_WIDTH: Dp = 298.dp
        val MAX_WIDTH: Dp = Row.BUBBLE_MAX_WIDTH
        val MIN_WIDTH: Dp = if (CONTENT_WIDTH > MAX_WIDTH) MAX_WIDTH else CONTENT_WIDTH
    }

    // ══════════════════════════════════════════════════════════════
    // Voice recording state (P4-4c)
    // ══════════════════════════════════════════════════════════════

    /**
     * Recording state input field (design draft screen 23) and speech bubble (screen 24).
     *
     * ## The difference between screen 22 and screen 23 (easy to confuse)
     *
     * - **Screen 22** "Voice recording": The capsule is still gray background `#EDF0F6`, width 351, height 40,
     *   There is an additional 104×32 operating area on the right side. This is an empty state that has not started recording.
     * - **Screen 23** "Voice Waveform": Capsule turns blue `#0078FF`, width 378, height 40,
     *   32 white circles on the left + middle waveform + duration on the right + white send key. This is **recorded**.
     *
     * In other words: 22 is the prompt state of "You can press and hold to speak", and 23 is the real recording state.
     * I pressed "Recording only if there is a waveform" to achieve it, and both are present.
     */
    object Voice {

        /**
         * Capsule height during recording.
         *
         * ✅ Screen 15 (voice transmission·waveform, recording status authoritative draft): Capsule `378×40 @ t=794`.
         * The same height as the normal input capsule 40 - the recording state **does not increase**, just changes color + content.
         */
        val RECORD_HEIGHT: Dp = 40.dp

        /**
         * Capsules have rounded corners during recording. ✅ Screen 15: `20px` (same value as input capsule, completely rounded)
         */
        val RECORD_CORNER: Dp = 20.dp

        /**
         * The left and right inner distance of the capsule during recording.
         *
         * ✅ Screen 15: icon container `@ l=16`, capsule `@ l=12` → left inner distance **4**;
         * The right edge of the send key container is `338+48=386`, the right edge of the capsule is `12+378=390` → the right inner distance is **4**.
         */
        val RECORD_PADDING_H: Dp = 4.dp

        /**
         * The spacing between elements within the capsule during recording.
         *
         * ✅ Screen 15 item-by-item derivation (relative to the left edge of the capsule):
         * ```
         * Icon 4..36 → Waveform 44..270 → Duration 278..318 → Send 326..374
         * 36→44 = 8, 270→278 = 8, 318→326 = 8
         * ```
         * The three intervals are all 8**, so use `Arrangement.spacedBy(8.dp)`.
         */
        val RECORD_GAP: Dp = 8.dp

        /**
         * Recording indicator circle on the left.
         *
         * ✅ Screen 23: `32×32 r=20 bg=#FFFFFF`, located inside the capsule `(0,0)`.
         * It is a **solid white circle**, not a stroke - used to give a strong contrast "recording" signal on a blue background.
         */
        val INDICATOR_SIZE: Dp = 32.dp

        /** The icon inside the recording indicator circle. ✅ Design draft screen 15: 24×24 microphone*/
        val INDICATOR_ICON_SIZE: Dp = 24.dp

        /**
         * The reference width of the waveform area on the **402 canvas**.
         *
         * ✅ Screen 15: Waveform area `226×32 @ l=56`.
         *
         * ## ⚠️ This is not a fixed value, but a flexible value (corrected on 2026-12-07)
         *
         * Check design draft:
         * ```
         * 4(Inner distance) + 32(Icon) + 8 + 226(Waveform) + 8 + 40(Duration) + 8 + 48(Send) + 4(Inner distance) = 378
         * ```
         * is exactly equal to capsule width 378 - that is, 226 = capsule width − remaining fixed terms.
         *
         * So the waveform in the code uses `weight(1f)` instead of `width(226.dp)`:
         * When the screen is narrow (such as the native 361dp), the capsule is only 337.1dp, and the waveform is automatically reduced to 193dp.
         * Rather than letting the entire row overflow 25dp and squeezing the element out of shape.
         *
         * This constant is reserved **only for testing assertions** "402 waveform under canvas deserves 226".
         */
        val WAVEFORM_WIDTH: Dp = 226.dp

        /** Height of waveform area. ✅Screen 23:32*/
        val WAVEFORM_HEIGHT: Dp = 32.dp

        /**
         * Wave column width. ✅Screen 23: Each column `2×h`, step between columns 6 (column width 2 + spacing 4)
         *
         * The 226-wide waveform area in screen 23 contains 39 bars (x goes from -4 to 224 in steps of 6).
         */
        val BAR_WIDTH: Dp = 2.dp

        /** Wave column horizontal step (column width + spacing). ✅Screen 23:6*/
        val BAR_STEP: Dp = 6.dp

        /**
         * Minimum height of corrugated column. ✅ Screen 23: Rest column height 4 (`t=14 h=4` is centered in the 32-height zone)
         */
        val BAR_MIN_HEIGHT: Dp = 4.dp

        /**
         * Maximum height of corrugated column.
         *
         * The highest bar in screen 23 is `18` (`t=7 h=18`). Here we take 28 to leave a margin:
         * When the real machine speaks loudly, it will exceed the schematic diagram, and setting 18 to death will make the waveform "unsatisfactory".
         * 32 high zones are left 2 above and below, visually not exceeding the boundary.
         */
        val BAR_MAX_HEIGHT: Dp = 28.dp

        /**
         * Duration text size. ✅ Screen 23: `40×24`, 14px, white
         */
        val DURATION_WIDTH: Dp = 40.dp

        /** Duration text font size. ✅ Screen 23: `font-size: 14px`*/
        val DURATION_FONT_SIZE: Int = 14

        /**
         * Recording state send button.
         *
         * ✅ Screen 23: `48×32 r=20 bg=#FFFFFF`, located inside the capsule `(326,4)`.
         * Note that it is **white background**, not the ordinary blue background send button - because the entire capsule has turned blue.
         */
        val SEND_WIDTH: Dp = 48.dp

        /** Send key height. ✅Screen 23:32*/
        val SEND_HEIGHT: Dp = 32.dp

        /** Send key rounded corners. ✅Screen 23:20*/
        val SEND_CORNER: Dp = 20.dp

        /**
         * Minimum recording time. The v4 manifest is consistent with the old project: **1000ms**.
         *
         * Letting go below it is regarded as an "accidental touch", and no message will be sent or an error will be prompted - discarding it directly is the least disturbing.
         * The old project is to play a toast, but playing toast itself is an interruption:
         * The user just slid his hand and clicked, there is no need to be educated.
         */
        const val MIN_DURATION_MS = 1000L

        /**
         * Maximum recording duration.
         *
         * The upper limit for a single voice message in NIM is 60 seconds. If it exceeds the limit, the server will reject it.
         * Automatically stop and send (instead of discarding) at the point because the user has finished speaking.
         */
        const val MAX_DURATION_MS = 60_000L

        /**
         * Trigger distance for swipe up to cancel (reference value).
         *
         * ⚠️ The design draft is **not drawn** and is cancelled. 60dp is estimated by "sliding your thumb up a significant distance".
         * Same feel as WeChat/other IM. If there is a formal draft, just change this value.
         */
        val CANCEL_THRESHOLD: Dp = 60.dp

        /** Waveform refresh interval (milliseconds). 60ms ≈ 16fps, smooth enough and low on power consumption*/
        const val WAVE_TICK_MS = 60L
    }

    // ══════════════════════════════════════════════════════════════
    // Quote reply (P4-4b)
    // ══════════════════════════════════════════════════════════════

    /**
     * Two UI references to replies.
     *
     * ## Design draft basis
     *
     * | Part | Screen | Key Value |
     * | --- | --- | --- |
     * | Reply bar above the input field | 27 | 336×40, rounded corners 20/20/20/4, two lines 12px |
     * | Bubble inline quote block | 29/30 | Height 40, vertical bar 2×28, rounded corners 4, two lines 12px |
     *
     * ## Why are the two values different?
     *
     * The reference bar is an **independent piece** (floating on the input field, with its own rounded corners);
     * The quotation block is **embedded in a bubble** (only the left side has vertical bars, and there is no independent rounded corner on the right side).
     * It looks like the same component, but the actual layout is different, so it is divided into two sets of constants.
     */
    object Quote {

        /** Height of reply bar. ✅Screen 27: Reply Bar 40 High*/
        val BAR_HEIGHT: Dp = 40.dp

        /** The left and right padding of the reply bar. ✅ Screen 27: text x=0 relative to 336 wide container*/
        val BAR_PADDING_H: Dp = 12.dp

        /** Reply bar rounded corners: upper left/upper right/lower left 20, lower right 4 (point to the input box below). ✅ Screen 27*/
        /**
         * Restore the rounded corners of the preview bar.
         *
         * ## 4dp (2026-12-07 user request)
         *
         * User's original words: "The rounded background of the content displayed above the input box covers the entire area.
         * Use a rectangular background with 4dp rounded corners."
         *
         * Originally it was 20dp (capsule), with a margin of 12 on the left and right,
         * Looks like a small floating label. After changing to full width + 4dp square,
         * It is clearly "the strip at the top of the input area" and is integrated with the input box.
         */
        val BAR_CORNER: Dp = 4.dp

        /** Sharp corners of reply bar. ✅ Screen 27: `20px 20px 20px 4px`*/
        /** The lower right corner of the preview bar: the entire block is 4dp square, and the four corners are unified*/
        val BAR_TAIL_CORNER: Dp = 4.dp

        /**
         * The left and right margins of the quote bar.
         *
         * Reply bar 336 width in screen 27, close button 32 at x=358,
         * 402 - 336 - 32 = 34, of which 8 are left for the close button on the right and 12 are left on the left.
         * Consistent with 12 in the input field, visually a vertical line.
         */
        val BAR_MARGIN_H: Dp = 12.dp

        /** The size of the close button on the right side of the reply bar. ✅ Screen 27: 32×32 @ x=358*/
        val CLOSE_SIZE: Dp = 32.dp

        /**
         * Reference block height. ✅ Screen 29/30: Reference block 40 high (`12,8 310x40 r=8`)
         */
        val BLOCK_HEIGHT: Dp = 40.dp

        /**
         * Reference block rounded corners. ✅ Screen 29 Original text: `border-radius: 8px`
         *
         * ⚠️ Not 20. I wrote the first version according to the bubble 20, which was 12 different from the design draft.
         */
        val BLOCK_CORNER: Dp = 8.dp

        /**
         * Reference to the **shrinking bubble shape** inside the block.
         *
         * Screen 29 Original text: `168x32, r=20px 20px 20px 4px`, located in the reference block `(12,4)`.
         * It is "a reduced copy of the bubble of the original message" - with the same 20 rounded corners and 4 pointed corners,
         * Let people see at a glance that "there is another message embedded here."
         *
         * The first version completely missed this element, only vertical bars + text were drawn, which was visually missing a layer.
         */
        val INNER_HEIGHT: Dp = 32.dp

        /** Built-in bubble rounded corners. ✅ Screen 29: `20px 20px 20px 4px`*/
        /**
         * The three rounded corners (upper left/upper right/lower left) of the reference block **inline**.
         *
         * ## 20dp (v4 new draft, 2026-12-08)
         *
         * ⚠️ I changed it to 4 on 12-07, based on the old design draft at that time +
         * Verbal request from the user "Use a rectangle with 4dp rounded corners". **The new draft has clearly overturned**:
         *
         * ```css
         * left:12px; top:4px; width:296px; height:32px;
         * border-radius:20px 20px 20px 4px; overflow:hidden;
         * ```
         *
         * That is: **Three corners 20, lower right corner 4** - This is a reduced copy of the bubble shape of the original message.
         * The outer 310×40 container is `border-radius:8` (see [BLOCK_CORNER]).
         *
         * The two are **two different layers of fillets**. It was wrong to confuse them before.
         */
        val INNER_CORNER: Dp = 4.dp

        /** Built-in bubble sharp corners. ✅Screen 29: Bottom right 4*/
        /**
         * Refers to the **lower right corner** of the inline layer of the reference block.
         *
         * ✅ v4 new draft: 4th value of `border-radius:20px 20px 20px 4px`.
         *
         * The sharp corner is facing down and to the right, forming a mirror image with "the opponent's bubble tail is at the bottom left"——
         * Visually saying "this quote comes from the opposite side".
         */
        val INNER_TAIL_CORNER: Dp = 4.dp

        /** Inline bubbles are offset to the left. ✅ Screen 29: `l=12` (relative reference block)*/
        val INNER_OFFSET_START: Dp = 12.dp

        /** Offset on inline bubbles. ✅ Screen 29: `t=4`*/
        val INNER_OFFSET_TOP: Dp = 4.dp

        /**
         * Horizontal padding within inline bubbles.
         *
         * The bubble `l=12 w=168` is embedded in screen 29, and the text `l=0` (relative to the embedded bubble)
         * Starting from x=12 - that is, **no extra padding**, text paste is embedded to the left of the bubble.
         * So here we take 0; the right side is also 0, relying on `maxLines` + ellipses to take care of it.
         */
        val INNER_TEXT_PADDING_H: Dp = 0.dp

        /**
         * The spacing between the text and the left edge of the background within the quote block.
         *
         * User 2026-12-08: "The left spacing between content and background is 6dp."
         *
         * Difference from [INNER_TEXT_PADDING_H]:
         * - `INNER_TEXT_PADDING_H` is the horizontal padding of the inner container itself (v4 draft is 0)
         * - This constant is the left indent of the text relative to the inner background, which is specified individually by the user 6
         *
         * The two will stack, so the inner layer itself remains at 0, only adding this 6dp.
         */
        val CONTENT_INSET_START: Dp = 6.dp

        /**
         * The distance between the inner background and the upper/lower/right side of the outer block.
         *
         * User 2026-12-08: "Set 4dp intervals on the top, bottom and right side of the background of the reply content",
         * Later added: "Add 4dp spacing to the top, bottom and right side of the background" → **4 + 4 = 8**.
         *
         * The vertical direction was originally derived implicitly (outer layer 40 − inner layer 32 = 8, 4 above and below after centering),
         * This is explicitly converted into a constant + padding, and no longer relies on the coincidence of "height difference divided by two":
         * The upper and lower spacing will not drift when changing the height of the outer layer in the future.
         *
         * The same applies to the right side - when using `wrapContentWidth` before, the right edge is the content width.
         * There is no white space, and this spacing is added to form a consistent "inline" with the top and bottom.
         *
         * ## Actual height of inner layer after 8dp = 40 − 8×2 = 24
         *
         * The inner layer uses `fillMaxHeight` to fill the outer layer and is padded to receive 8 each, and the content height is 24.
         * Two lines of text (12sp / line height 14) totaling 28 would exceed 4dp - see
         * In [QuotedBlock], the row height is set to 14: `Column` is centered
         * Overflow 2dp above and below, still within the rounded corner safety area of the bubble, and the text is not visually clipped.
         */
        val INNER_INSET: Dp = 8.dp

        // ── Left vertical bar (shared between quote block and preview bar)──────────────────────────

        /**
         * Left offset of the vertical bar from the bubble content.
         *
         * ## 0dp (corrected by user on 2026-12-15, corrected only in the third edition)
         *
         * User’s original words: “Whatever is the distance between the left side of the received message and the bubble, you will
         * How much to set the spacing on the left side of the vertical bar. This spacing should be consistent across all messages.
         * Sending messages is also set according to common logic. "
         *
         * The padding of bubbles is uniformly given by the padding of `ChatBubble` (`Bubble.PADDING_H=12`,
         * When the picture/video type is 0, it is a full side picture and no text can be compared). QuotedBlock is
         * The content in `BubbleWithQuote` is **parallel** to the main text, both sitting in the bubble padding
         * In the same coordinate system - the vertical bar's own offset must be **0**, so that "the left edge of the bubble is 12dp"
         * Becoming the only source of spacing, quote blocks of any message type are naturally left aligned with the body.
         *
         * Error in the first two versions: the v4 box draft set the vertical bar indentation to 2 (to stick to the frame edge), I changed it to 12
         * Superimposed on the bubble padding → the vertical bar is 24dp deeper than the text; picture type (paddingH=0)
         * Another set → Inconsistency between types is the "mess" that users see.
         */
        val STRIPE_OFFSET_START: Dp = 0.dp

        /**
         * The horizontal spacing between the vertical bar and the text content of the reply.
         *
         * ## 6dp (2026-12-15 user adjustment: "The distance from the vertical bar is reduced by half")
         *
         * Old value 12 (INNER_OFFSET_START, inline bubble offset for v4 box drafts),
         * Halved → 6dp. The sending/receiving sides are unified to avoid spacing between two sets.
         */
        val STRIPE_TO_TEXT_GAP: Dp = 6.dp

        /** Vertical bar width. ✅ v4 new draft: `width:2px`*/
        val BAR_WIDTH: Dp = 2.dp

        /** Vertical bar height. ✅ v4 new draft: `height:28px` (leave 6 on top and bottom of 40-high block)*/
        val STRIPE_HEIGHT: Dp = 28.dp

        /**
         * The top and bottom lining of the reference block Row itself.
         *
         * ## 4dp (2026-12-15 vertical bar truncation repair)
         *
         * For speech bubbles `paddingV=0`, the quoted content is arranged directly from the top edge of the bubble;
         * And ChatBubble has `clip(rounded corner 20)` - the upper left corner arc is retracted at a height of 0~20dp,
         * The vertical strip is cut on the far left and the top is falling into the arc area. Leave 4dp at the top and bottom of the Row for content
         * Avoid the curved scimitar area, any bubble type is safe.
         *
         * Does not conflict with "lower spacing 0": the "lower spacing" that the user refers to is the interval between the entire quotation block and the main text.
         * Controlled by BLOCK_TO_TEXT_GAP of [BubbleWithQuote] and the above outer structure;
         * This 4dp is the clipping protection inside Row and does not belong to the "lower spacing".
         */
        val QUOTE_ROW_V: Dp = 4.dp

        /** Vertical bars with rounded corners. ✅ v4 new draft: `border-radius:4px`*/
        val STRIPE_CORNER: Dp = 4.dp

        /**
         * The space between the vertical bar and the text area.
         *
         * Right edge of vertical bar = 2 + 2 = 4; inner layer starts from 12 → gap of 8 in the middle.
         * This is only used for the spacing of the preview bar "text area → close key".
         */
        val STRIPE_GAP: Dp = 8.dp

        // ──Text ─────────────────────────────────────────────

        /** Quoted text font size. ✅ v4 new draft three screens: `font-size:12px`*/
        const val FONT_SIZE: Int = 12

        /**
         * The line height of the quoted text.
         *
         * ## 14dp (v4 new draft actual test, revised on 2026-12-08)
         *
         * v4 new manuscript three-screen original text (two text nodes in the inner layer 296×32):
         * ```
         * top:1px; height:14px; font-size:12px; line-height:14px
         * top:19px; height:14px; font-size:12px; line-height:14px
         * ```
         *
         * That is: **The row height is 14**, two rows `14×2 = 28`, put in the middle of the 32-high inner layer,
         * Leave 2 for each top and bottom.
         *
         * ⚠️ I wrote 20 in the last round because "the 40-high block has two rows of 20 = 40 is just right"——
         * **But 40 is the outer height, the inner layer is only 32**. 20×2=40 will overflow 8,
         * Two lines of text are cropped, which is the second cause of "the displayed content of the reply is incorrect".
         */
        val LINE_HEIGHT: Int = 14

        /**
         * The vertical spacing between the quote block and the bubble text.
         *
         * ## 0dp (2026-12-15 user adjustment: "The bottom spacing of the reply content is set to 0")
         *
         * The old value 9dp comes from the v4 box draft (the gap from the bottom of the box to the text); after the box background is removed
         * The quotation block is "vertical bar + two lines of words", which is completely connected to the main text.
         */
        val BLOCK_TO_TEXT_GAP: Dp = 0.dp

        /**
         * The distance between the reply bar and the message area above.
         *
         * The reply strip container in screen 27 has y=446, height 49 (including 40 content + top and bottom white space),
         * The spacing between the last line of the message area and the top of the container is 0. Take 8 to keep the reply bar from sticking to the message.
         * Visually it can "float" above the input field.
         */
        val PREVIEW_TOP_GAP: Dp = 8.dp

        /**
         * The distance between the reply bar and the input field below.
         *
         * The input field itself has `Composer.HEIGHT = 72` (including internal blank space),
         * The reason for adding 4 here is that when there is a reply note, there is still a gap between the two——
         * If they are completely pasted together, they will be regarded as the same piece, and the reply strip will lose the semantics of "independent floating layer".
         */
        val PREVIEW_BOTTOM_GAP: Dp = 4.dp
    }

    // ══════════════════════════════════════════════════════════════
    // Reply to preview bar (new draft 413:195, rewritten on 2026-12-15)
    // ══════════════════════════════════════════════════════════════

    /**
     * Reply preview bar above the input box (Design Draft 413:195, single-layer stroke structure).
     *
     * ## Relationship with [Quote]
     *
     * [Quote] Service **Quote block inside bubble** (double-layer structure + vertical bar), remain unchanged;
     * This object only serves **reply strips** - the new design draft overturns the old "gray background + embedded white bubbles + vertical bars"
     * The three-layer shape is changed to a single-layer structure with "1px stroke + no background bubble inside".
     *
     * ## Actual measurement of design draft (413:195)
     *
     * ```
     * Frame: padding L12 R12 T4 B4, stroke #EEF0F7 1px, no background
     * Bubble: rounded corners TL20 TR20 BR20 BL4 (the lower left corner points to the input box), no background
     * Text: two lines 12px / line height 16, #333
     * Close key: 32×32 container, icon 18.5
     * Bubble ↔ Close key spacing: 10
     * ```
     */
    object ReplyBar {

        /** Horizontal inner spacing of outer frame. ✅ 413:195 padding L12 R12*/
        val PADDING_H: Dp = 12.dp

        /** Vertical spacing of outer frame. ✅ 413:195 padding T4 B4*/
        val PADDING_V: Dp = 4.dp

        /** Outline stroke width. ✅ Design draft 1px stroke*/
        val BORDER_WIDTH: Dp = 1.dp

        /**
         * The outer frame has rounded corners.
         *
         * ⚠️ The stroke of 413:195 is hung on the outer Frame, and the Frame itself has no cornerRadius
         * (value 0) - that is, the outer frame is **right-angled**. Visually a right angle + 1px stroke is what the new draft will look like.
         */
        val OUTER_CORNER: Dp = 0.dp

        /** Bubble rounded corners (top left/top right/bottom right). ✅ 413:195 corner 20/20/20/4*/
        val BUBBLE_CORNER: Dp = 20.dp

        /** The lower left corner of the bubble. ✅ 413:195 corner 4th value; under RTL, it is automatically mirrored to the lower right by Compose*/
        val BUBBLE_TAIL_CORNER: Dp = 4.dp

        /** The distance between the bubble and the close key. ✅ 413:195 gap 10*/
        val CLOSE_GAP: Dp = 10.dp

        /** Turn off key hot area. ✅ 413:195 Nav 32×32 (hot areas will not shrink, reaching priority)*/
        val CLOSE_SIZE: Dp = 32.dp

        /** Turn off icon rendering size. Design draft 18.5; thick solid cross 14dp visually balanced with surrounding controls*/
        val CLOSE_ICON_SIZE: Dp = 14.dp

        /** Text font size. ✅ 413:195 Both texts are 12px*/
        const val FONT_SIZE: Int = 12

        /** Text line height. ✅ 413:195 line-height 16px (two lines with gap 0 are naturally separated by line height)*/
        const val LINE_HEIGHT: Int = 16

        /**
         * Explicit spacing between two lines of text.
         *
         * The design draft has gap 0 (naturally separated by 16 lines of height), but it is visually tight.
         * User 2026-12-15: "Increase the line spacing of reply content a little" → Explicitly add 2dp above the line height.
         */
        val LINE_SPACING: Dp = 2.dp

        /** The distance between the reply bar and the message area above (following the PREVIEW_TOP_GAP semantics of the old draft)*/
        val TOP_GAP: Dp = 8.dp

        /**
         * The spacing between the reply bar and the input field below (follow the PREVIEW_BOTTOM_GAP semantics of the old draft)
         */
        val BOTTOM_GAP: Dp = 4.dp

        // Note: 2026-12-15 User requested "Remove the gap between the left and right borders and the screen"——
        // The reply bar has filled the screen width and there is no horizontal MARGIN anymore.
    }

    // ══════════════════════════════════════════════════════════════
    // Long press menu (P4-4)
    // ══════════════════════════════════════════════════════════════

    /**
     * Long press the message to pop up the menu.
     *
     * ## Structure (✅ Design screen 15, container 351×394 @ (38,201))
     *
     * ```
     * ┌─────────────────────────────────────┐
     * │ 😀 😀 😀 😀 😀 😀 ＋ │ Expression line 351×56 Rounded corners 40
     * ├─────────────────────────────────────┤
     * │ ┌────────────────┐ │ The long-pressed message body (highlighted)
     * │ │ Blue bubble 259×42 │ │
     * │ └────────────────┘ │
     * │ ┌────────────┐ │ Operation column 160×272 Rounded corners 20
     * │ │ Reply │ │
     * │ │ Forward │ │
     * │ │ Delete │ │
     * │ │ Unsend │ │
     * │ │ More │ │
     * │ └────────────┘ │
     * └──────────────────────────────────────┘
     * ```
     *
     * ## An easily misunderstood place
     *
     * The container is not a translucent black mask. The design draft is given to `lay { background: #FFFFFF }`
     * ——Pure white, opaque, covering the entire screen except the status bar.
     *
     * This means that when the menu pops up, the chat content is completely covered, leaving only the highlighted message.
     * I initially thought it was translucent due to regular IM habits, but luckily I checked the original text.
     */
    object LongPressMenu {

        /**
         * Mask opacity (2026-12-09 user requested "Use transparency and off-white to create a blur effect").
         *
         * ## Why is it "translucent surface" instead of Gaussian blur?
         *
         * The real `RenderEffect` blur requires API 31+, this project minSdk 21,
         * The lower version must be downgraded. The inconsistent behavior of the two sets of implementations makes it difficult to maintain.
         *
         * Use a high-opacity **gray-white matte** to overlay the message: the outline of the underlying message will still be faintly revealed
         * (Transmission ratio = 1 − Original value = 12%), visually close to "frosted glass",
         * And behave exactly the same on any API.
         *
         * ## Why 0.88
         *
         * - Lower than 0.85: The message text will be clearly visible and will compete with the message redrawn in the floating layer.
         *   The user cannot tell "which one I am operating";
         * - Higher than 0.93: It is almost the same as pure white, which means it has not been done, and users will think that the demand has not been realized;
         * - 0.88 is the range where "you can see that there is something underneath, but it will not interfere with reading."
         *
         * From 2026-12-16, `NIMTheme.DialogScrim` (#00000066) will be used for the pop-up window masking layer in the entire project.
         */
        const val SCRIM_ALPHA = 0.88f

        /**
         * Long press pop-up window special mask transparency (cleared by user 2026-12-17).
         *
         * Separate from the `NIMTheme.DialogScrim` common pop-up window for the whole project: the long-press pop-up window needs to be white
         * Translucent fog instead of black mask for universal pop-ups.
         */
        const val WHITE_SCRIM_ALPHA = 0.9f

        /**
         * Visual parameters of pseudo-frosted glass (scheme E) (user 2026-12-17).
         *
         * Does not do real background blur (`Modifier.blur` can only blur itself, none below API 31
         * `RenderEffect`), but overlay fine noise points on the white mask → frosted graininess.
         *
         * 2026-12-17 User: Remove the gray (radial gradient) background and keep only the noise,
         * White background transparency changed to 0.8.
         *
         * Full API consistency, zero additional performance overhead. To adjust the noise intensity, only change `FROSTED_NOISE_ALPHA`.
         */
        const val FROSTED_NOISE_ALPHA = 0.7f

        /**
         * The minimum distance between the emoticon panel and the bottom edge of the status bar (user 2026-12-17).
         *
         * "In the long-press pop-up window, the emoticon pop-up window cannot be extended to the status bar."
         * → Panel top = max(target position, status bar height + this value).
         */
        val STATUS_BAR_GAP: Dp = 8.dp

        /**
         * Emoticon row size. ✅ Design draft: `351×56`, rounded corners 40 (= half height, completely rounded head)
         *
         * ## Why is the width "design draft value + upper limit of screen width" instead of pure 351
         *
         * The canvas of the design draft is 402dp, the expression line is 351dp, and 25.5dp is left on the left and right sides.
         * When the native screen width is 361dp, 351 can still fit (leaving 10dp margin).
         *
         * But if 351 is hardcoded, it will overflow and be cropped on a small 320dp screen.
         * So take `min(351, available width)` in `MenuLayout`.
         */
        /**
         * Emoticon bar width.
         *
         * ## 351 → 302 → **344** (revised on 2026-12-09)
         *
         * ⚠️ **My previous calculation was wrong: I missed the "More" button**.
         *
         * `UnicodeEmojiCatalog.quickEntries` has an adjustable number of quick expressions,
         * Add the "More" button at the end of the shortcut row, a total of **8 elements**:
         * ```
         * [expression 1] [expression 2] [expression 3] [expression 4] [expression 5] [expression 6] [expression 7] [more]
         * ```
         *
         * I used to count 7:
         * ```
         * 12×2 + 26×7 + 16×6 = 302 ← Forget less “more”
         * ```
         *
         * And in `MenuLayout` is `Constraints.fixed(width = barWidthPx)`
         * ——**hard fixation**. So `wrapContentWidth()` has no effect at all,
         * 8 elements are stuffed into 302, ** "More" on the far right is cropped and cannot be clicked**.
         *
         * Correct value (8 elements):
         * ```
         * 12×2 + 26×8 + 16×7 = 24 + 208 + 112 = 344
         * ```
         *
         * ## Why not change it to wrapContent and let it measure itself?
         *
         * `MenuLayout` is a custom Layout, and you need to know first the width of the emoticon bar before it can be calculated
         * The horizontal position of the message block and the first-level panel (they are both based on the bar width).
         * If Row is allowed to measure by itself, it will require two passes of layout, and the scope of changes will be larger.
         * Keep "constant precalculated" here, but the number of terms must be calculated.
         *
         * See [QUICK_ITEM_COUNT] for the item number constant, which must be synchronized when changing icons/adding emoticons.
         */
        /**
         * Emoticon bar width (content adaptive).
         *
         * ## 344 → **332** (User 2026-12-09 "Reduce the left and right spacing by half")
         *
         * Padding from 12 to 6:
         * ```
         * 6×2 + 26×8 + 16×7 = 12 + 208 + 112 = 332
         * ```
         * (8 = 7 quick selections + "More" button)
         */
        val EMOJI_BAR_WIDTH: Dp = 276.dp

        /**
         * **Total number of elements** in the shortcut bar = 6 quick selection emoticons + 1 additional emoticon + "more" = 8?
         *
         * No, according to actual data: `UnicodeEmojiCatalog.quickEntries` is a quick emoticon catalog,
         * Add "more" = **8**.
         *
         * ## Why define this number separately?
         *
         * N in the bar width formula `Padding×2 + Icon×N + Spacing×(N−1)` must be the **total number of elements**.
         * Previously, this N was implicit (the number of human flesh was 7), and "more" was missing.
         * As a result, the bar is 42dp narrower and the rightmost button is cropped.
         *
         * Now explicitly declared and asserted by `LongPressMenuStyleTest`
         * `N == number of expressions + 1` to prevent further leakage.
         */
        const val QUICK_ITEM_COUNT: Int = 8

        /**
         * Emoticon line height.
         *
         * ## 56 → 38 (shrunk by 1/3), and then remains at 38
         *
         * Coincidentally, "icon 26 + top and bottom padding 6×2 = 38" is also 38.
         * So the bar height remains unchanged after changing to content adaptive.
         */
        val EMOJI_BAR_HEIGHT: Dp = 38.dp

        /**
         * The left and right padding of the emoticon bar (the distance from the first icon to the left edge of the bar).
         *
         * 12dp Following Design: Breathing space left when the bar aligns with the left edge of the message bubble.
         */
        /**
         * The left and right inner spacing of the emoticon bar (the distance from the first/last icon to the edge of the bar).
         *
         * ## 12 → **6** (User 2026-12-09 "The left and right spacing of single-line emoticons is reduced by half")
         *
         * The bar width subsequently increased from 344 to 332 (`6×2 + 26×8 + 16×7`).
         */
        val EMOJI_BAR_PADDING_H: Dp = 6.dp

        /**
         * The left and right spacing between expressions.
         *
         * ## 16dp (specified by user 2026-12-09)
         *
         * are two different quantities from "top and bottom padding 6dp":
         * - Left and right spacing 16: between icons
         * - Top and bottom padding 6: between the icon and the top/bottom edge of the bar
         *
         * ## Why change to fixed value + bar width adaptive
         *
         * The old implementation used `Arrangement.SpaceBetween` to make 7 slots evenly divided and fixed 351 wide,
         * Spacing is passively calculated (18.33dp). The distance will drift when changing the size of the icon.
         * And "icon 26 + spacing 16" has no mathematical solution at 351 width.
         *
         * Now the spacing is **actively specified** 16dp, bar width = sum of content,
         * The three (icon/spacing/bar width) no longer interfere with each other.
         */
        val EMOJI_BAR_ITEM_GAP: Dp = 8.dp

        /**
         * Top and bottom padding of the emoticon bar (between the icon and the top/bottom edge of the bar).
         *
         * 6dp (specified by user 2026-12-09).
         * Bar height = icon 26 + 6×2 = 38, same as original 38.
         */
        val EMOJI_BAR_PADDING_V: Dp = 6.dp

        /**
         * Emoji lines have rounded corners.
         *
         * The design draft is 40 = half the height (56), which is a completely round head.
         * After changing the height to 38, take half of it to **19**, keeping the "complete round head" shape unchanged.
         */
        /**
         * The emoticon bar has rounded corners.
         *
         * ## 19 → **4** (User 2026-12-09 "The rounded corners are too big, change to 4dp")
         *
         * 19 is "half the height of 38" = completely round head (capsule shape). Users think the arc is too large,
         * Changed to 4dp slightly rounded corners, which is more consistent with the right angles of message bubbles and menu panels.
         */
        /**
         * The emoticon bar has rounded corners.
         *
         * ## 40 → 19 → 4 → **8** (user 2026-12-09 third round)
         *
         * - 40/19: Capsule shape with half height, too much curvature
         * - 4: Overturned, close to a right angle, no "card" feeling
         * - **8**: Slightly rounded corners, in harmony with the roundness of the message bubble, and not like a large capsule
         */
        val EMOJI_BAR_CORNER: Dp = 14.dp

        /**
         * Emote slot size. ✅ Design draft screen 15: 7 slots, each grid `40×40`, slot y = 8
         *
         * ## The exact x of the slot (actually measured in the design draft, not evenly divided)
         *
         * ```
         * 16/64/112/160/208/256/304
         * ```
         *
         * The step is always **48** (40 slots + 8 spacing), the first frame x=**16**,
         * The right edge of the last square = 304+40 = **344**, the remainder on the right is 351−344 = **7**.
         *
         * The left and right asymmetry (16 left / 7 right) is the original design draft, **Do not "correct" it to be centered**——
         * The end of this line is the "More" button. The design draft has it slightly retracted, which visually does not match the
         * Rounded edges are tangent.
         *
         * ## ⚠️ The x value written in the old comment is wrong
         *
         * Once wrote "x = 12, 64, 117, 169, 221, 274, 326"——
         * That is an **estimate** based on "351 equally divided into 7 squares", which is inconsistent with the actual design draft.
         * Now correct according to the actual measurement of the HTML design draft.
         */
        /**
         * Emoticon slot size (reduced by 1/3 on 2026-12-09).
         *
         * Design draft 40 → **27** (40 × 2/3 = 26.7, rounded to 27).
         * The slot is 6 larger than the icon, leaving click hotspot margin.
         */
        /**
         * Emote slot size.
         *
         * ## 40 → 27 → **30** (User 2026-12-09 "Reduced spacing by 4dp")
         *
         * The slot width is not an independent art value. It is deduced from the "bar width − 6 spaces":
         * ```
         * Available width 327 = 7 × slot width + 6 × spacing
         *
         * | Time | Slot Width | Spacing | Check |
         * |---|---|---|---|
         * | Reduced by 1/3 | 27 | 23 | 7×27 + 6×23 = 327 ✔ |
         * | Expression +4 | 30 | 19 | 7×30 + 6×19 = 327 ✔ |
         * | Icon changed 26 | **31** | **20** | 7×31 + 6×20 = 327 ✔ |
         * ```
         * What users see is "the spacing becomes smaller", but in reality, the groove width becomes larger——
         * Because the slots are evenly divided using `SpaceBetween`, the spacing is automatically determined by the slot width.
         *
         * ⚠️ Icon 26 slot must receive 31 (to maintain 2.5dp indentation),
         * The spacing is then returned from 16 to 20. **Smaller icons will inevitably lead to larger spacing**,
         * Since the bar width 351 is fixed, the total quantity is conserved.
         */
        val EMOJI_SLOT_SIZE: Dp = 31.dp

        /** Emoticon size. ✅ Design draft screen 15: 40 slots for **32×32** (retract 4 on each side)*/
        /**
         * Emoticon size (reduced by 1/3 on 2026-12-09).
         *
         * Design draft 32 → **21** (32 × 2/3 = 21.3, rounded to 21).
         * Slot 27 − Icon 21 = Leave a margin of 3 above and below.
         */
        /**
         * Emoticon size.
         *
         * ## 32 → 21 → 25 → 28 → **26** (multiple rounds of adjustments by user 2026-12-09)
         *
         * The last round of "Emoji 26": One step closer than 28, the slot corresponds to 33 → 31
         * (Keep the sides indented by 2.5dp: 31 − 26 = 5).
         *
         * ## Why can it match the icon (same 26) in the pop-up window?
         *
         * The shortcut bar and pop-up window are now **the same icon size**, which users see in both places
         * The expressions are the same size, and there will be no "suddenly smaller/larger" feeling when switching.
         */
        val EMOJI_ICON_SIZE: Dp = 26.dp

        /**
         * "More" button icon size.
         *
         * ## The same size as the emoticon (required by user 2026-12-08)
         *
         * User's original words: "The plus icon on the far right is the same size as the expression."
         * So it is directly equal to [EMOJI_ICON_SIZE], without defining the value separately.
         *
         * ## ⚠️ It was once changed to 28 privately, and has been changed back to 32
         *
         * I once changed [EMOJI_ICON_SIZE] from 32 in the design draft to 28 because "it looked crowded".
         * And write down the reason for "the visual weight is too large". That is **my subjective judgment instead of the design draft value**,
         * It is a typical self-assertion.
         *
         * Design draft screen 15 Actual measurement: slot 40, icon 32, four sides retracted 4.
         * Changed back to 32. If you really need to adjust it down, you should confirm it with the user first instead of making the decision yourself.
         */
        val EMOJI_MORE_ICON_SIZE: Dp = EMOJI_ICON_SIZE

        /** Operate column size. ✅ Design draft: `160×272`, rounded corners 20*/
        /**
         * The minimum width of the first-level panel (when the content is longer, it is allowed to be expanded according to the content).
         *
         * ## 160 → 150 → **140** (user "reduced" twice on 2026-12-09)
         *
         * The item width then goes from 128 → 118 → **108** (= panel width − 2×16 padding).
         * 108 It is enough to put the two-character words "reply/forward/delete/withdraw/more";
         * No matter how narrow it is, consider shortening the copy or changing it to icons + short words.
         */
        val ACTION_PANEL_WIDTH: Dp = 140.dp

        /**
         * The minimum width of the secondary panel (when the content is longer, it is allowed to be expanded according to the content).
         *
         * ✅ Design Draft Screen 19 Actual measurement: Secondary panel **150** wide (Level 160),
         * Inner item 118 width, left padding 16 → 150 = 16 + 118 + 16.
         *
         * ## Why is it 10dp narrower than level one?
         *
         * The first level includes longer words such as "forward/withdraw", and the second level is "copy/mark/multi-select/collect"
         * For this type of two-character word, 118 wide items are enough.
         *
         * If you draw two different widths in the design draft, just follow it. Don’t widen the second level in order to “align the two levels”——
         * That will leave a blank space on the right side of the secondary.
         */
        /**
         * Secondary panel width.
         *
         * ## 150 → 140 → **130** (user "reduce" twice on 2026-12-09)
         *
         * The item width is 130 − 32 = 98, which is enough for "delete/mark/multi-select/favorite".
         */
        val ACTION_PANEL_WIDTH_SECONDARY: Dp = 130.dp
        val ACTION_PANEL_CORNER: Dp = 20.dp

        /**
         * The projection height of the operation panel (user 2026-12-09 requested "add a rounded border with shadow to the menu").
         *
         * ## Why is 8dp
         *
         * The panel itself is only 160×272 and floats above the entire page. The function of shadow is
         * **Separate this layer from the content below** to let users know that "this is a floating layer".
         *
         * - Below 4dp: the shadow is almost invisible, just like no shadow is added
         * - 12dp or above: the projection area is too large and the small panel looks dirty and moldy
         * - 8dp: The floating can be clearly seen without spreading to interfere with adjacent panels.
         *
         * The first and second levels are drawn separately, so there is a 12dp gap between the two levels.
         * You will see the boundary between the two shadows at the same time - this is the visual evidence of "separate".
         */
        val ACTION_PANEL_SHADOW: Dp = 8.dp

        /**
         * The stroke width of the operation panel (user 2026-12-09 requested "rounded border").
         *
         * 1dp is a common value for "border but not stealing the show": less than 1dp on high-density screens
         * Will be rendered as semi-transparent pixels, larger than 1dp will look like a color block box.
         *
         * Use `outlineVariant` for color (instead of pure black/gray): it is the color in the skin
         * Token specially prepared for "dividers/borders", both dark and light skins are coordinated.
         */
        val ACTION_PANEL_BORDER_WIDTH: Dp = 1.dp

        /**
         * The transparency of the floating layer stroke (user 2026-12-09 "The border color is too dark, change it to lighter and lighter").
         *
         * ## Why use alpha instead of adding a new color Token?
         *
         * The stroke color is `colors.divider` (the three sets of skins are #D9D9D9 / #DDD1BF / #35454F).
         * Using it directly is too dark - `#D9D9D9` is a clear solid line on a white background,
         * Floating layers originally rely on shadows to distinguish levels, but adding solid borders makes them look dirty.
         *
         * After adding a layer of alpha:
         * - Light skin: #D9D9D9 @ 40% ≈ #F0F0F0, with just a hint of contour left
         * - Dark skin: #35454F @ 40% also lightens to blend with darker skin
         *
         * The advantage is that **three sets of skins are automatically adapted**, so there is no need to maintain three new color values.
         *
         * ## Why is it 40%
         *
         * - Above 70%: Still like a solid line, the user said "too deep" has not been resolved
         * - Below 20%: Almost invisible, which means no borders are drawn, adding code in vain
         * - 40%: Can see "there is a boundary here", but does not take away the layering effect of shadows
         */
        const val BORDER_ALPHA = 0.4f

        /** Single action item size. ✅ Design draft: `128×48`, rounded corners 12, left and right inner spacing 16*/
        val ACTION_ITEM_WIDTH: Dp = 128.dp
        val ACTION_ITEM_HEIGHT: Dp = 48.dp
        val ACTION_ITEM_CORNER: Dp = 12.dp

        /**
         * Spacing between action items. ✅ Design draft screen 15: **2dp**.
         *
         * ## How is this 2dp calculated (not estimated)
         *
         * Design draft panel `160×272`, top and bottom padding 12, 5 items, each item height 48:
         *
         * ```
         * 272 = 12 (top) + 5×48 + 4×gap + 12 (bottom)
         *     = 24 + 240 + 4×gap
         * → 4×gap = 8
         * → gap = 2
         * ```
         *
         * Top value of the actual measured item in the design draft: `12 / 62 / 112 / 162 / 212`,
         * The step is always **50** = 48 + 2, which is completely consistent with the above formula.
         *
         * ## What will happen if it is missing?
         *
         * The panel height becomes `24 + 240 = 264`, which is 8dp** shorter than the design draft;
         * The 5 items are closely connected and visually connected, and it is not obvious that they are 5 independent clickable areas.
         */
        val ACTION_ITEM_GAP: Dp = 2.dp

        /** The size of the icon within the action item. ✅ Design draft: `32×32`, 0 from the left of the item and 8 from the top*/
        val ACTION_ICON_SIZE: Dp = 32.dp

        /** Action item text. ✅ Design draft: `16px`, 38 from the left side of the item and 10 from the top*/
        val ACTION_TEXT_SIZE: Int = 16

        /**
         * The order of the **Level 1** menu (specified by user 2026-12-22).
         *
         * > "Long press menu: Reply, Forward, Copy, Withdraw, More"
         *
         * These five items are actions that the user must decide immediately after clicking on the menu, and are fixed on the outermost layer.
         * "More" is always last and always exists - it is the only entrance to the secondary menu.
         *
         * ## Why is it no longer a "complete sequence list"
         *
         * The old implementation arranges 14 items into a List and filters the rendering by message. The height of the panel changes with the number of items.
         * (5~10 items). After user requirements are stratified, 5 items are fixed at the first level and on demand at the second level.
         * A List cannot express the matter of "divided into two layers", so it is split into
         * [PRIMARY_ORDER] + [OTHER_ORDER] two tables.
         */
        val PRIMARY_ORDER: List<LongPressAction> = listOf(
            LongPressAction.Reply,
            LongPressAction.Forward,
            LongPressAction.Copy,
            LongPressAction.Unsend,
            LongPressAction.More,
        )

        /**
         * **Secondary** menu sequence (click "More" to expand).
         *
         * ## The user specifies the first four items (2026-12-22)
         *
         * Delete/mark/multi-select/favorite in the order given by the user.
         *
         * ## Translation/hidden translation has been removed (deleted by user on 2026-12-08); speech-to-text removed on 2026-12-24
         *
         * > "Remove voice playback and forward translation. Translate/hidden translations are mutually exclusive. A maximum of 6 can be displayed at the second level and still be received."
         *
         * Only 6 caps remain at Level 2. Two reasons for deletion:
         *
         * - **Voice Play**: The speech bubble itself is the play button, and the next item in the menu is the repeat entry.
         * - **Forward translation**: Rely on the forwarding selection page (not done yet), and "forward plain text"
         *   The variant user didn’t mention it, it’s better not to do it than to do it half-finished.
         *
         * ## Translate/hide translations are mutually exclusive
         *
         * Only one of them appears at the same time (switched by [otherActionsFor] according to whether there is a translation).
         * Therefore, the actual maximum number of "6 items in the table and inside the table" that can be rendered at the same time is 6 items - both will not appear at the same time.
         */
        val OTHER_ORDER: List<LongPressAction> = listOf(
            LongPressAction.Delete,
            LongPressAction.Mark,
            LongPressAction.MultiSelect,
            LongPressAction.Collect,
            // The emoticon reply is in the row at the top of the menu, not in the operation column.
            // It appears in this table just because the invariant "the entire enumeration set is covered by two tables" is established.
            // (see `LongPressMenuActionsTest`), the UI will filter it out when actually rendering.
            LongPressAction.Reaction,
        )

        /**
         * Menu items that are explicitly removed by the user and are **no longer rendered**.
         *
         * ## Why list it separately instead of directly deleting the enumeration value?
         *
         * `LongPressMenuActionsTest` has an invariant:
         * "Complete set of enumerations = first-level table ∪ second-level table" is used to prevent "new enumerations but forgot to put them in the table.
         * Causes this item to never be seen."
         *
         * Now the translation is removed, but the enumeration value cannot be deleted - the business layer (`LongPressAction`
         * Distribution, embedding, and possible future reactivation) are still referencing them. Deleting it will cause
         * A bunch of `when` branch adjustments, and that's **for a pure UI decision to touch the business layer**,
         * Not a good deal.
         *
         * Compromise: Make a separate "removed" table and let the invariants become
         * "The complete collection of enumerations = Level 1 ∪ Level 2 ∪ Removed" is still not repeated.
         *
         * ## 2026-12-09 User request: "Remove the translation button in the secondary menu"
         *
         * Translation and hidden translation are two co-located items, so they should be removed together.
         * After removing the second level, there are 5 items left, height `12×2 + 5×48 + 4×2 = 272`
         * —— Exactly the same height as level one, and the overflow upward movement will only be triggered on extremely small screens.
         *
         * ## ⚠️ Known conflict with v4 manifest (user adjudicated)
         *
         * `IM Function List_Cut Version_v4.xlsx` writes:
         * > "Remove more panel translation entries (long press menu translation/hide translation/forward translation to retain)"
         *
         * Literally, what has been removed is the "Translation **entry** in the more panel",
         * The translation item in the long press menu should be retained.
         *
         * However, the user 2026-12-09 clearly ruled "continue to remove" because the interface
         * There are indeed extra entrances. **User Decisions > v4 Checklist** (see RULES conflict resolution order).
         *
         * To restore in the future: Move `Translate` / `HideTranslation` back from this table
         * `OTHER_ORDER`, and change `SECONDARY_MAX_ITEMS` back to 6,
         * The branch of `LongPressAction.isAllowedFor` has always been intact.
         */
        val REMOVED_ORDER: List<LongPressAction> = listOf(
            LongPressAction.Translate,
            LongPressAction.HideTranslation,
        )

        /**
         * The maximum number of items in the secondary menu **visible** at the same time.
         *
         * ## 6 → 5 (user 2026-12-09 "Remove translation button in secondary menu")
         *
         * After removing translation and speech-to-text, 4 items are actually visible in the second level.
         *
         * ## By the way, the problem of "the second level is higher than the first level" is solved.
         *
         * When there are 6 items, the second level is `12×2 + 6×48 + 5×2 = 322`, which is 50dp higher than the first level 272.
         * `resolveSecondaryShift` needs to be moved up to fit on the screen.
         * Now 5 items: `12×2 + 5×48 + 4×2 = 272` —— **Exactly the same height as level 1**,
         * The two-level bottom edges are naturally aligned, and the overflow upward movement will only be triggered on extremely small screens.
         *
         * It is also the upper bound of the number of items in [OTHER_ORDER] that "can actually be rendered". It is used as an assertion in the single test.
         */
        const val SECONDARY_MAX_ITEMS: Int = 5

        /**
         * The union of all menu items (only for single test verification "the enumerations are all classified into layers").
         *
         * ⚠️ Don’t use it for rendering in the UI - it will flatten the two layers again.
         */
        val ALL_ORDER: List<LongPressAction> = PRIMARY_ORDER + OTHER_ORDER

        /**
         * Calculate the actual rendered items of the **Level 1** menu by message.
         *
         * The order is fixed to [PRIMARY_ORDER], and only filtering of "whether this message contains this item" is performed.
         * "More" is always reserved - see [LongPressAction.More].
         */
        fun primaryActionsFor(message: NIMessage): List<LongPressAction> =
            PRIMARY_ORDER.filter { it.isAllowedFor(message) }

        /**
         * Calculate the actual rendered items of the **secondary** menu by message.
         *
         * ## Translate/hide translations are mutually exclusive (2026-12-08 user confirmed)
         *
         * There is no translation → "Translation" is displayed; there is translation → "Hide translation" is displayed.
         * Both will not appear at the same time, so the number of items visible at the same time in the second level is still 6.
         *
         * The input of this judgment is `message.translation`, not an external parameter——
         * Passing parameters will give the UI a chance to pass errors (for example, old values are cached),
         * And message is the only source of truth.
         *
         * @param message The message of long press
         */
        fun otherActionsFor(message: NIMessage): List<LongPressAction> {
            val translated = message.translation.isNotBlank()
            return OTHER_ORDER.filter { action ->
                // The entrance to Reaction is in the emoticon row at the top of the menu, not in the operation column.
                // It's in OTHER_ORDER just to override the enumeration and is always excluded when rendering.
                if (action == LongPressAction.Reaction) return@filter false
                if (!action.isAllowedFor(message)) return@filter false
                when (action) {
                    // Hide "Translation" when there is a translation, otherwise hide "Hide Translation"
                    LongPressAction.Translate -> !translated
                    LongPressAction.HideTranslation -> translated
                    else -> true
                }
            }
        }

        /**
         * The padding of the popup position.
         *
         * The left edge of the design document container is 38 and the top edge is 201. But that was "the message was long pressed in the middle of the screen"
         * The result is not a fixed value - the real position must follow the message.
         *
         * So here we only set the minimum margin**: at least 12 from the left and right of the screen, and at least 8 from the bottom of the header bar.
         * The specific position is calculated by [LongPressMenuPlacement] according to the message rectangle.
         */
        val SCREEN_MARGIN: Dp = 12.dp
    }

    // ══════════════════════════════════════════════════════════════
    // Expression reply (Reaction)
    // ══════════════════════════════════════════════════════════════

    /**
     * The color of the quick emoticon entrance icon.
     *
     * ✅ The `strokes` of the design draft `214:2083` is `rgba(0.333,0.333,0.333)` = **#555555**.
     *
     * ## History: There used to be a whole set of "expression + number of people" chip measurements here
     *
     * That set of values (`GROUP_WIDTH=279`, `ITEM_HEIGHT_*`, `COUNT_*`) is derived from
     * Copied from Ardot `214:2033`, but with the wrong structure:
     * I understand the "expression reply area" as a line-wrapable chip list.
     * The actual structure of screen 20 is a fixed 48 square floating layer (see [ReactionOverlay]).
     *
     * The two are not "parameters are different", but the topology is different - the chip list is a fluid layout,
     * The floating layer is positioned according to coordinates. Therefore, the old metrics have been deleted entirely and compatibility is not retained.
     * To prevent people from mistakenly thinking that it is still available.
     */
    /**
     * Undo the "Re-edit" button in the prompt.
     *
     * ## Value source
     *
     * Old project `normal_chat_message_revoked_normal_view.xml`:
     * ```xml
     * <TextView android:id="@+id/tv_action"
     *     android:layout_marginStart="@dimen/dimen_6_dp"
     *     android:textSize="@dimen/text_size_16"
     *     android:textColor="@color/color_007aff"
     *     android:drawablePadding="@dimen/dimen_5_dp"
     *     app:drawableEndCompat="@drawable/ic_right_arrow_blue" />
     * ```
     */
    object Revoke {

        /**
         * The space between the prompt copy and the button. ✅ Old project `dimen_6_dp`
         *
         * Our font size on both sides is smaller than the old project (12sp vs 16sp), 6dp is still suitable:
         * If it is too close, it will be regarded as one sentence, if it is too far, it will be regarded as two independent elements.
         */
        val REEDIT_GAP: Dp = 6.dp

        /** Button font size. ✅ Old project `text_size_16`*/
        val REEDIT_FONT_SIZE: Int = 16

        /**
         * Click on the hot area padding.
         *
         * The old project button is a pure TextView, click area = text area (about 60×22dp),
         * On the small side. Here, add 4dp to the top and bottom to make the hot area ~30dp high.
         * Close to half of Material’s recommended 48dp, a compromise that is clickable but does not destroy the layout.
         */
        val REEDIT_PADDING_H: Dp = 4.dp
        val REEDIT_PADDING_V: Dp = 4.dp

        /** Click on the ripple fillet. 8dp is consistent with other small buttons in the project*/
        val REEDIT_CORNER: Dp = 8.dp

        /**
         * The validity period of "re-edit".
         *
         * ✅ Old project `MessageHelper.REVOKE_TIME_INTERVAL = 2 * 60 * 1000`
         *
         * Messages withdrawn beyond this time will no longer display the "Re-Edit" button——
         * The semantics is "You can change what you just withdrawn, but you won't be allowed to change it after too long."
         */
        const val REEDIT_WINDOW_MS: Long = 2 * 60 * 1000L
    }

    object Reaction {
        /** The icon color of the quick emoticon entry. ✅ Design draft 214:2083: `#555555`*/
        val ADD_REACTION_TINT: Color = Color(0xFF555555)
    }

    /**
     * The horizontal bar that **displays emoticon replies** in the message list (below the bubble).
     *
     * The difference between ## and [ReactionOverlay] (easy to confuse)
     *
     * | | `ReactionOverlay` | `ReactionBar` (this object) |
     * |---|---|---|
     * | Position | Outside the bubble **upper right corner** | Below the bubble **bottom** |
     * | Content | Single icon | Multiple "emoticons + count" |
     * | Function | "Add emoticon" entrance | Show what responses have been made |
     *
     * ## Value source
     *
     * Design draft ardot `214:3597` Exported image (2x) pixel by pixel actual measurement:
     * ```
     * Icon diameter 32px → 16dp
     * Icon spacing 39px → 4dp (between white circles)
     * Bubble bottom to icon top 2px → 1dp
     * ```
     * The actual measurement of the container background/border is **None** (the icon falls directly on the page background).
     */
    /**
     * CDR (call record) bubbles.
     *
     * ✅ All taken from the old project `normal_chat_message_call_view_holder.xml`:
     * - icon `24dp × 24dp`
     * - Spacing between icon and text `8dp` (old project `marginStart/marginEnd = 8dp`)
     * - text `16sp` (old project `textSize = 16`)
     */
    object Call {

        /** Icon size. ✅ Old project `dimen_24_dp`*/
        val ICON_SIZE: Dp = 24.dp

        /** The spacing between the icon and the copy. ✅ Old project `dimen_8_dp`*/
        val ICON_GAP: Dp = 8.dp

        /** Copywriting font size. ✅ Old project `text_size_16`*/
        const val TEXT_SIZE: Int = 16
    }

    /**
     * @ mention in the message (`341:4271` in the design draft Ardot `341:4270` bubble).
     *
     * ## Actual test of design draft
     *
     * | item | value |
     * |---|---|
     * | Background color | `#D6E5F6` (rgb 0.8392/0.8980/0.9647) |
     * | Text color | `#1861DF` (rgb 0.0941/0.3804/0.8745) |
     * | Rounded corners | 8 (the four corners are the same, **not a capsule**) |
     * | Inner distance | left and right 4, top and bottom **0** |
     *
     * ## Why is the fillet fixed at 8 instead of 50%?
     *
     * Design draft `cornerRadius = 8`. @ The height of the area is stretched by the row height (about 22.5),
     * If calculated by capsule, it will become 11.25 - **Visually obviously different**, you cannot use `CircleShape` to save trouble.
     */
    object Mention {

        /** @Background color. ✅ Design draft `341:4271` fills*/
        val BG_COLOR = Color(0xFFD6E5F6)

        /** @ text color. ✅ Design draft `341:4272` fills*/
        val TEXT_COLOR = Color(0xFF1861DF)

        /** @Background rounded corners. ✅ Design draft `341:4271` cornerRadius*/
        val CORNER: Dp = 8.dp

        /** Left and right inner spacing. ✅ Design draft `341:4271` padding.left/right*/
        val PADDING_H: Dp = 4.dp
    }

    object ReactionBar {

        /** Quick expression entrance/chip geometric size: maintain 18dp.*/
        val EMOJI_SIZE: Dp = 18.dp

        /** The actual size of the reply emoticon drawn below the message bubble: only the icon is reduced, and the chip frame is not changed.*/
        val BUBBLE_EMOJI_SIZE: Dp = 14.dp

        /**
         * The spacing between chip content (icon + number) and background, **uniform 2dp on all four sides**.
         *
         * User 2026-12-11:
         * > "Reply form, set the top, bottom, left and right spacing between the icon, text and background to 2dp"
         *
         * Replaced the old design value of 4dp (when the chip was 26dp high).
         * Now chip height = 2 + 18 + 2 = **22dp**; cannot follow the icon in the bubble to shrink.
         */
        val CONTENT_PADDING: Dp = 2.dp

        /**
         * The actual padding of the chip content (icon + number).
         *
         * ## Why not use [CONTENT_PADDING] directly?
         *
         * Border (white frame [ITEM_STROKE_WIDTH] + my outdated blue frame [SELF_STROKE])
         * is drawn on the **inside** of the edge of the container. If padding is only 2dp, the content will stick to the border.
         * Even covered by it (User 2026-12-11: "The background size and borders are not adjusted,
         * Overlay emoticon appears").
         *
         * So: `padding = visual spacing (2dp) + total border thickness`,
         * Ensure that the **visual distance** of "icon/number → inner edge of the border" is exactly 2dp.
         */
        val CONTENT_PADDING_WITH_BORDER: Dp
            get() = CONTENT_PADDING + ITEM_STROKE_WIDTH + SELF_STROKE

        /**
         * The minimum height of the chip.
         *
         * Must **also** include content, visual spacing and border margin,
         * Otherwise, after the blue frame is retracted, the available space is less than the content → the content overflows and covers the border.
         *
         * ⚠️ Use `heightIn(min = ...)` instead of fixed `height`:
         * When the system font is enlarged, the Text line height will exceed the icon, and the text will be cropped at a fixed height.
         */
        val CHIP_MIN_HEIGHT: Dp
            get() = EMOJI_SIZE + CONTENT_PADDING_WITH_BORDER * 2

        /** The minimum width and height of a single emoticon chip are the same to ensure that the icon remains a perfect circle after being reduced.*/
        val CHIP_MIN_WIDTH: Dp
            get() = CHIP_MIN_HEIGHT

        /**
         * The spacing between chips. ✅ Design draft `341:5456` "Emoji" container: `gap = 4`
         */
        val ITEM_GAP: Dp = 4.dp

        /**
         * chip rounded corners. ✅ Design draft `341:5412`: `cornerRadius = 20`
         *
         * Chip height 26 → The upper limit of the radius is 13; the design draft gives 20 which is equivalent to a "full circle".
         * Here, `RoundedCornerShape(50)` is used to express a full circle, which is more stable than hard-coding 20
         * (In the future, the chip will not become a rounded rectangle as it becomes taller).
         */
        val ITEM_PERCENT_CORNER: Int = 50

        /**
         * chip base color. ✅ Design draft `341:5412` fills: `rgb(0.9408, 0.9485, 0.96)` = `#EFF1F4`
         *
         * ⚠️ Early comments recorded `#F0F2F5`, which is the background color of the outer bubble;
         * Chip's own base color is `#EFF1F4` (slightly darker).
         */
        val ITEM_BG = Color(0xFFEFF1F4)

        /**
         * chip stroke color (default state). ✅ Design draft `341:5412` strokes: `#FFFFFF`
         *
         * 1dp white stroke gives the chip a clear outline on the edge of the bubble.
         */
        val ITEM_STROKE = Color(0xFFFFFFFF)

        /** chip stroke width. The design draft does not give a specific value, so press 1dp (visually equivalent to the design draft 1px @1x)*/
        val ITEM_STROKE_WIDTH: Dp = 1.dp

        /** The width of the blue inner stroke I clicked remains the same as the default white outer stroke.*/
        val SELF_STROKE: Dp = 1.dp

        /**
         * The spacing between numbers and icons. ✅ Design draft `341:5412`: `gap = 4` (Row’s gap, acts on icon ↔ number)
         */
        val COUNT_GAP: Dp = 4.dp

        /**
         * Count number. ✅ Old project `countTextSizeSp` = 11
         *
         * The font size of the design draft exists in textStyle, but the tool does not parse it out;
         * The value is based on the old project and is consistent with the old implementation.
         */
        val COUNT_FONT_SIZE: Int = 11

        /**
         * The overall upward movement of the emoticon bar. ✅ Design draft `341:5314` "Emoji" container: `y = -12`
         *
         * chip height 26, move up 12 → about 46% of the area is pressed on the lower edge of the bubble.
         *
         * ⚠️ This is **negative direction detection**: converted from `ReactionBar` to `offset(y = -..)` +
         * `layout { }` shrinks the height so that the sibling nodes below are not stretched.
         *
         * The old value `-EMOJI_SIZE/3` (= −5.33, that is, "move up 1/3") is the caliber of 2026-12-09,
         * User 2026-12-10 changed to "according to the design draft −12".
         */
        val LIFT: Dp = 12.dp

        /**
         * Line spacing when wrapping.
         *
         * The design draft only has a single line and this value is not given. Take 4dp consistent with `ITEM_GAP`,
         * Maintain the grid feel of "the same horizontal and vertical spacing".
         */
        val ROW_GAP: Dp = 4.dp

        /**
         * Count display upper limit.
         *
         * User 2026-12-10: "100 and above show 99+".
         * Avoid chip widening frequently due to changes in the number of digits.
         */
        const val COUNT_MAX: Int = 99
    }

    /**
     * Group message read progress ring.
     *
     * The design draft did not draw this status (only the double check mark of "Read Complete" was drawn),
     * The size follows [Row.READ_ICON_SIZE] to ensure that when switching between "progress ring ↔ double check"
     * The message line height and position do not jump.
     */
    object ReadProgress {

        /** The outer diameter of the ring. Consistent with the double tick icon*/
        val SIZE: Dp = 16.dp

        /**
         * The line width of the ring.
         *
         * Draw a 1.5dp line on the 16dp ring: you can see clearly "there is an empty ring here" at 0%,
         * It will not be too thick to cover the bubble background that should be revealed in the middle.
         */
        val STROKE: Dp = 1.5.dp
    }

    /**
     * The read status is uniformly green: `#269244`.
     *
     * User 2026-12-23 specified: group chat read progress ring, single chat/group chat read completion icon
     * Use this value uniformly, without following `colors.success` (global semantic colors are also used in other scenarios).
     */
    val ReadStatusColor: Color = Color(0xFF269244)

    /**
     * Mark mark under the bubble ("Zhang San Marked" + thumbtack).
     *
     * ## Position and sequence (determined by user on 2026-12-14)
     *
     * > "Mark's logo and copy are under the bubble. If there is an emoticon reply, it will be under the emoticon reply."
     *
     * So the vertical order is fixed as: **Bubble → Expression bar → Mark row**.
     *
     * ## Value source
     *
     * The benchmark is the design draft `413:5656` (file `753225557995443`), which is converted by 3 after exporting 3x.
     * This node was originally drawn on the "Sender Name Line", but the user requested that it be placed below the bubble.
     *
     * So there are two types of deviations from the design draft, and neither of them can be changed casually:
     * | Item | Design Draft | Present Value | Reason |
     * | --- | --- | --- | --- |
     * | Line height | 20dp | 20dp (unchanged) | The position has changed but the content height has not changed |
     * | Thumbtack | 11dp | **16dp** | User 2026-12-14 Visual adjustment (11→22→10→16) |
     * | Top and bottom padding | 9dp | 0 (use `TOP_GAP` instead) | 9dp is the specification of the name line and does not fit below the bubble |
     */
    object MarkBadge {

        /**
         * Row height.
         *
         * ✅ Design draft `413:5656`: 20dp.
         *
         * Thumbtack 16dp + 13sp copy (line height 120% ≈ 15.6dp) can fit within 20dp
         * (Leave 2dp above and below the icon), so the original value of the design draft is used.
         *
         * Fixed row height instead of `hugContents`: to make the content taller,
         * The difference in font size measurement in different languages will cause the line height to jump, and the Mark line to rise and fall accordingly.
         */
        val ROW_HEIGHT: Dp = 20.dp

        /**
         * Thumbtack icon size.
         *
         * User set **16dp** on 2026-12-14.
         *
         * Iterative process: Design draft 11 → Try 22 (too big) → Try 10 (too small) → **16**.
         * 16dp is slightly larger than the 13sp text height of the copy, and the thumbtack is eye-catching enough as a prefix mark.
         * It won’t overwhelm the text like 22dp.
         */
        val ICON_SIZE: Dp = 16.dp

        /**
         * Spacing between thumbtack and copy. ✅ Design draft `413:5656`:
         * The right edge of the push pin x=54px, the left edge of the text x=72px → 18px / 3 = **6dp**
         */
        val ICON_TEXT_GAP: Dp = 6.dp

        /**
         * Copywriting font size. ✅ Design draft `413:5656`: `fontSize = 13`, line height 120%
         *
         * ⚠️ 12sp is not "secondary text" - the design draft is at the same level as the sender's name,
         * Use 13 to maintain consistent visual weight with the name line.
         */
        val FONT_SIZE: Int = 13

        /** Copywriting line high multiple. Design draft `lineHeight = 120%`*/
        const val LINE_HEIGHT_RATIO: Float = 1.2f

        /**
         * Mark line and the space above the element (emoji bar/bubble).
         *
         * The design draft does not have this value (the original draft is the name line, not under the bubble).
         * Take 4dp - consistent with `ReactionBar.ROW_GAP` and the regular spacing of each element in the message,
         * Maintain the rhythm of "unified 4dp of subsidiary information under the bubbles".
         */
        val TOP_GAP: Dp = 4.dp
    }

    /**
     * Map (location) message bubble.
     *
     * The geometry/font size follows the normal layout of the old project `normal_chat_message_location_view_holder.xml`:
     * - Width 260dp (fixed size), rounded corners 12dp
     * - Title 16sp, address 12sp, map area height 88dp
     *
     * The colors are unified according to the new project theme token (see `LocationBubble`), and the old project color values are not hard-coded.
     */
    object LocationBubble {

        /** Bubble width (fixed 260dp)*/
        val WIDTH: Dp = 260.dp

        /** Rounded corners (old project `normal_chat_message_location_bg` corner_radius 12dp)*/
        val CORNER: Dp = 12.dp

        /** Stroke width (old project 1dp `#E2E5E8`, color uses theme divider)*/
        val BORDER_WIDTH: Dp = 1.dp

        /** Title/address left and right padding (old project marginLeft/Right 16)*/
        val TEXT_PADDING_H: Dp = 16.dp

        /** Title top margin (old project marginTop 12)*/
        val TITLE_TOP_GAP: Dp = 12.dp

        /** Address bottom margin (old project marginBottom 5)*/
        val ADDRESS_BOTTOM_GAP: Dp = 5.dp

        /** Title font size (old project text_size_16)*/
        val TITLE_FONT_SIZE: Int = 16

        /** Address font size (old project text_size_12)*/
        val ADDRESS_FONT_SIZE: Int = 12

        /** Map area height (old project 88dp)*/
        val MAP_HEIGHT: Dp = 88.dp

        /** Map center mark size (old project 20dp)*/
        val MARKER_SIZE: Dp = 20.dp
    }
}
