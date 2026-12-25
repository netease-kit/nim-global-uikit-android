/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.R
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import kotlinx.coroutines.launch

/**
 * Globally unified confirmation pop-up window (**bottom pop-up layer**).
 *
 * ## Why unified
 *
 * User 2026-12-10: "Make a globally unified pop-up window and enter the caller's input title and OK button copy.
 * Replace all confirmation pop-ups in the project."
 *
 * Before unification, there were four different looks confirmed (naked `AlertDialog`, `ModalBottomSheet` three-stage,
 * Each page is spelled out by yourself).The same confirmation semantics looks different on different pages.
 * The user has to re-judge "which button is my OK" every time.
 *
 * ## 2026-12-14: The form is changed to the bottom elastic layer
 *
 * User: "Delete the unified pop-up window and change the style of the design draft. The capabilities remain unchanged."
 *
 * | Item | Old (centered modal box) | New (sticky bottom pop-up layer) |
 * |---|---|---|
 * | Form | `Dialog` centered | `ModalBottomSheet` bottom |
 * | Width | Fixed 320dp | Full screen |
 * | Rounded Corners | Corners 16dp | **Top Only 20dp** |
 * | Button | Side by Side + Vertical Line, Height 52 | **Stacked Capsules Vertically, Height 40** |
 * | Title | Center | Center (the design draft is left aligned, and the user changes it to the center) |
 * | Description | 14sp secondary gray | 15sp primary color |
 *
 * **The API of the call point remains completely unchanged**, only the internal implementation is changed - this is the guarantee that "the capabilities remain unchanged".
 *
 * ## Why is it a "universal pop-up window"?
 *
 * The user emphasized, "Please note that this pop-up window is a general pop-up window."So:
 * - Place it on `chatcore` (base), `ui-chat` / `ui-conversation` / `ui-contact` can be used
 * - **Only accepts copywriting parameters, not content slot**——Once you open your mouth,
 *   Each caller will draw a different pop-up window, which is equivalent to returning to before unification.
 * - Special components will be made for scenarios that require input boxes (such as modifying notes).
 *
 * ## Height: content expansion + upper limit
 *
 * The design draft amounted to 276dp, but that was supported by "one line of title + two lines of description".
 * Changing to a longer description should increase the height, so the height is not specified, only the upper limit is given.
 * (If it exceeds, it will scroll internally to avoid pushing the pop-up window out of the screen when the description is too long).
 *
 * @param title title.**Required**, should explain "what to do" (such as "delete friend", "withdraw message")
 * @param confirmText Confirm button text.**Must pass**
 * @param onConfirm Click OK
 * @param onDismiss click cancel/click mask/return key/slide
 * @param message description text.Can be null
 * @param cancelText Cancel button copy; the default is "Cancel" in the resource (five languages)
 * @param destructive Whether to operate destructively.**The OK button is red when true `#F24957`**
 *   (Irreversible operations such as deleting friends, deleting conversations, clearing records, etc. must be true)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NIMConfirmDialog(
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    message: String? = null,
    cancelText: String = NIMConfirmDialogDefaults.cancelText(),
    destructive: Boolean = false,
    /** Whether to display the cancel button; only the prompt pop-up window for a single confirmation action can pass false. */
    showCancel: Boolean = true,
) {
    val colors = NIMTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    /**
     * Uniformly close the entrance: **Play the closing animation first, and then notify the upper layer**.
     *
     * Directly calling `onDismiss()` will cause the upper layer to immediately remove this component from the combination tree.
     * The folding animation of the sheet was too late to play, and it appeared as "snap and disappear".
     *
     * Use `scope` with `rememberCoroutineScope`: Automatically cancel when leaving the page, no leakage.
     */
    fun dismissThen(action: () -> Unit) {
        scope.launch {
            runCatching { sheetState.hide() }
            action()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        scrimColor = NIMTheme.DialogScrim,
        containerColor = colors.surface,
        // There are no drag handles in the design draft, the entire panel is the content itself
        dragHandle = null,
        shape = RoundedCornerShape(
            topStart = NIMConfirmDialogMetrics.RADIUS,
            topEnd = NIMConfirmDialogMetrics.RADIUS,
            bottomStart = 0.dp,
            bottomEnd = 0.dp,
        ),
        // Turn off Material's default floating coloring and ensure the panel is pure white (design draft #FFFFFF)
        tonalElevation = 0.dp,
    ) {
        ConfirmContent(
            title = title,
            message = message,
            confirmText = confirmText,
            cancelText = cancelText,
            destructive = destructive,
            showCancel = showCancel,
            onConfirm = { dismissThen(onConfirm) },
            onCancel = { dismissThen(onDismiss) },
        )
    }
}

/**
 * Pop-up window content (excluding sheet shell).
 *
 * ## Why not use `fillMaxHeight`
 *
 * Lessons from 2026-12-14: `ModalBottomSheet(modifier = fillMaxHeight(...))` **does not take effect**,
 * That modifier acts on the inner mask layer and does not participate in the measurement of the sheet.
 * The content height is what determines the height of the sheet - so only `fillMaxWidth` + padding is given here,
 * The height is entirely supported by the content.
 */
@Composable
private fun ConfirmContent(
    title: String,
    message: String?,
    confirmText: String,
    cancelText: String,
    destructive: Boolean,
    showCancel: Boolean,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = NIMTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Top 20 / Left 20 / Bottom 40 (design value).
            //
            // The bottom 40 of the design draft assumes that the safe area is included; the navigation bar on the real machine will occupy another area.
            // So add additional `navigationBarsPadding()`, otherwise the button will be attached to the gesture strip.
            .padding(
                start = NIMConfirmDialogMetrics.PADDING_H,
                end = NIMConfirmDialogMetrics.PADDING_H,
                top = NIMConfirmDialogMetrics.PADDING_TOP,
                bottom = NIMConfirmDialogMetrics.PADDING_BOTTOM,
            )
            .navigationBarsPadding(),
    ) {
        // ── Title ──
        //
        // The design draft was **left aligned**, and the user explicitly changed it to **centered** on 2026-12-14 (Q1 decision).
        Text(
            text = title,
            modifier = Modifier.fillMaxWidth(),
            fontSize = NIMConfirmDialogMetrics.TITLE_SIZE,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
        )

        // ── Description ──
        if (!message.isNullOrBlank()) {
            Spacer(Modifier.height(NIMConfirmDialogMetrics.TITLE_MESSAGE_GAP))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    // The description may be longer (such as "The chat history will be cleared after deletion").
                    // Height limit + scrolling to avoid pushing the pop-up window off the screen.
                    .heightIn(max = NIMConfirmDialogMetrics.MESSAGE_MAX_HEIGHT)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = message,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = NIMConfirmDialogMetrics.MESSAGE_SIZE,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center,
                    lineHeight = NIMConfirmDialogMetrics.MESSAGE_LINE_HEIGHT,
                )
            }
        }

        Spacer(Modifier.height(NIMConfirmDialogMetrics.MESSAGE_BUTTON_GAP))

        // ── Button: Stack vertically, confirm on top ──
        //
        // The order of the design draft is "Delete at the top, Cancel at the bottom", which is different from the common "Cancel on the left".
        // Dangerous operations are placed above to be more conspicuous, which is intentional (the user has confirmed according to the design draft).
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(NIMConfirmDialogMetrics.BUTTON_GAP),
        ) {
            SheetButton(
                text = confirmText,
                // Use `colors.error` for destructive operations (the semantics are error states), and use the main color for the rest.
                //
                // ## Why use `error` instead of hard-coding `#F24957`
                //
                // User 2026-12-14: "R1 is changed to skin token, and all UI uses skin token."
                //
                // The three sets of skins of `error` are exactly what the design draft wants:
                // | skin | error |
                // |---|---|
                // | Default | #F24957 (completely consistent with the design draft) |
                // | Dark | #FF6B78 (Brighten the dark background, otherwise you can’t see clearly) |
                // | WarmSand | #D23840 (warm and darker) |
                //
                // The `#F24957` will look darker on dark skin and will be too bright on warm sandy bottoms.
                textColor = if (destructive) colors.error else colors.primary,
                backgroundColor = colors.surfaceVariant,
                onClick = onConfirm,
            )
            if (showCancel) {
                SheetButton(
                    text = cancelText,
                    textColor = colors.onSurface,
                    backgroundColor = colors.surfaceVariant,
                    onClick = onCancel,
                )
            }
        }
    }
}

