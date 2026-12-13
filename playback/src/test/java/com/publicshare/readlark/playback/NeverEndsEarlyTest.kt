// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import com.publicshare.readlark.segments.SegmentState
import com.publicshare.readlark.testing.FakeSegmentStore
import com.publicshare.readlark.testing.FakeSynthesizer
import com.publicshare.readlark.text.PauseAfter
import com.publicshare.readlark.text.SpeechUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.time.Duration.Companion.milliseconds

/**
 * U14 (I1), the scheduler half: a listener plays the document unit by unit, as the waiting
 * playlist does, at C = 1x or 2x while the fake voice runs at R = 0.6, 1.0 or 3.0, or drops from
 * 3.0 to 0.6 halfway. Every unit is played in order and waiting happens only between units; a
 * scheduler that stopped feeding the playhead fails the time bound instead of hanging. The device
 * test runs the same against a real ExoPlayer and watches for STATE_ENDED.
 */
class NeverEndsEarlyTest {
    @get:Rule val tmp = TemporaryFolder()

    private data class Outcome(val played: List<Int>, val waits: Int)

    private fun play(r: Double, c: Double, dropHalfway: Boolean = false, count: Int = COUNT): Outcome {
        lateinit var outcome: Outcome
        runTest {
            val synth = FakeSynthesizer(realTimeFactor = r, audible = true)
            val store = FakeSegmentStore(tmp.newFolder())
            val units = PlayUnits.of("doc", List(count) { speech(it) }, synth)
            val clock = { testScheduler.currentTime }
            val scheduler = Scheduler("doc", units.asBook(), store, synth, backgroundScope, now = clock)
            scheduler.consumption = c
            scheduler.start()
            scheduler.seek(0)
            val played = mutableListOf<Int>()
            var waits = 0
            var current = 0
            while (current < count) {
                check(testScheduler.currentTime < LIMIT_MS) { "stuck at unit $current" }
                if (dropHalfway && current == count / 2) synth.realTimeFactor = SLOW
                val state = store.state(units[current].key)
                if (state is SegmentState.Ready) {
                    delay((state.durationUs / MICROS_PER_MS / c).toLong().milliseconds)
                    played += current
                    current++
                    if (current < count) scheduler.advanceTo(current)
                } else {
                    waits++
                    delay(POLL_MS.milliseconds) // BUFFERING at a unit boundary
                }
            }
            outcome = Outcome(played, waits)
        }
        return outcome
    }

    private fun speech(i: Int) =
        SpeechUnit(i, "Sentence $i " + "w".repeat(40 + i % 7 * 9), emptyList(), 0, PauseAfter.SENTENCE, 50)

    private fun check(o: Outcome, count: Int = COUNT) {
        assertEquals("every unit, in order, before the end", (0 until count).toList(), o.played)
    }

    @Test fun slowVoiceAt1x() = check(play(r = 0.6, c = 1.0))

    @Test fun slowVoiceAt2xWaitsButNeverEnds() {
        val o = play(r = 0.6, c = 2.0)
        check(o)
        assertTrue("R < C must wait", o.waits > 0)
    }

    @Test fun evenVoice() = check(play(r = 1.0, c = 1.0))

    @Test fun fastVoiceAt2x() {
        val o = play(r = 3.0, c = 2.0)
        check(o)
        assertEquals("R > C: waits only for the first unit", true, o.waits <= FIRST_UNIT_POLLS)
    }

    @Test fun dropHalfway() {
        val o = play(r = 3.0, c = 2.0, dropHalfway = true)
        check(o)
        assertTrue(o.waits > FIRST_UNIT_POLLS)
    }

    private companion object {
        const val COUNT = 300 // about 23 minutes at 1x: long enough that the buffer fills, idles and refills
        const val SLOW = 0.6
        const val POLL_MS = 10L
        const val MICROS_PER_MS = 1_000.0
        const val LIMIT_MS = 3_600_000L // an hour of virtual time; the slowest case needs about 10 minutes
        const val FIRST_UNIT_POLLS = 200 // up to 2 s before the first unit is ready
    }
}
