// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * P6-01b: the baseline profile shipped in release (`./gradlew :app:generateFossReleaseBaselineProfile`):
 * the cold start to the Library, the first run's sample book, and back.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule val rule = BaselineProfileRule()

    @Test fun startupAndTheSampleBook() = rule.collect(APP, includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
        pastFirstRun()
        libraryVisible()
    }
}
