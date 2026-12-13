// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.publicshare.readlark.ui.screens.voices.VoiceKind
import com.publicshare.readlark.ui.screens.voices.VoiceTier
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** P3-22 ST1 (F09): the groups, defaults (switches off, System theme) and every row's event. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-rUS")
class SettingsScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val log = mutableListOf<String>()
    private val actions = SettingsActions(
        onVoice = { log += "voice" },
        onDefaultSpeed = { log += "speed" },
        onTheme = { log += "theme:$it" },
        onHideTitle = { log += "hide:$it" },
        onNoBackup = { log += "backup:$it" },
        onMobileData = { log += "mobile:$it" },
        onStorage = { log += "storage" },
        onDiagnostics = { log += "diagnostics" },
        onAbout = { log += "about" },
    )

    private fun show(state: SettingsUiState) =
        compose.setContent { AudioReaderTheme { SettingsScreen(state, actions) } }

    private val natural =
        SettingsUiState(VoiceKind.Natural, VoiceTier.LiveUpTo(1.4f), 1.2f, voiceMb = 351, cacheMb = 212)

    @Test fun groupsAreHeadingsAndDefaultsAreOff() {
        show(natural)
        listOf("Listening", "Appearance", "Privacy", "More").forEach {
            compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading).and(hasText(it))).assertExists()
        }
        compose.onNodeWithText("System").assertIsSelected()
        compose.onNodeWithText("Hide title on lock screen", substring = true).performScrollTo().assertIsOff()
        compose.onNodeWithText("Keep library out of backups", substring = true).performScrollTo().assertIsOff()
        compose.onNodeWithText("Download voices on mobile data").performScrollTo().assertIsOff()
    }

    @Test fun summariesSayWhatIsSet() {
        show(natural)
        compose.onNodeWithText("Natural · live up to 1.4x").assertExists()
        compose.onNodeWithText("1.2x for new books").assertExists()
        compose.onNodeWithText("Shows \"Readlark · Listening\"").assertExists()
        compose.onNodeWithText(
            "Books and places are not copied to Google backup. Applies the next time the app starts.",
        ).assertExists()
        compose.onNodeWithText("351 MB voice · 212 MB cache").assertExists()
    }

    @Test fun everyRowSendsItsEvent() {
        show(natural)
        compose.onNodeWithText("Voice").performClick()
        compose.onNodeWithText("Default speed").performClick()
        compose.onNodeWithText("Dark").performClick()
        compose.onNodeWithText("Hide title on lock screen", substring = true).performScrollTo().performClick()
        compose.onNodeWithText("Keep library out of backups", substring = true).performScrollTo().performClick()
        compose.onNodeWithText("Download voices on mobile data").performScrollTo().performClick()
        compose.onNodeWithText("Storage").performScrollTo().performClick()
        compose.onNodeWithText("Diagnostics").performScrollTo().performClick()
        compose.onNodeWithText("About Readlark").performScrollTo().performClick()
        assertEquals(
            listOf(
                "voice", "speed", "theme:Dark", "hide:true", "backup:true", "mobile:true",
                "storage", "diagnostics", "about",
            ),
            log,
        )
    }

    @Test fun phoneVoiceNeverShowsALimit() {
        show(SettingsUiState(VoiceKind.Phone, VoiceTier.AnySpeed))
        compose.onNodeWithText("Phone voice · live at any speed").assertExists()
    }
}
