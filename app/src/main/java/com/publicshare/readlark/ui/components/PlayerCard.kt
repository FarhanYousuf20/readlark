// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Spacing

/**
 * What the player card's controls report. Previous and next move by sentence; a long press moves by
 * paragraph (F03). None of them starts playback by itself (I5): the caller decides.
 */
@Suppress("LongParameterList") // the point of the class: one holder for the card's eight callbacks
class PlayerActions(
    val onPlayPause: () -> Unit,
    val onPreviousSentence: () -> Unit,
    val onNextSentence: () -> Unit,
    val onPreviousParagraph: () -> Unit,
    val onNextParagraph: () -> Unit,
    val onBack30: () -> Unit,
    val onForward30: () -> Unit,
    val onSeek: (Float) -> Unit,
)

/**
 * DESIGN_SYSTEM.md › Player card: the Reader's floating `deep` card (`radius-xl`). Top to bottom:
 * the chapter scrubber (coral on a 25% `on-deep` track), the times and chapter caption, the five
 * transport controls with the 72 dp play button in the centre, then the [chips] (speed, voice,
 * sleep timer, chapters as `ValueChip(onDeep = true)`), which wrap at large font sizes.
 *
 * [position] is 0–1 through the chapter; [positionDescription] is what TalkBack reads for it
 * ("Chapter 4, 12 of 31 minutes"). The scrubber reports [PlayerActions.onSeek] when the drag ends.
 * [status] is PL6's line under the times ("Preparing audio, about 12 seconds", E-PLY-03's cooling
 * down), already worded; null hides it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerCard(
    position: Float,
    positionDescription: String,
    elapsed: String,
    chapter: String,
    remaining: String,
    playState: PlayButtonState,
    actions: PlayerActions,
    modifier: Modifier = Modifier,
    status: String? = null,
    playDisabledReason: String? = null,
    chips: @Composable FlowRowScope.() -> Unit,
) {
    val x = AppTheme.extended
    val muted = x.onDeep.copy(alpha = ComponentDimens.ON_DEEP_MUTED_ALPHA)
    val label = stringResource(R.string.player_card_label)
    Surface(
        modifier = modifier.fillMaxWidth().semantics { paneTitle = label },
        shape = MaterialTheme.shapes.extraLarge,
        color = x.deep,
        contentColor = x.onDeep,
    ) {
        // ar.css .player-card padding 16 12 4 (its !important beats the mockup's inline padding).
        Column(
            Modifier.padding(
                start = Spacing.space3,
                end = Spacing.space3,
                top = Spacing.space4,
                bottom = Spacing.space1,
            ),
        ) {
            Scrubber(position, positionDescription, actions.onSeek)
            // The chapter takes the middle and wraps at large font sizes; the times keep their ends.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.space2)) {
                Text(elapsed, style = MaterialTheme.typography.bodySmall, color = muted)
                Text(
                    chapter,
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                Text(remaining, style = MaterialTheme.typography.bodySmall, color = muted)
            }
            if (status != null) {
                Text(
                    status,
                    style = MaterialTheme.typography.bodySmall,
                    color = x.onDeep,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.space1),
                )
            }
            TransportRow(playState, actions, playDisabledReason)
            FlowRow(
                // The chips' 48 dp touch areas reach 6 dp past the drawn chip, inside these margins
                // (RD1: 8 dp above the chips, 12 dp below).
                modifier = Modifier.fillMaxWidth().padding(
                    top = Spacing.space2 - ComponentDimens.chipTouchInset,
                    bottom = Spacing.space3 - ComponentDimens.chipTouchInset,
                ),
                horizontalArrangement = ChipRowArrangement,
                verticalArrangement = Arrangement.spacedBy(Spacing.space2),
                content = chips,
            )
        }
    }
}

/** Previous sentence, back 30 s, the 72 dp play button, forward 30 s, next sentence. */
@Composable
private fun TransportRow(playState: PlayButtonState, actions: PlayerActions, disabledReason: String? = null) {
    Row(
        Modifier.fillMaxWidth().padding(top = Spacing.space1),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TransportButton(
            AppIcon.SkipPrevious,
            R.string.player_previous_sentence,
            actions.onPreviousSentence,
            actions.onPreviousParagraph,
        )
        TransportButton(AppIcon.Replay30, R.string.player_back_30, actions.onBack30)
        PlayButton(
            playState,
            actions.onPlayPause,
            size = PlayButtonSize.Large,
            enabled = disabledReason == null,
            reason = disabledReason,
        )
        TransportButton(AppIcon.Forward30, R.string.player_forward_30, actions.onForward30)
        TransportButton(
            AppIcon.SkipNext,
            R.string.player_next_sentence,
            actions.onNextSentence,
            actions.onNextParagraph,
        )
    }
}

