/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.ui.screen

import android.content.Context
import android.widget.Toast

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.netease.yunxin.kit.chatcore.sdk.NIMUserService
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.os.demo.R
import com.netease.yunxin.kit.chatcore.ui.component.NIMSecondaryNavBar

/**
 * Profile editing page.
 *
 * Align the old project `EditUserInfoActivity`:
 * - Signature can be up to 50 characters
 * - Mobile phone number up to 11 digits, use phone keypad
 * - The email address can be up to 30 characters, use the email keyboard and verify the format
 *
 * Save and update only the current field through [NIMUserService.updateCurrentUser]. After success, it will be refreshed and echoed by the Profile page.
 */
@Composable
fun ProfileEditScreen(
    field: String,
    onBack: () -> Unit,
) {
    val colors = NIMTheme.colors
    val context = LocalContext.current
    val currentUser by NIMUserService.currentUser.collectAsStateWithLifecycle()
    val editField = remember(field) { ProfileEditField.fromKey(field) }
    val initialValue = remember(currentUser, editField) {
        when (editField) {
            ProfileEditField.SIGNATURE -> currentUser?.signature.orEmpty()
            ProfileEditField.MOBILE -> currentUser?.mobile.orEmpty()
            ProfileEditField.EMAIL -> currentUser?.email.orEmpty()
        }
    }
    var text by remember(editField) { mutableStateOf(initialValue) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .imePadding(),
    ) {
        NIMSecondaryNavBar(
            title = titleOf(editField),
            onBack = onBack,
            actions = {
                val canSave = !saving && text != initialValue
                if (saving) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(20.dp),
                        strokeWidth = 2.dp,
                        color = colors.primary,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.profile_edit_done),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (canSave) colors.primary else colors.onSurfaceVariant,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .clickable(enabled = canSave) {
                                val trimmed = text.trim()
                                if (editField == ProfileEditField.EMAIL &&
                                    !isValidEmail(trimmed)
                                ) {
                                    errorMessage = context.getString(R.string.profile_email_invalid)
                                    return@clickable
                                }
                                errorMessage = null
                                saving = true
                                NIMUserService.updateCurrentUser(
                                    field = editField.sdkField,
                                    value = trimmed,
                                ) { ok, _ ->
                                    saving = false
                                    if (ok) {
                                        toast(context, R.string.profile_edit_saved)
                                        onBack()
                                    } else {
                                        errorMessage = context.getString(R.string.profile_edit_failed)
                                    }
                                }
                            },
                    )
                }
            },
        )

        ProfileEditTextField(
            value = text,
            onValueChange = { next ->
                text = next
                errorMessage = null
            },
            hint = editFieldHint(editField),
            maxLength = editField.maxLength,
            keyboardType = when (editField) {
                ProfileEditField.MOBILE -> KeyboardType.Phone
                ProfileEditField.EMAIL -> KeyboardType.Email
                ProfileEditField.SIGNATURE -> KeyboardType.Text
            },
            singleLine = editField != ProfileEditField.SIGNATURE,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        )

        Text(
            text = stringResource(R.string.profile_edit_max_count, editField.maxLength),
            style = NIMTheme.typography.caption,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp),
        )

        if (errorMessage != null) {
            Text(
                text = errorMessage.orEmpty(),
                style = NIMTheme.typography.caption,
                color = colors.error,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun ProfileEditTextField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    maxLength: Int,
    keyboardType: KeyboardType,
    singleLine: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = NIMTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(if (singleLine) 48.dp else 120.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        if (value.isEmpty()) {
            Text(
                text = hint,
                fontSize = 16.sp,
                color = colors.inputHint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = { onValueChange(it.take(maxLength)) },
            textStyle = TextStyle(
                fontSize = 16.sp,
                color = colors.onSurface,
                textAlign = TextAlign.Start,
            ),
            singleLine = singleLine,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private enum class ProfileEditField(val key: String, val maxLength: Int) {
    SIGNATURE("signature", 50),
    MOBILE("mobile", 11),
    EMAIL("email", 30);

    val sdkField: NIMUserService.EditableField
        get() = when (this) {
            SIGNATURE -> NIMUserService.EditableField.SIGNATURE
            MOBILE -> NIMUserService.EditableField.MOBILE
            EMAIL -> NIMUserService.EditableField.EMAIL
        }

    companion object {
        fun fromKey(key: String): ProfileEditField =
            entries.firstOrNull { it.key == key } ?: SIGNATURE
    }
}

@Composable
private fun titleOf(field: ProfileEditField): String = stringResource(
    when (field) {
        ProfileEditField.SIGNATURE -> R.string.profile_signature
        ProfileEditField.MOBILE -> R.string.profile_mobile
        ProfileEditField.EMAIL -> R.string.profile_email
    },
)

@Composable
private fun editFieldHint(field: ProfileEditField): String = stringResource(
    when (field) {
        ProfileEditField.SIGNATURE -> R.string.profile_signature_hint
        ProfileEditField.MOBILE -> R.string.profile_mobile_hint
        ProfileEditField.EMAIL -> R.string.profile_email_hint
    },
)

private fun toast(context: Context, messageRes: Int) {
    Toast.makeText(context, messageRes, Toast.LENGTH_SHORT).show()
}

private fun isValidEmail(value: String): Boolean =
    value.isEmpty() || value.matches(
        Regex("^\\\\w+([-+.]\\\\w+)*@\\\\w+([-.]\\\\w+)*\\\\.\\\\w+([-.]\\\\w+)*$"),
    )
