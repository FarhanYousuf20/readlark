// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.design

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.publicshare.readlark.debug.menu.findScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** P3-27: the F11 first run (U3 steps 1 and 3 to 9), as the debug menu shows them. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h760dp-xhdpi")
class OnboardingScreenShotTest(private val variant: ScreenVariant) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun welcome() = shoot("ON-U3-01")

    @Test fun firstImport() = shoot("ON-U3-03")

    @Test fun firstImportScan() = shoot("ON-U3-03-scan")

    @Test fun ready() = shoot("ON-U3-04")

    @Test fun phoneVoice() = shoot("ON-U3-05")

    @Test fun offer() = shoot("ON-U3-06")

    @Test fun offerUntested() = shoot("ON-U3-06-untested")

    @Test fun downloading() = shoot("ON-U3-07")

    @Test fun voiceReady() = shoot("ON-U3-08")

    @Test fun naturalVoice() = shoot("ON-U3-09")

    private fun shoot(code: String) {
        val content = checkNotNull(checkNotNull(findScreen(code)).content)
        compose.shootScreen(code, variant) { content() }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun variants(): List<Array<Any>> = ScreenVariant.entries.map { arrayOf(it) }
    }
}
