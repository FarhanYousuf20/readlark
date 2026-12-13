// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.settings

import androidx.activity.ComponentActivity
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

/** P3-25 ST4 (F10): the version line, the four rows and their events; the name is Readlark. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-rUS")
class AboutScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val log = mutableListOf<String>()
    private val actions = AboutActions(
        onSource = { log += "source" },
        onPrivacy = { log += "privacy" },
        onLicences = { log += "licences" },
        onSupport = { log += "support" },
    )

    @Test fun showsTheVersionAndNoWorkingName() {
        compose.setContent { AudioReaderTheme { AboutScreen("1.0.0", actions) } }
        compose.onNodeWithText("Readlark").assertExists()
        compose.onNodeWithText("Version 1.0.0 · free and open source").assertExists()
        compose.onNodeWithText("Audio Reader", substring = true).assertDoesNotExist()
    }

    @Test fun eachRowSendsItsEvent() {
        compose.setContent { AudioReaderTheme { AboutScreen("1.0.0", actions) } }
        listOf("Source code", "Privacy policy", "Licences", "Support the project").forEach {
            compose.onNodeWithText(it).performScrollTo().performClick()
        }
        assertEquals(listOf("source", "privacy", "licences", "support"), log)
    }
}
