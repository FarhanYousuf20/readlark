// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.reader

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import com.publicshare.readlark.ui.components.SheetAction
import com.publicshare.readlark.ui.components.SheetSurface
import com.publicshare.readlark.ui.components.TextSizeSlider
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** P3-12 RD2 (F07): tap to read, Read from here and Copy, the scan states, the text size sheet. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReaderTextViewTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val text = ReaderTextState(
        listOf(
            ReaderBlock.Heading(ReaderSentence(0, "4. The ridge")),
            ReaderBlock.Paragraph(listOf(ReaderSentence(1, "Ada climbed the ridge."), ReaderSentence(2, "It hummed."))),
            ReaderBlock.ScanDivider(129),
        ),
        current = 2,
    )

    private fun show(state: ReaderTextState, onSentence: (Int) -> Unit = {}, onCopy: (String) -> Unit = {}) =
        compose.setContent { AudioReaderTheme { ReaderTextView(state, true, onSentence, onCopy) } }

    @Test fun tapOnASentenceAsksToReadFromIt() {
        val taps = mutableListOf<Int>()
        show(text, onSentence = { taps += it })
        compose.onNodeWithText("Ada climbed", substring = true).performTouchInput { click(Offset(4f, centerY)) }
        assertEquals(listOf(1), taps)
    }

    @Test fun paragraphOffersReadFromHereAndCopyToTalkBack() {
        val taps = mutableListOf<Int>()
        val copies = mutableListOf<String>()
        show(text, onSentence = { taps += it }, onCopy = { copies += it })
        val node = compose.onNodeWithText("Ada climbed", substring = true).fetchSemanticsNode()
        val actions = node.config[SemanticsActions.CustomActions].associateBy { it.label }
        compose.runOnIdle {
            actions.getValue("Read from here").action()
            actions.getValue("Copy").action()
        }
        assertEquals(listOf(1), taps)
        assertEquals(listOf("Ada climbed the ridge. It hummed."), copies)
    }

    @Test fun headingIsAHeadingAndScanPageHasItsDivider() {
        show(text)
        compose.onNodeWithText("4. The ridge").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        compose.onNodeWithText("Page 129 is a scan").assertExists()
    }

    @Test fun scanOnlyBookShowsTheCatalogueWords() {
        show(ReaderTextState(emptyList(), scanOnly = true))
        compose.onNodeWithText("This PDF has no text we can read. It looks like a scan.").assertExists()
    }

    @Test fun textSizeSheetStepsResetsAndCloses() {
        val log = mutableListOf<String>()
        compose.setContent {
            AudioReaderTheme {
                SheetSurface(
                    "Text size",
                    "Done",
                    { log += "done" },
                    secondary = SheetAction("Reset to 18") { log += "reset" },
                    closeIsPrimary = true,
                ) { TextSizeSlider(24, { log += "size:$it" }) }
            }
        }
        compose.onNodeWithContentDescription("Text size")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "24 sp"))
            .performSemanticsAction(SemanticsActions.SetProgress) { it(27f) }
        compose.onNodeWithText("Reset to 18").performClick()
        compose.onNodeWithText("Done").performClick()
        assertEquals(listOf("size:28", "reset", "done"), log)
    }
}
