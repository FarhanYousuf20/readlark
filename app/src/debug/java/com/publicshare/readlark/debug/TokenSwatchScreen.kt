// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import com.publicshare.readlark.ui.theme.Dimens
import com.publicshare.readlark.ui.theme.Spacing
import com.publicshare.readlark.ui.theme.ThemeTokens
import java.util.Locale

/**
 * Debug-only token swatch (P1-03): every colour, type style, spacing step, radius and size from
 * design/tokens/tokens.json, drawn through the live theme. TokenSwatchPixelTest checks the colours
 * pixel by pixel against tokens.json; P1-08's debug menu and P1-09's design compare reuse it.
 */
@Composable
fun TokenSwatchScreen(modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(Spacing.space4),
        verticalArrangement = Arrangement.spacedBy(Spacing.space6),
    ) {
        Text("Tokens", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        ColorSwatches()
        TypeSamples()
        DpSamples()
    }
}

/** One square per colour token, tagged `swatch:<token>` for the pixel test. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorSwatches(modifier: Modifier = Modifier) {
    val tokens = ThemeTokens.colors(MaterialTheme.colorScheme, AppTheme.extended)
    FlowRow(
        modifier.background(MaterialTheme.colorScheme.background),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space2),
        verticalArrangement = Arrangement.spacedBy(Spacing.space2),
    ) {
        tokens.forEach { t ->
            Column(Modifier.width(SWATCH_CELL), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(Spacing.space8)
                        .border(Dp.Hairline, MaterialTheme.colorScheme.outlineVariant)
                        .background(t.color)
                        .testTag("swatch:${t.name}"),
                )
                Text(
                    t.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(hex(t.color.toArgb()), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TypeSamples() {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.space2)) {
        ThemeTokens.type(MaterialTheme.typography).distinctBy { it.name }.forEach { t ->
            Text(
                "${t.name} ${t.style.fontSize.value.toInt()}/${t.style.lineHeight.value.toInt()} " +
                    "W${t.style.fontWeight?.weight} 0:12:45",
                style = t.style,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
private fun DpSamples() {
    val ink = MaterialTheme.colorScheme.onBackground
    val bar = MaterialTheme.colorScheme.primary
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.space2)) {
        ThemeTokens.spacing.forEach { t ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(t.value).height(Spacing.space3).background(bar))
                Text("  ${t.name} ${t.value}", style = MaterialTheme.typography.labelMedium, color = ink)
            }
        }
        ThemeTokens.radii(MaterialTheme.shapes).forEach { (name, shape) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(Spacing.space12).background(bar, shape))
                Text("  $name", style = MaterialTheme.typography.labelMedium, color = ink)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(Spacing.space12).background(bar, CircleShape))
            Text("  radius-full (CircleShape), ${ThemeTokens.radiusSheet.name} ${Dimens.sheetRadius}",
                style = MaterialTheme.typography.labelMedium, color = ink)
        }
        ThemeTokens.sizes.forEach { t ->
            Text("${t.name} ${t.value}", style = MaterialTheme.typography.labelMedium, color = ink)
        }
    }
}

private fun hex(argb: Int) = String.format(Locale.ROOT, "#%08X", argb)

private val SWATCH_CELL = Spacing.space12 + Spacing.space6

@Preview(name = "Tokens, light", widthDp = 360, heightDp = 1600)
@Composable
private fun TokenSwatchLightPreview() {
    AudioReaderTheme(darkTheme = false) { TokenSwatchScreen() }
}

@Preview(name = "Tokens, dark", widthDp = 360, heightDp = 1600)
@Composable
private fun TokenSwatchDarkPreview() {
    AudioReaderTheme(darkTheme = true) { TokenSwatchScreen() }
}
