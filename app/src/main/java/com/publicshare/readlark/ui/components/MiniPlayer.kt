// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Spacing

/**
 * DESIGN_SYSTEM.md › Mini player: a floating `deep` card (`radius-xl`) docked on the Library whenever
 * a book is loaded. A 3 dp coral progress line across the top, the cover, the title and one [meta]
 * line ("Page 128 · 2 h 10 min left", "Preparing audio, about 8 s", "Finished · tap to play again"),
 * and the small play button on the right.
 *
 * Tapping the card calls [onOpen] (the Reader at the current sentence); the button calls
 * [onPlayPause] and never starts playback by itself (I5). The caller hides it when no book is
 * loaded and places it 12 dp from the screen edges. Swiping it does nothing (PL1).
 */
@Composable
fun MiniPlayer(
    title: String,
    meta: String,
    cover: BookCover,
    progress: Float,
    playState: PlayButtonState,
    onOpen: () -> Unit,
    onPlayPause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val x = AppTheme.extended
    val shape = MaterialTheme.shapes.extraLarge
    val source = remember { MutableInteractionSource() }
    val label = stringResource(R.string.mini_player_label)
    PressedOverlay(x.onDeep) {
        Surface(
            onClick = onOpen,
            modifier = modifier
                .fillMaxWidth()
                .focusRing(source, shape.radius())
                .semantics { paneTitle = label },
            shape = shape,
            color = x.deep,
            contentColor = x.onDeep,
            interactionSource = source,
        ) {
            Column {
                OnDeepProgress(progress)
                Row(
                    modifier = Modifier
                        .heightIn(min = ComponentDimens.miniRowMinHeight)
                        .padding(
                            start = Spacing.space4,
                            end = Spacing.space3,
                            top = ComponentDimens.miniPaddingVertical,
                            bottom = ComponentDimens.miniPaddingVertical,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.space3),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CoverTile(cover, Modifier.size(ComponentDimens.miniCoverWidth, ComponentDimens.miniCoverHeight))
                    Column(Modifier.weight(1f)) {
                        Text(
                            title,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = x.onDeep.copy(alpha = ComponentDimens.ON_DEEP_MUTED_ALPHA),
                        )
                    }
                    PlayButton(playState, onPlayPause, size = PlayButtonSize.Small)
                }
            }
        }
    }
}

/** The 3 dp line: coral fill on a 20% `on-deep` track. Decorative; the meta line says where you are. */
@Composable
private fun OnDeepProgress(progress: Float) {
    val x = AppTheme.extended
    Box(
        Modifier
            .fillMaxWidth()
            .height(ComponentDimens.miniProgress)
            .background(x.onDeep.copy(alpha = ComponentDimens.MINI_TRACK_ALPHA))
            .clearAndSetSemantics {},
    ) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().background(x.coral))
    }
}
