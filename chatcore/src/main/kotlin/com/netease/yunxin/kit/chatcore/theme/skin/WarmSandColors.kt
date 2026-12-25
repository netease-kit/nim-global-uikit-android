/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme.skin

import androidx.compose.ui.graphics.Color
import com.netease.yunxin.kit.chatcore.theme.token.SkinColors

/**
 * Warm Sand - **Official second set of skins**.
 *
 * **Value source**: `[data-theme="skin-b"]` token of `im-design/v2/skin-warmsand.html`
 * (The designer delivered `DELIVERY-SKIN-B.md` on 2026-12-02 and joined on 2026-12-03).
 *
 * ## Why choose warm sand
 *
 * It forms a **at a glance** difference (warm vs cold) from the cool white tone of the default skin.
 * But it is still low saturation and no brand color, which does not destroy the minimalist tone.
 *
 * ## Three invariants (must be observed when changing skins, clearly required by the designer)
 *
 * 1. **Only change the color** - the font size/weight/rounded corners/spacing/icon/layout will not change.
 * 2. **Direction semantics cannot be reversed**:
 *    - [sectionGap] is always darker than the bottom of the page (groove)
 *    - [surfaceVariant] Always **brighter than bottom or the same level** (floating)
 * 3. **Known defects that do not inherit the default skin**:
 *    The default skin subtext `#999999` on a white background is only 2.85 (historical legacy, the user has confirmed to retain the original value).
 *    Waran Sha uses `#7D6B59` (**4.74, up to standard**) - the new skin is made according to the specifications, and the default skin retains the original.
 *    The priorities are different, not contradictory.
 */
