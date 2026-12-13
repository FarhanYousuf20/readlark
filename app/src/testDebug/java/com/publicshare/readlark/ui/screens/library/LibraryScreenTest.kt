// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.library

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.assert
import androidx.compose.ui.unit.Density
import com.publicshare.readlark.debug.menu.fakeLibrary
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** P3-06 LB1: what the goldens can't show. Taps reach the right handler; the chip and menu move at large text. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h760dp-xhdpi")
class LibraryScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val log = mutableListOf<String>()
    private val actions = LibraryActions(
        onOpenBook = { log += "open $it" },
        onBookActions = { log += "actions $it" },
        onAddPdf = { log += "add" },
        onPasteText = { log += "paste" },
        onTrySample = { log += "sample" },
        onVoice = { log += "voice" },
        onSettings = { log += "settings" },
    )

    @Test fun emptyLibraryOffersThreeActionsAndNoVoiceChip() { // F02-AT05 (screen half), LB1-empty
        compose.setContent { AudioReaderTheme { LibraryScreen(LibraryUiState(voiceName = "Natural"), actions) } }
        compose.onNodeWithText("Library").assert(isHeading())
        compose.onNodeWithText("Add a PDF to start listening.").assert(isHeading())
        compose.onAllNodesWithContentDescription("Voice: Natural. Change voice").assertCountEquals(0)
        compose.onNodeWithText("Add PDF").performClick()
        compose.onNodeWithText("Paste text").performClick()
        compose.onNodeWithText("Try the sample").performClick()
        assertEquals(listOf("add", "paste", "sample"), log)
    }

    @Test fun rowsOpenTheReaderOrBookActions() {
        compose.setContent { AudioReaderTheme { LibraryScreen(fakeLibrary, actions) } }
        compose.onNodeWithText("4 documents · last read first").assertExists()
        compose.onNodeWithText("Field Notes on Rivers").performClick()
        compose.onNodeWithText("The Quiet Engine").performTouchInput { longClick() }
        compose.onNodeWithText("Add PDF").performClick()
        assertEquals(listOf("open fake-field-notes", "actions fake-quiet-engine", "add"), log)
    }

    @Test fun barHasTheVoiceChipSettingsAndAnOverflowWithPasteAndSettings() {
        compose.setContent { AudioReaderTheme { LibraryScreen(fakeLibrary, actions) } }
        compose.onNodeWithContentDescription("Voice: Natural. Change voice").performClick()
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithContentDescription("More options").performClick()
        compose.onNodeWithText("Paste text").performClick()
        assertEquals(listOf("voice", "settings", "paste"), log)
    }

    @Test fun atLargeTextTheVoiceMovesIntoTheOverflow() { // U4 LB1-font200
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, 2f)) {
                AudioReaderTheme { LibraryScreen(fakeLibrary, actions) }
            }
        }
        compose.onAllNodesWithContentDescription("Voice: Natural. Change voice").assertCountEquals(0)
        compose.onNodeWithContentDescription("More options").performClick()
        compose.onNodeWithText("Voice: Natural").performClick()
        assertEquals(listOf("voice"), log)
    }
}
