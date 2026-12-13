// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import com.publicshare.readlark.segments.SegmentKey
import com.publicshare.readlark.text.PauseAfter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** U13 (I4): the reported position only moves backwards on a user seek. */
class ChapterTimelineTest {
    private class Book(val units: BookUnits, val trueUs: LongArray)

    /**
     * About 30 minutes in one chapter: 400 units of 3 to 6 s. Each unit's phoneme estimate is off by
     * 20 % one way or the other, in runs, so the learned rate never matches any single unit.
     */
    private fun book(seed: Int): Book {
        val random = Random(seed)
        val count = 400
        val trueUs = LongArray(count) { 3_000_000L + random.nextLong(3_000_000L) }
        val list = List(count) { i ->
            val factor = if ((i / 25) % 2 == 0) 0.8 else 1.2
            val speechUs = trueUs[i] - Pacing.SENTENCE_PAUSE_MS * 1_000L
            val phonemes = (speechUs / LengthEstimator.US_PER_PHONEME * factor).toInt()
            PlayUnit("u$i", PauseAfter.SENTENCE, phonemes, SegmentKey("k$i"), i / 40, i % 40, i / 5)
        }
        // One chapter: pages 0..9 are part 0, and every unit's page is under 10.
        return Book(BookUnits(0, 0).also { it.append(0, list) }, trueUs)
    }

    @Test fun positionNeverGoesBackExceptOnASeek() {
        repeat(SEEDS) { seed ->
            val b = book(seed)
            val made = BooleanArray(b.trueUs.size)
            var clock = 0L
            val timeline = ChapterTimeline(b.units, { i -> if (made[i]) b.trueUs[i] else null }) { clock }
            val random = Random(seed + 1)
            var unit = 0
            var inUnit = 0L
            var last = -1L
            var seeks = 0
            timeline.moveTo(0, bySeek = true)
            while (unit < b.trueUs.size) {
                // The voice keeps a few units ahead at 2x (R > C), so some made, some not.
                (unit until minOf(b.trueUs.size, unit + 3)).forEach { made[it] = true }
                val reported = timeline.positionUs(inUnit)
                assertTrue("seed $seed: went back at unit $unit ($last -> $reported)", reported >= last)
                assertTrue("never past the duration", reported <= timeline.durationUs())
                last = reported
                inUnit += STEP_US
                clock += STEP_US / 2_000 // 2x: wall time is half the content time
                if (inUnit >= b.trueUs[unit]) {
                    inUnit = 0
                    unit++
                    if (unit < b.trueUs.size) timeline.moveTo(unit, bySeek = false)
                }
                if (random.nextInt(400) == 0 && unit + 30 < b.trueUs.size) {
                    unit += 10 + random.nextInt(20) // a forward seek into audio not made yet
                    inUnit = 0
                    seeks++
                    timeline.moveTo(unit, bySeek = true)
                    last = timeline.positionUs(0) // a user seek may move it either way
                }
            }
            assertTrue("seed $seed exercised seeks", seeks > 0)
        }
    }

    /**
     * Found on the device (P4-09): at a boundary the player reports a little past the unit's recorded
     * length before moving on. The position must still never step back.
     */
    @Test fun aPlayerRunningPastAUnitsEndNeverStepsBack() {
        val b = book(11)
        val timeline = ChapterTimeline(b.units, { i -> b.trueUs[i] }) { 0L }
        timeline.moveTo(0, bySeek = true)
        var last = -1L
        for (unit in 0 until 40) {
            if (unit > 0) timeline.moveTo(unit, bySeek = false)
            var inUnit = 0L
            while (inUnit <= b.trueUs[unit] + OVERRUN_US) {
                val reported = timeline.positionUs(inUnit)
                assertTrue("unit $unit at $inUnit: $last -> $reported", reported >= last)
                last = reported
                inUnit += STEP_US / 5
            }
        }
    }

    @Test fun aChapterIsAbout30MinutesAndTheDurationSettlesNearTheTruth() {
        val b = book(7)
        val timeline = ChapterTimeline(b.units, { i -> b.trueUs[i] }) { 0L }
        val total = b.trueUs.sum()
        assertTrue("about 30 min", total in 1_500_000_000L..2_100_000_000L)
        timeline.moveTo(0, bySeek = true)
        assertEquals(total, timeline.durationUs())
    }

    @Test fun durationChangesArePublishedAtMostEvery10sAndOnlyOver2Percent() {
        val b = book(3)
        val made = BooleanArray(b.trueUs.size)
        var clock = 0L
        val timeline = ChapterTimeline(b.units, { i -> if (made[i]) b.trueUs[i] else null }) { clock }
        timeline.moveTo(0, bySeek = true)
        val first = timeline.durationUs()
        (0 until 200).forEach { made[it] = true } // estimates replaced by real lengths
        clock += 5_000
        assertEquals("not yet 10 s", first, timeline.durationUs())
        clock += 6_000
        val second = timeline.durationUs()
        val settled = second != first || kotlin.math.abs(second - first) <= first * 0.02
        assertTrue("published once due and changed enough", settled)
    }

    @Test fun seeksSnapToTheStartOfTheUnitTheyLandIn() {
        val b = book(5)
        val timeline = ChapterTimeline(b.units, { i -> b.trueUs[i] }) { 0L }
        timeline.moveTo(10, bySeek = true)
        val start10 = timeline.positionUs(0)
        val cases = listOf(
            start10 to 10, // exactly at a start
            start10 + b.trueUs[10] - 1 to 10, // the last microsecond of a unit
            start10 + b.trueUs[10] to 11, // the next unit's first
            -5_000_000L to 0, // before the first chapter's start: its first unit
            Long.MAX_VALUE / 4 to b.trueUs.size, // past the end: the next chapter
        )
        cases.forEach { (position, expected) -> assertEquals("$position", expected, timeline.unitAt(0, position)) }
    }

    private companion object {
        const val SEEDS = 20
        const val STEP_US = 250_000L
        const val OVERRUN_US = 180_000L
    }
}
