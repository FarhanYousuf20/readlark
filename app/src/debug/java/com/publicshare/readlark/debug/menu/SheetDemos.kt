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
import com.publicshare.readlark.ui.screens.player.SleepTimerEvents
import com.publicshare.readlark.ui.screens.player.SleepTimerPresets
import com.publicshare.readlark.ui.screens.player.SleepTimerState
import com.publicshare.readlark.ui.screens.player.SpeedContent
import com.publicshare.readlark.ui.screens.player.TimeLeft
import com.publicshare.readlark.ui.screens.player.sleepTimerCaption
import com.publicshare.readlark.ui.screens.player.SpeedSheetState
import com.publicshare.readlark.ui.screens.player.SpeedValue

/** A player sheet as the app draws it: the Reader, playing, under the scrim, the sheet at the bottom. */
@Composable
internal fun OverReader(sheet: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.clearAndSetSemantics {}) { ReaderDemo(PlayButtonState.Pause) }
        Box(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim),
            contentAlignment = Alignment.BottomCenter,
        ) { sheet() }
    }
}

/** PL3 Speed sheet in [state]. */
@Composable
internal fun SpeedDemo(state: SpeedSheetState) {
    OverReader {
        SheetSurface(
            stringResource(R.string.speed_slider_label),
            stringResource(R.string.action_done),
            {},
            trailing = { SpeedValue(state.speed) },
            secondary = SheetAction(stringResource(R.string.action_use_for_all_books)) {},
            closeIsPrimary = true,
        ) { SpeedContent(state) {} }
    }
}

/** PL3-live: 1.2x with the Natural voice, live up to 1.4x on this phone. */
internal val speedLive = SpeedSheetState(speed = 1.2f, liveLimit = LIVE_LIMIT, voice = "Natural")

/** PL3-ahead: 1.8x, above the limit; about 40 s to get ahead (D = 38 s, shown rounded up). */
internal val speedAhead = speedLive.copy(speed = 1.8f, waitSeconds = AHEAD_WAIT)

/** PL3-phonevoice: the phone's voice keeps up at any speed, so no limit is shown (I8). */
internal val speedPhone = speedLive.copy(liveLimit = null, voice = "Phone voice")

/** PL4 Sleep timer sheet in [state]. */
@Composable
internal fun SleepTimerDemo(state: SleepTimerState) {
    val running = state !is SleepTimerState.Off
    val events = SleepTimerEvents({}, {}, {}, {})
    OverReader {
        SheetSurface(
            stringResource(R.string.sleep_timer_title),
            stringResource(if (running) R.string.action_done else R.string.action_close),
            {},
            supporting = sleepTimerCaption(state),
            trailing = (state as? SleepTimerState.Running)?.let { r -> { TimeLeft(r.secondsLeft) } },
            secondary = if (running) SheetAction(stringResource(R.string.action_turn_off)) {} else null,
            closeIsPrimary = running,
        ) { SleepTimerPresets(state, events) }
    }
}

/** PL4-running: 23:41 left of a 30 min timer. */
internal val timerRunning = SleepTimerState.Running(secondsLeft = RUNNING_LEFT, minutes = RUNNING_OF)

private const val RUNNING_LEFT = 23 * 60 + 41
private const val RUNNING_OF = 30
private const val LIVE_LIMIT = 1.4f
private const val AHEAD_WAIT = 38
