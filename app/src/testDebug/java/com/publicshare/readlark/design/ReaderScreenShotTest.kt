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

/** P3-11 goldens: RD1 and SH3-banners in every variant, with the accessibility checks. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h760dp-xhdpi")
class ReaderScreenShotTest(private val variant: ScreenVariant) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun rd1Playing() = shoot("RD1-playing")

    @Test fun rd1Paused() = shoot("RD1-paused")

    @Test fun rd1Preparing() = shoot("RD1-preparing")

    @Test fun rd1Scan() = shoot("RD1-scan")

    @Test fun rd1Error() = shoot("RD1-error")

    @Test fun rd1ErrorRepeated() = shoot("RD1-error-repeated")

    @Test fun rd2Reflow() = shoot("RD2-reflow")

    @Test fun rd2Paused() = shoot("RD2-paused")

    @Test fun rd2Pressed() = shoot("RD2-pressed")

    @Test fun rd2Font14() = shoot("RD2-font14")

    @Test fun rd2Font32() = shoot("RD2-font32")

    @Test fun rd2Scan() = shoot("RD2-scan")

    @Test fun rd2ScanOnly() = shoot("RD2-scan-only")

    @Test fun rd2TextSize() = shoot("RD2-textsize")

    @Test fun rd2TextSizeDefault() = shoot("RD2-textsize-default")

    @Test fun sh3Banners() = shoot("SH3-banners")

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
