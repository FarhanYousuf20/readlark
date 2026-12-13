// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import com.publicshare.readlark.ui.theme.Dimens
import com.publicshare.readlark.ui.theme.Spacing

/** P1-05: every AppIcon at 24 dp with its Material Symbols name. Debug only. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconGalleryScreen(modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(Dimens.screenMargin),
    ) {
        Text(
            "Icons (${AppIcon.entries.size})",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(Spacing.space4))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.space2),
            verticalArrangement = Arrangement.spacedBy(Spacing.space3),
        ) {
            AppIcon.entries.forEach { icon ->
                Column(Modifier.width(CELL), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        painterResource(icon.res),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(Spacing.space6).testTag("icon:${icon.name}"),
                    )
                    Text(
                        galleryLabel(icon),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** The name under each icon: its Material Symbols name, plus "(filled)" for the two filled ones. */
fun galleryLabel(icon: AppIcon): String = icon.symbol + if (icon.name.endsWith("Filled")) " (filled)" else ""

// Wide enough for "format_list_bulleted" in two lines.
private val CELL = Spacing.space12 + Spacing.space12

@Preview(name = "Icons, light", widthDp = 360, heightDp = 1100, showBackground = true)
@Composable
private fun IconGalleryLightPreview() {
    AudioReaderTheme(darkTheme = false) { IconGalleryScreen() }
}

@Preview(name = "Icons, dark", widthDp = 360, heightDp = 1100, showBackground = true)
@Composable
private fun IconGalleryDarkPreview() {
    AudioReaderTheme(darkTheme = true) { IconGalleryScreen() }
}
