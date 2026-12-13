// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.extract

import com.publicshare.readlark.data.library.DocumentEntity
import com.publicshare.readlark.data.library.SourceType
import com.publicshare.readlark.text.ExtractionOrder
import com.publicshare.readlark.text.ScanRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** A book's F01 state as the Library shows it. */
sealed interface DocStatus {
    data object Ready : DocStatus

    /** "Reading pages…": the job runs and the first pages are not in yet. */
    data class Reading(val extracted: Int, val pageCount: Int) : DocStatus

    /** E-IMP-04: no text in the first 20 pages. */
    data object ScanOnly : DocStatus
}

/**
 * Derives [DocStatus] from what is stored (extract.db) and whether the job runs. Scan-only comes
 * from the stored pages, so it survives WorkManager forgetting the job.
 */
@Singleton
class ExtractionStatus @Inject constructor(
    private val store: ExtractedPageStore,
    private val scheduler: ExtractionScheduler,
) {
    private val scanOnly = ConcurrentHashMap<String, Boolean>()

    fun of(doc: DocumentEntity): Flow<DocStatus> {
        if (doc.sourceType != SourceType.PDF) return flowOf(DocStatus.Ready)
        return combine(store.observeExtractedCount(doc.docSha), scheduler.observe(doc.docSha)) { count, work ->
            val running = work != null && !work.state.isFinished
            status(count, doc.pageCount, running, isScanOnly(doc, count))
        }.distinctUntilChanged()
    }

    /** E-IMP-04 as known now: false until the first 20 pages are stored (playback refuses it, F03). */
    suspend fun scanOnly(doc: DocumentEntity): Boolean =
        doc.sourceType == SourceType.PDF && isScanOnly(doc, store.extracted(doc.docSha).size)

    /** Stops the book's extraction (LB2's Cancel on a "Reading pages…" row). */
    fun cancel(docSha: String) = scheduler.cancel(docSha)

    /** Known once the first 20 pages are stored; remembered, since those pages never change. */
    private suspend fun isScanOnly(doc: DocumentEntity, extracted: Int): Boolean {
        val needed = minOf(ScanRules.CHECK_PAGES, doc.pageCount)
        return scanOnly[doc.docSha] ?: if (extracted < needed) {
            false
        } else {
            val first = store.load(doc.docSha, 0 until needed).associateBy { it.index }
            // Known only once the first pages themselves are stored: an extraction that began mid-book
            // has as many pages, but not those (audit DS-16).
            ScanRules.isScanOnly(doc.pageCount, first).also { if (first.size == needed) scanOnly[doc.docSha] = it }
        }
    }

    companion object {
        fun status(extracted: Int, pageCount: Int, running: Boolean, scanOnly: Boolean): DocStatus = when {
            scanOnly -> DocStatus.ScanOnly
            running && extracted < minOf(ExtractionOrder.READY_PAGES, pageCount) ->
                DocStatus.Reading(extracted, pageCount)
            else -> DocStatus.Ready
        }
    }
}
