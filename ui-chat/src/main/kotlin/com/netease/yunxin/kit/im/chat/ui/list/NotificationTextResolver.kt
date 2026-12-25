package com.netease.yunxin.kit.im.chat.ui.list

import android.content.Context
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.chatcore.message.TeamNotificationText
import com.netease.yunxin.kit.im.chat.R

/**
 * Group notification copywriting Android Side assembly。
 *
 * ## Division of labor
 *
 * | layer | Responsibilities |
 * |---|---|
 * | `chatcore.TeamNotificationText` | Splicing rules（pure function，Yes JVM Single test） |
 * | this document | Inject `strings.xml` Resources + put accountId Change to nickname |
 *
 * The reason why it is divided into two layers：The splicing rule is**business facts**（To change a wording, you need to change it in five languages + Single test），
 * And「How to get a string」is the platform details，shouldn't give in chatcore Depend on `Context`/`R`。
 *
 * ## Why do you need to change your nickname here?
 *
 * `Content.Notification.targetIds` It contains**original accountId**
 * （Mapper is a pure function，Cannot check group member list）。pass here [nameResolver] Look up table。
 * Return if not found accountId —— Would rather be unfriendly，It can't be left empty either.。
 */
internal object NotificationTextResolver {

    /**
     * key → Resources id。
     *
     * ⚠️ Use static map Directly quote `R.string.*`，**No need `getIdentifier(key, ...)`**：
     * - `getIdentifier` Reflection lookup table，Run once for each notification，The lag is visible to the naked eye in the list
     * - It relies on resource names not being clipped，R8 open shrinkResources may return later 0
     *
     * static map References are fixed at compile time，Neither will happen。
     * New key time**Must**add a line here，Otherwise the copy will be empty
     * （`TeamNotificationText.Resources` When an empty string is returned, the entire notification will not be displayed.，
     * Instead of displaying garbled characters key，this is intentional——Would rather show less than show `chat_xxx`）。
     */
    private val IDS: Map<String, Int> = mapOf(
        TeamNotificationText.Keys.YOU to R.string.chat_you,
        TeamNotificationText.Keys.INVITE to R.string.chat_invite,
        TeamNotificationText.Keys.JOIN_TEAM to R.string.chat_join_team,
        TeamNotificationText.Keys.REMOVED_TEAM to R.string.chat_removed_team,
        TeamNotificationText.Keys.LEFT_TEAM to R.string.chat_left_team,
        TeamNotificationText.Keys.DISMISS_TEAM to R.string.chat_dismiss_team,
        TeamNotificationText.Keys.NAME_UPDATE to R.string.chat_name_update,
        TeamNotificationText.Keys.INTRO_UPDATE to R.string.chat_team_introduce_update,
        TeamNotificationText.Keys.NOTICE_UPDATE to R.string.chat_team_notice_update,
        TeamNotificationText.Keys.ALLOW_ANYONE_JOIN to R.string.chat_team_allow_anyone_join,
        TeamNotificationText.Keys.NEED_AUTH to R.string.chat_team_need_authentication,
        TeamNotificationText.Keys.AVATAR_UPDATE to R.string.chat_team_avatar_update,
        TeamNotificationText.Keys.INVITE_PERMISSION_UPDATE to
            R.string.chat_team_invitation_permission_update,
        TeamNotificationText.Keys.PERMISSION_ALL to R.string.chat_team_invitation_permission_all,
        TeamNotificationText.Keys.PERMISSION_MANAGER to
            R.string.chat_team_invitation_permission_manager,
        TeamNotificationText.Keys.MODIFY_PERMISSION_UPDATE to
            R.string.chat_team_modify_resource_permission_update,
        TeamNotificationText.Keys.MODIFY_ALL to R.string.chat_team_modify_permission_all,
        TeamNotificationText.Keys.MODIFY_MANAGER to R.string.chat_team_modify_permission_manager,
        TeamNotificationText.Keys.INVITED_NEED to R.string.chat_team_invited_permission_need,
        TeamNotificationText.Keys.INVITED_NO to R.string.chat_team_invited_permission_no,
        TeamNotificationText.Keys.CANCEL_ALL_MUTE to R.string.chat_team_cancel_all_mute,
        TeamNotificationText.Keys.FULL_MUTE to R.string.chat_team_full_mute,
        TeamNotificationText.Keys.JOIN_APPLICATION to R.string.chat_team_join_application,
        TeamNotificationText.Keys.MANAGER_PASS_APPLY to
            R.string.chat_team_manager_pass_ones_application,
        TeamNotificationText.Keys.TRANSFER_OWNER to R.string.chat_team_remove_to_another,
        TeamNotificationText.Keys.APPOINT_MANAGER to R.string.chat_team_appoint_manager,
        TeamNotificationText.Keys.REMOVE_MANAGER to R.string.chat_team_removed_manager,
        TeamNotificationText.Keys.ACCEPT_INVITE to R.string.chat_team_accept_ones_invent,
        TeamNotificationText.Keys.OPERATE_BY_MANAGER to R.string.chat_team_operate_by_manager,
        TeamNotificationText.Keys.MUTE to R.string.chat_team_mute,
        TeamNotificationText.Keys.UN_MUTE to R.string.chat_team_un_mute,
        TeamNotificationText.Keys.UNKNOWN to R.string.chat_team_unknown_notification,
    )

