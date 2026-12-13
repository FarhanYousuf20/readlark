// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.reader

import androidx.compose.ui.geometry.Rect
import com.publicshare.readlark.text.Anchor
import com.publicshare.readlark.text.PageText
import com.publicshare.readlark.text.TextLine

/**
 * F07 page view geometry. A page's extracted text is its lines joined with "\n" (PageCodec), and
 * an anchor is a range in that text (§4.2), so a range maps to the line boxes it covers; inside a
 * line, the characters are taken as evenly wide (we have line boxes, not glyph boxes: E8). Rects
 * are fractions of the page (0–1), as the overlay draws them.
 */
object PageGeometry {
    /** The `page-highlight` boxes for [anchors] on [page] (only the anchors on that page count). */
    fun highlight(page: PageText, anchors: List<Anchor>): List<Rect> {
        if (page.widthPt <= 0f || page.heightPt <= 0f) return emptyList()
        val mine = anchors.filter { it.page == page.index }
        val rects = mutableListOf<Rect>()
        var lineStart = 0
        page.lines.forEach { line ->
            val lineEnd = lineStart + line.text.length
            mine.forEach { a ->
                val from = maxOf(a.charStart, lineStart)
                val to = minOf(a.charEnd, lineEnd)
                if (from < to) rects += part(page, line, (from - lineStart).toFloat(), (to - lineStart).toFloat())
            }
            lineStart = lineEnd + 1 // the "\n" between lines
        }
        return rects
    }

    private fun part(page: PageText, line: TextLine, from: Float, to: Float): Rect {
        val b = line.bounds
        // Audit UI-24: a degenerate box (right before left) gives empty rectangles, not inverted ones.
        val perChar = ((b.right - b.left) / maxOf(1, line.text.length)).coerceAtLeast(0f)
        return Rect(
            (b.left + from * perChar) / page.widthPt,
            b.top / page.heightPt,
            (b.left + to * perChar) / page.widthPt,
            b.bottom / page.heightPt,
        )
    }

    /**
     * F07 tap on the page: the character under ([fx], [fy]), as fractions of the page, in the page's
     * text; null on a figure or blank paper ("nothing happens"). Between lines, the line below.
     */
    fun charAt(page: PageText, fx: Float, fy: Float): Int? {
        if (page.widthPt <= 0f || page.heightPt <= 0f) return null
        val x = fx * page.widthPt
        val y = fy * page.heightPt
        val starts = page.lines.runningFold(0) { at, line -> at + line.text.length + 1 }
        return page.lines.indices.firstNotNullOfOrNull { i ->
            val line = page.lines[i]
            val b = line.bounds
            val onLine = y in b.top - LINE_SLOP..b.bottom + LINE_SLOP && x in b.left - LINE_SLOP..b.right + LINE_SLOP
            if (onLine) {
                val perChar = (b.right - b.left) / maxOf(1, line.text.length)
                starts[i] + ((x - b.left) / perChar).toInt().coerceIn(0, maxOf(0, line.text.length - 1))
            } else {
                null
            }
        }
    }

    /** Points of slack around a line for a finger's tap. */
    private const val LINE_SLOP = 4f
}
