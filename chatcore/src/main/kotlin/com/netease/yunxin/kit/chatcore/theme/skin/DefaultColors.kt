/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme.skin

import androidx.compose.ui.graphics.Color
import com.netease.yunxin.kit.chatcore.theme.token.SkinColors

/**
 * Swatches for the base skin (default).
 *
 * **Value source**: `im-design/v2` `:root` token actual measurement (2026-12-03), comparing the CSS variables of the design draft item by item.
 *
 * The design draft is an **unbranded color** scheme (requested by user 2026-12-01): there is no concept of `primary`,
 * The main operation is expressed in "black/white contrast".So `primary` maps to the highest contrast text color `--t-ink`,
 * `onPrimary` is its inverse color - see the designer’s 2026-12-02 response §5.
 *
 */
internal val DefaultColors: SkinColors = SkinColors(
    // ---- Brand and primary color (unbranded color scheme: mapped to highest contrast text color) ----
    /**
     * Main color.✅ Design draft messages-standalone screen 01: `#0078FF`
     * (Self bubble/send button/voice recording capsule, appeared 115 times in 33 screens)
     *
     * ⚠️ 2026-12-07 The previous version used the `#111111` (unbranded color scheme) of the v2 draft.
     * The authoritative manuscript has a clear brand blue, and the main color can no longer be mapped to the text color.
     */
    primary = Color(0xFF0078FF),
    /** The inverse color of `--t-ink` */
    onPrimary = Color(0xFFFFFFFF),
    /** Main color pressed state.✅ The design draft is not marked separately. Take the main color and darken it one level. */
    primaryVariant = Color(0xFF0062D6),
    /** Secondary: There is currently no independent secondary color in the design draft, reuse `--t-title` */
    secondary = Color(0xFF333333),
    onSecondary = Color(0xFFFFFFFF),

    // ----Surface and background (design draft :root directly corresponds)----
    /** `--w` Page/canvas bottom */
    surface = Color(0xFFFFFFFF),
    /** Control surface / search box.✅ Design Draft: Same color as the opponent’s bubble `#F0F2F5` */
    surfaceVariant = Color(0xFFF0F2F5),
    /** `--t-ink` Main text */
    onSurface = Color(0xFF111111),
    /** `--t-sub` sub-text (2.85:1 is known to be low in the design draft, which is a design choice) */
    onSurfaceVariant = Color(0xFF999999),
    /** Bottom of page = `--w` */
    background = Color(0xFFFFFFFF),
    /** `--line` dividing line (1.41:1, inherits the very light dividing language of the reference draft, no need for 3:1 acceptance) */
    divider = Color(0xFFD9D9D9),

    /**
     * Drop shadow color (shadow of overlay/card).
     *
     * Neutral black 20% opacity.The most natural drop shadow color on a light background.
     */
    shadow = Color(0x33000000),

    // ----IM Bubble (SPEC §1.1 Finalized)----
    /**
     * Own bubble bottom.✅ Design draft screen 01: `#0078FF` (same as main color, blue background and white text)
     * ⚠️ The previous version takes the v2 draft of `#D9FDD3` (WhatsApp green), and the authoritative draft is blue.
     */
    bubbleSelf = Color(0xFF0078FF),
    /** Bubble text yourself.✅ Design draft screen 01: `#FFFFFF` (white text on blue background, contrast ratio 4.6:1) */
    onBubbleSelf = Color(0xFFFFFFFF),
    /**
     * The opponent's bubble bottom.✅ Design draft screen 01: `#F0F2F5` (appeared 176 times in 33 screens)
     * ⚠️ Take the v2 draft of `#F3F3F3` from the previous version. It is difficult to distinguish with the naked eye but the color value is different.
     */
    bubbleOther = Color(0xFFF0F2F5),
    /** Opponent's bubble text `--t-ink` */
    onBubbleOther = Color(0xFF111111),
    /**
     * Link within own bubble.
     * Authoritative manuscripts have white text on a blue background, and links are distinguished by white + underline (dark green can no longer be used).
     */
    bubbleLinkSelf = Color(0xFFFFFFFF),
    /** Link within the opponent's bubble.The main color blue is used on the gray background, the contrast is sufficient */
    bubbleLinkOther = Color(0xFF0078FF),
    /** Reference area background.✅ Same color as the opponent’s bubble `#F0F2F5` */
    quoteBackground = Color(0xFFF0F2F5),

    // ---- Unread and Tips ----
    /** `--red` unread corner mark */
    unreadBadge = Color(0xFFF24957),
    /** `--on-red` corner number */
    onUnreadBadge = Color(0xFFFFFFFF),
    /**
     * The picture occupies the bottom.One level deeper than the opponent’s bubble (#E4E6EB),
     * Ensure that "Loading" and "Blank Bubble" can be distinguished.The design draft does not have this state, so take the bottom of the bubble and move it 1 stop darker.
     */
    bubbleImagePlaceholder = Color(0xFFE4E6EB),
    audioWaveOn = Color(0xFF4A7A62),
    audioWaveOff = Color(0xFF9CC3B0),
    sendProgressTrack = Color(0xFFB8D4C4),
    /** Message time.✅ Design draft: Same color as the sub-text `#999999` */
    messageTimeText = Color(0xFF999999),
    blockSurface = Color(0xFFFEF0F1),
    searchHighlight = Color(0xFF2563EB),
    /** Search results Add Friend button bottom: Design draft rgba(237,240,246,0.8) */
    searchResultActionBackground = Color(0xCCEDF0F6),
    searchHistoryAction = Color(0xFF515151),
    blockContent = Color(0xFFC62B36),

    // ---- Input field ----
    /** Input area background color */
    /**
     * Enter capsule base.✅ Design draft screen 01/11: `#EDF0F6`
     * ⚠️ **not the same color** as `surfaceVariant` (#F0F2F5):
     * The capsule has a slight blue tone and is more "concave" than the gray background. This is a deliberate level in the design draft.
     */
    inputBackground = Color(0xFFEDF0F6),
    /** `--t-ph` placeholder */
    inputHint = Color(0xFF555555),

    // ----Send button (same as bubble color, SPEC §1.1)----
    /**
     * Send button bottom.✅ Design draft: Same color as your own bubble `#0078FF`
     * ⚠️ Take the WeChat green `#D9FDD3` of v2 from the previous version.
     */
    sendButton = Color(0xFF0078FF),
    /** Send button icon.✅ White text on blue background */
    onSendButton = Color(0xFFFFFFFF),
    /** Disabled state: `--g-tabsel` gray */
    sendButtonDisabled = Color(0xFFEEEEEE),

    // ---- General ----
    /** Non-bubble links.✅ Use brand blue (the design draft has no independent link color) */
    link = Color(0xFF0078FF),
    /** Mark Thumbtack.✅ Design draft `413:5846`: `#1861DF` */
    markAccent = Color(0xFF1861DF),
    /** Click ripple: The designer recommends rgba(0,0,0,.06) */
    ripple = Color(0x0F000000),

    // ----Status color----
    /** `--red` */
    error = Color(0xFFF24957),
    /** Send failed icon.✅ Old project `drawable/ic_error.xml` fillColor: `#FC596A` */
    sendFailed = Color(0xFFFC596A),
    onError = Color(0xFFFFFFFF),
    /** Success state.Authoritative manuscript has no independent successful color, reuse online green `#34C759` */
    success = Color(0xFF34C759),
    /** `--warning` is used for warning icons (compared to 3.19, sufficient for graphic standards) */
    warning = Color(0xFFD97706),
    /** `--warning-ink` is used for warning text (compared to 5.02, enough for text 4.5).⛔ Don’t color the text with warnings */
    warningInk = Color(0xFFB45309),

    // ---- Pop-up window mask (the designer recommends rgba(0,0,0,.4))----
    scrim = Color(0x66000000),

    // ---- Online status point ----
    /**
     * Online status point.✅ Design draft screen 32: `#34C759` (8×8 dots)
     * ⚠️ The previous version takes the dark green `#1B7A5A` of v2.
     */
    presenceOnline = Color(0xFF34C759),
    presenceBusy = Color(0xFFF24957),
    presenceOffline = Color(0xFF999999),

    // ---- Grouping and Tab ----
    /** Group spacer strips.✅ Same color as the control surface `#F0F2F5` */
    sectionGap = Color(0xFFF0F2F5),
    /** Tab selects the block.There is no bottom tab in the design draft (outside the scope of the message page), and the control surface is one level shallower. */
    tabSelected = Color(0xFFF0F2F5),
    /** The bottom of the page below the group setting page hero (specified by user 2026-12-17) */
    sectionCardPageBackground = Color(0xFFEEF0F6),
    /** Group settings page module card: white card */
    sectionCardBackground = Color(0xFFFFFFFF),
    /** The dividing line in the card of the group settings page: old project color_f5f8fc */
    sectionCardDivider = Color(0xFFF5F8FC),
    /** Top row background: Light gray slightly darker than the surface, so it doesn’t grab the eye. */
    pinnedBackground = Color(0xFFF7F7F7),
    /** Merge and forward vertical bars: Design draft 413:2681 Literal value #F49500 (identifying graphics, 3:1 is enough) */
    forwardedHistoryBar = Color(0xFFF49500),
)
