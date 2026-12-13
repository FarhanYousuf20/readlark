// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Dp
import com.publicshare.readlark.R
import com.publicshare.readlark.debug.menu.fakeNowPlaying
import com.publicshare.readlark.debug.menu.findScreen
import com.publicshare.readlark.ui.components.PlayButtonState
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import com.publicshare.readlark.debug.menu.FAKE_SHELF
import com.publicshare.readlark.debug.menu.WithFakeModels
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * P2-04 Done when: with a fake playing state (and fake books, P4-04) the mini player shows on the right routes only
 * (the Library: U1, U4, PL1, owner 4 Dec 2026), and the last list row scrolls fully above it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h760dp-xhdpi")
class MiniPlayerHostTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val playing = fakeNowPlaying(PlayButtonState.Pause)
    private fun miniPlayer() = compose.onNodeWithTag(MINI_PLAYER_TAG)

    @Test fun showsOnTheLibraryOnly() {
        var route by mutableStateOf<Route>(Route.Library)
        compose.setContent { AudioReaderTheme { key(route) { FakeHost(route, nowPlaying = playing) } } }
        for (r in AppRoutes.screens) {
            route = r
            compose.waitForIdle()
            val shown = compose.onAllNodes(androidx.compose.ui.test.hasTestTag(MINI_PLAYER_TAG))
                .fetchSemanticsNodes().isNotEmpty()
            assertEquals("mini player on ${r::class.simpleName}", r is Route.Library, shown)
        }
    }

    @Test fun hiddenWhenNoBookIsLoaded() { // F03 "No book": hidden
        compose.setContent { AudioReaderTheme { FakeHost(Route.Library, nowPlaying = null) } }
        miniPlayer().assertDoesNotExist()
    }

    @Test fun theLastRowScrollsFullyAboveIt() { // ACCESSIBILITY.md 2.4.11, focus not hidden
        compose.setContent { AudioReaderTheme { FakeHost(Route.Library, nowPlaying = playing) } }
        val last = "Book $FAKE_SHELF"
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(last))
        val mini = miniPlayer().getBoundsInRoot()
        val row = compose.onNodeWithText(last).getBoundsInRoot()
        val list = compose.onNode(hasScrollAction()).getBoundsInRoot()
        assertTrue("last row ${row.bottom} ends above the card ${mini.top}", row.bottom <= mini.top)
        assertTrue("last row is wholly inside the list", row.top >= list.top && row.bottom <= list.bottom)
        // The list itself ends above the card, so no row (and no focused row) can ever sit under it.
        assertTrue("list ${list.bottom} ends above the card ${mini.top}", list.bottom <= mini.top)
    }

    @Test fun theCardOpensTheReaderAndTheButtonPlaysOrPauses() {
        var taps = 0
        compose.setContent {
            AudioReaderTheme { FakeHost(Route.Library, nowPlaying = playing, onPlayPause = { taps++ }) }
        }
        compose.onNodeWithContentDescription("Pause").performClick()
        assertEquals(1, taps)
        compose.onNodeWithText(playing.title, useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(ROUTE_TITLE_TAG).assert(hasText("Book 01")) // the Reader, headed by its book (P4-08d)
        miniPlayer().assertDoesNotExist()
    }

    @Test fun aSnackbarSitsAboveTheCardNeverOverIt() { // DESIGN_SYSTEM snackbar rule
        compose.setContent {
            AudioReaderTheme {
                val events = flowOf(AppEvent.Snackbar(R.string.error_imp_01))
                FakeHost(Route.Library, events = events, nowPlaying = playing)
            }
        }
        val text = compose.activity.getString(R.string.error_imp_01)
        compose.waitUntil(TIMEOUT_MS) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
        val snack: Dp = compose.onNodeWithText(text).getBoundsInRoot().bottom
        val card: Dp = miniPlayer().getBoundsInRoot().top
        assertTrue("snackbar $snack ends above the card $card", snack <= card)
    }

    @Test fun theDebugMenuReachesEachMiniPlayerState() {
        for (code in listOf("mini-player-play", "mini-player-pause", "mini-player-preparing")) {
            assertTrue(code, findScreen(code)?.content != null)
        }
        compose.setContent { AudioReaderTheme { findScreen("mini-player-play")!!.content!!() } }
        compose.onNodeWithContentDescription("Play").performClick() // the fake toggles
        compose.onNodeWithContentDescription("Pause").assertExists()
    }

    /** The nav host with fake Library and Paste models (P4-04: the Library is built). */
    @androidx.compose.runtime.Composable
    @Suppress("FunctionNaming")
    private fun FakeHost(
        route: Route,
        events: kotlinx.coroutines.flow.Flow<AppEvent> = kotlinx.coroutines.flow.emptyFlow(),
        nowPlaying: com.publicshare.readlark.nowplaying.NowPlaying? = null,
        onPlayPause: () -> Unit = {},
    ) = WithFakeModels { AppNavHost(route, events = events, nowPlaying = nowPlaying, onPlayPause = onPlayPause) }

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}
