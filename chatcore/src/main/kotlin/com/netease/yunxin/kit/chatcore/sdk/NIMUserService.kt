/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.sdk

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.auth.V2NIMLoginService
import com.netease.nimlib.sdk.v2.user.V2NIMUser
import com.netease.nimlib.sdk.v2.user.V2NIMUserService
import com.netease.nimlib.sdk.v2.user.params.V2NIMUserUpdateParams
import com.netease.yunxin.kit.chatcore.log.NIMLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Information of the currently logged in user.
 *
 * ## Why is it needed?
 *
 * The data card on the settings page should display "Who am I".This part of information **must come from the login results**,
 * It cannot be programmed to death - if it is programmed to death, it will be impossible to judge whether the login is successful or not from the interface.
 *
 * ## Data source
 *
 * 1. Account id: `V2NIMLoginService.getLoginUser()`
 * 2. Nickname/Avatar/Signature: `V2NIMUserService.getUserList(listOf(accountId))`
 *
 * Note that `getUserList` reads from **local cache** first. If there is no local cache, it will automatically go to the cloud to pull it.
 * So it is safe to call after first login.
 *
 * ## Usage
 *
 * ```kotlin
 * // Called once after successful login
 * NIMUserService.refreshCurrentUser()
 *
 * // Interface subscription
 * val user by NIMUserService.currentUser.collectAsState()
 * ```
 */
object NIMUserService {

    private const val TAG = "NIMUserService"
    private const val LIB_TAG = "chatcore"

    private val userService: V2NIMUserService
        get() = NIMClient.getService(V2NIMUserService::class.java)

    private val loginService: V2NIMLoginService
        get() = NIMClient.getService(V2NIMLoginService::class.java)

    private val _currentUser = MutableStateFlow<CurrentUser?>(null)

    /** Current logged in user profile; null when not logged in or not loaded */
    val currentUser: StateFlow<CurrentUser?> = _currentUser.asStateFlow()

    /**
     * Current login account id.
     *
     * Read directly from the SDK, without caching - it may change due to logging out, being kicked and offline.
     */
    fun currentAccountId(): String? =
        runCatching { loginService.loginUser }.getOrNull()?.takeIf { it.isNotBlank() }

    /**
     * Refresh current user profile.
     *
     * Called after successful login; it can also be called once when the settings page is entered (there is a local cache and the overhead is very small).
     */
    fun refreshCurrentUser(onDone: (() -> Unit)? = null) {
        val accountId = currentAccountId()
        if (accountId == null) {
            NIMLog.w(TAG, "refreshCurrentUser skipped: not logged in")
            _currentUser.value = null
            onDone?.invoke()
            return
        }

        // First place a placeholder with only the account, and the interface can immediately display "Logged in + Account"
        if (_currentUser.value?.accountId != accountId) {
            _currentUser.value = CurrentUser(accountId = accountId, nickname = "")
        }

        userService.getUserList(
            listOf(accountId),
            { users ->
                // Data requests may span logging out/switching accounts; old account results are prohibited from overwriting new accounts.
                if (currentAccountId() != accountId) {
                    NIMLog.w(TAG, "ignore stale user profile success: account=$accountId")
                    return@getUserList
                }
                val user = users?.firstOrNull()
                _currentUser.value = user.toCurrentUser(accountId)
                onDone?.invoke()
            },
            { error ->
                // Data requests may span logging out/switching accounts; the new account's placeholder cannot be overwritten even if the old account fails.
                if (currentAccountId() != accountId) {
                    NIMLog.w(TAG, "ignore stale user profile failure: account=$accountId")
                    return@getUserList
                }
                // Failure to pull is not fatal: the account is known and the interface can still display "Logged in"
                NIMLog.e(TAG, "getUserList failed: ${error?.code} ${error?.desc}")
                _currentUser.value = CurrentUser(accountId = accountId, nickname = "")
                onDone?.invoke()
            },
        )
    }

    /** Profile editable fields (aligned with old project EditUserInfoActivity). */
    enum class EditableField {
        SIGNATURE,
        MOBILE,
        EMAIL,
    }

