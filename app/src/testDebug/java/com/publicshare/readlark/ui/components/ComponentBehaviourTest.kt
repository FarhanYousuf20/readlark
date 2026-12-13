// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.semantics.SemanticsActions
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * P1-06 (06b, 06c): what the pictures can't show. The whole switch row toggles; the slider's spoken
 * value; the mini player's card and button act separately; transport taps and long presses; seeking.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ComponentBehaviourTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun tappingTheRowTextTogglesTheSwitch() {
        compose.setContent {
            AudioReaderTheme {
                var on by remember { mutableStateOf(false) }
                SwitchRow("Hide title on lock screen", on, { on = it }, supporting = "Shows \"Readlark · Listening\"")
            }
        }
        val row = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState))
        row.assertIsOff()
        compose.onNodeWithText("Shows \"Readlark · Listening\"", useUnmergedTree = true).performClick()
        row.assertIsOn()
    }

    @Test fun sliderSaysLiveUpToTheLimitAndPreparesAheadAbove() {
        var speed by mutableStateOf(1.2f)
        compose.setContent { AudioReaderTheme { SpeedSlider(speed, { speed = it }, liveLimit = 1.4f) } }
        assertEquals("1.2 times, live", stateOf())
        speed = 1.4f
        compose.waitForIdle()
        assertEquals("1.4 times, live", stateOf())
        speed = 1.5f
        compose.waitForIdle()
        assertEquals("1.5 times, prepares ahead", stateOf())
    }

    @Test fun systemVoiceSliderHasNoLiveWording() {
        compose.setContent { AudioReaderTheme { SpeedSlider(2.0f, {}, liveLimit = null) } }
        assertEquals("2.0 times", stateOf())
    }

    @Test fun sliderSnapsToTenthSteps() {
        var got = 0f
        compose.setContent { AudioReaderTheme { SpeedSlider(1.0f, { got = it }, liveLimit = 1.4f) } }
        compose.onNodeWithContentDescription("Speed")
            .performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(1.234f)) }
        assertEquals(1.2f, got, 0.0001f)
    }

    @Test fun cancelImportNamesTheBook() {
        // Owner, 4 Dec 2026: with two imports running, TalkBack must say which one it cancels.
        var cancelled = ""
        compose.setContent {
            AudioReaderTheme {
                androidx.compose.foundation.layout.Column {
                    BookRow(
                        "Field Notes on Rivers", "Copying file…", BookCover.Letter('F', 0),
                        BookRowStatus.Importing(null) { cancelled = "rivers" }, {}, {},
                    )
                    BookRow(
                        "The Quiet Engine", "Reading pages… 24 of 312", BookCover.Letter('Q', 1),
                        BookRowStatus.Importing(0.08f) { cancelled = "engine" }, {}, {},
                    )
                }
            }
        }
        compose.onNodeWithContentDescription("Cancel import of The Quiet Engine").performClick()
        assertEquals("engine", cancelled)
        compose.onNodeWithContentDescription("Cancel import of Field Notes on Rivers").assertHasClickAction()
    }

    @Test fun presetPillsAreOneChoiceAndActionsArePlainButtons() {
        var speed by mutableStateOf("1.2")
        var extended = 0
        compose.setContent {
            AudioReaderTheme {
                androidx.compose.foundation.layout.Column {
                    PresetRow("Quick speeds") {
                        listOf("1.0", "1.2").forEach { v -> PresetPill(v, { speed = v }, selected = v == speed) }
                    }
                    PresetPill("+ 5 min", { extended += 5 })
                }
            }
        }
        compose.onNodeWithText("1.2").assertIsSelected()
        val radio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        compose.onNodeWithText("1.0").assertIsNotSelected().assert(radio)
        compose.onNodeWithText("1.0").performClick()
        compose.onNodeWithText("1.0").assertIsSelected()
        compose.onNodeWithText("1.2").assertIsNotSelected()
        compose.onNodeWithText("+ 5 min").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
            .performClick()
        assertEquals(5, extended)
    }

    @Test fun miniPlayerCardOpensAndButtonPlaysSeparately() {
        val log = mutableListOf<String>()
        compose.setContent {
            AudioReaderTheme {
                MiniPlayer(
                    "The Quiet Engine", "Page 128 · 2 h 10 min left", BookCover.Letter('Q', 0), 0.41f,
                    PlayButtonState.Play, onOpen = { log += "open" }, onPlayPause = { log += "play" },
                )
            }
        }
        compose.onNodeWithText("The Quiet Engine", useUnmergedTree = true).performClick()
        compose.onNodeWithContentDescription("Play").performClick()
        assertEquals(listOf("open", "play"), log)
    }

    @Test fun previousAndNextMoveBySentenceAndByParagraphOnLongPress() {
        val log = mutableListOf<String>()
        val actions = PlayerActions(
            onPlayPause = { log += "playPause" },
            onPreviousSentence = { log += "prevSentence" },
            onNextSentence = { log += "nextSentence" },
            onPreviousParagraph = { log += "prevParagraph" },
            onNextParagraph = { log += "nextParagraph" },
            onBack30 = { log += "back30" },
            onForward30 = { log += "forward30" },
            onSeek = { log += "seek" },
        )
        compose.setContent {
            AudioReaderTheme {
                PlayerCard(
                    0.4f, "Chapter 4, 12 of 31 minutes", "12:04", "Chapter 4 of 18", "−19:10",
                    PlayButtonState.Pause, actions,
                ) {}
            }
        }
        compose.onNodeWithContentDescription("Previous sentence").performClick()
        compose.onNodeWithContentDescription("Previous sentence").performTouchInput { longClick() }
        compose.onNodeWithContentDescription("Back 30 seconds").performClick()
        compose.onNodeWithContentDescription("Pause").performClick()
        compose.onNodeWithContentDescription("Forward 30 seconds").performClick()
        compose.onNodeWithContentDescription("Next sentence").performClick()
        compose.onNodeWithContentDescription("Next sentence").performTouchInput { longClick() }
        assertEquals(
            listOf(
                "prevSentence", "prevParagraph", "back30", "playPause", "forward30", "nextSentence", "nextParagraph",
            ),
            log,
        )
    }

    @Test fun scrubberReadsTheChapterPositionAndSeeksOnRelease() {
        var sought: Float? = null
        compose.setContent {
            AudioReaderTheme {
                PlayerCard(
                    0.4f, "Chapter 4, 12 of 31 minutes", "12:04", "Chapter 4 of 18", "−19:10",
                    PlayButtonState.Pause, NoActions.copyWithSeek { sought = it },
                ) {}
            }
        }
        val scrubber = compose.onNodeWithContentDescription("Position in chapter")
        val spoken = scrubber.fetchSemanticsNode().config[SemanticsProperties.StateDescription]
        assertEquals("Chapter 4, 12 of 31 minutes", spoken)
        scrubber.performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(0.75f)) }
        assertEquals(0.75f, sought!!, 0.0001f)
    }

    @Test fun chipCanBeActivatedByTalkBack() {
        var taps = 0
        compose.setContent { AudioReaderTheme { ValueChip("1.2x", "Speed 1.2 times. Change speed", { taps++ }) } }
        compose.onNodeWithContentDescription("Speed 1.2 times. Change speed")
            .assertHasClickAction()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(1, taps)
    }

    private fun stateOf(): String =
        compose.onNodeWithContentDescription("Speed").fetchSemanticsNode().config[SemanticsProperties.StateDescription]
}

private fun PlayerActions.copyWithSeek(onSeek: (Float) -> Unit) = PlayerActions(
    onPlayPause, onPreviousSentence, onNextSentence, onPreviousParagraph, onNextParagraph,
    onBack30, onForward30, onSeek,
)
