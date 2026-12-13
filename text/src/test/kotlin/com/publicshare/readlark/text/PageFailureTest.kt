// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** U07 and F06-AT08 (I11): a bad page fails alone. U08: a page over budget fails and is skipped. */
class PageFailureTest {
    private fun good(index: Int) = page(index) { paragraph("Page ${index + 1} reads well.", indent = false) }

    @Test fun aMalformedPageFailsAloneAndTheRestExtract() {
        val bad = PageText(1, Float.NaN, PageDsl.LETTER_H, listOf(TextLine("Broken", PdfRect(0f, 0f, 1f, 1f))))
        val result = TextPipeline().process(listOf(good(0), bad, good(2)))
        assertEquals(PageResult(1, PageStatus.FAILED, PageFailure.MALFORMED), result.pages[1])
        assertEquals(listOf(PageStatus.OK, PageStatus.FAILED, PageStatus.OK), result.pages.map { it.status })
        assertEquals(listOf("Page one reads well.", "Page three reads well."), result.units.map { it.text })
    }

    @Test fun aLineWithBrokenGeometryFailsItsPageOnly() {
        val broken = TextLine("Broken", PdfRect(0f, Float.NaN, 1f, 1f))
        val bad = PageText(1, PageDsl.LETTER_W, PageDsl.LETTER_H, listOf(broken))
        val result = TextPipeline().process(listOf(good(0), bad))
        assertEquals(PageFailure.MALFORMED, result.pages[1].failure)
        assertEquals(1, result.units.size)
    }

    @Test fun aPageOverTheCharacterBudgetIsSkipped() {
        val huge = page(1) { line("a ".repeat(TextTuning.MAX_PAGE_CHARS / 2 + 1), 72f, 100f) }
        val result = TextPipeline().process(listOf(good(0), huge, good(2)))
        assertEquals(PageResult(1, PageStatus.FAILED, PageFailure.OVER_BUDGET), result.pages[1])
        assertEquals(2, result.units.size)
    }

    @Test fun aPageOverTheTimeBudgetIsSkipped() {
        val pages = listOf(good(0), good(1), good(2))
        val result = TextPipeline(budget = PageBudget(ticker = clockThatJumpsOnPage(1))).process(pages)
        assertEquals(PageResult(1, PageStatus.FAILED, PageFailure.OVER_BUDGET), result.pages[1])
        assertEquals(listOf("Page one reads well.", "Page three reads well."), result.units.map { it.text })
        assertTrue(TextPipeline().process(pages).pages.all { it.status == PageStatus.OK })
    }

    @Test fun scannedAndFailedInputPagesPassThrough() {
        val scan = PageText(1, PageDsl.LETTER_W, PageDsl.LETTER_H, emptyList(), PageStatus.SCANNED)
        val result = TextPipeline().process(listOf(good(0), scan))
        assertEquals(PageResult(1, PageStatus.SCANNED), result.pages[1])
    }

    /** A clock that reads 0 until the pipeline starts page [position], then runs 3 s per read there. */
    private fun clockThatJumpsOnPage(position: Int): () -> Long {
        var reads = 0
        // prepare() reads the clock once at start and once per line; pages here have one line each.
        return {
            reads++
            val page = (reads - 1) / 2
            if (page == position && (reads - 1) % 2 == 1) JUMP else 0L
        }
    }

    private companion object {
        const val JUMP = 3_000_000_000L
    }
}
