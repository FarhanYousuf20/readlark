// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.player

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** P3-15 PL3: F04's captions per tier and the presets. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-rUS")
class SpeedSheetTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val live = SpeedSheetState(speed = 1.2f, liveLimit = 1.4f, voice = "Natural")

    private fun show(state: SpeedSheetState, onSpeed: (Float) -> Unit = {}) =
        compose.setContent { AudioReaderTheme { Column { SpeedContent(state, onSpeed) } } }

    @Test fun liveCaptionNamesTheVoiceAndTheLimit() {
        show(live)
        compose.onNodeWithText("With the Natural voice, this phone keeps up to 1.4x live", substring = true)
            .assertExists()
        compose.onNodeWithContentDescription("1.2 times").assertIsSelected()
    }

    @Test fun aheadCaptionGivesTheRoundedWait() {
        show(live.copy(speed = 1.8f, waitSeconds = 38))
        compose.onNodeWithText(
            "At 1.8x, audio is prepared ahead. Expect short pauses at sentence ends, about 40 seconds in total",
            substring = true,
        ).assertExists()
    }

    @Test fun aheadWithoutAWaitSaysOnlyThatAudioIsPreparedAhead() {
        show(live.copy(speed = 1.5f, waitSeconds = 2))
        compose.onNodeWithText("At 1.5x, audio is prepared ahead.", substring = true).assertExists()
        compose.onNodeWithText("Expect short pauses", substring = true).assertDoesNotExist()
    }

    @Test fun phoneVoiceKeepsUpAtAnySpeed() {
        show(live.copy(liveLimit = null))
        compose.onNodeWithText("Your phone's voice keeps up at any speed.", substring = true).assertExists()
    }

    @Test fun presetSetsTheSpeed() {
        val speeds = mutableListOf<Float>()
        show(live) { speeds += it }
        compose.onNodeWithContentDescription("1.8 times").performClick()
        assertEquals(listOf(1.8f), speeds)
    }
}
