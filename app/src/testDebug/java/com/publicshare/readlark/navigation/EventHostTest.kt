// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.rememberNavController
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** P3-03 SH3: the rules the pictures can't show. Codes once per session; one dialog at a time. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EventHostTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val events = Channel<AppEvent>(Channel.UNLIMITED)
    private val tts01 = "The natural voice stopped working, so we switched to your phone's voice."
    private val sys01 = "Something went wrong. Your place in the book is saved."

    @Before fun setUp() {
        SessionNotices.resetForTest()
        compose.setContent {
            AudioReaderTheme { EventHost(events.receiveAsFlow(), rememberNavController()) {} }
        }
    }

    private fun send(event: AppEvent) {
        events.trySend(event)
        compose.waitForIdle()
    }

    @Test fun aCodedSnackbarShowsOncePerSession() {
        send(AppEvent.Snackbar(R.string.error_tts_01, code = "E-TTS-01"))
        compose.onNodeWithText(tts01).assertExists()
        send(AppEvent.Snackbar(R.string.error_sys_01)) // replaces it
        send(AppEvent.Snackbar(R.string.error_tts_01, code = "E-TTS-01")) // already shown: ignored
        compose.onAllNodesWithText(tts01).assertCountEquals(0)
        compose.onNodeWithText(sys01).assertExists()
    }

    @Test fun aSecondDialogWaitsForTheFirst() {
        val taken = mutableListOf<String>()
        send(
            AppEvent.Dialog(
                R.string.error_tts_03_title,
                R.string.error_tts_03,
                R.string.action_open_settings,
                R.string.action_not_now,
            ) { taken += "settings" },
        )
        send(AppEvent.Dialog(R.string.error_imp_02_title, R.string.error_imp_02, R.string.action_ok) { taken += "ok" })
        compose.onNodeWithText("No text-to-speech voice").assertExists()
        compose.onAllNodesWithText("This PDF is locked").assertCountEquals(0)
        compose.onNodeWithText("Not now").performClick() // dismisses without the action
        compose.onNodeWithText("This PDF is locked").assertExists()
        compose.onAllNodesWithText("Not now").assertCountEquals(0) // the locked dialog has one action
        compose.onNodeWithText("OK").performClick()
        compose.onAllNodesWithText("This PDF is locked").assertCountEquals(0)
        assertEquals(listOf("ok"), taken)
    }
}
