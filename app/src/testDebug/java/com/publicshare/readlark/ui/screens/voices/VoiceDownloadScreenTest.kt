// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.voices

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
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

/** P3-20 VO2 and P3-21 VO3 (F05): progress words, E-DL-01 to -04, the test and its honest result. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-rUS")
class VoiceDownloadScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val log = mutableListOf<String>()
    private val actions = VoiceDownloadActions(
        onCancel = { log += "cancel" },
        onMobileData = { log += "mobile:$it" },
        onOpenStorage = { log += "storage" },
        onNotNow = { log += "not now" },
        onRetry = { log += "retry" },
        onDetails = { log += "details" },
        onMakeDefault = { log += "default" },
        onKeepCurrent = { log += "keep" },
    )

    private fun show(state: DownloadState, mobileData: Boolean = false) = compose.setContent {
        AudioReaderTheme { VoiceDownloadScreen(VoiceDownloadUiState(state, 351, mobileData), actions) }
    }

    // Cancel only: the system's downloaders cannot pause (owner, 7 Dec 2026; F05 changed).
    @Test fun downloadingShowsProgressAndCanCancel() {
        show(DownloadState.Downloading(doneMb = 144, minutesLeft = 2))
        compose.onNodeWithText("144 of 351 MB · 41%").assertExists()
        compose.onNodeWithText("about 2 min left").assertExists()
        val bar = ProgressBarRangeInfo(144f / 351, 0f..1f)
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, bar)).assertExists()
        compose.onNodeWithText("Pause").assertDoesNotExist()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(listOf("cancel"), log)
    }

    @Test fun pausedBySystemSaysWhereAndCanCancel() {
        show(DownloadState.Paused(144))
        compose.onNodeWithText("Paused at 144 MB").assertExists()
        compose.onNodeWithText("Resume").assertDoesNotExist()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(listOf("cancel"), log)
    }

    @Test fun aVoiceThatCannotRunHereSaysSoWithNoButton() {
        show(DownloadState.NotCompatible)
        compose.onNodeWithText("This voice needs a newer phone. Your phone's built-in voice will keep working.")
            .assertExists()
        compose.onNodeWithText("Retry").assertDoesNotExist()
    }

    @Test fun saysTheVoiceIsStartingBeforeTheTest() {
        show(DownloadState.StartingVoice)
        compose.onNodeWithText("Testing this voice on your phone…").assertExists()
        compose.onNodeWithText("Starting the voice…").assertExists()
    }

    @Test fun waitsToTestWhileANaturalVoiceReads() {
        show(DownloadState.WaitingToTest)
        compose.onNodeWithText("Testing this voice on your phone…").assertExists()
        compose.onNodeWithText("Testing starts when you pause listening.").assertExists()
    }

    @Test fun waitingForWifiOffersMobileData() {
        show(DownloadState.WaitingForWifi)
        compose.onNodeWithText("Waiting for Wi-Fi. You can allow mobile data instead.").assertExists()
        compose.onNodeWithText("Studio-quality voice · 351 MB · works offline").assertExists()
        compose.onNodeWithText("Use mobile data").performClick()
        assertEquals(listOf("mobile:true"), log)
    }

    @Test fun notEnoughSpaceGivesTheNumberAndOpensStorage() {
        show(DownloadState.NotEnoughSpace(940))
        compose.onNodeWithText("You need about 940 MB free to download this voice.").assertExists()
        compose.onNodeWithText("Open storage").performClick()
        compose.onNodeWithText("Not now").performClick()
        assertEquals(listOf("storage", "not now"), log)
    }

    @Test fun failedOffersRetryAndDetails() {
        show(DownloadState.Failed)
        compose.onNodeWithText("The voice couldn't be downloaded. Please try later.").assertExists()
        compose.onNodeWithText("Retry").performClick()
        compose.onNodeWithText("Details").performClick()
        assertEquals(listOf("retry", "details"), log)
    }

    @Test fun damagedFileSaysItIsTryingAgain() {
        show(DownloadState.Downloading(doneMb = 144, minutesLeft = null, damaged = true))
        compose.onNodeWithText("The download was damaged. Trying again.").assertExists()
        compose.onNodeWithText("min left", substring = true).assertDoesNotExist()
    }

    @Test fun testSaysHowLongIsLeft() {
        show(DownloadState.Testing(fraction = 0.6f, secondsLeft = 6))
        compose.onNodeWithText("Testing this voice on your phone…").assertExists()
        compose.onNodeWithText(
            "About 6 seconds left. This checks how fast your phone can make this voice.",
        ).assertExists()
    }

    @Test fun liveResultIsOfferedAsDefault() {
        show(DownloadState.Ready(VoiceTier.LiveUpTo(1.4f)))
        compose.onNodeWithText("This phone keeps up to 1.4x live with this voice.").assertExists()
        compose.onNodeWithText("Live up to 1.4x").assertExists()
        compose.onNodeWithText("Make default").performClick()
        compose.onNodeWithText("Keep current").performClick()
        assertEquals(listOf("default", "keep"), log)
    }

    @Test fun prepareAheadOnlyIsNeverOfferedAsDefault() {
        show(DownloadState.Ready(VoiceTier.AheadOnly))
        compose.onNodeWithText(
            "On this phone this voice prepares audio ahead, so you may hear short pauses.",
        ).assertExists()
        compose.onNodeWithText("Make default").assertDoesNotExist()
        compose.onNodeWithText("Done").performClick()
        assertEquals(listOf("keep"), log)
    }

    @Test fun hotPhoneWaitsAndSaysSo() {
        show(DownloadState.CoolingDown)
        compose.onNodeWithText("Cooling down…").assertExists()
        compose.onNodeWithText("The test starts when your phone is cooler.").assertExists()
    }
}
