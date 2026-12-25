/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

/**
 * Copywriting splicing of group notification messages.
 *
 * ## Why is it needed?
 *
 * `V2NIM_MESSAGE_TYPE_NOTIFICATION` of `message.text` **usually empty**,
 * All information is in `V2NIMMessageNotificationAttachment`:
 * ```java
 * V2NIMMessageNotificationType getType(); // Invite/Kick/Leave group/Change name…
 * List<String> getTargetIds(); // The person being operated on
 * V2NIMUpdatedTeamInfo getUpdatedTeamInfo(); // What was changed
 * boolean isChatBanned(); // Ban or unban
 * ```
 *
 * If not spliced, `Content.Notification.text` is an empty string, and the entire line on the UI is blank.
 *
 * ## Alignment relationship
 *
 * Align the old project `TeamNotificationHelper.buildNotification` (chatkit-ui) one by one.
 * There is only one difference: the old project only handles `TEAM_*`, and the SDK also has a complete set of `SUPER_TEAM_*`.
 * Here, the two are normalized to the same set of enumerations (the notification copy of the advanced group and discussion group is originally the same).
 *
 * ## Why is it placed in chatcore and is a pure function?
 *
 * - The splicing rules (who + what + to whom) are **business facts**, not skin/typesetting, and belong to the data layer
 * - Pure function + injection [Resources] → JVM single test can cover all branches
 *   (The 400 lines of if-else in the old project have never been tested, and I missed every one after changing them)
 */
object TeamNotificationText {

    /**
     * Copywriting Resources.Injected by the UI layer (Android side read `strings.xml`).
     *
     * Not directly dependent on `Context`/`R`: The constraint of `chatcore` is not to touch Android resources
     * (See `architecture.md`), and only pure functions can run in JVM single test.
     */
    interface Resources {
        /** Get a string template (`%s` placeholder) */
        fun get(key: String): String
        /** Take a string template and format it */
        fun format(key: String, vararg args: String): String
    }

    /** Resource key, one-to-one correspondence with `ui-chat/src/main/res/values/strings.xml` */
    object Keys {
        const val YOU = "chat_you"
        const val INVITE = "chat_invite"
        const val JOIN_TEAM = "chat_join_team"
        const val REMOVED_TEAM = "chat_removed_team"
        const val LEFT_TEAM = "chat_left_team"
        const val DISMISS_TEAM = "chat_dismiss_team"
        const val NAME_UPDATE = "chat_name_update"
        const val INTRO_UPDATE = "chat_team_introduce_update"
        const val NOTICE_UPDATE = "chat_team_notice_update"
        const val ALLOW_ANYONE_JOIN = "chat_team_allow_anyone_join"
        const val NEED_AUTH = "chat_team_need_authentication"
        const val AVATAR_UPDATE = "chat_team_avatar_update"
        const val INVITE_PERMISSION_UPDATE = "chat_team_invitation_permission_update"
        const val PERMISSION_ALL = "chat_team_invitation_permission_all"
        const val PERMISSION_MANAGER = "chat_team_invitation_permission_manager"
        const val MODIFY_PERMISSION_UPDATE = "chat_team_modify_resource_permission_update"
        const val MODIFY_ALL = "chat_team_modify_permission_all"
        const val MODIFY_MANAGER = "chat_team_modify_permission_manager"
        const val INVITED_NEED = "chat_team_invited_permission_need"
        const val INVITED_NO = "chat_team_invited_permission_no"
        const val CANCEL_ALL_MUTE = "chat_team_cancel_all_mute"
        const val FULL_MUTE = "chat_team_full_mute"
        const val JOIN_APPLICATION = "chat_team_join_application"
        const val MANAGER_PASS_APPLY = "chat_team_manager_pass_ones_application"
        const val TRANSFER_OWNER = "chat_team_remove_to_another"
        const val APPOINT_MANAGER = "chat_team_appoint_manager"
        const val REMOVE_MANAGER = "chat_team_removed_manager"
        const val ACCEPT_INVITE = "chat_team_accept_ones_invent"
        const val OPERATE_BY_MANAGER = "chat_team_operate_by_manager"
        const val MUTE = "chat_team_mute"
        const val UN_MUTE = "chat_team_un_mute"
        const val UNKNOWN = "chat_team_unknown_notification"
        const val AT_ALL_TIPS = "chat_team_at_permission_all_tips"
        const val AT_MANAGER_TIPS = "chat_team_at_permission_manager_tips"
        const val STICKY_TIPS = "chat_team_top_sticky_permission_all_tips"
        const val STICKY_MANAGER_TIPS = "chat_team_top_sticky_permission_manager_tips"
        const val ADD_TOP = "chat_team_add_top_message"
        const val REMOVE_TOP = "chat_team_remove_top_message"
    }

