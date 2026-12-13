// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.extract

import com.publicshare.readlark.text.ExtractionOrder
import com.publicshare.readlark.text.PageStatus
import com.publicshare.readlark.text.PageText
import com.publicshare.readlark.text.PdfOpenError
import com.publicshare.readlark.text.PdfOpenResult
import com.publicshare.readlark.text.PdfTextDocument
import com.publicshare.readlark.text.PdfTextSource
import com.publicshare.readlark.text.ScanRules
import com.publicshare.readlark.text.TextTuning
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import java.net.URI
import javax.inject.Inject

/** Where extraction of one document stands (F01 states "Reading pages…", Ready, Scan-only). */
data class ExtractionProgress(
    val pageCount: Int,
    val extracted: Int,
    /** F01: the current page and the 3 after it are extracted. */
    val ready: Boolean,
    /** The pages around those are extracted too, so their spoken text can be built (§4.1). */
    val textReady: Boolean,
    /** F01: none of the first 20 pages has text (E-IMP-04). */
    val scanOnly: Boolean,
)

sealed interface ExtractionOutcome {
    data class Done(val pageCount: Int, val scanOnly: Boolean, val failedPages: Int) : ExtractionOutcome

    /** E-IMP-02, -03 or -05. */
    data class OpenFailed(val error: PdfOpenError) : ExtractionOutcome
}

/**
 * Extracts a document's pages into extract.db (§4.3, F01): the current page plus 3 first, then the
 * rest, skipping pages already stored, so a run after process death resumes (F01-AT08). Every page
 * has a budget of about 2 s and 200k characters [A]; a page over it, or one that fails in any way,
 * is stored as FAILED and the rest go on (I11, F06-AT08). Stops early when the book is scan-only.
 */
class DocumentExtractor @Inject constructor(
    private val source: PdfTextSource,
    private val store: ExtractedPageStore,
) {
    suspend fun extract(
        docSha: String,
        uri: URI,
        start: Int = 0,
        onProgress: suspend (ExtractionProgress) -> Unit = {},
    ): ExtractionOutcome {
        val document = when (val opened = source.open(uri)) {
            is PdfOpenResult.Opened -> opened.document
            is PdfOpenResult.Failed -> return ExtractionOutcome.OpenFailed(opened.error)
        }
        return document.use { run(docSha, it, start, onProgress) }
    }

    private suspend fun run(
        docSha: String,
        document: PdfTextDocument,
        start: Int,
        onProgress: suspend (ExtractionProgress) -> Unit,
    ): ExtractionOutcome {
        val count = document.pageCount
        val state = State(docSha, count, start, store.extracted(docSha))
        state.firstPages += store.load(docSha, 0 until minOf(ScanRules.CHECK_PAGES, count)).associateBy { it.index }
        val todo = ExtractionOrder.pages(start, count).filterNot { it in state.done }
        for (index in todo) {
            if (state.scanOnly()) break
            val page = extractPage(document, index)
            store.save(docSha, page)
            state.add(page)
            onProgress(state.progress())
        }
        return ExtractionOutcome.Done(count, state.scanOnly(), state.failed)
    }

    /** One page within its budget; any failure becomes a FAILED page (I11). */
    @Suppress("TooGenericExceptionCaught", "SwallowedException") // I11: no page may stop the book.
    private suspend fun extractPage(document: PdfTextDocument, index: Int): PageText = try {
        val page = withTimeout(TextTuning.MAX_PAGE_MILLIS) { document.page(index) }
        if (page.lines.sumOf { it.text.length + 1 } > TextTuning.MAX_PAGE_CHARS) failed(page) else page
    } catch (e: TimeoutCancellationException) {
        failed(index)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        failed(index)
    }

    private fun failed(index: Int) = PageText(index, 0f, 0f, emptyList(), PageStatus.FAILED)

    private fun failed(page: PageText) =
        PageText(page.index, page.widthPt, page.heightPt, emptyList(), PageStatus.FAILED)

    private class State(val docSha: String, val count: Int, val start: Int, stored: Set<Int>) {
        val done = stored.toMutableSet()
        val firstPages = HashMap<Int, PageText>()
        var failed = 0
        private val ready = ExtractionOrder.readyPages(start, count)
        private val textPages = ExtractionOrder.segmentationPages(ready, count)

        fun add(page: PageText) {
            done += page.index
            if (page.index < ScanRules.CHECK_PAGES) firstPages[page.index] = page
            if (page.status == PageStatus.FAILED) failed++
        }

        fun scanOnly() = ScanRules.isScanOnly(count, firstPages)

        fun progress() = ExtractionProgress(
            pageCount = count,
            extracted = done.size,
            ready = ready.all { it in done },
            textReady = textPages.all { it in done },
            scanOnly = scanOnly(),
        )
    }
}
