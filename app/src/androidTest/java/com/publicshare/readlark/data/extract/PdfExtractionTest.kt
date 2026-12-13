// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.extract

import android.content.Context
import android.os.SystemClock
import androidx.room.Room
import com.publicshare.readlark.data.extract.pdfbox.PdfBoxTextSource
import org.junit.runners.Parameterized
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.publicshare.readlark.data.AppStorage
import com.publicshare.readlark.text.PageStatus
import com.publicshare.readlark.text.PageText
import com.publicshare.readlark.text.PdfOpenError
import com.publicshare.readlark.text.PdfOpenResult
import com.publicshare.readlark.text.PdfTextDocument
import com.publicshare.readlark.text.PdfTextSource
import com.publicshare.readlark.text.TextPipeline
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.net.URI
import kotlin.math.abs

/**
 * P4-03 and P4-03b on a device: line text and boxes, scans (F01-AT05), resume after a kill
 * (F01-AT08), and first text from an 800-page book in under 2 s (NFR-PERF-04). Each test runs
 * through this phone's reader (androidx.pdf or PdfBox, [DevicePdfTextSource]) and through PdfBox
 * in the isolated `:pdf` process, so both readers are tested on every emulator.
 * PDFs are written on the device by [TestPdfs].
 */
@RunWith(Parameterized::class)
class PdfExtractionTest(private val reader: String) {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File(context.cacheDir, "pdf-test").apply { mkdirs() }
    private val db = Room.inMemoryDatabaseBuilder(context, ExtractDatabase::class.java).build()
    private val store = ExtractedPageStore(db.pages())
    private val source: PdfTextSource = when (reader) {
        PDFBOX -> PdfBoxTextSource(context)
        else -> DevicePdfTextSource(AndroidPdfTextSource(context), PdfBoxTextSource(context))
    }

    @After fun clean() {
        db.close()
        dir.deleteRecursively()
    }

    private fun opened(file: File): PdfTextDocument =
        (runBlocking { source.open(file.toURI()) } as PdfOpenResult.Opened).document

    @Test fun linesComeWithTheirBoxes() = runBlocking {
        val file = File(dir, "text.pdf").also { TestPdfs.text(it, pages = 3, lines = 5) }
        opened(file).use { doc ->
            assertEquals(3, doc.pageCount)
            val page = doc.page(1)
            assertEquals(PageStatus.OK, page.status)
            assertEquals(TestPdfs.WIDTH.toFloat(), page.widthPt)
            val body = page.lines.filter { it.text.startsWith("Page 2") }
            assertEquals((0 until 5).map { TestPdfs.bodyLine(1, it) }, body.map { it.text.trim() })
            body.forEachIndexed { i, line ->
                val baseline = TestPdfs.FIRST_BASELINE + i * TestPdfs.STEP
                assertTrue("left ${line.bounds.left}", abs(line.bounds.left - TestPdfs.LEFT) < TOLERANCE)
                val bottom = line.bounds.bottom
                assertTrue("bottom $bottom near $baseline", abs(bottom - baseline) < TOLERANCE)
            }
            assertTrue(page.lines.any { it.text.trim() == "THE RIVER BOOK" && it.bounds.top < TestPdfs.FIRST_BASELINE })
        }
    }

    @Test fun aBlankPageIsNotAScan() = runBlocking {
        val file = File(dir, "blank.pdf").also { TestPdfs.text(it, pages = 3, lines = 3, blank = 1) }
        opened(file).use { doc ->
            val blank = doc.page(1)
            assertEquals(PageStatus.OK, blank.status)
            assertTrue(blank.lines.isEmpty())
        }
    }

    @Test fun f01At05AScanOnlyBookIsFoundAndStopsEarly() = runBlocking {
        val file = File(dir, "scan.pdf").also { TestPdfs.scan(it, pages = 25) }
        opened(file).use { doc -> assertEquals(PageStatus.SCANNED, doc.page(0).status) }
        val outcome = DocumentExtractor(source, store).extract("scan", file.toURI())
        assertEquals(ExtractionOutcome.Done(25, scanOnly = true, failedPages = 0), outcome)
        assertEquals(20, store.extracted("scan").size)
    }

