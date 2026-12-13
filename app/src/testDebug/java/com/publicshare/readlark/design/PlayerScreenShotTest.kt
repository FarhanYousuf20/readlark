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

/** P3-13 onward: the player screens and states, as the debug menu shows them. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h760dp-xhdpi")
class PlayerScreenShotTest(private val variant: ScreenVariant) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun pl1States() = shoot("PL1-states")

    @Test fun pl1Finished() = shoot("PL1-finished")

    @Test fun pl1Hidden() = shoot("PL1-hidden")

    @Test fun pl2Finished() = shoot("PL2-finished")

    @Test fun pl2Restart() = shoot("PL2-restart")

    @Test fun pl3Live() = shoot("PL3-live")

    @Test fun pl3Ahead() = shoot("PL3-ahead")

    @Test fun pl3PhoneVoice() = shoot("PL3-phonevoice")

    @Test fun pl3AheadShort() = shoot("PL3-ahead-short")

    @Test fun pl3AheadMinutes() = shoot("PL3-ahead-minutes")

    @Test fun pl4Off() = shoot("PL4-off")

    @Test fun pl4Running() = shoot("PL4-running")

    @Test fun pl4OffRemembered() = shoot("PL4-off-remembered")

    @Test fun pl4Chapter() = shoot("PL4-chapter")

    @Test fun pl4ChipChapter() = shoot("PL4-chip-chapter")

    @Test fun pl6Long() = shoot("PL6-long")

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
