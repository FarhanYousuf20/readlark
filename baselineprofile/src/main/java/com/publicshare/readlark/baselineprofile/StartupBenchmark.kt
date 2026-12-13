// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TEST_STRATEGY §9, NFR-PERF-01: cold start to the Library visible, median of 10, the baseline profile
 * installed. Budget: 1.0 s on mid-range, 2.0 s on the ~$200 phone [A]. The median is read from the
 * benchmark's JSON (`scripts/check-startup.sh`), so a miss fails there with the number.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {
    @get:Rule val rule = MacrobenchmarkRule()

    @Test fun coldStartToTheLibrary() = rule.measureRepeated(
        packageName = APP,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        startupMode = StartupMode.COLD,
        iterations = ITERATIONS,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            pastFirstRun() // once, on a fresh install; afterwards the Library opens directly
            killProcess()
        },
    ) {
        startActivityAndWait()
        libraryVisible()
    }

    private companion object {
        const val ITERATIONS = 10
    }
}
