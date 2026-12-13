// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

import java.util.Locale
import kotlin.math.ceil

/** One extracted line after NFKC, still in page geometry. */
internal class Line(val text: SourcedText, val bounds: PdfRect, val fontSizePt: Float?) {
    val width: Float get() = bounds.right - bounds.left
}

/** A page after step 2: its lines normalized, with the band keys header detection compares. */
internal class PreparedPage(val index: Int, val width: Float, val height: Float, val lines: List<Line>) {
    /** "T:" or "B:" plus the digit-free key of every line in the top or bottom band. */
    val bandKeys: Set<String> by lazy { lines.mapNotNull { bandKey(it) }.toSet() }

    fun band(line: Line): Char? = when {
        line.bounds.top < TextTuning.HEADER_BAND * height -> TOP
        line.bounds.bottom > (1 - TextTuning.HEADER_BAND) * height -> BOTTOM
        else -> null
    }

    fun bandKey(line: Line): String? {
        val band = band(line) ?: return null
        val key = DIGITS.replace(line.text.text, "").lowercase(Locale.ROOT).replace(SPACES, " ").trim()
        return if (key.isEmpty()) null else "$band:$key"
    }

    private companion object {
        const val TOP = 'T'
        const val BOTTOM = 'B'
        val DIGITS = portableRegex("""\d""")
        val SPACES = portableRegex("""\s+""")
    }
}

/** A column's edges and its usual top-to-top line step; [index] -1 for lines that span the columns. */
internal class Column(val index: Int, val left: Float, val right: Float, val pitch: Float)

/** A kept line in reading order, with what paragraph detection needs to know about its column. */
internal class CleanLine(val text: SourcedText, val bounds: PdfRect, val wide: Boolean, val column: Column)

/** A page after layout cleanup (step 3): body lines in reading order, then its footnotes. */
internal class CleanPage(val index: Int, val width: Float, val body: List<CleanLine>, val footnotes: List<CleanLine>)

/** Step 3 (§4.1, F06): drops running headers, footers and page numbers, orders columns, finds footnotes. */
internal class LayoutCleaner(private val footnotes: FootnoteMode) {
    fun clean(page: PreparedPage, window: List<PreparedPage>): CleanPage {
        val kept = page.lines.filter { it.text.trim().length > 0 && !isFurniture(page, it, window) }
        val notes = footnoteLines(page, kept).toList()
        val noteSet = notes.toSet()
        val body = kept.filterNot { it in noteSet }
        val noteLines = if (footnotes == FootnoteMode.SKIP) emptyList() else ColumnOrder.order(page, notes)
        return CleanPage(page.index, page.width, ColumnOrder.order(page, body), noteLines)
    }

    /** A page number, or a line that repeats in the same band across the window (or same-side pages). */
    private fun isFurniture(page: PreparedPage, line: Line, window: List<PreparedPage>): Boolean {
        val key = page.bandKey(line)
        val pageNumber = page.band(line) != null && PAGE_NUMBER.matches(line.text.text.trim())
        return pageNumber || key != null &&
            (repeats(key, window) || repeats(key, window.filter { it.index % 2 == page.index % 2 }))
    }

    /** On at least two pages, and on [TextTuning.HEADER_REPEAT] of [pages]. */
    private fun repeats(key: String, pages: List<PreparedPage>): Boolean {
        val hits = pages.count { key in it.bandKeys }
        return hits >= 2 && hits >= ceil(TextTuning.HEADER_REPEAT * pages.size).toInt()
    }

    /** Smaller than the body text and low on the page; none when the PDF gives no font sizes. */
    private fun footnoteLines(page: PreparedPage, lines: List<Line>): Set<Line> {
        // Audit TX-12: a size a broken PDF gives as NaN, infinite or not positive is no size at all.
        val sizes = lines.mapNotNull { it.fontSizePt?.takeIf(::usableSize) }
        if (sizes.size * 2 < lines.size || sizes.isEmpty()) return emptySet()
        val body = sizes.sorted()[sizes.size / 2]
        return lines.filter { line ->
            val size = line.fontSizePt?.takeIf(::usableSize)
            size != null && size <= TextTuning.FOOTNOTE_FONT_RATIO * body &&
                line.bounds.top >= TextTuning.FOOTNOTE_ZONE * page.height
        }.toSet()
    }

    companion object {
        /** "12", "xiv", "Page 3", "3 of 40", "- 7 -". */
        private val PAGE_NUMBER = portableRegex(
            """(?i)(?:page\s+)?(?:\d{1,4}|[ivxlcdm]{1,7})(?:\s*(?:of|/)\s*\d{1,4})?|[-–—]\s*\d{1,4}\s*[-–—]""",
        )

        /** The pages header detection compares with page [position]: [TextTuning.HEADER_WINDOW_PAGES] around it. */
        fun windowFor(position: Int, pageCount: Int): IntRange {
            val size = minOf(TextTuning.HEADER_WINDOW_PAGES, pageCount)
            val first = (position - size / 2).coerceIn(0, pageCount - size)
            return first until first + size
        }
    }
}

