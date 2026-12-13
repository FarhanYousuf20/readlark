// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.player

import com.publicshare.readlark.playback.TimerMode
import com.publicshare.readlark.playback.TimerNow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** F08 on screen: the sheet's state, the chip, and the remembered preset. */
class SleepTimerUiTest {
    @Test fun offHighlightsTheLastPreset() {
        assertEquals(SleepTimerState.Off(TimerPreset.Minutes(30)), SleepTimerUi.state(TimerNow(), "30"))
        assertEquals(SleepTimerState.Off(TimerPreset.EndOfChapter), SleepTimerUi.state(TimerNow(), "END_OF_CHAPTER"))
        assertEquals(SleepTimerState.Off(null), SleepTimerUi.state(TimerNow(), null))
    }

    @Test fun runningShowsTheTimeLeftAndChaptersCountFromOne() {
        val running = TimerNow(TimerMode.Duration(30), 29 * 60 + 41)
        assertEquals(SleepTimerState.Running(1781, 30), SleepTimerUi.state(running, null))
        assertEquals("29:41", SleepTimerUi.chipTime(running))
        assertEquals("rounded up", 30, SleepTimerUi.minutesLeft(running))
        assertEquals(SleepTimerState.UntilChapterEnd(4), SleepTimerUi.state(TimerNow(TimerMode.EndOfChapter(3)), null))
        assertNull(SleepTimerUi.chipTime(TimerNow(TimerMode.EndOfChapter(3))))
    }

    @Test fun presetsRoundTripThroughTheSettingsKey() {
        listOf(TimerPreset.Minutes(15), TimerPreset.Minutes(60), TimerPreset.EndOfChapter).forEach {
            assertEquals(it, SleepTimerUi.presetOf(SleepTimerUi.keyOf(it)))
        }
        assertEquals(45, SleepTimerUi.minutesOf(TimerPreset.Minutes(45)))
        assertNull(SleepTimerUi.minutesOf(TimerPreset.EndOfChapter))
    }
}
