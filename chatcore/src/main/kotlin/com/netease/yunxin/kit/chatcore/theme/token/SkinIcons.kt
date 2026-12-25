/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme.token

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.vector.ImageVector
import com.netease.yunxin.kit.chatcore.theme.NIMTheme

/**
 * Icon pair.
 *
 * **Most of the icons in this project are monochrome vectors** (see [Icons]), and the colors are injected by `Icon(tint=)`,
 * So [dark] reuses [light] by default - no need to prepare a second image for dark.
 *
 * Only **color icons/illustrations/empty images** require true dark variants (such images cannot be darkened by tint),
 * A different [dark] is passed in at that time.
 *
 * The business code reads the icon corresponding to the current light and dark through [resolve], and it is **prohibited** to judge `if (isDark)` by itself.
 */
data class IconPair(
    val light: ImageVector,
    val dark: ImageVector = light,
)

/**
 * Parse out the actual icon used according to the current light and dark mode.
 *
 * Usage: `Icon(NIMTheme.icons.send.resolve(), contentDescription = ...)`
 */
@Composable
@ReadOnlyComposable
fun IconPair.resolve(): ImageVector = if (NIMTheme.isDark) dark else light

/**
 * Icon Token collection.
 *
 * Multiple skins share the same instance by default (see [CommonTokens]); if a certain set of skins does have icon differences, they can be overwritten separately.
 *
 * ⚠️ **Directional icons** ([back] / [arrowRight]) need to be mirrored in RTL languages such as Arabic.
 * The component layer is responsible for mirroring (`scaleX = -1` + `LocalLayoutDirection`). This class does not make two copies of graphics.
 */
