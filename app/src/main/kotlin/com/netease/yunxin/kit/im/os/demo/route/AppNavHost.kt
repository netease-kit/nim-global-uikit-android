/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.route

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Alignment
import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import android.graphics.Color as AndroidColor
import android.widget.Toast
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.conversation.enums.V2NIMConversationType
import com.netease.nimlib.sdk.v2.team.V2NIMTeamService
import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamType
import com.netease.yunxin.kit.im.contact.model.TeamItem
import com.netease.nimlib.sdk.v2.utils.V2NIMConversationIdUtil
import com.netease.yunxin.kit.chatcore.message.Content
import com.netease.yunxin.kit.im.chat.ui.ChatScreen
import com.netease.yunxin.kit.im.chat.ui.forward.ForwardDetailScreen
import com.netease.yunxin.kit.im.chat.ui.search.MessageSearchScreen
import com.netease.yunxin.kit.chatcore.message.MessageSearchType
import com.netease.yunxin.kit.im.chat.ui.teammember.TeamMemberListScreen
import com.netease.yunxin.kit.im.chat.ui.teammember.TeamMemberSelectScreen
import com.netease.yunxin.kit.im.chat.ui.teammember.TeamInviteInfo
import com.netease.yunxin.kit.im.chat.ui.teamsetting.TeamManagerListScreen
import com.netease.yunxin.kit.im.chat.ui.teamsetting.TeamSettingScreen
import com.netease.yunxin.kit.im.contact.ui.ContactSearchScreen
import com.netease.yunxin.kit.im.contact.ui.TeamListScreen
import com.netease.yunxin.kit.im.contact.ui.BlockListScreen
import com.netease.yunxin.kit.im.contact.ui.GroupCreateScreen
import com.netease.yunxin.kit.im.contact.verify.VerificationMessagesScreen
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.conversation.ui.component.LocalFullScreenOverlay
import com.netease.yunxin.kit.im.conversation.ui.component.NIMFullScreenOverlayHost
import com.netease.yunxin.kit.call.p2p.model.NECallType
import com.netease.yunxin.nertc.ui.CallKitUI
import com.netease.yunxin.nertc.ui.base.CallParam
import com.netease.yunxin.kit.im.os.demo.ui.screen.AppearanceScreen
import com.netease.yunxin.kit.im.os.demo.ui.screen.HomeScaffold
import com.netease.yunxin.kit.im.os.demo.ui.screen.LanguageScreen
import com.netease.yunxin.kit.im.os.demo.ui.screen.ProfileScreen
import com.netease.yunxin.kit.im.os.demo.ui.screen.ProfileEditScreen
import kotlinx.serialization.json.Json
import kotlinx.coroutines.launch
import com.netease.yunxin.kit.im.chat.ui.teamsetting.TeamSettingDataSource
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import java.util.concurrent.atomic.AtomicLong
import com.netease.yunxin.kit.im.contact.selector.MemberPickerConfig
import com.netease.yunxin.kit.im.contact.selector.MemberPickerScreen
import com.netease.yunxin.kit.im.contact.selector.NIMFriendPicker
import com.netease.yunxin.kit.im.contact.selector.NIMFriendPickerConfig
import com.netease.yunxin.kit.im.contact.selector.NIMFriendPickerPresets
import com.netease.yunxin.kit.im.contact.search.GroupCardScreen
import com.netease.yunxin.kit.im.contact.search.IdSearchKind
import com.netease.yunxin.kit.im.contact.search.IdSearchScreen
import com.netease.yunxin.kit.im.contact.search.UserCardRemarkScreen
import com.netease.yunxin.kit.im.contact.search.UserCardScreen
import androidx.compose.ui.platform.LocalContext
import com.netease.yunxin.kit.chatcore.sdk.NIMUserService
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.os.demo.R as DemoR
import com.netease.yunxin.kit.im.contact.selector.multi.MultiPickerConfig
import com.netease.yunxin.kit.im.contact.selector.multi.MultiPickerContent
import com.netease.yunxin.kit.im.contact.selector.multi.RecentForwardStore
import android.content.Context
import com.netease.yunxin.kit.im.chat.ui.RawForwardSelection
import com.netease.yunxin.kit.im.chat.ui.mark.MarkedListScreen
import com.netease.yunxin.kit.im.chat.ui.readstate.ReadStateScreen

/**
 * Take out the group id from the session id and use "More" in the upper right corner to enter the group settings.
 *
 * The session id is the SDK real format `{account}|{type}|{targetId}`, e.g.
 * `332103880306944|2|63120069516`: The first paragraph is the current account, and the third paragraph is the targetId.
 *
 * ## Why use SDK tools instead of splitting yourself?
 *
 * There were two errors in the previous handwriting parsing:
 * - Take `parts[0]` (account) as the group id → what you get is not the group id;
 * - Use `parts[1] == "3"` to determine group chat → miss ordinary groups (TEAM=2, no response when clicking "More" on the real machine).
 *
 * Type determination and targetId extraction are all handed over to the SDK official tool, and the old project
 * `ConversationIdUtils` is consistent, no more guessing about format and type values.
 *
 * The group id is only returned for group chat (TEAM=2 / SUPER_TEAM=3); null is returned for single chat/parsing failure.
 */
private fun String.teamIdFromConversationId(): String? = runCatching {
    val type = V2NIMConversationIdUtil.conversationType(this)
    if (type != V2NIMConversationType.V2NIM_CONVERSATION_TYPE_TEAM &&
        type != V2NIMConversationType.V2NIM_CONVERSATION_TYPE_SUPER_TEAM
    ) {
        return@runCatching null
    }
    V2NIMConversationIdUtil.conversationTargetId(this).takeIf { it.isNotBlank() }
}.getOrNull()

/*The self-increasing sequence number used to generate requestKey (to avoid duplication within the same millisecond).*/
private val requestSeq = AtomicLong(0)

/*ForwardPicker's saveable saver: an empty string means it is not open.*/
private val forwardPickerSaver = androidx.compose.runtime.saveable.Saver<
    NIMRoute.ForwardPicker?,
    String,
    >(
    save = { route ->
        route?.let { Json.encodeToString(NIMRoute.ForwardPicker.serializer(), it) } ?: ""
    },
    restore = { text ->
        if (text.isBlank()) {
            null
        } else {
            runCatching { Json.decodeFromString(NIMRoute.ForwardPicker.serializer(), text) }.getOrNull()
        }
    },
)

/**
 * How to save the return stack: Serialize `NIMRoute` into a list of strings.
 *
 * With it, the return stack can be restored after rotating the screen/changing languages ​​resulting in Activity reconstruction/process reconstruction.
 */
