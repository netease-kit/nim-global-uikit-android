/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.list

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.log.NIMLog
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics

/**
 * Group message has been read**progress loop**。
 *
 * ## What corresponds to old projects?
 *
 * old project `chat_base_message_view_holder.xml` inside `readProcess` It is customized View
 * （`ChatBaseMessageViewHolder:931-938` tune `setProcess(ack/all)`）。
 * For new projects Compose `Canvas` Equivalent realization。
 *
 * ## Why wasn’t the design draft drawn?
 *
 * Design draft `413:2549` Only painted「Read completed」green double tick，No progress loop。
 * But the old engineering group chat is「Partially read」Displays a ring instead of a tick —— Both are**different status**，
 * Not two colors of one icon。
 *
 * | Status | old project | new project |
 * | --- | --- | --- |
 * | Partially read | circular progress | This component |
 * | All read | `ic_message_read` | `icons.messageRead`（Already） |
 *
 * User 2026-12-14 Confirm：「circular progress + Done icon」，Colors and icons are from the new project。
 *
 * ## painting method
 *
 * User 2026-12-15 Confirmation sample：green outer ring + Internal fan filling，Circular progress arcs are no longer drawn。
 * - outer ring：`colors.success` green hollow ring
 * - internal：Sectors of the same color，from 12 Fill clockwise in point direction，Unfilled areas are transparent
 * - Transparent gaps remain between outer ring and inner sectors，Consistent with the confirmation sample
 *
 * Sector proportions are strictly used `readCount / (readCount + unReadCount)`，0% Show only green hollow rings，
 * Partially read displays green filled sectors corresponding to the proportion，All read switches to a green double check。
 *
 * @param progress read ratio 0f..1f。The caller is responsible clamp
 */
@Composable
internal fun ReadProgress(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    val progressColor = ChatMetrics.ReadStatusColor

    Canvas(
        modifier = modifier
            .size(ChatMetrics.ReadProgress.SIZE)
            // Pure decoration：The progress itself has no readable text，
            // give it a「Group message read progress」The semantics of are provided uniformly by the outer row
            .clearAndSetSemantics {},
    ) {
        val stroke = ChatMetrics.ReadProgress.STROKE.toPx()
        // Stroke is**center**drawn on the radius，Therefore, the radius should be reduced by half the line width.，
        // Otherwise, the outer edge will be cut in half by the canvas.（The upper side of the ring looks thinner than the lower side.）
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)

        // All unfinished status retains a green outer ring，No background color is used in unread areas。
        drawArc(
            color = progressColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )

        // The sectors and the inner edge of the outer ring are reserved 1dp transparent spacer（16dp The radius of the sector within the canvas is 5.5dp）。
        // use Fill + useCenter=true Fill pie sectors，Instead of just drawing an arc along the circumference。
        val sectorInset = stroke + 1.dp.toPx()
        val sectorSize = Size(size.width - 2f * sectorInset, size.height - 2f * sectorInset)
        if (clamped > 0f) {
            drawArc(
                color = progressColor,
                startAngle = -90f,
                sweepAngle = 360f * clamped,
                useCenter = true,
                topLeft = Offset(sectorInset, sectorInset),
                size = sectorSize,
                style = Fill,
            )
        }
    }
}

/**
 * Calculate group message read progress。
 *
 * ## Why extract it into a pure function?
 *
 * All three boundaries will go wrong，And all behave as「The numbers on the interface are wrong」instead of crashing：
 *
 * | input | correct result | The results of common mistakes |
 * | --- | --- | --- |
 * | read=0, unread=0 | `0f`（show hollow ring） | `0/0` → NaN → Can't draw a circle |
 * | read=0, unread=8 | `0f`（show hollow ring） | sentenced null → Don't show，Users think it has no function |
 * | read=-1（unknown） | `0f`（Show green hollow ring，Waiting for the receipt data to be completed） | Silent and not displayed，Users thought the function was not connected |
 *
 * @return 0f..1f progress。The group message icon cannot disappear because the receipt data has not been completed.。
 */
