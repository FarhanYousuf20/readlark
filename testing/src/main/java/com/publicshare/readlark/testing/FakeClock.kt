// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.testing

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.time.Duration
import kotlin.time.TestTimeSource
import kotlin.time.TimeSource
import kotlin.time.toJavaDuration

/**
 * Two clocks in one, as on Android (A3: store UTC epoch ms; the sleep timer uses elapsedRealtime):
 * - wall time, as a [java.time.Clock] (with a zone), which the user can change;
 * - monotonic time, as a [TimeSource] (the app's elapsedRealtime), which only [advance] moves.
 *
 * [advance] moves both. [setWallTime] and [setZone] move only the wall clock, so a test can show
 * that a clock or time-zone change does not touch a timer (F08-AT04).
 */
class FakeClock(
    start: Instant = Instant.parse("2026-12-04T09:00:00Z"),
    private var zone: ZoneId = ZoneOffset.UTC,
    private val monotonic: TestTimeSource = TestTimeSource(),
) : Clock(), TimeSource.WithComparableMarks by monotonic {
    @Volatile private var wall: Instant = start

    /** Monotonic time since this clock was made. */
    var elapsed: Duration = Duration.ZERO
        private set

    fun advance(by: Duration) {
        require(!by.isNegative()) { "monotonic time never goes back" }
        monotonic += by
        elapsed += by
        wall = wall.plus(by.toJavaDuration())
    }

    /** The user changed the phone's clock: wall time jumps, monotonic time does not. */
    fun setWallTime(instant: Instant) {
        wall = instant
    }

    /** The user changed the time zone. */
    fun setZone(zoneId: ZoneId) {
        zone = zoneId
    }

    override fun instant(): Instant = wall

    override fun getZone(): ZoneId = zone

    /** A view in another zone that follows this clock. */
    override fun withZone(zone: ZoneId): Clock = object : Clock() {
        override fun instant(): Instant = this@FakeClock.instant()

        override fun getZone(): ZoneId = zone

        override fun withZone(zone: ZoneId): Clock = this@FakeClock.withZone(zone)
    }
}
