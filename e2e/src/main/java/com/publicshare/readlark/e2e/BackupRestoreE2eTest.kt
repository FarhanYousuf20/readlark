// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.regex.Pattern
import kotlin.math.abs

/**
 * F09-AT07 / M7, in two steps that `scripts/check-restore.sh` runs around a real backup, a cleared
 * app and a restore (`-e restoreStep 1`, then `2`); skipped otherwise. Step 1 plays the sample to
 * a point and pauses. Step 2, after the restore: the book is listed with "File not found" (its PDF
 * is never backed up), and sharing the same PDF again opens it at the same sentence.
 */
@RunWith(AndroidJUnit4::class)
class BackupRestoreE2eTest {
    private val device = Device()
    private val step = InstrumentationRegistry.getArguments().getString("restoreStep")
    private val saved = File(device.context.getExternalFilesDir(null), "restore-place.txt")

    @Test fun step1PlayThenPause() {
        assumeTrue("run by scripts/check-restore.sh", step == "1")
        device.clearApp()
        device.launch()
        device.tap("Try the sample")
        device.readerShows()
        device.tap("Play")
        assertTrue("well into the book", device.within(PLAY_MS) { elapsed() >= INTO_S })
        device.tap("Pause")
        SystemClock.sleep(SETTLE_MS) // the place is saved on pause (F03)
        saved.writeText(elapsed().toString())
        // Home, not force-stop: Android does not back up a package in the stopped state.
        device.ui.pressHome()
    }

    @Test fun step2AfterTheRestore() {
        assumeTrue("run by scripts/check-restore.sh", step == "2")
        device.launch()
        assertEquals("Library", device.waitForRoute("Library"))
        device.waitFor(TITLE)
        assertTrue("listed, its PDF missing", device.within(WAIT_MS) { device.seesText("File not found") })
        val pdf = device.context.createPackageContext(APP, 0).assets.open(SAMPLE_ASSET).use { it.readBytes() }
        device.shareFile(device.file("the-quiet-engine.pdf", pdf), "application/pdf")
        device.readerShows()
        val before = saved.readText().trim().toInt()
        var now = -1
        // The Reader shows 0:00 until the book is prepared at its saved place.
        val same = device.within(WAIT_MS) { elapsed().also { now = it }.let { abs(it - before) <= ONE_SENTENCE_S } }
        assertTrue("the same sentence: was $before s, now $now s", same)
    }

    private fun elapsed(): Int {
        val text = device.ui.findObject(By.pkg(APP).text(Pattern.compile("\\d+:\\d\\d")))?.text ?: return -1
        val (m, s) = text.split(':').map(String::toInt)
        return m * SECONDS_PER_MINUTE + s
    }

    private companion object {
        const val TITLE = "The Quiet Engine"
        const val SAMPLE_ASSET = "sample/the-quiet-engine.pdf"
        const val PLAY_MS = 60_000L
        const val WAIT_MS = 20_000L
        const val SETTLE_MS = 2_000L
        const val INTO_S = 20
        const val ONE_SENTENCE_S = 8
        const val SECONDS_PER_MINUTE = 60
    }
}
