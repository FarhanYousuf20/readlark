// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** F04 tiers as the PL3 sheet names them, and the expected wait as shown. */
class SpeedTierTest {
    private val natural = SpeedSheetState(speed = 1.2f, liveLimit = 1.4f, voice = "Natural")

    @Test fun upToTheLimitIsLive() {
        assertEquals(SpeedTier.Live, natural.tier())
        assertEquals(SpeedTier.Live, natural.copy(speed = 1.4f).tier())
    }

    @Test fun aboveTheLimitPreparesAhead() {
        assertEquals(SpeedTier.Ahead, natural.copy(speed = 1.5f).tier())
        assertEquals(SpeedTier.Ahead, natural.copy(speed = 3.0f).tier())
    }

    @Test fun phoneVoiceIsAlwaysLive() {
        assertEquals(SpeedTier.Live, natural.copy(speed = 3.0f, liveLimit = null).tier())
    }

    @Test fun theSliderStopIsUnavailable() {
        assertEquals(SpeedTier.Unavailable, natural.copy(speed = 2.2f, maxSpeed = 2.2f).tier())
        assertEquals(SpeedTier.Ahead, natural.copy(speed = 2.1f, maxSpeed = 2.2f).tier())
    }

    @Test fun waitRoundsUpToFiveSecondsThenWholeMinutes() {
        assertEquals(40, shownWaitSeconds(38))
        assertEquals(5, shownWaitSeconds(3))
        assertEquals(60, shownWaitSeconds(57))
        assertEquals(180, shownWaitSeconds(130))
        assertEquals(60, shownWaitSeconds(60))
    }

    @Test fun waitOfTwoSecondsOrLessIsNotShown() {
        assertNull(shownWaitSeconds(2))
        assertNull(shownWaitSeconds(0))
        assertNull(shownWaitSeconds(null))
    }
}
