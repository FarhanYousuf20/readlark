// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.publicshare.readlark.ui.theme.AppTheme

/**
 * DESIGN_SYSTEM.md › Waveform art (ON1 hero): 34 still bars in `coral`, centred on one line, as
 * drawn in the mockup's 306 x 64 SVG and stretched to the width. Decorative and never animated.
 */
@Composable
fun WaveformArt(modifier: Modifier = Modifier) {
    val color = AppTheme.extended.coral
    Canvas(modifier.fillMaxWidth().height(ComponentDimens.waveform).clearAndSetSemantics {}) {
        val sx = size.width / VIEW_WIDTH
        val sy = size.height / VIEW_HEIGHT
        val bar = BAR_WIDTH * sx
        BAR_HEIGHTS.forEachIndexed { i, h ->
            val height = h * sy
            drawRoundRect(
                color,
                topLeft = Offset(i * BAR_PITCH * sx, (size.height - height) / 2),
                size = Size(bar, height),
                cornerRadius = CornerRadius(bar / 2),
            )
        }
    }
}

// The mockup's bars: 5 wide every 9 units in a 306 x 64 view.
private const val VIEW_WIDTH = 306f
private const val VIEW_HEIGHT = 64f
private const val BAR_WIDTH = 5f
private const val BAR_PITCH = 9f
private val BAR_HEIGHTS = floatArrayOf(
    16f, 30f, 51f, 41f, 45f, 28f, 20f, 39f, 39f, 49f, 34f, 22f, 26f, 49f, 42f, 43f, 38f,
    19f, 33f, 44f, 63f, 37f, 36f, 18f, 32f, 40f, 46f, 48f, 24f, 25f, 43f, 48f, 51f, 32f,
)
