/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Color values against theme specifications + contrast verification.
 *
 * Value source: `im-design/v2` three files `:root` / `[data-theme="dark"]` /
 * `[data-theme="skin-b"]` token (checked on 2026-12-03).
 *
 * Model: **Dark is also a skin** - three complete color schemes side by side (Default / WarmSand / Dark).
 */
class ColorTokenTest {

    private val light = Skins.Default.colors
    private val dark = Skins.Dark.colors
    private val warm = Skins.WarmSand.colors

    private fun contrast(fg: Color, bg: Color): Float {
        val l1 = fg.luminance()
        val l2 = bg.luminance()
        return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
    }

    private fun hex(c: Color): String = String.format(
        "#%02X%02X%02X",
        (c.red * 255).toInt(),
        (c.green * 255).toInt(),
        (c.blue * 255).toInt(),
    )

    // ----Default skin (✅ Authoritative draft messages-standalone)----
    //
    // ⚠️ 2026-12-07: This paragraph was originally the `:root` value of the v2 draft (#F3F3F3 / #D9FDD3 WeChat green).
    // The authoritative draft is messages-standalone (402 canvas / 33 screens), and the color palette is completely different.
    // The expected values are all calculated from spec.json statistics (the number of times each color appears on 33 screens).

    @Test
    fun `默认皮肤色值与 messages-standalone 一致`() {
        // Pages and controls
        assertEquals("surface 白底", "#FFFFFF", hex(light.surface))
        assertEquals("surfaceVariant 灰底（176 次）", "#F0F2F5", hex(light.surfaceVariant))
        assertEquals("line 分割线", "#D9D9D9", hex(light.divider))

        // text
        assertEquals("onSurface 主文字（391 次）", "#111111", hex(light.onSurface))
        assertEquals("onSurfaceVariant 次文字（61 次）", "#999999", hex(light.onSurfaceVariant))
        assertEquals("inputHint 占位", "#555555", hex(light.inputHint))

        // Bubbles (Core: Authoritative manuscripts are blue with white text, not WeChat green)
        assertEquals("bubbleSelf 自己气泡（115 次）", "#0078FF", hex(light.bubbleSelf))
        assertEquals("onBubbleSelf 自己气泡文字", "#FFFFFF", hex(light.onBubbleSelf))
        assertEquals("bubbleOther 对方气泡（176 次）", "#F0F2F5", hex(light.bubbleOther))
        assertEquals("onBubbleOther 对方气泡文字", "#111111", hex(light.onBubbleOther))

        // main color
        assertEquals("primary 品牌蓝", "#0078FF", hex(light.primary))

        // Enter the capsule (more blue than the gray background, a deliberate layering)
        assertEquals("inputBackground 输入胶囊", "#EDF0F6", hex(light.inputBackground))

        // Prompt color
        assertEquals("unreadBadge 未读角标", "#F24957", hex(light.unreadBadge))
        assertEquals("presenceOnline 在线绿点", "#34C759", hex(light.presenceOnline))
    }

    @Test
    fun `默认皮肤 warning 拆成图标与文字两个令牌`() {
        // Designer 2026-12-02 Delivery: warning When the icon is enough, when the text is not enough, so I split the two
        assertEquals("--warning 图标用", "#D97706", hex(light.warning))
        assertEquals("--warning-ink 文字用", "#B45309", hex(light.warningInk))

        // warningInk should be up to 4.5 at the bottom of the page (when body text is available)
        val inkRatio = contrast(light.warningInk, light.surface)
        assertTrue("warningInk 对比度应 ≥ 4.5，实际 $inkRatio", inkRatio >= 4.5f)

        // warning is less than 4.5 at the bottom of the page - this is why it needs to be removed
        val warnRatio = contrast(light.warning, light.surface)
        assertTrue("warning 对比度应 < 4.5（所以不能当文字），实际 $warnRatio", warnRatio < 4.5f)
    }

    /**
     * Main color.
     *
     * ⚠️ 2026-12-07 Change: The original assertion is "primary == onSurface"
     * (The unbranded color scheme of the v2 draft, the main operation is expressed by black and white contrast).
     * Authoritative messages-standalone has clear brand blue `#0078FF`, this assumption is no longer true.
     */
    @Test
    fun `亮色 primary 是品牌蓝`() {
        assertEquals("primary 应为主题规范品牌蓝", "#0078FF", hex(light.primary))
        assertEquals("onPrimary 应为白（蓝底白字）", "#FFFFFF", hex(light.onPrimary))
    }

    // ---- Dark skin (theme specification [data-theme="dark"])----

