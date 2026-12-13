// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * P2-02 and P4-04 Done when, from outside the app as another app shares into it. The Reader is
 * recognised by its "Back to library" button (P4-08d); the Library by its Settings button.
 */
@RunWith(AndroidJUnit4::class)
class ShareE2eTest {
    private companion object {
        const val DOCX_BODY = 4_000
    }

    private val device = Device()
    private var clockMovedDays = 0

    @Before fun freshInstall() {
        device.clearApp()
        device.deleteSharedFiles()
    }

    @After fun tidy() {
        if (clockMovedDays != 0) device.moveClock(-clockMovedDays)
        device.forceStop()
        device.deleteSharedFiles()
    }

    private fun readerShows() = device.readerShows()

    @Test fun sharingAPdfIntoAFreshInstallOpensTheReader() { // F11-AT09
        val pdf = samplePdf("F11-AT09")
        device.shareFile(device.file("book.pdf", pdf), "application/pdf")
        readerShows()
        assertFalse("ON1 must be skipped", device.seesText("Your PDFs, read aloud"))
        assertEquals(listOf("${sha256(pdf)}.pdf"), device.libraryFiles())
    }

    @Test fun aSharedBookSurvivesForceStopADayAndTheSenderLettingGo() { // F01-AT03 (fake import)
        val pdf = samplePdf("F01-AT03")
        val uri = device.file("book.pdf", pdf)
        device.shareFile(uri, "application/pdf")
        readerShows()

        device.forceStop()
        device.moveClock(1)
        clockMovedDays = 1
        // The sending app lets go: its grant is revoked and its file is gone.
        device.context.revokeUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        device.deleteSharedFiles()

        device.launch()
        device.waitFor("Settings")
        val name = "${sha256(pdf)}.pdf"
        assertEquals(listOf(name), device.libraryFiles())
        assertEquals("the copy is the whole book", sha256(pdf), device.librarySha(name))
    }

    @Test fun openWithAPdfOpensTheReader() { // SY4 "Open with"
        device.openWith(device.file("book.pdf", samplePdf("open-with")), "application/pdf")
        readerShows()
    }

    @Test fun theSameFileTwiceIsOneBookAndSaysSo() { // F01-AT02 for shares
        val pdf = samplePdf("twice")
        device.shareFile(device.file("a.pdf", pdf), "application/pdf")
        readerShows()
        device.shareFile(device.file("b.pdf", pdf), "application/pdf")
        device.waitFor("Already in your library")
        assertEquals(1, device.libraryFiles().size)
        // One row, under the first name: the second share opened the same book.
        device.ui.pressBack()
        assertEquals("Library", device.waitForRoute("Library"))
        device.waitFor("a")
        assertFalse(device.sees("b"))
    }

    @Test fun sharingADocxShowsEImp01AndStoresNothing() { // F01-AT07
        val docx = "PK\u0003\u0004".toByteArray() + ByteArray(DOCX_BODY)
        device.shareFile(
            device.file("notes.docx", docx),
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        )
        device.waitFor("This file isn't a PDF, so it can't be read aloud.")
        assertTrue(device.libraryFiles().isEmpty())
        assertFalse(device.readerShown())
    }

    @Test fun sharingALockedPdfShowsEImp02AndKeepsNothing() { // F01-AT06
        device.shareFile(device.file("contract.pdf", lockedPdf(device.context)), "application/pdf")
        device.waitFor("This PDF is locked with a password. Unlock it in another app, then add it again.")
        device.waitFor("This PDF is locked")
        assertTrue(device.libraryFiles().isEmpty())
        device.tap("OK")
        assertFalse(device.readerShown())
    }

    @Test fun sharedTextOpensPaste() { // P2-02 text/plain
        device.shareText("It was a quiet engine, and it ran all night.")
        device.waitFor("Paste text")
        assertFalse("Paste, not the Library", device.sees("Settings"))
    }
}
