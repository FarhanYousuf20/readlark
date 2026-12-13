// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.api

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

/** U22 (I8, F04-AT03) and U24 (§6). */
class TiersTest {
    /** U22: never Live for a speed the measured rate cannot keep up with hot, at every boundary. */
    @Test fun neverLiveWhenTooSlow() {
        val random = Random(22)
        val rates = (1..2_000).map { random.nextDouble(0.1, 6.0) } +
            (Tiers.MIN_TENTHS..Tiers.MAX_TENTHS).flatMap { t -> // exactly on, just under and over each boundary
                listOf(1.0, Tiers.AHEAD_RHO).flatMap { rho ->
                    val r = rho * t / 10.0 / Tiers.HOT_FACTOR
                    listOf(r, Math.nextDown(r), Math.nextUp(r))
                }
            }
        for (r in rates) {
            for (speed in Tiers.MIN_TENTHS..Tiers.MAX_TENTHS) {
                val keepsUpHot = Tiers.HOT_FACTOR * r >= speed / 10.0
                val tier = Tiers.tier(r, speed)
                if (tier == Tier.LIVE) assertTrue(keepsUpHot, "Live at $speed tenths with R_cool $r")
                if (keepsUpHot) assertEquals(Tier.LIVE, tier, "keeps up hot at $speed with $r")
            }
            val limit = Tiers.liveLimitTenths(r)
            if (limit != null) {
                assertTrue(Tiers.HOT_FACTOR * r >= limit / 10.0, "the live limit $limit is truly live at $r")
                if (limit < Tiers.MAX_TENTHS) assertFalse(Tiers.tier(r, limit + 1) == Tier.LIVE)
            }
            val max = Tiers.maxOfferedTenths(r)
            assertTrue(Tiers.tier(r, max) != Tier.UNAVAILABLE || max == Tiers.MIN_TENTHS)
        }
    }

    @Test fun tiersAtTheExample() {
        // F04 / §11.3: R_cool 2.0 → R_hot 1.4: live to 1.4x, prepares ahead to 2.8x, then unavailable.
        assertEquals(14, Tiers.liveLimitTenths(2.0))
        assertEquals(Tier.AHEAD, Tiers.tier(2.0, 15))
        assertEquals(Tier.AHEAD, Tiers.tier(2.0, 28))
        assertEquals(Tier.UNAVAILABLE, Tiers.tier(2.0, 29))
        assertEquals(28, Tiers.maxOfferedTenths(2.0))
    }

    @Test fun unmeasuredIsLiveOnlyUpTo1x() { // F04 "benchmark missing"; I8
        assertEquals(Tier.LIVE, Tiers.tier(null, 10))
        assertEquals(Tier.AHEAD, Tiers.tier(null, 11))
        assertEquals(10, Tiers.liveLimitTenths(null))
        assertEquals(Tiers.MAX_TENTHS, Tiers.maxOfferedTenths(null))
    }

    @Test fun waitFollowsTheDeficitFormula() { // §5.1 example: A 1800 s, R 1.5, C 2 → 300 s
        assertEquals(300, Tiers.waitSeconds(1800.0, 1.5, 20))
        assertEquals(0, Tiers.waitSeconds(1800.0, 2.5, 20))
    }

    /** U24: band per speed; a change inside the band is a player speed change only. */
    @Test fun renderBands() {
        val v1 = listOf(10)
        val v11 = listOf(10, 15)
        val table = listOf(
            Triple(5, v1, 10), Triple(10, v1, 10), Triple(20, v1, 10), Triple(30, v1, 10),
            Triple(12, v11, 10), Triple(13, v11, 15), Triple(20, v11, 15), Triple(30, v11, 15),
        )
        table.forEach { (speed, bands, band) ->
            assertEquals(band, RenderBands.bandFor(speed, bands), "$speed in $bands")
        }
        assertEquals(listOf(10), RenderBands.available) // v1: the 1.0 band only (§6.1)
        assertTrue(RenderBands.sameBand(10, 30, v1)) // v1: every change is a player speed change
        assertTrue(RenderBands.sameBand(13, 20, v11))
        assertFalse(RenderBands.sameBand(12, 13, v11)) // crossing: the next sentence in the new band
        assertEquals(2.0f, RenderBands.playerSpeed(20, 10))
        assertEquals(20 / 15f, RenderBands.playerSpeed(20, 15))
    }
}
