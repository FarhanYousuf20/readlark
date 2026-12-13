// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TEST_STRATEGY §9, NFR-PERF-02: under 1% of frames over 16 ms while a PDF scrolls and the sentence
 * highlight moves, for 2 minutes [A], on the release build with its baseline profile. Frames during
 * motion count (owner, 9 Dec 2026): the sample book plays in the phone's voice while its pages are
 * swiped forward and back, one swipe after another (the page view is a horizontal pager, RD1), so
 * the measured frames are the motion's; single redraws of still content between swipes are not
 * stutter. Read `frameDurationCpuMs` P99 from the results: 16 ms or less passes.
 */
@RunWith(AndroidJUnit4::class)
class FrameTimingBenchmark {
    @get:Rule val rule = MacrobenchmarkRule()

    @Test fun readerScrollsWhileTheHighlightMoves() = rule.measureRepeated(
        packageName = APP,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        iterations = ITERATIONS,
        setupBlock = {
            device.executeShellCommand("pm clear $APP")
            pressHome()
            startActivityAndWait()
            pastFirstRun()
            device.wait(Until.findObject(By.pkg(APP).textContains("Quiet Engine")), WAIT_MS)?.click()
            device.wait(Until.findObject(By.pkg(APP).desc("Play")), WAIT_MS)?.click()
            check(device.wait(Until.hasObject(By.pkg(APP).desc("Pause")), WAIT_MS)) { "the sample plays" }
        },
    ) {
        val end = System.currentTimeMillis() + DURATION_MS
        while (System.currentTimeMillis() < end) {
            val page = device.findObject(By.pkg(APP).scrollable(true)) ?: break
            repeat(PAGES_EACH_WAY) { page.fling(Direction.RIGHT) } // to later pages; fling waits for its scroll
            repeat(PAGES_EACH_WAY) { page.fling(Direction.LEFT) }
        }
        device.findObject(By.pkg(APP).desc("Pause"))?.click()
    }

    private companion object {
        const val ITERATIONS = 3
        const val PAGES_EACH_WAY = 4 // the sample book has 6 pages
        const val DURATION_MS = 120_000L // 2 min [A]
        const val WAIT_MS = 15_000L
    }
}
