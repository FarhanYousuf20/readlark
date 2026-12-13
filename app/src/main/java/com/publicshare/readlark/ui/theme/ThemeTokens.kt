// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp

/**
 * Where each design token (design/tokens/tokens.json) lives in the Compose theme. The token swatch
 * screen draws from this list, and ThemeTokensTest checks it against tokens.json value for value.
 */
object ThemeTokens {
    data class ColorToken(val name: String, val color: Color)
    data class TypeToken(val name: String, val style: TextStyle)
    data class DpToken(val name: String, val value: Dp)

    fun colors(scheme: ColorScheme, extended: ExtendedColors): List<ColorToken> = listOf(
        ColorToken("paper", scheme.background),
        ColorToken("paper-raised", scheme.surfaceContainer),
        ColorToken("paper-sunken", scheme.surfaceVariant),
        ColorToken("ink", scheme.onBackground),
        ColorToken("ink-muted", scheme.onSurfaceVariant),
        ColorToken("ink-disabled", extended.inkDisabled),
        ColorToken("rule", scheme.outlineVariant),
        ColorToken("outline", scheme.outline),
        ColorToken("primary", scheme.primary),
        ColorToken("on-primary", scheme.onPrimary),
        ColorToken("deep", extended.deep),
        ColorToken("on-deep", extended.onDeep),
        ColorToken("coral", extended.coral),
        ColorToken("on-coral", extended.onCoral),
        ColorToken("play-bg", extended.playBg),
        ColorToken("play-icon", extended.playIcon),
        ColorToken("progress", extended.progress),
        ColorToken("highlight", extended.highlight),
        ColorToken("highlight-edge", extended.highlightEdge),
        ColorToken("page-highlight", extended.pageHighlight),
        ColorToken("cover-1", extended.cover1),
        ColorToken("cover-2", extended.cover2),
        ColorToken("cover-3", extended.cover3),
        ColorToken("cover-4", extended.cover4),
        ColorToken("focus", extended.focus),
        ColorToken("info", extended.info),
        ColorToken("success", extended.success),
        ColorToken("warning", extended.warning),
        ColorToken("danger", scheme.error),
        ColorToken("on-danger", scheme.onError),
        ColorToken("scrim", scheme.scrim),
    )

    /** Material slots that must equal another token (same token, two slots). */
    fun colorAliases(scheme: ColorScheme): List<Pair<String, Pair<Color, Color>>> = listOf(
        "surface = paper" to (scheme.surface to scheme.background),
        "onSurface = ink" to (scheme.onSurface to scheme.onBackground),
        "surfaceContainerLowest = paper-raised" to (scheme.surfaceContainerLowest to scheme.surfaceContainer),
        "surfaceContainerHigh = paper-raised" to (scheme.surfaceContainerHigh to scheme.surfaceContainer),
    )

    /** tokens.json type styles; title-lg and caption each fill two Material slots. */
    fun type(t: Typography): List<TypeToken> = listOf(
        TypeToken("display", t.displaySmall),
        TypeToken("title-lg", t.titleLarge),
        TypeToken("title-lg", t.headlineSmall),
        TypeToken("title", t.titleMedium),
        TypeToken("body-lg", t.bodyLarge),
        TypeToken("body", t.bodyMedium),
        TypeToken("label", t.labelLarge),
        TypeToken("caption", t.bodySmall),
        TypeToken("caption", t.labelMedium),
        TypeToken("tag", TagTextStyle),
    )

    val spacing: List<DpToken> = listOf(
        DpToken("space-1", Spacing.space1),
        DpToken("space-2", Spacing.space2),
        DpToken("space-3", Spacing.space3),
        DpToken("space-4", Spacing.space4),
        DpToken("space-6", Spacing.space6),
        DpToken("space-8", Spacing.space8),
        DpToken("space-12", Spacing.space12),
    )

    /** radius-full is CircleShape in Compose, so it has no Dp value here. */
    fun radii(shapes: Shapes): List<Pair<String, CornerBasedShape>> = listOf(
        "radius-xs" to shapes.extraSmall,
        "radius-md" to shapes.small,
        "radius-lg" to shapes.medium,
        "radius-card" to shapes.large,
        "radius-xl" to shapes.extraLarge,
    )

    val radiusSheet = DpToken("radius-sheet", Dimens.sheetRadius)
    val radiusSmall = DpToken("radius-sm", Dimens.tagRadius)

    val sizes: List<DpToken> = listOf(
        DpToken("target-min", Dimens.targetMin),
        DpToken("appbar-height", Dimens.appBarHeight),
        DpToken("play-lg", Dimens.playLarge),
        DpToken("play-sm", Dimens.playSmall),
        DpToken("content-max", Dimens.contentMax),
    )

    /** Exposed for tests and the swatch: the schemes the theme uses. */
    fun scheme(dark: Boolean): ColorScheme = if (dark) DarkSchemeForTokens else LightSchemeForTokens
    fun extended(dark: Boolean): ExtendedColors = if (dark) DarkExtendedForTokens else LightExtendedForTokens
}
