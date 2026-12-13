// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import android.content.ComponentName
import android.os.SystemClock
import android.os.storage.StorageManager
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

/**
 * P4-13b, F09 storage while the sample plays. AT04: Clear cache never makes playback wait (I3).
 * AT02: near the 200 MB floor, older cache is evicted, E-STO-01 shows and playback goes on. AT03:
 * when eviction cannot make room, playback pauses at a sentence end and E-STO-02 shows. The disk is
 * filled with one file in /data/local/tmp, removed after each test.
 */
@RunWith(AndroidJUnit4::class)
class StorageE2eTest {
    private val device = Device()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var controller: MediaController? = null

    @Before fun fresh() {
        device.clearApp()
        unfill()
    }

    @After fun stop() {
        onMain { controller?.release() }
        unfill()
        device.shell("dumpsys battery reset")
        device.forceStop()
    }

    @Test fun f09At04ClearingTheCacheNeverMakesPlaybackWait() {
        sampleInTheReader()
        device.tap("Play")
        val c = watcher()
        assertTrue(device.within(WAIT_MS) { onMain { c.isPlaying } })
        SystemClock.sleep(FILL_AHEAD_MS) // audio is made ahead (charging: the whole sample)
        device.ui.pressBack()
        device.tap("Settings")
        device.tap("Storage")
        assertEquals("Storage", device.waitForRoute("Storage"))
        device.tap("Clear")
        assertTrue("confirmed", device.within(WAIT_MS) { device.seesText("Listening cache cleared") })
        val until = SystemClock.uptimeMillis() + NINETY_S_MS
        var waited = false
        while (SystemClock.uptimeMillis() < until) {
            waited = waited || onMain { c.playbackState == Player.STATE_BUFFERING }
            SystemClock.sleep(POLL_MS)
        }
        assertFalse("never waited for audio in 90 s (I3)", waited)
        assertTrue("still playing", onMain { c.isPlaying })
    }

    @Test fun f09At02NearTheFloorOldCacheGoesAndPlaybackGoesOn() {
        device.addCache(OTHER_BOOK, EVICTABLE_MB) // an older book's cache, nothing pins it
        fillTo(FLOOR_MB - SHORT_MB)
        sampleInTheReader()
        device.tap("Play")
        val c = watcher()
        assertTrue("E-STO-01", device.within(WAIT_MS) { device.seesText(EVICTED) })
        val at = onMain { c.currentPosition }
        SystemClock.sleep(PLAYS_ON_MS)
        assertTrue("playback goes on", onMain { c.isPlaying && c.currentPosition > at })
        assertFalse("never E-STO-02", device.seesText(OUT_OF_SPACE))
    }

    @Test fun f09At03WithNoRoomPlaybackPausesAtASentenceEnd() {
        device.shell("dumpsys battery unplug") // the 90 s target, so more audio is made as it plays
        sampleInTheReader()
        device.tap("Play")
        val c = watcher()
        assertTrue(device.within(WAIT_MS) { onMain { c.isPlaying } })
        fillTo(FLOOR_MB - NO_ROOM_MB) // nothing evictable comes near this
        assertTrue("E-STO-02", device.within(NO_ROOM_WAIT_MS) { device.seesText(OUT_OF_SPACE) })
        assertTrue("paused", device.within(WAIT_MS) { !onMain { c.playWhenReady } })
        assertTrue("Open storage is offered", device.sees("Open storage"))
    }

    private fun sampleInTheReader() {
        device.launch()
        device.tap("Try the sample")
        device.readerShows()
    }

    /** Leaves [mb] MB allocatable on /data, as the app itself measures it. */
    private fun fillTo(mb: Long) {
        val storage = instrumentation.context.getSystemService(StorageManager::class.java)
        val free = storage.getAllocatableBytes(StorageManager.UUID_DEFAULT)
        val fill = free - mb * MB
        if (fill > 0) device.shell("fallocate -l $fill $FILL")
    }

    private fun unfill() {
        device.shell("rm -f $FILL")
    }

    private fun watcher(): MediaController {
        val token = SessionToken(instrumentation.context, ComponentName(APP, "$CODE.playback.PlaybackService"))
        return MediaController.Builder(instrumentation.context, token).buildAsync().get(WAIT_S, TimeUnit.SECONDS)
            .also { controller = it }
    }

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    private companion object {
        const val FILL = "/data/local/tmp/readlark-e2e-fill"
        const val OTHER_BOOK = "e2e-older-book"
        const val MB = 1_048_576L
        const val FLOOR_MB = 200L
        const val SHORT_MB = 10L
        const val EVICTABLE_MB = 30
        const val NO_ROOM_MB = 100L
        const val EVICTED = "Older listening cache was cleared"
        const val OUT_OF_SPACE = "Your phone is out of space"
        const val WAIT_MS = 20_000L
        const val WAIT_S = 15L
        const val NO_ROOM_WAIT_MS = 90_000L
        const val FILL_AHEAD_MS = 10_000L
        const val NINETY_S_MS = 90_000L
        const val PLAYS_ON_MS = 5_000L
        const val POLL_MS = 100L
    }
}
