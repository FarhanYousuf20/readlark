// SPDX-License-Identifier: GPL-3.0-or-later
// Copied from design/android/Theme.kt (generated from tokens.json, Tide). Keep it in step with tokens.json:
// ThemeTokensTest fails on any difference. Local changes (P1-03): package name, R import, and
// tabular numerals on every style (DESIGN_SYSTEM.md "Type"; decision log 2026-12-04).
// Kept as close as possible to the design copy, so only its two layout rules are relaxed here.
@file:Suppress("WildcardImport", "MaxLineLength")

package com.publicshare.readlark.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.publicshare.readlark.R

@Immutable
data class ExtendedColors(
    val deep: Color,
    val onDeep: Color,
    val coral: Color,
    val onCoral: Color,
    val playBg: Color,
    val playIcon: Color,
    val progress: Color,
    val highlight: Color,
    val highlightEdge: Color,
    val pageHighlight: Color,
    /** F07: the PDF page is never re-coloured; dark theme multiplies it to dimmed paper (#E9E3D7). */
    val pageDim: Color,
    /** RD1 `.page`: words the app writes on the page itself (the page error), in both themes. */
    val pageInk: Color,
    val pageInkMuted: Color,
    val inkDisabled: Color,
    val focus: Color,
    val info: Color,
    val success: Color,
    val warning: Color,
    val cover1: Color,
    val cover2: Color,
    val cover3: Color,
    val cover4: Color,
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF0E5C66),
    onPrimary = Color(0xFFFFFFFF),
    background = Color(0xFFF3F6F6),
    onBackground = Color(0xFF0B2125),
    surface = Color(0xFFF3F6F6),
    onSurface = Color(0xFF0B2125),
    surfaceVariant = Color(0xFFE4ECEC),
    onSurfaceVariant = Color(0xFF4A6166),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    outline = Color(0xFF6E8589),
    outlineVariant = Color(0xFFD5E0E0),
    error = Color(0xFFB42318),
    onError = Color(0xFFFFFFFF),
    scrim = Color(7, 26, 29, 115),
)

internal val LightExtended = ExtendedColors(
    deep = Color(0xFF0E3B41),
    onDeep = Color(0xFFEAF6F5),
    coral = Color(0xFFFF6B57),
    onCoral = Color(0xFF0B2125),
    playBg = Color(0xFFFF6B57),
    playIcon = Color(0xFF0B2125),
    progress = Color(0xFFC2412D),
    highlight = Color(0xFFFFE0D9),
    highlightEdge = Color(0xFFC2412D),
    pageHighlight = Color(0xFFFFD5CC),
    pageDim = Color(0xFFFFFFFF),
    pageInk = Color(0xFF1C1A17),
    pageInkMuted = Color(0xFF6B6457),
    inkDisabled = Color(0xFF9AABAE),
    focus = Color(0xFF1D5FD1),
    info = Color(0xFF1D5FD1),
    success = Color(0xFF0E6B58),
    warning = Color(0xFF8A5300),
    cover1 = Color(0xFF0E5C66),
    cover2 = Color(0xFFFF6B57),
    cover3 = Color(0xFFD8B26E),
    cover4 = Color(0xFF3D5A80),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF7FD6DC),
    onPrimary = Color(0xFF062024),
    background = Color(0xFF071A1D),
    onBackground = Color(0xFFE8F3F2),
    surface = Color(0xFF071A1D),
    onSurface = Color(0xFFE8F3F2),
    surfaceVariant = Color(0xFF0A2226),
    onSurfaceVariant = Color(0xFFA7BDBF),
    surfaceContainerLowest = Color(0xFF0F2A2E),
    surfaceContainer = Color(0xFF0F2A2E),
    surfaceContainerHigh = Color(0xFF0F2A2E),
    outline = Color(0xFF7C979A),
    outlineVariant = Color(0xFF1D3B40),
    error = Color(0xFFF7A49A),
    onError = Color(0xFF2A0A06),
    scrim = Color(0, 0, 0, 153),
)

private val DarkExtended = ExtendedColors(
    deep = Color(0xFF123A40),
    onDeep = Color(0xFFEAF6F5),
    coral = Color(0xFFFF7A66),
    onCoral = Color(0xFF071A1D),
    playBg = Color(0xFFFF7A66),
    playIcon = Color(0xFF071A1D),
    progress = Color(0xFFFF7A66),
    highlight = Color(0xFF5B2A22),
    highlightEdge = Color(0xFFFF7A66),
    pageHighlight = Color(0xFFF7B9A9),
    pageDim = Color(0xFFE9E3D7),
    pageInk = Color(0xFF1C1A17),
    pageInkMuted = Color(0xFF6B6457),
    inkDisabled = Color(0xFF4B6266),
    focus = Color(0xFF8DB4F0),
    info = Color(0xFF8DB4F0),
    success = Color(0xFF6FD6BE),
    warning = Color(0xFFF1B96A),
    cover1 = Color(0xFF0E5C66),
    cover2 = Color(0xFFFF6B57),
    cover3 = Color(0xFFD8B26E),
    cover4 = Color(0xFF3D5A80),
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtended }

