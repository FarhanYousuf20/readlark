// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.extract

import com.publicshare.readlark.text.PdfRect
import com.publicshare.readlark.text.TextLine

/**
 * Pairs a page's text lines with its selection boxes (E8 quick run: one box per line, same order).
 * If the counts differ, boxes on the same row and close together (a line split at a wide gap) are
 * merged first; if they still differ, the lines get even stacked boxes over the page, so the text
 * is still read, only layout cleanup has less to go on. No font size: androidx.pdf has none.
 */
internal object LineGeometry {
    /** Two boxes on one row closer than this many points belong to one line. */
    private const val JOIN_GAP = 12f
    private const val MARGIN_SHARE = 0.1f
    private const val HALF = 0.5f

    fun pair(texts: List<String>, boxes: List<PdfRect>, width: Float, height: Float): List<TextLine> {
        val matched = when (texts.size) {
            boxes.size -> boxes
            else -> mergeRows(boxes).takeIf { it.size == texts.size } ?: stacked(texts.size, width, height)
        }
        return texts.zip(matched) { text, box -> TextLine(text, box) }
    }

    private fun mergeRows(boxes: List<PdfRect>): List<PdfRect> {
        val out = mutableListOf<PdfRect>()
        boxes.forEach { box ->
            val last = out.lastOrNull()
            if (last != null && sameRow(last, box) && box.left - last.right in 0f..JOIN_GAP) {
                out[out.size - 1] =
                    PdfRect(last.left, minOf(last.top, box.top), box.right, maxOf(last.bottom, box.bottom))
            } else {
                out += box
            }
        }
        return out
    }

    private fun sameRow(a: PdfRect, b: PdfRect): Boolean {
        val overlap = minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)
        return overlap > HALF * minOf(a.bottom - a.top, b.bottom - b.top)
    }

    /** Even full-width lines down the page, inside a 10% margin. */
    private fun stacked(count: Int, width: Float, height: Float): List<PdfRect> {
        if (count == 0) return emptyList()
        val top = height * MARGIN_SHARE
        val step = height * (1 - 2 * MARGIN_SHARE) / count
        return List(count) { i ->
            PdfRect(width * MARGIN_SHARE, top + i * step, width * (1 - MARGIN_SHARE), top + (i + 1) * step - 1)
        }
    }
}
