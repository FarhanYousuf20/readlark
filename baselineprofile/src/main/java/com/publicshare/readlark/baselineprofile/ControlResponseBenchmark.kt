// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * F03-AT02, TEST_STRATEGY §9: each control acts within 200 ms of the tap, read from the app's own
 * trace markers (`control:*`, `ControlTrace` in :playback) on the release build. The sample book
 * plays in the phone's voice from its start (its data cleared each iteration, as the book is about
 * 2.5 minutes long); Pause, Play, Forward and Back 30 seconds are each tapped [TAPS] times per
 * iteration, Back undoing Forward so the end is never reached. The longest section is the metric,
 * so one slow tap fails it.
 */
@OptIn(ExperimentalMetricApi::class)
@RunWith(AndroidJUnit4::class)
class ControlResponseBenchmark {
    @get:Rule val rule = MacrobenchmarkRule()

    @Test fun eachControlWithin200ms() = rule.measureRepeated(
        packageName = APP,
        metrics = listOf("PLAY", "PAUSE", "FORWARD", "BACK").map {
            TraceSectionMetric("control:$it", TraceSectionMetric.Mode.Max, targetPackageOnly = true)
        },
        compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        iterations = ITERATIONS,
        setupBlock = {
            device.executeShellCommand("pm clear $APP")
            pressHome()
            startActivityAndWait()
            pastFirstRun()
            openTheSample()
        },
    ) {
        tap("Play")
        device.wait(Until.hasObject(By.pkg(APP).desc("Pause")), WAIT_MS)
        repeat(TAPS) {
            Thread.sleep(SETTLE_MS)
            tap("Pause")
            Thread.sleep(SETTLE_MS)
            tap("Play")
            Thread.sleep(SETTLE_MS)
            tap("Forward 30 seconds")
            Thread.sleep(SETTLE_MS)
            tap("Back 30 seconds")
        }
        Thread.sleep(SETTLE_MS)
        tap("Pause")
    }

    private fun MacrobenchmarkScope.openTheSample() {
        device.wait(Until.findObject(By.pkg(APP).textContains("Quiet Engine")), WAIT_MS)?.click()
        check(device.wait(Until.hasObject(By.pkg(APP).desc("Play")), WAIT_MS)) { "the sample's Reader" }
    }

    private fun MacrobenchmarkScope.tap(label: String) {
        val button = device.wait(Until.findObject(By.pkg(APP).desc(label)), WAIT_MS) ?: error("$label: not shown")
        button.click()
    }

    private companion object {
        const val ITERATIONS = 3
        const val TAPS = 5
        const val SETTLE_MS = 1_500L
        const val WAIT_MS = 15_000L
    }
}
