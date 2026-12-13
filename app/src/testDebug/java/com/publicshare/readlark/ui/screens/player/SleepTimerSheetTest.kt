// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.player

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** P3-16 PL4 (F08): presets, extensions, the remembered choice and the captions. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SleepTimerSheetTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val log = mutableListOf<String>()
    private val events = SleepTimerEvents(
        onPreset = { log += "preset:$it" },
        onExtend = { log += "extend:$it" },
        onTurnOff = { log += "off" },
        onDismiss = { log += "dismiss" },
    )

    private fun show(state: SleepTimerState) = compose.setContent {
        AudioReaderTheme { Column { Text(sleepTimerCaption(state)); SleepTimerPresets(state, events) } }
    }

    @Test fun offOffersTheFourDurationsAndEndOfChapter() {
        show(SleepTimerState.Off())
        compose.onNodeWithText("Stops at the end of a sentence with a 2 s fade. Your place is saved.").assertExists()
        compose.onNodeWithText("45 min").performClick()
        compose.onNodeWithText("End of chapter").performClick()
        assertEquals(listOf("preset:${TimerPreset.Minutes(45)}", "preset:${TimerPreset.EndOfChapter}"), log)
    }

    @Test fun theLastPresetUsedIsHighlighted() {
        show(SleepTimerState.Off(TimerPreset.Minutes(30)))
        compose.onNodeWithText("30 min").assertIsSelected()
        compose.onNodeWithText("15 min").assertIsNotSelected()
    }

    @Test fun runningOffersFiveAndFifteenMoreMinutes() {
        show(SleepTimerState.Running(secondsLeft = 1421, minutes = 30))
        compose.onNodeWithText("Stops at 23:41 left of 30 min, at the end of a sentence.").assertExists()
        compose.onNodeWithText("+ 5 min").performClick()
        compose.onNodeWithText("+ 15 min").performClick()
        assertEquals(listOf("extend:5", "extend:15"), log)
    }

    @Test fun untilTheChapterEndsSaysWhichChapter() {
        show(SleepTimerState.UntilChapterEnd(4))
        compose.onNodeWithText("Stops at the end of chapter 4").assertExists()
        compose.onNodeWithText("+ 5 min").assertDoesNotExist()
    }
}
