// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.library

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.publicshare.readlark.ui.components.DialogCard
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** P3-09 LB4 (three actions only, F02) and P3-10 LB5 (removing ignores a second tap, F02 edge case). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BookActionsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun threeActionsEachReport() {
        val log = mutableListOf<String>()
        compose.setContent {
            AudioReaderTheme {
                Column {
                    BookActionsContent(
                        BookActionsEvents(
                            onRename = { log += "rename" },
                            onDetails = { log += "details" },
                            onRemove = { log += "remove" },
                        ),
                    )
                }
            }
        }
        compose.onNodeWithText("Rename").performClick()
        compose.onNodeWithText("Details").performClick()
        compose.onNodeWithText("Remove from library").performClick()
        assertEquals(listOf("rename", "details", "remove"), log)
    }

    @Test fun removingIgnoresASecondTap() {
        val log = mutableListOf<String>()
        compose.setContent {
            AudioReaderTheme {
                DialogCard(
                    title = "Remove?",
                    message = "Message",
                    confirmLabel = "Remove",
                    onConfirm = { log += "remove" },
                    onDismiss = {},
                    destructive = true,
                    busy = true,
                )
            }
        }
        compose.onNodeWithText("Remove").assertIsNotEnabled().performClick()
        assertEquals(emptyList<String>(), log)
    }
}