    @Test fun damagedAndMissingFilesFailToOpen() = runBlocking {
        val junk = File(dir, "junk.pdf").apply { writeText("this is not a pdf") }
        assertEquals(PdfOpenResult.Failed(PdfOpenError.DAMAGED), source.open(junk.toURI()))
        assertEquals(PdfOpenResult.Failed(PdfOpenError.ACCESS_LOST), source.open(File(dir, "gone.pdf").toURI()))
    }

    /** NFR-PERF-04, P4-03 Done when: open, extract the first pages and build their spoken text in under 2 s. */
    @Test fun anEightHundredPageBookGivesFirstTextInUnderTwoSeconds() = runBlocking(Dispatchers.Default) {
        val file = File(dir, "long.pdf").also { TestPdfs.text(it, pages = LONG_BOOK) }
        val started = SystemClock.elapsedRealtime()
        var firstText = -1L
        var units = 0
        val run = runCatching {
            DocumentExtractor(source, store).extract("long", file.toURI()) { progress ->
                if (progress.textReady) {
                    units = store.text("long", progress.pageCount, 0..3, TextPipeline()).units.size
                    firstText = SystemClock.elapsedRealtime() - started
                    throw CancellationException("first text is enough")
                }
            }
        }
        assertTrue(run.exceptionOrNull() is CancellationException)
        println("P4-03 first text from an $LONG_BOOK-page book via $reader: $firstText ms, $units units")
        assertTrue("first text after $firstText ms", firstText in 0 until FIRST_TEXT_MS)
        assertTrue(units > 0)
    }

    /** F01-AT08's job half: a worker killed mid-book resumes from the stored pages, reading no page twice. */
    @Test fun f01At08TheJobResumesAfterAKill() = runBlocking(Dispatchers.Default) {
        val storage = AppStorage(context)
        val docSha = "resume-test"
        val pdf = File(storage.libraryDir, "$docSha.pdf").also { TestPdfs.text(it, pages = 30, lines = 5) }
        try {
            val killAfter = 8
            val first = worker(DocumentExtractor(CountingSource(source, killAfter), store), storage, docSha)
            assertTrue(runCatching { first.doWork() }.exceptionOrNull() is CancellationException)
            val stored = store.extracted(docSha)
            assertEquals(killAfter, stored.size)

            val secondReads = CountingSource(source)
            val result = worker(DocumentExtractor(secondReads, store), storage, docSha).doWork()
            assertTrue(result is ListenableWorker.Result.Success)
            assertEquals(30, result.outputData.getInt(ExtractionWorker.PAGES, -1))
            assertEquals((0 until 30).toSet(), store.extracted(docSha))
            assertTrue(secondReads.read.none { it in stored })
            assertEquals(30 - killAfter, secondReads.read.size)
        } finally {
            pdf.delete()
        }
    }

    private fun worker(extractor: DocumentExtractor, storage: AppStorage, docSha: String): ExtractionWorker {
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters,
            ) = ExtractionWorker(appContext, workerParameters, extractor, storage)
        }
        return TestListenableWorkerBuilder<ExtractionWorker>(context)
            .setInputData(workDataOf(ExtractionWorker.DOC to docSha))
            .setWorkerFactory(factory)
            .build()
    }

    /** Records which pages were read through it; with [killAfter], the next read dies like a killed process. */
    private class CountingSource(private val inner: PdfTextSource, private val killAfter: Int = Int.MAX_VALUE) :
        PdfTextSource {
        val read = mutableListOf<Int>()

        override suspend fun open(uri: URI): PdfOpenResult = when (val r = inner.open(uri)) {
            is PdfOpenResult.Failed -> r
            is PdfOpenResult.Opened -> PdfOpenResult.Opened(
                object : PdfTextDocument {
                    override val pageCount = r.document.pageCount

                    override suspend fun page(index: Int): PageText {
                        if (read.size == killAfter) throw CancellationException("process killed")
                        return r.document.page(index).also { read += index }
                    }

                    override fun close() = r.document.close()
                },
            )
        }
    }

    companion object {
        const val DEVICE = "this phone's reader"
        const val PDFBOX = "PdfBox"

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun readers(): List<String> = listOf(DEVICE, PDFBOX)

        private const val TOLERANCE = 6f
        private const val LONG_BOOK = 800
        private const val FIRST_TEXT_MS = 2_000L
    }
}
