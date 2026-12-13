// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** F11 step 8 (owner, 8 Dec 2026): Switch is offered after an install only if the voice is Live at 1.0x. */
class ReadyOffersTest {
    private fun done(voice: Voice, liveAt1x: Boolean, measured: Boolean = true) =
        BenchmarkState.Done(voice.id, liveAt1x, liveLimitTenths = if (liveAt1x) LIMIT else null, measured)

    @Test fun aLiveVoiceJustInstalledIsOfferedOnce() {
        val offers = ReadyOffers()
        offers.installed(Voice.KOKORO)
        assertEquals(Voice.KOKORO, offers.result(done(Voice.KOKORO, liveAt1x = true)))
        assertNull("once per install", offers.result(done(Voice.KOKORO, liveAt1x = true)))
    }

    @Test fun aVoiceTooSlowForLiveIsNotOffered() {
        val offers = ReadyOffers()
        offers.installed(Voice.KOKORO)
        assertNull("Prepare-ahead only: not offered", offers.result(done(Voice.KOKORO, liveAt1x = false)))
        assertNull("nor by a later Test again", offers.result(done(Voice.KOKORO, liveAt1x = true)))
    }

    @Test fun anUnmeasuredVoiceCountsAsLive() {
        val offers = ReadyOffers()
        offers.installed(Voice.PHONON)
        assertEquals(Voice.PHONON, offers.result(done(Voice.PHONON, liveAt1x = false, measured = false)))
    }

    @Test fun aResultWithNoInstallOffersNothing() {
        val offers = ReadyOffers()
        assertNull("Test again, an app update", offers.result(done(Voice.KOKORO, liveAt1x = true)))
        offers.installed(Voice.PHONON)
        assertNull("another voice's result", offers.result(done(Voice.KOKORO, liveAt1x = true)))
        assertEquals(Voice.PHONON, offers.result(done(Voice.PHONON, liveAt1x = true)))
    }

    private companion object {
        const val LIMIT = 14
    }
}
