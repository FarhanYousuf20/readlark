// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.shared

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** P3-02 SH2: the one line, the heading, and a Back button TalkBack can name and reach. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EmptyScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun diagnosticsSaysItsOneLineUnderAHeading() {
        compose.setContent { AudioReaderTheme { EmptyScreen(DiagnosticsEmpty, onBack = {}) } }
        compose.onNodeWithText("Diagnostics").assert(isHeading())
        compose.onNodeWithText("Nothing logged in the last 7 days.").assertExists() // F10 ST3 copy
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).assertCountEquals(1)
    }

    @Test fun backIsLabelledFullSizeAndCallsBack() {
        var backs = 0
        compose.setContent { AudioReaderTheme { EmptyScreen(DiagnosticsEmpty, onBack = { backs++ }) } }
        val back = compose.onNodeWithContentDescription("Back")
        // The drawn button is 40 dp; the touch area must still be 48 x 48 (CLAUDE.md).
        val touch = back.fetchSemanticsNode().touchBoundsInRoot
        val min = with(compose.density) { 48.dp.toPx() }
        assertTrue("touch ${touch.width} x ${touch.height} px", touch.width >= min && touch.height >= min)
        back.performClick()
        assertEquals(1, backs)
    }
}
