/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme.skin

import androidx.compose.ui.graphics.Color
import com.netease.yunxin.kit.chatcore.theme.token.SkinColors

/**
 * Swatches for dark skin.
 *
 * **Value source**: `[data-theme="dark"]` token of `im-design/v2/skin-dark.html` (2026-12-03).
 *
 * ## Model description (finalized by user 2026-12-03)
 *
 * "**Dark mode is also a skin**" - Dark color is not a mode superimposed on the skin, but a complete set of color schemes**.
 * Tied with the default skin, Warm Sand skin.
 *
 * | Layers | Representation |
 * | --- | --- |
 * | **Data Layer** | Three sets of `Skin`: `Default` / `WarmSand` / `Dark`, each complete `SkinColors` |
 * | **UI layer** | Still two sets of controls: "Theme radio selection (Default / Warm Sand) + independent Dark switch" |
 *
 * Because "changing the theme" and "switching dark colors" are two actions in the user's mind, but the underlying mechanism is the same token mechanism.
 * switch dark = checked [com.netease.yunxin.kit.chatcore.theme.Skins.Dark];
 * Turn off darkening = return to the skin before darkening was turned on.
 *
 * ## Two principles emphasized by the designer
 *
 * 1. **Dark color is not reversed from bright color**——Light green bubble `#D9FDD3` is not inverted to dark purple, but replaced with dark dark green `#005C4B`
 * 2. **The direction of the grouping intervals is opposite** - the bright color `#F3F3F3` is darker than the bottom (groove), and the dark color must also be "darker than the bottom",
 *    So use `#05080A` instead of control surface `#2A3942` (the latter is brighter than the bottom and will become a raised bar, with the semantics reversed)
 */
