/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.conversation

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMError
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.subscription.V2NIMSubscribeListener
import com.netease.nimlib.sdk.v2.subscription.V2NIMSubscriptionService
import com.netease.nimlib.sdk.v2.subscription.enums.V2NIMUserStatusType
import com.netease.nimlib.sdk.v2.subscription.model.V2NIMUserStatus
import com.netease.nimlib.sdk.v2.subscription.option.V2NIMSubscribeUserStatusOption
import com.netease.nimlib.sdk.v2.subscription.option.V2NIMUnsubscribeUserStatusOption
import com.netease.yunxin.kit.chatcore.log.NIMLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * User online status.
 *
 * ## Responsibilities
 *
 * 1. Subscribe to the online status of a specified account (batch, overlay)
 * 2. Cache the current online account collection
 * 3. Push changes to UI through [onlineAccounts]
 *
 * ## Why is it a global singleton?
 *
 * The same person may appear in the conversation list, address book, chat header, and friend card at the same time.
 * If it is an instance, if a cache is stored in each place, "the list will show online and the chat page will show offline."
 * The old project `OnlineStatusManager` is also globally static and remains consistent here.
 *
 * ## Why use `StateFlow` instead of "callback + manual refresh"
 *
 * Old projects must manually `updateLiveData.setValue(...)` to trigger a UI refresh every time they subscribe.
 * (Written once each in `ConversationViewModel` / `ContactViewModel`).
 * If that kind of writing is missed once, it will appear as "subscribed but not refreshed".
 * In Compose, `StateFlow` naturally drives reorganization, and the caller only needs to subscribe and does not need to worry about refreshing.
 *
 * ## Online judgment (aligned with old projects one by one)
 *
 * ```
 * Online = statusType == LOGIN or serverExtension.online array is not empty
 * OFFLINE = statusType == LOGOUT or statusType == DISCONNECT
 * ```
 *
 * **Why `serverExtension.online` is also considered online**:
 * When logging in from multiple terminals, if one terminal logs out but the other terminal is still online, `LOGOUT` will be pushed over.
 * But the server will bring the ones that are still online in `serverExtension.online`.
 * Just looking at `statusType` will misjudge "mobile online, computer logged out" as offline.
 */
object OnlineStatusService {

    /** Subscription validity: 30 days.Consistent with the old project `SUBSCRIBE_INTERVAL` */
    private const val SUBSCRIBE_DURATION_SECONDS = 60L * 60 * 24 * 30

    /**
     * Maximum number of single subscriptions.
     *
     * SDK `V2NIMSubscribeUserStatusOption` clearly requires that "a single quantity shall not exceed 100".
     * If exceeded, parameter error will be returned directly.So the caller can pass as much as he wants, here we are responsible for batching.
     */
    private const val BATCH_SIZE = 100

    /** The field in `serverExtension` indicating "which other terminals are online" */
    private const val KEY_ONLINE_CLIENTS = "online"

    private val _onlineAccounts = MutableStateFlow<Set<String>>(emptySet())

    /**
     * A collection of currently online accounts.
     *
     * **Unsubscribed accounts are not in the collection** - that is to say, `contains` returns false and represents
     * "Offline" and "Unsubscribed" are consistent with the behavior of the old project `isOnlineSubscribe`.
     *
     * There is no "three states (online/offline/unknown)": the old project does not have it either.
     * Adding an "unknown" state without authorization will make the UI need one more rendering branch.
     * The server can only have views after the subscription is successfully pushed back, and the benefits are not worth the complexity.
     */
    val onlineAccounts: StateFlow<Set<String>> = _onlineAccounts.asStateFlow()

    private val service: V2NIMSubscriptionService
        get() = NIMClient.getService(V2NIMSubscriptionService::class.java)

    @Volatile
    private var listenerAttached = false

    /** Accounts that have successfully initiated subscriptions (used for deduplication to avoid repeated subscriptions for the same batch) */
    private val subscribed: MutableSet<String> = mutableSetOf()

    /**
     * Status change monitoring.
     *
     * Use `lazy` to create only one instance - `addSubscribeListener` in the SDK is a list inside,
     * Repeated new will accumulate multiple identical callbacks, causing a change to be processed N times.
     */
    private val listener: V2NIMSubscribeListener by lazy {
        object : V2NIMSubscribeListener {
            override fun onUserStatusChanged(userStatusList: List<V2NIMUserStatus>?) {
                if (userStatusList.isNullOrEmpty()) return

                val next = _onlineAccounts.value.toMutableSet()
                userStatusList.forEach { status ->
                    val accountId = status?.accountId ?: return@forEach
                    val type = status.statusType
                    val login =
                        type == V2NIMUserStatusType.V2NIM_USER_STATUS_TYPE_LOGIN.value
                    val offline =
                        type == V2NIMUserStatusType.V2NIM_USER_STATUS_TYPE_LOGOUT.value ||
                            type == V2NIMUserStatusType.V2NIM_USER_STATUS_TYPE_DISCONNECT.value
                    // Key: In a multi-end scenario, even if the local logout/disconnection is received,
                    // serverExtension.online may still indicate that another client is online
                    val hasOtherOnlineClients = hasOnlineClients(status.serverExtension)

                    when {
                        login || hasOtherOnlineClients -> next.add(accountId)
                        offline -> next.remove(accountId)
                        else -> Unit
                    }
                    NIMLog.d(
                        TAG,
                        "onUserStatusChanged account=$accountId type=$type " +
                            "otherClients=$hasOtherOnlineClients online=${next.contains(accountId)}",
                    )
                }

                if (next != _onlineAccounts.value) {
                    _onlineAccounts.value = next
                }
            }
        }
    }

