// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import com.publicshare.readlark.testing.FakeClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** U18 and U19 (F08-AT02, AT03, AT04, AT07): the sleep timer's rules on a fake monotonic clock. */
class SleepTimerTest {
    private val clock = FakeClock()
    private val timer = SleepTimer { clock.elapsed.inWholeMilliseconds }

    @Test fun u18FiresAtTheFirstSentenceEndAtOrAfterTheDeadline() {
        timer.startMinutes(15, listening = true)
        clock.advance(14.minutes + 59.seconds)
        assertFalse("a second early: the sentence goes on", timer.stopsBefore(0))
        clock.advance(1.seconds)
        assertTrue("the deadline: the next boundary stops", timer.stopsBefore(0))
        clock.advance(4.seconds)
        assertTrue("and any boundary after it", timer.stopsBefore(0))
    }

    @Test fun f08At03PausingStopsTheCount() {
        timer.startMinutes(30, listening = true)
        clock.advance(10.minutes)
        timer.listening(false)
        val left = timer.remainingMs
        clock.advance(10.minutes) // paused for 10 min
        assertEquals("same time left while paused", left, timer.remainingMs)
        timer.listening(true)
        clock.advance(1.minutes)
        assertEquals(19 * 60_000L, timer.remainingMs)
    }

    @Test fun f08At04AClockOrZoneChangeDoesNothing() {
        timer.startMinutes(30, listening = true)
        clock.advance(5.minutes)
        val left = timer.remainingMs
        clock.setWallTime(Instant.parse("2031-01-01T00:00:00Z"))
        clock.setZone(ZoneId.of("Pacific/Kiritimati"))
        assertEquals(left, timer.remainingMs)
    }

    @Test fun f08At07ExtendAddsAndCapsAtThreeHours() {
        timer.startMinutes(15, listening = true)
        clock.advance(13.minutes) // 2 min left
        timer.extend(15)
        assertEquals("17 min left", 17 * 60_000L, timer.remainingMs)
        clock.advance(1.minutes)
        assertEquals("and it keeps counting", 16 * 60_000L, timer.remainingMs)
        repeat(20) { timer.extend(15) }
        assertEquals("capped at 3 h", 3.hours.inWholeMilliseconds, timer.remainingMs)
    }

    @Test fun u18TheFadeIsTwoSecondsAndTurningOffClearsIt() {
        assertEquals(2_000L, SleepTimer.FADE_MS)
        timer.startMinutes(15, listening = true)
        clock.advance(20.minutes)
        timer.turnOff()
        assertFalse(timer.stopsBefore(0))
        assertEquals(TimerMode.Off, timer.mode)
    }

    @Test fun u19EndOfChapterStopsAfterTheChaptersLastUnit() {
        timer.startEndOfChapter(2)
        clock.advance(3.hours)
        assertFalse("time does not matter", timer.stopsBefore(2))
        assertTrue("the next sentence is in chapter 3: stop before it", timer.stopsBefore(3))
        assertFalse("never stops for the book's end, which ends anyway (F03)", timer.stopsBefore(null))
        assertFalse("never due while waiting", timer.dueWhileWaiting())
    }

    @Test fun u19ASeekMovesTheTargetChapter() {
        timer.startEndOfChapter(2)
        timer.seekedTo(5)
        assertFalse(timer.stopsBefore(5))
        assertTrue(timer.stopsBefore(6))
    }

    @Test fun dueWhileWaitingOnlyForAnExpiredDuration() {
        timer.startMinutes(15, listening = true)
        assertFalse(timer.dueWhileWaiting())
        clock.advance(15.minutes)
        assertTrue("stops at once when no sentence plays", timer.dueWhileWaiting())
    }
}
