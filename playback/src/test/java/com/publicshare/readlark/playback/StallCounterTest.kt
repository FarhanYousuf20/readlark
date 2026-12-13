// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import org.junit.Assert.assertEquals
import org.junit.Test

/** U20: 3 stalls in 10 minutes raise the one-tap offer once; nothing here ever switches the voice. */
class StallCounterTest {
    private var clock = 0L
    private val counter = StallCounter { clock }

    /** (minutes from the start, stall length in ms) → whether the offer shows. */
    private fun run(vararg stalls: Pair<Double, Long>): List<Boolean> = stalls.map { (minutes, ms) ->
        clock = (minutes * 60_000).toLong()
        counter.stalled(ms)
    }

    @Test fun table() {
        assertEquals(listOf(false, false, true), run(0.0 to 2_000, 4.0 to 2_000, 9.5 to 2_000))
        assertEquals("once, until answered", listOf(false, false), run(10.0 to 2_000, 11.0 to 2_000))
        counter.answered()
        assertEquals(listOf(false, false, true), run(12.0 to 2_000, 13.0 to 2_000, 14.0 to 2_000))
    }

    @Test fun spreadOverMoreThan10MinutesIsNotEnough() {
        assertEquals(listOf(false, false, false, false), run(0.0 to 2_000, 6.0 to 2_000, 10.5 to 2_000, 16.5 to 2_000))
    }

    @Test fun waitsUnder1sAreNotStalls() {
        assertEquals(listOf(false, false, false, false), run(0.0 to 900, 1.0 to 999, 2.0 to 2_000, 3.0 to 500))
    }
}
