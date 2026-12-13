// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.ui.semantics.stateDescription
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Dimens

/** [Replay] is the end of the book (PL2): play again from the start. */
enum class PlayButtonState { Play, Pause, Preparing, Replay }

enum class PlayButtonSize(val diameter: Dp, val glyph: Dp) {
    Large(Dimens.playLarge, ComponentDimens.playGlyphLarge), // player card
    Small(Dimens.playSmall, ComponentDimens.playGlyphSmall), // mini player
}

/**
 * DESIGN_SYSTEM.md › Play button: a coral disc (`play-bg`) with a dark glyph (`play-icon`), always
 * on `deep` or a dark ground. [PlayButtonState.Preparing] shows the pause glyph plus an `on-deep`
 * arc turning once every 1.2 s on the rim; with reduced motion the arc stands still.
 * [enabled] false is the scan-only book; TalkBack still reaches it and hears [reason] (why it is
 * off). The content description follows the state.
 * Pressing it only reports [onClick]; it never starts playback by itself (I5).
 */
@Composable
fun PlayButton(
    state: PlayButtonState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: PlayButtonSize = PlayButtonSize.Large,
    enabled: Boolean = true,
    reason: String? = null,
) {
    val extended = AppTheme.extended
    val description = stringResource(
        when (state) {
            PlayButtonState.Play -> R.string.play_button_play
            PlayButtonState.Pause -> R.string.play_button_pause
            PlayButtonState.Preparing -> R.string.play_button_preparing
            PlayButtonState.Replay -> R.string.play_button_replay
        },
    )
    val glyph = when (state) {
        PlayButtonState.Play -> AppIcon.PlayArrowFilled
        PlayButtonState.Replay -> AppIcon.Replay
        PlayButtonState.Pause, PlayButtonState.Preparing -> AppIcon.PauseFilled
    }
    val source = remember { MutableInteractionSource() }
    val angle = arcAngle(active = state == PlayButtonState.Preparing)
    PressedOverlay(extended.playIcon) {
        Surface(
            onClick = onClick,
            modifier = modifier
                .size(size.diameter)
                .focusRing(source, size.diameter / 2)
                .preparingArc(state == PlayButtonState.Preparing, angle)
                .semantics {
                    contentDescription = description
                    if (!enabled && reason != null) stateDescription = reason
                },
            enabled = enabled,
            shape = CircleShape,
            color = if (enabled) extended.playBg else extended.inkDisabled,
            contentColor = extended.playIcon,
            interactionSource = source,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(painterResource(glyph.res), contentDescription = null, modifier = Modifier.size(size.glyph))
            }
        }
    }
}

/** The arc's start angle: turning while [active], unless reduced motion is on. */
@Composable
private fun arcAngle(active: Boolean): State<Float> {
    if (!active || rememberReducedMotion()) return remember { mutableFloatStateOf(ARC_REST_ANGLE) }
    return rememberInfiniteTransition(label = "preparing arc").animateFloat(
        initialValue = ARC_REST_ANGLE,
        targetValue = ARC_REST_ANGLE + FULL_TURN,
        animationSpec = infiniteRepeatable(
            tween(ComponentDimens.ARC_TURN_MILLIS, easing = LinearEasing),
            RepeatMode.Restart,
        ),
        label = "arc angle",
    )
}

@Composable
private fun Modifier.preparingArc(show: Boolean, angle: State<Float>): Modifier {
    if (!show) return this
    val color = AppTheme.extended.onDeep
    return drawWithContent {
        drawContent()
        val stroke = ComponentDimens.arcStroke.toPx()
        val radius = size.minDimension / 2 + ComponentDimens.arcOutset.toPx()
        drawArc(
            color = color,
            startAngle = angle.value,
            sweepAngle = ComponentDimens.ARC_SWEEP_DEGREES,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(2 * radius, 2 * radius),
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}

private const val ARC_REST_ANGLE = 0f // at rest the arc runs from 3 to 6 o'clock, as drawn in PL1 and RD1
private const val FULL_TURN = 360f
