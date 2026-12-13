// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Owner, 9 Dec 2026: a voice slower than real time waits once, then plays 5 minutes with no gap. */
class PreRollTest {
    private val book = 3_600.0 // an hour left: the stretch is the limit

    @Test fun aVoiceThatKeepsUpNeverHolds() {
        val p = PreRoll()
        assertFalse(p.holds(false, 0.0, p.target(1.4, 1.0, book)))
        assertNull(p.waitS(0.0, 1.4, 1.0, book))
    }

    @Test fun aSlowVoiceHoldsUntilFiveMinutesCanPlayWithNoGap() {
        val p = PreRoll()
        assertEquals("B = 300 x (1 - 0.57)", 129.0, p.target(0.57, 1.0, book), 1e-9)
        assertTrue("Play with too little made: waits", p.holds(false, 10.0, p.target(0.57, 1.0, book), playing = false))
        assertTrue(p.holds(true, 128.0, p.target(0.57, 1.0, book)))
        val released = p.holds(true, 130.0, p.target(0.57, 1.0, book))
        assertFalse("then plays straight through", released)
        val inTime = p.holds(true, 40.0, p.target(0.57, 1.0, book))
        assertFalse("a sentence made in time plays", inTime)
        assertTrue("run dry: waits again", p.holds(false, 0.0, p.target(0.57, 1.0, book)))
    }

    @Test fun aSentenceAskedForEarlyWithAudioStillReadyDoesNotHold() {
        // Owner's phone, 12 Dec 2026: the loader asked for a sentence not made yet with 17 s ready
        // before it; holding then stopped playback for 5 to 16 s with audio ready.
        val p = PreRoll()
        val target = p.target(0.92, 1.0, book) // 24 s
        assertFalse("17 s still to play: not dry", p.holds(false, 17.0, target))
        assertFalse("the scheduler makes it meanwhile", p.holds(true, 21.0, target))
        assertTrue("the playhead reaches it missing: dry, wait once", p.holds(false, 0.0, target))
        assertTrue("for the whole stretch", p.holds(true, 12.0, target))
        assertFalse(p.holds(true, 24.5, target))
    }

    @Test fun theWaitIsCappedByWhatIsLeftOfTheBook() {
        val p = PreRoll()
        assertEquals(30.0, p.target(0.57, 1.0, leftS = 30.0), 1e-9)
        assertTrue(p.holds(false, 0.0, p.target(0.57, 1.0, 30.0)))
        assertFalse(p.holds(true, 30.0, p.target(0.57, 1.0, 30.0)))
    }

    @Test fun theCountdownIsWhatIsMissingMadeAtR() {
        val p = PreRoll()
        p.holds(false, 29.0, p.target(0.5, 1.0, book), playing = false) // target 150 s
        assertEquals("121 s missing, made at 0.5", 242.0, p.waitS(29.0, 0.5, 1.0, book)!!, 1e-9)
        assertEquals("at 1.5x it needs more", 0.0, p.target(1.5, 1.0, book), 1e-9)
    }

    @Test fun aWaitEndsWhenTheSchedulerMakesNothingMore() {
        // PB-01: heat, a full store or the end of the book stop synthesis short of the target.
        val p = PreRoll()
        assertTrue(p.holds(false, 20.0, p.target(0.5, 1.0, book), playing = false))
        assertTrue(p.holds(true, 20.0, p.target(0.5, 1.0, book), idle = false))
        assertFalse(p.holds(true, 20.0, p.target(0.5, 1.0, book), idle = true))
    }
}
