// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

import java.nio.ByteBuffer

/** F01 scan detection. */
object ScanRules {
    /** A page with drawn content and fewer characters than this is a scan (F01). */
    const val MAX_SCAN_CHARS = 10

    /** A document is scan-only when none of its first this-many pages has text (F01). */
    const val CHECK_PAGES = 20

    /** True if a page with [chars] extracted characters and [drawn] content is image-only. */
    fun isScan(chars: Int, drawn: Boolean): Boolean = drawn && chars < MAX_SCAN_CHARS

    /**
     * True once the first [CHECK_PAGES] pages (or all, if fewer) are known, none has text and at
     * least one is a scan. Pages that failed or are blank do not make a book scan-only.
     */
    fun isScanOnly(pageCount: Int, firstPages: Map<Int, PageText>): Boolean {
        val needed = (0 until minOf(CHECK_PAGES, pageCount)).map { firstPages[it] }
        val known = needed.filterNotNull()
        return known.size == needed.size && known.none(::hasText) && known.any { it.status == PageStatus.SCANNED }
    }

    fun hasText(page: PageText): Boolean = page.status == PageStatus.OK && characters(page) >= MAX_SCAN_CHARS

    /** Non-space characters on the page. */
    fun characters(page: PageText): Int = page.lines.sumOf { line -> line.text.count { !it.isWhitespace() } }
}

/**
 * The order pages are extracted in (§4.3, F01): the current page and the 3 after it first, so the
 * book is Ready; then the rest of their header windows, so their text can be segmented; then the
 * pages after, then the pages before.
 */
object ExtractionOrder {
    /** F01 "Ready when the first 4 pages are extracted": the current page plus 3. */
    const val READY_PAGES = 4

    fun pages(start: Int, pageCount: Int): List<Int> {
        if (pageCount <= 0) return emptyList()
        val first = start.coerceIn(0, pageCount - 1)
        val ready = readyPages(first, pageCount)
        val windows = ready.flatMap { LayoutCleaner.windowFor(it, pageCount) }.sorted()
        val out = LinkedHashSet<Int>()
        out += ready
        out += windows
        out += (first until pageCount)
        out += (0 until first)
        return out.toList()
    }

    /** The pages that must be extracted before the book is Ready. */
    fun readyPages(start: Int, pageCount: Int): IntRange {
        if (pageCount <= 0) return IntRange.EMPTY
        val first = start.coerceIn(0, pageCount - 1) // a negative start is the first page (audit TX-17)
        return first until minOf(pageCount, first + READY_PAGES)
    }

    /** The pages whose extraction lets [pages] be segmented: their header windows (§4.1). */
    fun segmentationPages(pages: IntRange, pageCount: Int): IntRange {
        if (pages.isEmpty()) return pages
        val first = LayoutCleaner.windowFor(pages.first, pageCount).first
        return first..LayoutCleaner.windowFor(pages.last, pageCount).last
    }
}

/**
 * How a page is kept in extract.db (A3 `ExtractedPage`): `text` is the lines joined with "\n" (the
 * anchor space, §4.2); `lineGeometry` holds the page size and each line's box and font size.
 * Format 1: version byte, width, height, line count, then per line left, top, right, bottom and
 * font size (NaN when unknown), all big-endian floats.
 */
object PageCodec {
    private const val VERSION: Byte = 1
    private const val FLOATS_PER_LINE = 5
    private const val HEADER = 1 + Float.SIZE_BYTES * 2 + Int.SIZE_BYTES

    /** A line holding a line break would split in two on decoding (audit TX-06): it is a space. */
    fun text(page: PageText): String = page.lines.joinToString("\n") { it.text.replace('\n', ' ') }

    fun geometry(page: PageText): ByteArray {
        val buffer = ByteBuffer.allocate(HEADER + page.lines.size * FLOATS_PER_LINE * Float.SIZE_BYTES)
        buffer.put(VERSION).putFloat(page.widthPt).putFloat(page.heightPt).putInt(page.lines.size)
        page.lines.forEach {
            buffer.putFloat(it.bounds.left).putFloat(it.bounds.top).putFloat(it.bounds.right).putFloat(it.bounds.bottom)
            buffer.putFloat(it.fontSizePt ?: Float.NaN)
        }
        return buffer.array()
    }

    /** The page back from its stored [text] and [geometry]; a page with no geometry has no lines. */
    fun decode(index: Int, status: PageStatus, text: String, geometry: ByteArray?): PageText {
        if (geometry == null) return PageText(index, 0f, 0f, emptyList(), status)
        val buffer = ByteBuffer.wrap(geometry)
        check(buffer.get() == VERSION) { "unknown page geometry format" }
        val width = buffer.float
        val height = buffer.float
        val count = buffer.int
        val texts = if (count == 0) emptyList() else text.split('\n')
        check(texts.size == count) { "page $index: ${texts.size} lines for $count boxes" }
        val lines = texts.map { line ->
            val rect = PdfRect(buffer.float, buffer.float, buffer.float, buffer.float)
            TextLine(line, rect, buffer.float.takeUnless { it.isNaN() })
        }
        return PageText(index, width, height, lines, status)
    }
}
