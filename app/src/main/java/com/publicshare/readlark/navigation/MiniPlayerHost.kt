// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.publicshare.readlark.nowplaying.NowPlaying
import com.publicshare.readlark.ui.components.MiniPlayer
import com.publicshare.readlark.ui.theme.Spacing
import kotlin.reflect.KClass

/** Routes that dock the mini player (U1, U4 PL1, mockups LB1 and PL1: the Library only; owner, 4 Dec 2026). */
val miniPlayerRoutes: Set<KClass<out Route>> = setOf(Route.Library::class)

const val MINI_PLAYER_TAG = "mini-player"

/** The loaded book and the play command, handed down to the routes that show the mini player. */
class NowPlayingUi(val nowPlaying: NowPlaying?, val onPlayPause: () -> Unit)

val LocalNowPlaying = compositionLocalOf { NowPlayingUi(null) {} }

/** How much of the window's bottom the mini player takes, so snackbars sit above it (DESIGN_SYSTEM: never over it). */
@Stable
class BottomClearance {
    var height: Dp by mutableStateOf(0.dp)
}

val LocalBottomClearance = compositionLocalOf { BottomClearance() }

/**
 * Docks the mini player below [content] when [nowPlaying] is set (P2-04). As in the LB1 mockup the
 * card does not float over the list: the list ends above it, so the last row scrolls fully into
 * view and a focused row is never hidden behind it (ACCESSIBILITY.md, WCAG 2.4.11).
 */
@Composable
fun MiniPlayerHost(
    nowPlaying: NowPlaying?,
    onOpen: (NowPlaying) -> Unit,
    onPlayPause: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (nowPlaying == null) {
        content()
        return
    }
    val clearance = LocalBottomClearance.current
    val density = LocalDensity.current
    DisposableEffect(clearance) { onDispose { clearance.height = 0.dp } }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // The card owns the navigation-bar inset now; the screen above must not pad for it again.
        Box(Modifier.weight(1f).consumeWindowInsets(WindowInsets.navigationBars)) { content() }
        Box(
            Modifier
                .onSizeChanged { clearance.height = with(density) { it.height.toDp() } }
                .navigationBarsPadding()
                .padding(start = Spacing.space3, end = Spacing.space3, bottom = Spacing.space3),
        ) {
            MiniPlayer(
                title = nowPlaying.title,
                meta = nowPlaying.meta,
                cover = nowPlaying.cover,
                progress = nowPlaying.progress,
                playState = nowPlaying.playState,
                onOpen = { onOpen(nowPlaying) },
                onPlayPause = onPlayPause,
                modifier = Modifier.testTag(MINI_PLAYER_TAG),
            )
        }
    }
}