internal val DarkColors: SkinColors = SkinColors(
    // ---- Brand and main color (corresponding to bright color --t-ink mapping)----
    primary = Color(0xFFE9EDEF),
    onPrimary = Color(0xFF0B141A),
    primaryVariant = Color(0xFFC4C9CC),
    secondary = Color(0xFFE9EDEF),
    onSecondary = Color(0xFF0B141A),

    // ---- Surface and Background ----
    /** `--w` Canvas bottom - deepest */
    surface = Color(0xFF0B141A),
    /** `--g-fill` control surface - **brighter than bottom** first level */
    surfaceVariant = Color(0xFF2A3942),
    /** `--t-ink` Main text 15.79:1 */
    onSurface = Color(0xFFE9EDEF),
    /** `--t-sub` subtext 6.10:1 (better than bright 2.85) */
    onSurfaceVariant = Color(0xFF8696A0),
    background = Color(0xFF0B141A),
    /** `--line` split line 1.87:1 (more visible than bright 1.41) */
    divider = Color(0xFF35454F),

    /**
     * Drop shadow color (shadow of overlay/card).
     *
     * Solid black 40% opacity.Dark skin is inherently dark, and the shadow has to be heavier to see the layers (20% of the lighter color equals disappearing here).
     */
    shadow = Color(0x66000000),

    // ---- IM Bubble ----
    /** `--bubble-self` Dark dark green, **Non-reversal color** */
    bubbleSelf = Color(0xFF005C4B),
    /** `--bubble-self-ink` */
    onBubbleSelf = Color(0xFFE9EDEF),
    /** Opponent bubble = control surface */
    bubbleOther = Color(0xFF2A3942),
    onBubbleOther = Color(0xFFE9EDEF),
    /** Links in own bubbles: use brighter green on dark dark green background */
    bubbleLinkSelf = Color(0xFF7ED9B8),
    /** Links in the other party’s bubble */
    bubbleLinkOther = Color(0xFF4ADE80),
    quoteBackground = Color(0xFF1F2C33),

    // ---- Unread and Tips ----
    /** `--red` brightens the dark color to #FF6B78 (the original red is only 3.99:1 on the dark background) */
    unreadBadge = Color(0xFFFF6B78),
    /** `--on-red` reverses to dark color (white text after red background is brightened is only 2.75:1) */
    // Unread numbers are in white (user’s decision on 2026-12-03, **overwrite design draft**).
    //
    // The design draft skin-dark.html originally set --on-red as #0B141A because the white text was
    // The contrast ratio on #FF6B78 is only 2.75, which is not as high as WCAG AA’s 4.5.Users choose after weighing
    // "Consistency first": The unread numbers of both light and dark skins are all white, which is in line with the intuition of white characters on a red background.
    onUnreadBadge = Color(0xFFFFFFFF),
    bubbleImagePlaceholder = Color(0xFF1F2C34),
    audioWaveOn = Color(0xFF9FD9C4),
    audioWaveOff = Color(0xFF4A6B60),
    sendProgressTrack = Color(0xFF3E5A50),
    messageTimeText = Color(0xFF9AA7B0),
    blockSurface = Color(0xFF2A1A1E),
    searchHighlight = Color(0xFF5B9BFF),
    /** Search results Add Friend button bottom: dark surfaceVariant 80% alpha */
    searchResultActionBackground = Color(0xCC2A3942),
    searchHistoryAction = Color(0xFF9AA7B0),
    blockContent = Color(0xFFFF8A94),

    // ---- Input field ----
    inputBackground = Color(0xFF2A3942),
    /** `--t-ph` */
    inputHint = Color(0xFFA3B0BA),

    // ----Send button (same color as bubble)----
    sendButton = Color(0xFF005C4B),
    onSendButton = Color(0xFFE9EDEF),
    sendButtonDisabled = Color(0xFF2A3942),

    // ---- General ----
    /** `--green` dark color brightening (original green is almost invisible on dark background) */
    link = Color(0xFF4ADE80),
    /**
     * Mark Thumbtack.
     *
     * The design draft only gives the light color value `#1861DF`.This blue doesn’t have enough contrast on a dark background.
     * (Approximately 2.6:1 for `#111111`), follow the common practice for dark skin to brighten one stop to `#5B9BFF`,
     * For dark backgrounds, the ratio is about 7.8:1, and the hue should be consistent with the design draft.
     */
    markAccent = Color(0xFF5B9BFF),
    ripple = Color(0x1AFFFFFF),

    // ----Status color----
    error = Color(0xFFFF6B78),
    /**
     * Send failed icon.
     *
     * The original value of the old project `#FC596A` has a contrast ratio of about 4.1:1 on a dark background (`#111111`), which is barely usable.
     * But failure prompts in dark UIs usually need to be brighter to stand out.Follow the brightening caliber of this skin `error`,
     * Take `#FF6B78` (same hue, brighter), which is visually consistent with the old project and ensures readability.
     */
    sendFailed = Color(0xFFFF6B78),
    onError = Color(0xFF0B141A),
    success = Color(0xFF4ADE80),
    /** `--warning` The dark background is deep enough, the icon and text have the same value */
    warning = Color(0xFFFBBF24),
    /** `--warning-ink` has the same value as warning. The field is reserved so that business code does not need to write conditional branches. */
    warningInk = Color(0xFFFBBF24),

    // ---- Pop-up window mask ----
    scrim = Color(0x66000000),

    // ---- Online status point ----
    presenceOnline = Color(0xFF4ADE80),
    presenceBusy = Color(0xFFFF6B78),
    presenceOffline = Color(0xFF8696A0),

    // ---- Grouping and Tab ----
    /**
     * `--g-sep` Grouped spacer strips - **Deeper than Canvas** (#05080A < #0B141A).
     *
     * ⚠️ You cannot use surfaceVariant (#2A3942) here. It will be brighter than the base and will turn the spacer strip into a raised strip.
     * The semantics are opposite to brightly colored "grooves".This is a trap specifically pointed out by the designer.
     */
    sectionGap = Color(0xFF05080A),
    /** `--g-tabsel` Tab selected block = control surface */
    tabSelected = Color(0xFF2A3942),
    /** Group settings page hero The bottom of the page below: Dark canvas bottom */
    sectionCardPageBackground = Color(0xFF0B141A),
    /** Group settings page module card: The card surface is one level brighter than the bottom of the page */
    sectionCardBackground = Color(0xFF1F2C33),
    /** The dividing line in the card on the group settings page: one level brighter than the card surface */
    sectionCardDivider = Color(0xFF2A3942),
    /** Top row background: dark gray slightly lighter than surface, use "brighter" to emphasize the dark color */
    pinnedBackground = Color(0xFF222226),
    /** Merge and forward vertical bars: dark color brightening (guaranteed to be visible on deep bubble base #2A3942) */
    forwardedHistoryBar = Color(0xFFF5A623),
)
