// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.extract

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.publicshare.readlark.testing.FakePdfSource
import com.publicshare.readlark.testing.SampleBook
import com.publicshare.readlark.testing.SampleBooks
import com.publicshare.readlark.text.PageStatus
import com.publicshare.readlark.text.PageText
import com.publicshare.readlark.text.PdfOpenError
import com.publicshare.readlark.text.PdfOpenResult
import com.publicshare.readlark.text.PdfTextDocument
import com.publicshare.readlark.text.PdfTextSource
import com.publicshare.readlark.text.TextPipeline
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.URI

/**
 * P4-03 on the JVM with fake PDFs: the order (current page plus 3 first), resume after a kill
 * (F01-AT08's data half), page failures (F06-AT08, I11), the per-page budget (U08) and scans
 * (F01-AT05's data half). The real androidx.pdf runs in PdfExtractionTest on the emulator.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DocumentExtractorTest {
    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(),
        ExtractDatabase::class.java,
    ).allowMainThreadQueries().build()
    private val store = ExtractedPageStore(db.pages())

    @After fun close() = db.close()

    private fun source(book: SampleBook) = FakePdfSource(mapOf(book.uri to book))

    @Test fun theCurrentPagePlusThreeComeFirst() = runTest {
        val book = SampleBooks.long(40)
        val source = source(book)
        val progress = mutableListOf<ExtractionProgress>()
        DocumentExtractor(source, store).extract("doc", book.uri, start = 20) { progress += it }
        assertEquals(listOf(20, 21, 22, 23), source.pagesRead.take(4).map { it.second })
        assertEquals(false, progress[2].ready)
        assertEquals(true, progress[3].ready)
        assertEquals(40, store.extracted("doc").size)
        assertTrue(progress.first { it.textReady }.extracted <= 12)
    }

    @Test fun f01At08AKilledRunResumesWithoutReadingStoredPagesAgain() = runTest {
        val book = SampleBooks.long(30)
        val first = source(book)
        val killed = runCatching {
            DocumentExtractor(first, store).extract("doc", book.uri) {
                if (it.extracted == 7) throw CancellationException("killed")
            }
        }
        assertTrue(killed.exceptionOrNull() is CancellationException)
        val storedBefore = store.extracted("doc")
        assertEquals(7, storedBefore.size)

        val second = source(book)
        val outcome = DocumentExtractor(second, store).extract("doc", book.uri)
        assertEquals(ExtractionOutcome.Done(30, scanOnly = false, failedPages = 0), outcome)
        assertTrue(second.pagesRead.none { it.second in storedBefore })
        assertEquals(23, second.pagesRead.size)
        assertEquals((0 until 30).toSet(), store.extracted("doc"))
    }

    @Test fun f06At08AFailedPageFailsAloneAndTheRestExtract() = runTest {
        val book = SampleBooks.withFailedPage
        val outcome = DocumentExtractor(source(book), store).extract("doc", book.uri)
        assertEquals(ExtractionOutcome.Done(2, scanOnly = false, failedPages = 1), outcome)
        val pages = store.load("doc", 0..1)
        assertEquals(listOf(PageStatus.OK, PageStatus.FAILED), pages.map { it.status })
    }

    @Test fun aPageThatThrowsIsStoredAsFailedAndExtractionGoesOn() = runTest {
        val good = SampleBooks.long(5).pages
        val throwing = scripted(5) { i -> if (i == 2) error("parser died") else good[i] }
        val outcome = DocumentExtractor(throwing, store).extract("doc", URI("test:throwing"))
        assertEquals(ExtractionOutcome.Done(5, scanOnly = false, failedPages = 1), outcome)
        assertEquals(PageStatus.FAILED, store.load("doc", 2..2).single().status)
        assertEquals(4, store.load("doc", 0..4).count { it.status == PageStatus.OK })
    }

    @Test fun u08APageOverTheTimeBudgetFailsAndIsSkipped() = runTest {
        val good = SampleBooks.long(4).pages
        val slow = scripted(4) { i ->
            if (i == 1) delay(SLOW_MILLIS)
            good[i]
        }
        val outcome = DocumentExtractor(slow, store).extract("doc", URI("test:slow"))
        assertEquals(ExtractionOutcome.Done(4, scanOnly = false, failedPages = 1), outcome)
        assertEquals(PageStatus.FAILED, store.load("doc", 1..1).single().status)
    }

    @Test fun u08APageOverTheCharacterBudgetFails() = runTest {
        val good = SampleBooks.long(2).pages
        val huge = good[1].copy(lines = List(HUGE_LINES) { good[1].lines[0].copy(text = "x".repeat(HUGE_LINE)) })
        val source = scripted(2) { if (it == 1) huge else good[0] }
        val outcome = DocumentExtractor(source, store).extract("doc", URI("test:huge"))
        assertEquals(1, (outcome as ExtractionOutcome.Done).failedPages)
    }

    @Test fun f01At05AScanOnlyBookStopsAfterTwentyPages() = runTest {
        val scans = SampleBook("scans", "Scans", List(50) { PageText(it, 612f, 792f, emptyList(), PageStatus.SCANNED) })
        val source = source(scans)
        val progress = mutableListOf<ExtractionProgress>()
        val outcome = DocumentExtractor(source, store).extract("doc", scans.uri) { progress += it }
        assertEquals(ExtractionOutcome.Done(50, scanOnly = true, failedPages = 0), outcome)
        assertEquals(20, source.pagesRead.size)
        assertFalse(progress[18].scanOnly)
        assertTrue(progress.last().scanOnly)
    }

    @Test fun aMixedBookIsNotScanOnly() = runTest {
        val book = SampleBooks.withScannedPage
        val outcome = DocumentExtractor(source(book), store).extract("doc", book.uri)
        assertEquals(ExtractionOutcome.Done(3, scanOnly = false, failedPages = 0), outcome)
        assertEquals(PageStatus.SCANNED, store.load("doc", 1..1).single().status)
    }

    @Test fun openFailuresAreReported() = runTest {
        val book = SampleBooks.locked
        assertEquals(
            ExtractionOutcome.OpenFailed(PdfOpenError.LOCKED),
            DocumentExtractor(source(book), store).extract("doc", book.uri),
        )
    }

    @Test fun storedPagesGiveTheFirstText() = runTest {
        val book = SampleBooks.long(40)
        DocumentExtractor(source(book), store).extract("doc", book.uri)
        val text = store.text("doc", 40, 0..3, TextPipeline())
        assertTrue(text.units.isNotEmpty())
        assertTrue(text.units.all { it.anchors.first().page in 0..3 })
        assertTrue(text.units.none { "river" !in it.text && "Page" !in it.text })
    }

    /** A source whose pages come from [page]; it may throw or wait. */
    private fun scripted(count: Int, page: suspend (Int) -> PageText) = object : PdfTextSource {
        override suspend fun open(uri: URI) = PdfOpenResult.Opened(
            object : PdfTextDocument {
                override val pageCount = count

                override suspend fun page(index: Int) = page(index)

                override fun close() = Unit
            },
        )
    }

    private companion object {
        const val SLOW_MILLIS = 5_000L
        const val HUGE_LINES = 3
        const val HUGE_LINE = 70_000
    }
}
