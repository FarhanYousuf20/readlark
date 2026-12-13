// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.voices

import com.publicshare.readlark.models.DownloadError
import com.publicshare.readlark.voice.BenchmarkHold
import com.publicshare.readlark.voice.BenchmarkState
import com.publicshare.readlark.voice.Voice
import com.publicshare.readlark.voice.tierOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import com.publicshare.readlark.models.DownloadState as Download

/**
 * P5-05: what VO2 and VO3 show for the real download and benchmark (F05). Cancel only, the paused
 * state only when the system pauses it (owner, 7 Dec 2026); the test waits only for a natural
 * voice reading (owner, 7 Dec 2026); an unmeasured voice is Live up to 1.0x (F04).
 */
class VoiceDownloadMappingTest {
    private val mb = 1_000_000L
    private val total = 295 * mb
    private val kokoro = Voice.KOKORO
    private val installed = Download.Installed("kokoro-82m-v1")

    @Test fun theDownloadInMegabytes() {
        val going = Download.Downloading(120 * mb, total, false)
        assertEquals(DownloadState.Downloading(120, 2, onWifi = true), downloadUi(going, minutesLeft = 2))
        assertEquals(DownloadState.Downloading(120, null, onWifi = false), downloadUi(going, allowMobile = true))
        assertEquals(DownloadState.Verifying, downloadUi(Download.Verifying))
    }

    @Test fun noNetworkWaitsForWifiUnlessMobileDataIsAllowedThenTheSystemPausedIt() {
        val waiting = Download.Waiting(true, 10 * mb, total)
        assertEquals(DownloadState.WaitingForWifi, downloadUi(waiting))
        assertEquals(DownloadState.Paused(10), downloadUi(waiting, allowMobile = true))
    }

    @Test fun failuresSayWhy() {
        assertEquals(DownloadState.NotEnoughSpace(812), downloadUi(Download.Failed(DownloadError.NoSpace(812))))
        assertEquals(DownloadState.Failed, downloadUi(Download.Failed(DownloadError.AllFailed)))
    }

    @Test fun onceInstalledTheBenchmarkForThisVoiceIsShown() {
        assertEquals(DownloadState.Testing(0f, 15), downloadUi(installed))
        val gone = BenchmarkState.NotCompatible(kokoro.id)
        assertEquals("E-DL-05, the file gone", DownloadState.NotCompatible, downloadUi(installed, gone, kokoro))
        val starting = BenchmarkState.Starting(kokoro.id)
        assertEquals("the engine starts first", DownloadState.StartingVoice, downloadUi(installed, starting, kokoro))
        val running = BenchmarkState.Running(kokoro.id, 0.5f, 7)
        assertEquals(DownloadState.Testing(0.5f, 7), downloadUi(installed, running, kokoro))
        val hot = BenchmarkState.Waiting(kokoro.id, BenchmarkHold.HOT)
        assertEquals(DownloadState.CoolingDown, downloadUi(installed, hot, kokoro))
        val reading = BenchmarkState.Waiting(kokoro.id, BenchmarkHold.PLAYING)
        assertEquals(DownloadState.WaitingToTest, downloadUi(installed, reading, kokoro))
        val other = BenchmarkState.Running(Voice.PHONON.id, 0.5f, 7)
        val notThis = downloadUi(installed, other)
        assertEquals("another voice's test is not this one's", DownloadState.Testing(0f, 15), notThis)
    }

    @Test fun vo3ResultsAsTiers() {
        fun done(live: Boolean, limit: Int?, measured: Boolean = true) =
            downloadUi(Download.Idle, BenchmarkState.Done(kokoro.id, live, limit, measured), kokoro, installed = true)
        assertEquals(DownloadState.Ready(VoiceTier.AnySpeed), done(true, 30))
        assertEquals(DownloadState.Ready(VoiceTier.LiveUpTo(1.5f)), done(true, 15))
        assertEquals(DownloadState.Ready(VoiceTier.AheadOnly), done(false, 7))
        val unmeasured = done(false, null, false)
        assertEquals("unmeasured: Live up to 1.0x", DownloadState.Ready(VoiceTier.LiveUpTo(1f)), unmeasured)
    }

    @Test fun anInstalledVoiceWithNoTestRunningShowsItsStoredTier() {
        val ready = downloadUi(Download.Idle, installed = true, stored = VoiceTier.LiveUpTo(1.2f))
        assertEquals(DownloadState.Ready(VoiceTier.LiveUpTo(1.2f)), ready)
    }

    @Test fun tiersFromTheMeasuredRate() {
        assertNull(tierOf(null))
        assertEquals(VoiceTier.AheadOnly, tierOf(0.5))
        assertEquals(VoiceTier.AnySpeed, tierOf(10.0))
        assertEquals(VoiceTier.LiveUpTo(1.4f), tierOf(2.0)) // 0.7 x 2.0 = 1.4
    }

    @Test fun enginesNameTheirVoice() {
        assertEquals(Voice.KOKORO, Voice.ofEngine("kokoro-gpu"))
        assertEquals(Voice.PHONON, Voice.ofEngine("phonon-cpu"))
        assertEquals(Voice.SYSTEM, Voice.ofEngine("system:com.google.android.tts"))
    }
}
