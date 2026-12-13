// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.extract

import kotlinx.coroutines.flow.map
import com.publicshare.readlark.text.DocumentText
import com.publicshare.readlark.text.ExtractionOrder
import com.publicshare.readlark.text.PIPELINE_VERSION
import com.publicshare.readlark.text.PageCodec
import com.publicshare.readlark.text.PageText
import com.publicshare.readlark.text.TextPipeline
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import com.publicshare.readlark.text.PageStatus as TextPageStatus

/**
 * Extracted pages in extract.db (A3), keyed by docSha and [PIPELINE_VERSION]: a version bump
 * re-extracts. Page text and geometry use [PageCodec]; no text ever goes to a log (A5).
 */
class ExtractedPageStore @Inject constructor(private val dao: PageDao) {
    suspend fun extracted(docSha: String): Set<Int> = dao.extractedPages(docSha, PIPELINE_VERSION).toSet()

    fun observeExtractedCount(docSha: String): Flow<Int> = dao.observeExtractedCount(docSha, PIPELINE_VERSION)

    fun observeScannedPages(docSha: String): Flow<Set<Int>> =
        dao.observeScannedPages(docSha, PIPELINE_VERSION).map { it.toSet() }

    suspend fun save(docSha: String, page: PageText) {
        val entity = ExtractedPageEntity(
            docSha = docSha,
            pipelineVersion = PIPELINE_VERSION,
            page = page.index,
            status = PageStatus.valueOf(page.status.name),
            text = PageCodec.text(page),
            lineGeometry = PageCodec.geometry(page),
        )
        dao.savePages(listOf(entity))
    }

    @Suppress("SwallowedException") // the page is marked failed; its text never reaches a log
    suspend fun load(docSha: String, pages: IntRange): List<PageText> =
        dao.pageRange(docSha, PIPELINE_VERSION, pages.first, pages.last).map {
            // A stored page that does not decode fails alone (I11), not the whole part (audit TX-06).
            try {
                PageCodec.decode(it.page, TextPageStatus.valueOf(it.status.name), it.text, it.lineGeometry)
            } catch (e: IllegalStateException) {
                PageText(it.page, 0f, 0f, emptyList(), TextPageStatus.FAILED)
            } catch (e: java.nio.BufferUnderflowException) {
                PageText(it.page, 0f, 0f, emptyList(), TextPageStatus.FAILED)
            }
        }

    /**
     * The spoken text of [pages] (§4.1), from the pages around them that header detection needs.
     * Those must be extracted already ([ExtractionProgress.textReady]). Units starting on [pages] only.
     */
    suspend fun text(docSha: String, pageCount: Int, pages: IntRange, pipeline: TextPipeline): DocumentText {
        val run = load(docSha, ExtractionOrder.segmentationPages(pages, pageCount))
        val all = pipeline.process(run, pageCount)
        return all.copy(units = all.units.filter { it.anchors.firstOrNull()?.page in pages })
    }
}
