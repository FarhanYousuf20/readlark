// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.testing

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class FakeClockTest {
    @Test fun advanceMovesBothClocks() {
        val clock = FakeClock()
        val mark = clock.markNow()
        clock.advance(90.seconds)
        assertEquals(90.seconds, mark.elapsedNow())
        assertEquals(Instant.parse("2026-12-04T09:01:30Z"), clock.instant())
    }

    @Test fun changingTheWallClockOrZoneLeavesElapsedTimeAlone() {
        // The shape of F08-AT04: a 30 min timer must not care about clock or time-zone changes.
        val clock = FakeClock()
        val started = clock.markNow()
        clock.advance(10.minutes)
        clock.setWallTime(Instant.parse("2030-01-01T00:00:00Z"))
        clock.setZone(ZoneId.of("Asia/Kolkata"))
        clock.advance(5.minutes)
        assertEquals(15.minutes, started.elapsedNow())
        assertEquals(15.minutes, clock.elapsed)
        assertEquals(ZoneId.of("Asia/Kolkata"), clock.zone)
        assertEquals(Instant.parse("2030-01-01T00:05:00Z"), clock.instant())
    }

    @Test fun aZoneViewFollowsTheClock() {
        val clock = FakeClock()
        val tokyo = clock.withZone(ZoneId.of("Asia/Tokyo"))
        clock.advance(1.minutes)
        assertEquals(clock.instant(), tokyo.instant())
        assertEquals(ZoneId.of("Asia/Tokyo"), tokyo.zone)
    }
}
