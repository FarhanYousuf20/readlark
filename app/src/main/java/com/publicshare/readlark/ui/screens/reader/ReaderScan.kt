// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.reader

import com.publicshare.readlark.data.extract.DocStatus

/** What a scan changes in the Reader (F07, F01-AT05, F03 "Scan-only document"). */
object ReaderScan {
    /** Play is enabled unless the whole book is a scan (E-IMP-04). */
    fun playable(status: DocStatus?): Boolean = status != DocStatus.ScanOnly

    /**
     * The page view's scan banner on page [page] (0-based): null when it has text; otherwise the
     * next page with text, 1-based, as "Playback skips to page {n}" names it, or null in [ScanPage]
     * when no later page has text.
     */
    fun banner(page: Int, scanned: Set<Int>, pageCount: Int): ScanPage? {
        if (page !in scanned) return null
        return ScanPage((page + 1 until pageCount).firstOrNull { it !in scanned }?.plus(1))
    }
}

/** A scanned page on screen; [nextTextPage] is 1-based, null when the rest of the book is scans. */
data class ScanPage(val nextTextPage: Int?)
