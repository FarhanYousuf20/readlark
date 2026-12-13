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
import java.io.File
import java.util.regex.Pattern

/**
 * P4-15, F11 first run on a fresh install. AT01 and AT02: with no network, Add a PDF, pick it, Play
 * is three taps to audio and no permission dialog ever shows. AT03: a cancelled picker lands on the
 * empty Library and ON1 never returns. AT04 and AT05 (device half): ON2 after a minute of listening,
 * gone for good after Not now, never on a 32-bit or low-RAM phone. AT07: a first file that is a scan
 * offers the sample.
 */
@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions") // one test per acceptance test, plus the picker and pixel helpers
class FirstRunE2eTest {
    private val device = Device()

    @Before fun fresh() {
        device.clearApp()
        device.deleteSharedFiles()
    }

    @After fun stop() {
        device.shell("svc wifi enable")
        device.shell("svc data enable")
        device.shell("rm -f $DOWNLOAD/$PICKED")
        device.gate(force32Bit = false, forceLowRam = false)
        device.forceStop()
    }

    @Test fun f11At01And02ThreeTapsToAudioOfflineWithNoPermissionDialog() {
        putInDownloads(PICKED, scanPdf(device.context, pages = 2, scans = emptySet()))
        device.shell("svc wifi disable")
        device.shell("svc data disable")
        var taps = 0
        device.launch()
        assertEquals("ON1", HEADLINE, device.waitForRoute(HEADLINE))
        device.tap("Add a PDF").also { taps++ }
        assertTrue("the system picker", device.within(WAIT_MS) { "documentsui" in device.foreground() })
        noPermissionDialog()
        openDownloadsInPicker() // finding the folder is the picker's own navigation, not the app's
        pick(PICKED).also { taps++ } // in the system picker's window, not the app's
        device.readerShows()
        noPermissionDialog()
        device.tap("Play").also { taps++ }
        assertTrue("audio", device.within(PLAY_MS) { elapsed() >= AUDIO_S })
        noPermissionDialog()
        assertEquals("exactly 3 taps to audio", THREE_TAPS, taps)
    }

    @Test fun f11At03ACancelledPickerLandsOnTheEmptyLibraryForGood() {
        device.launch()
        assertEquals(HEADLINE, device.waitForRoute(HEADLINE))
        device.tap("Add a PDF")
        assertTrue(device.within(WAIT_MS) { "documentsui" in device.foreground() })
        device.ui.pressBack() // cancel
        assertEquals("Library", device.waitForRoute("Library"))
        listOf("Add PDF", "Paste text", "Try the sample").forEach { assertTrue("$it offered", device.sees(it)) }
        device.forceStop()
        device.launch()
        assertEquals("still no ON1 after a restart", "Library", device.waitForRoute("Library"))
    }

    @Test fun f11At04TheOfferAfterAMinuteAndNotNowIsForGood() {
        device.setListened(OVER_A_MINUTE_S)
        sampleReader()
        assertTrue("ON2, inline", device.within(WAIT_MS) { device.seesText(OFFER) })
        assertTrue("never as a dialog: the Reader is still there", device.readerShown())
        device.tap("Not now")
        assertTrue(device.within(WAIT_MS) { !device.seesText(OFFER) })
        device.forceStop()
        sampleReaderAgain()
        assertFalse("gone for good", device.seesText(OFFER))
    }

    @Test fun f11At05NeverOnA32BitOrLowRamPhone() {
        device.gate(force32Bit = true, forceLowRam = false)
        device.setListened(OVER_A_MINUTE_S)
        sampleReader()
        assertFalse("32-bit", device.within(OFFER_WAIT_MS) { device.seesText(OFFER) })
        device.gate(force32Bit = false, forceLowRam = true)
        device.forceStop()
        sampleReaderAgain()
        assertFalse("low RAM", device.within(OFFER_WAIT_MS) { device.seesText(OFFER) })
    }

    @Test fun f11At07AFirstFileThatIsAScanOffersTheSample() {
        val scan = scanPdf(device.context, pages = 3, scans = setOf(0, 1, 2))
        device.shareFile(device.file("scan.pdf", scan), "application/pdf")
        device.readerShows()
        assertTrue(device.within(WAIT_MS) { device.seesText("It looks like a scan") })
        device.ui.pressBack()
        assertEquals("Library", device.waitForRoute("Library"))
        assertTrue("E-IMP-04 in words", device.within(WAIT_MS) { device.seesText("It looks like a scan") })
        assertTrue("the sample is offered", device.sees("Try the sample"))
    }

    private fun sampleReader() {
        device.launch()
        if (device.within(SHORT_MS) { device.sees("Try the sample") }) device.tap("Try the sample")
        device.readerShows()
    }

    private fun sampleReaderAgain() {
        device.launch()
        device.tap("The Quiet Engine")
        device.readerShows()
    }

    /** DocumentsUI: open its drawer and choose Downloads (layouts differ between Android versions). */
    private fun openDownloadsInPicker() {
        if (device.within(SHORT_MS) { device.ui.hasObject(By.text(PICKED)) }) return
        device.ui.findObject(By.desc("Show roots"))?.click()
        device.ui.wait(androidx.test.uiautomator.Until.hasObject(By.text("Downloads")), WAIT_MS)
        device.ui.findObject(By.text("Downloads"))?.click()
        device.ui.wait(androidx.test.uiautomator.Until.hasObject(By.text(PICKED)), WAIT_MS)
    }

    private fun pick(name: String) {
        val shown = device.ui.wait(androidx.test.uiautomator.Until.hasObject(By.text(name)), WAIT_MS)
        assertTrue("$name in the picker", shown)
        device.ui.findObject(By.text(name)).click()
    }

    /** F11-AT02: the permission controller never comes forward. */
    private fun noPermissionDialog() {
        assertFalse("a permission dialog", "permissioncontroller" in device.foreground())
    }

    private fun putInDownloads(name: String, bytes: ByteArray) {
        val staged = File(device.context.getExternalFilesDir(null), name).apply { writeBytes(bytes) }
        device.shell("cp ${staged.absolutePath} $DOWNLOAD/$name")
    }

    private fun elapsed(): Int {
        val text = device.ui.findObject(By.pkg(APP).text(Pattern.compile("\\d+:\\d\\d")))?.text ?: return -1
        val (m, s) = text.split(':').map(String::toInt)
        return m * SECONDS_PER_MINUTE + s
    }

    private companion object {
        const val HEADLINE = "Your PDFs, read aloud. Even with the screen off."
        const val OFFER = "Try the natural voice"
        const val PICKED = "first-run-book.pdf"
        const val DOWNLOAD = "/sdcard/Download"
        const val OVER_A_MINUTE_S = 120L
        const val WAIT_MS = 15_000L
        const val SHORT_MS = 3_000L
        const val OFFER_WAIT_MS = 6_000L
        const val PLAY_MS = 30_000L
        const val AUDIO_S = 1
        const val THREE_TAPS = 3
        const val SECONDS_PER_MINUTE = 60
    }
}