/**
 * Reading order (F06 step 3): columns are found where few lines cover the x axis (a gutter); lines
 * that cross a gutter (titles, centred author lines) span the columns. The page is cut into bands
 * at spanning lines; each band reads column by column, left to right.
 */
internal object ColumnOrder {
    /** A gutter may be crossed by one line, or this share of the narrow lines (centred lines above columns). */
    private const val GUTTER_CROSSINGS = 0.05f

    fun order(page: PreparedPage, lines: List<Line>): List<CleanLine> {
        if (lines.isEmpty()) return emptyList()
        val left = lines.minOf { it.bounds.left }
        val right = lines.maxOf { it.bounds.right }
        val narrow = lines.filter { it.width <= TextTuning.WIDE_LINE * (right - left) }
        val gutters = gutters(narrow, TextTuning.MIN_GUTTER * page.width)
        val crosses = { line: Line -> gutters.any { line.bounds.left < it && it < line.bounds.right } }
        val columnOf = { line: Line -> gutters.count { it <= line.bounds.left } }
        val inColumns = narrow.filterNot(crosses)
        val counts = inColumns.groupingBy(columnOf).eachCount()
        val columns = gutters.isNotEmpty() &&
            (0..gutters.size).all { (counts[it] ?: 0) >= TextTuning.MIN_COLUMN_LINES }
        return if (columns) {
            multiColumn(lines, inColumns.toSet(), columnOf, left, right)
        } else {
            singleColumn(lines, left, right)
        }
    }

    private fun singleColumn(lines: List<Line>, left: Float, right: Float): List<CleanLine> {
        val sorted = lines.sortedWith(compareBy({ it.bounds.top }, { it.bounds.left }))
        val column = Column(0, left, right, pitch(sorted))
        return sorted.map { CleanLine(it.text, it.bounds, false, column) }
    }

    private fun multiColumn(
        lines: List<Line>,
        inColumns: Set<Line>,
        columnOf: (Line) -> Int,
        left: Float,
        right: Float,
    ): List<CleanLine> {
        val spanning = lines.filterNot { it in inColumns }.sortedBy { it.bounds.top }
        val byColumn = inColumns.groupBy(columnOf).mapValues { (_, l) -> l.sortedBy { it.bounds.top } }
        val columns = byColumn.mapValues { (index, l) ->
            Column(index, l.minOf { it.bounds.left }, l.maxOf { it.bounds.right }, pitch(l))
        }
        val spanColumn = Column(-1, left, right, pitch(lines.sortedBy { it.bounds.top }))
        val out = ArrayList<CleanLine>(lines.size)
        for (band in 0..spanning.size) {
            byColumn.keys.sorted().forEach { index ->
                byColumn.getValue(index).filter { line -> spanning.count { it.bounds.top < line.bounds.top } == band }
                    .forEach { out += CleanLine(it.text, it.bounds, false, columns.getValue(index)) }
            }
            spanning.getOrNull(band)?.let { out += CleanLine(it.text, it.bounds, true, spanColumn) }
        }
        return out
    }

    /**
     * The middle x of each gap at least [minGap] wide where no more than [GUTTER_CROSSINGS] of
     * [lines] reach across, with lines wholly on both sides of it.
     */
    private fun gutters(lines: List<Line>, minGap: Float): List<Float> {
        if (lines.isEmpty()) return emptyList()
        val allowed = maxOf(1, (lines.size * GUTTER_CROSSINGS).toInt())
        val edges = lines.flatMap { listOf(it.bounds.left to 1, it.bounds.right to -1) }
            .sortedWith(compareBy({ it.first }, { it.second }))
        val out = mutableListOf<Float>()
        var depth = 0
        var gapStart = Float.NaN
        for ((x, step) in edges) {
            val wasOpen = depth <= allowed
            depth += step
            val isOpen = depth <= allowed
            if (!wasOpen && isOpen) gapStart = x
            // NaN (no gap open) compares false, so only a real gap of at least minGap is kept.
            if (wasOpen && !isOpen && gapStart + minGap <= x) out += (gapStart + x) / 2
            if (!isOpen) gapStart = Float.NaN
        }
        val first = lines.minOf { it.bounds.right }
        val last = lines.maxOf { it.bounds.left }
        return out.filter { it > first && it < last }
    }

    /** The median positive top-to-top step between consecutive lines; 0 with fewer than two. */
    private fun pitch(sorted: List<Line>): Float {
        val steps = sorted.zipWithNext { a, b -> b.bounds.top - a.bounds.top }.filter { it > 0f }.sorted()
        return if (steps.isEmpty()) 0f else steps[steps.size / 2]
    }
}

/** A font size footnote detection can compare: finite and above zero (audit TX-12). */
private fun usableSize(size: Float) = size.isFinite() && size > 0f
