/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.os.demo.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect

/**
 * Root header bar (conversation list/address book/shared settings).
 *
 * Specifications (design draft `.navbar`):
 * - height 56
 * - horizontal padding 20
 * - Title 32sp/SemiBold, side **start**
 * - Right action icon 24dp, on the **end** side
 *
 * ⚠️ Use `start`/`end` instead of `left`/`right` - in Arabic, the title will be automatically moved to the right and the action icon will be automatically moved to the left.
 *
 * @param title title (the three root pages use `NIMTheme.typography.titleLarge`)
 * @param content Right action area (Compose specification requires the trailing lambda to be named content)
 */
@Composable
fun RootNavBar(
    title: String,
    modifier: Modifier = Modifier,
    // Compose specification: The trailing @Composable lambda parameter should be named `content`
    content: @Composable RowScope.() -> Unit = {}
) {
    val colors = NIMTheme.colors
    val spacing = NIMTheme.spacing

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(spacing.navBarHeight)
            .background(colors.surface)
            .padding(horizontal = spacing.navBarPaddingH),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Title: Start side, 32sp title
        //
        // ⚠️ **Don’t add `weight`** to the title.
        //
        // The previous writing method was title `weight(1f, fill=false)` + action area `weight(1f)`,
        // I thought it was "the title is wide based on content, and the action area takes the rest." In fact, `weight` allocates parent space according to **weight**:
        // The two 1fs each occupy half, and the action area only takes up the right half of the screen.
        // So its `Alignment.End` also stops in the middle of the screen——
        // The measured plus sign is **121dp** from the right edge (the design draft should be 20dp), which is seriously to the left.
        //
        // The correct approach: no weight for the title (naturally based on the content width),
        // The action area uses `weight(1f)` to occupy all remaining space, so that `Alignment.End` can be truly attached to the right.
        Text(
            text = title,
            style = NIMTheme.typography.titleLarge,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        // Action on the right: Eat all the remaining space, and the content is by end
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

/**
 * Headbar action button: 24dp icon + borderless circular click feedback.
 *
 * Not declared as a `RowScope` extension - the call point is usually within the `actions` lambda of `RootNavBar`,
 * There is already a Row scope there, but it also needs to be able to be used independently elsewhere.
 */
@Composable
fun NavBarAction(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    /*Position callback (root coordinates). The pop-up window needs to pop up next to the button, so you need to know where the button is.*/
    onBoundsChanged: ((Rect) -> Unit)? = null,
) {
    val colors = NIMTheme.colors
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .size(NIMTheme.spacing.touchTargetSize)
            .then(
                if (onBoundsChanged == null) {
                    Modifier
                } else {
                    Modifier.onGloballyPositioned { onBoundsChanged(it.boundsInRoot()) }
                },
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        NIMIcon24(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = colors.onSurface
        )
    }
}
