// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.shared

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assert
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** P3-01 SH1: what the pictures can't show, the 150 ms rule and what TalkBack hears. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LoadingScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val rows = "Loading your library"

    @Test fun rowsAppearOnlyAfter150ms() { // SH1 "Shown only after 150 ms, to avoid a flash"
        compose.mainClock.autoAdvance = false
        compose.setContent { AudioReaderTheme { DelayedLoadingScreen(LibraryLoading) } }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Library").assert(isHeading()) // the title shows at once
        compose.onAllNodesWithContentDescription(rows).assertCountEquals(0)
        compose.mainClock.advanceTimeBy(SKELETON_DELAY_MS - 20)
        compose.onAllNodesWithContentDescription(rows).assertCountEquals(0)
        compose.mainClock.advanceTimeBy(40)
        compose.onNodeWithContentDescription(rows).assertExists()
    }

    @Test fun talkBackHearsTheTitleAndOneLabelNotEachBlock() {
        compose.setContent { AudioReaderTheme { LoadingScreen(LibraryLoading) } }
        compose.onNodeWithText("Library").assert(isHeading())
        val label = compose.onNodeWithContentDescription(rows)
        // The skeleton blocks are inside one cleared node: no children reach TalkBack.
        assertEquals(0, label.fetchSemanticsNode().children.size)
        compose.onAllNodes(hasContentDescription(rows)).assertCountEquals(1)
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).assertCountEquals(1)
    }

    @Test fun f02ShowsThreeRows() = assertEquals(3, SKELETON_ROWS)
}
