// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import org.junit.Assert.assertEquals
import org.junit.Test

/** F10: listening time counts only while audio plays, and no part of a second is lost. */
class ListeningClockTest {
    private var t = 0L
    private val clock = ListeningClock { t }

    @Test fun countsOnlyWhilePlaying() {
        clock.playing(true)
        t += 90_000
        clock.playing(false)
        t += 600_000 // paused ten minutes
        assertEquals(90L, clock.take())
        assertEquals(0L, clock.take())
    }

    @Test fun takeWhilePlayingKeepsCountingAndCarriesTheRest() {
        clock.playing(true)
        t += 1_500
        assertEquals(1L, clock.take())
        t += 1_500
        assertEquals("the half seconds add up", 2L, clock.take())
    }
}
