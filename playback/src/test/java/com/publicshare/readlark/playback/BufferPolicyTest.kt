// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import org.junit.Assert.assertEquals
import org.junit.Test

/** §5.4 targets; owner, 13 Dec 2026: at most 10 minutes ready, playing or paused, unless charging. */
class BufferPolicyTest {
    private val fiveHours = 5 * 3_600.0

    @Test fun aSlowVoiceOnALongBookKeepsAtMostTenMinutesReady() {
        // R 0.78 over five hours: the deficit alone is about 66 minutes.
        assertEquals(BufferPolicy.MAX_READY_S, BufferPolicy.target(fiveHours, 0.78, 1.0, Synthesis.NORMAL), 0.0)
        assertEquals(600.0, BufferPolicy.MAX_READY_S, 0.0)
    }

    @Test fun aSlowVoiceOnAShortBookAimsForItsDeficit() {
        // Ten minutes left at R 0.78: 600 x 0.22 + 30 = 162 s, under the cap.
        assertEquals(162.0, BufferPolicy.target(600.0, 0.78, 1.0, Synthesis.NORMAL), 1e-9)
    }

    @Test fun aVoiceThatKeepsUpAimsForTheMinimum() {
        assertEquals(BufferPolicy.MIN_TARGET_S, BufferPolicy.target(fiveHours, 1.4, 1.0, Synthesis.NORMAL), 0.0)
    }

    @Test fun chargingAndCoolHasNoLimit() {
        assertEquals(Double.MAX_VALUE, BufferPolicy.target(fiveHours, 0.78, 1.0, Synthesis.CHAPTER), 0.0)
    }

    @Test fun heatStillLowersIt() {
        val severe = BufferPolicy.target(fiveHours, 0.78, 1.0, Synthesis.LOW_WATERMARK_ONLY)
        assertEquals(BufferPolicy.LOW_WATERMARK_S, severe, 0.0)
        assertEquals(0.0, BufferPolicy.target(fiveHours, 0.78, 1.0, Synthesis.STOP), 0.0)
    }

    @Test fun thePreRollAlwaysFitsUnderTheCap() {
        assertEquals(true, BufferPolicy.PRE_ROLL_STRETCH_S <= BufferPolicy.MAX_READY_S)
    }
}
