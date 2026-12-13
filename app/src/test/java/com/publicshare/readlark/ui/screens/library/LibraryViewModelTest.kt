// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.library

import com.publicshare.readlark.ui.screens.voices.VoiceKind
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import kotlinx.coroutines.cancel
import androidx.lifecycle.viewModelScope
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.publicshare.readlark.data.AppStorage
import com.publicshare.readlark.data.extract.ExtractDatabase
import com.publicshare.readlark.data.extract.ExtractedPageStore
import com.publicshare.readlark.data.extract.ExtractionScheduler
import com.publicshare.readlark.data.extract.ExtractionStatus
import com.publicshare.readlark.data.library.DocumentEntity
import com.publicshare.readlark.data.library.DocumentWithPosition
import com.publicshare.readlark.data.library.FileState
import com.publicshare.readlark.data.library.LibraryDatabase
import com.publicshare.readlark.data.library.ReadingPositionEntity
import com.publicshare.readlark.data.library.SourceType
import com.publicshare.readlark.data.extract.DocStatus
import com.publicshare.readlark.importing.ImportOutcome
import com.publicshare.readlark.importing.ImportTracker
import com.publicshare.readlark.importing.IncomingShareHandler
import com.publicshare.readlark.importing.PasteDraft
import com.publicshare.readlark.library.BookDeletion
import com.publicshare.readlark.library.BookRemover
import com.publicshare.readlark.navigation.AppEvents
import com.publicshare.readlark.navigation.LibraryEffect
import com.publicshare.readlark.nowplaying.NowPlaying
import com.publicshare.readlark.nowplaying.NowPlayingSource
import com.publicshare.readlark.playback.DocumentAudio
import com.publicshare.readlark.segments.index.SegmentIndex
import com.publicshare.readlark.segments.index.SegmentIndexDatabase
import com.publicshare.readlark.testing.FakeClock
import com.publicshare.readlark.ui.components.BookCover
import com.publicshare.readlark.ui.components.PlayButtonState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.time.Duration.Companion.minutes
import java.time.Instant

