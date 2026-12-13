// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.publicshare.readlark.ui.components.BannerKind
import com.publicshare.readlark.ui.components.DialogCard
import com.publicshare.readlark.ui.screens.reader.ReaderActions
import com.publicshare.readlark.ui.screens.reader.ReaderScreen
import com.publicshare.readlark.ui.screens.reader.ReaderUiState
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.publicshare.readlark.R
import com.publicshare.readlark.navigation.MiniPlayerHost
import com.publicshare.readlark.nowplaying.miniPlayerMeta
import com.publicshare.readlark.ui.components.MiniPlayer
import com.publicshare.readlark.ui.components.AppTopBar
import com.publicshare.readlark.ui.components.PlayButtonState
import com.publicshare.readlark.ui.components.BookCover
import com.publicshare.readlark.ui.screens.library.LibraryActions
import com.publicshare.readlark.ui.screens.library.LibraryScreen
import com.publicshare.readlark.ui.theme.Spacing

/** PL1's four states and their second lines, in the board's order. */
private data class MiniState(
    @param:StringRes val caption: Int,
    val play: PlayButtonState,
    val meta: @Composable () -> String,
)

private val miniStates = listOf(
    MiniState(R.string.debug_pl1_paused, PlayButtonState.Play) { miniPlayerMeta(PAGE, MINUTES_LEFT) },
    MiniState(R.string.debug_pl1_playing, PlayButtonState.Pause) { miniPlayerMeta(PAGE, MINUTES_LEFT) },
    MiniState(R.string.debug_pl1_preparing, PlayButtonState.Preparing) {
        pluralStringResource(R.plurals.preparing_status, PREPARING_SECONDS, PREPARING_SECONDS)
    },
    MiniState(R.string.debug_pl1_finished, PlayButtonState.Play) { stringResource(R.string.book_row_finished) },
)

/** PL1 design board: the mini player paused, playing, preparing and finished, one under another. */
@Composable
internal fun MiniPlayerStatesDemo() {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        AppTopBar(stringResource(R.string.debug_pl1_title))
        Column(Modifier.padding(top = Spacing.space1), verticalArrangement = Arrangement.spacedBy(Spacing.space1)) {
            miniStates.forEachIndexed { i, s ->
                Text(
                    stringResource(s.caption),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(
                        start = Spacing.space6,
                        top = if (i == 0) Spacing.space1 else Spacing.space3,
                    ),
                )
                // The app shows one mini player, so TalkBack never meets two: the board's other
                // copies are pictures only.
                Box(if (i == 0) Modifier else Modifier.clearAndSetSemantics {}) {
                    MiniPlayer(
                        "The Quiet Engine",
                        s.meta(),
                        BookCover.Letter('Q', 0),
                        PROGRESS,
                        s.play,
                        {},
                        {},
                        Modifier.padding(horizontal = Spacing.space3),
                    )
                }
            }
        }
    }
}

/** PL1 finished, docked on the Library: "Finished", and Play asks before starting again (F03). */
@Composable
internal fun MiniPlayerFinishedDemo() {
    val finished = fakeNowPlaying(PlayButtonState.Play)
        .copy(meta = stringResource(R.string.book_row_finished), progress = 1f)
    MiniPlayerHost(finished, {}, {}) { LibraryScreen(fakeLibrary, LibraryActions()) }
}

/** PL1 hidden: no book loaded, so no mini player (F03). */
@Composable
internal fun MiniPlayerHiddenDemo() {
    MiniPlayerHost(null, {}, {}) { LibraryScreen(fakeLibrary, LibraryActions()) }
}

/** PL2: the last sentence has been spoken; the position stays at the end, the timer is cleared. */
@Composable
private fun finishedPlayer() = fakePlayer(PlayButtonState.Replay).copy(
    position = 1f,
    positionDescription = "Chapter 18, 10 of 10 minutes",
    elapsed = "9:52",
    chapter = "Chapter 18 of 18",
    remaining = "0:00",
    timer = null,
    timerDescription = null,
)

/** PL2 Player, end of book; [restart] shows F03's confirm after Play again. */
@Composable
internal fun FinishedDemo(restart: Boolean) {
    val banner = buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(stringResource(R.string.finished_banner_lead)) }
        append(" ")
        append(stringResource(R.string.finished_banner_rest))
    }
    val state = ReaderUiState(
        title = "The Quiet Engine",
        location = stringResource(R.string.reader_location, LAST_CHAPTER, LAST_PAGE),
        banner = banner,
        bannerKind = BannerKind.Success,
        player = finishedPlayer(),
    )
    Box(Modifier.fillMaxSize()) {
        Box(if (restart) Modifier.clearAndSetSemantics {} else Modifier) {
            ReaderScreen(state, ReaderActions(), readerGround()) { FakeTextPage(page = PAGE_312) }
        }
        if (restart) {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim),
                contentAlignment = Alignment.Center,
            ) {
                DialogCard(
                    title = stringResource(R.string.restart_title, state.title),
                    message = null,
                    confirmLabel = stringResource(R.string.action_start_again),
                    onConfirm = {},
                    onDismiss = {},
                    modifier = Modifier.padding(horizontal = Spacing.space6),
                    dismissLabel = stringResource(R.string.action_cancel),
                )
            }
        }
    }
}

private const val LAST_CHAPTER = 18
private const val LAST_PAGE = 312
private const val PAGE = 128
private const val MINUTES_LEFT = 130 // 2 h 10 min
private const val PREPARING_SECONDS = 8
private const val PROGRESS = 0.41f
