// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream

/**
 * P4-14a. F10-AT01 / AT-05: a book whose title, file name and text each carry a marker is imported,
 * read and listened to; the shared diagnostics hold none of them, but do hold the events. ST3 Clear
 * empties the log.
 */
@RunWith(AndroidJUnit4::class)
class DiagnosticsE2eTest {
    private val device = Device()

    @Before fun fresh() {
        device.clearApp()
        device.deleteSharedFiles()
    }

    @After fun stop() {
        device.shell("cmd statusbar collapse")
        device.forceStop()
    }

    @Test fun f10At01SharedDiagnosticsNeverHoldBookData() {
        device.shareFile(device.file(FILE_MARKER, markerPdf()), "application/pdf")
        device.readerShows()
        device.tap("Play")
        SystemClock.sleep(LISTEN_MS)
        device.tap("Pause")
        openDiagnostics()
        device.tap("Share diagnostics")
        val shared = device.within(WAIT_MS) { "import_result" in exported() }.let { exported() }
        device.ui.pressBack() // the share sheet
        assertTrue("the events are there: $shared", "import_result" in shared && "book_loaded" in shared)
        listOf(TITLE_MARKER, FILE_MARKER, FILE_MARKER.removeSuffix(".pdf"), TEXT_MARKER).forEach {
            assertFalse("'$it' leaked into the shared log", shared.contains(it, ignoreCase = true))
        }
    }

    @Test fun clearEmptiesTheLog() {
        val pdf = samplePdf("A short line of text for the log test.")
        device.shareFile(device.file("plain.pdf", pdf), "application/pdf")
        device.readerShows()
        openDiagnostics()
        device.tap("Clear")
        assertTrue("snackbar", device.within(WAIT_MS) { device.seesText("Diagnostics cleared") })
        assertTrue("the empty state", device.within(WAIT_MS) { device.seesText("Nothing logged in the last 7 days.") })
    }

    private fun openDiagnostics() {
        device.ui.pressBack()
        assertEquals("Library", device.waitForRoute("Library"))
        device.tap("Settings")
        device.tap("Diagnostics")
        assertEquals("Diagnostics", device.waitForRoute("Diagnostics"))
    }

    private fun exported(): String = device.shell("run-as $APP cat cache/share/readlark-diagnostics.txt")

    private fun markerPdf(): ByteArray {
        PDFBoxResourceLoader.init(device.context)
        val out = ByteArrayOutputStream()
        PDDocument().use { doc ->
            doc.documentInformation.title = TITLE_MARKER
            val page = PDPage()
            doc.addPage(page)
            PDPageContentStream(doc, page).use { text ->
                text.beginText()
                text.setFont(PDType1Font.HELVETICA, FONT)
                text.newLineAtOffset(MARGIN, TOP)
                repeat(LINES) {
                    text.showText("$TEXT_MARKER sat by the window and counted the boats again.")
                    text.newLineAtOffset(0f, -LEADING)
                }
                text.endText()
            }
            doc.save(out)
        }
        return out.toByteArray()
    }

    private companion object {
        const val TITLE_MARKER = "Zephyrine Quoll Almanac"
        const val FILE_MARKER = "zqx-private-file-marker.pdf"
        const val TEXT_MARKER = "Wrennick Oldhallow"
        const val LISTEN_MS = 8_000L
        const val WAIT_MS = 15_000L
        const val FONT = 12f
        const val MARGIN = 72f
        const val TOP = 700f
        const val LEADING = 16f
        const val LINES = 10
    }
}