internal fun teamReadProgress(readCount: Int, unReadCount: Int): Float? {
    // -1 = Haven't checked yet（or query failed）。Align old projects ChatBaseMessageViewHolder
    // `all = ack + unAck; if (all > 0) Just show`：unknown/Failure does not draw a green hollow ring，
    // Return null let ReadStatusIcon Hide badge，avoid putting「Not found」Misrepresented as「0 People have read」。
    if (readCount < 0 || unReadCount < 0) return null

    val total = readCount + unReadCount
    // total number of people <= 0（Just created the group / Member data is not synchronized / No receipt data on the server side）Also not displayed。
    if (total <= 0) return null

    return readCount.toFloat() / total
}

/**
 * Read status icon（Single chat double hook / Group chat progress loop）。
 *
 * ## why from `SelfStatus` Take it out
 *
 * Group chat branch `SelfStatus` of `when` Nested into 6 layer（code_guard upper limit 5）。
 * After extracting independent components：`SelfStatus` only care「Sending / failed / success」Three states，
 * 「What does reading look like after success?」return component。
 *
 * Solve a hidden danger by the way：of these two branches**Sizes must be consistent**（16dp），
 * It’s easier to write them separately if one is changed and the other is not.，Shown as「The message line jumps when the progress ring and double hook are switched.」。
 * The dimensions are now in this file，If you change one place, you can see another place。
 *
 * @param isTeam Group chat progress loop；Single chat also follows the small green circle（2026-12-22 Unify with group chat）
 * @param isRead Private chat：Has the other party read it?
 * @param readCount group chat：Number of people who have read
 * @param unReadCount group chat：Number of people who have not read
 * @param onClick Group chat click to view details。null = Not to be clicked
 */
@Composable
internal fun ReadStatusIcon(
    isTeam: Boolean,
    isRead: Boolean,
    readCount: Int,
    unReadCount: Int,
    onClick: (() -> Unit)? = null,
) {
    if (isTeam) {
        val progress = teamReadProgress(readCount, unReadCount)
        if (progress == null) {
            // ⚠️ Here it turns out to be `?: return` Exit silently ——
            // User feedback「Can't see read」，The reason why the code layer cannot find out is because of this silence。
            // readCount=-1 represent「No data found yet」，is the most common「Don't show」Reason：
            //   - syncTeamReadCounts Didn't run（Not a group / Number of people exceeds limit / No messages sent by myself）
            //   - Query returns empty（Historical news is not open readReceiptEnabled）
            //   - applyReadCounts of key Not right
            NIMLog.d(
                "ReadStatusIcon",
                "hide read status: readCount=$readCount unReadCount=$unReadCount",
            )
            return
        }
        val clickModifier = if (onClick != null) {
            Modifier.clickable(onClick = onClick)
        } else {
            Modifier
        }
        if (progress >= 1f) {
            Icon(
                imageVector = NIMTheme.icons.messageRead.resolve(),
                contentDescription = stringResource(R.string.chat_msg_all_read),
                tint = ChatMetrics.ReadStatusColor,
                modifier = Modifier
                    .size(ChatMetrics.Row.READ_ICON_SIZE)
                    .then(clickModifier),
            )
        } else {
            ReadProgress(progress = progress, modifier = clickModifier)
        }
        return
    }

    // Private chat：Use small green circles consistent with group chats（ReadProgress outer ring + Internal sector）。
    // 2026-12-22 The user clearly requires that the read and unread mark of single chat should be consistent with the small green circle of group chat.，
    // The old double tick icon is no longer used（see PRD-016）。
    //
    // Single chat with only one other person：Unread progress 0（green hollow ring）、Read progress 1（green done icon）。
    // Single chat does not provide read details page，onClick Hengwei null，So don’t hang on the click。
    val progress = if (isRead) 1f else 0f
    if (progress >= 1f) {
        Icon(
            imageVector = NIMTheme.icons.messageRead.resolve(),
            contentDescription = stringResource(R.string.chat_msg_read),
            tint = ChatMetrics.ReadStatusColor,
            modifier = Modifier.size(ChatMetrics.Row.READ_ICON_SIZE),
        )
    } else {
        ReadProgress(progress = progress)
    }
}
