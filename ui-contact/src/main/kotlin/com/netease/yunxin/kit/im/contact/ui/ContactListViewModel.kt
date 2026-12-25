/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.netease.yunxin.kit.chatcore.sdk.LoginState
import com.netease.yunxin.kit.chatcore.sdk.NIMLoginService
import com.netease.yunxin.kit.im.contact.data.ContactDataSource
import com.netease.yunxin.kit.im.contact.data.ContactEvent
import com.netease.yunxin.kit.im.contact.data.ContactException
import com.netease.yunxin.kit.im.contact.data.ContactRefreshBus
import com.netease.yunxin.kit.im.contact.model.ContactGrouping
import com.netease.yunxin.kit.im.contact.model.ContactItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.netease.yunxin.kit.chatcore.conversation.OnlineStatusService

/*Address book page status*/
sealed interface ContactListState {
    /*Loading for the first time*/
    data object Loading : ContactListState

    /*Have friends*/
    data class Content(
        val sections: List<ContactSection>,
        /*Actual grouping letters, used to highlight/hide invalid items in the right index bar*/
        val availableInitials: Set<Char>,
    ) : ContactListState

    /*Loaded successfully but no friends*/
    data object Empty : ContactListState

    /** initial loadfailure */
    data class Error(val code: Int, val message: String?) : ContactListState
}

/**
 * A letter group.
 *
 * @param initial grouping letter (A–Z or #)
 * @param contacts This group of friends has been sorted
 */
data class ContactSection(
    val initial: Char,
    val contacts: List<ContactItem>,
)

/**
 * Address book homepage ViewModel.
 *
 * ## Refresh strategy
 *
 * There are usually only a few dozen items in the friend list and there is no paging, so just pull the full list again.
 * No incremental merging is done (incremental is needed only if the session list is paginated and changes frequently).
 *
 * Timing to trigger re-pull:
 * 1. First time entry
 * 2. Receive friend addition, deletion, modification/friend application events
 */
