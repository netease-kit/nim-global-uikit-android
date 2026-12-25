/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.ui.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netease.yunxin.kit.chatcore.R
import com.netease.yunxin.kit.chatcore.theme.NIMTheme
import com.netease.yunxin.kit.chatcore.theme.token.resolve
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Universal placeholder/status component for list pages.
 *
 * ## Why put it in chatcore
 *
 * "Loading/Loading failed/Empty/Clear button" will appear on **every list page**
 * (Group member list, people selector, subsequent conversation search, etc.).
 *
 * Each module (ui-chat / ui-contact) cannot depend on each other, so:
 * - Copy each → `code_guard` to `DuplicatedFunction`, and change the style in many places;
 * - Put it into chatcore → Define it in one place and it can be used by both modules.
 *
 * ## 2026-12-16: Loading was changed to the same dynamic effect as the session list, and was precipitated into a common status component for the entire project.
 *
 * User: "Use the loading animation of the session list as the general loading effect of the project and the page error effect.
 * Extract it as a common component so that other pages can directly reuse it."
 *
 * - Loading: [NIMListLoading] / [NIMLoadingState] Use "Loading" + three dots that jump in sequence
 *   (Original `ConversationListContent.LoadingView` animation, code migrated from ui-conversation here);
 * - Loading failed: [NIMStateView] / [NIMErrorState] Use "icon + title + description + retry button"
 *   (Original `ConversationListContent.StateView` layout, code migrated from ui-conversation here);
 * - Empty state: Same as [NIMStateView], the text is passed in by the caller.
 */

// ─────────────────────────────────────────────────────────────
// Loading: text + three dots that jump in sequence (same style as conversation list)
// ─────────────────────────────────────────────────────────────

/** Number of points */
private const val DOT_COUNT = 3

/** single point diameter */
private val DOT_SIZE = 4.dp

/** The duration of the entire animation round (milliseconds) */
private const val DOT_PERIOD_MS = 1200

/** The proportion of time each point spends in a complete cycle jumping, and the rest of the time is stationary */
private const val DOT_ACTIVE = 0.45f

/** Point jitter amplitude: 3dp is enough to be perceived without moving the visual center of gravity of the entire row upward. */
private val DOT_BOUNCE = 3.dp

/** The spacing between text and dots (designed to be slightly smaller than the kerning, so that the dots look like a continuation of the text) */
private val DOT_TEXT_GAP = 6.dp

/** spacing between points */
private val DOT_GAP = 3.dp

/**
 * Universal "loading" animation: text + three dots that jump in sequence.
 *
 * ## Description
 *
 * - Three points share an infinite loop animation, with a total period of [DOT_PERIOD_MS];
 * - Each point is staggered by 1/N periods (see [bounceOffset]) to form a "wave";
 * - Each point is in a cycle: it rises quickly first, then falls back, and remains stationary for the rest of the time - the three points will not rise and fall at the same time;
 * - Use `translateY` for lifting instead of changing the size to avoid layout jitter;
 * - Use `LocalInspectionMode` to determine the preview/test environment. No animation will be run there, but a static intermediate state.
 *
 * @param modifier layout modifier (default only covers the content of this line; use [NIMLoadingState] to center the entire page)
 * @param text copywriting; the default resource is `state_loading` (five languages ​​"loading")
 * @param textColor text and dot color; default `onSurfaceVariant` (the same color as the "Loading" text, the three dots are text continuation)
 */
