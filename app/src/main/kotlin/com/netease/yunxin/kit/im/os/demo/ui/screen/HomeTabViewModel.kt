package com.netease.yunxin.kit.im.os.demo.ui.screen

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Home root tab state.
 *
 * When the Home route enters the secondary page, it remains in the return stack, so Tab selection cannot be relied on.
 * The remember state of Composable; must be retained by the ViewModelStore following the Home route,
 * When returning, restore the tab where the user left it.
 */
class HomeTabViewModel : ViewModel() {
    private val _selectedTab = MutableStateFlow(0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    fun select(tab: Int) {
        if (tab in 0..2) {
            _selectedTab.value = tab
        }
    }
}
