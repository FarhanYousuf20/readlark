// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** F01 scan rules, the §4.3 extraction order, and the extract.db page format. */
class ExtractionTest {
    @Test fun currentPagePlusThreeComeFirstThenTheirWindowsThenTheRest() {
        val order = ExtractionOrder.pages(start = 100, pageCount = 800)
        assertEquals(listOf(100, 101, 102, 103), order.take(4))
        assertEquals((96..107).toSet() - (100..103).toSet(), order.subList(4, 12).toSet())
        assertEquals(800, order.size)
        assertEquals((0 until 800).toSet(), order.toSet())
        assertEquals(108, order[12])
        assertEquals(0, order[order.size - 96])
    }

    @Test fun aNewBookStartsAtPageOne() {
        assertEquals((0..8).toList(), ExtractionOrder.pages(0, 20).take(9).sorted())
        assertEquals(listOf(0, 1, 2, 3), ExtractionOrder.pages(0, 20).take(4))
        assertEquals(listOf(0, 1), ExtractionOrder.pages(0, 2))
        assertEquals(0..1, ExtractionOrder.readyPages(0, 2))
        assertEquals(emptyList<Int>(), ExtractionOrder.pages(0, 0))
    }

    /** A run that holds its pages' header windows gives the same units for them as the whole book. */
    @Test fun aRunWithItsWindowsMatchesTheWholeBook() {
        val book = (0 until 30).map { i ->
            page(i) {
                header(if (i % 2 == 0) "${i + 1} THE LONG BOOK" else "CHAPTER TWO ${i + 1}")
                paragraph("Page ${i + 1} begins a paragraph that stays on its page.")
                footer("${i + 1}")
            }
        }
        val whole = TextPipeline().process(book).units.filter { it.anchors.first().page in 10..13 }
        val run = ExtractionOrder.segmentationPages(10..13, book.size)
        val part = TextPipeline().process(book.slice(run), book.size).units.filter { it.anchors.first().page in 10..13 }
        assertEquals(whole.map { it.text to it.anchors }, part.map { it.text to it.anchors })
        assertEquals(4, part.size)
    }

    @Test fun scanRules() {
        assertTrue(ScanRules.isScan(chars = 0, drawn = true))
        assertTrue(ScanRules.isScan(chars = 9, drawn = true))
        assertFalse(ScanRules.isScan(chars = 10, drawn = true))
        assertFalse(ScanRules.isScan(chars = 0, drawn = false)) // a blank page is not a scan
    }

    @Test fun scanOnlyNeedsTheFirstTwentyPagesKnownAndNoneWithText() {
        val scan = { i: Int -> PageText(i, 612f, 792f, emptyList(), PageStatus.SCANNED) }
        val text = { i: Int -> page(i) { paragraph("This page has words on it.", indent = false) } }
        val firstNineteen = (0 until 19).associateWith(scan)
        assertFalse(ScanRules.isScanOnly(100, firstNineteen))
        assertTrue(ScanRules.isScanOnly(100, firstNineteen + (19 to scan(19))))
        assertFalse(ScanRules.isScanOnly(100, firstNineteen + (19 to text(19))))
        assertTrue(ScanRules.isScanOnly(3, (0 until 3).associateWith(scan)))
        val failed = { i: Int -> PageText(i, 0f, 0f, emptyList(), PageStatus.FAILED) }
        assertFalse(ScanRules.isScanOnly(3, (0 until 3).associateWith(failed)), "failed pages are not scans")
        val blank = { i: Int -> PageText(i, 612f, 792f, emptyList(), PageStatus.OK) }
        assertFalse(ScanRules.isScanOnly(3, (0 until 3).associateWith(blank)), "blank pages are not scans")
    }

    @Test fun pagesRoundTripThroughTheCodec() {
        val original = Corpus.documents.getValue("footnotes")[0]
        val decoded = PageCodec.decode(0, PageStatus.OK, PageCodec.text(original), PageCodec.geometry(original))
        assertEquals(original, decoded)
        val noSizes = original.copy(lines = original.lines.map { it.copy(fontSizePt = null) })
        assertEquals(noSizes, PageCodec.decode(0, PageStatus.OK, PageCodec.text(noSizes), PageCodec.geometry(noSizes)))
        val empty = PageText(4, 612f, 792f, emptyList(), PageStatus.SCANNED)
        assertEquals(empty, PageCodec.decode(4, PageStatus.SCANNED, "", PageCodec.geometry(empty)))
    }
}
