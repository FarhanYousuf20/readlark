// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.player

import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppBottomSheet
import com.publicshare.readlark.ui.components.ComponentDimens
import com.publicshare.readlark.ui.components.PresetPill
import com.publicshare.readlark.ui.components.SheetAction
import com.publicshare.readlark.ui.theme.Spacing

/** F08 choices: a number of listening minutes, or the end of the current chapter. */
@Immutable
sealed interface TimerPreset {
    data class Minutes(val minutes: Int) : TimerPreset

    data object EndOfChapter : TimerPreset
}

/** PL4: off (with the [last] preset used, highlighted), running for a duration, or to the chapter's end. */
@Immutable
sealed interface SleepTimerState {
    data class Off(val last: TimerPreset? = null) : SleepTimerState

    /** [secondsLeft] of listening time left of a [minutes] timer. */
    data class Running(val secondsLeft: Int, val minutes: Int) : SleepTimerState

    data class UntilChapterEnd(val chapter: Int) : SleepTimerState
}

/** PL4 events. None of them starts playback (I5). */
@Immutable
data class SleepTimerEvents(
    val onPreset: (TimerPreset) -> Unit,
    val onExtend: (Int) -> Unit,
    val onTurnOff: () -> Unit,
    val onDismiss: () -> Unit,
)

/**
 * PL4 Sleep timer (F08). Off: the helper, the presets, Close. Running: the time left in `display`
 * beside the heading, when it stops, +5 and +15 min and End of chapter, then Turn off and Done.
 * Until the chapter ends: when it stops, Turn off and Done.
 */
@Composable
fun SleepTimerSheet(state: SleepTimerState, events: SleepTimerEvents) {
    val running = state !is SleepTimerState.Off
    AppBottomSheet(
        stringResource(R.string.sleep_timer_title),
        stringResource(if (running) R.string.action_done else R.string.action_close),
        events.onDismiss,
        supporting = sleepTimerCaption(state),
        trailing = (state as? SleepTimerState.Running)?.let { r -> { TimeLeft(r.secondsLeft) } },
        secondary = if (running) SheetAction(stringResource(R.string.action_turn_off), events.onTurnOff) else null,
        closeIsPrimary = running,
    ) {
        // The e2e tests' sign that this sheet is open, in every state (End of chapter has no presets).
        Column(Modifier.semantics { testTagsAsResourceId = true }.testTag(SLEEP_TIMER_SHEET_TAG)) {
            SleepTimerPresets(state, events)
        }
    }
}

/** Tag of the sleep timer sheet's content. */
const val SLEEP_TIMER_SHEET_TAG = "sheet-sleep-timer"

/** The helper under the heading for [state]. */
@Composable
fun sleepTimerCaption(state: SleepTimerState): String = when (state) {
    is SleepTimerState.Off -> stringResource(R.string.sleep_timer_helper)
    is SleepTimerState.Running ->
        stringResource(R.string.sleep_timer_running, timeLeft(state.secondsLeft), state.minutes)
    is SleepTimerState.UntilChapterEnd -> stringResource(R.string.sleep_timer_chapter, state.chapter)
}

/** "23:41" at the heading's end, in `display`, tabular. */
@Composable
fun RowScope.TimeLeft(seconds: Int) {
    Text(
        timeLeft(seconds),
        style = MaterialTheme.typography.displaySmall,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.alignByBaseline(),
    )
}

/** The sheet's pills: the presets while off, the extensions and End of chapter while running. */
@Composable
fun SleepTimerPresets(state: SleepTimerState, events: SleepTimerEvents) {
    if (state is SleepTimerState.UntilChapterEnd) return
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space2),
        verticalArrangement = Arrangement.spacedBy(Spacing.space2),
    ) {
        val last = (state as? SleepTimerState.Off)?.last
        if (state is SleepTimerState.Off) {
            TIMER_MINUTES.forEach { m ->
                Pill(stringResource(R.string.timer_preset_minutes, m), last?.let { it == TimerPreset.Minutes(m) }) {
                    events.onPreset(TimerPreset.Minutes(m))
                }
            }
        } else {
            TIMER_EXTENSIONS.forEach { m ->
                Pill(stringResource(R.string.timer_preset_extend, m), null) { events.onExtend(m) }
            }
        }
        Pill(stringResource(R.string.timer_preset_end_of_chapter), last?.let { it == TimerPreset.EndOfChapter }) {
            events.onPreset(TimerPreset.EndOfChapter)
        }
    }
}

@Composable
private fun Pill(label: String, selected: Boolean?, onClick: () -> Unit) {
    PresetPill(label, onClick, selected = selected, minWidth = ComponentDimens.presetMinWidthTimer)
}

/** "23:41"; from an hour up, "1:05:00". */
fun timeLeft(seconds: Int): String {
    val h = seconds / SECONDS_PER_HOUR
    val m = seconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    val s = seconds % SECONDS_PER_MINUTE
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** F08 presets and extensions, in minutes; a timer never runs past 3 hours. */
val TIMER_MINUTES = listOf(15, 30, 45, 60)
val TIMER_EXTENSIONS = listOf(5, 15)
const val TIMER_MAX_MINUTES = 180
private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3600
