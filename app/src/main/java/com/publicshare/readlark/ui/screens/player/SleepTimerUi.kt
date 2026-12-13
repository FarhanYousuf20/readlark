// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.player

import com.publicshare.readlark.data.settings.Settings
import com.publicshare.readlark.playback.TimerMode
import com.publicshare.readlark.playback.TimerNow

/** F08 between the session's timer and the screens (PL4 sheet, the player chip). Pure, for tests. */
object SleepTimerUi {
    /** PL4's state: off with the [lastPreset] key highlighted, or what runs. Chapters are 1-based on screen. */
    fun state(timer: TimerNow, lastPreset: String?): SleepTimerState = when (val mode = timer.mode) {
        TimerMode.Off -> SleepTimerState.Off(lastPreset?.let(::presetOf))
        is TimerMode.Duration -> SleepTimerState.Running(timer.secondsLeft, mode.minutes)
        is TimerMode.EndOfChapter -> SleepTimerState.UntilChapterEnd(mode.chapter + 1)
    }

    /** The key the settings keep for "the last preset used" (F08 Remembered choice). */
    fun keyOf(preset: TimerPreset): String = when (preset) {
        is TimerPreset.Minutes -> preset.minutes.toString()
        TimerPreset.EndOfChapter -> Settings.SLEEP_END_OF_CHAPTER
    }

    fun presetOf(key: String): TimerPreset? = when (key) {
        Settings.SLEEP_END_OF_CHAPTER -> TimerPreset.EndOfChapter
        else -> key.toIntOrNull()?.let(TimerPreset::Minutes)
    }

    /** What the session command takes: minutes, or null for the end of the chapter. */
    fun minutesOf(preset: TimerPreset): Int? = (preset as? TimerPreset.Minutes)?.minutes

    /** The chip's value: "29:41", or null for End of chapter and off (the caller words those). */
    fun chipTime(timer: TimerNow): String? = (timer.mode as? TimerMode.Duration)?.let { timeLeft(timer.secondsLeft) }

    /** Whole minutes left for "Sleep timer, {n} minutes left", rounded up so 0 shows only at the end. */
    fun minutesLeft(timer: TimerNow): Int = (timer.secondsLeft + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE

    private const val SECONDS_PER_MINUTE = 60
}
