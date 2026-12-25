/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.route

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName
import java.util.concurrent.atomic.AtomicLong

/**
 * Routing Contract (Option B: Minimalist Self-Managed Navigation).
 *
 * **Place in demo instead of chatcore**: core does not assume navigation responsibilities.
 * The three UI modules only expose Composable with callbacks and do not recognize any routing types.
 *
 * The definition method has been aligned with the `NavKey` semantics of Navigation 3 - if you want to migrate to Nav3 in the future,
 * Just add `:NavKey` to this type and replace the `AppNavHost` of the demo with `NavDisplay`,
 * Zero changes to UI modules.
 */
@Serializable
sealed interface NIMRoute {

    /**
 * Stable key used to save interface state.
     *
 * `SaveableStateHolder` relies on it to distinguish "different instances of the same page" so that after the page is left
 * Preserves its `rememberSaveable` state and restores it when it comes back. **Must be stable and unique**:
 * The value calculated for the same route must be the same every time, and different routes cannot collide.
     *
 * Don't use `toString()` or serialize JSON - the default implementation of the former may vary and the latter relies on field ordering.
     */
    val stateKey: String

    /*Home page (three root tabs: conversation list / address book / settings)*/
    @Serializable
    data object Home : NIMRoute {
        override val stateKey: String get() = "home"
    }

    /**
 * Chat page.
     *
 * ## Why should the title and avatar be brought along with the route?
     *
 * The chat page requires "other party's nickname/group name + avatar" to render the header bar.
 * Two approaches:
     *
 * | Practice | Problem |
     * | --- | --- |
 * | Check the session/user on the chat page by yourself | `:ui-chat` depends on `:ui-conversation` to form a module loop |
 * | **Brought here by route** | The data is ready-made by the caller when entering, no additional query |
     *
 * The price is that when "coming in from the notification point", you need to check the session first - that is the matter of P5.
 * At that time, just add a structure with only conversationId.
     *
 * @param title Main title of the front column (single chat = nickname of the other party, group chat = group name)
 * @param avatarUrl Header avatar, empty string means no avatar
     */
    @Serializable
    data class Chat(
        val conversationId: String,
        val title: String = "",
        val avatarUrl: String = "",
        /*Explicit type hint when creating a new group local session that has not yet been deployed.*/
        val teamHint: Boolean = false,
    ) : NIMRoute {
        override val stateKey: String get() = "chat/$conversationId"
    }

    /*Appearance settings (skin + dark, Appearance secondary page)*/
    @Serializable
    data object Appearance : NIMRoute {
        override val stateKey: String get() = "appearance"
    }

    /**
 * Group message read details page (click the read icon next to the bubble to enter).
     *
     * @param conversationId conversation id
 * @param clientId target message. The read details of different messages in the same conversation are on different pages.
 * So stateKey must bring it.
     */
    @Serializable
    data class ReadState(
        val conversationId: String,
        val clientId: String,
    ) : NIMRoute {
        override val stateKey: String get() = "read_state/$conversationId/$clientId"
    }

    /*Language selection*/
    @Serializable
    data object Language : NIMRoute {
        override val stateKey: String get() = "language"
    }

    /** */
    @Serializable
    data object Profile : NIMRoute {
        override val stateKey: String get() = "profile"
    }

    /*Personal information editing page: signature/mobile phone number/email.*/
    @Serializable
    data class ProfileEdit(val field: String) : NIMRoute {
        override val stateKey: String = "profile_edit/$field"
    }

    /*Blacklist page (address book → blacklist entry)*/
    @Serializable
    data object BlockList : NIMRoute {
        override val stateKey: String get() = "blocklist"
    }

    /*My group page (address book → My group entrance)*/
    @Serializable
    data object MyGroups : NIMRoute {
        override val stateKey: String get() = "mygroups"
    }

    /**
 * Group settings homepage (enter "More" in the upper right corner of the group chat).
     *
 * @param teamId Team ID. The same group reuses the same interface state repeatedly when entering and exiting.
     *   therefore stateKey includegroup ID distinguishdifferent groups。
     */
    @Serializable
    data class TeamSetting(val teamId: String) : NIMRoute {
        override val stateKey: String get() = "team_setting/$teamId"
    }