    /**
     * Update the current user profile and refresh the local snapshot.
     *
     * The update interface only passes the field that needs to be modified, and other fields are left null to indicate no modification.
     * Avoid overwriting nicknames, avatars, or other parallel updates.
     */
    fun updateCurrentUser(
        field: EditableField,
        value: String,
        onDone: (Boolean, String?) -> Unit = { _, _ -> },
    ) {
        val accountId = currentAccountId()
        if (accountId == null) {
            onDone(false, "not logged in")
            return
        }
        NIMLog.i(TAG, "updateCurrentUser start account=$accountId field=$field")
        val params = V2NIMUserUpdateParams.V2NIMUserUpdateParamsBuilder.builder()
            .apply {
                when (field) {
                    EditableField.SIGNATURE -> withSign(value)
                    EditableField.MOBILE -> withMobile(value)
                    EditableField.EMAIL -> withEmail(value)
                }
            }
            .build()
        userService.updateSelfUserProfile(
            params,
            {
                _currentUser.value = _currentUser.value
                    ?.takeIf { it.accountId == accountId }
                    ?.let { current ->
                        when (field) {
                            EditableField.SIGNATURE -> current.copy(signature = value)
                            EditableField.MOBILE -> current.copy(mobile = value)
                            EditableField.EMAIL -> current.copy(email = value)
                        }
                    }
                NIMLog.i(TAG, "updateCurrentUser success account=$accountId field=$field")
                // After the SDK is updated successfully, confirm the final data from the local/cloud; the old account results will not overwrite the new account.
                refreshCurrentUser { onDone(true, null) }
            },
            { error ->
                NIMLog.e(TAG, "updateCurrentUser failed account=$accountId field=$field error=${error?.code} ${error?.desc}")
                onDone(false, error?.desc ?: error?.code?.toString())
            },
        )
    }

    /** Clear on logout */
    fun clear() {
        _currentUser.value = null
    }

    private fun V2NIMUser?.toCurrentUser(fallbackAccountId: String): CurrentUser {
        val accountId = this?.accountId?.takeIf { it.isNotBlank() } ?: fallbackAccountId
        return CurrentUser(
            accountId = accountId,
            nickname = this?.name.orEmpty(),
            avatar = this?.avatar.orEmpty(),
            signature = this?.sign.orEmpty(),
            mobile = this?.mobile.orEmpty(),
            email = this?.email.orEmpty(),
        )
    }
}

/**
 * Currently logged in user.
 *
 * @param accountId account id (must exist)
 * @param nickname Nickname, may be empty (the user has not set it)
 * @param avatar avatar URL, may be empty
 * @param signature signature, may be empty
 * @param mobile mobile phone number
 * @param email email
 */
data class CurrentUser(
    val accountId: String,
    val nickname: String = "",
    val avatar: String = "",
    val signature: String = "",
    val mobile: String = "",
    val email: String = "",
) {
    /**
     * The name that is displayed first on the interface.
     *
     * Return the account ID when the nickname is not set - this way you can at least see "which account you are logged in to".
     */
    val displayName: String get() = nickname.ifBlank { accountId }

    /**
     * The first letter of the avatar placeholder (up to two characters).
     *
     * ## Three naming strategies
     *
     * | Input | Result | Description |
     * | --- | --- | --- |
     * | `John Smith` | `JS` | Multiple English words, take the first letters of the first two words |
     * | `Zhang San` | `Zhang San` | Chinese, take the first two characters |
     * | `""` / `"   "` | `?` | No information available |
     *
     * ## Why trim first?
     *
     * The nickname may have leading spaces (entered manually by the user or synced from the address book).
     * Directly using `take(2)` without trim will get two spaces, and the avatar will be blank.
     */
    val initials: String
        get() {
            val source = (nickname.ifBlank { accountId }).trim()
            if (source.isEmpty()) return "?"
            // If the nickname is in English, take the first two initials; otherwise, take the first two characters.
            val words = source.split(Regex("\\s+")).filter { it.isNotEmpty() }
            return if (words.size >= 2 && words[0].first().code < 128) {
                "${words[0].first()}${words[1].first()}".uppercase()
            } else {
                source.take(2).uppercase()
            }
        }
}
