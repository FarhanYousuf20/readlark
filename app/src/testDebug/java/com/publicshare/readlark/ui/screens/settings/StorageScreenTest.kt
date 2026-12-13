// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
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

/** P3-23 ST2 (F09): honest numbers, one decimal under 10 MB, and each row's action. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-rUS")
class StorageScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val log = mutableListOf<String>()
    private val actions = StorageActions(
        onRemoveVoice = { log += "remove" },
        onDownloadVoice = { log += "download" },
        onClearCache = { log += "clear" },
    )
    private val state = StorageUiState(voiceMb = 351.0, cacheMb = 212.0, booksMb = 15.0, books = 4, freeGb = 9.4)

    private fun show(s: StorageUiState) = compose.setContent { AudioReaderTheme { StorageScreen(s, actions) } }

    @Test fun totalsAndRowsUseTheAppsName() {
        show(state)
        compose.onNodeWithText("Readlark uses").assertExists()
        compose.onNodeWithText("578 MB").assertExists()
        compose.onNodeWithText("9.4 GB free on this phone").assertExists()
        compose.onNodeWithText("212 MB · audio made ahead, rebuilt when needed").assertExists()
        compose.onNodeWithText("15 MB · 4 documents").assertExists()
        compose.onNodeWithText("Audio Reader", substring = true).assertDoesNotExist()
    }

    @Test fun removeAndClearSendTheirEvents() {
        show(state)
        compose.onNodeWithText("Remove").performClick()
        compose.onNodeWithText("Clear").performClick()
        assertEquals(listOf("remove", "clear"), log)
    }

    @Test fun nothingToClearDisablesClear() {
        show(state.copy(cacheMb = 0.0))
        compose.onNodeWithText("0 MB · audio made ahead, rebuilt when needed").assertExists()
        compose.onNodeWithText("Clear").assertIsNotEnabled()
    }

    @Test fun clearingDisablesClear() {
        show(state.copy(clearing = true))
        compose.onNodeWithText("Clear").assertIsNotEnabled()
        compose.onNodeWithText("Remove").assertIsEnabled()
    }

    @Test fun removedVoiceOffersDownloadAndSmallSizesKeepADecimal() {
        show(state.copy(voiceMb = null, booksMb = 4.2, books = 1))
        compose.onNodeWithText("Not installed").assertExists()
        compose.onNodeWithText("4.2 MB · 1 document").assertExists()
        compose.onNodeWithText("Download").performClick()
        assertEquals(listOf("download"), log)
    }
}
