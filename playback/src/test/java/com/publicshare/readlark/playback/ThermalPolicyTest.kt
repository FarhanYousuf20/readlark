// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ARCHITECTURE §12 and F04: the thermal ladder, battery saver, and API 28's inferred throttling. */
class ThermalPolicyTest {
    @Test fun theLadder() {
        val rows = listOf(
            DeviceConditions(Heat.NORMAL, charging = true) to Synthesis.CHAPTER,
            DeviceConditions(Heat.NORMAL) to Synthesis.NORMAL,
            DeviceConditions(Heat.NORMAL, charging = true, powerSave = true) to Synthesis.NORMAL,
            DeviceConditions(Heat.MODERATE, charging = true) to Synthesis.NORMAL,
            DeviceConditions(Heat.SEVERE, charging = true) to Synthesis.LOW_WATERMARK_ONLY,
            DeviceConditions(Heat.CRITICAL) to Synthesis.STOP,
            DeviceConditions(Heat.EMERGENCY) to Synthesis.STOP,
        )
        rows.forEach { (c, want) -> assertEquals(c.toString(), want, ThermalPolicy.synthesis(c)) }
        assertTrue(ThermalPolicy.cooling(DeviceConditions(Heat.CRITICAL)))
        assertFalse(ThermalPolicy.cooling(DeviceConditions(Heat.SEVERE)))
        assertFalse("CRITICAL still plays ready audio", ThermalPolicy.holdsReadyAudio(DeviceConditions(Heat.CRITICAL)))
        assertTrue(ThermalPolicy.holdsReadyAudio(DeviceConditions(Heat.EMERGENCY)))
    }

    @Test fun statusesMapToHeat() {
        assertEquals(
            listOf(Heat.NORMAL, Heat.NORMAL, Heat.MODERATE, Heat.SEVERE, Heat.CRITICAL, Heat.EMERGENCY, Heat.EMERGENCY),
            (0..6).map(Heat::fromThermalStatus),
        )
    }

    @Test fun api28InfersSevereFromASustainedSlowRate() {
        var t = 0L
        val guess = ThrottleGuess { t }
        assertFalse("not measured yet", guess.severe(0.5, null))
        assertFalse(guess.severe(0.6, 1.0)) // below 70% starts the clock
        t = 59_000
        assertFalse(guess.severe(0.6, 1.0))
        t = 60_000
        assertTrue("60 s below 70%", guess.severe(0.6, 1.0))
        assertFalse("back above: clears at once", guess.severe(0.8, 1.0))
        t = 200_000
        assertFalse("and the clock restarts", guess.severe(0.6, 1.0))
    }
}