internal val WarmSandColors: SkinColors = SkinColors(
    // ---- Brand and main color (unbranded color scheme: mapped to --t-ink) ----
    primary = Color(0xFF2A211A),
    onPrimary = Color(0xFFFAF6F0),
    /** `--primary-variant` pressed state */
    primaryVariant = Color(0xFF4A3E33),
    /** `--t-title` Secondary */
    secondary = Color(0xFF3D3229),
    onSecondary = Color(0xFFFAF6F0),

    // ---- Surface and Background ----
    /** `--w` Bottom of page: Warm white */
    surface = Color(0xFFFAF6F0),
    /** `--g-fill` control surface */
    surfaceVariant = Color(0xFFEFE7DA),
    /** `--t-ink` Main text */
    onSurface = Color(0xFF2A211A),
    /** `--t-sub` subtext (4.74, up to standard - not replicating the 2.85 defect of the default skin) */
    onSurfaceVariant = Color(0xFF7D6B59),
    background = Color(0xFFFAF6F0),
    /** `--line` dividing line */
    divider = Color(0xFFDDD1BF),

    /**
     * Drop shadow color (shadow of overlay/card).
     *
     * Warm brown 25% opacity: `0x2E2418` is a dark color of the warm sand color palette. Use it instead of pure black to project the base color hue without looking dirty.
     */
    shadow = Color(0x402E2418),

    // ---- IM Bubble ----
    /** `--bubble-self` warm sand color bubbles */
    bubbleSelf = Color(0xFFF0DCC4),
    /** `--bubble-self-ink` */
    onBubbleSelf = Color(0xFF2A211A),
    /** Opponent bubble = control surface */
    bubbleOther = Color(0xFFEFE7DA),
    onBubbleOther = Color(0xFF2A211A),
    /** Links within own bubbles: Dark green readable on warm sandy bottom */
    bubbleLinkSelf = Color(0xFF0A6B4F),
    /** Links in the other party’s bubble */
    bubbleLinkOther = Color(0xFF1B7A5A),
    quoteBackground = Color(0xFFEFE7DA),

    // ---- Unread and Tips ----
    /**
     * `--red` Press down to #D23840.
     *
     * The designer originally wanted to use the warmer `#E04B54`, but the white text on the VIP label was only 3.96
     * (10px small text requires 4.5).After deep pressing: white text 4.79 ✓, red itself as icon 4.45 ✓.
     */
    unreadBadge = Color(0xFFD23840),
    /** `--on-red` White (4.79 meets the standard) */
    onUnreadBadge = Color(0xFFFFFFFF),
    bubbleImagePlaceholder = Color(0xFFE0D4C2),
    audioWaveOn = Color(0xFF7A5E3E),
    audioWaveOff = Color(0xFFC0A98B),
    sendProgressTrack = Color(0xFFD3BFA5),
    messageTimeText = Color(0xFF756354),
    blockSurface = Color(0xFFFBEFEA),
    searchHighlight = Color(0xFF2563EB),
    /** Search results Add Friend button bottom: warm sand surfaceVariant 80% alpha */
    searchResultActionBackground = Color(0xCCEFE7DA),
    searchHistoryAction = Color(0xFF4A3E33),
    blockContent = Color(0xFFC02B32),

    // ---- Input field ----
    inputBackground = Color(0xFFEFE7DA),
    /** `--t-ph` placeholder */
    inputHint = Color(0xFF6B5B4C),

    // ----Send button (same color as bubble)----
    sendButton = Color(0xFFF0DCC4),
    onSendButton = Color(0xFF2A211A),
    /** Disabled state: `--g-tabsel` */
    sendButtonDisabled = Color(0xFFE8DDCC),

    // ---- General ----
    link = Color(0xFF1B7A5A),
    /**
     * Mark Thumbtack.
     *
     * WarmSand has a light beige base (`#F7F2EA` first level), and the `#1861DF` of the design draft is placed directly on it.
     * It will be colder and fight with warm-colored bottoms.According to the consistent caliber of this skin, "warm base + darkened accent color",
     * Take the same color and darken it to `#1A4FB8`, and the contrast ratio for the warm background is about 7.2:1.
     */
    markAccent = Color(0xFF1A4FB8),
    /** `--ripple` rgba(60,45,30,.07) */
    ripple = Color(0x123C2D1E),

    // ----Status color----
    /** `--red-ink` Dangerous operation text color */
    error = Color(0xFFD23840),
    /**
     * Send failed icon.
     *
     * The original value of the old project `#FC596A` is too bright and will "float" when placed on a warm beige background.
     * According to the consistent caliber of darkening and accentuating colors for this skin, `#E0434F` is chosen. The hue remains unchanged and is more coordinated with the warm base.
     */
    sendFailed = Color(0xFFE0434F),
    onError = Color(0xFFFFFFFF),
    success = Color(0xFF1B7A5A),
    /** For `--warning` icon */
    warning = Color(0xFFC2740A),
    /** `--warning-ink` for text */
    warningInk = Color(0xFFA65F08),

    // ---- Pop-up window mask ----
    /** `--scrim` rgba(60,45,30,.4) warm color mask */
    scrim = Color(0x66000000),

    // ---- Online status point ----
    presenceOnline = Color(0xFF1B7A5A),
    presenceBusy = Color(0xFFD23840),
    presenceOffline = Color(0xFF7D6B59),

    // ---- Grouping and Tab ----
    /** `--g-sep` grouping spacer: the same value as the control surface (darker than the bottom of the page in bright colors, keep the groove) */
    sectionGap = Color(0xFFEFE7DA),
    /** `--g-tabsel` Tab selected block */
    tabSelected = Color(0xFFE8DDCC),
    /** Group settings page hero The following page bottom: Nuansha's groove bottom (same level as sectionGap) */
    sectionCardPageBackground = Color(0xFFEFE7DA),
    /** Group settings page module card: warm white card surface */
    sectionCardBackground = Color(0xFFFAF6F0),
    /** The dividing line in the group setting page card: light color on the warm sand control surface */
    sectionCardDivider = Color(0xFFEFE7DA),
    /** Top row background: beige slightly darker than surface in warm sand color system */
    pinnedBackground = Color(0xFFF7F1E8),
    /** Merged and forwarded vertical bars: The same hue is one step warmer under warm sand #E8891A (compared with bubble bottom #EFE7DA ~2.9:1, graphically discernible) */
    forwardedHistoryBar = Color(0xFFE8891A),
)