/**
 * Capsule button.
 *
 * It was extracted because the confirmation/cancel are exactly the same except for the text color.
 * Writing it twice is prone to inconsistencies like "one 40 is higher than the other 41".
 */
@Composable
private fun SheetButton(
    text: String,
    textColor: Color,
    backgroundColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(NIMConfirmDialogMetrics.BUTTON_HEIGHT)
            .clip(RoundedCornerShape(NIMConfirmDialogMetrics.BUTTON_RADIUS))
            .background(backgroundColor)
            .clickable(onClick = onClick)
            .padding(horizontal = NIMConfirmDialogMetrics.BUTTON_PADDING_H),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = NIMConfirmDialogMetrics.BUTTON_TEXT_SIZE,
            fontWeight = FontWeight.Medium,
            color = textColor,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * The dimensions all come from the design draft node `413:7791` and its sub-nodes.
 *
 * | Item | Design draft | Node |
 * |---|---|---|
 * | Top fillet | 20 | `413:7791.cornerRadius` |
 * | Internal distance | 20 / 20 / 40 | `413:7791.padding` |
 * | Title | 17sp Semibold | `413:7794` |
 * | Description | 15sp Regular, line height 150% | `413:7796` |
 * | Title ↔ Description | 8 | `413:7792.itemSpacing` |
 * | Description ↔ Button | 20 | `413:7797` Top Spacing |
 * | Button | Height 40 / Capsule / `#F0F2F5` / Inner distance 16 | `413:7798` |
 * | button spacing | 16 | `413:7797.itemSpacing` |
 * | Button text | 17sp Medium | `413:7799` |
 * | Danger Color | `#F24957` | `413:7799.fills` |
 */
private object NIMConfirmDialogMetrics {

    /** Rounded top.Design draft `413:7791` cornerRadius.topLeft/topRight = 20 */
    val RADIUS = 20.dp

    /** Panel spacing.Design draft `413:7791` padding */
    val PADDING_H = 20.dp
    val PADDING_TOP = 20.dp
    val PADDING_BOTTOM = 40.dp

    /** Title font size.Design draft `413:7794` fontSize = 17, Semibold */
    val TITLE_SIZE = 17.sp

    /** Description font size.Design draft `413:7796` fontSize = 15, Regular */
    val MESSAGE_SIZE = 15.sp

    /** Describes the row height.Design draft lineHeight = 150% → 15 × 1.5 = 22.5sp */
    val MESSAGE_LINE_HEIGHT = 22.5.sp

    /** between title and description.Design draft `413:7792` itemSpacing = 8 */
    val TITLE_MESSAGE_GAP = 8.dp

    /** Between the description and button area.Block spacing of design draft `413:7797` = 20 */
    val MESSAGE_BUTTON_GAP = 20.dp

    /**
     * Description area maximum height.
     *
     * The design draft only gave "276 that can be supported by the current copywriting", and no upper limit was given.
     * Take 320dp (about 60% of the screen): the pop-up window is a confirmation, not a content page.
     * Leave enough clickable mask area for users to cancel.
     */
    val MESSAGE_MAX_HEIGHT = 320.dp

    /** Button height.Design draft `413:7798` height = 40 */
    val BUTTON_HEIGHT = 40.dp

    /** Buttons have rounded corners.Design draft `413:7798` cornerRadius = 9999 → capsule */
    val BUTTON_RADIUS = 9999.dp

    /** The left and right padding of the button.Design draft `413:7798` paddingLeft/Right = 16 */
    val BUTTON_PADDING_H = 16.dp

    /** Button text font size.Design draft `413:7799` fontSize = 17, Medium */
    val BUTTON_TEXT_SIZE = 17.sp

    /** Button spacing.Design draft `413:7797` itemSpacing = 16 */
    val BUTTON_GAP = 16.dp
}

/**
 * Default copy.
 *
 * Put it in a separate object instead of hard-coding it directly because "cancel" requires resource strings.
 * (Five languages), and the default parameters of Composable cannot be directly adjusted `stringResource`.
 */
object NIMConfirmDialogDefaults {

    @Composable
    fun cancelText(): String = stringResource(R.string.nim_common_cancel)
}
