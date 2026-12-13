// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppSnackbar
import com.publicshare.readlark.ui.components.BannerKind
import com.publicshare.readlark.ui.components.BookCover
import com.publicshare.readlark.ui.components.BookRowStatus
import com.publicshare.readlark.ui.components.PlayButtonState
import com.publicshare.readlark.ui.screens.library.FirstImport
import com.publicshare.readlark.ui.screens.library.LibraryActions
import com.publicshare.readlark.ui.screens.library.LibraryBook
import com.publicshare.readlark.ui.screens.library.LibraryScreen
import com.publicshare.readlark.ui.screens.library.LibraryUiState
import com.publicshare.readlark.ui.screens.onboarding.FirstRunCard
import com.publicshare.readlark.ui.screens.reader.ReaderActions
import com.publicshare.readlark.ui.screens.reader.ReaderPlayer
import com.publicshare.readlark.ui.screens.reader.ReaderScreen
import com.publicshare.readlark.ui.screens.reader.ReaderUiState

/** The F11 run in the U3 prototype's numbers: one step's place, voice and card. */
internal data class FirstRunStep(
    val elapsed: Int,
    val spoken: String,
    val paragraph: Int,
    val playing: Boolean = true,
    val natural: Boolean = false,
    val card: FirstRunCard? = null,
    val hint: Boolean = false,
    val snackbar: Boolean = false,
)

private const val CHAPTER_SECONDS = 860 // "−14:20" at 0:00
private const val NATURAL_MB = 351
private const val DONE_MB = 144 // "41% · 144 of 351 MB"
private const val LIVE_LIMIT = 1.4f
private const val SECONDS_PER_MINUTE = 60

private const val S1 = "Nobody in the town could say when the sound had started."
private const val S2 = "It was low and even, lower than any voice, and it came from everywhere at once."
private const val S3 = "Children put their ears to the well stones and swore it was louder there."
private const val S4 = "Dogs ignored it."
private const val S5 = "The church bell, which had always rung a little flat, now seemed to ring in tune with " +
    "something under the hill."

internal val step4 = FirstRunStep(0, S1, 0, playing = false, hint = true)
internal val step5 = FirstRunStep(58, S2, 1)
internal val step6 = FirstRunStep(64, S3, 1, card = FirstRunCard.Offer(NATURAL_MB, LIVE_LIMIT))
internal val step6Untested = step6.copy(card = FirstRunCard.Offer(NATURAL_MB, null))
internal val step7 = FirstRunStep(96, S4, 1, card = FirstRunCard.Downloading(DONE_MB, NATURAL_MB, wifiOnly = true))
internal val step8 = FirstRunStep(250, S4, 1, snackbar = true)
internal val step9 = FirstRunStep(256, S5, 1, natural = true)

private fun clock(seconds: Int) = "%d:%02d".format(seconds / SECONDS_PER_MINUTE, seconds % SECONDS_PER_MINUTE)

/** F11 steps 4 to 9: the first book's Reader at page 1. */
@Composable
internal fun FirstRunReaderDemo(step: FirstRunStep) {
    val voice = stringResource(if (step.natural) R.string.voice_natural else R.string.voice_phone)
    val player = ReaderPlayer(
        position = step.elapsed.toFloat() / CHAPTER_SECONDS,
        positionDescription = "Chapter 1, ${step.elapsed / SECONDS_PER_MINUTE} of 14 minutes",
        elapsed = clock(step.elapsed),
        chapter = "Chapter 1 of 18",
        remaining = "−" + clock(CHAPTER_SECONDS - step.elapsed),
        playState = if (step.playing) PlayButtonState.Pause else PlayButtonState.Play,
        speed = "1.0x",
        speedDescription = stringResource(R.string.speed_chip_description, "1.0"),
        voice = voice,
        timer = null,
        timerDescription = null,
    )
    val hint = if (step.hint) {
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(stringResource(R.string.ready_status)) }
            append(' ')
            append(stringResource(R.string.ready_hint))
        }
    } else {
        null
    }
    val state = ReaderUiState(
        title = "The Quiet Engine",
        location = stringResource(R.string.reader_location, 1, 1),
        banner = hint,
        bannerKind = BannerKind.Info,
        bannerRaised = true,
        firstRun = step.card,
        player = player,
    )
    ReaderScreen(
        state,
        ReaderActions(),
        readerGround(),
        snackbar = {
            if (step.snackbar) {
                AppSnackbar(
                    stringResource(R.string.voice_ready_snackbar),
                    Modifier,
                    stringResource(R.string.action_switch),
                )
            }
        },
    ) { FakeTextPage(page = page1(step.spoken, step.paragraph)) }
}

/** F11 step 3: the first book importing, with what happens next; or a scan, with the sample offered. */
@Composable
internal fun FirstImportDemo(scan: Boolean) {
    val status = if (scan) {
        BookRowStatus.Problem(stringResource(R.string.scan_only_book), danger = false)
    } else {
        BookRowStatus.Importing(FIRST_READ_FRACTION) {}
    }
    val meta = if (scan) "312 pages · 4.2 MB" else stringResource(R.string.import_reading_pages)
    val book = LibraryBook("fake-quiet-engine", "The Quiet Engine", meta, BookCover.Letter('Q', 0), status)
    LibraryScreen(
        LibraryUiState(books = listOf(book), firstImport = if (scan) FirstImport.Scan else FirstImport.Reading),
        LibraryActions(),
    )
}

private const val FIRST_READ_FRACTION = 24f / 312f // "24 of 312"
