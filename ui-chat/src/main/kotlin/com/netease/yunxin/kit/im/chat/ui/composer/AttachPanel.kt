/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.composer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import com.netease.yunxin.kit.im.chat.R
import com.netease.yunxin.kit.im.chat.ui.ChatMetrics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier

/**
 * Options for attachment panel.
 *
 * Use enumerations in the same way as `LongPressAction`: the compiler will force all branches to be processed when adding or deleting in the future.
 *
 * ## Three grids (2026-12-07 user specified)
 *
 * The user gave three icons (`shoot` / `file` / `video call`). This issue will do these three icons:
 *
 * | grid | disposal | basis |
 * | --- | --- | --- |
 * | Take photos | ✅ Keep | List [Basics] "More panels - Take photos" |
 * | File | ✅ Reserved | List [Basic] "FILE File" |
 * | Video call | ✅ Made in this issue | User explicitly requested on 2026-12-07, the icon has been provided |
 *
 * Location, guessing, notifications, etc. are still not done according to the v4 cropping list.
 */
enum class AttachAction {
    /**
     * Photo album (select pictures/videos).
     *
     * Use the `common-picturechoose` module of the old project (internally
     * `io.github.lucksiege:pictureselector:v3.11.2`).
     */
    Album,

    /** System file selector*/
    File,
}

/*
 * ⚠️ 2026-12-10 Removed two items (users requested "more area panels to remove the audio and video call button and photo button")
 *
 * | Original item | Why removed | Where is the entrance |
 * |---|---|---|
 * | `Camera` (take pictures) | User requested to remove more panels | Camera icon on the left side of the input field (`Composer.onAttachClick`) |
 * | `VideoCall` (video call) | User requested to move out more panels | Audio/video call button on the right side of the title bar (`ChatHeader.showCallActions`) |
 *
 * This way the entrance is more intuitive: taking pictures is a high-frequency operation → the input field is visible at a glance;
 * Calling is a session-level operation → title bar (consistent with industry IM).
 * More panels only leave low-frequency attachments such as "Album + File".
 */

/**
 * "Plus sign" pops up the attachment panel.
 *
 * ## Format (2026-12-07 adjusted according to user requirements)
 *
 * ```
 * ┌──────────────────────────────────────┐
 * │ ┌────┐ ┌────┐ ┌────┐ │ Grid 64×64 Rounded Corners 20
 * │ │ 📷 │ │ 📄 │ │ 📹 │ │ Icon 36×36 Centered
 * │ └────┘ └────┘ └────┘ │
 * │ Take photos, documents, video calls │ Copywriting 14sp **Centered**, 6 from the grid
 * └───────────────────────────────────────┘
 * ```
 *
 * ## Why is the height no longer fixed 280
 *
 * It turns out that 280 is fixed so that "the input field position does not jump after clicking the plus sign." But this issue only has **one line** and three boxes,
 * Fixed 280 will leave a large blank space, and the user clearly requires "reserve space to display only two rows of buttons."
 * Now it is changed to **height based on content** (one line), and the top and bottom padding are halved.
 *
 * ## Icon source
 *
 * The three icons are extracted from the SVG original text provided by user 2026-12-07
 * (`icon/shoot.svg` / `icon/file.svg` / `icon/video call.svg`), not a hand-drawn approximation.
 * The icon comes with a `64×64` `#F0F2F5` base plate with 20 rounded corners, but **the base plate is drawn by this component**——
 * Because the background color must use `NIMTheme.colors.surfaceVariant` to follow the skin and cannot be burned into the graphics.
 *
 * @param onPick Select an option
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AttachPanel(
    onPick: (AttachAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val m = ChatMetrics.AttachPanel
    val colors = NIMTheme.colors

    // Keep a maximum of two rows in height and adapt it to the actual number of rows required on the current page:
    // 1 row = single row height, 2 rows = two rows height; after more than two rows, the page will slide horizontally.
    val actions = AttachAction.entries
    val columnsPerRow = m.COLUMNS_PER_ROW
    val perPage = columnsPerRow * m.ROWS_PER_PAGE
    val pageCount = ((actions.size + perPage - 1) / perPage).coerceAtLeast(1)
    val pagerState = rememberPagerState(pageCount = { pageCount })
    val currentPageItemCount = actions
        .drop(pagerState.currentPage * perPage)
        .take(perPage)
        .size
    val currentRows = ((currentPageItemCount + columnsPerRow - 1) / columnsPerRow)
        .coerceIn(1, m.ROWS_PER_PAGE)
    val pageHeight = m.pageHeightFor(currentRows)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = colors.surface,
                shape = RoundedCornerShape(
                    topStart = m.CORNER,
                    topEnd = m.CORNER,
                    // The bottom is close to the bottom edge of the screen, without rounded corners.
                    bottomStart = 0.dp,
                    bottomEnd = 0.dp,
                ),
            )
            // ✅ The upper and lower padding is halved (user 2026-12-07: "The distance between the button and the input box is halved")
            // Original PADDING_V = 10 → 5
            .padding(horizontal = m.PADDING_H, vertical = m.PADDING_V),
    ) {
        HorizontalPager(
            state = pagerState,
            // The height of the current page is based on the actual number of rows; two rows is the maximum limit and will not exceed the two-row space.
            modifier = Modifier
                .fillMaxWidth()
                .height(pageHeight),
            verticalAlignment = Alignment.Top,
        ) { page ->
            AttachPage(
                actions = actions,
                page = page,
                onPick = onPick,
            )
        }

        // The indicator is only displayed when there is more than one page (user: "If you need to slide the display, display the page indicator at the bottom")
        if (pagerState.pageCount > 1) {
            Spacer(modifier = Modifier.height(m.INDICATOR_TOP_GAP))
            PageIndicator(
                pageCount = pagerState.pageCount,
                currentPage = pagerState.currentPage,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(modifier = Modifier.height(m.INDICATOR_BOTTOM_GAP))
        }
    }
}

/**
 * One page attachment grid: fixed two rows.
 *
 * ## Why use fixed row height + manual row breaking instead of LazyVerticalGrid
 *
 * The height of `LazyVerticalGrid` in `HorizontalPager` is not easy to determine (it needs to scroll),
 * And we only need **two lines** to calculate it directly and it is more controllable:
 * Capacity of each page = number of columns × 2, items with more than two rows will automatically fall to the next page.
 */
