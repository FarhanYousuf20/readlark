// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.activity.ComponentActivity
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

/** P3-05 SH5: every way out of the card is reported; the copy says Readlark, never the working name. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DonationCardTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun supportNoThanksAndCloseEachReport() {
        val log = mutableListOf<String>()
        compose.setContent { AudioReaderTheme { DonationCard({ log += "support" }, { log += "gone" }) } }
        compose.onNodeWithText("Support the project").performClick()
        compose.onNodeWithText("No thanks").performClick()
        compose.onNodeWithContentDescription("Dismiss for good").performClick()
        assertEquals(listOf("support", "gone", "gone"), log)
    }

    @Test fun copyNamesTheAppReadlark() {
        compose.setContent { AudioReaderTheme { DonationCard({}, {}) } }
        compose.onNodeWithText("Readlark is free", substring = true).assertExists()
        compose.onNodeWithText("10 hours of listening").assertExists()
    }
}
