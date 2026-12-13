// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** P3-24 ST3 (F10): the summary, the privacy line, Share and Clear, and the empty state. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-rUS")
class DiagnosticsScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val log = mutableListOf<String>()
    private val actions = DiagnosticsActions(onShare = { log += "share" }, onClear = { log += "clear" })
    private val today = LogDay("Today", listOf(LogLine("12:04", "First audio", "420 ms · Natural · from cache")))
    private val state = DiagnosticsUiState(listOf(today), sizeMb = 1.2, events = 214)

    private fun show(s: DiagnosticsUiState) = compose.setContent { AudioReaderTheme { DiagnosticsScreen(s, actions) } }

    @Test fun showsTheSummaryAndF10Copy() {
        show(state)
        compose.onNodeWithText("A private log kept on this phone for 7 days. Nothing is sent unless you share it.")
            .assertExists()
        compose.onNodeWithText("12:04 · First audio").assertExists()
        compose.onNodeWithText(
            "1.2 MB · 214 events. Shared logs never contain book text, titles or file names.",
        ).assertExists()
        compose.onNodeWithText("Today").assertDoesNotExist() // one day: no label
    }

    @Test fun shareAndClearSendTheirEvents() {
        show(state)
        compose.onNodeWithText("Share diagnostics").performScrollTo().performClick()
        compose.onNodeWithText("Clear").performScrollTo().performClick()
        assertEquals(listOf("share", "clear"), log)
    }

    @Test fun moreThanOneDayIsLabelled() {
        show(state.copy(days = listOf(today, LogDay("Yesterday", listOf(LogLine("22:41", "Stall", "3.8 s"))))))
        compose.onNodeWithText("Today").assertExists()
        compose.onNodeWithText("Yesterday").performScrollTo().assertExists()
    }

    @Test fun sharingDisablesClear() {
        show(state.copy(sharing = true))
        compose.onNodeWithText("Clear").assertIsNotEnabled()
    }

    @Test fun nothingLoggedShowsTheEmptyState() {
        show(DiagnosticsUiState(emptyList(), 0.0, 0))
        compose.onNodeWithText("Nothing logged in the last 7 days.").assertExists()
        compose.onNodeWithText("Share diagnostics").assertDoesNotExist()
    }
}