@Composable
private fun AttachPage(
    actions: List<AttachAction>,
    page: Int,
    onPick: (AttachAction) -> Unit,
) {
    val m = ChatMetrics.AttachPanel
    val columnsPerRow = m.COLUMNS_PER_ROW
    val perPage = columnsPerRow * m.ROWS_PER_PAGE
    val slice = actions.drop(page * perPage).take(perPage)

    // The width of the grid is fixed (the user requested "fixed size"), so the spacing must be calculated based on the available width.
    // BoxWithConstraints can be used to get the actual width; `spacedBy` only accepts constant dp.
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        // A maximum of 4 cells can be placed in each row, and the spacing is calculated based on the standard value of "full 4 cells" and does not change with the actual number of cells in the row.
        // In this way, the spacing between grid 2 and grid 4 is consistent (user 2026-12-10: "Scale 2 should be left aligned").
        val rowGap = ChatMetrics.AttachPanel.rowGapFor(maxWidth, columnsPerRow)

        val rowCount = ((slice.size + columnsPerRow - 1) / columnsPerRow)
            .coerceIn(1, m.ROWS_PER_PAGE)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(m.ROW_GAP),
        ) {
            for (rowIndex in 0 until rowCount) {
                val rowItems = slice.drop(rowIndex * columnsPerRow).take(columnsPerRow)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(m.CELL_SIZE + m.LABEL_GAP + m.LABEL_HEIGHT),
                    // ✅ Left alignment + fixed spacing (2026-12-10 user correction)
                    //
                    // Previous version used `SpaceBetween`: correct when 4 cells are filled, but only 2 cells
                    // It will become "the first square is on the left and the last square is on the right", leaving a huge gap in the middle.
                    //
                    // User: "Shouldn't 4 be aligned to the left?"
                    //
                    // Now: The grid is arranged sequentially from the left according to `spacedBy(rowGap)`,
                    // Leave the excess space on the right side **blank** and no longer push the grid apart.
                    horizontalArrangement = Arrangement.spacedBy(rowGap),
                    verticalAlignment = Alignment.Top,
                ) {
                    rowItems.forEach { action ->
                        AttachCell(
                            icon = action.icon(),
                            label = stringResource(action.labelRes()),
                            onClick = { onPick(action) },
                        )
                    }
                }
            }
        }
    }
}