    /**
     * put [Content.Notification] Convert to final display copy。
     *
     * @param notification Parsed notification
     * @param context Used to get string resources
     * @param nameResolver accountId → display name；Return null/Return to the original value when the string is empty
     * @return display copy。An empty string indicates that this notification should not be displayed
     */
    fun resolve(
        notification: Content.Notification,
        context: Context,
        nameResolver: (String) -> String?,
        selfId: String? = null,
    ): String {
        // When the server has already given the text, it will be used first.：Indicates that the server has been assembled，
        // If you try again, it may be inconsistent with the server.（For example, the operation changed the wording）。
        if (notification.text.isNotBlank() &&
            notification.type == TeamNotificationText.Type.UNKNOWN
        ) {
            return notification.text
        }

        val resources = AndroidResources(context)
        val you = resources.get(TeamNotificationText.Keys.YOU)

        // ⚠️ The operator must also pass nameResolver。
        //
        // `operatorId` Pretending to be accountId；The previous field name `operatorName`
        // mislead people「Already a name」，So directly pass through → The interface is always displayed id
        // （User 2026-12-11：「The user is still displayed in the notification messageid」）。
        // The currently logged in account is uniformly displayed in the group notification as「you / You」，Do not display nickname or id。
        val operator = notification.operatorId
            .takeIf { it.isNotBlank() }
            ?.let { id ->
                if (selfId != null && id == selfId) {
                    you
                } else {
                    nameResolver(id)?.takeIf { it.isNotBlank() } ?: id
                }
            }
            .orEmpty()

        // Operated person：accountId → Nickname；I display uniformly You。
        val targets = notification.targetIds.map { id ->
            if (selfId != null && id == selfId) {
                you
            } else {
                nameResolver(id)?.takeIf { it.isNotBlank() } ?: id
            }
        }

        return TeamNotificationText.build(
            type = notification.type,
            operatorName = operator,
            targetNames = targets,
            updated = notification.updated,
            chatBanned = notification.chatBanned,
            isAdvancedTeam = notification.isAdvancedTeam,
            res = resources,
        ).text
    }

    /** put `strings.xml` Packaged [TeamNotificationText.Resources]*/
    private class AndroidResources(private val context: Context) :
        TeamNotificationText.Resources {

        override fun get(key: String): String {
            val id = IDS[key] ?: return ""
            return normalizeSpacing(context.getString(id))
        }

        override fun format(key: String, vararg args: String): String {
            val id = IDS[key] ?: return ""
            return normalizeSpacing(context.getString(id, *args))
        }

        /**
         * Remove leading and trailing spaces from resources and merge consecutive spaces，Avoid spelling out names and word fragments directly `AB` adhesions；
         * The interval is unified by [TeamNotificationText] splicing rule control。
         */
        private fun normalizeSpacing(value: String): String =
            value.trim().replace(Regex("\\s+"), " ")
    }
}