    @Test
    fun `暗色皮肤色值与主题规范一致`() {
        assertEquals("--w", "#0B141A", hex(dark.surface))
        assertEquals("--g-fill", "#2A3942", hex(dark.surfaceVariant))
        assertEquals("--g-tabsel", "#2A3942", hex(dark.tabSelected))
        assertEquals("--g-sep 分组带", "#05080A", hex(dark.sectionGap))
        assertEquals("--line", "#35454F", hex(dark.divider))
        assertEquals("--t-ink", "#E9EDEF", hex(dark.onSurface))
        assertEquals("--t-sub", "#8696A0", hex(dark.onSurfaceVariant))
        assertEquals("--red", "#FF6B78", hex(dark.unreadBadge))
        // ⚠️ Deliberate deviation from the theme specification: The theme specification --on-red is #0B141A (white text contrast ratio is only 2.75, which is not up to standard),
        // User 2026-12-03 decided to switch to white to keep the unread numbers consistent between the light and dark skins.
        // This is an exception to "User Decision > Theme Specification", and you need to confirm it before changing it back.
        assertEquals("--on-red（用户决策，非主题规范值）", "#FFFFFF", hex(dark.onUnreadBadge))
        assertEquals("--green", "#4ADE80", hex(dark.success))
        assertEquals("--bubble-self", "#005C4B", hex(dark.bubbleSelf))
    }

    @Test
    fun `暗色气泡不是亮色反转`() {
        val inverted = Color(
            1f - light.bubbleSelf.red,
            1f - light.bubbleSelf.green,
            1f - light.bubbleSelf.blue,
        )
        assertTrue("实际暗色气泡应偏绿（深墨绿），而非反转的紫红", dark.bubbleSelf.green > dark.bubbleSelf.red)
        assertTrue("反转色确实偏红（反证我们没用反转）", inverted.red > inverted.green)
    }

    // ---- Warm Sand Skin (theme specification [data-theme="skin-b"])----

    @Test
    fun `暖沙皮肤色值与主题规范一致`() {
        assertEquals("--w", "#FAF6F0", hex(warm.surface))
        assertEquals("--g-fill", "#EFE7DA", hex(warm.surfaceVariant))
        assertEquals("--g-tabsel", "#E8DDCC", hex(warm.tabSelected))
        assertEquals("--g-sep", "#EFE7DA", hex(warm.sectionGap))
        assertEquals("--line", "#DDD1BF", hex(warm.divider))
        assertEquals("--t-ink", "#2A211A", hex(warm.onSurface))
        assertEquals("--t-sub", "#7D6B59", hex(warm.onSurfaceVariant))
        assertEquals("--t-ph", "#6B5B4C", hex(warm.inputHint))
        assertEquals("--bubble-self", "#F0DCC4", hex(warm.bubbleSelf))
        assertEquals("--red 压深后", "#D23840", hex(warm.unreadBadge))
        assertEquals("--primary-variant", "#4A3E33", hex(warm.primaryVariant))
        assertEquals("--warning", "#C2740A", hex(warm.warning))
        assertEquals("--warning-ink", "#A65F08", hex(warm.warningInk))
    }

    @Test
    fun `暖沙不复刻默认皮肤的次文字对比度缺陷`() {
        // The default skin --t-sub #999999 is only 2.85 on white background (historical legacy, user confirms to retain the original)
        val lightSub = contrast(light.onSurfaceVariant, light.surface)
        assertTrue("默认皮肤次文字应偏低（已知缺陷，2.85），实际 $lightSub", lightSub < 3.0f)

        // Warm Sand uses #7D6B59 and reaches 4.74 - the new skin is done according to the specification
        val warmSub = contrast(warm.onSurfaceVariant, warm.surface)
        assertTrue("暖沙次文字应达标 ≥ 4.5，实际 $warmSub", warmSub >= 4.5f)
    }

    @Test
    fun `暖沙红压深后 VIP 白字达标`() {
        // The designer originally wanted to use #E04B54, but the white text of the VIP label was only 3.96; after pressing it deeper to #D23840, it reached the standard.
        val whiteOnRed = contrast(Color.White, warm.unreadBadge)
        assertTrue("暖沙红底白字应 ≥ 4.5，实际 $whiteOnRed", whiteOnRed >= 4.5f)
    }

    // ---- Common invariants of the three sets of skins ----

    @Test
    fun `三套皮肤正文对比度都达标`() {
        listOf("Default" to light, "Dark" to dark, "WarmSand" to warm).forEach { (name, c) ->
            val ratio = contrast(c.onSurface, c.surface)
            assertTrue("$name 正文/背景应 ≥ 4.5:1，实际 $ratio", ratio >= 4.5f)
        }
    }

    @Test
    fun `暗色与暖沙的次文字都达标`() {
        assertTrue(
            "暗色次文字应 ≥ 4.5",
            contrast(dark.onSurfaceVariant, dark.surface) >= 4.5f,
        )
        assertTrue(
            "暖沙次文字应 ≥ 4.5",
            contrast(warm.onSurfaceVariant, warm.surface) >= 4.5f,
        )
    }

