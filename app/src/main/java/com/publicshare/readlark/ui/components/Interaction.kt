// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import android.provider.Settings
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.material.ripple.RippleAlpha
import com.publicshare.readlark.ui.theme.AppTheme

/** States, everywhere: a 2 dp `focus` ring drawn 2 dp outside the control, only when focused. */
@Composable
fun Modifier.focusRing(interactionSource: InteractionSource, cornerRadius: Dp): Modifier {
    val focused by interactionSource.collectIsFocusedAsState()
    val color = AppTheme.extended.focus
    return drawWithContent {
        drawContent()
        if (focused) {
            val ring = ComponentDimens.focusRing.toPx()
            val out = ComponentDimens.focusOffset.toPx() + ring / 2
            drawRoundRect(
                color = color,
                topLeft = Offset(-out, -out),
                size = Size(size.width + 2 * out, size.height + 2 * out),
                cornerRadius = CornerRadius(cornerRadius.toPx() + out),
                style = Stroke(ring),
            )
        }
    }
}

/** True on the dark theme's grounds: sheets and dialogs swap their shadow for a `rule` hairline. */
@Composable
fun isDarkGround(): Boolean = MaterialTheme.colorScheme.background.luminance() < HALF

private const val HALF = 0.5f

/** States, everywhere: pressed is a 12% overlay of [color] (`ink`, or `on-deep` on deep cards). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PressedOverlay(color: Color, content: @Composable () -> Unit) {
    val a = ComponentDimens.PRESSED_ALPHA
    CompositionLocalProvider(
        LocalRippleConfiguration provides RippleConfiguration(color, RippleAlpha(a, a, a, a)),
        content = content,
    )
}

/**
 * The raised ground of the current book's row (`ul li.row:first-child, .row.current` in ar.css):
 * `paper-raised` with a 1 dp `rule` line along the bottom edge. Used by [BookRow] and [SkeletonRow].
 */
internal fun Modifier.raisedGround(rule: Color, ground: Color, radius: Dp) = drawBehind {
    val r = CornerRadius(radius.toPx())
    drawRoundRect(rule, topLeft = Offset(0f, 1f * density), size = size, cornerRadius = r)
    drawRoundRect(ground, size = size, cornerRadius = r)
}

/** The corner radius of a theme shape, for drawing a ring that follows it. */
@Composable
fun CornerBasedShape.radius(): Dp {
    val density = LocalDensity.current
    return with(density) { topStart.toPx(Size(LARGE_BOX, LARGE_BOX), density).toDp() }
}

private const val LARGE_BOX = 1000f

/** Animator duration scale 0 means reduced motion: no arc spin, no waveform, no auto-scroll animation. */
@Composable
fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}