private val NIMRouteListSaver = listSaver<SnapshotStateList<NIMRoute>, String>(
    save = { stack -> stack.map { route -> Json.encodeToString(NIMRoute.serializer(), route) } },
    restore = { saved ->
        saved.map { Json.decodeFromString(NIMRoute.serializer(), it) }.toMutableStateList()
    },
)

/**
 * Apply navigation assembly (Option B: Minimalist self-managed navigation).
 *
 * The return stack is a `SnapshotStateList`, navigation = add, return = removeLast.
 * Does not rely on any navigation library - the number of routes at this stage is small and the navigation library is unnecessary.
 *
 * **Changes to the future plan**:
 * - Change Navigation 3 → Replace `when` with `NavDisplay` + `entryProvider` (1 file)
 * - Change Navigation 2 → Change to `NavHost` + `composable<NIMRoute.X>` (1 file)
 *
 * The entry signatures and callbacks of UI modules are unchanged since they only expose Composables with callbacks.
 */
@Composable
fun AppNavHost(
    onLogout: () -> Unit = {},
) {
    val context = LocalContext.current
    val backStack: SnapshotStateList<NIMRoute> = rememberSaveable(
        saver = NIMRouteListSaver,
    ) { mutableListOf<NIMRoute>(NIMRoute.Home).toMutableStateList() }

    fun push(route: NIMRoute) = backStack.add(route)
    fun pop() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    /**
 * Replace the top of the stack with the new route (close the current page and enter a new page).
     *
 * User 2026-12-23: When jumping from the search page/group business card page to the chat page, close the previous search page or business card page,
 * Avoid triggering automatic jump (infinite loop) again when returning to the previous page.
     *
 * At the same time, pop up the "search page/group business card page" next to the top of the stack (such as "search page → business card page → chat page"
 * This link, both intermediate pages are closed), return directly to the page before entering the search.
     */
    fun replaceTop(route: NIMRoute) {
        if (backStack.isEmpty()) {
            backStack.add(route)
            return
        }
        // Pop up the search page/group business card page next to the top of the stack (the Home page at the bottom of the stack is reserved).
        while (backStack.size > 1 &&
            (backStack.last() is NIMRoute.SearchGroup ||
                backStack.last() is NIMRoute.SearchUser ||
                backStack.last() is NIMRoute.GroupCard)
        ) {
            backStack.removeAt(backStack.lastIndex)
        }
        backStack.add(route)
    }

    fun popToHome(stack: SnapshotStateList<NIMRoute>) {
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    // The forwarding target selector is not the main navigation page: it is overlaid on the current page as a separate full-screen Dialog.
    // The underlying chat page continues to render (cannot enter backStack, otherwise the routing when branch will be empty → the chat page will become a whiteboard).
    // The state is placed on the navigation layer and supports saving: the pop-up window will remain consistent with the requestKey after rotation/reconstruction.
    var forwardPickerRoute by rememberSaveable(stateSaver = forwardPickerSaver) {
        mutableStateOf<NIMRoute.ForwardPicker?>(null)
    }

    /**
     * requestresultcallbacktable。
     *
 * ## Why is it needed?
     *
 * Pages such as the personnel selector must return the results to the initiator, but this navigation only has push/pop.
 * The table of `requestKey -> callback` is used here, which is equivalent to that of the old project.
     * `startActivityForResult` + `requestCode`。
     *
 * ## life cycle
     *
 * - The initiator registers before pushing;
 * - When the selector is completed, press key to take it out and call it, **remove immediately after calling** (one-time);
 * - When the user returns directly (unconfirmed), the callback is not called, but is also removed.
     *   otherwisethe table would keep growing。
     *
 * Use `remember` instead of `rememberSaveable`: the callback is a lambda and not serializable.
 * Loss is **acceptable** after the process is rebuilt - although the page stack is restored at that time, the initiator's closure is gone.
 * Leaving an empty shell callback instead triggers incorrect behavior.
     */
    // The callback parameter is changed from `List<String>` to `PickerResult`:
    // The forward selector has an additional "PS", while the friend selector only requires a list of ids.
    // Use a unified result type to avoid maintaining two sets of callback tables for two selectors.
    val resultCallbacks = remember { mutableMapOf<String, (PickerResult) -> Unit>() }
    val pickerLastNames = remember { mutableMapOf<String, List<String>>() }
    var verificationRefresh by remember { mutableStateOf<(() -> Unit)?>(null) }
    val inviteScope = rememberCoroutineScope()
    val teamSettingDataSource = remember { TeamSettingDataSource() }

    /*Generate a unique requestKey to avoid concurrent requests from overwriting each other.*/
    fun newRequestKey(): String =
        "pick_" + System.currentTimeMillis() + "_" + requestSeq.incrementAndGet()

    /**
 * Launch a "Request Results" page, and the results include a postscript.
     *
 * Use this for forwarding scenarios: PS comes from the input box at the bottom of the selector (Design Draft `341:1943`).
     */
    fun pushForResultWithPostscript(
        route: NIMRoute,
        onResult: (PickerResult) -> Unit,
    ) {
        when (route) {
            is NIMRoute.ForwardPicker -> {
                // The forwarding selector is hosted by Dialog and does not push the stack or replace the current page.
                resultCallbacks[route.requestKey] = onResult
                forwardPickerRoute = route
            }
            is NIMRoute.MemberPicker -> {
                resultCallbacks[route.requestKey] = onResult
                push(route)
            }
            is NIMRoute.TeamMemberSelect -> {
                resultCallbacks[route.requestKey] = onResult
                push(route)
            }
            else -> error("pushForResult requires a route with requestKey")
        }
    }

    /*Launch a page to "return results" (only the id list is required).*/
    fun pushForResult(route: NIMRoute, onResult: (List<String>) -> Unit) {
        pushForResultWithPostscript(route) { result -> onResult(result.ids) }
    }

    /**
 * Selector completion: callback + remove + return.
     *
 * The commission method is not written in the branch to ensure that "the callback is only called once"——
 * Writing directly in a branch is prone to rapid double-click repeated callbacks.
     */
    fun finishWithResult(requestKey: String, result: PickerResult) {
        // Remove the selector first, then execute the callback. The callback may push the receiving page; if the callback is called first and then pops,
        // Pop will accidentally delete the page just pushed, which will appear as "the group creation page is not entered after the selection is completed".
        val callback = resultCallbacks.remove(requestKey)
        val selectedNames = pickerLastNames.remove(requestKey).orEmpty()
        pop()
        // The callback closure of GroupCreate needs to read the same selection result through pickerLastNames.
        if (selectedNames.isNotEmpty()) pickerLastNames[requestKey] = selectedNames
        try {
            callback?.invoke(result)
        } finally {
            pickerLastNames.remove(requestKey)
        }
    }

    /*The user gives up the choice: only clear the registration, no callback.*/
    fun cancelResult(requestKey: String) {
        resultCallbacks.remove(requestKey)
        pickerLastNames.remove(requestKey)
    }

    // ⚠️ The status bar avoidance is placed in the **navigation layer for unified processing** instead of adding it to each page.
    // HomeScaffold was added before, but the two secondary pages were not added, causing the return button to overlap with the status bar.
    // If placed here, any new pages (including the business pages of P3~P7) will be automatically avoided and will not be repeated.
    //
    // ⚠️ Add a "full-screen floating host" to the outer layer: it **does not do any inset avoidance**,
    // Therefore, long pressing the mask can cover the status bar and bottom TabBar (explicitly requested by the user).
    // The page delivers the floating layer here for drawing through `LocalFullScreenOverlay`.
    // ⚠️ **System return key must take over**.
    //
    // This was not dealt with at all before: pressing the return key from the secondary page (appearance/language) will directly **exit the App**.
    // Instead of returning to the homepage. This is the most basic navigation process, which was missed before.
    //
    // logic:
    // - There is also the previous page in the stack → consumption event, pop one layer
    // - Already on the homepage (only 1 item left in the stack) → Do not consume, leave it to the system (exit the App)
    BackHandler(enabled = backStack.size > 1) {
        pop()
    }

    // The forwarding selector is an independent full-screen Dialog: the underlying chat page continues to be rendered on the current navigation page.
    // Not in Dialog's layout tree, the keyboard only moves the bottom pop-up layer in Dialog up, and the chat page header bar does not move.
    val route = backStack.last()
    // Each route still on the back stack retains its own ViewModelStore.
    // When the page is switched to the second-level page, Home is still in the stack, so the session list VM and SDK monitoring continue to survive;
    // Only clear when the route is actually removed from the backStack, avoiding reinitialization and full page query when returning.
    // The default factory must get the Application from the host, otherwise the AndroidViewModel cannot be constructed.
    val routeViewModelOwners = remember { mutableMapOf<String, RouteViewModelStoreOwner>() }
    val activeRouteKeys = backStack.map { it.stateKey }
    val routeViewModelOwner = routeViewModelOwners.getOrPut(route.stateKey) {
        RouteViewModelStoreOwner(application = context.applicationContext as Application)
    }
    DisposableEffect(activeRouteKeys) {
        routeViewModelOwners.keys
            .filterNot { it in activeRouteKeys }
            .toList()
            .forEach { key -> routeViewModelOwners.remove(key)?.clear() }
        onDispose { }
    }
    DisposableEffect(Unit) {
        onDispose {
            routeViewModelOwners.values.forEach(RouteViewModelStoreOwner::clear)
            routeViewModelOwners.clear()
        }
    }
    NIMFullScreenOverlayHost {
        // ⚠️ The navigation layer uniformly avoids the status bar; the forwarding selector is not combined here and is presented by an independent Dialog host.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NIMTheme.colors.surface)
                .statusBarsPadding(),
        ) {
            CompositionLocalProvider(LocalViewModelStoreOwner provides routeViewModelOwner) {
                RouteContent(
                    route = route,
                    onPush = ::push,
                    onReplace = ::replaceTop,
                    onLogout = onLogout,
                    onPop = ::pop,
                    onPopToHome = { popToHome(backStack) },
                    onFinishWithResult = ::finishWithResult,
                    onCancelResult = ::cancelResult,
                    pickerLastNames = pickerLastNames,
                    onPushForResult = { pickerRoute: NIMRoute, onResult ->
                        pushForResult(pickerRoute, onResult)
                    },
                    onPushForResultWithPostscript = { pickerRoute: NIMRoute, onResult ->
                        pushForResultWithPostscript(pickerRoute, onResult)
                    },
                    onPickMembers = { inviteInfo, accountIds, onInviteFinished ->
                        inviteScope.launch {
                            val result = teamSettingDataSource.inviteMembers(
                                teamId = inviteInfo.teamId,
                                teamType = inviteInfo.teamType,
                                accountIds = accountIds,
                            )
                            if (result.isSuccess) onInviteFinished()
                            val message = context.getString(
                                if (result.isSuccess) DemoR.string.team_members_added else DemoR.string.team_members_add_failed
                            )
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                        }
                    },
                    newRequestKey = ::newRequestKey,
                    onVerificationChanged = { verificationRefresh?.invoke() },
                    onRegisterVerificationRefresh = { refresh ->
                        verificationRefresh = refresh
                    },
                )
            }
        }

        forwardPickerRoute?.let { picker ->
            ForwardPickerDialog(
                route = picker,
                onFinish = { conversationIds, postscript ->
                    val callback = resultCallbacks.remove(picker.requestKey)
                    forwardPickerRoute = null
                    callback?.invoke(
                        PickerResult(ids = conversationIds, postscript = postscript),
                    )
                },
                onDismiss = {
                    cancelResult(picker.requestKey)
                    forwardPickerRoute = null
                },
            )
        }
    }
}

