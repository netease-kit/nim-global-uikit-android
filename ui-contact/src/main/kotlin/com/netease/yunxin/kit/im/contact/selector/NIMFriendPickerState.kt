package com.netease.yunxin.kit.im.contact.selector

import com.netease.yunxin.kit.im.contact.model.ContactItem

/** UI state for the friend-only picker. */
sealed interface NIMFriendPickerState {
    data object Loading : NIMFriendPickerState
    data class Error(val message: String?) : NIMFriendPickerState
    data class Content(
        val sections: List<MemberPickerSection>,
        val selected: List<ContactItem>,
        val query: String = "",
        val totalFriends: Int = 0,
    ) : NIMFriendPickerState {
        val searching: Boolean get() = query.isNotEmpty()
        val showEmpty: Boolean get() = searching && sections.isEmpty()
        val canConfirm: Boolean get() = selected.isNotEmpty()
    }
}
