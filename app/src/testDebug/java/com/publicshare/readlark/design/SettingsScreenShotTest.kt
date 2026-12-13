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

/** P3-22 onward: the settings screens and states, as the debug menu shows them. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h760dp-xhdpi")
class SettingsScreenShotTest(private val variant: ScreenVariant) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun st1Settings() = shoot("ST1-settings")

    @Test fun st1AllOn() = shoot("ST1-all-on")

    @Test fun st2Storage() = shoot("ST2-storage")

    @Test fun st2EmptyCache() = shoot("ST2-empty-cache")

    @Test fun st2NoVoice() = shoot("ST2-no-voice")

    @Test fun st2Remove() = shoot("ST2-remove")

    @Test fun st3Diagnostics() = shoot("ST3-diagnostics")

    @Test fun st3TwoDays() = shoot("ST3-two-days")

    @Test fun st3Sharing() = shoot("ST3-sharing")

    @Test fun st3Cleared() = shoot("ST3-cleared")

    @Test fun st4About() = shoot("ST4-about")

    @Test fun st4NoBrowser() = shoot("ST4-no-browser")

    @Test fun st5Licences() = shoot("ST5-licences")

    @Test fun st5Detail() = shoot("ST5-detail")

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