class ContactListViewModel(
    private val dataSource: ContactDataSource = ContactDataSource(),
) : ViewModel() {

    private val _state = MutableStateFlow<ContactListState>(ContactListState.Loading)
    val state: StateFlow<ContactListState> = _state.asStateFlow()

    /**
 * Collection of online accounts. UI subscribes to it to render the green dot.
     *
 * `StateFlow` that directly exposes the data layer: the online state is global,
 * The four pages must see the same copy, and you cannot save a copy of each.
     */
    val onlineAccounts: StateFlow<Set<String>> get() = OnlineStatusService.onlineAccounts

    /*The verification message is not read (the corner mark on the quick entry)*/
    private val _verifyUnread = MutableStateFlow(0)
    val verifyUnread: StateFlow<Int> = _verifyUnread.asStateFlow()

    /*Whether it has been successfully loaded once, used to distinguish "first failure" and "refresh failure"*/
    private var hasLoadedOnce = false

    private var loadJob: Job? = null
    private var verificationJob: Job? = null

    init {
        dataSource.observeChanges()
        observeLoginState()
        observeEvents()
        refresh()
        refreshVerificationUnread()
    }

    /*Clear the page status when the account is logged out to prevent the reused ViewModel from continuing to display friends of the old account.*/
    private fun observeLoginState() {
        var loggedInAccount: String? = null
        viewModelScope.launch {
            NIMLoginService.state.collect { state ->
                if (state is LoginState.LoggedIn) {
                    if (loggedInAccount != state.account) {
                        loggedInAccount = state.account
                        refresh()
                        refreshVerificationUnread()
                    }
                    return@collect
                }
                loggedInAccount = null
                loadJob?.cancel()
                verificationJob?.cancel()
                hasLoadedOnce = false
                _state.value = ContactListState.Loading
                _verifyUnread.value = 0
            }
        }
    }

    /*Manual refresh (pull down to refresh/retry button)*/
    fun refresh() {
        loadJob?.cancel()
        val accountAtStart = com.netease.yunxin.kit.chatcore.sdk.NIMUserService.currentAccountId().orEmpty()
        loadJob = viewModelScope.launch {
            val blockedIds = dataSource.loadBlockedAccountIds()
            if (accountAtStart != com.netease.yunxin.kit.chatcore.sdk.NIMUserService.currentAccountId().orEmpty()) return@launch
            val result = dataSource.loadFriends().map { items ->
                // Align old projects ContactRepo.getContactList: The friend list excludes blacklist members.
                // The display will be removed after being blocked, and the display will be restored after being unblocked.
                items.filterNot { it.accountId in blockedIds }
            }
            if (accountAtStart != com.netease.yunxin.kit.chatcore.sdk.NIMUserService.currentAccountId().orEmpty()) return@launch

            result.fold(
                onSuccess = { items ->
                    if (accountAtStart != com.netease.yunxin.kit.chatcore.sdk.NIMUserService.currentAccountId().orEmpty()) return@fold
                    hasLoadedOnce = true
                    _state.value = buildState(items)
                    // Align the old project `ContactViewModel.subscribeContactStatus()`:
                    // Subscribe in batches after the friend list is ready, not row by row.
                    subscribeOnlineStatus(items)
                },
                onFailure = { e ->
                    // Refresh fails when data already exists → Keep the old list and do not turn the list the user is viewing into an error page
                    if (hasLoadedOnce) return@fold
                    val code = (e as? ContactException)?.code ?: -1
                    _state.value = ContactListState.Error(code, e.message)
                },
            )
        }
    }

    /**
 * Friend change → Silent replay.
     *
 * Keep the current list in case of failure: addition, deletion and modification of friends is just a "incidental refresh".
 * What the user is watching should not be cleared due to a network jitter.
     */
    private fun observeEvents() {
        viewModelScope.launch {
            dataSource.events.collect { event ->
                when (event) {
                    ContactEvent.Changed -> {
                        refreshVerificationUnread()
                        refresh()
                    }
                }
            }
        }
        viewModelScope.launch {
            ContactRefreshBus.events.collect {
                refresh()
            }
        }
    }

    fun refreshVerificationUnread() {
        verificationJob?.cancel()
        val accountAtStart = com.netease.yunxin.kit.chatcore.sdk.NIMUserService.currentAccountId().orEmpty()
        verificationJob = viewModelScope.launch {
            val unread = dataSource.loadVerificationUnreadCount()
            if (accountAtStart == com.netease.yunxin.kit.chatcore.sdk.NIMUserService.currentAccountId().orEmpty()) {
                unread?.let { _verifyUnread.value = it }
            }
        }
    }

    /*Convert friend list to interface status*/
    private fun buildState(items: List<ContactItem>): ContactListState {
        if (items.isEmpty()) return ContactListState.Empty

        val sections = ContactGrouping.group(items).map { (initial, contacts) ->
            ContactSection(initial, contacts)
        }
        return ContactListState.Content(
            sections = sections,
            availableInitials = sections.map { it.initial }.toSet(),
        )
    }

    /**
 * Subscribe to the online status of all your friends.
     *
 * The address book is full of friends (no strangers), so just subscribe in batches.
 * `OnlineStatusService` will batch batches of 100 internally, so there is no need to worry about the quantity here.
     */
    private fun subscribeOnlineStatus(items: List<ContactItem>) {
        val accounts = items.mapNotNull { it.accountId.takeIf { id -> id.isNotBlank() } }
        if (accounts.isEmpty()) return
        OnlineStatusService.subscribe(accounts)
    }

    /*The verification message processing page actively writes back unread messages after agreeing/rejecting.*/
    fun setVerifyUnread(count: Int) {
        _verifyUnread.value = count.coerceAtLeast(0)
    }

    override fun onCleared() {
        dataSource.release()
        super.onCleared()
    }
}
