/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.teamsetting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.chat.ui.common.SheetButton
import com.netease.yunxin.kit.im.chat.R

/**
 * Change the group name/change the input pop-up window at the bottom of the group introduction.
 *
 * ## Why use bottom pop-up window?
 *
 * User 2026-12-09 explicitly selected "bottom pop-up window". Single-line/multi-line text editing in the bottom pop-up window
 * It is closer to the keyboard, the field of view is not blocked, and it is more convenient than a centered dialog box.
 *
 * ## Interaction
 * - Click "Cancel" or slide down to close → [onDismiss]
 * - Click "Save" → [onConfirm] and pass in the trimmed text (blank spaces are not allowed to be submitted)
 *
 * @param title Pop-up window title (group name/group introduction/my group nickname)
 * @param initialText current value, pre-filled into the input box
 * @param placeholder null value prompt
 * @param allowEmpty Whether to allow empty values to be saved (group nickname is true, clear = return to user nickname)
 * @param onDismiss close
 * @param onConfirm confirm saving
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamInfoEditSheet(
    title: String,
    initialText: String,
    placeholder: String,
    allowEmpty: Boolean,
    maxLength: Int,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // Use TextFieldValue instead of String: initially select all original values,
    // Direct user input replaces the entire paragraph.
    //
    // ⚠️ Setting the selection once in remember is not enough: when OutlinedTextField actually gets focus
    // Compose will move the cursor to the end, so the input becomes append (this happened on the real machine)
    // `01 Advanced Group` + input → `01 Advanced Group RenamedGrp`). So here when **gets focus** for the first time
    // Explicitly select all again to ensure that "you can replace the entire section when you come in."
    var fieldValue by remember {
        mutableStateOf(
            TextFieldValue(
                text = initialText,
                selection = TextRange(0, initialText.length),
            ),
        )
    }
    val focusRequester = remember { FocusRequester() }
    var hasSelectedOnce by remember { mutableStateOf(false) }
    val text = fieldValue.text
    // The group nickname is allowed to be cleared (returning to the user nickname), so "non-empty" is only mandatory for the group name/group profile.
    // But "there are changes" always holds true - otherwise clicking save means doing nothing.
    val hasChange = text.trim() != initialText.trim()
    val canSave = (allowEmpty || text.isNotBlank()) && hasChange

    // After the pop-up window appears, the input box is automatically focused (the user can type directly by clicking on it).
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        scrimColor = NIMTheme.DialogScrim,
        containerColor = NIMTheme.colors.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .imePadding()
                .navigationBarsPadding(),
        ) {
            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = NIMTheme.colors.onSurface,
            )
            Spacer(Modifier.height(16.dp))
            // ⚠️ Use OutlinedTextField instead of BasicTextField:
            // BasicTextField does not have editable/focusable semantic nodes and cannot be seen by the accessibility layer.
            // Adb input text cannot be typed in (the actual test on the real machine cannot focus on input).
            // OutlinedTextField comes with complete semantics and focus management, making it a more standardized choice.
            OutlinedTextField(
                value = fieldValue,
                onValueChange = { value ->
                    // The old project uses the layout's `android:maxLength` to hard truncate, and the equivalent treatment is done here.
                    // Only truncate when "new characters exceed the limit" to avoid long text pasted by the user.
                    // Even the deletion operation is swallowed up.
                    fieldValue = if (value.text.length > maxLength) {
                        value.copy(text = value.text.take(maxLength))
                    } else {
                        value
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { focusState ->
                        // Select the full text when you first get focus: then enter it and the entire paragraph will be replaced.
                        // New content will not be appended to the original value.
                        if (focusState.isFocused && !hasSelectedOnce) {
                            hasSelectedOnce = true
                            fieldValue = fieldValue.copy(
                                selection = TextRange(0, fieldValue.text.length),
                            )
                        }
                    },
                placeholder = {
                    Text(
                        text = placeholder,
                        fontSize = 16.sp,
                        color = NIMTheme.colors.onSurfaceVariant,
                    )
                },
                textStyle = TextStyle(
                    fontSize = 16.sp,
                    color = NIMTheme.colors.onSurface,
                ),
                supportingText = {
                    // The upper limit of word count is consistent with the old project `12/30` count.
                    Text(
                        text = "${text.length}/$maxLength",
                        fontSize = 12.sp,
                        color = NIMTheme.colors.onSurfaceVariant,
                    )
                },
                singleLine = false,
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SheetButton(
                    text = stringResource(R.string.team_setting_edit_cancel),
                    filled = false,
                    enabled = true,
                    modifier = Modifier.weight(1f),
                    onClick = onDismiss,
                )
                SheetButton(
                    text = stringResource(R.string.team_setting_edit_save),
                    filled = true,
                    enabled = canSave,
                    modifier = Modifier.weight(1f),
                    onClick = { onConfirm(text.trim()) },
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
