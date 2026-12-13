// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The crash and ANR audit (9 Dec 2026): opening a book whose voice is Kokoro starts the engine (about
 * 9 s on a budget phone), and that once froze the main thread until Android showed "not responding".
 * While the engine starts, the Reader's overflow menu is opened and closed again and again; each
 * must answer in time (below), and the phone must record no new ANR for Readlark. Kokoro is
 * installed without a benchmark, so it counts as Live and the book loads in it (§11.3). A probe
 * measures from outside (UiAutomator reads the screen every 250 ms), so even an idle Reader takes 1 to
 * 2 s, more on a slower phone; the same probe once the engine has started is the baseline. Each probe
 * while it starts may take at most [SLACK_MS] more than the slowest baseline probe, and always less
 * than Android's 5 s input limit ([ANR_MS]); a main thread held for the engine's start (9 s on a
 * budget phone) fails both.
 *
 * Needs an arm64 device whose GPU runs Kokoro, with the model staged:
 * `scripts/push-models.sh <folder> --stage`.
 */
@RunWith(AndroidJUnit4::class)
class MainThreadE2eTest {
    private val device = Device()

    @Before fun freshWithKokoro() {
        device.clearApp()
        device.skipWelcome()
        device.installModel(KOKORO_FILE, KOKORO_SHA, KOKORO_BYTES)
    }

    @After fun stop() = device.forceStop()

    @Test fun theReaderAnswersWhileANaturalVoiceStarts() {
        val anrsBefore = anrs()
        val pdf = device.file("start.pdf", scanPdf(device.context, pages = PAGES, scans = emptySet()))
        device.shareFile(pdf, "application/pdf")
        device.readerShows()
        val probes = mutableListOf<Long>()
        val deadline = SystemClock.uptimeMillis() + START_MS
        while (!logged(KOKORO_LOADED) && SystemClock.uptimeMillis() < deadline) {
            probes += menuRoundTripMs()
        }
        val tail = device.diagnostics().lines().takeLast(EVIDENCE_LINES)
        assertTrue("Kokoro loaded the book: $tail", logged(KOKORO_LOADED))
        val baseline = List(BASELINE_PROBES) { menuRoundTripMs() }
        println("MainThread probes while Kokoro started: $probes; afterwards (baseline): $baseline")
        assertTrue("probed while the engine started (it took longer than one probe)", probes.isNotEmpty())
        val limit = minOf(baseline.max() + SLACK_MS, ANR_MS)
        val slow = "every probe answered within $limit ms: $probes (baseline $baseline)"
        assertTrue(slow, probes.all { it <= limit })
        assertEquals("no new ANR recorded for Readlark", anrsBefore, anrs())
    }

    /** Opens the overflow menu and closes it again: the main thread must be free to do either. */
    private fun menuRoundTripMs(): Long {
        val more = device.ui.findObject(By.pkg(APP).desc("More options")) ?: return 0
        val t0 = SystemClock.uptimeMillis()
        more.click()
        val opened = device.within(GIVE_UP_MS) { device.sees("Text size") }
        val ms = SystemClock.uptimeMillis() - t0
        device.ui.pressBack()
        device.within(GIVE_UP_MS) { !device.sees("Text size") }
        return if (opened) ms else GIVE_UP_MS
    }

    private fun logged(pattern: String) = Regex(pattern).containsMatchIn(device.diagnostics())

    /** ANRs the system recorded for Readlark (dropbox keeps them across processes). */
    private fun anrs(): Int =
        Regex("Process: $APP\\n").findAll(device.shell("dumpsys dropbox --print data_app_anr")).count()

    private companion object {
        const val KOKORO_FILE = "kokoro_int8_gpu_fp16.litertlm"
        const val KOKORO_SHA = "1ef178b127ec48c737daf17eabb4cea5f6b3ffbc510aced270fe5c267bbeac52"
        const val KOKORO_BYTES = 294_750_530L
        const val KOKORO_LOADED = "book_loaded\\s.*voice=kokoro-"
        const val PAGES = 30
        const val START_MS = 60_000L
        const val SLACK_MS = 1_000L
        const val ANR_MS = 5_000L
        const val BASELINE_PROBES = 3
        const val GIVE_UP_MS = 6_000L
        const val EVIDENCE_LINES = 5
    }
}