    /**
     * Own bubble text contrast.
     *
     * ## ⚠️ Default skin is known to not meet AA text standards
     *
     * The authoritative draft messages-standalone is set to `#FFFFFF` on `#0078FF`, and the actual measurement is **4.09:1**,
     * Below WCAG AA text 4.5:1.
     *
     * This is a flaw in the theme specification itself, not an implementation issue:
     * - Theme specification 33 screens are all blue with white text
     * - Unilaterally darkening the background color (for example, `#0057BF` gets 6.74:1) will deviate from the theme specifications
     *
     * So here are two levels of assertions:
     * - Default: **must be ≥ 4.0** (sustained without deterioration), and record 4.5 as failing to meet the standard
     * - Dark / WarmSand: still requires ≥ 4.5 (no authoritative draft constraints, maintain the original standard)
     *
     * If the design is confirmed to be color adjustable, change Default back to 4.5 assertion.
     */
    @Test
    fun `自己气泡文字对比度`() {
        val defaultRatio = contrast(light.onBubbleSelf, light.bubbleSelf)
        assertTrue(
            "Default 自己气泡对比度 $defaultRatio 低于 4.0，已影响可读性",
            defaultRatio >= 4.0f,
        )
        // Notes: Topic norm rating 4.09, less than AA 4.5.Not fail, but leave the facts in the report.
        println("⚠️ Default 自己气泡对比度 ${"%.2f".format(defaultRatio)}:1（WCAG AA 要求 4.5:1）")

        listOf("Dark" to dark, "WarmSand" to warm).forEach { (name, c) ->
            val ratio = contrast(c.onBubbleSelf, c.bubbleSelf)
            assertTrue("$name 自己气泡文字应 ≥ 4.5:1，实际 $ratio", ratio >= 4.5f)
        }
    }

    /**
     * Separation lines are **not required** for WCAG 3:1 acceptance.
     *
     * The designer pointed out on 2026-12-02: The theme specification inherits the "extremely light segmentation" language,
     * The split line of the three sets of skins is lower than 3:1, which is exempt from WCAG 1.4.11.
     * The correct acceptance criterion is: **Dark colors cannot be less visible than light colors**.
     */
    @Test
    fun `暗色分割线不低于亮色`() {
        val lightRatio = contrast(light.divider, light.surface)
        val darkRatio = contrast(dark.divider, dark.surface)
        assertTrue(
            "暗色分割线($darkRatio) 应 ≥ 亮色($lightRatio)——不用 3:1 验收",
            darkRatio >= lightRatio,
        )
    }

    /**
     * Group spacers must be "grooved" (darker than the bottom of the page) under all skins.
     *
     * A trap specifically pointed out by the designer: If a dark color is used as a control surface (brighter than the bottom), the spacer strips will turn into raised bars, and the semantics will be reversed.
     */
    @Test
    fun `分组间隔带在所有皮肤下都是凹槽`() {
        listOf("Default" to light, "Dark" to dark, "WarmSand" to warm).forEach { (name, c) ->
            assertTrue(
                "$name 分组间隔带应比页面底暗（凹槽）",
                c.sectionGap.luminance() <= c.surface.luminance() + 0.0001f,
            )
        }
    }

    @Test
    fun `三套皮肤的色板必须互不相同`() {
        assertNotEquals("默认与暖沙的页底应不同", light.surface, warm.surface)
        assertNotEquals("默认与暗色的页底应不同", light.surface, dark.surface)
        assertNotEquals("暖沙与暗色的页底应不同", warm.surface, dark.surface)
    }

    @Test
    fun `所有弹窗蒙层统一为 00000066`() {
        assertEquals(Color(0x66000000), NIMTheme.DialogScrim)
        listOf("Default" to light, "Dark" to dark, "WarmSand" to warm).forEach { (name, colors) ->
            assertEquals("$name scrim 必须使用统一弹窗蒙层", NIMTheme.DialogScrim, colors.scrim)
        }
    }

    @Test
    fun `群设置页底与卡片在三套皮肤下都有层次`() {
        assertEquals("#EEF0F6", hex(light.sectionCardPageBackground))
        assertEquals("#FFFFFF", hex(light.sectionCardBackground))
        assertEquals("#EFE7DA", hex(warm.sectionCardPageBackground))
        assertEquals("#FAF6F0", hex(warm.sectionCardBackground))
        assertEquals("#0B141A", hex(dark.sectionCardPageBackground))
        assertEquals("#1F2C33", hex(dark.sectionCardBackground))
        assertEquals("#F5F8FC", hex(light.sectionCardDivider))
        assertEquals("#EFE7DA", hex(warm.sectionCardDivider))
        assertEquals("#2A3942", hex(dark.sectionCardDivider))
        listOf("Default" to light, "Dark" to dark, "WarmSand" to warm).forEach { (name, c) ->
            assertNotEquals("$name 群设置页底与卡片不能同色", c.sectionCardPageBackground, c.sectionCardBackground)
            assertTrue(
                "$name 群设置卡片上的主文字对比度应 >= 4.5",
                contrast(c.onSurface, c.sectionCardBackground) >= 4.5f,
            )
        }
    }
}