val Manrope = FontFamily(
    Font(R.font.manrope_400, FontWeight.W400),
    Font(R.font.manrope_500, FontWeight.W500),
    Font(R.font.manrope_600, FontWeight.W600),
    Font(R.font.manrope_700, FontWeight.W700),
    Font(R.font.manrope_800, FontWeight.W800),
)

// Tabular numerals everywhere, so times and percentages align (DESIGN_SYSTEM.md "Type").
private const val TNUM = "tnum"

// Styles: display 31/36, title-lg 24/30, title 18/24, body-lg 18/28, body 16/24, label 14/20, caption 13/18, tag 13/18 SemiBold. Nothing readable below 13 sp.
val AppTypography = Typography(
    displaySmall = TextStyle(fontFamily = Manrope, fontFeatureSettings = TNUM, fontWeight = FontWeight.W800, fontSize = 31.sp, lineHeight = 36.sp, letterSpacing = (-0.6).sp),
    headlineSmall = TextStyle(fontFamily = Manrope, fontFeatureSettings = TNUM, fontWeight = FontWeight.W800, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontFamily = Manrope, fontFeatureSettings = TNUM, fontWeight = FontWeight.W800, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontFamily = Manrope, fontFeatureSettings = TNUM, fontWeight = FontWeight.W700, fontSize = 18.sp, lineHeight = 24.sp, letterSpacing = (-0.1).sp),
    bodyLarge = TextStyle(fontFamily = Manrope, fontFeatureSettings = TNUM, fontWeight = FontWeight.W400, fontSize = 18.sp, lineHeight = 28.sp),
    bodyMedium = TextStyle(fontFamily = Manrope, fontFeatureSettings = TNUM, fontWeight = FontWeight.W400, fontSize = 16.sp, lineHeight = 24.sp),
    labelLarge = TextStyle(fontFamily = Manrope, fontFeatureSettings = TNUM, fontWeight = FontWeight.W700, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = (0.1).sp),
    bodySmall = TextStyle(fontFamily = Manrope, fontFeatureSettings = TNUM, fontWeight = FontWeight.W400, fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = Manrope, fontFeatureSettings = TNUM, fontWeight = FontWeight.W400, fontSize = 13.sp, lineHeight = 18.sp),
)

// Status tags: not a Material slot, so it sits beside AppTypography.
// Settings section labels (ST1 .sec): caption size, Bold, 0.4 sp tracking, in `primary`.
val SectionTextStyle = TextStyle(fontFamily = Manrope, fontFeatureSettings = TNUM, fontWeight = FontWeight.W700, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.4.sp)

// ON1 feature pills (.pill): 13 sp Bold.
val PillTextStyle = TextStyle(fontFamily = Manrope, fontFeatureSettings = TNUM, fontWeight = FontWeight.W700, fontSize = 13.sp, lineHeight = 18.sp)

// ON1 hero quote (.quote): 15/23, the example of a highlighted sentence.
val QuoteTextStyle = TextStyle(fontFamily = Manrope, fontFeatureSettings = TNUM, fontWeight = FontWeight.W400, fontSize = 15.sp, lineHeight = 23.sp)

val TagTextStyle = TextStyle(fontFamily = Manrope, fontFeatureSettings = TNUM, fontWeight = FontWeight.W600, fontSize = 13.sp, lineHeight = 18.sp)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),   // PDF page
    small = RoundedCornerShape(12.dp),       // covers, chips, snackbar
    medium = RoundedCornerShape(16.dp),      // buttons, banners
    large = RoundedCornerShape(20.dp),       // rows, voice cards
    extraLarge = RoundedCornerShape(28.dp),  // player card, mini player (sheet tops use 32.dp)
)

object Dimens {
    val targetMin = 48.dp
    val appBarHeight = 64.dp
    val playLarge = 72.dp
    val playSmall = 48.dp
    val contentMax = 600.dp
    val screenMargin = 16.dp
    val sheetRadius = 32.dp
    val tagRadius = 8.dp  // radius-sm
}

@Composable
fun AudioReaderTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    // No dynamic colour: the Tide palette is checked for contrast; wallpaper colours are not.
    val scheme = if (darkTheme) DarkScheme else LightScheme
    val extended = if (darkTheme) DarkExtended else LightExtended
    CompositionLocalProvider(LocalExtendedColors provides extended) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes, content = content)
    }
}

object AppTheme {
    val extended: ExtendedColors @Composable @ReadOnlyComposable get() = LocalExtendedColors.current
}

// P1-03: read-only handles for ThemeTokens (tests and the token swatch), so nothing duplicates a value.
internal val LightSchemeForTokens: ColorScheme get() = LightScheme
internal val DarkSchemeForTokens: ColorScheme get() = DarkScheme
internal val LightExtendedForTokens: ExtendedColors get() = LightExtended
internal val DarkExtendedForTokens: ExtendedColors get() = DarkExtended
