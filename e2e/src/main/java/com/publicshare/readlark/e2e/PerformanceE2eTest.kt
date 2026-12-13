// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import android.content.ComponentName
import android.os.SystemClock
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

/**
 * P6-01d, TEST_STRATEGY §9 timers, read from outside the app through a MediaController (as a
 * headset or car would): the clock starts just before the tap is injected and stops when the
 * session shows the effect, so the harness's own latency counts against the budget.
 * NFR-PERF-03: first audio of a phone-voice book, p95 of 50 runs, 1.5 s or less. NFR-PERF-04: first
 * audio of an 800-page PDF, 2 s or less. F03-AT02 is timed inside the app instead, from its trace
 * markers (`ControlResponseBenchmark` in :baselineprofile), as TEST_STRATEGY §9 asks.
 * Each test prints its times, so the decision log can record them per phone.
 */
@RunWith(AndroidJUnit4::class)
class PerformanceE2eTest {
    private val device = Device()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var controller: MediaController? = null

    @Before fun fresh() {
        device.clearApp()
        device.skipWelcome()
    }

    @After fun stop() {
        release()
        device.forceStop()
    }

    private fun release() {
        controller?.let { c -> onMain { c.release() } }
        controller = null
    }

    @Test fun nfrPerf03FirstAudioOfAPhoneVoiceBook() {
        val pdf = device.file("first-audio.pdf", scanPdf(device.context, pages = SHORT_PAGES, scans = emptySet()))
        val times = (1..RUNS).map {
            release() // the killed process's session is gone; the next run connects to the new one
            device.forceStop() // a fresh process each time: the slowest honest case
            device.shareFile(pdf, PDF)
            device.readerShows()
            firstAudioMs()
        }
        val p95 = percentile(times, P95)
        println("NFR-PERF-03 first audio ms: p95=$p95 median=${percentile(times, MEDIAN)} all=$times")
        assertTrue("first audio p95 ${p95} ms (1.5 s or less): $times", p95 <= FIRST_AUDIO_MS)
    }

    @Test fun nfrPerf04FirstAudioOfAnEightHundredPageBook() {
        val pdf = device.file("large.pdf", scanPdf(device.context, pages = LARGE_PAGES, scans = emptySet()))
        device.shareFile(pdf, PDF)
        device.readerShows()
        val ms = firstAudioMs()
        println("NFR-PERF-04 first audio ms (800 pages): $ms")
        assertTrue("800-page first audio $ms ms (2 s or less)", ms <= LARGE_FIRST_AUDIO_MS)
    }

    /** Taps Play and returns the time until the session plays and its position moves. */
    private fun firstAudioMs(): Long {
        val c = watcher()
        val start = onMain { c.currentPosition }
        return timed("Play") { onMain { c.isPlaying && c.currentPosition > start } }
    }

    /** Finds [label], then times the tap until [effect] holds (sampled every 10 ms; fails after 30 s). */
    private fun timed(label: String, effect: () -> Boolean): Long {
        device.waitFor(label)
        val button = device.ui.findObject(By.pkg(APP).desc(label)) ?: device.ui.findObject(By.pkg(APP).text(label))
        val t0 = SystemClock.uptimeMillis()
        button.click()
        while (!effect()) {
            check(SystemClock.uptimeMillis() - t0 < GIVE_UP_MS) { "$label: no effect in ${GIVE_UP_MS} ms" }
            SystemClock.sleep(SAMPLE_MS)
        }
        return SystemClock.uptimeMillis() - t0
    }

    private fun watcher(): MediaController = controller ?: run {
        val token = SessionToken(instrumentation.context, ComponentName(APP, "$CODE.playback.PlaybackService"))
        MediaController.Builder(instrumentation.context, token).buildAsync().get(WAIT_S, TimeUnit.SECONDS)
            .also { controller = it }
    }

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    private companion object {
        const val PDF = "application/pdf"
        const val RUNS = 50
        const val SHORT_PAGES = 6
        const val LARGE_PAGES = 800
        const val P95 = 0.95
        const val MEDIAN = 0.5
        const val FIRST_AUDIO_MS = 1_500L // NFR-PERF-03
        const val LARGE_FIRST_AUDIO_MS = 2_000L // NFR-PERF-04 (mid-range)
        const val SAMPLE_MS = 10L
        const val GIVE_UP_MS = 30_000L
        const val WAIT_S = 10L
    }
}

/** The nearest-rank [p] percentile of [values] (0.95 is p95). */
private fun percentile(values: List<Long>, p: Double): Long =
    values.sorted()[(kotlin.math.ceil(p * values.size).toInt() - 1).coerceIn(0, values.lastIndex)]
