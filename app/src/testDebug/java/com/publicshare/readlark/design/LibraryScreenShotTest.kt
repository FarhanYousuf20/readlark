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

/** P3-06 LB1 Library: each state as the debug menu shows it, at the design size, 320 dp and font 2.0. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h760dp-xhdpi")
class LibraryScreenShotTest(private val variant: ScreenVariant) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun lb1Empty() = shoot("LB1-empty")

    @Test fun lb1Books() = shoot("LB1-books")

    @Test fun lb1Font200() = shoot("LB1-font200")

    @Test fun lb2Importing() = shoot("LB2-importing")

    @Test fun lb2ImportingQuiet() = shoot("LB2-importing-quiet")

    @Test fun lb3Paste() = shoot("LB3-paste")

    @Test fun lb3PasteEmpty() = shoot("LB3-paste-empty")

    @Test fun lb3PasteSaving() = shoot("LB3-paste-saving")

    @Test fun lb3Over() = shoot("LB3-over")

    @Test fun lb4Actions() = shoot("LB4-actions")

    @Test fun lb4ActionsDetails() = shoot("LB4-actions-details")

    @Test fun lb4Rename() = shoot("LB4-rename")

    @Test fun lb4RenameOver() = shoot("LB4-rename-over")

    @Test fun lb5Remove() = shoot("LB5-remove")

    @Test fun lb5RemoveRemoving() = shoot("LB5-remove-removing")

    private fun shoot(code: String) {
        val content = checkNotNull(findScreen(code)?.content)
        compose.shootScreen(code, variant) { content() }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun variants(): List<Array<Any>> = ScreenVariant.entries.map { arrayOf(it) }
    }
}
