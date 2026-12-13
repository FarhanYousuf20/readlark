// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.voices

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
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

/** P3-19 VO1 (F05): honest tags, the radio group, Download, and E-DL-05 with no button (F05-AT02). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-rUS")
class VoicesScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val phone = VoiceOption(VoiceKind.Phone, VoiceAvailability.Installed, tier = VoiceTier.AnySpeed)
    private val natural = VoiceOption(VoiceKind.Natural, VoiceAvailability.Installed, 351, VoiceTier.LiveUpTo(1.4f))
    private val lighter = VoiceOption(VoiceKind.NaturalLighter, VoiceAvailability.NotInstalled, 87)

    private fun show(state: VoicesUiState, actions: VoicesActions = VoicesActions()) =
        compose.setContent { AudioReaderTheme { VoicesScreen(state, actions) } }

    private fun card(name: String) = compose.onNode(
        SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton).and(hasText(name)),
    )

    @Test fun installedVoiceShowsItsLiveLimitAndIsChosen() {
        show(VoicesUiState(listOf(natural, lighter, phone), VoiceKind.Natural, 351))
        card("Natural").assertIsSelected()
        compose.onNodeWithText("Live up to 1.4x").assertExists()
        compose.onNodeWithText("Prepares ahead above").assertExists()
        compose.onNodeWithText("Voice files use 351 MB").assertExists()
        compose.onNodeWithText("Studio-quality voice · 351 MB · installed").assertExists()
    }

    @Test fun choosingAndDownloadingAreSeparateTaps() {
        val log = mutableListOf<String>()
        show(
            VoicesUiState(listOf(natural, lighter, phone), VoiceKind.Natural, 351),
            VoicesActions(onSelect = { log += "select:$it" }, onDownload = { log += "download:$it" }),
        )
        card("Phone voice").performScrollTo().performClick()
        compose.onNodeWithText("Download").performScrollTo().performClick()
        card("Natural, lighter").assertIsNotEnabled()
        assertEquals(listOf("select:Phone", "download:NaturalLighter"), log)
    }

    @Test fun unsupportedPhoneSaysWhyAndOffersNoDownload() {
        show(
            VoicesUiState(
                listOf(phone, natural.copy(availability = VoiceAvailability.Unsupported, tier = null)),
                VoiceKind.Phone,
            ),
        )
        compose.onNodeWithText(
            "This voice needs a newer phone. Your phone's built-in voice will keep working.",
        ).assertExists()
        compose.onNodeWithText("Download").assertDoesNotExist()
        card("Natural").assertIsNotEnabled()
        compose.onNodeWithText("Tested on this phone.").assertExists()
        compose.onNodeWithText("Voice files use", substring = true).assertDoesNotExist()
    }

    @Test fun phoneVoiceNeverShowsALimit() {
        show(VoicesUiState(listOf(phone), VoiceKind.Phone))
        compose.onNodeWithText("Live at any speed").assertExists()
        compose.onNodeWithText("Prepares ahead", substring = true).assertDoesNotExist()
    }

    @Test fun failedVoiceOffersTryAgain() {
        val log = mutableListOf<String>()
        show(
            VoicesUiState(
                listOf(natural.copy(availability = VoiceAvailability.Failed, tier = null), phone),
                VoiceKind.Phone,
                351,
            ),
            VoicesActions(onTryAgain = { log += "retry:$it" }, onTestAgain = { log += "test" }),
        )
        compose.onNodeWithText("Paused after a problem").assertExists()
        compose.onNodeWithText("Try again").performClick()
        compose.onNodeWithText("Test again").performClick()
        assertEquals(listOf("retry:Natural", "test"), log)
    }
}
