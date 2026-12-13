// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * F02 (P4-05) from outside the app: order, Remove freeing storage within 5 s and surviving a kill,
 * a missing copy (E-IMP-05) brought back by the same file, and the empty Library's three actions.
 * A shared PDF named "book.pdf" with no metadata title becomes the book "book".
 */
@RunWith(AndroidJUnit4::class)
class LibraryE2eTest {
    private val device = Device()

    @Before fun fresh() {
        device.clearApp()
        device.deleteSharedFiles()
    }

    @After fun stop() {
        device.forceStop()
        device.deleteSharedFiles()
    }

    /** Shares a PDF in, waits for the Reader, goes back to the Library; returns its docSha. */
    private fun addBook(marker: String): String {
        val pdf = samplePdf(marker)
        device.shareFile(device.file("book.pdf", pdf), "application/pdf")
        device.readerShows()
        device.ui.pressBack()
        assertEquals("Library", device.waitForRoute("Library"))
        device.waitFor(BOOK)
        return sha256(pdf)
    }

    private fun top(title: String) = device.ui.findObject(By.pkg(APP).text(title)).visibleBounds.top

    @Test fun f02At01OpeningBThenAPutsAFirst() {
        device.seedBooks(2)
        device.launch()
        device.waitFor("${Device.BOOK}01")
        listOf("02", "01").forEach { n -> // B, then A
            device.tap("${Device.BOOK}$n")
            assertEquals("${Device.BOOK}$n", device.waitForRoute("${Device.BOOK}$n")) // the Reader, headed by the book
            device.ui.pressBack()
            assertEquals("Library", device.waitForRoute("Library"))
        }
        assertTrue("A above B", device.within(WAIT_MS) { top("${Device.BOOK}01") < top("${Device.BOOK}02") })
    }

    @Test fun f02At02RemoveFreesTheCacheWithinFiveSecondsAndLeavesNothing() {
        val docSha = addBook("F02-AT02")
        device.addCache(docSha, CACHE_MB)
        assertTrue("the cache is there to free", device.appPathExists("no_backup/segments/$docSha"))
        device.longPress(BOOK)
        device.tap("Remove from library")
        device.waitFor("Its listening cache ($CACHE_MB MB) is deleted too. The PDF file itself stays on your phone.")
        device.tap("Remove")
        val cache = "no_backup/segments/$docSha"
        assertTrue("cache freed within 5 s", device.within(FREE_MS) { !device.appPathExists(cache) })
        assertTrue("copy deleted", device.within(FREE_MS) { device.libraryFiles().isEmpty() })
        device.waitFor("Removed. $CACHE_MB MB freed.")
        assertFalse("row gone", device.sees(BOOK))
        device.waitFor("Add a PDF to start listening.")
    }

    @Test fun f02At06AKillDuringRemoveStillFreesEverything() {
        val docSha = addBook("F02-AT06")
        device.addCache(docSha, CACHE_MB)
        assertTrue("the cache is there to free", device.appPathExists("no_backup/segments/$docSha"))
        device.longPress(BOOK)
        device.tap("Remove from library")
        device.tap("Remove")
        device.forceStop() // at once: the job may not have run yet
        device.launch()
        device.waitFor("Add a PDF to start listening.")
        val cache = "no_backup/segments/$docSha"
        assertTrue("cache freed after restart", device.within(WAIT_MS) { !device.appPathExists(cache) })
        assertTrue("copy deleted after restart", device.within(WAIT_MS) { device.libraryFiles().isEmpty() })
    }

    @Test fun f02At04AMissingCopyAsksForTheFileAndTheSameFileBringsItBack() {
        val pdf = samplePdf("F02-AT04")
        val docSha = addBook("F02-AT04")
        device.deleteAppPath("no_backup/library/$docSha.pdf") // the copy is gone (as after a restore)
        device.tap(BOOK)
        device.waitFor("We lost access to this file. Please choose it again.")
        device.tap("Choose file")
        assertTrue("the system file picker opens", device.within(WAIT_MS) { "documentsui" in device.foreground() })
        device.ui.pressBack()
        device.waitFor("File not found") // the row, dimmed
        // Choosing the same bytes again brings the book back (the e2e app shares it instead of picking).
        device.shareFile(device.file("again.pdf", pdf), "application/pdf")
        device.readerShows()
        assertFalse("a restored book says nothing", device.sees("Already in your library"))
        device.ui.pressBack()
        assertEquals("Library", device.waitForRoute("Library"))
        assertTrue(device.within(WAIT_MS) { !device.sees("File not found") })
        assertEquals(listOf("$docSha.pdf"), device.libraryFiles())
    }

    /** LB1 empty, as it shows once first run is over (a fresh install opens on ON1 instead, F11). */
    @Test fun f02At05TheEmptyLibrarysThreeActionsWork() {
        device.skipWelcome()
        device.launch()
        device.waitFor("Add a PDF to start listening.")
        device.tap("Add PDF")
        assertTrue("Add PDF opens the system picker", device.within(WAIT_MS) { "documentsui" in device.foreground() })
        device.ui.pressBack()
        device.waitFor("Add a PDF to start listening.")
        device.tap("Paste text")
        assertEquals("Paste text", device.waitForRoute("Paste text"))
        device.ui.pressBack()
        if (!device.sees("Add a PDF to start listening.")) device.ui.pressBack() // the first Back may hide the keyboard
        device.waitFor("Add a PDF to start listening.")
        device.tap("Try the sample")
        device.readerShows() // the sample opens in the Reader
        device.ui.pressBack()
        device.waitFor("The Quiet Engine")
        assertEquals(1, device.libraryFiles().size)
    }

    private companion object {
        const val BOOK = "book"
        const val CACHE_MB = 120
        const val FREE_MS = 5_000L // F02 "Time to free space: 5 s or less"
        const val WAIT_MS = 15_000L
    }
}
