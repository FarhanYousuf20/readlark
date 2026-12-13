// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.player

import org.junit.Assert.assertEquals
import org.junit.Test

/** PL4: the sleep timer's time left. */
class TimeLeftFormatTest {
    @Test fun minutesAndSeconds() {
        assertEquals("23:41", timeLeft(23 * 60 + 41))
        assertEquals("5:03", timeLeft(5 * 60 + 3))
        assertEquals("0:00", timeLeft(0))
    }

    @Test fun fromAnHourUpShowsHours() {
        assertEquals("1:05:00", timeLeft(65 * 60))
        assertEquals("3:00:00", timeLeft(TIMER_MAX_MINUTES * 60))
    }
}