    /**
     * Subscription account's online status.
     *
     * ## Override semantics (important)
     *
     * The SDK's subscription is **overwriting**: each call replaces the previous subset with a new list.
     * So **don't** use it as "incremental addition".
     *
     * Impact: If two pages subscribe to different people, the one who subscribes later will crowd out the one who subscribes first.
     * Therefore, each page should subscribe to "all the accounts it wants to display".
     * This is not a problem for the current four pages:
     * - Session list subscription for all P2P
     * - Subscribe to all friends in the address book
     * - A single account subscribed to the chat page/business card page is usually already in the above two batches
     *
     * If there is a conflict scenario in the future where "the list only subscribes to visible items and the chat page subscribes to the peer",
     * It needs to be changed to "maintain a desired collection and cover it in full every time", and then change it later.
     *
     * @param accountIds target account.Empty list is returned directly
     */
    fun subscribe(accountIds: Collection<String>) {
        val targets = accountIds.filter { it.isNotBlank() }.distinct()
        if (targets.isEmpty()) return

        ensureListener()

        // Deduplication: Skip successful subscriptions to avoid unnecessary network requests.
        // Note that this does not affect override semantics - the actual override is determined by each SDK call,
        // Here we just omit "sending the exact same batch again".
        val pending = targets.filter { it !in subscribed }
        if (pending.isEmpty()) return

        pending.chunked(BATCH_SIZE).forEach { batch ->
            subscribeBatch(batch)
        }
    }

    private fun subscribeBatch(batch: List<String>) {
        // immediateSync = true: The server immediately pushes back the current status after subscribing.
        //
        // Without it, the UI would have to wait for the other party's "status to change" to know whether it is online or not.
        // The performance is "The page you just entered is all offline, and it will light up after a while."
        // The old project also passed true.
        val option = V2NIMSubscribeUserStatusOption(
            batch,
            SUBSCRIBE_DURATION_SECONDS,
            true,
        )
        service.subscribeUserStatus(
            option,
            V2NIMSuccessCallback { failed ->
                // The callback parameter is "failed account list", not successful.
                // In the old project, the judgment here was wrong ("fail account" was printed if the data was not empty).
                // But it only affects logs and does not affect functions.Write the SDK comments correctly here.
                val failedIds = failed.orEmpty()
                subscribed.addAll(batch.filter { it !in failedIds })
                if (failedIds.isNotEmpty()) {
                    NIMLog.w(TAG, "subscribe partial failed: $failedIds")
                }
            },
            V2NIMFailureCallback { error: V2NIMError? ->
                // If the subscription fails, there will be no retry or prompt.
                // Consistent with the old project: online status is secondary information, failure will be displayed as offline at most.
                // Playing Toast should not disturb the user.
                NIMLog.w(TAG, "subscribe failed: ${error?.code} ${error?.desc}, batch=$batch")
            },
        )
    }

    /**
     * Unsubscribe.
     *
     * Only used in scenarios where it is clear that "these people will no longer be needed in the future" (such as cleaning before logging out).
     * Normal page exit is **not required** to cancel the subscription - the subscription is valid for 30 days,
     * Repeated subscription/cancellation increases network overhead.
     */
    fun unsubscribe(accountIds: Collection<String>) {
        val targets = accountIds.filter { it.isNotBlank() }.distinct()
        if (targets.isEmpty()) return

        targets.forEach { subscribed.remove(it) }

        val next = _onlineAccounts.value.toMutableSet()
        targets.forEach { next.remove(it) }
        if (next != _onlineAccounts.value) {
            _onlineAccounts.value = next
        }

        service.unsubscribeUserStatus(
            V2NIMUnsubscribeUserStatusOption(targets),
            V2NIMSuccessCallback { failed ->
                if (!failed.isNullOrEmpty()) {
                    NIMLog.w(TAG, "unsubscribe partial failed: $failed")
                }
            },
            V2NIMFailureCallback { error: V2NIMError? ->
                NIMLog.w(TAG, "unsubscribe failed: ${error?.code} ${error?.desc}")
            },
        )
    }

    /** Is it online?Unsubscribed accounts return false (consistent with the old project `isOnlineSubscribe`). */
    fun isOnline(accountId: String): Boolean = _onlineAccounts.value.contains(accountId)

    /**
     * Clean up on logout.
     *
     * If you don't do this, the online status of the previous person will still remain in the cache after logging in with another account.
     * The performance is "Obviously the number has been changed, but there are still some people online in the list."
     */
    fun reset() {
        if (listenerAttached) {
            runCatching { service.removeSubscribeListener(listener) }
            listenerAttached = false
        }
        subscribed.clear()
        _onlineAccounts.value = emptySet()
    }

    private fun ensureListener() {
        if (listenerAttached) return
        runCatching { service.addSubscribeListener(listener) }
            .onSuccess { listenerAttached = true }
            .onFailure { NIMLog.w(TAG, "addSubscribeListener failed: ${it.message}") }
    }

    /**
     * Are there any other online terminals in `serverExtension`?
     *
     * The structure issued by the server: `{"online":[...]}`.
     * If the parsing fails, false will be returned - **not thrown**: this is a supplementary judgment,
     * If the format is abnormal, just return to the judgment of "just look at statusType".
     */
    private fun hasOnlineClients(serverExtension: String?): Boolean {
        if (serverExtension.isNullOrEmpty()) return false
        return runCatching {
            val array = JSONObject(serverExtension).optJSONArray(KEY_ONLINE_CLIENTS)
            array != null && array.length() > 0
        }.getOrElse {
            NIMLog.w(TAG, "parse serverExtension failed: ${it.message}")
            false
        }
    }

    private const val TAG = "OnlineStatus"
}
