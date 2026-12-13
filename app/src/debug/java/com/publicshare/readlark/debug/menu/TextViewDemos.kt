// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.PlayButtonState
import com.publicshare.readlark.ui.components.SheetAction
import com.publicshare.readlark.ui.components.SheetSurface
import com.publicshare.readlark.ui.components.TEXT_SIZE_DEFAULT
import com.publicshare.readlark.ui.components.TextSizeSlider
import com.publicshare.readlark.ui.screens.reader.ReaderActions
import com.publicshare.readlark.ui.screens.reader.ReaderBlock
import com.publicshare.readlark.ui.screens.reader.ReaderScreen
import com.publicshare.readlark.ui.screens.reader.ReaderSentence
import com.publicshare.readlark.ui.screens.reader.ReaderTextState
import com.publicshare.readlark.ui.screens.reader.ReaderView
import com.publicshare.readlark.ui.screens.reader.TextSizeValue

/** RD2's words, as the mockup shows them: the chapter heading and three paragraphs. */
private val fakeBlocks = listOf(
    ReaderBlock.Heading(ReaderSentence(0, "4. The ridge")),
    ReaderBlock.Paragraph(
        listOf(
            ReaderSentence(1, "By the time the river froze, the town had stopped asking where the sound came from."),
            ReaderSentence(2, "It was simply there, under the wind and the dogs and the church bell."),
        ),
    ),
    ReaderBlock.Paragraph(
        listOf(
            ReaderSentence(3, "Ada climbed the ridge on the third morning of the cold."),
            ReaderSentence(SPOKEN_ID, "The engine did not roar; it hummed, and the hum carried the whole valley."),
            ReaderSentence(5, "She had expected smoke, or a wheel, or a door in the hill."),
        ),
    ),
    ReaderBlock.Paragraph(
        listOf(
            ReaderSentence(6, "She knelt and put her palm to the ground."),
            ReaderSentence(7, "Warm."),
        ),
    ),
)

/** RD2's text, the spoken sentence current, at [textSize]; [scan] puts page 129's divider in. */
internal fun fakeText(textSize: Int = TEXT_SIZE_DEFAULT, pressed: Int? = null, scan: Boolean = false) =
    ReaderTextState(
        blocks = if (scan) fakeBlocks.take(2) + ReaderBlock.ScanDivider(SCAN_PAGE) + fakeBlocks.drop(2) else fakeBlocks,
        current = SPOKEN_ID,
        textSize = textSize,
        pressed = pressed,
    )

/** RD2 Reader, text view: playing (underlined) or paused, any text size, a pressed sentence. */
@Composable
internal fun TextViewDemo(state: PlayButtonState, text: ReaderTextState = fakeText()) {
    ReaderScreen(
        fakeReader(fakePlayer(state)).copy(view = ReaderView.Text, text = text),
        ReaderActions(),
        readerGround(),
    )
}

/** RD2, a scan-only book: the text view is the E-IMP-04 empty state. */
@Composable
internal fun ScanOnlyTextDemo() {
    TextViewDemo(PlayButtonState.Play, ReaderTextState(emptyList(), scanOnly = true))
}

/** RD2 Text size sheet at [size] over the text at that size (its live preview). */
@Composable
internal fun TextSizeDemo(size: Int) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.clearAndSetSemantics {}) { TextViewDemo(PlayButtonState.Pause, fakeText(size)) }
        Box(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim),
            contentAlignment = Alignment.BottomCenter,
        ) {
            SheetSurface(
                stringResource(R.string.text_size_title),
                stringResource(R.string.action_done),
                {},
                trailing = { TextSizeValue(size) },
                secondary = SheetAction(stringResource(R.string.text_size_reset, TEXT_SIZE_DEFAULT)) {},
                closeIsPrimary = true,
            ) {
                TextSizeSlider(size, {})
            }
        }
    }
}

internal const val SPOKEN_ID = 4
internal const val PRESSED_ID = 6
internal const val TEXT_SIZE_SHEET = 24 // RD2-textsize: 24 sp
private const val SCAN_PAGE = 129
