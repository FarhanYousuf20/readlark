// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.nowplaying

import org.junit.Assert.assertEquals
import org.junit.Test

/** PL1 edge case: time left rounds to 5 min above 1 h. */
class TimeLeftTest {
    @Test fun aboveAnHourRoundsToTheNearestFiveMinutes() {
        assertEquals(130, shownMinutesLeft(130))
        assertEquals(125, shownMinutesLeft(127))
        assertEquals(130, shownMinutesLeft(128))
        assertEquals(60, shownMinutesLeft(61))
        assertEquals(65, shownMinutesLeft(63))
    }

    @Test fun anHourOrLessIsExact() {
        assertEquals(60, shownMinutesLeft(60))
        assertEquals(59, shownMinutesLeft(59))
        assertEquals(7, shownMinutesLeft(7))
    }

    @Test fun neverShowsZero() {
        assertEquals(1, shownMinutesLeft(0))
    }
}
