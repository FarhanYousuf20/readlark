// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.settings

import androidx.activity.ComponentActivity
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

/** P3-26 ST5 (F10): every entry is listed and opens its full text. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-rUS")
class LicencesScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val media3 = LicenceEntry("media3", "AndroidX Media3", "Apache-2.0", "Apache License\nVersion 2.0")
    private val manrope = LicenceEntry("manrope", "Manrope font", "SIL Open Font License 1.1", "SIL OPEN FONT LICENSE")

    @Test fun eachEntryOpensItsLicence() {
        val opened = mutableListOf<String>()
        compose.setContent { AudioReaderTheme { LicencesScreen(listOf(media3, manrope), { opened += it.id }, {}) } }
        compose.onNodeWithText("SIL Open Font License 1.1").assertExists()
        compose.onNodeWithText("Manrope font").performClick()
        compose.onNodeWithText("AndroidX Media3").performClick()
        assertEquals(listOf("manrope", "media3"), opened)
    }

    @Test fun detailShowsTheFullText() {
        compose.setContent { AudioReaderTheme { LicenceScreen(media3, {}) } }
        compose.onNodeWithText("AndroidX Media3").assertExists()
        compose.onNodeWithText("Apache License\nVersion 2.0").assertExists()
    }
}
