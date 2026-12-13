// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until

/** The app under test: the release-like build the baseline-profile plugin makes from :app. */
internal const val APP = "com.appsforlife.readlark"

private const val ROUTE_TITLE = "route-title" // ROUTE_TITLE_TAG in :app
private const val LIBRARY = "Library"
private const val TRY_SAMPLE = "Try the sample"
private const val WAIT_MS = 10_000L

/** A fresh install opens on ON1: "Try the sample" adds the sample book, and leaving the Reader shows the Library. */
internal fun MacrobenchmarkScope.pastFirstRun() {
    val sample = device.wait(Until.findObject(By.pkg(APP).text(TRY_SAMPLE)), WAIT_MS / 2) ?: return
    sample.click()
    device.wait(Until.hasObject(By.pkg(APP).res(ROUTE_TITLE)), WAIT_MS)
    device.pressBack()
    libraryVisible()
}

/** Waits for the Library's title: the end of a cold start (TEST_STRATEGY §9, NFR-PERF-01). */
internal fun MacrobenchmarkScope.libraryVisible() {
    check(device.wait(Until.hasObject(By.pkg(APP).res(ROUTE_TITLE).text(LIBRARY)), WAIT_MS)) { "Library not shown" }
}
