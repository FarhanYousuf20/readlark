// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.reader

import com.publicshare.readlark.data.extract.DocStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** F01-AT05 (the Reader's half) and F07's scan page banner. */
class ReaderScanTest {
    @Test fun aScanOnlyBookCannotBePlayed() {
        assertFalse(ReaderScan.playable(DocStatus.ScanOnly))
        assertTrue(ReaderScan.playable(DocStatus.Ready))
        assertTrue("still reading pages: not known to be a scan", ReaderScan.playable(DocStatus.Reading(3, 40)))
        assertTrue(ReaderScan.playable(null))
    }

    @Test fun theBannerNamesTheNextPageWithText() {
        val scanned = setOf(4, 5, 9)
        assertNull("a page with text has no banner", ReaderScan.banner(3, scanned, 10))
        assertEquals(ScanPage(7), ReaderScan.banner(4, scanned, 10)) // pages 5 and 6 (1-based) are scans
        assertEquals("the last page is a scan", ScanPage(null), ReaderScan.banner(9, scanned, 10))
    }
}