/** A 56 dp round transport control with a 26 dp `on-deep` icon; [onLongClick] for paragraph moves. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TransportButton(icon: AppIcon, label: Int, onClick: () -> Unit, onLongClick: (() -> Unit)? = null) {
    val x = AppTheme.extended
    val description = stringResource(label)
    val source = remember { MutableInteractionSource() }
    PressedOverlay(x.onDeep) {
        Box(
            modifier = Modifier
                .size(ComponentDimens.transportButton)
                .focusRing(source, ComponentDimens.transportButton / 2)
                .clip(CircleShape)
                .combinedClickable(
                    interactionSource = source,
                    indication = ripple(),
                    onClick = onClick,
                    onLongClick = onLongClick,
                )
                .semantics {
                    contentDescription = description
                    role = Role.Button
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(icon.res),
                null,
                tint = x.onDeep,
                modifier = Modifier.size(ComponentDimens.iconTransport),
            )
        }
    }
}

/** Chapter scrubber: coral fill and 16 dp thumb on a 25% `on-deep` track; seeks when the drag ends. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Scrubber(position: Float, description: String, onSeek: (Float) -> Unit) {
    val x = AppTheme.extended
    val label = stringResource(R.string.player_position)
    var dragging by remember { mutableStateOf<Float?>(null) }
    Slider(
        value = dragging ?: position.coerceIn(0f, 1f),
        onValueChange = { dragging = it },
        onValueChangeFinished = {
            dragging?.let(onSeek)
            dragging = null
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(ComponentDimens.scrubberHeight)
            .semantics {
                contentDescription = label
                stateDescription = description
            },
        thumb = { Box(Modifier.size(ComponentDimens.scrubberThumb).background(x.coral, CircleShape)) },
        track = { state ->
            Canvas(Modifier.fillMaxWidth().height(ComponentDimens.progressBar)) {
                val r = CornerRadius(size.height / 2)
                val range = state.valueRange
                val f = (state.value - range.start) / (range.endInclusive - range.start)
                drawRoundRect(x.onDeep.copy(alpha = ComponentDimens.SCRUBBER_TRACK_ALPHA), cornerRadius = r)
                drawRoundRect(x.coral, Offset.Zero, Size(size.width * f, size.height), r)
            }
        },
    )
}

/**
 * The chip row's spacing: centred with 8 dp gaps when there is room; closes the gaps evenly to no
 * less than 4 dp when the chips are a little too wide (the mockup's row fills the card to within
 * 1 dp, and tabular digits make "1.2x" wider); below that the FlowRow wraps.
 */
internal object ChipRowArrangement : Arrangement.Horizontal {
    override val spacing: Dp = Spacing.space1

    override fun Density.arrange(
        totalSize: Int,
        sizes: IntArray,
        layoutDirection: LayoutDirection,
        outPositions: IntArray,
    ) {
        if (sizes.isEmpty()) return
        val gaps = sizes.size - 1
        val room = totalSize - sizes.sum()
        val preferred = Spacing.space2.roundToPx()
        val gap = if (gaps == 0) 0 else minOf(preferred, room / gaps).coerceAtLeast(spacing.roundToPx())
        var x = ((room - gap * gaps) / 2).coerceAtLeast(0)
        val order = if (layoutDirection == LayoutDirection.Ltr) sizes.indices else sizes.indices.reversed()
        for (i in order) {
            outPositions[i] = x
            x += sizes[i] + gap
        }
    }
}
