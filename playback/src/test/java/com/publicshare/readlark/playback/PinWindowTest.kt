// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import org.junit.Assert.assertEquals
import org.junit.Test

/** §8.4 / F09 (I3): the playing book's next 90 s and last 60 s are pinned. */
class PinWindowTest {
    private val tenSeconds = { _: Int -> 10_000_000L }

    @Test fun ninetySecondsAheadAndSixtyBehind() {
        val (ahead, behind) = PinWindow.of(playhead = 20, size = 100, durationUs = tenSeconds)
        assertEquals("the current unit and the 8 after it start within 90 s", (20..28).toList(), ahead)
        assertEquals("six 10 s units behind", (19 downTo 14).toList(), behind)
    }

    @Test fun aGapEndsTheRun() {
        val ready = { i: Int -> if (i == 23 || i == 17) null else 10_000_000L }
        val (ahead, behind) = PinWindow.of(playhead = 20, size = 100, durationUs = ready)
        assertEquals(listOf(20, 21, 22), ahead)
        assertEquals(listOf(19, 18), behind)
    }

    @Test fun theBooksEdges() {
        val (ahead, behind) = PinWindow.of(playhead = 0, size = 3, durationUs = tenSeconds)
        assertEquals(listOf(0, 1, 2), ahead)
        assertEquals(emptyList<Int>(), behind)
        assertEquals("nothing ready, nothing pinned", emptyList<Int>(), PinWindow.of(5, 10) { null }.first)
    }
}
