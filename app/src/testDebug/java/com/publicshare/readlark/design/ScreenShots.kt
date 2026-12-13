// SPDX-License-Identifier: GPL-3.0-or-later
@file:OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)

package com.publicshare.readlark.design

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.checkRoboAccessibility
import com.publicshare.readlark.ui.components.a11y
import com.publicshare.readlark.ui.components.shotOptions
import com.publicshare.readlark.ui.theme.AudioReaderTheme

/** Screen goldens live beside the component goldens (TEST_STRATEGY §4 stage 2). */
const val SCREEN_GOLDEN_DIR = "src/testDebug/screenshots/screens"

/**
 * Stage 2 recordings of every screen: the design size in light and dark, the smallest width
 * (320 dp) and font scale 2.0, so clipping shows up in review.
 */
enum class ScreenVariant(val dark: Boolean, val widthDp: Int, val fontScale: Float) {
    Light(dark = false, widthDp = 360, fontScale = 1f),
    Dark(dark = true, widthDp = 360, fontScale = 1f),
    Narrow(dark = false, widthDp = 320, fontScale = 1f),
    Font200(dark = false, widthDp = 360, fontScale = 2f),
}

/**
 * Renders [content] as a whole screen, 760 dp tall, in [variant]; records or verifies
 * `screens/<code>_<variant>.png` and runs the accessibility checks.
 */
fun AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>.shootScreen(
    code: String,
    variant: ScreenVariant,
    content: @Composable () -> Unit,
) {
    mainClock.autoAdvance = false // freeze animations so goldens are stable
    setContent {
        val density = LocalDensity.current
        val config = Configuration(LocalConfiguration.current).apply {
            screenWidthDp = variant.widthDp
            screenHeightDp = SCREEN_HEIGHT_DP
            fontScale = variant.fontScale
        }
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, variant.fontScale),
            LocalConfiguration provides config,
        ) {
            AudioReaderTheme(darkTheme = variant.dark) {
                Box(Modifier.size(variant.widthDp.dp, SCREEN_HEIGHT_DP.dp).testTag(SCREEN_TAG)) { content() }
            }
        }
    }
    activity.fakeSystemBars()
    mainClock.advanceTimeByFrame()
    waitForIdle()
    val golden = "$SCREEN_GOLDEN_DIR/${code}_${variant.name.lowercase()}.png"
    onNodeWithTag(SCREEN_TAG).captureRoboImage(golden, shotOptions)
    onRoot().checkRoboAccessibility(a11y, shotOptions)
}

private const val SCREEN_HEIGHT_DP = 760
private const val SCREEN_TAG = "screen"
