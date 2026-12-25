/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.selector.multi

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.contact.R
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.navigationBars

/**
 * "Postscript input + Send" area at the bottom.
 *
 * ## The structure comes from the design draft `341:241 / 341:1941 / 341:1942 / 341:1943 / 341:242`
 *
 * ```
 * Frame 341:241 horizontal, padding left and right 12
 *   └ Column 341:1941 gap 8, padding up and down 12
 *       ├ Input area 341:1942 padding up and down 12
 *       │ └ Text 341:1943 Rounded corners 20/20/20/4, no stroke, no background
 *       └ Send 341:242 Height 40, Rounded Corners 40
 * ```
 *
 * ## Why does the input box have no stroke and background color?
 *
 * The postscript box in the design draft is a piece of text floating directly on the white panel, with no border or gray background.
 * This is different from the "32dp small stroke frame" in the old project confirmation pop-up window - **Follow the design draft**.
 *
 * ## The lower left corner rounded corner is only 4
 *
 * `bottomLeft = 4` of `341:1943`, remaining triangle 20.
 * This is the visual language of a “message bubble” (with the sharp corners pointing downward, indicating that this is what the user said).
 * Although this example has no background color and the rounded corners cannot be seen, **retain this value**——
 * In the future, if you add a background color or focus highlight to the input box, the shape will be correct.
 *
 * @param postscript current postscript
 * @param onPostscriptChange postscript change
 * @param enabled Send Whether it can be clicked (at least one target is selected)
 * @param onSend click Send
 */
@Composable
fun MultiPickerComposer(
    postscript: String,
    onPostscriptChange: (String) -> Unit,
    enabled: Boolean,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MultiPickerMetrics.COMPOSER_INSET_H)
            // User 2026-12-10: "Send to the bottom".
            // But if it’s really stuck to the bottom, the iPhone’s Home Indicator will press on the button.
            // Therefore, a layer of navigation bar safety area is added - visually it is still "bottomed", but it avoids the system gesture area.
            //
            // ⚠️ Only avoid the "navigation bar", not the navigation bar + keyboard (`navigationBars` when the keyboard pops up
            // will be pushed out by the IME; if IME is used here, the Send area inside the elastic layer will be different from the outer Dialog
            // `imePadding()` superposition displacement). The keyboard is only consumed uniformly by the outer host.
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)),
    ) {
        // Input area (including upper and lower padding 12)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = MultiPickerMetrics.COMPOSER_PADDING_V),
        ) {
            PostscriptField(
                value = postscript,
                onValueChange = onPostscriptChange,
            )
        }

        MultiPickerSendButton(
            enabled = enabled,
            onClick = onSend,
        )
    }
}

/**
 * P.S. input box body.
 *
 * Use `BasicTextField` instead of `TextField`: Material's `TextField` comes with
 * Underline/padded bottom and 56dp minimum height are different from the "no decoration, content-adaptive height" design draft
 * The form is completely different, and it is more laborious to change it than to write it directly.
 *
 * ## Why is there no maxLength?
 *
 * The **confirmation pop-up window** of the old project is `maxLength=2000`, but the selector page of the design draft
 * There is no upper limit marked. The input boxes of the two are not the same (the one in the old project is a small box with a frame).
 *
 * There is no upper limit here - the postscript is ultimately processed by the forwarding process of the chat page, and the length verification is done uniformly there.
 * Avoid inconsistencies between the two rules.
 */
@Composable
private fun PostscriptField(
    value: String,
    onValueChange: (String) -> Unit,
) {
    val shape = RoundedCornerShape(
        topStart = MultiPickerMetrics.COMPOSER_RADIUS,
        topEnd = MultiPickerMetrics.COMPOSER_RADIUS,
        bottomEnd = MultiPickerMetrics.COMPOSER_RADIUS,
        // Narrow the lower left corner, see instructions above
        bottomStart = MultiPickerMetrics.COMPOSER_RADIUS_CORNER,
    )

    Box(modifier = Modifier.fillMaxWidth()) {
        if (value.isEmpty()) {
            Text(
                text = stringResource(R.string.multi_picker_composer_hint),
                fontSize = MultiPickerMetrics.COMPOSER_HINT_SIZE,
                color = NIMTheme.colors.onSurfaceVariant,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = TextStyle(
                fontSize = MultiPickerMetrics.COMPOSER_HINT_SIZE,
                color = NIMTheme.colors.onSurface,
            ),
            cursorBrush = SolidColor(NIMTheme.colors.primary),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Send button (design draft `341:242`).
 *
 * Following the same set of dimensions from the original `MultiPickerSendButton`,
 * It's just that now it's called by [MultiPickerComposer], and the position changes from "below the list" to "below the input box, pasting the bottom."
 */
@Composable
private fun MultiPickerSendButton(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(MultiPickerMetrics.SEND_HEIGHT)
            .clip(RoundedCornerShape(MultiPickerMetrics.SEND_RADIUS))
            .background(if (enabled) NIMTheme.colors.primary else NIMTheme.colors.sendButtonDisabled)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.multi_picker_send),
            fontSize = MultiPickerMetrics.SEND_TEXT_SIZE,
            fontWeight = FontWeight.Medium,
            color = NIMTheme.colors.onPrimary,
            textAlign = TextAlign.Center,
        )
    }
}
