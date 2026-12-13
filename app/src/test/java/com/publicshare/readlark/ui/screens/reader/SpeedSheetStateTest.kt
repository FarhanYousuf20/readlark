// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.reader

import com.publicshare.readlark.ui.screens.player.SpeedTier
import com.publicshare.readlark.ui.screens.player.tier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * F04-AT03 / AT04 (sheet half): the phone's voice measured at R_cool 2.0 is live up to 1.4x; above
 * that the sheet says Prepares ahead with the wait over the rest of the chapter; past 2.8x the
 * slider stops. Unmeasured, only 1.0x and below is Live (I8).
 */
class SpeedSheetStateTest {
    private val voice = "Phone voice"

    @Test fun measuredVoice() {
        val live = speedSheetState(14, 2.0, 600.0, voice)
        assertEquals(1.4f, live.liveLimit)
        assertEquals(SpeedTier.Live, live.tier())
        assertNull(live.waitSeconds)

        val ahead = speedSheetState(20, 2.0, 600.0, voice)
        assertEquals(SpeedTier.Ahead, ahead.tier())
        assertNotNull("the wait estimate appears above the live limit", ahead.waitSeconds)
        assertEquals(2.8f, ahead.maxSpeed)
        assertEquals(SpeedTier.Unavailable, speedSheetState(28, 2.0, 600.0, voice).tier())
    }

    @Test fun unmeasuredVoiceIsLiveOnlyUpTo1x() {
        assertEquals(1.0f, speedSheetState(10, null, null, voice).liveLimit)
        assertEquals(SpeedTier.Live, speedSheetState(10, null, null, voice).tier())
        assertEquals(SpeedTier.Ahead, speedSheetState(12, null, null, voice).tier())
    }
}
