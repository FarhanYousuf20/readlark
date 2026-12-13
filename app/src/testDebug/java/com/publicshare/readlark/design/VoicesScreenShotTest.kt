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

/** P3-19 onward: the voice screens and states, as the debug menu shows them. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h760dp-xhdpi")
class VoicesScreenShotTest(private val variant: ScreenVariant) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun vo1Installed() = shoot("VO1-installed")

    @Test fun vo1Unsupported() = shoot("VO1-unsupported")

    @Test fun vo1PhoneOnly() = shoot("VO1-phone-only")

    @Test fun vo1AheadOnly() = shoot("VO1-ahead-only")

    @Test fun vo1Failed() = shoot("VO1-failed")

    @Test fun vo2Downloading() = shoot("VO2-downloading")

    @Test fun vo2Wifi() = shoot("VO2-wifi")

    @Test fun vo2Space() = shoot("VO2-space")

    @Test fun vo2Failed() = shoot("VO2-failed")

    @Test fun vo2Paused() = shoot("VO2-paused")

    @Test fun vo2Verifying() = shoot("VO2-verifying")

    @Test fun vo2Damaged() = shoot("VO2-damaged")

    @Test fun vo3Running() = shoot("VO3-running")

    @Test fun vo3Result() = shoot("VO3-result")

    @Test fun vo3AheadOnly() = shoot("VO3-ahead-only")

    @Test fun vo3Cooling() = shoot("VO3-cooling")

    @Test fun vo3StartingVoice() = shoot("VO3-starting")

    @Test fun vo3WaitingToTest() = shoot("VO3-waiting")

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
