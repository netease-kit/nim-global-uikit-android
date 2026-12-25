/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.model

/**
 * Friend profile for display on the profile page.
 *
 * ## Field sources
 *
 * | Field | Source |
 * |---|---|
 * | [accountId] | accountId from the friend/user profile |
 * | [alias] | `V2NIMFriend.alias` (the alias I assigned to the user) |
 * | [nickname] | `V2NIMUser.name` |
 * | [avatarUrl] | `V2NIMUser.avatar` |
 * | [sign] | `V2NIMUser.sign` (personal signature) |
 * | [mobile] / [email] / [birthday] | Corresponding fields in `V2NIMUser` |
 *
 * | [isBlocked] | `V2NIMUserService.checkBlock` |
 *
 * @param isFriend Whether this is my friend. For non-friends, the profile page shows "Add Friend" instead of "Send Message".
 * @param isBlocked Whether the user is blocked. Determines whether the "Block" row is enabled or grayed out.
 * @param alias Alias; an empty string means none is set.
 * @param nickname Nickname; an empty string means none is set.
 */
data class FriendProfile(
    val accountId: String,
    val alias: String = "",
    val nickname: String = "",
    val avatarUrl: String = "",
    val sign: String = "",
    val mobile: String = "",
    val email: String = "",
    val birthday: String = "",
    val isFriend: Boolean = false,
    /**
     * Whether the user is in my blocklist.
     *
     * Independent of [isFriend]: blocking does not remove the friendship, and a friend can also be blocked.
     * The profile page uses this to determine whether the "Block" row is enabled or shown as "Blocked" and grayed out.
     */
    val isBlocked: Boolean = false,
) {
    /**
     * Name shown in the page title: alias first, then nickname, or the account ID if both are empty.
     *
     * Keeps the same convention as [ContactItem.displayName] in the contact list —
     * otherwise a user may see "A" in the list and "B" after opening it and think they selected the wrong person.
     */
    val displayName: String
        get() = when {
            alias.isNotBlank() -> alias
            nickname.isNotBlank() -> nickname
            else -> accountId
        }

    /** Name used for the avatar placeholder text (matches the list and uses the last 2 characters). */
    val avatarName: String
        get() = when {
            nickname.isNotBlank() -> nickname
            alias.isNotBlank() -> alias
            else -> accountId
        }
}

/**
 * An account in the blocklist.
 *
 * @param accountId Account ID, also used as the avatar color seed.
 * @param displayName Display name: alias > nickname > account ID.
 * @param avatarUrl Avatar URL; an empty string means none is available.
 */
data class BlockItem(
    val accountId: String,
    val displayName: String,
    val avatarUrl: String,
)

/**
 * A group in "My Groups".
 *
 * @param teamId Group ID, used to open the group chat.
 * @param name Group name; the group ID is shown when empty.
 * @param avatarUrl Group avatar.
 * @param memberCount Number of group members; 0 when unknown.
 */
data class TeamItem(
    val teamId: String,
    val name: String,
    val avatarUrl: String,
    val memberCount: Int = 0,
    val isAdvancedTeam: Boolean = false,
)