    /**
     * Splicing results.
     *
     * @param text Display copy; empty string indicates that this notification does not need to be displayed (old projects return `""`)
     * @param highlightNames The member names that need to be highlighted (old projects use `#007aff` to color only nicknames).
     *   The name list is handed over here, and the UI decides how to highlight it - to avoid binding the color of the data layer.
     */
    data class Result(
        val text: String,
        val highlightNames: List<String> = emptyList(),
    )

    /**
     * Notification type.
     *
     * SDK's `TEAM_*` and `SUPER_TEAM_*` have the same semantics and are unified here.
     * Avoid writing 22 branches in `when` and displaying "unknown notification" if one is missing.
     */
    enum class Type {
        INVITE, KICK, LEAVE, DISMISS, UPDATE_INFO,
        APPLY_PASS, OWNER_TRANSFER, ADD_MANAGER, REMOVE_MANAGER,
        INVITE_ACCEPT, BANNED_MEMBER, UNKNOWN,
    }

    /**
     * Splice notification copy.
     *
     * @param type notification type (normalized)
     * @param operatorName operator display name (group nickname > nickname > account)
     * @param targetNames Display name of the person being operated on
     * @param updated The changed group information; if not, it is null
     * @param chatBanned "Should you ban or unban" in the ban notification?
     * @param isAdvancedTeam Advanced group/discussion group.Old projects use it to decide which set of words to use
     * @param res copywriting resources
     */
    fun build(
        type: Type,
        operatorName: String,
        targetNames: List<String>,
        updated: UpdatedInfo?,
        chatBanned: Boolean,
        isAdvancedTeam: Boolean,
        res: Resources,
        selfName: String? = null,
    ): Result {
        val normalizedOperator = normalizeSelfName(operatorName, selfName, res)
        val normalizedTargets = targetNames.map {
            normalizeSelfName(it, selfName, res)
        }
        val targets = normalizedTargets.joinToString(",")
        // All "name/status word/supplementary word" splicing is forced to leave a space.
        // You cannot rely on whether each language resource has handwritten leading and trailing spaces (some have it, some don't,
        // Once you miss it, there will be sticky copywriting such as "A invites B"/"Ainvite B").
        return when (type) {
            // "A invites B and C to join the group chat"
            // "Join group chat" in English/French that starts with Latin letters needs to be separated from the target name by a space;
            // The Chinese/Japanese resource itself starts with a verb (such as 「をグループにParticipationさせました」),
            // You cannot always fill in spaces, otherwise Japanese space disease like "B を" will occur.
            Type.INVITE -> {
                val invite = res.get(Keys.INVITE).trim()
                val joinTail = spacedLatinTail(res.get(Keys.JOIN_TEAM))
                Result(
                    text = joinWords(normalizedOperator, invite, targets, joinTail),
                    highlightNames = normalizedTargets,
                )
            }

            // "B and C were removed from the group chat" (**There is no operator**, and the old project is not working)
            Type.KICK -> Result(
                text = joinWords(targets, res.get(Keys.REMOVED_TEAM)),
                highlightNames = normalizedTargets,
            )

            // "A left the group chat"
            Type.LEAVE -> Result(joinWords(normalizedOperator, res.get(Keys.LEFT_TEAM)))

            // "A disbanded the group"
            Type.DISMISS -> Result(joinWords(normalizedOperator, res.get(Keys.DISMISS_TEAM)))

            Type.UPDATE_INFO -> buildUpdate(normalizedOperator, updated, res)

            // "B Join the group chat" (free to join the group, no review required)
            Type.APPLY_PASS -> {
                if (updated?.joinModeFree == true) {
                    Result(res.format(Keys.JOIN_APPLICATION, targets), normalizedTargets)
                } else {
                    Result(res.format(Keys.MANAGER_PASS_APPLY, targets), normalizedTargets)
                }
            }

            // "A transfers the group to B"
            Type.OWNER_TRANSFER -> Result(
                joinWords(normalizedOperator, res.get(Keys.TRANSFER_OWNER), targets),
                normalizedTargets,
            )

            Type.ADD_MANAGER -> Result(res.format(Keys.APPOINT_MANAGER, targets), normalizedTargets)

            Type.REMOVE_MANAGER -> Result(res.format(Keys.REMOVE_MANAGER, targets), normalizedTargets)

            // "A accepted B's invitation to join the group"
            Type.INVITE_ACCEPT -> Result(
                joinWords(normalizedOperator, res.format(Keys.ACCEPT_INVITE, targets)),
                normalizedTargets,
            )

            // "B was banned/unbanned by the administrator"
            Type.BANNED_MEMBER -> Result(
                joinWords(
                    targets,
                    res.get(Keys.OPERATE_BY_MANAGER),
                    res.get(if (chatBanned) Keys.MUTE else Keys.UN_MUTE),
                ),
                normalizedTargets,
            )

            Type.UNKNOWN -> Result(joinWords(normalizedOperator, ": " + res.get(Keys.UNKNOWN)))
        }
    }

