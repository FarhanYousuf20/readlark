// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.library

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** LB4 Rename (F02: 1 to 120 characters; owner asked for it, 4 Dec 2026). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-rUS")
class RenameDialogTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val saved = mutableListOf<String>()

    private fun show(title: String) =
        compose.setContent { AudioReaderTheme { RenameDialog(title, onSave = { saved += it }, onDismiss = {}) } }

    @Test fun prefilledAndSavesTheTrimmedTitle() {
        show("The Quiet Engine")
        compose.onNodeWithText("The Quiet Engine").performTextInput("  ")
        compose.onNodeWithText("Save").assertIsEnabled().performClick()
        assertEquals(listOf("The Quiet Engine"), saved)
    }

    @Test fun anEmptyTitleCannotBeSaved() {
        show("The Quiet Engine")
        compose.onNodeWithText("The Quiet Engine").performTextClearance()
        compose.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test fun exactly120CharactersSave() {
        show("a".repeat(TITLE_MAX))
        compose.onNodeWithText("Save").assertIsEnabled()
    }

    @Test fun oneOverDisablesSaveAndSaysWhy() {
        show("a".repeat(TITLE_MAX + 1))
        compose.onNodeWithText("Save").assertIsNotEnabled()
        compose.onNodeWithText("Too long by 1 character").assertIsDisplayed()
    }

    @Test fun titleRule() {
        assertFalse(isValidTitle(""))
        assertFalse(isValidTitle("   "))
        assertTrue(isValidTitle("a"))
        assertTrue(isValidTitle(" ${"a".repeat(TITLE_MAX)} "))
        assertFalse(isValidTitle("a".repeat(TITLE_MAX + 1)))
    }
}
