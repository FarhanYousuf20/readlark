// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

import java.io.Closeable
import java.net.URI

/** A rectangle on a PDF page, in points from the top-left corner. */
data class PdfRect(val left: Float, val top: Float, val right: Float, val bottom: Float)

/**
 * One line of extracted text with its bounds. [fontSizePt] is null when the PDF library does not
 * expose it (androidx.pdf, per the E8 quick run); footnote detection then falls back (§4.1).
 */
data class TextLine(val text: String, val bounds: PdfRect, val fontSizePt: Float? = null)

/** A3 ExtractedPage status. */
enum class PageStatus { OK, SCANNED, FAILED }

/** One page's text, line by line, in reading order as extracted (before layout cleanup). */
data class PageText(
    val index: Int,
    val widthPt: Float,
    val heightPt: Float,
    val lines: List<TextLine>,
    val status: PageStatus = PageStatus.OK,
)

/** Why a PDF could not be opened at all (error catalogue A4 §4). */
enum class PdfOpenError {
    /** E-IMP-02 */
    LOCKED,

    /** E-IMP-03 */
    DAMAGED,

    /** E-IMP-05: the file's permission was lost. */
    ACCESS_LOST,
}

sealed interface PdfOpenResult {
    data class Opened(val document: PdfTextDocument) : PdfOpenResult

    data class Failed(val error: PdfOpenError) : PdfOpenResult
}

/** An open PDF. Pages load lazily. [page] never throws on a bad page: it returns a FAILED page. */
interface PdfTextDocument : Closeable {
    val pageCount: Int

    suspend fun page(index: Int): PageText
}

/**
 * Extracted text with geometry (A4 §3), behind our own interface because the PDF library's beta
 * API will change (ARCHITECTURE §4.1). The Android implementation lives in `:app` and receives a
 * `content://` URI as a [URI]; `:text` stays free of Android types.
 */
interface PdfTextSource {
    suspend fun open(uri: URI): PdfOpenResult
}
