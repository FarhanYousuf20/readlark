// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import com.publicshare.readlark.ui.screens.reader.ScanPage
import com.publicshare.readlark.ui.screens.reader.scanPageBanner
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.PlayButtonState
import com.publicshare.readlark.ui.screens.reader.ReaderActions
import com.publicshare.readlark.ui.screens.reader.ReaderPage
import com.publicshare.readlark.ui.screens.reader.ReaderPlayer
import com.publicshare.readlark.ui.screens.reader.ReaderScreen
import com.publicshare.readlark.ui.screens.reader.ReaderUiState

private const val ELAPSED_FRACTION = 0.39f
private const val SCAN_FRACTION = 0.44f // RD1-scan: 13:40 of 31 minutes
private const val TIMER_MINUTES = 30
private const val NEXT_TEXT_PAGE = 130
private const val CHAPTER = 4
private const val PAGE = 128

@Composable
internal fun fakePlayer(state: PlayButtonState, status: String? = null, scan: Boolean = false) = ReaderPlayer(
    position = if (scan) SCAN_FRACTION else ELAPSED_FRACTION,
    positionDescription = if (scan) "Chapter 4, 14 of 31 minutes" else "Chapter 4, 12 of 31 minutes",
    elapsed = if (scan) "13:40" else "12:04",
    chapter = "Chapter 4 of 18",
    remaining = if (scan) "−17:34" else "−19:10",
    playState = state,
    speed = "1.2x",
    speedDescription = stringResource(R.string.speed_chip_description, "1.2"),
    voice = "Natural",
    timer = "30:00",
    timerDescription = pluralStringResource(R.plurals.timer_chip_description, TIMER_MINUTES, TIMER_MINUTES),
    status = status,
)

@Composable
internal fun fakeReader(player: ReaderPlayer, page: Int = PAGE) = ReaderUiState(
    title = "The Quiet Engine",
    location = stringResource(R.string.reader_location, CHAPTER, page),
    player = player,
)

/** RD1: playing, paused (Ready) and preparing, all on page 128. */
@Composable
internal fun ReaderDemo(state: PlayButtonState, status: String? = null) {
    ReaderScreen(fakeReader(fakePlayer(state, status)), ReaderActions(), readerGround()) { FakeTextPage() }
}

@Composable
internal fun preparingStatus(seconds: Int) = pluralStringResource(R.plurals.preparing_status, seconds, seconds)

/** RD1-scan: page 129 has no text layer; the banner says so and playback skips to 130. */
@Composable
internal fun ReaderScanDemo() {
    val banner = scanPageBanner(ScanPage(NEXT_TEXT_PAGE))
    ReaderScreen(
        fakeReader(fakePlayer(PlayButtonState.Pause, scan = true), page = NEXT_TEXT_PAGE - 1).copy(banner = banner),
        ReaderActions(),
        readerGround(),
    ) { FakeScanPage() }
}

/** RD1-error: the page could not be drawn; [failures] in a row (3 suggests Text view). */
@Composable
internal fun ReaderErrorDemo(failures: Int) {
    ReaderScreen(
        fakeReader(fakePlayer(PlayButtonState.Pause)).copy(page = ReaderPage.Failed(failures)),
        ReaderActions(),
        readerGround(),
    ) { FakeTextPage() }
}

/** SH3-banners, E-PLY-03: the catalogue puts "Cooling down…" in the player's status line (PL6). */
@Composable
internal fun CoolingDownDemo() {
    val status = stringResource(R.string.cooling_down) + " " + stringResource(R.string.error_ply_03)
    ReaderDemo(PlayButtonState.Preparing, status)
}

/** PL6-long: the third long wait in 10 minutes; the one-tap offer above the card (F04). */
@Composable
internal fun LongWaitDemo() {
    val player = fakePlayer(PlayButtonState.Preparing, preparingStatus(LONG_WAIT_SECONDS))
    ReaderScreen(fakeReader(player).copy(offer = true), ReaderActions(), readerGround()) { FakeTextPage() }
}

private const val LONG_WAIT_SECONDS = 40

/** RD1 with a sleep timer set to the end of the chapter: the chip says "End of ch." (F08). */
@Composable
internal fun ChapterTimerReaderDemo() {
    val player = fakePlayer(PlayButtonState.Pause).copy(
        timer = stringResource(R.string.timer_chip_end_of_chapter),
        timerDescription = stringResource(R.string.timer_chip_end_of_chapter_description),
    )
    ReaderScreen(fakeReader(player), ReaderActions(), readerGround()) { FakeTextPage() }
}

@Composable
internal fun readerGround() = Modifier.background(MaterialTheme.colorScheme.background)