@Composable
fun NIMLoading(
    modifier: Modifier = Modifier,
    text: String? = null,
    textColor: Color = NIMTheme.colors.onSurfaceVariant,
) {
    val inspection = LocalInspectionMode.current

    // A shared infinite animation, the value range 0f..1f represents "the progress of this round of beating"
    val progress = if (inspection) {
        null
    } else {
        val transition = rememberInfiniteTransition(label = "nim-loading")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(DOT_PERIOD_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "nim-loading-progress",
        )
    }

    val density = LocalDensity.current
    val bouncePx = with(density) { DOT_BOUNCE.toPx() }
    val loadingText = text ?: stringResource(R.string.state_loading)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = loadingText,
            style = NIMTheme.typography.caption,
            color = textColor,
        )

        Spacer(Modifier.size(DOT_TEXT_GAP))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DOT_GAP),
        ) {
            repeat(DOT_COUNT) { index ->
                val y = if (progress == null) {
                    // Preview state: lift the middle point (static gesture)
                    if (index == 1) -bouncePx else 0f
                } else {
                    bounceOffset(
                        progress = progress.value,
                        index = index,
                        amplitude = bouncePx,
                    )
                }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(0, y.roundToInt()) }
                        .size(DOT_SIZE)
                        .background(textColor, CircleShape),
                )
            }
        }
    }
}

/**
 * Calculate how many pixels the [index]th point should currently be moved up (negative values = up).
 *
 * Divide the entire cycle into equal-length segments based on points, and the i-th point performs a "rise-and-fall" in its own segment.
 * Stops at 0 the rest of the time.In this way, the three points jump in sequence instead of neatly together.
 *
 * @return 0f means staying still and sticking to the baseline; -amplitude means jumping to the highest level
 */
private fun bounceOffset(progress: Float, index: Int, amplitude: Float): Float {
    // Map the global progress of 0..1 to "the fragment where this point is located"
    val local = ((progress * DOT_COUNT - index) % DOT_COUNT).let {
        if (it < 0f) it + DOT_COUNT else it
    }
    // The first DOT_ACTIVE ratio of the clip is used to jump, and the back remains stationary
    if (local > DOT_ACTIVE) return 0f
    // 0..1 normalized to jump phase of 0..1
    val t = local / DOT_ACTIVE
    // sin curve: 0 → 1 → 0, symmetrical and soft rise and fall
    return -amplitude * sin(t * Math.PI).toFloat()
}

/**
 * "Loading" is centered on the entire page.
 *
 * The loading animation is the same as the conversation list "text + three jumping dots", and the default copy is `state_loading`.
 *
 * @param modifier External layout modifier, internally `fillMaxSize` will be superimposed first
 * @param text Custom loading copy; if empty, get resource `state_loading`
 */
@Composable
fun NIMLoadingState(
    modifier: Modifier = Modifier,
    text: String? = null,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        NIMLoading(text = text)
    }
}

// ─────────────────────────────────────────────────────────────
// Empty state/error state: icon + title + description + button
// ─────────────────────────────────────────────────────────────

/**
 * The empty state/error state share the same skeleton (common to all projects).
 *
 * Design draft `.state` (original conversation list `StateView`, migrated to chatcore on 2026-12-16):
 * - Vertically centered, left and right padding 48, text-align center
 * - Icon `.st-ic`: 64×64 round, light gray background (`surfaceVariant`), spacing 20 below
 * - Title `.st-t`: 17sp/600
 * - Description `.st-s`: 13sp, secondary color, maximum width 250
 * - Button `.st-btn`: height 42, capsule rounded corners, `onSurface` bottom + `surface` font 15sp, top spacing 24
 *
 * @param title title (such as "Loading failed" "No session")
 * @param subtitle description text (such as "Please check the network and try again")
 * @param actionText Displays the bottom button when it has a value (such as "Retry")
 * @param onAction click button; valid only when [actionText] is not empty
 * @param modifier External layout modifier, internally `fillMaxSize` will be superimposed first
 */
@Composable
fun NIMStateView(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = NIMTheme.colors

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Icon container: 64dp round light base
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(colors.surfaceVariant, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                // Use the speech bubble icon in the theme as a placeholder, which is consistent with the semantics of "message"
                Icon(
                    imageVector = NIMTheme.icons.tabChat.resolve(),
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(28.dp),
                )
            }

            Text(
                text = title,
                style = NIMTheme.typography.title.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 20.dp),
            )
            Text(
                text = subtitle,
                style = NIMTheme.typography.caption,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .widthIn(max = 250.dp),
            )

            if (actionText != null && onAction != null) {
                Box(
                    modifier = Modifier
                        .padding(top = 24.dp)
                        .height(42.dp)
                        .background(colors.onSurface, NIMTheme.shapes.pill)
                        .clickable(onClick = onAction)
                        .padding(horizontal = 26.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = actionText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.surface,
                    )
                }
            }
        }
    }
}

