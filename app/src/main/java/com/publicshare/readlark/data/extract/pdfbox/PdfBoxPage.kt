// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.extract.pdfbox

import android.os.Bundle
import com.publicshare.readlark.text.PageStatus
import com.publicshare.readlark.text.PageText
import com.publicshare.readlark.text.PdfRect
import com.publicshare.readlark.text.TextLine

/** How a page crosses the process boundary: a Bundle of the page size, status, lines and boxes. */
internal object PdfBoxPage {
    private const val WIDTH = "w"
    private const val HEIGHT = "h"
    private const val STATUS = "status"
    private const val TEXTS = "texts"
    private const val BOXES = "boxes"
    private const val SIZES = "sizes"
    private const val PER_BOX = 4
    private const val TOP = 1
    private const val RIGHT = 2
    private const val BOTTOM = 3

    fun pack(page: PageText): Bundle = Bundle().apply {
        putFloat(WIDTH, page.widthPt)
        putFloat(HEIGHT, page.heightPt)
        putString(STATUS, page.status.name)
        putStringArray(TEXTS, page.lines.map { it.text }.toTypedArray())
        putFloatArray(
            BOXES,
            page.lines.flatMap { listOf(it.bounds.left, it.bounds.top, it.bounds.right, it.bounds.bottom) }
                .toFloatArray(),
        )
        putFloatArray(SIZES, page.lines.map { it.fontSizePt ?: Float.NaN }.toFloatArray())
    }

    fun unpack(index: Int, bundle: Bundle): PageText {
        val texts = bundle.getStringArray(TEXTS).orEmpty()
        val boxes = bundle.getFloatArray(BOXES) ?: FloatArray(0)
        val sizes = bundle.getFloatArray(SIZES) ?: FloatArray(0)
        check(boxes.size == texts.size * PER_BOX && sizes.size == texts.size) { "page $index: bad bundle" }
        val lines = texts.mapIndexed { i, text ->
            val b = i * PER_BOX
            TextLine(
                text,
                PdfRect(boxes[b], boxes[b + TOP], boxes[b + RIGHT], boxes[b + BOTTOM]),
                sizes[i].takeUnless { it.isNaN() },
            )
        }
        val status = PageStatus.valueOf(bundle.getString(STATUS) ?: PageStatus.FAILED.name)
        return PageText(index, bundle.getFloat(WIDTH), bundle.getFloat(HEIGHT), lines, status)
    }

    fun failed(index: Int) = PageText(index, 0f, 0f, emptyList(), PageStatus.FAILED)
}
