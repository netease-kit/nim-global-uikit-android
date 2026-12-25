/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.composer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * Synchronize the **plain text** passed in from the outer layer to the internally held [TextFieldValue].
 *
 * ##Why is this function needed?
 *
 * `BasicTextField` receives `TextFieldValue` in order to get `selection` (cursor),
 * But the outer layer only cares about the text. Once the two are out of sync, two types of classic bugs will appear:
 *
 * | Scenario | If not handled properly |
 * |---|---|
 * | Clear after sending | The text box still retains the old text |
 * | The cursor moves but the text remains unchanged | **Forcibly pulled back to the end**, the carriage return position jumps randomly when the user deletes the middle word |
 *
 * ## Synchronization rules (key)
 *
 * Rebuild `TextFieldValue` only if the **text content** changes:
 *
 * ```kotlin
 * if (text != state.text) {
 *     state = TextFieldValue(text, selection = end)
 * }
 * ```
 *
 * **Cannot write `state = TextFieldValue(text, state.selection)`**:
 * When the outer layer changes the text to a shorter length (such as clearing it), the old selection will go out of bounds and throw
 * `IndexOutOfBoundsException`. So when the text changes, the cursor will always be placed at the end——
 * This does not conflict with the path of "active user input", because the text in that path is **first** by
 * `onValueChange` is reported and then returned by the outer follow. At this time, `text == state.text`,
 * Will not enter this branch.
 *
 * ## Why not just hand over the selection to the outer layer to manage it together?
 *
 * The outer layer is `StateFlow<String>`, adding a selection field will let "who has the right to change the cursor"
 * Becomes two writing parties (inside the text box + ViewModel). The actual performance is that the cursor jumps randomly when typing.
 * The cursor is **pure UI local state** and remains in Composable where it belongs correctly.
 */
@Composable
internal fun rememberTextFieldValue(text: String): TextFieldValue {
    var state by remember { mutableStateOf(TextFieldValue(text, TextRange(text.length))) }

    // Use LaunchedEffect instead of direct assignment during composition:
    // Changing the state during combination will trigger "reorganization within the same frame", which is a prohibited write operation.
    LaunchedEffect(text) {
        if (text != state.text) {
            state = TextFieldValue(text, TextRange(text.length))
        }
    }
    return state
}
