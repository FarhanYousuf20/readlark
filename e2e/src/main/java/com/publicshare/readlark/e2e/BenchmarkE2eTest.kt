// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * P5-04, F05-AT06: the benchmark runs once after a natural voice installs (here Phonon, as an
 * update or a finished download leaves it), takes 15 s or less of speaking (the voice's start and
 * warm-up off the clock: owner, 8 Dec 2026), and stores R for each render band;
 * it does not run again on the next start, and "Test again" runs it anew.
 *
 * Needs an arm64 device with 3 GB or more (§11.2) and the model staged on it:
 * `scripts/push-models.sh <folder with phonon_int8.litertlm> --stage`.
 */
@RunWith(AndroidJUnit4::class)
class BenchmarkE2eTest {
    private val device = Device()

    @Before fun freshInstallWithPhonon() {
        device.clearApp()
        device.installModel(PHONON_FILE, PHONON_SHA, PHONON_BYTES)
    }

    @After fun stop() = device.forceStop()

    private fun results() = Regex("benchmark_result\\s.*").findAll(device.diagnostics()).map { it.value }.toList()

    @Test fun f05At06RunsOnceWithin15sAndStoresEachBand() {
        device.launchFresh()
        assertTrue("it runs on its own", device.within(RUN_MS) { results().isNotEmpty() })
        val line = results().single()
        assertTrue("Phonon measured: $line", "voice=phonon" in line && "result=measured" in line)
        assertTrue("R stored for the 1.0 band, v1's only one: $line", Regex("r_10=\\d").containsMatchIn(line))
        val speakMs = Regex("\\tspeak_ms=(\\d+)").find(line)!!.groupValues[1].toLong()
        assertTrue("15 s or less of speaking, the voice's start not counted: $line", speakMs in 1..LIMIT_MS)

        device.forceStop()
        device.launch()
        SystemClock.sleep(RUN_MS / 2)
        assertEquals("measured for this app and model: not again", 1, results().size)

        device.benchmark("phonon")
        device.launch()
        assertTrue("Test again runs it anew", device.within(RUN_MS) { results().size == 2 })
    }

    private companion object {
        const val LIMIT_MS = 15_000L
        const val RUN_MS = 60_000L
    }
}
