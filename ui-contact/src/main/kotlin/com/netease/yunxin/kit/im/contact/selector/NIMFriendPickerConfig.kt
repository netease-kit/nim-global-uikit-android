package com.netease.yunxin.kit.im.contact.selector

/** Bottom action style for [NIMFriendPicker]. */
enum class NIMFriendPickerActionStyle {
    TopBar,
    BottomBar,
}

/** Public configuration for the friend-only picker. */
data class NIMFriendPickerConfig(
    val maxSelectCount: Int,
    val excludedAccountIds: Set<String> = emptySet(),
    val title: String = "",
    val confirmText: String = "",
    val actionStyle: NIMFriendPickerActionStyle = NIMFriendPickerActionStyle.TopBar,
) {
    init {
        require(maxSelectCount > 0) { "maxSelectCount must be greater than zero" }
    }
}

/**
 * Preset used by the group-create entry.
 *
 * Title and confirm text stay empty so [NIMFriendPicker] resolves them from
 * localized resources (`friend_picker_default_title` / `member_picker_done`).
 * Hardcoding English here would bypass the five-language resources.
 */
object NIMFriendPickerPresets {
    val groupCreate = NIMFriendPickerConfig(
        maxSelectCount = 200,
        actionStyle = NIMFriendPickerActionStyle.BottomBar,
    )
}