    /*Group member list (enter the ellipsis/member row on the group settings homepage).*/
    @Serializable
    data class TeamMembers(val teamId: String) : NIMRoute {
        override val stateKey: String get() = "team_members/$teamId"
    }

    /*Group administrator list (Group Settings → Permission → Administrator, only visible to the group owner).*/
    @Serializable
    data class TeamManagers(val teamId: String) : NIMRoute {
        override val stateKey: String get() = "team_managers/$teamId"
    }

    /**
 * Universal group member selection page; returns the accountId list of selected group members.
     *
 * Each entry must be a fresh selection process: no reuse of last selection, search term, or scroll state.
 * So let [stateKey] and ViewModel key bind this [requestKey],
 * Instead of just binding `teamId`, otherwise the old ViewModel state will be reused when the page is re-entered.
     */
    @Serializable
    data class TeamMemberSelect(
        val requestKey: String,
        val teamId: String,
        val excludedAccountIds: List<String> = emptyList(),
    ) : NIMRoute {
        override val stateKey: String get() = "team_member_select/$requestKey"
    }

    /**
 * Mark message list.
     *
 * There are two entrances (cleared by user 2026-12-11):
 * - Group settings → "Tag" line
 * - Friend's business card page → "Mark" entrance
     *
 * @param conversationId conversation id. Both entries must be converted to session id first:
 * Use `{teamId}|3|{teamId}` for the group entrance and `{peerId}|1|{selfId}` for the business card entrance.
     */
    @Serializable
    data class Marked(val conversationId: String) : NIMRoute {
        override val stateKey: String get() = "marked/$conversationId"
    }

    /**
 * Search groups by id.
     *
 * Address book → "Search group" entrance. Enter [GroupCard] after searching.
     */
    @Serializable
    data object SearchGroup : NIMRoute {
        override val stateKey: String get() = "search_group"
    }

    /**
 * Search for users by id.
     *
 * Address Book → "Search User" Portal. Enter [UserCard] after searching.
     */
    @Serializable
    data object SearchUser : NIMRoute {
        override val stateKey: String get() = "search_user"
    }

    /*Address book verification message page: friend verification + group verification dual tab.*/
    @Serializable
    data object VerificationMessages : NIMRoute {
        override val stateKey: String get() = "verification_messages"
    }

    /**
 * Group business card (search results → click group).
     *
     * @param teamId group id
     */
    @Serializable
    data class GroupCard(val teamId: String) : NIMRoute {
        override val stateKey: String get() = "group_card/$teamId"
    }

    /**
 * User information page (search results → click user).
     *
 * @param accountId user account
     */
    @Serializable
    data class UserCard(val accountId: String) : NIMRoute {
        override val stateKey: String get() = "user_card/$accountId"
    }

    /**
 * Remark name editing page (enter "More → Remark" on the user's business card page).
     *
 * User 2026-12-23: Note editing is an independent page (no more pop-up windows at the bottom).
     *
 * @param accountId user account
     */
    @Serializable
    data class UserCardRemark(val accountId: String) : NIMRoute {
        override val stateKey: String get() = "user_card_remark/$accountId"
    }

    /**
 * Forward target selector (Conversation/Friends/Group three tabs).
     *
 * The difference with [MemberPicker]: that one is "select friends", this one is "select conversation"——
 * The forwarding requires conversationId, and the three Tabs are just different data sources.
     *
 * @param requestKey is used to return results, and its semantics are the same as [MemberPicker.requestKey]
 * @param maxSelectCount upper limit (default 10 for old projects)
 * @param excludeConversationIds does not allow selected conversations; forwarding is not limited to the current session and an empty set is passed
 * @param excludedReasonRes The copy of the reason for the exclusion; 0 uses the default
     */
    @Serializable
    data class ForwardPicker(
        val requestKey: String,
        val maxSelectCount: Int = 10,
        val excludeConversationIds: List<String> = emptyList(),
        val excludedReasonRes: Int = 0,
    ) : NIMRoute {
        override val stateKey: String get() = "forward_picker/$requestKey"
    }

