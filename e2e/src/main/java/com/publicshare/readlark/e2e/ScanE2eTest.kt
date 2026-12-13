// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * P4-10c: scans in the Reader. F01-AT05 (Reader half): a scan-only book shows E-IMP-04, Play is
 * disabled with the reason, and the book is kept. F07: a scanned page inside a readable book shows
 * the RD1-scan banner on the page and a divider in the text view.
 */
@RunWith(AndroidJUnit4::class)
class ScanE2eTest {
    private val device = Device()

    @Before fun freshInstall() {
        device.clearApp()
        device.deleteSharedFiles()
    }

    @Test fun f01At05AScanOnlyBookCannotBePlayed() {
        val pdf = scanPdf(device.context, pages = 3, scans = setOf(0, 1, 2))
        device.shareFile(device.file("scan.pdf", pdf), "application/pdf")
        device.readerShows()
        assertTrue("E-IMP-04 banner", device.within(WAIT_MS) { device.seesText(SCAN_ONLY) })
        val play = device.ui.findObject(By.pkg(APP).desc("Play"))
        assertFalse("Play is disabled", play.isEnabled)
        play.click()
        assertTrue("nothing plays", device.sees("Play"))
        device.tap("Text view")
        assertTrue("the text view's empty state says why", device.within(WAIT_MS) { device.seesText(SCAN_ONLY) })
        assertEquals("the book is kept", listOf("${sha256(pdf)}.pdf"), device.libraryFiles())
    }

    @Test fun aScannedPageInsideABookHasItsBannerAndDivider() {
        val pdf = scanPdf(device.context, pages = 3, scans = setOf(1))
        device.shareFile(device.file("mixed.pdf", pdf), "application/pdf")
        device.readerShows()
        assertFalse(device.seesText(SCAN_LEAD))
        val w = device.ui.displayWidth
        val h = device.ui.displayHeight
        device.ui.swipe((w * SWIPE_FROM).toInt(), h / 2, (w * SWIPE_TO).toInt(), h / 2, SWIPE_STEPS) // to page 2
        assertTrue("RD1-scan banner", device.within(WAIT_MS) { device.seesText("Playback skips to page 3.") })
        assertTrue(device.seesText(SCAN_LEAD))
        device.tap("Text view")
        assertTrue("text view divider", device.within(WAIT_MS) { device.seesText("Page 2 is a scan") })
        assertFalse("no page banner in the text view", device.seesText(SCAN_LEAD))
    }

    /** P4-10b: paging far through a book and back never draws a page the render cache let go. */
    @Test fun pagingThroughABookAndBackKeepsDrawing() {
        val pdf = scanPdf(device.context, pages = PAGES, scans = emptySet())
        device.shareFile(device.file("long.pdf", pdf), "application/pdf")
        device.readerShows()
        val y = device.ui.displayHeight / 2
        val right = (device.ui.displayWidth * SWIPE_FROM).toInt()
        val left = (device.ui.displayWidth * SWIPE_TO).toInt()
        repeat(2) {
            repeat(PAGES - 2) { device.ui.swipe(right, y, left, y, SWIPE_STEPS) } // forward
            repeat(PAGES - 2) { device.ui.swipe(left, y, right, y, SWIPE_STEPS) } // and back
        }
        SystemClock.sleep(SETTLE_MS)
        assertTrue("still in the Reader", device.readerShown())
    }

    private companion object {
        const val PAGES = 10
        const val SETTLE_MS = 2_000L
        const val WAIT_MS = 20_000L
        const val SCAN_ONLY = "This PDF has no text we can read. It looks like a scan."
        const val SCAN_LEAD = "This page is a scan"
        const val SWIPE_FROM = 0.85
        const val SWIPE_TO = 0.15
        const val SWIPE_STEPS = 10
    }
}
