// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.design

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.publicshare.readlark.debug.TokenSwatchScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** P1-09: the first user of the screen goldens is the token swatch; Phase 3 screens follow the same shape. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h760dp-xhdpi")
class DevScreenShotTest(private val variant: ScreenVariant) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun tokenSwatch() = compose.shootScreen("dev-tokens", variant) { TokenSwatchScreen() }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun variants(): List<Array<Any>> = ScreenVariant.entries.map { arrayOf(it) }
    }
}