    /**
 * People Selector (Friends List).
     *
 * ## Why requestKey
     *
 * The selector is the page where the results are to be returned: after selecting, the accountId list must be handed over to the initiator.
 * But this navigation only has `push` / `pop` and no return value channel.
     *
 * Solution: The route has a [requestKey], and the initiator passes
 * `NIMNavigator.pushForResult(...)` registers a callback after the selector is completed
 * The navigation layer retrieves the callback according to requestKey and calls it, then pops.
 * The semantics are equivalent to `startActivityForResult` + `requestCode` of the old project.
     *
 * ⚠️ requestKey must be **different each time it is initiated** (use auto-increment or timestamp),
 * Otherwise, two concurrent launches will overwrite each other's callbacks. See `NIMNavigator.newRequestKey()`.
     */
    @Serializable
    data class MemberPicker(
        val requestKey: String,
        val maxSelectCount: Int,
        val singleSelect: Boolean = false,
        /*Ban accounts (comma separated). Serialization requires a flat structure and Set cannot be used.*/
        val excludedAccountIds: List<String> = emptyList(),
        /*The copywriting resource id of the reason for banning; 0 means using the default copywriting.*/
        val excludedReasonRes: Int = 0,
    ) : NIMRoute {
        override val stateKey: String get() = "member_picker/$requestKey"
    }

    /*Create the business type of the group undertaking page.*/
    @Serializable
    enum class GroupCreateType {
        @SerialName("discussion") DISCUSSION,
        @SerialName("advanced") ADVANCED,
    }

    /*Create a discussion group or advanced group hosting page.*/
    @Serializable
    data class GroupCreate(
        val kind: GroupCreateType,
        val selectedAccountIds: List<String> = emptyList(),
        val selectedMemberNames: List<String> = emptyList(),
        val name: String = "",
        val avatarPath: String = "",
        val sessionId: Long = nextSessionId(),
    ) : NIMRoute {
        override val stateKey: String get() = "group_create/${kind.name.lowercase()}/$sessionId"
    }

    /*Default tab for message search.*/
    @Serializable
    enum class SearchType {
        @SerialName("text") TEXT,
        @SerialName("file") FILE,
        @SerialName("media") MEDIA,
    }

    /**
     * globalsearch page（friend + group，local）。
     *
 * The search boxes on the address book page and conversation list page go here. Search pages do not save input, results, or scroll state.
 * After the route exits, the page ViewModel is destroyed immediately by the host.
     */
    @Serializable
    data class GlobalSearch(
        val initialType: SearchType = SearchType.TEXT,
        /*The serial number entered this time is taken from [nextSessionId] during construction.*/
        val sessionId: Long = nextSessionId(),
    ) : NIMRoute {
        override val stateKey: String get() = "globalsearch/$sessionId/${initialType.name.lowercase()}"
    }

    /*The current session message search page always uses cloud search.*/
    @Serializable
    data class MessageSearch(
        val conversationId: String,
        val initialType: SearchType = SearchType.TEXT,
        val sessionId: Long = nextSessionId(),
    ) : NIMRoute {
        override val stateKey: String get() = "message_search/$conversationId/$sessionId/${initialType.name.lowercase()}"
    }

    /**
 * Merge forwarding (chat history) details page.
     *
 * Align old projects: click the merge forwarding bubble → carry attachment information (url/md5/sessionId/sessionName)
 * Enter the details page; click Nested Merge and Forward on the details page → push a new route (user confirmation).
     *
 * @param url chat record file address
 * @param md5 attachment md5
 * @param sessionId source session id
 * @param sessionName source session name (page title)
 * @param messageClientId source message clientId (cache file name)
     */
    @Serializable
    data class ForwardDetail(
        val url: String,
        val md5: String = "",
        val sessionId: String = "",
        val sessionName: String = "",
        val messageClientId: String = "",
    ) : NIMRoute {
        override val stateKey: String
            get() = "forward_detail/$sessionId/$messageClientId/$url"
    }

    /**
 * Auto-increment source for search page sessionId.
     *
 * Put it in the companion of the interface instead of inside `GlobalSearch`:
 * The companion of `data class` does not participate in `equals`/`hashCode`,
 * The semantics of putting it here are also clearer - this is the source of the serial number "shared by the global search page".
     */
    companion object {
        private val counter = AtomicLong(0)

        /*Get the next sessionId (thread-safe, monotonically increasing)*/
        fun nextSessionId(): Long = counter.incrementAndGet()
    }
}