data class SkinIcons(
    // ---- Navigation ----
    /** Return arrow (RTL needs to be mirrored) */
    val back: IconPair = IconPair(Icons.back),
    /** Search (lens circle + handle, design draft `<circle>`+`<path>`) */
    val search: IconPair = IconPair(Icons.search),
    /** Thin cross: delete button for recent search rows (design draft 10dp) */
    val closeSmall: IconPair = IconPair(Icons.closeSmall),

    /**
     * Unity close button (solid thick cross, Union.svg, 13.874 viewport).
     *
     * User 2026-12-15: "All close buttons in this project use this."
     * Two-state isomorphic, the color is determined by the calling point `tint` (generally `onSurface`);
     * The [clearInput] (gray circle and white cross icon) of the search box is clearly not within the scope of replacement.
     */
    val close: IconPair = IconPair(Icons.close),

    /** Attachment: The first button on the right side of the input field (design draft viewBox 19x18.19) */
    val attach: IconPair = IconPair(Icons.attach),

    /** Voice: The second button on the right side of the input field (design draft viewBox 16.15x19) */
    val voice: IconPair = IconPair(Icons.voice),

    // ---- Voice Message (paired icon provided by user 2026-12-07) ----

    /** Voice playback triangle (`audio_message_play.svg`, viewBox 32×32) */
    val audioPlay: IconPair = IconPair(Icons.audioPlay),

    /** Voice pause double vertical bar (`audio_message_pause.svg`, viewBox 32×32) */
    val audioPause: IconPair = IconPair(Icons.audioPause),

    /** "Cancel recording" on the left side during recording (`message_record_delete.svg`, comes with a white round bottom) */
    val recordDelete: IconPair = IconPair(Icons.recordDelete),

    /** Add: 3rd button on the right side of the input field (design draft viewBox 20x20) */
    val plus: IconPair = IconPair(Icons.plus),

    /**
     * The close icon (circle + cross) when the input field·More panel is expanded**.
     * User 2026-12-10 provided `Frame (1).svg`, see `Icons.plusExpanded`.
     */
    val plusExpanded: IconPair = IconPair(Icons.plusExpanded),

    /** Take a photo (attachment panel, SVG original text extraction of design draft screen 33) */
    val camera: IconPair = IconPair(Icons.camera),

    /** File (attachment panel, SVG original text extraction of design draft screen 33) */
    val file: IconPair = IconPair(Icons.file),

    /**
     * File Message Type Icons (6 Multicolor SVGs by user 2026-12-23).
     *
     * The icon has its own color, and the caller must `tint = Color.Unspecified`; the theme color cannot be applied.
     */
    val filePdf: IconPair = IconPair(FileTypeIcons.pdf),
    val fileXls: IconPair = IconPair(FileTypeIcons.xls),
    val filePpt: IconPair = IconPair(FileTypeIcons.ppt),
    val fileWord: IconPair = IconPair(FileTypeIcons.word),
    val fileText: IconPair = IconPair(FileTypeIcons.text),
    val fileAll: IconPair = IconPair(FileTypeIcons.all),

    /** Video (attachment panel, SVG original text extraction of design draft screen 33: two layers of outer frame + lens) */
    val video: IconPair = IconPair(Icons.video),

    /** Three "More" dots on the right side of the header bar (`Frame 1321316196.svg` provided by user 2026-12-07) */
    val headerMore: IconPair = IconPair(Icons.headerMore),

    /** Group settings "More" pop-up layer·Group name (humanoid, taken from the design draft g-info `.fmenu`) */
    val groupName: IconPair = IconPair(Icons.groupName),

    /** Group settings "More" pop-up layer·Group introduction (three horizontal lines, taken from the design draft g-info `.fmenu`) */
    val groupIntro: IconPair = IconPair(Icons.groupIntro),

    /** More panels·Photography (`icon/shoot.svg` provided by user 2026-12-07) */
    /** Title bar·Audio call (single chat).User 2026-12-10 provided `audio_call.svg` */
    /** Expression reply floating layer·Quickly add expression entry (smiley + plus sign).User 2026-12-10 provided `Frame.svg` */
    val reactionQuickAdd: IconPair = IconPair(Icons.reactionQuickAdd),

    val audioCall: IconPair = IconPair(Icons.audioCall),

    /** Title bar·Video call (single chat).User 2026-12-10 provided `video_call.svg` */
    val videoCall: IconPair = IconPair(Icons.videoCall),

    val attachCamera: IconPair = IconPair(Icons.attachCamera),

    /** Portal for setting the avatar on the left side of the group name (two-color icon, tint = Unspecified needs to be passed at the call location). */
    val avatarEntry: IconPair = IconPair(NIMAvatarEntryIcon.image),

    /**
     * More panels·albums.
     *
     * The geometry comes from the old project `fun_ic_chat_input_more_album.png` (pixel-by-pixel inverse solution),
     * See the description of `Icons.attachAlbum`.
     */
    val attachAlbum: IconPair = IconPair(Icons.attachAlbum),

    /** More panels·Files (`icon/file.svg` provided by user 2026-12-07) */
    val attachFile: IconPair = IconPair(Icons.attachFile),

    /** More Panels·Video Call (`icon/video call.svg` provided by user 2026-12-07) */
    val attachVideoCall: IconPair = IconPair(Icons.attachVideoCall),

    /** Input field emoticon button (`icon/emoji.svg` provided by user 2026-12-07) */
    val emoji: IconPair = IconPair(Icons.emoji),

    /**
     * Message read single tick (`Frame 422.svg` provided by user 2026-12-23).
     *
     * Read and unread **share this graphic**, and only change tint when drawing:
     * Read `#269244`, unread use the unread ring.
     */
    val messageRead: IconPair = IconPair(Icons.messageRead),

    /** Clock: Icon on the left side of the recent search line (design draft 18dp ring + pointer) */
    val clock: IconPair = IconPair(Icons.clock),

    /** Clear input (rounded bottom + cross), search box shared with history row */
    val clearInput: IconPair = IconPair(Icons.clearInput),
    /** Right arrow (end of list item line, RTL needs to be mirrored) */
    val arrowRight: IconPair = IconPair(Icons.arrowRight),

    /**
     * Thumbtack (Mark).
     *
     * Used for the "Who Marked this message" identification below the message bubble;
     * The icon is `Frame (6).svg` provided by user 2026-12-23.
     */
    val mark: IconPair = IconPair(Icons.mark),

    // ---- Tab Bar ----
    val tabChat: IconPair = IconPair(Icons.tabChat),
    val tabContacts: IconPair = IconPair(Icons.contacts),
    val tabSettings: IconPair = IconPair(Icons.settings),

    // ---- Header action ----
    /** Create a new session (design draft solid bubble + plus sign) */
    val newChat: IconPair = IconPair(Icons.newChat),
    /** Add a contact (address book header, humanoid + plus sign) */
    val addContact: IconPair = IconPair(Icons.addContact),

    // ---- Session List TitleBar Plus Menu ----
    /** Add friends */
    val addFriend: IconPair = IconPair(Icons.addFriend),
    /** Join Group (20×20 Bubble Plus) */
    val joinGroup: IconPair = IconPair(Icons.joinGroup),
    /** discussion group */
    val discussionGroup: IconPair = IconPair(Icons.discussionGroup),
    /** Senior group */
    val advancedGroup: IconPair = IconPair(Icons.advancedGroup),

    // ---- Input field ----
    val send: IconPair = IconPair(Icons.sendSolid),

    // ---- Status ----
    val check: IconPair = IconPair(Icons.check),
    val checkDouble: IconPair = IconPair(Icons.checkDouble),
    val error: IconPair = IconPair(Icons.error),
    /**
     * Message delivery failed (circle + exclamation point).
     *
     * Align old project `drawable/ic_error.xml`.**Don't** use [error] instead——
     * It's just a solid circle without an exclamation point, so users can't tell it's a "failure."
     */
    val sendFailed: IconPair = IconPair(Icons.sendFailed),

    // ---- List ----
    /** Do not disturb (silent bell, design draft `mute-ic`) */
    val mute: IconPair = IconPair(Icons.mute),

    // ---- Each row of the settings page (all taken from the real path of the design draft) ----
    /** Account and Security: Shield + Checkmark */
    val shieldCheck: IconPair = IconPair(Icons.shieldCheck),
    /** Privacy & Security: Padlock (Lock Body + Lock Beam + Keyhole) */
    val lock: IconPair = IconPair(Icons.lock),
    /** Notification: Bell */
    val bell: IconPair = IconPair(Icons.bell),
    /** Chat Settings: Bubbles */
    val chatSettings: IconPair = IconPair(Icons.chatSettings),
    /** Appearance: Palette */
    val palette: IconPair = IconPair(Icons.palette),
    /** Language: Earth */
    val globe: IconPair = IconPair(Icons.globe),
    /** Help and support: question mark (outer circle + question mark + dot) */
    val help: IconPair = IconPair(Icons.help),
    /** About:Information Circle */
    val info: IconPair = IconPair(Icons.info),
) {

    /**
     * Long press the menu operation icon.
     *
     * ## Why put it inside the class body and not in the construction parameters?
     *
     * The two positions are semantically equivalent (both are immutable vals), but there are two practical differences:
     *
     * 1. **There are already 40+ construction parameters**, adding another set will make the head of `SkinIcons(`
     *    Hard to read, and codeGuard's `FunctionTooLong` (>150 lines) will report an error——
     *    Already reported
     * 2. After being placed in the body, this set of icons is completely consistent under all skins. This is even more obvious:
     *    Structural parameters are easily misunderstood as "each set of skins can pass different values".
     *    These 9 icons originally share the same vector
     *
     * If you want to support "changing a set of menu icons for a certain skin" in the future, just move it back to the construction parameter.
     */
    val menu: MenuIcons = MenuIcons()
}

