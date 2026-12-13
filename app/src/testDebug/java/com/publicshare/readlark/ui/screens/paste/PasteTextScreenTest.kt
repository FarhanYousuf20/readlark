// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.paste

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** P3-08 LB3 (F01 paste rules, F01-AT04's limit edge). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-rUS")
class PasteTextScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show(state: PasteUiState, actions: PasteActions = PasteActions()) =
        compose.setContent { AudioReaderTheme { PasteTextScreen(state, actions) } }

    @Test fun emptyShowsHintAndSaveIsDisabled() {
        show(PasteUiState())
        compose.onNodeWithText("Paste or type text to listen to").assertExists()
        compose.onNodeWithText("Save and listen").assertIsNotEnabled()
        compose.onNodeWithText("0 of 500,000 characters").assertIsDisplayed()
    }

    @Test fun exactlyTheLimitSaves() {
        val saved = mutableListOf<Unit>()
        show(PasteUiState(text = "a".repeat(PASTE_LIMIT)), PasteActions(onSave = { saved += Unit }))
        compose.onNodeWithText("500,000 of 500,000 characters").assertExists()
        compose.onNodeWithText("Save and listen").assertIsEnabled().performClick()
        assertEquals(1, saved.size)
    }

    @Test fun oneOverTheLimitDisablesSaveAndSaysWhy() {
        show(PasteUiState(text = "a".repeat(PASTE_LIMIT + 1)))
        compose.onNodeWithText("Save and listen").assertIsNotEnabled()
        compose.onNodeWithText("Too long by 1 character").assertIsDisplayed()
    }

    @Test fun savingDisablesSave() {
        show(PasteUiState(text = "Hello.", saving = true))
        compose.onNodeWithText("Save and listen").assertIsNotEnabled()
    }

    @Test fun typingReportsTextAndBackAsksTheCaller() {
        val log = mutableListOf<String>()
        show(PasteUiState(), PasteActions(onText = { log += "text:$it" }, onBack = { log += "back" }))
        compose.onNodeWithText("Text").performTextInput("Hi")
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(listOf("text:Hi", "back"), log)
    }

    @Test fun discardDialogLeavesOrKeepsEditing() {
        val log = mutableListOf<String>()
        show(
            PasteUiState(text = "Hello.", confirmDiscard = true),
            PasteActions(onDiscard = { log += "discard" }, onKeepEditing = { log += "keep" }),
        )
        compose.onNodeWithText("Discard this text?").assertExists()
        compose.onNodeWithText("Keep editing").performClick()
        compose.onNodeWithText("Discard").performClick()
        assertEquals(listOf("keep", "discard"), log)
    }

    @Test fun defaultTitleIsTheFirstLineTrimmedTo60() {
        assertEquals("Quarterly report", defaultPasteTitle("\n  Quarterly report  \nRevenue rose."))
        assertEquals(PASTE_TITLE_MAX, defaultPasteTitle("x".repeat(80)).length)
        assertEquals("", defaultPasteTitle("   \n "))
    }
}
