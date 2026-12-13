// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.publicshare.readlark.ui.theme.Spacing
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * P1-06 (part 06c): goldens in light, dark and font 2.0 plus the accessibility checks, for the mini
 * player (PL1: paused, playing, preparing, finished) and the player card (RD1 playing, PL2 end of
 * book). One mini player per sheet, as a screen shows one. Copy is sample data from the mockups.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w400dp-h2000dp-xhdpi")
class ComponentScreenshot06cTest(private val variant: ShotVariant) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun miniPlayerPaused() = compose.shoot("mini-player-paused", variant, Spacing.space3) {
        Mini("Page 128 · 2 h 10 min left", PlayButtonState.Play)
    }

    @Test fun miniPlayerPlaying() = compose.shoot("mini-player-playing", variant, Spacing.space3) {
        Mini("Page 128 · 2 h 10 min left", PlayButtonState.Pause)
    }

    @Test fun miniPlayerPreparing() = compose.shoot("mini-player-preparing", variant, Spacing.space3) {
        Mini("Preparing audio, about 8 s", PlayButtonState.Preparing)
    }

    @Test fun miniPlayerFinished() = compose.shoot("mini-player-finished", variant, Spacing.space3) {
        Mini("Finished · tap to play again", PlayButtonState.Play)
    }

    @Test fun playerCardPlaying() = compose.shoot("player-card-playing", variant, Spacing.space3) {
        Card(0.39f, "Chapter 4, 12 of 31 minutes", "12:04", "Chapter 4 of 18", "−19:10", PlayButtonState.Pause)
    }

    @Test fun playerCardEndOfBook() = compose.shoot("player-card-end", variant, Spacing.space3) {
        Card(1f, "Chapter 18, 10 of 10 minutes", "9:52", "Chapter 18 of 18", "0:00", PlayButtonState.Replay)
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun variants(): List<Array<Any>> = ShotVariant.entries.map { arrayOf(it) }
    }
}

@Composable
private fun Mini(meta: String, state: PlayButtonState) =
    MiniPlayer("The Quiet Engine", meta, BookCover.Letter('Q', 0), 0.41f, state, {}, {})

@Suppress("LongParameterList")
@Composable
private fun Card(
    position: Float,
    spoken: String,
    elapsed: String,
    chapter: String,
    remaining: String,
    state: PlayButtonState,
) =
    PlayerCard(position, spoken, elapsed, chapter, remaining, state, NoActions) {
        ValueChip("1.2x", "Speed 1.2 times. Change speed", {}, onDeep = true)
        ValueChip("Natural", "Voice: Natural. Change voice", {}, icon = AppIcon.GraphicEq, onDeep = true)
        ValueChip(
            "30:00", "Sleep timer, 30 minutes left", {},
            icon = AppIcon.Bedtime, onDeep = true, tabularDigits = true,
        )
        ValueChip("", "Chapters", {}, icon = AppIcon.FormatListBulleted, onDeep = true)
    }

internal val NoActions = PlayerActions({}, {}, {}, {}, {}, {}, {}, {})