/**
 * Long press the menu operation icon.
 *
 * ## Source (2026-12-08 user specified item by item)
 *
 * | Item | Source |
 * |---|---|
 * | Copy | `Nav (2).svg` (two stacked boxes) |
 * | Forward | `forward.svg` |
 * | Tag | `Nav.svg` (bookmark) |
 * | Collection | `collect.svg` (star) |
 * | Multiple selection | `select.svg` (check + list) |
 * | Reply / Delete / Withdraw / More | `reply.svg` / `delete.svg` / `revoke.svg` / `more.svg` |
 * | Translation / Hide translation / Voice playback | **Old project** VectorDrawable |
 *
 * ## **Scene differentiation** of three "more" icons (2026-12-08 user correction)
 *
 * These three places are easily used interchangeably, so note them down one by one:
 *
 * | Properties | Graphics | Where to use |
 * |---|---|---|
 * | [more] | Three horizontal lines | **The "More" item in the first-level menu** (screenshot to confirm) |
 * | [quickMore] | Positive cross `+` (`Nav.svg`) | **The rightmost square of the expression line at the top of the menu** (quick reply single line display) |
 * | [navMore] |
 *
 * ⚠️ `Nav.svg` is word-for-word identical to `path d` of `Nav (3).svg`, and the md5 is also the same.
 * However, the outer layer of the latter is rotated by 45°, and one is rendered as `+` and the other as `X`.
 * To determine whether the two files have the same graphic, you cannot look at md5**, but look at transform.
 *
 * I once mismatched the first-level "More" to [navMore] (X arrow), and the user corrected it to three horizontal lines according to the screenshot.
 *
 * ## How to unify the colors?
 *
 * The user requested that the colors of the old projects be changed to the same color as the icons above.
 *
 * The implementation does not change the color value in the path - `ImageVector` originally has no color,
 * All colored by `Icon(tint = ...)` (see `LongPressMenu.ActionItem`,
 * tint takes `NIMTheme.colors.onSurface`, the default skin is `#111111`,
 * Exactly the same as `fill="#111"` in user SVG).
 *
 * This is more thorough than "changing the old project's `#656A72` to `#111`": three sets of skins + dark
 * It will automatically follow the theme, and the hard-coded color value will turn into an invisible black under dark colors.
 *
 * ## There is no icon for pin/unpin because the function has been removed
 *
 * v4 "Removed Features" table rows 77-79: "Remove pinned message bar".
 *
 * ## Generator
 *
 * - User SVG → `tools/svg2vector_user_icons.py`
 * - Old project XML → `tools/import-old-icons.py`
 * - Verification → `tools/verify-menu-icons.py` (point-by-point comparison, tolerance 0.01)
 */