/** Page indicator: a row of small dots, the current page is solid*/
@Composable
private fun PageIndicator(
    pageCount: Int,
    currentPage: Int,
    modifier: Modifier = Modifier,
) {
    val m = ChatMetrics.AttachPanel
    val colors = NIMTheme.colors
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(m.INDICATOR_GAP),
    ) {
        repeat(pageCount) { index ->
            val active = index == currentPage
            Box(
                modifier = Modifier
                    .size(
                        width = if (active) m.INDICATOR_ACTIVE_W else m.INDICATOR_DOT,
                        height = m.INDICATOR_DOT,
                    )
                    .background(
                        color = if (active) colors.primary else colors.surfaceVariant,
                        shape = RoundedCornerShape(m.INDICATOR_DOT / 2),
                    ),
            )
        }
    }
}

/**
 * Single attachment grid: rounded square + copy below.
 *
 * ## Text must be explicitly centered
 *
 * `Modifier.width(CELL_SIZE)` just supports the **layout width** of Text to 64,
 * The text itself is still `TextAlign.Start`, so it is visually attached to the left - `textAlign = Center` must be added.
 */
@Composable
private fun AttachCell(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val m = ChatMetrics.AttachPanel
    val colors = NIMTheme.colors

    Column(
        modifier = Modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // ## ⚠️ Don’t add background here (2026-12-08 user pointed out)
        //
        // The user's original words: "The icon I gave you already has a background, so just display the icon according to the current size.
        // You don’t need to set a background separately.”
        //
        // Empirical evidence: The first line of `shoot.svg` is
        // ```xml
        // <rect width="64" height="64" rx="20" fill="#F0F2F5"/>
        // ```
        // That is, the icon** comes with a box** of 64×64, rounded corners 20, and gray background #F0F2F5.
        //
        // I used `Box(64dp).background(surfaceVariant, rounded corner 20)` on the outside before.
        // The two layers completely overlap - not only is it redundant, but it also adds to the transparency of the icon's own background color,
        // Dirty edges appear on edge anti-aliasing.
        //
        // So here it is rendered directly at the original size of 64, without any background or additional padding.
        //
        // ⚠️ You can’t tint either: the icon comes with a `#F0F2F5` background color.
        // Dying the entire image to onSurface will also dye the bottom (the same pitfall as the demonstrated delete icon).
        // ⚠️ There must be a fixed-size Box outside as a hard constraint.
        //
        // Just adding `.size(64)` to Icon is not enough: Icon will be obtained in Column
        // The constraint of "minimum width 0 / maximum width = parent width", the image is full according to aspectRatio,
        // The actual measurement was pulled to about 100dp/piece (three connected to form a complete gray band of 304dp).
        //
        // `requiredSize` will **override the parent constraint** and make it truly 64×64.
        Box(
            modifier = Modifier.requiredSize(m.CELL_SIZE),
            contentAlignment = Alignment.Center,
        ) {
            // File/album and other icons come with a 64dp base plate and are displayed according to the original size of the grid;
            // Icons without a baseboard are still centered within the 64dp grid by the imageVector's own size.
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier.requiredSize(m.CELL_SIZE),
            )
        }
        Box(modifier = Modifier.height(m.LABEL_GAP))
        Text(
            text = label,
            fontSize = m.LABEL_FONT_SIZE.sp,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
            // No width limit: The four Chinese characters for "video call" are wider than 64, and will be truncated if the width is limited.
        )
    }
}

/** The icon corresponding to the option (read NIMTheme, must be Composable)*/
@Composable
private fun AttachAction.icon(): ImageVector = when (this) {
    // Album icon: Geometry comes from old project `fun_ic_chat_input_more_album.png` pixel by pixel inverse solution
    AttachAction.Album -> NIMTheme.icons.attachAlbum.resolve()
    AttachAction.File -> NIMTheme.icons.attachFile.resolve()
}

/** Copywriting resources corresponding to the options*/
private fun AttachAction.labelRes(): Int = when (this) {
    AttachAction.Album -> R.string.chat_attach_album
    AttachAction.File -> R.string.chat_attach_file
}
