// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.reader

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.AnnotatedString
import com.publicshare.readlark.ui.components.PlayButtonState
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** P3-11 RD1 (F07 copy and states; I11: a failed page keeps the player). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReaderScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val player = ReaderPlayer(
        0.39f, "Chapter 4, 12 of 31 minutes", "12:04", "Chapter 4 of 18", "−19:10",
        PlayButtonState.Pause, "1.2x", "Speed 1.2 times. Change speed", "Natural", "30:00",
        "Sleep timer, 30 minutes left",
    )
    private val state = ReaderUiState("The Quiet Engine", "Chapter 4 · Page 128", player = player)

    private fun show(s: ReaderUiState, actions: ReaderActions = ReaderActions()) =
        compose.setContent { AudioReaderTheme { ReaderScreen(s, actions) { Box {} } } }

    @Test fun barNamesBackViewsAndTitleHeading() {
        val log = mutableListOf<String>()
        show(state, ReaderActions(onBack = { log += "back" }, onView = { log += "view:$it" }))
        compose.onNodeWithContentDescription("Back to library").performClick()
        compose.onNodeWithContentDescription("Text view").performClick()
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading).and(hasText("The Quiet Engine")))
            .assertExists()
        assertEquals(listOf("back", "view:Text"), log)
    }

    @Test fun failedPageOffersTryAgainAndKeepsThePlayer() {
        val log = mutableListOf<String>()
        show(state.copy(page = ReaderPage.Failed(1)), ReaderActions(onRetryPage = { log += "retry" }))
        compose.onNodeWithText("This page couldn't be shown. The audio is not affected.").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        compose.onNodeWithContentDescription("Pause").assertExists()
        assertEquals(listOf("retry"), log)
    }

    @Test fun thirdFailureSuggestsTextView() {
        show(state.copy(page = ReaderPage.Failed(PAGE_FAILURES_SUGGEST_TEXT)))
        compose.onNodeWithText("Text view shows the same words", substring = true).assertExists()
    }

    @Test fun scanBannerAndStatusLineShow() {
        show(
            state.copy(
                banner = AnnotatedString(
                    "This page is a scan, so it can't be read aloud yet. Playback skips to page 130.",
                ),
                player = player.copy(status = "Preparing audio, about 12 seconds"),
            ),
        )
        compose.onNodeWithText("Playback skips to page 130", substring = true).assertExists()
        compose.onNodeWithText("Preparing audio, about 12 seconds").assertIsDisplayed()
    }

    @Test fun longWaitOfferNeedsATapAndKeepsTheCard() {
        val log = mutableListOf<String>()
        show(
            state.copy(offer = true, player = player.copy(playState = PlayButtonState.Preparing)),
            ReaderActions(onSwitchVoice = { log += "switch" }, onNotNow = { log += "not now" }),
        )
        compose.onNodeWithText("Use the faster voice for smoother playback?").assertIsDisplayed()
        compose.onNodeWithText("Switch").performClick()
        compose.onNodeWithText("Not now").performClick()
        compose.onNodeWithContentDescription("Chapters").assertIsDisplayed()
        assertEquals(listOf("switch", "not now"), log)
    }

    @Test fun noOfferUnlessAsked() {
        show(state)
        compose.onNodeWithText("Use the faster voice for smoother playback?").assertDoesNotExist()
    }

    @Test fun endOfBookOffersPlayAgainAndTheTimerIsOff() {
        val ended = player.copy(playState = PlayButtonState.Replay, timer = null, timerDescription = null)
        show(state.copy(player = ended))
        compose.onNodeWithContentDescription("Play again from the start").assertExists()
        compose.onNodeWithContentDescription("Sleep timer off").assertExists()
    }

    private fun hasText(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.Text, listOf(AnnotatedString(text)))
}