data class MenuIcons(
    /** Duplicate (two stacked boxes) */
    val copy: IconPair = IconPair(Icons.actionCopy),
    /** Reply (bubble + three points) */
    val reply: IconPair = IconPair(Icons.actionReply),
    /** forward */
    val forward: IconPair = IconPair(Icons.actionForward),
    /** Delete(trash) */
    val delete: IconPair = IconPair(Icons.actionDelete),
    /** Withdraw */
    val unsend: IconPair = IconPair(Icons.actionUnsend),
    /** More (three horizontal lines) */
    val more: IconPair = IconPair(Icons.actionMore),
    /** Multiple selection (check + list) */
    val select: IconPair = IconPair(Icons.actionMultiSelect),
    /** Mark (bookmark) */
    val mark: IconPair = IconPair(Icons.actionMark),
    /** Collection (star) */
    val collect: IconPair = IconPair(Icons.actionCollect),
    /** Translation (A+Pen) */
    val translate: IconPair = IconPair(Icons.actionTranslate),
    /** Hide translation */
    val translateHide: IconPair = IconPair(Icons.actionTranslateHide),
    /** emoji tab smiley face (the second tab at the bottom of screen 16, used for the input field expression panel) */
    val emojiTab: IconPair = IconPair(Icons.emojiTab),

    /**
     * X-shaped arrow (`Nav (3).svg` by user 2026-12-08).
     *
     * Used in the rightmost pane of the shortcut line at the top of the **Emoji Details Panel**
     * (User's original words: "The icon on the far right of the emoticon reply quick emoticon is this").
     *
     * ⚠️ Different from [quickMore] graphics: that one is a straight cross `+`, this one is a 45° rotated `X`.
     */
    val navMore: IconPair = IconPair(Icons.actionNavMore),

    /**
     * Positive cross `+` (`Nav.svg` by user 2026-12-08).
     *
     * Used when **long pressing the rightmost box of the emoticon line at the top of the menu** - that is, "quick reply single line display"
     * Expand the entrance (user's original words: "When displaying a quick reply to a single line, use this for more icons").
     *
     * ⚠️ Not an alias of [navMore]: the two files `path d` are verbatim identical,
     * But `Nav (3).svg` has multiple sets of `matrix(0.7071 -0.7071 0.7071 0.7071 …)`
     * 45° rotation, one rendering result is `+` and the other is `X`.
     */
    val quickMore: IconPair = IconPair(Icons.actionQuickMore),

    /**
     * Quickly add emoticon entry (`Frame.svg` provided by user 2026-12-08, 18×18 original).
     *
     * Use the emoticon below the ** message to reply to the first chip** - click on the shortcut emoticon panel.
     *
     * Replaced the previous Canvas approximate version (circle + straight line + quadratic Bezier) that was self-drawn according to the bounding box.
     * The curve control points are now derived from the original export of the design.
     */
    val addReaction: IconPair = IconPair(Icons.actionAddReaction),
)
