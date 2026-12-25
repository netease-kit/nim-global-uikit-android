/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme.token

import androidx.compose.ui.graphics.Color

/**
 * Semantic color palette.A set of [SkinColors] is a complete color scheme:
 *
 * - Hold one copy of each set of skins (one copy each of Default/Warm Sand/Dark)
 * - [com.netease.yunxin.kit.chatcore.theme.Skins.Dark] holds the swatches for dark skins
 *
 * All fields are **semantic names**, and no specific color value meaning appears (not called `blue500`).
 * Business codes are prohibited from directly reading this class, and the current effective color palette can only be obtained through `NIMTheme.colors`.
 *
 * @see com.netease.yunxin.kit.chatcore.theme.NIMTheme
 */
data class SkinColors(
    // ---- Brand and main color ----
    /** Main brand color, main button */
    val primary: Color,
    /** Text/icon on main color */
    val onPrimary: Color,
    /** Main color press state, emphasis */
    val primaryVariant: Color,
    /** Secondary button, selected state */
    val secondary: Color,
    /** Content on secondary colors */
    val onSecondary: Color,

    // ---- Surface and Background ----
    /** Page/card background */
    val surface: Color,
    /** Secondary card, input area background */
    val surfaceVariant: Color,
    /** main text */
    val onSurface: Color,
    /** Secondary text, hint */
    val onSurfaceVariant: Color,
    /** Global background color (usually the same as surface or lighter) */
    val background: Color,
    /** dividing line */
    val divider: Color,

    /**
     * Drop shadow color (overlay/card's shadow).
     *
     * ## Why use a single Token instead of writing it in black?
     *
     * The shade "Black Translucent" is correct on light skin; but on dark skin
     * The background itself is dark, and if you suppress the black shadow, it will disappear - there is no visual hierarchy.
     *
     * You need a projection color that **changes with the skin**: light colors tend to be neutral black, dark colors tend to be pure black and heavier,
     * Warm sand skin tends to be brownish gray.In this way, the "floating feeling" of the floating layer under the three sets of skin is consistent.
     *
     * Users usually use it this way:
     * ```
     * Modifier.shadow(
     *     elevation = 8.dp,
     *     ambientColor = colors.shadow,
     *     spotColor = colors.shadow,
     * )
     * ```
     */
    val shadow: Color,

    // ----IM bubble (core semantics)----
    /** Self message bubble background */
    val bubbleSelf: Color,
    /** own bubble text */
    val onBubbleSelf: Color,
    /** Opposite party message bubble background */
    val bubbleOther: Color,
    /** Opponent's bubble text */
    val onBubbleOther: Color,
    /** Link color in your own bubble */
    val bubbleLinkSelf: Color,
    /** The link color in the opponent's bubble */
    val bubbleLinkOther: Color,
    /** Quote/reply area background */
    val quoteBackground: Color,

    // ---- Unread and Tips ----
    /** Unread corner mark background color */
    val unreadBadge: Color,
    /** Unread corner number color */
    val onUnreadBadge: Color,

    // ----Chat Message(P4)----
    /**
     * **Loading placeholder background** for image/video messages.
     *
     * ## Why not use `surfaceVariant`
     *
     * The three sets of skins `surfaceVariant` are all “page-level” neutral colors;
     * The picture placeholder is drawn in the **bubble area** and needs to be visible different from the bubble background color.
     * Otherwise, loading and "blank bubbles" cannot be distinguished.
     *
     * ## Value selection principle: One step in the same direction as the bubble bottom (contrast between 1.1~1.5)
     *
     * | Skin | Bubble base | Placeholder base | Comparison |
     * | --- | --- | --- | --- |
     * | Default | #F3F3F3 | #E4E6E9 | 1.13 |
     * | WarmSand | #EFE7DA | #E0D4C2 | 1.19 |
     * | Dark | #2A3942 | #1F2C34 | 1.20 |
     */
    val bubbleImagePlaceholder: Color,

    /**
     * Voice waveform: Color of the **played part**.
     *
     * The waveform is drawn on the bubble background, so it must be readable on the **bubble bottom** (UI component requirement ≥ 3:1).
     * You cannot use `onBubbleSelf` - that is a text color. Using text color for the entire waveform will look too heavy.
     */
    val audioWaveOn: Color,

    /**
     * Voice waveform: The color of the **unplayed part**.lighter than [audioWaveOn],
     * But it still needs to be discernible on the bubble bottom (≥ 3:1, here it is slightly lower to ensure the level).
     */
    val audioWaveOff: Color,

    /**
     * The **track** color of the attachment upload progress circle.
     *
     * Draw on the bubble base.`divider` has enough contrast on neutral color bubbles, but
     * The colored bubbles (light green for Default, dark green for Dark) will disappear, so they are defined separately.
     */
    val sendProgressTrack: Color,

    /**
     * Color of time separated text.
     *
     * ## ⚠️ There is no `#999999` that copies the design draft here.
     *
     * The design draft was given to `#999999`, but it only has **2.85:1** on a white background.
     * Does not meet WCAG text 4.5:1.The timestamp is text-level information (users need to rely on it to determine the message time).
     * It is not a decoration, so it must be compliant.
     *
     * Processing: Keep the same hue, press it deeper to `#767676` (4.54:1), it is still visually "secondary gray".
     *
     * | Skins | Values | Comparison (at bottom of page) |
     * | --- | --- | --- |
     * | Default | #767676 | 4.54 ✅ |
     * | WarmSand | #756354 | 5.32 ✅ |
     * | Dark | #9AA7B0 | 7.55 ✅ |
     */
    val messageTimeText: Color,

    // ---- Recent search lines ----
    /**
     * The color of the "Delete" button to the right of the recent search row.
     *
     * Design draft 1.svg: `fill="#515151"` is a 10×10 thin line X.
     *
     * Why not reuse [onSurfaceVariant]: The one under the Default skin is `#999999`,
     * It is much lighter than the `#515151` of the design draft, and the delete button will appear "inactive".
     * Delete is a **clickable operation**, and the color must be strong enough to be visible.
     */
    val searchHistoryAction: Color,

    // ---- Search results highlighted ----
    /**
     * **Text highlight color** for search hits (keywords are dyed this color in the result row).
     *
     * ## Why define it separately and not reuse existing tokens?
     *
     * - `primary` under three sets of skins are `#111111` / `#2A211A` / `#E9EDEF`,
     *   All **neutral black/white** - used as highlights means no highlights.
     * - `link` is green (`#1B7A5A`), and its semantics is "hyperlink". It will be misleading to borrow search highlighting.
     *
     * ## Value basis
     *
     * Old Project `color_contact_blue_primary = #337EFF` (Brand Blue).
     * Light skin can be used directly; under dark skin, `#337EFF` has insufficient contrast for dark skin, so brighten it up to `#5B9BFF`.
     *
     * Must meet WCAG text 4.5:1 (this is text, not decoration).
     */
    val searchHighlight: Color,

    /**
     * The background color of the "Add Friend" capsule button on the right side of the user row of search results.
     *
     * Design draft `rgba(237, 240, 246, 0.8)` = `#CCEDF0F6` (Default original value).
     * Warm Sand/Dark uses 80% alpha fit of respective `surfaceVariant`.
     */
    val searchResultActionBackground: Color,

    // ----Dangerous operation block (data page "blacklist", etc.)----
    /**
     * The **background** of dangerous action blocks.
     *
     * Give destructive operations a clear area boundary - users should be able to see "this area can be clicked" at a glance.
     * Use light red instead of neutral gray: the background color itself carries the warning semantics, and the text color is only responsible for readability.
     *
     * ⚠️ The value must be such that [blockContent] achieves the WCAG body contrast ratio of 4.5:1.
     */
    val blockSurface: Color,

    /**
     * **Content color** (text + icon) for dangerous action blocks.
     *
     * Reasons for defining it separately from [unreadBadge]:
     * - `unreadBadge` is the **corner mark background**, which is a graphic (3:1 is sufficient), and the value can be brighter
     * - `blockContent` is **text** and must be 4.5:1
     *
     * The actual measurement of Default's `#F24957` is only 3.58:1, which can be used directly as the text color is not up to standard.
     * So press one level deeper on the light red base.
     */
    val blockContent: Color,

    // ---- Input field ----
    /** Input field background color */
    val inputBackground: Color,
    /** Input field hint text color */
    val inputHint: Color,

    // ---- Send button three states ----
    /** Sendable status background color */
    val sendButton: Color,
    /** Sendable status icon/text color */
    val onSendButton: Color,
    /** Unsendable (disabled) status background color */
    val sendButtonDisabled: Color,

    // ---- General ----
    /** Non-bubble link */
    val link: Color,
    /**
     * Coloring of the Mark icon.
     *
     * ## Why a single token instead of [primary]
     *
     * The design draft `413:5846` marks the thumbtack with `#1861DF`, and [primary] is `#0078FF`——
     * Both are **different shades of blue**.Thumbtacks are small solid graphics, with the main color bright blue on the small icon
     * It will look fluttery; the design draft selected is more stable.
     *
     * Not hard-coded in the component so that dark skin can brighten it independently (see `DarkColors`).
     */
    val markAccent: Color,
    /** Click on the ripple (it can be Transparent to indicate that the skin has no ripples) */
    val ripple: Color,

    // ----Status color----
    /** error state */
    val error: Color,
    /**
     * Coloring of message delivery failed icon.
     *
     * ## Why not just use [error]
     *
     * The old project failure icon comes with a fixed color `#FC596A` (`drawable/ic_error.xml`
     * `fillColor`) is the color that comes with the resource and does not change with the theme.
     *
     * [error] is a semantic color, and the three sets of skins are different; use it to tint the old project icon,
     * The color will change with the skin, so it is no longer "consistent with the old project".
     *
     * The three sets of skins use the original values ​​​​of the old project, but the dark colors are slightly brightened to ensure visibility.
     */
    val sendFailed: Color,
    /** Text on the error state */
    val onError: Color,
    /** Success state */
    val success: Color,
    /**
     * Warning state - **for icons**.
     *
     * Design draft `--warning`, such as the scene of "⚠️ warning triangle + black caption".
     * Contrast ratio requirement ≥ 3.0 (graphic element standard).
     */
    val warning: Color,
    /**
     * Warning state - **for text**.
     *
     * Design draft `--warning-ink`, darker than [warning] because the text needs to be ≥ 4.5.
     *
     * ⛔ **Don’t use [warning] to dye the text** - bright orange is usually only 3.19, and small text will be unclear.
     * The two values are the same in dark colors (the dark background itself is dark enough), but two fields are retained.
     * In this way, there is no need to write the `if (isDark)` branch when mapping business code.
     */
    val warningInk: Color,

    // ---- Pop-up window mask ----
    /** Pop-up mask (with alpha) */
    val scrim: Color,

    // ---- Online status point ----
    /** online */
    val presenceOnline: Color,
    /** Busy */
    val presenceBusy: Color,
    /** Offline */
    val presenceOffline: Color,

    // ---- Grouping and Tab (design draft --g-sep / --g-tabsel)----
    /**
     * The spaces between groups are colored.
     *
     * ⚠️ **Opposite direction of [surfaceVariant] in dark color**: the bright time interval is darker** than the bottom of the page** (groove feeling),
     * When dark, it must be darker than the bottom of the page (you cannot use the "brighter than the bottom" value of the control surface), otherwise the semantics will be reversed.
     * The design draft sets a separate token `--g-sep` for this purpose and does not share `--g-fill`.
     */
    val sectionGap: Color,
    /** Tab Bar selected block background (design draft `--g-tabsel`) */
    val tabSelected: Color,

    // ----Group setting page card/bottom of page (2026-12-17 user determined)----
    /**
     * The bottom of the page below the big picture (hero) at the top of the group settings page.
     *
     * Light color: user specified #EEF0F6; warm sand/dark color use the same color page bottom for theme adaptation.
     */
    val sectionCardPageBackground: Color,
    /** The rounded corner card surface of each module on the group settings page (light color is white card, dark/warm color is selected according to the theme). */
    val sectionCardBackground: Color,
    /**
     * The dividing line within the card on the group settings page.
     *
     * Light color taken from old project `color_f5f8fc` = #F5F8FC (0.5dp thin line);
     * Warm sand/dark colors are adapted to the neutral levels of their respective skins.
     */
    val sectionCardDivider: Color,

    /**
     * The background color of the pinned conversation line.
     *
     * Top conversations and ordinary conversations are mixed in the same list, and sorting alone is not enough to distinguish them——
     * It is difficult for users to determine "which items are pinned" after scrolling down.The independent background color makes the top area visible at a glance.
     *
     * Value principles: **Only one step darker/lighter than the bottom of the page**, cannot be used as an accent color.
     * Otherwise the whole list would be chopped up by a few rows of colored blocks.The old project used divider grade gray.
     */
    val pinnedBackground: Color,

    /**
     * The color of the vertical bar on the left side of the merged forwarding (chat history) bubble.
     *
     * ## Why a single token without [warning]
     *
     * The design draft `413:2681` is given to `#F49500` (orange).
     * The semantics of [warning] is "warning state" (Default #D97706 / WarmSand #C2740A /
     * Dark #FBBF24), using the warning color as the **permanent visual** has inconsistent semantics, and the values ​​of each skin
     * It is not the same as the design draft - the vertical bars merged and forwarded are identifying graphics (3:1 is enough),
     * Need to value independently: light color is the same as the literal value of the design draft, warm sand has the same hue and is one step warmer.
     * The dark color brightening is guaranteed to be visible on the deep bubble bottom (user 2026-12-15 confirmed the theme token).
     */
    val forwardedHistoryBar: Color,
)
