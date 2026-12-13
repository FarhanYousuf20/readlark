// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.testing

import com.publicshare.readlark.text.PageStatus
import com.publicshare.readlark.text.PageText
import com.publicshare.readlark.text.PdfOpenError
import com.publicshare.readlark.text.PdfRect
import com.publicshare.readlark.text.TextLine
import java.net.URI

/** A book as [FakePdfSource] serves it: extracted pages, or an error at open. */
data class SampleBook(
    val name: String,
    val title: String,
    val pages: List<PageText>,
    val openError: PdfOpenError? = null,
) {
    val uri: URI get() = URI("sample", name, null)

    /** The same book as androidx.pdf extracts it: line bounds but no font sizes (E8 quick run). */
    fun withoutFontSizes(): SampleBook =
        copy(pages = pages.map { page -> page.copy(lines = page.lines.map { it.copy(fontSizePt = null) }) })
}

/**
 * Sample books for tests, as extracted text with geometry on US Letter pages (612 x 792 pt).
 * Text is the design mockups' own story ("The Quiet Engine", RD1, PL2) and the public-domain opening
 * of *Pride and Prejudice* (Project Gutenberg #1342). For real PDFs, see `testdata/`.
 */
object SampleBooks {
    /** Two pages with a running header, page-number footers and a word hyphenated across lines. */
    val quietEngine = SampleBook(
        name = "quiet-engine",
        title = "The Quiet Engine",
        pages = listOf(
            page(
                0,
                listOf(
                    "By the time the river froze, the town had stopped asking where",
                    "the sound came from. It was simply there, under the wind and the",
                    "dogs and the church bell, a floor that every other noise stood on.",
                    "Ada climbed the ridge on the third morning of the cold. The engine",
                    "did not roar; it hummed, and the hum carried the whole valley. She",
                    "had expected smoke, or a wheel, or a door in the hill. There was",
                    "only the sound, and the frost on the grass ly-",
                ),
                header = "THE QUIET ENGINE",
                footer = "127",
            ),
            page(
                1,
                listOf(
                    "ing flat in one direction, as if combed.",
                    "She knelt and put her palm to the ground. Warm. Not warm like a",
                    "hearth, warm like a sleeping animal, a slow warmth that came and went.",
                ),
                header = "THE QUIET ENGINE",
                footer = "128",
            ),
        ),
    )

    /** One page of a public-domain classic, no header or footer. */
    val prideAndPrejudice = SampleBook(
        name = "pride-and-prejudice",
        title = "Pride and Prejudice",
        pages = listOf(
            page(
                0,
                listOf(
                    "It is a truth universally acknowledged, that a single man in",
                    "possession of a good fortune, must be in want of a wife.",
                    "However little known the feelings or views of such a man may be on",
                    "his first entering a neighbourhood, this truth is so well fixed in",
                    "the minds of the surrounding families, that he is considered as the",
                    "rightful property of some one or other of their daughters.",
                ),
            ),
        ),
    )

    /** Three pages; the middle one is an image with no text (E-IMP-04 for that page). */
    val withScannedPage = SampleBook(
        name = "scanned-page",
        title = "Field Notes on Rivers",
        pages = listOf(
            page(0, listOf("Rivers remember their old beds.")),
            PageText(1, PAGE_WIDTH, PAGE_HEIGHT, emptyList(), PageStatus.SCANNED),
            page(2, listOf("In spring the river ran again.")),
        ),
    )

    /** Two pages; the second could not be read, and came back empty with a reason (A4 §3). */
    val withFailedPage = SampleBook(
        name = "failed-page",
        title = "Board minutes March",
        pages = listOf(
            page(0, listOf("The meeting opened at nine.")),
            PageText(1, PAGE_WIDTH, PAGE_HEIGHT, emptyList(), PageStatus.FAILED),
        ),
    )

    /** E-IMP-02 at open. */
    val locked = SampleBook("locked", "Scanned contract", emptyList(), PdfOpenError.LOCKED)

    /** E-IMP-03 at open. */
    val damaged = SampleBook("damaged", "Quarterly report Q3", emptyList(), PdfOpenError.DAMAGED)

    val all: List<SampleBook> = listOf(quietEngine, prideAndPrejudice, withScannedPage, withFailedPage, locked, damaged)

    /** A long book of [pages] pages, [linesPerPage] numbered lines each, the same every time. */
    fun long(pages: Int, linesPerPage: Int = LONG_LINES_PER_PAGE): SampleBook = SampleBook(
        name = "long-$pages",
        title = "Long book",
        pages = List(pages) { p ->
            val body = List(linesPerPage) { l -> "Page ${p + 1}, line ${l + 1}: the river ran on past the town." }
            page(p, body, footer = "${p + 1}")
        },
    )

    private fun page(index: Int, body: List<String>, header: String? = null, footer: String? = null): PageText {
        val lines = buildList {
            header?.let {
                add(TextLine(it, PdfRect(MARGIN, HEADER_TOP, MARGIN + width(it, SMALL), HEADER_TOP + SMALL), SMALL))
            }
            body.forEachIndexed { i, text ->
                val top = BODY_TOP + i * LINE_STEP
                add(TextLine(text, PdfRect(MARGIN, top, MARGIN + width(text, BODY), top + BODY), BODY))
            }
            footer?.let {
                val left = (PAGE_WIDTH - width(it, SMALL)) / 2
                add(TextLine(it, PdfRect(left, FOOTER_TOP, left + width(it, SMALL), FOOTER_TOP + SMALL), SMALL))
            }
        }
        return PageText(index, PAGE_WIDTH, PAGE_HEIGHT, lines)
    }

    private fun width(text: String, size: Float) = text.length * size * AVERAGE_GLYPH_WIDTH

    const val PAGE_WIDTH = 612f
    const val PAGE_HEIGHT = 792f
    private const val MARGIN = 72f
    private const val HEADER_TOP = 36f
    private const val FOOTER_TOP = 748f
    private const val BODY_TOP = 72f
    private const val LINE_STEP = 16f
    private const val BODY = 11f
    private const val SMALL = 9f
    private const val AVERAGE_GLYPH_WIDTH = 0.5f
    private const val LONG_LINES_PER_PAGE = 30
}
