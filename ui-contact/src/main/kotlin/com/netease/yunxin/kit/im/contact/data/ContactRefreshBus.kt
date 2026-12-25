package com.netease.yunxin.kit.im.contact.data

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Contact list refresh notification bus.
 *
 * The old project broadcast block-list and friend changes to
 * `ContactViewModel` through the global `ContactListener` in `ContactRepo`; after the new project split into multiple DataSources, listener instances are not shared, so after a page successfully blocks a user
 * it must send an additional refresh notification to avoid showing a stale friend list when navigating back to the contacts.
 */
internal object ContactRefreshBus {
    private val _events = MutableSharedFlow<Unit>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events: SharedFlow<Unit> = _events.asSharedFlow()

    fun notifyChanged() {
        _events.tryEmit(Unit)
    }
}
