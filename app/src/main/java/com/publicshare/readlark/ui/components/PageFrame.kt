// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.dropShadow
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Spacing

/**
 * DESIGN_SYSTEM.md › PDF page (RD1): the page as the PDF draws it, never re-coloured (F07), on a
 * `radius-xs` frame with a 1 dp `rule` ring and a soft shadow in light. Dark theme multiplies the
 * page by `page-dim` ([dimmed]), so white paper shows as dimmed paper. [content] draws the page (the rendered
 * image, with [pageHighlight] on it) or [PageError].
 */
@Composable
fun PageFrame(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    val dim = AppTheme.extended.pageDim
    val shape = MaterialTheme.shapes.extraSmall
    Box(
        modifier
            .then(
                if (isDarkGround()) {
                    Modifier
                } else {
                    Modifier.dropShadow(
                        shape,
                        Shadow(
                            radius = Spacing.space2,
                            color = Color.Black,
                            offset = DpOffset(0.dp, ComponentDimens.pageShadowOffset),
                            alpha = ComponentDimens.PAGE_SHADOW_ALPHA,
                        ),
                    )
                },
            )
            .border(ComponentDimens.hairline, colors.outlineVariant, shape)
            .clip(shape)
            .dimmed(dim),
        content = content,
    )
}

/**
 * Multiplies everything drawn inside by the opaque [dim] (`page-dim`): white paper becomes dimmed
 * paper and ink stays ink. A colour-matrix filter on a layer, not a multiply blend: on Android 9
 * the multiply blend painted the whole frame white (found on API 28), while a colour filter is the
 * same on every version. White (light theme) draws straight through.
 */
private fun Modifier.dimmed(dim: Color): Modifier = if (dim == Color.White) {
    this
} else {
    val filter = ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(dim.red, dim.green, dim.blue, 1f) })
    drawWithContent {
        val paint = Paint().apply { colorFilter = filter }
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(Offset.Zero, size), paint)
            this@drawWithContent.drawContent()
            canvas.restore()
        }
    }
}

/**
 * The spoken sentence on the page (F07): `page-highlight` boxes from the sentence's anchors, as
 * fractions of the page (0–1), drawn with "darken" so the page's ink stays on top and nothing is
 * re-coloured. Drawn on the page itself, so it scales with zoom. [rects] is read while drawing,
 * so a new sentence redraws the page without recomposing it (the highlight is read every frame).
 */
fun Modifier.pageHighlight(color: Color, rects: () -> List<Rect>): Modifier = drawWithContent {
    drawContent()
    val radius = CornerRadius(ComponentDimens.highlightRadius.toPx())
    rects().forEach { r ->
        drawRoundRect(
            color,
            topLeft = Offset(r.left * size.width, r.top * size.height),
            size = Size(r.width * size.width, r.height * size.height),
            cornerRadius = radius,
            blendMode = BlendMode.Darken,
        )
    }
}

/**
 * F07 page error (RD1-error): the page icon, the message and Try again, centred on blank paper in
 * the page's own ink (`page-ink`, `page-ink-muted`), so it reads the same in both themes. The audio
 * comes from the text index, so it goes on (I11); [message] says so in the caller's words.
 */
@Composable
fun PageError(message: String, actionLabel: String, onAction: () -> Unit, modifier: Modifier = Modifier) {
    val x = AppTheme.extended
    val onPage = MaterialTheme.colorScheme.copy(onBackground = x.pageInk, outline = x.pageInkMuted)
    MaterialTheme(colorScheme = onPage, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        Box(modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
            // Scrolls when the page area is short (large text), so Try again stays reachable.
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing.space6)
                    .widthIn(max = ComponentDimens.pageErrorWidth),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.space2),
            ) {
                Icon(
                    painterResource(AppIcon.Description.res),
                    null,
                    Modifier.size(ComponentDimens.iconList),
                    tint = x.pageInkMuted,
                )
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = x.pageInk,
                    textAlign = TextAlign.Center,
                )
                OutlineButton(actionLabel, onAction)
            }
        }
    }
}