/**
 * Universal "loading failed" status: Centered on the entire page, with a retry button.
 *
 * The copywriting defaults to resources (five languages):
 * - Title `state_error_title`: Failed to load / Failed to load
 * - Description `state_error_hint`: Please check the network and try again
 * - Button `state_error_retry`: Retry / Retry
 *
 * ⚠️ **Do not display error codes and SDK original descriptions to users** (development troubleshooting information, error codes are only entered in the log).
 *
 * @param onRetry Click the "Retry" button
 * @param modifier External layout modifier, internally `fillMaxSize` will be superimposed first
 * @param title Custom title; default resource `state_error_title`
 * @param hint Custom description; default resource `state_error_hint`
 * @param retryText Custom button copy; default resource `state_error_retry`
 */
@Composable
fun NIMErrorState(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    hint: String? = null,
    retryText: String? = null,
) {
    NIMStateView(
        title = title ?: stringResource(R.string.state_error_title),
        subtitle = hint ?: stringResource(R.string.state_error_hint),
        actionText = retryText ?: stringResource(R.string.state_error_retry),
        onAction = onRetry,
        modifier = modifier,
    )
}

// ─────────────────────────────────────────────────────────────
// Compatible with old APIs (NIMListLoading/NIMListError/NIMListEmpty)
// ─────────────────────────────────────────────────────────────

/**
 * List full page loading placeholder.
 *
 * Starting from 2026-12-16, the general "loading" animation (text + three jumping dots) will be used internally.
 * Equivalent to [NIMLoadingState].Keep the original function name/parameters to avoid breaking the caller.
 */
@Composable
fun NIMListLoading(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    strokeWidth: Dp = 2.dp,
) {
    // size / strokeWidth is reserved only for compatibility with the old API (the new loading animation no longer uses a circular progress circle).
    NIMLoadingState(modifier = modifier)
}

/**
 * Loading failed.
 *
 * @param message Failure copy (the caller uses `stringResource` to pass it to avoid binding copy resources in the component)
 * @param onRetry Click to retry
 */
@Composable
fun NIMListError(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 16.sp,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(role = Role.Button, onClick = onRetry),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            fontSize = fontSize,
            color = NIMTheme.colors.onSurfaceVariant,
        )
    }
}

/**
 * Empty copy.
 *
 * @param topPadding distance from top.The default is 120dp (a common position for empty states in design drafts).
 */
@Composable
fun NIMListEmpty(
    message: String,
    modifier: Modifier = Modifier,
    topPadding: Dp = 120.dp,
    fontSize: TextUnit = 16.sp,
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Text(
            text = message,
            fontSize = fontSize,
            color = NIMTheme.colors.onSurfaceVariant,
            modifier = Modifier.padding(top = topPadding),
        )
    }
}

/**
 * The "Clear" button to the right of the search box.
 *
 * Gray solid circle + white cross, visible and hidden as the input changes and is determined by the **caller**
 * (The component itself does not have its own visibility logic).
 *
 * @param size diameter, default 16dp
 */
@Composable
fun NIMSearchClearButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
) {
    val colors = NIMTheme.colors
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.onSurfaceVariant.copy(alpha = 0.35f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val inset = this.size.minDimension * 0.3f
            val stroke = this.size.minDimension * 0.14f
            drawLine(
                color = Color.White,
                start = Offset(inset, inset),
                end = Offset(this.size.width - inset, this.size.height - inset),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color.White,
                start = Offset(this.size.width - inset, inset),
                end = Offset(inset, this.size.height - inset),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}