    private fun normalizeSelfName(name: String, selfName: String?, res: Resources): String {
        if (selfName.isNullOrBlank() || name != selfName) return name
        return res.get(Keys.YOU).trim().ifBlank { name }
    }

    /**
     * Join multiple word fragments with a single space.
     *
     * Each piece is trimmed first and then assembled, and all leading and trailing spaces in the resource are ignored:
     * - There must be a space after the name (operator/target)
     * - There must also be spaces between status words and supplementary words
     * - Empty slices are skipped to avoid double spaces or leading and trailing spaces.
     */
    private fun joinWords(vararg parts: String): String =
        parts.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" ")

    /** Only spaces are added to word fragments starting with Latin letters; languages such as CJK that do not require space separation are left intact. */
    private fun spacedLatinTail(value: String): String {
        val trimmed = value.trim()
        val first = trimmed.firstOrNull() ?: return trimmed
        return if (first.isLetter() && first.code < 0x3000) " $trimmed" else trimmed
    }

    /** Group information changes.A null field means "this item has not been changed" */
    data class UpdatedInfo(
        val name: String? = null,
        val intro: String? = null,
        val announcement: String? = null,
        val avatar: String? = null,
        /** Group joining method: true = free to join (turn off review) */
        val joinModeFree: Boolean? = null,
        /** Invitation permissions: true = everyone, false = group owners and administrators */
        val inviteModeAll: Boolean? = null,
        /** Data modification permission: true = everyone */
        val updateInfoModeAll: Boolean? = null,
        /** Whether the invitation to join the group requires consent: true = required */
        val agreeModeAuth: Boolean? = null,
        /** Group ban: true = ban all members */
        val chatBanned: Boolean? = null,
    )

    /**
     * Copywriting of group information changes.
     *
     * The branch sequence is completely consistent with the old project `buildUpdateTeamNotification`:
     * `name → intro → announcement → joinMode → avatar → inviteMode →
     * updateInfoMode → agreeMode → chatBanned`。
     *
     * The order cannot be changed: one change may contain multiple fields at the same time (the SDK will return the entire info),
     * For old projects, "the one that comes first" will prevail. If the order is changed, the copywriting will change.
     */
    private fun buildUpdate(
        operatorName: String,
        updated: UpdatedInfo?,
        res: Resources,
    ): Result {
        if (updated == null) return Result("")
        return when {
            updated.name != null ->
                Result(joinWords(operatorName, res.format(Keys.NAME_UPDATE, updated.name)))

            updated.intro != null -> Result(joinWords(operatorName, res.get(Keys.INTRO_UPDATE)))

            updated.announcement != null -> Result(
                joinWords(operatorName, res.get(Keys.NOTICE_UPDATE)),
            )

            updated.joinModeFree != null -> Result(
                joinWords(
                    operatorName,
                    res.get(if (updated.joinModeFree) Keys.ALLOW_ANYONE_JOIN else Keys.NEED_AUTH),
                ),
            )

            updated.avatar != null -> Result(joinWords(operatorName, res.get(Keys.AVATAR_UPDATE)))

            updated.inviteModeAll != null -> Result(
                joinWords(
                    operatorName,
                    res.get(Keys.INVITE_PERMISSION_UPDATE),
                    res.get(if (updated.inviteModeAll) Keys.PERMISSION_ALL else Keys.PERMISSION_MANAGER),
                ),
            )

            updated.updateInfoModeAll != null -> Result(
                joinWords(
                    operatorName,
                    res.get(Keys.MODIFY_PERMISSION_UPDATE),
                    res.get(if (updated.updateInfoModeAll) Keys.MODIFY_ALL else Keys.MODIFY_MANAGER),
                ),
            )

            updated.agreeModeAuth != null -> Result(
                joinWords(
                    operatorName,
                    res.get(if (updated.agreeModeAuth) Keys.INVITED_NEED else Keys.INVITED_NO),
                ),
            )

            // Group ban: Old projects **without operators** ("Group ban is on"), remain consistent here
            updated.chatBanned != null -> Result(
                res.get(if (updated.chatBanned) Keys.FULL_MUTE else Keys.CANCEL_ALL_MUTE),
            )

            else -> Result("")
        }
    }
}
