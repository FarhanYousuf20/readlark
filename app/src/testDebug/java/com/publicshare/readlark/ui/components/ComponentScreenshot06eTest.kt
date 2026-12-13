// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** P1-06 addendum (06e): preset pills, in the words of the PL3 and PL4 mockups. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w400dp-h2000dp-xhdpi")
class ComponentScreenshot06eTest(private val variant: ShotVariant) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun presetPills() = compose.shoot("preset-pills", variant) {
        PresetRow("Quick speeds") {
            listOf("0.8", "1.0", "1.2", "1.4", "1.8").forEach { PresetPill(it, {}, selected = it == "1.2") }
        }
        PresetRow("Sleep timer") {
            listOf("15 min", "30 min", "45 min", "60 min", "End of chapter").forEach {
                PresetPill(it, {}, selected = false, minWidth = ComponentDimens.presetMinWidthTimer)
            }
        }
        PresetRow("Extend timer") {
            listOf("+ 5 min", "+ 15 min").forEach { PresetPill(it, {}, minWidth = ComponentDimens.presetMinWidthTimer) }
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun variants(): List<Array<Any>> = ShotVariant.entries.map { arrayOf(it) }
    }
}
