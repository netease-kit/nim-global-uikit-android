/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

/**
 * @ data to append when sending a message.
 *
 * ## Why is it an independent type instead of two scattered parameters?
 *
 * When sending, @ needs to meet two conditions at the same time. If one function is missing, it will be disabled:
 *
 * | Carrier | Function | What will happen if it is missing |
 * |---|---|---|
 * | `serverExtension.yxAitMsg` | Receiver rendering highlight | The other party sees plain text, @ remains blue |
 * | `targetConfig.receiverIds` | Server-side targeted push | People @ cannot receive reminders |
 *
 * Binding the two into one type makes it impossible for the caller to pass only half.
 * Aligning `pushList` + `extension` in the old project `ChatBaseFragment` is always set together.
 *
 * @param aitJson Product of `AitDraft.toJsonString()`
 * @param accountIds @ account (**only valid**, broken ones are not counted)
 */
data class MentionPayload(
    val aitJson: String,
    val accountIds: List<String>,
) {
    /** Payload should not be sent without any valid @ */
    val isEmpty: Boolean get() = accountIds.isEmpty() || aitJson == "{}"

    companion object {
        /**
         * The account of "@everyone".✅Old project `AtContactsModel.ACCOUNT_ALL`
         *
         * The value used by @Everyone recorded in [AitDraft] must be **exactly the same**,
         * Otherwise, it is impossible to determine "whether there is @everyone" here.
         */
        const val ACCOUNT_ALL = "ait_all"

        /** Generate payload from a draft; returns null if there is no valid @ */
        fun from(draft: AitDraft): MentionPayload? {
            val ids = draft.activeAccountIds()
            if (ids.isEmpty()) return null
            val json = draft.toJsonString()
            if (json == "{}") return null
            return MentionPayload(aitJson = json, accountIds = simplifyPushTargets(ids))
        }

        /**
         * Targeted push target convergence: **When there is @Everyone, only leave it alone**.
         *
         * ## Align old projects `AitManager.getAitTeamMember()` word by word
         *
         * ```java
         * for (String account : aitMembers) {
         *     if (TextUtils.equals(AtContactsModel.ACCOUNT_ALL, account)) {
         *         aitMembers.clear(); // Clear others
         *         aitMembers.add(AtContactsModel.ACCOUNT_ALL);
         *         return aitMembers;
         *     }
         * }
         * ```
         *
         * ## Why is this necessary?
         *
         * When the server receives `ait_all`, it will be pushed to the entire group.If you still have it with you at this time
         * `[ait_all, Zhang San]`, Zhang San will receive **two** push notifications (one from the whole group broadcast,
         * once from orientation).
         *
         * It is a very common usage for users to @everyone + @Zhang San at the same time (remind everyone, and then remind Zhang San individually),
         * If you don’t restrain yourself, you will be disturbed repeatedly.
         *
         * ## Only affects push, not highlighting
         *
         * What is returned is "who is pushed to", not "who is @".
         * All @ blocks are still intact in `aitJson`, and the receiving end still highlights everyone.
         *
         * @param accountIds All accounts with valid @ in the draft
         * @return @everyone only contains it if it exists; otherwise, return it as is
         */
        internal fun simplifyPushTargets(accountIds: List<String>): List<String> =
            if (accountIds.any { it == ACCOUNT_ALL }) listOf(ACCOUNT_ALL) else accountIds
    }
}