/** F02-AT01 (order), F02-AT03 (remove the playing book), duplicate Remove, F02-AT04 (missing file), meta lines. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val libraryDb = Room.inMemoryDatabaseBuilder(context, LibraryDatabase::class.java)
        .allowMainThreadQueries().build()
    private val extractDb = Room.inMemoryDatabaseBuilder(context, ExtractDatabase::class.java)
        .allowMainThreadQueries().build()
    private val segmentDb = Room.inMemoryDatabaseBuilder(context, SegmentIndexDatabase::class.java)
        .allowMainThreadQueries().build()
    private val storage = AppStorage(context)
    private val clock = FakeClock(Instant.parse("2026-12-04T09:00:00Z"))
    private val player = FakePlayer()
    private lateinit var rows: LibraryRows
    private lateinit var viewModel: LibraryViewModel
    private val cardVisible = kotlinx.coroutines.flow.MutableStateFlow(false)
    private var dismissed = false
    private var supported = false
    private val donation = object : DonationCardSource {
        override val visible = cardVisible
        override fun support() {
            supported = true
        }
        override suspend fun dismiss() {
            dismissed = true
            cardVisible.value = false
        }
    }

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        val audio = DocumentAudio(SegmentIndex(segmentDb, storage.segmentsDir, { Long.MAX_VALUE }))
        val deletion = BookDeletion(libraryDb.library(), extractDb.pages(), extractDb.extract(), audio, storage)
        val scheduler = ExtractionScheduler(context)
        val status = ExtractionStatus(ExtractedPageStore(extractDb.pages()), scheduler)
        rows = LibraryRows(libraryDb.library(), status, extractDb.pages(), deletion, storage, context)
        val shares = IncomingShareHandler({ ImportOutcome.NotPdf }, PasteDraft(), kotlinx.coroutines.MainScope())
        val remover = BookRemover(context, libraryDb.library(), scheduler)
        viewModel = LibraryViewModel(
            rows, ImportTracker(), shares, player,
            LibraryActionsDeps(
                libraryDb.library(), deletion, remover, AppEvents(), clock, donation, { flowOf(VoiceKind.Phone) },
            ),
            context,
        )
    }

    @After fun tearDown() {
        // Stop the ViewModel's flows and their databases before Main is reset: a flow producing on IO
        // could otherwise resume its collector on Main while it is being reset (seen in full builds).
        viewModel.viewModelScope.cancel()
        libraryDb.close()
        extractDb.close()
        segmentDb.close()
        Dispatchers.resetMain()
        storage.libraryDir.deleteRecursively()
    }

    private suspend fun book(docSha: String, title: String, addedAt: Long, withFile: Boolean = true) {
        val doc = DocumentEntity(docSha, title, SourceType.PDF, 12, 9, FileState.PRESENT, null, addedAt, addedAt)
        libraryDb.library().insert(doc)
        if (withFile) File(storage.libraryDir.apply { mkdirs() }, "$docSha.pdf").writeText("%PDF-1.4")
    }

    /** The titles once they read [expected] (Room tells the list about changes on its own thread). */
    private suspend fun titlesBecome(expected: List<String>) =
        viewModel.state.first { s -> s.books.map { it.title } == expected }

    /** Waits, in real time, for work the ViewModel does on the IO dispatcher. */
    private fun eventually(check: () -> Boolean) {
        val deadline = System.currentTimeMillis() + WAIT_MS
        while (!check() && System.currentTimeMillis() < deadline) Thread.sleep(POLL_MS)
        assertEquals(true, check())
    }

    @Test fun f02At01OpeningBThenAPutsAFirst() = runTest {
        book("a", "A", addedAt = 1)
        book("b", "B", addedAt = 2)
        book("c", "C", addedAt = 3)
        titlesBecome(listOf("C", "B", "A")) // never opened: by when they were added
        viewModel.onOpen("b")
        assertEquals(LibraryEffect.OpenReader("b"), viewModel.effects.first())
        clock.advance(1.minutes)
        viewModel.onOpen("a")
        assertEquals(LibraryEffect.OpenReader("a"), viewModel.effects.first())
        titlesBecome(listOf("A", "B", "C"))
    }

    @Test fun f02At03RemovingThePlayingBookStopsPlaybackFirst() = runTest {
        book("playing", "The Quiet Engine", addedAt = 1)
        val cover = BookCover.Letter('T', 0)
        player.now.value = NowPlaying("playing", "The Quiet Engine", "", cover, PROGRESS, PlayButtonState.Pause)
        viewModel.onRemove("playing")
        assertEquals(1, player.stops)
        assertNull(player.now.value) // the mini player hides
        eventually { kotlinx.coroutines.runBlocking { libraryDb.library().get("playing") } == null }
    }

    @Test fun aSecondRemoveForTheSameBookIsIgnored() = runTest {
        book("x", "X", addedAt = 1)
        player.now.value = NowPlaying("x", "X", "", BookCover.Letter('X', 0), 0f, PlayButtonState.Pause)
        viewModel.onRemove("x")
        viewModel.onRemove("x")
        assertEquals(1, player.stops)
    }

    @Test fun f02At04AMissingCopyIsReportedAndShownDimmed() = runTest {
        book("lost", "Lost Book", addedAt = 1, withFile = false)
        viewModel.onOpen("lost")
        assertEquals(LibraryEffect.FileMissing("lost"), viewModel.effects.first())
        assertEquals(FileState.MISSING, libraryDb.library().get("lost")?.fileState)
        val row = viewModel.state.first { s -> s.books.any { it.dimmed } }.books.single()
        assertEquals(context.getString(com.publicshare.readlark.R.string.error_imp_05_title),
            (row.status as com.publicshare.readlark.ui.components.BookRowStatus.Problem).message)
    }

    /** F10-AT06 (ViewModel): the Library shows the card when the rule says so; either button ends it for good. */
    @Test fun f10At06TheCardFollowsTheRuleAndEitherButtonEndsIt() = runTest {
        cardVisible.value = true
        assertTrue(viewModel.state.first { !it.loading }.donationCard)
        viewModel.onSupport()
        eventually { dismissed }
        assertTrue("the page opened", supported)
        assertFalse("and the card is gone", viewModel.state.first { !it.loading }.donationCard)
    }

    @Test fun renameStoresTheTrimmedTitleAndIgnoresBadOnes() = runTest {
        book("r", "Old title", addedAt = 1)
        viewModel.onRename("r", "  New title  ")
        eventually { kotlinx.coroutines.runBlocking { libraryDb.library().get("r") }?.title == "New title" }
        viewModel.onRename("r", "   ")
        viewModel.onRename("r", "x".repeat(TITLE_MAX + 1))
        Thread.sleep(POLL_MS * 5)
        assertEquals("New title", libraryDb.library().get("r")?.title)
    }

    @Test fun f02MetaLines() {
        fun data(position: Int?, opened: Long, type: SourceType = SourceType.PDF, chars: Int? = null) = RowData(
            DocumentWithPosition(
                DocumentEntity("d", "T", type, 312, 9, FileState.PRESENT, null, DAY0, opened),
                position?.let { ReadingPositionEntity("d", 1, 0, 1, it, opened) },
            ),
            DocStatus.Ready,
            missing = false,
            characters = chars,
        )
        assertEquals("Playing · 312 pages · today", rows.meta(data(410, NOW), playing = true, now = clock))
        assertEquals("Finished · 312 pages · 3 days ago", rows.meta(data(1000, NOW - 3 * DAY), false, clock))
        assertEquals("312 pages · yesterday", rows.meta(data(410, NOW - DAY), false, clock))
        assertEquals("312 pages · new", rows.meta(data(null, DAY0), false, clock))
        val pasted = data(null, DAY0, SourceType.PASTE, PASTED_CHARS)
        assertEquals("Pasted text · 12,400 characters · new", rows.meta(pasted, false, clock))
        assertEquals("312 pages · 6 days ago", rows.meta(data(10, NOW - 6 * DAY), false, clock))
        assertEquals("312 pages · 27 Nov", rows.meta(data(10, NOW - 7 * DAY), false, clock))
    }

    private class FakePlayer : NowPlayingSource {
        val now = MutableStateFlow<NowPlaying?>(null)
        override val nowPlaying = now
        var stops = 0

        override fun playPause() = Unit

        override fun stop() {
            stops++
            now.value = null
        }
    }

    private companion object {
        const val WAIT_MS = 5_000L
        const val PROGRESS = 0.4f
        const val PASTED_CHARS = 12_400
        const val POLL_MS = 20L
        val NOW: Long = Instant.parse("2026-12-04T09:00:00Z").toEpochMilli()
        const val DAY = 24L * 60 * 60 * 1000
        val DAY0: Long = NOW - 30 * DAY
    }
}