/**
 * A standalone full-screen Dialog host that forwards the target selector.
 *
 * ## Why not use the navigation page overlaid on the chat page?
 *
 * Previously, the selector was made into a normal route in the navigation layer. In order to allow the top 20% to show through the chat page,
 * The `ChatScreen` is recombined and rendered below. When the keyboard pops up, IME inset will
 * Let this layer of chat page and pop-up layer be re-layout, which means "the header bar of the chat page moves up together with the pop-up layer".
 *
 * After changing to an independent Dialog window:
 * - The chat page remains in the original Window, does not participate in Dialog layout and IME rearrangement, and the header bar remains in place;
 * - Set the Dialog window to transparent and turn off the system default dim (draw `DialogScrim` yourself on the mask layer and cover it
 * Status bar/bottom system area), the top 20% naturally reveals the underlying chat page;
 * - `decorFitsSystemWindows = false` + Dialog root node itself `.imePadding()`,
 * The keyboard only moves the bottom spring layer upward as a whole;
 * - Cancel/return/click mask/send all go through the existing callbacks of the navigation layer, and the upper layer routing is responsible for popping.
 */
@Composable
private fun ForwardPickerDialog(
    route: NIMRoute.ForwardPicker,
    onFinish: (conversationIds: List<String>, postscript: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val isDark = NIMTheme.isDark
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        // You must get LocalView in Dialog content: here is Dialog’s own decorView.
        // view.parent is the DialogWindowProvider; what is written outside Dialog gets the host page.
        val dialogView = LocalView.current
        SideEffect {
            val window = (dialogView.parent as? DialogWindowProvider)?.window
                ?: return@SideEffect
            // The window itself is transparent, and the underlying chat page is directly exposed from outside the Dialog; the masking layer is drawn by the content itself.
            window.setDimAmount(0f)
            window.statusBarColor = AndroidColor.TRANSPARENT
            window.navigationBarColor = AndroidColor.TRANSPARENT
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                // The mask layer covers the entire screen (including the status bar/bottom system area); the IME only allows the pop-up layer of this Dialog to move up.
                // The underlying chat page is not in the same Window and will not be driven.
                .background(NIMTheme.DialogScrim)
                .imePadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            MultiPickerContent(
                config = MultiPickerConfig(
                    maxSelectCount = route.maxSelectCount,
                    excludeConversationIds = route.excludeConversationIds.toSet(),
                    excludedReasonRes = route.excludedReasonRes,
                ),
                onSend = { conversationIds, postscript ->
                    onFinish(conversationIds, postscript)
                },
                onDismiss = onDismiss,
                requestKey = route.requestKey,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Route → Page.
 *
 * Extract it separately. First, let [AppNavHost] only have the assembly logic of "stack + animation + state saving".
 * Second, when you change the navigation library in the future, you only need to replace [AppNavHost] and this mapping can be retained.
 */
@Composable
private fun RouteContent(
    route: NIMRoute,
    onPush: (NIMRoute) -> Unit,
    onReplace: (NIMRoute) -> Unit,
    onPop: () -> Unit,
    onPopToHome: () -> Unit,
    onFinishWithResult: (String, PickerResult) -> Unit,
    onCancelResult: (String) -> Unit,
    pickerLastNames: MutableMap<String, List<String>>,
    onPushForResult: (NIMRoute, (List<String>) -> Unit) -> Unit,
    onPushForResultWithPostscript: (NIMRoute, (PickerResult) -> Unit) -> Unit,
    onLogout: () -> Unit,
    onPickMembers: (TeamInviteInfo, List<String>, () -> Unit) -> Unit,
    newRequestKey: () -> String,
    onVerificationChanged: () -> Unit,
    onRegisterVerificationRefresh: ((() -> Unit) -> Unit),
) {
    // Multiple branches require Toast prompts (unimplemented functions are explicitly informed to avoid silence and unresponsiveness)
    when (route) {
        // ---- Home: Three Roots Tab ----
        NIMRoute.Home -> HomeScaffold(
            onOpenChat = { conversationId, title, avatarUrl ->
                onPush(NIMRoute.Chat(conversationId, title, avatarUrl))
            },
            onOpenAppearance = { onPush(NIMRoute.Appearance) },
            onOpenLanguage = { onPush(NIMRoute.Language) },
            onOpenProfile = { onPush(NIMRoute.Profile) },
            // Click on friends in the address book → Friend business card page (requested by user 2026-12-11)
            onOpenContactProfile = { accountId ->
                onPush(NIMRoute.UserCard(accountId))
            },
            onOpenBlocklist = { onPush(NIMRoute.BlockList) },
            onOpenMyGroups = { onPush(NIMRoute.MyGroups) },
            // Conversation list plus sign menu: Add friends → Search users; Join groups → Search groups
            onAddFriend = { onPush(NIMRoute.SearchUser) },
            onJoinGroup = { onPush(NIMRoute.SearchGroup) },
            onCreateGroup = { discussion ->
                val type = if (discussion) NIMRoute.GroupCreateType.DISCUSSION else NIMRoute.GroupCreateType.ADVANCED
                val requestKey = "group_create_" + newRequestKey()
                onPushForResult(
                    NIMRoute.MemberPicker(
                        requestKey = requestKey,
                        maxSelectCount = NIMFriendPickerPresets.groupCreate.maxSelectCount,
                    ),
                ) { accountIds ->
                    onPush(
                        NIMRoute.GroupCreate(
                            kind = type,
                            selectedAccountIds = accountIds,
                            selectedMemberNames = pickerLastNames[requestKey].orEmpty(),
                        ),
                    )
                }
            },
            // "Add" in the address book header and "Add Friend" in the plus menu are the same thing
            onAddContact = { onPush(NIMRoute.SearchUser) },
            onOpenVerificationMessages = { refresh ->
                onRegisterVerificationRefresh(refresh)
                onPush(NIMRoute.VerificationMessages)
            },
            onLogout = onLogout,
            // Address book / conversation list two search boxes → the same search page
            onOpenSearch = { onPush(NIMRoute.GlobalSearch()) },
        )

        // ---- Chat page ----
        is NIMRoute.Chat -> ChatRoute(
            route = route,
            onPop = onPop,
            onPush = onPush,
            onPushForResult = onPushForResult,
            onPushForResultWithPostscript = onPushForResultWithPostscript,
            newRequestKey = newRequestKey,
        )

        // ----Group related (the logic is long, each is divided into sub-functions to avoid RouteContent being too long)----
        is NIMRoute.TeamSetting -> TeamSettingRoute(
            route = route,
            onPush = onPush,
            onPop = onPop,
            onLeaveTeam = onPopToHome,
        )
        is NIMRoute.TeamMembers -> TeamMembersRoute(
            route = route,
            onPop = onPop,
            onPush = onPush,
            onPushForResult = onPushForResult,
            onPickMembers = onPickMembers,
            newRequestKey = newRequestKey,
        )
        is NIMRoute.TeamManagers -> TeamManagersRoute(
            route = route,
            onPop = onPop,
            onPush = onPush,
            onPushForResult = onPushForResult,
            newRequestKey = newRequestKey,
        )
        NIMRoute.SearchGroup -> SearchGroupRoute(onPush = onPush, onReplace = onReplace, onPop = onPop)
        NIMRoute.SearchUser -> SearchUserRoute(onPush = onPush, onPop = onPop)
        NIMRoute.VerificationMessages -> VerificationMessagesRoute(
            onPop = onPop,
            onVerificationChanged = onVerificationChanged,
        )
        is NIMRoute.GroupCard -> GroupCardRoute(
            route = route,
            onPush = onPush,
            onReplace = onReplace,
            onPop = onPop,
        )
        is NIMRoute.UserCard -> UserCardRoute(route = route, onPush = onPush, onPop = onPop)
        is NIMRoute.UserCardRemark -> UserCardRemarkScreen(
            accountId = route.accountId,
            onBack = onPop,
        )
        is NIMRoute.Marked -> MarkedRoute(route = route, onPop = onPop)
        is NIMRoute.ReadState -> ReadStateRoute(route = route, onPop = onPop)
        is NIMRoute.ForwardDetail -> ForwardDetailRoute(route = route, onPush = onPush, onPop = onPop)
        is NIMRoute.GroupCreate -> GroupCreateScreen(
            isDiscussionGroup = route.kind == NIMRoute.GroupCreateType.DISCUSSION,
            selectedAccountIds = route.selectedAccountIds,
            selectedMemberNames = route.selectedMemberNames,
            onBack = onPop,
            onCreated = { teamId, title, avatarUrl ->
                onPop()
                if (teamId.isNotBlank()) {
                    onPush(
                        NIMRoute.Chat(
                            conversationId = V2NIMConversationIdUtil.teamConversationId(teamId),
                            title = title,
                            avatarUrl = avatarUrl,
                            teamHint = true,
                        ),
                    )
                }
            },
        )
        is NIMRoute.MessageSearch -> MessageSearchScreen(
            conversationId = route.conversationId,
            initialType = when (route.initialType) {
                NIMRoute.SearchType.TEXT -> MessageSearchType.TEXT
                NIMRoute.SearchType.FILE -> MessageSearchType.FILE
                NIMRoute.SearchType.MEDIA -> MessageSearchType.MEDIA
            },
            sessionKey = route.sessionId.toString(),
            onBack = onPop,
            onOpenMessage = { conversationId, _ -> onPush(NIMRoute.Chat(conversationId)) },
        )

        // The forward target selector is presented by the AppNavHost's independent Dialog host (see ForwardPickerDialog),
        // Do not follow the when branch: it requires independent Window isolation IME rearrangement, otherwise the underlying chat page will be driven together.
        // The empty branch is retained here just to exhaust the when expression; it is actually rendered in the Dialog of AppNavHost.
        is NIMRoute.ForwardPicker -> Unit

        // ---- People Selector (Friends)----
        is NIMRoute.TeamMemberSelect -> TeamMemberSelectScreen(
            teamId = route.teamId,
            excludedAccountIds = route.excludedAccountIds.toSet(),
            requestKey = route.requestKey,
            onConfirm = { picked ->
                onFinishWithResult(route.requestKey, PickerResult(picked))
            },
            onBack = {
                onCancelResult(route.requestKey)
                onPop()
            },
        )

        is NIMRoute.MemberPicker -> NIMFriendPicker(
            config = when {
                route.requestKey.startsWith("group_create_") -> NIMFriendPickerPresets.groupCreate.copy(
                    maxSelectCount = route.maxSelectCount,
                    excludedAccountIds = route.excludedAccountIds.toSet(),
                )
                else -> NIMFriendPickerConfig(
                    maxSelectCount = route.maxSelectCount,
                    excludedAccountIds = route.excludedAccountIds.toSet(),
                )
            },
            onSelectedItems = { selected ->
                if (route.requestKey.startsWith("group_create_")) {
                    pickerLastNames[route.requestKey] = selected.map { it.displayName }
                }
            },
            onConfirm = { picked ->
                onFinishWithResult(route.requestKey, PickerResult(picked))
            },
            onBack = {
                onCancelResult(route.requestKey)
                onPop()
            },
            requestKey = route.requestKey,
        )

        // ----Appearance Settings (Skin + Dark)----
        NIMRoute.Appearance -> AppearanceScreen(onBack = onPop)

        // ---- Language selection ----
        NIMRoute.Language -> LanguageScreen(onBack = onPop)

        // ---- personal information ----
        NIMRoute.Profile -> ProfileScreen(
            onBack = onPop,
            onEditField = { field -> onPush(NIMRoute.ProfileEdit(field)) },
        )
        is NIMRoute.ProfileEdit -> ProfileEditScreen(
            field = route.field,
            onBack = onPop,
        )

        // ---- blocklist ----
        NIMRoute.BlockList -> BlockListScreen(onBack = onPop)

        // ---- My Group ----
        NIMRoute.MyGroups -> TeamListScreen(
            onBack = onPop,
            // The session ID must be constructed according to the real group type returned in the list, and ordinary groups cannot be fixedly written as advanced groups.
            onOpenTeam = { team ->
                val conversationType = when (team.isAdvancedTeam) {
                    true ->
                        V2NIMConversationType.V2NIM_CONVERSATION_TYPE_SUPER_TEAM
                    else -> V2NIMConversationType.V2NIM_CONVERSATION_TYPE_TEAM
                }
                val conversationId = V2NIMConversationIdUtil.conversationId(
                    team.teamId,
                    conversationType,
                )
                onPush(NIMRoute.Chat(conversationId, title = team.name, avatarUrl = team.avatarUrl, teamHint = true))
            },
        )

        // ---- globalsearch（friend + group，local）----
        is NIMRoute.GlobalSearch -> ContactSearchScreen(
            onBack = onPop,
            // Click Friends → Friend’s Business Card Page (requested by user 2026-12-11, the same entrance as the Address Book Tab)
            onOpenContact = { accountId -> onPush(NIMRoute.UserCard(accountId)) },
            // Click group → group chat (same as the jump method on the group list page)
            onOpenTeam = { team ->
                val conversationType = if (team.isAdvancedTeam) {
                    V2NIMConversationType.V2NIM_CONVERSATION_TYPE_SUPER_TEAM
                } else {
                    V2NIMConversationType.V2NIM_CONVERSATION_TYPE_TEAM
                }
                val conversationId = V2NIMConversationIdUtil.conversationId(
                    team.teamId,
                    conversationType,
                )
                onPush(NIMRoute.Chat(conversationId, title = team.name, avatarUrl = team.avatarUrl, teamHint = true))
            },
        )
    }
}

// ═══════════════════════════════════════════════════════════════════
// Group related routing branch
//
// The reason for extracting an independent function: if there are too many when branches in `RouteContent`, it will exceed 150 lines.
// (FunctionTooLong of code_guard). Each of these branches has longer parameters and comments,
// Moving it out not only satisfies the specification, but also leaves the main when with only the mapping relationship of "one line, one route".
// ═══════════════════════════════════════════════════════════════════

@Composable
private fun TeamSettingRoute(
    route: NIMRoute.TeamSetting,
    onPush: (NIMRoute) -> Unit,
    onPop: () -> Unit,
    onLeaveTeam: () -> Unit,
) {
    TeamSettingScreen(
        teamId = route.teamId,
        onBack = onPop,
        onLeaveTeam = onLeaveTeam,
        onOpenMembers = { teamId -> onPush(NIMRoute.TeamMembers(teamId)) },
        onOpenManagers = { teamId -> onPush(NIMRoute.TeamManagers(teamId)) },
        // Align the "Chat History" entry of the old project ChatSettingActivity:
        // After clicking on the group settings page, you will enter the message search page of the current group conversation, and the text Tab will be displayed by default.
        onOpenHistory = { teamId ->
            onPush(
                NIMRoute.MessageSearch(
                    conversationId = V2NIMConversationIdUtil.teamConversationId(teamId),
                    initialType = NIMRoute.SearchType.TEXT,
                ),
            )
        },
        onOpenMark = { teamId ->
            // The group session ID is constructed using the SDK (`{teamId}|3|{teamId}`), no need to manually spell the string.
            onPush(NIMRoute.Marked(V2NIMConversationIdUtil.teamConversationId(teamId)))
        },
    )
}

/**
 * Group admin list routing.
 *
 * The list itself includes group owners + administrators; click on members to enter business cards (the same as the group member list).
 * The operation of adding/removing administrators is completed within the page (the administrator list is only accessible to the group owner).
 */
@Composable
private fun TeamManagersRoute(
    route: NIMRoute.TeamManagers,
    onPop: () -> Unit,
    onPush: (NIMRoute) -> Unit,
    onPushForResult: (NIMRoute, (List<String>) -> Unit) -> Unit,
    newRequestKey: () -> String,
) {
    TeamManagerListScreen(
        teamId = route.teamId,
        onBack = onPop,
        onOpenMember = { accountId -> onPush(NIMRoute.UserCard(accountId)) },
        onAddManagers = { teamId, excludedAccountIds, onSelected ->
            onPushForResult(
                NIMRoute.TeamMemberSelect(
                    requestKey = newRequestKey(),
                    teamId = teamId,
                    excludedAccountIds = excludedAccountIds.toList(),
                ),
                onSelected,
            )
        },
    )
}

/**
 * Mark message list.
 *
 * Entry: Group settings "mark" row/friend's business card "mark" entry.
 * Both entrances convert the "target id" into conversationId before pushing.
 * So here we only recognize conversationId and don’t care about the source.
 */
@Composable
private fun MarkedRoute(
    route: NIMRoute.Marked,
    onPop: () -> Unit,
) {
    MarkedListScreen(
        conversationId = route.conversationId,
        onBack = onPop,
    )
}

/**
 * Read details of group messages (who has read and who has not read).
 *
 * Entrance: On the chat page, click the "read icon" next to the group message you sent.
 */
@Composable
private fun ReadStateRoute(
    route: NIMRoute.ReadState,
    onPop: () -> Unit,
) {
    ReadStateScreen(
        conversationId = route.conversationId,
        clientId = route.clientId,
        onBack = onPop,
    )
}

/**
 * Merge forwarding details page routing (Design Draft 413:1486).
 *
 * Align the old project `ChatForwardBaseActivity`: display the merged and forwarded message list;
 * Nested merge forwarding click → Continue to push a new details page (user confirmation).
 */
@Composable
private fun ForwardDetailRoute(
    route: NIMRoute.ForwardDetail,
    onPush: (NIMRoute) -> Unit,
    onPop: () -> Unit,
) {
    ForwardDetailScreen(
        url = route.url,
        md5 = route.md5,
        sessionId = route.sessionId,
        sessionName = route.sessionName,
        messageClientId = route.messageClientId,
        onBack = onPop,
        onOpenForwardDetail = { message, content ->
            onPush(
                NIMRoute.ForwardDetail(
                    url = content.url,
                    md5 = content.md5,
                    sessionId = content.sessionId,
                    sessionName = content.sessionName,
                    messageClientId = message.messageClientId,
                ),
            )
        },
    )
}

/**
 * Group member list → "Add member" in the upper right corner brings up the friend selector.
 *
 * ## Selector parameters
 *
 * - Already existing group members are calculated from the real group member cache by `TeamMemberListViewModel`, and will be grayed out after passing in the selector.
 * - The maximum number of selectable people is calculated by subtracting the current number of members from the upper limit of real group members, and does not use fixed placeholder values.
 */
@Composable
private fun TeamMembersRoute(
    route: NIMRoute.TeamMembers,
    onPop: () -> Unit,
    onPush: (NIMRoute) -> Unit,
    onPushForResult: (NIMRoute, (List<String>) -> Unit) -> Unit,
    onPickMembers: (TeamInviteInfo, List<String>, () -> Unit) -> Unit,
    newRequestKey: () -> String,
) {
    // ⚠️ The key is generated once each time you enter the page: the reorganization of the same page cannot be changed, otherwise the callback table will be overwritten.
    val requestKey = remember(route.teamId) { newRequestKey() }
    TeamMemberListScreen(
        teamId = route.teamId,
        onBack = onPop,
        // Click group members → Friend business card page
        //
        // ⚠️ Cannot be omitted: `TeamMemberListScreen.onOpenMember` default empty implementation,
        // If it is not passed, it means "the clicked member does not respond" - the same type of bug as C1210-18.
        onOpenMember = { accountId -> onPush(NIMRoute.UserCard(accountId)) },
        onAddMember = { inviteInfo, onInviteFinished ->
            onPushForResult(
                NIMRoute.MemberPicker(
                    requestKey = requestKey,
                    maxSelectCount = inviteInfo.maxSelectCount,
                    excludedAccountIds = inviteInfo.excludedAccountIds.toList(),
                ),
            ) { accountIds ->
                onPickMembers(inviteInfo, accountIds, onInviteFinished)
            }
        },
    )
}

@Composable
private fun SearchGroupRoute(
    onPush: (NIMRoute) -> Unit,
    onReplace: (NIMRoute) -> Unit,
    onPop: () -> Unit,
) {
    IdSearchScreen(
        kind = IdSearchKind.GROUP,
        onBack = onPop,
        onOpenResult = { result ->
            // User 2026-12-23: Clicked on the result in the group to directly enter the group chat; did not enter the group information page in the group
            // (The Request button and row clicks all go here).
            if (result.joined) {
                // User 2026-12-23: Close the search page (replace the top of the stack) when entering the chat page from the search page,
                // Returning will not return you to the search page.
                onReplace(
                    NIMRoute.Chat(
                        conversationId = V2NIMConversationIdUtil.teamConversationId(result.id),
                        title = result.displayName,
                        avatarUrl = result.avatarUrl,
                        teamHint = true,
                    ),
                )
            } else {
                onPush(NIMRoute.GroupCard(result.id))
            }
        },
    )
}

@Composable
private fun SearchUserRoute(
    onPush: (NIMRoute) -> Unit,
    onPop: () -> Unit,
) {
    IdSearchScreen(
        kind = IdSearchKind.USER,
        onBack = onPop,
        onOpenResult = { result -> onPush(NIMRoute.UserCard(result.id)) },
    )
}

@Composable
private fun VerificationMessagesRoute(
    onPop: () -> Unit,
    onVerificationChanged: () -> Unit = {},
) {
    VerificationMessagesScreen(
        onBack = onPop,
        onVerificationChanged = onVerificationChanged,
    )
}

@Composable
private fun GroupCardRoute(
    route: NIMRoute.GroupCard,
    onPush: (NIMRoute) -> Unit,
    onReplace: (NIMRoute) -> Unit,
    onPop: () -> Unit,
) {
    GroupCardScreen(
        teamId = route.teamId,
        onBack = onPop,
        onEnterGroup = { teamId, name, avatarUrl ->
            // Already in the group → Join the group chat. The session id is generated using the SDK tool,
            // Misspelling will result in an empty session.
            //
            // user 2026-12-23：
            // - Close the group business card page (replace the top of the stack) when entering the chat page from the group business card page,
            // Avoid triggering "automatically enter group chat after application" when returning to the business card page and causing an infinite loop.
            // - Pass teamHint + title/avatarUrl: The local session that has just applied to join the group may not have been established yet.
            // If you do not upload it, you will be treated as a private chat, the title and avatar will show the ID, and you will not be able to get group information.
            onReplace(
                NIMRoute.Chat(
                    conversationId = V2NIMConversationIdUtil.teamConversationId(teamId),
                    title = name,
                    avatarUrl = avatarUrl,
                    teamHint = true,
                ),
            )
        },
    )
}

@Composable
private fun UserCardRoute(
    route: NIMRoute.UserCard,
    onPush: (NIMRoute) -> Unit,
    onPop: () -> Unit,
) {
    val context = LocalContext.current
    UserCardScreen(
        accountId = route.accountId,
        onBack = onPop,
        onOpenRemarkEditor = { accountId -> onPush(NIMRoute.UserCardRemark(accountId)) },
        // Business card page → Mark page.
        //
        // Here, accountId is converted into session id: use SDK's `p2pConversationId`,
        // It will spell **current login account** (`{peerId}|1|{selfId}`) inside.
        // You can't spell it yourself - if you can't get selfId, it will be spelled as `{peerId}|1|`,
        // Checking Mark for that kind of id will return null (the SDK thinks the session does not exist).
        onOpenMark = { accountId ->
            onPush(
                NIMRoute.Marked(
                    conversationId = V2NIMConversationIdUtil.p2pConversationId(accountId).orEmpty(),
                ),
            )
        },
        onOpenMediaSearch = { accountId ->
            onPush(
                NIMRoute.MessageSearch(
                    conversationId = V2NIMConversationIdUtil.p2pConversationId(accountId).orEmpty(),
                    initialType = NIMRoute.SearchType.MEDIA,
                ),
            )
        },
        onOpenDocumentsSearch = { accountId ->
            onPush(
                NIMRoute.MessageSearch(
                    conversationId = V2NIMConversationIdUtil.p2pConversationId(accountId).orEmpty(),
                    initialType = NIMRoute.SearchType.FILE,
                ),
            )
        },
        onOpenSearch = { accountId ->
            onPush(
                NIMRoute.MessageSearch(
                    conversationId = V2NIMConversationIdUtil.p2pConversationId(accountId).orEmpty(),
                    initialType = NIMRoute.SearchType.TEXT,
                ),
            )
        },
        onSendMessage = { accountId ->
            onPush(
                NIMRoute.Chat(
                    conversationId = V2NIMConversationIdUtil.p2pConversationId(accountId).orEmpty(),
                    title = "",
                    avatarUrl = "",
                ),
            )
        },
        // Video/audio calls and chat pages use the same set of logic (`startSingleCall`),
        // It’s just that the entrance has been changed from the title bar of the chat page to the shortcut operation of the business card page.
        //
        // The business card page only has the accountId, so spell out the p2p session id before handing it over -
        // This is consistent with the spelling of `onSendMessage` above, there won't be a single path that is misspelled.
        onVideoCall = { accountId ->
            startSingleCall(
                context = context,
                conversationId = V2NIMConversationIdUtil.p2pConversationId(accountId).orEmpty(),
                callType = NECallType.VIDEO,
            )
        },
        onAudioCall = { accountId ->
            startSingleCall(
                context = context,
                conversationId = V2NIMConversationIdUtil.p2pConversationId(accountId).orEmpty(),
                callType = NECallType.AUDIO,
            )
        },
    )
}

/**
 * Chat page routing.
 *
 * ## Why extract sub-functions?
 *
 * `when` of `RouteContent` already has 8 branches and exceeds 150 lines after adding to the chat page
 * (codeGuard access control). The chat branch itself also has two callbacks: "Call" and "Group Settings".
 * It's easier to read on its own.
 */
@Composable
private fun ChatRoute(
    route: NIMRoute.Chat,
    onPop: () -> Unit,
    onPush: (NIMRoute) -> Unit,
    onPushForResult: (NIMRoute, (List<String>) -> Unit) -> Unit,
    onPushForResultWithPostscript: (NIMRoute, (PickerResult) -> Unit) -> Unit,
    newRequestKey: () -> String,
) {
    val context = LocalContext.current
    // "Recently forwarded" is stored; written after successful forwarding, and read the next time the selector is opened.
    val rememberForwardStore = remember(context) { RecentForwardStore(context.applicationContext) }
    // Long press the floating layer (white 0.7 mask + menu) to deliver to the full-screen floating layer host of the navigation layer:
    // That layer is not constrained by the navigation layer statusBarsPadding and the chat page navigationBarsPadding.
    // Only the mask layer can cover the status bar and bottom system area (requested by user 2026-12-17).
    val fullScreenOverlay = LocalFullScreenOverlay.current
    ChatScreen(
        conversationId = route.conversationId,
        title = route.title,
        avatarUrl = route.avatarUrl,
        teamHint = route.teamHint,
        onBack = onPop,
        // Initiate a call: directly call CallKitUI.startSingleCall + CallParam of call-ui,
        // No longer goes through XKitRouter (new projects do not directly depend on corekit-im2).
        // The routing handler of the original XKitRouter ultimately constructs the same CallParam and then calls it.
        onVideoCall = {
            startSingleCall(context, route.conversationId, NECallType.VIDEO)
        },
        // Audio call (user 2026-12-10 requested to add an audio entry to the title bar)
        onAudioCall = {
            startSingleCall(context, route.conversationId, NECallType.AUDIO)
        },
        // Head picture/name → Friend business card page (requested by user 2026-12-10)
        //
        // Only single chat has the concept of "friends"; the first paragraph of conversationId in group chat is teamId.
        // If you use it as accountId, you will find wrong information, so add a layer of type judgment.
        onProfileClick = {
            // ⚠️ 2026-12-11 Fix: Originally used `split("|").firstOrNull { it != selfId }`,
            // The session type in the middle section (`1` in `{senderId}|1|{targetId}`) will be obtained.
            // The performance is "Nodding the image opens a business card page with accountId=1".
            // Same root cause as `ConversationTitleResolver.peerIdOf`.
            val peerId = V2NIMConversationIdUtil.conversationTargetId(route.conversationId)
            // The first paragraph of the group conversation == the last paragraph (`{teamId}|3|{teamId}`), the two paragraphs of the single chat are different
            val isTeam = route.conversationId.split("|").let { it.size >= 3 && it[0] == it[2] }
            if (!isTeam && !peerId.isNullOrBlank()) {
                onPush(NIMRoute.UserCard(peerId))
            }
        },
        // Click the message bubble avatar → Friend’s business card (on the same page as the title bar avatar)
        onOpenProfile = { accountId -> onPush(NIMRoute.UserCard(accountId)) },
        // Click group message read icon → read details page (who read it, who didn’t read it)
        onOpenReadState = { clientId ->
            onPush(
                NIMRoute.ReadState(
                    conversationId = route.conversationId,
                    clientId = clientId,
                ),
            )
        },
        // "More" in the upper right corner of the group chat → Group settings page; there is no such entrance for single chat.
        onMoreClick = {
            val teamId = route.conversationId.teamIdFromConversationId()
            if (teamId != null) onPush(NIMRoute.TeamSetting(teamId))
        },
        // Forward: Pull up the multi-tab selector (Session/Friends/Group).
        //
        // ⚠️ It must be passed here, otherwise the default empty implementation of ChatScreen will be used——
        // The default implementation is directly `onResult(emptyList())`, which behaves like "no response after clicking forward".
        onPickForwardTargets = { onResult ->
            // The selector brings back both "selected conversation" and "postscript in the bottom input box"
            // (Design Draft `341:1943`), so use the return version with postscript.
            onPushForResultWithPostscript(
                NIMRoute.ForwardPicker(
                    requestKey = newRequestKey(),
                    // legacy project DEFAULT_SESSION_MAX_SELECT_COUNT = 10
                    maxSelectCount = MULTI_PICKER_MAX_SELECT,
                    // The current session is also allowed as a forwarding target; duplicate targets and maximum number are handled uniformly by the selector.
                    excludeConversationIds = emptyList(),
                ),
            ) { result ->
                onResult(RawForwardSelection(result.ids, result.postscript))
            }
        },
        // After the forwarding is successful, it will be recorded as "Recently Forwarded" and will appear on the top bar the next time you open the selector.
        // The store and selector are in the same ui-contact, so the demo layer holds the store instance.
        onForwardCompleted = { conversationIds ->
            rememberForwardStore.save(conversationIds)
        },
        // Merge forwarding bubble → Merge forwarding details page (nested merge forwarding continues to push in the details page)
        onOpenForwardDetail = { message, content ->
            onPush(
                NIMRoute.ForwardDetail(
                    url = content.url,
                    md5 = content.md5,
                    sessionId = content.sessionId,
                    sessionName = content.sessionName,
                    messageClientId = message.messageClientId,
                ),
            )
        },
        // Long press the floating layer delivery port: rendered by the navigation layer full-screen host (no inset constraints).
        fullScreenOverlay = { content ->
            fullScreenOverlay.show { _ -> content() }
        },
        clearFullScreenOverlay = { fullScreenOverlay.dismiss() },
    )
}

/*Maximum forwarding target limit. Old project `DEFAULT_SESSION_MAX_SELECT_COUNT = 10`.*/
private const val MULTI_PICKER_MAX_SELECT = 10

/**
 * Initiate a private chat call (audio or video).
 *
 * The new project no longer depends on `:corekit-im2`, so it does not use `XKitRouter`
 * `imkit://call/single.page` routing; directly call call-ui
 * `CallKitUI.startSingleCall(context, CallParam)`. Original route handler
 * Finally, `CallParam` is also constructed and this method is called, and the parameter semantics remain consistent.
 *
 * @param conversationId Single chat session id (`{peerId}|1|{selfId}`)
 * @param callType [NECallType.AUDIO] or [NECallType.VIDEO]
 */
private fun startSingleCall(
    context: Context,
    conversationId: String,
    callType: Int,
) {
    val selfId = NIMUserService.currentAccountId().orEmpty()
    // ⚠️ 2026-12-11 Repair: It turns out that taking "the section that is not your own" will hit the conversation type `1` in the middle section.
    // It appears as "Initiate a call call accountId=1". Use the SDK's conversationTargetId instead (take the last segment).
    val peerId = V2NIMConversationIdUtil.conversationTargetId(conversationId)
    if (peerId.isNullOrBlank()) {
        Toast.makeText(context, R.string.chat_video_call_not_ready, Toast.LENGTH_SHORT).show()
        return
    }
    val param = CallParam.Builder()
        .callType(callType)
        .callerAccId(selfId)
        .calledAccId(peerId)
        .build()
    // Aligned with the failure branch of the original XKitRouter that returns false: no crash when not initialized/starting with exception.
    val ok = CallKitUI.init && runCatching {
        CallKitUI.startSingleCall(context, param)
    }.isSuccess
    if (!ok) {
        Toast.makeText(context, R.string.chat_video_call_not_ready, Toast.LENGTH_SHORT).show()
    }
}

private class RouteViewModelStoreOwner(
    application: Application,
) : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
    override val viewModelStore: ViewModelStore = ViewModelStore()
    override val defaultViewModelProviderFactory: ViewModelProvider.Factory =
        AndroidViewModelFactory.getInstance(application)

    fun clear() {
        viewModelStore.clear()
    }
}

/**
 * Unified results on the "Request Results" page.
 *
 * @param ids list of selected session ids (the friend selector is accountId)
 * @param postscript P.S.; only the forward selector will bring (input box of design draft `341:1943`)
 */
private data class PickerResult(
    val ids: List<String>,
    val postscript: String = "",
)
