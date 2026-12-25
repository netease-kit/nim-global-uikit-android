/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector.multi

import android.content.Context
import com.netease.nimlib.sdk.v2.conversation.enums.V2NIMConversationType
import com.netease.nimlib.sdk.v2.utils.V2NIMConversationIdUtil
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.chatcore.sdk.NIMUserService
import org.json.JSONArray
import org.json.JSONObject
import android.content.SharedPreferences

/**
 * An entry in "Recently Forwarded".
 *
 * Store only `sessionId + sessionType + time`, and old projects
 * The persistence fields of `chatkit/model/RecentForward` are consistent——
 * **The name and avatar are not saved**, please check again when loading (the user may change the name and avatar).
 *
 * @param sessionId session target id (P2P is accountId, group is teamId)
 * @param sessionType session type
 * @param time The time of the most recent forwarding, used for sorting
 */
data class RecentForwardEntry(
    val sessionId: String,
    val sessionType: V2NIMConversationType,
    val time: Long,
) {
    /** Spelled into conversationId, it is consistent with the form returned by the selector. */
    val conversationId: String?
        get() = V2NIMConversationIdUtil.conversationId(sessionId, sessionType)
}

/**
 * Recently forwarded local storage.
 *
 * ## Align old projects `SettingRepo`
 *
 * | Items | Old Projects | Here |
 * | --- | --- | --- |
 * | Storage | SharedPreferences | Same |
 * | key | `recent_forward{account}` | Same |
 * | File name | `yunxin_im_{account}` | Same as |
 * | Upper limit | `maxRecentForward = 5` | Same |
 * | Format | `JSONArray([{sessionId, sessionType, time}])` | Same as |
 *
 * **The file name and key are deliberately kept consistent**: If the user has installed an old version of the project before,
 * After the upgrade, recent forwarding can still be used without clearing the data.
 *
 * ## Why put ui-contact instead of chatcore
 *
 * `chatcore` does not depend on `Context` (architectural constraints). SharedPreferences is needed here,
 * It can only be placed in the UI module with `Context`.
 */
class RecentForwardStore(private val context: Context) {

    private val appContext: Context = context.applicationContext

    /**
     * Record a batch of conversations that have just been forwarded.
     *
     * Behavior alignment old project `SettingRepo.saveRecentForward`:
     * - New records come first
     * - Press `(sessionId, sessionType)` to remove duplicates from existing records (the duplicates are moved to the front without leaving the old position)
     * - Truncated over [MAX_COUNT]
     *
     * @param conversationIds The conversation id of this successful forwarding (the form returned by the selector)
     */
    fun save(conversationIds: List<String>) {
        if (conversationIds.isEmpty()) return
        val now = System.currentTimeMillis()
        // Multiple targets forwarded at the same time share the same timestamp; traversal in reverse order allows the first target to be ranked first.
        val incoming = conversationIds.mapNotNull { id ->
            val targetId = V2NIMConversationIdUtil.conversationTargetId(id) ?: return@mapNotNull null
            val type = runCatching { V2NIMConversationIdUtil.conversationType(id) }.getOrNull()
                ?: return@mapNotNull null
            RecentForwardEntry(sessionId = targetId, sessionType = type, time = now)
        }
        if (incoming.isEmpty()) return

        writeEntries(RecentForwardRules.merge(incoming, readEntries(), MAX_COUNT))
    }

    /**
     * Read the most recent retweets.
     *
     * @return entries in reverse chronological order; no records return an empty list
     */
    fun load(): List<RecentForwardEntry> = readEntries().sortedByDescending { it.time }

    private fun readEntries(): List<RecentForwardEntry> {
        val raw = prefs()?.getString(KEY_RECENT_FORWARD, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val json = array.optJSONObject(index) ?: return@mapNotNull null
                val sessionId = json.optString("sessionId")
                val typeValue = json.optInt("sessionType", -1)
                if (sessionId.isBlank() || typeValue < 0) return@mapNotNull null
                // Use V2NIMConversationType.typeOfValue to restore old projects; only known types are recognized here.
                // Unknown types are discarded directly - it is better to lose one item than to let the UI get illegal types.
                val type = runCatching { V2NIMConversationType.typeOfValue(typeValue) }
                    .getOrNull() ?: return@mapNotNull null
                if (type == V2NIMConversationType.V2NIM_CONVERSATION_TYPE_UNKNOWN) {
                    return@mapNotNull null
                }
                RecentForwardEntry(sessionId, type, json.optLong("time", 0L))
            }
        }.getOrElse { error ->
            // If the storage is damaged, treat it as if there is no record. Don't let the selector fail to open.
            NIMLog.w(TAG, "read recent forward failed: ${error.message}")
            emptyList()
        }
    }

    private fun writeEntries(entries: List<RecentForwardEntry>) {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("sessionId", entry.sessionId)
                    put("sessionType", entry.sessionType.value)
                    put("time", entry.time)
                },
            )
        }
        prefs()?.edit()?.putString(KEY_RECENT_FORWARD, array.toString())?.apply()
    }

    /**
     * Same name and key as the old project.
     *
     * Returns null when the account cannot be obtained (not logged in) - at this time, both reading and writing are downgraded to null.
     * The selector still works, but the "recently forwarded" area is not displayed.
     */
    private fun prefs(): SharedPreferences? {
        val account = NIMUserService.currentAccountId() ?: return null
        return appContext.getSharedPreferences(PREF_NAME + account, Context.MODE_PRIVATE)
    }

    private companion object {
        const val TAG = "RecentForwardStore"

        /** The file name prefix of the old project `PreferenceUtils` */
        const val PREF_NAME = "yunxin_im_"

        /**Old project `SettingRepo.recentForward` */
        const val KEY_RECENT_FORWARD = "recent_forward"

        /**Old project `SettingRepo.maxRecentForward = 5` */
        const val MAX_COUNT = 5
    }
}
