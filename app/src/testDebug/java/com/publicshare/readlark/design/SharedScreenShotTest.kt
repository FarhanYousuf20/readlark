// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.design

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.publicshare.readlark.debug.menu.findScreen
import com.publicshare.readlark.ui.screens.shared.DiagnosticsEmpty
import com.publicshare.readlark.ui.screens.shared.EmptyScreen
import com.publicshare.readlark.ui.screens.shared.LibraryLoading
import com.publicshare.readlark.ui.screens.shared.LoadingScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Phase 3 shared states (SH1 to SH5): goldens at the design size, 320 dp and font 2.0, and accessibility checks. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h760dp-xhdpi")
class SharedScreenShotTest(private val variant: ScreenVariant) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun sh1Loading() = compose.shootScreen("SH1-loading", variant) { LoadingScreen(LibraryLoading) }

    @Test fun sh1LoadingWaiting() =
        compose.shootScreen("SH1-loading-waiting", variant) { LoadingScreen(LibraryLoading.copy(rowsVisible = false)) }

    @Test fun sh2Empty() = compose.shootScreen("SH2-empty", variant) { EmptyScreen(DiagnosticsEmpty, onBack = {}) }

    @Test fun sh3Snackbars() = shootCode("SH3-snackbars")

    @Test fun sh3Dialogs() = shootCode("SH3-dialogs")

    @Test fun sh3DialogsChooseFile() = shootCode("SH3-dialogs-choose-file")

    @Test fun sh3DialogsNoVoice() = shootCode("SH3-dialogs-no-voice")

    @Test fun sh3DialogsNoSpace() = shootCode("SH3-dialogs-no-space")

    @Test fun sh4Confirm() = shootCode("SH4-confirm")

    @Test fun sh4ConfirmCache() = shootCode("SH4-confirm-cache")

    @Test fun sh4ConfirmVoice() = shootCode("SH4-confirm-voice")

    @Test fun sh5Donation() = shootCode("SH5-donation")

    private fun shootCode(code: String) {
        val content = checkNotNull(findScreen(code)?.content)
        compose.shootScreen(code, variant) { content() }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun variants(): List<Array<Any>> = ScreenVariant.entries.map { arrayOf(it) }
    }
}
