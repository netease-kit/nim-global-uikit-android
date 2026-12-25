package com.netease.yunxin.kit.im.chat.ui.media

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.R as ChatCoreRes
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.im.chat.R

/**
 * take pictures / Select pop-up window at the bottom of the video。
 *
 * User 2026-12-24：Change style to old project `BottomChoiceDialog`：
 * - Transparent bottom + two separate white 12dp rounded corner cards（option group / Cancel）
 * - per line 42dp、14sp Center text，between options 1dp dividing line
 * - left and right 12dp、bottom 30dp；Spacing between option group and cancel button 12dp
 * - Title no longer used、Drag strip and large white sheet background
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatCaptureChoiceSheet(
    onDismiss: () -> Unit,
    onTakePhoto: () -> Unit,
    onRecordVideo: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = NIMTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        scrimColor = NIMTheme.DialogScrim,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 12.dp, end = 12.dp, bottom = 30.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface),
            ) {
                CaptureChoiceRow(
                    label = stringResource(R.string.chat_action_take_photo),
                    onClick = onTakePhoto,
                )
                ChoiceDivider()
                CaptureChoiceRow(
                    label = stringResource(R.string.chat_attach_video),
                    onClick = onRecordVideo,
                )
            }
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface),
            ) {
                CaptureChoiceRow(
                    label = stringResource(ChatCoreRes.string.nim_common_cancel),
                    onClick = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun CaptureChoiceRow(
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = NIMTheme.colors.onSurface,
        )
    }
}

@Composable
private fun ChoiceDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(NIMTheme.colors.divider),
    )
}
