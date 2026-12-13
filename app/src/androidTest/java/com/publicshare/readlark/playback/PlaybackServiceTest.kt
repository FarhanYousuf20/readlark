// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import android.content.ComponentName
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.os.SystemClock
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.publicshare.readlark.data.AppStorage
import com.publicshare.readlark.debug.DebugEntryPoint
import dagger.hilt.android.EntryPointAccessors
import com.publicshare.readlark.data.library.LibraryDatabase
import com.publicshare.readlark.importing.PasteOutcome
import com.publicshare.readlark.importing.PasteSaver
import com.publicshare.readlark.text.PIPELINE_VERSION
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.util.concurrent.TimeUnit

/**
 * The real PlaybackService, driven as the app's screens will drive it: through a MediaController
 * (A2). The phone's own voice reads a pasted text; the test stands in for the listener's taps (I5).
 * The player's volume is 0, so nothing is heard.
 * - F03-AT03, service half: pause mid-text, unload, load again: it resumes at the same sentence,
 *   and the position is in library.db.
 * - F03 audio focus: a transient loss pauses and resumes; a permanent loss pauses for good.
 */
@RunWith(AndroidJUnit4::class)
class PlaybackServiceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val db = Room.databaseBuilder(context, LibraryDatabase::class.java, AppStorage.LIBRARY_DB).build()
    private lateinit var controller: MediaController
    private lateinit var docSha: String

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    @Before fun setUp() = runBlocking {
        val text = (1..14).joinToString(" ") { "This is sentence number $it of the service test, read aloud." }
        val saver = PasteSaver(AppStorage(context), db.library(), Clock.systemUTC())
        docSha = (saver.save(text, "Service test") as PasteOutcome.Saved).docSha
        db.library().delete(docSha) // a fresh row and no saved place each run
        saver.save(text, "Service test")
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        controller = MediaController.Builder(context, token).buildAsync().get(WAIT_S, TimeUnit.SECONDS)
    }

    @After fun tearDown() = runBlocking {
        onMain {
            controller.sendCustomCommand(SessionCommand(PlaybackCommands.UNLOAD, Bundle.EMPTY), Bundle.EMPTY)
        }.get(WAIT_S, TimeUnit.SECONDS)
        onMain { controller.release() }
        db.library().delete(docSha)
        db.close()
    }

    private fun load(): String {
        val (command, args) = PlaybackCommands.load(docSha)
        val result = onMain { controller.sendCustomCommand(command, args) }.get(LOAD_S, TimeUnit.SECONDS)
        assertEquals(SessionResult.RESULT_SUCCESS, result.resultCode)
        return result.extras.getString(PlaybackCommands.RESULT).orEmpty()
    }

    private fun unit(): Int = onMain { controller.sessionExtras.getInt(PlaybackCommands.EXTRA_UNIT, -1) }

    private fun waitUntil(what: String, condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + WAIT_S * MS
        while (!condition()) {
            check(SystemClock.uptimeMillis() < deadline) { "timed out waiting for $what" }
            SystemClock.sleep(POLL_MS)
        }
    }

    private fun startPlaying() {
        assertEquals("LOADED", load())
        onMain {
            controller.volume = 0f
            controller.play()
        }
        waitUntil("playing") { onMain { controller.isPlaying } }
    }

    @Test fun pauseUnloadAndLoadResumesAtTheSameSentence() = runBlocking {
        startPlaying()
        waitUntil("the third sentence") { unit() >= 2 }
        onMain { controller.pause() }
        val paused = unit()
        waitUntil("the position saved") { runBlocking { db.positions().get(docSha) } != null }
        onMain {
            controller.sendCustomCommand(SessionCommand(PlaybackCommands.UNLOAD, Bundle.EMPTY), Bundle.EMPTY)
        }.get(WAIT_S, TimeUnit.SECONDS)
        waitUntil("unloaded") { unit() == -1 }
        val saved = checkNotNull(db.positions().get(docSha))
        assertEquals(0, saved.page)
        assertEquals(PIPELINE_VERSION, saved.pipelineVersion)
        assertEquals("LOADED", load())
        waitUntil("loaded") { unit() >= 0 }
        assertEquals("resumes at the sentence it paused in", paused, unit())
        assertFalse("loading never plays (I5)", onMain { controller.playWhenReady })
    }

    @Test fun aTransientFocusLossPausesAndResumesAPermanentOneOnlyPauses() {
        startPlaying()
        val audio = context.getSystemService(AudioManager::class.java)
        val speech = AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
        val transient = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(speech)
            .build()
        assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED, audio.requestAudioFocus(transient))
        waitUntil("paused by a navigation prompt") { !onMain { controller.isPlaying } }
        assertTrue("still meant to play afterwards", onMain { controller.playWhenReady })
        audio.abandonAudioFocusRequest(transient)
        waitUntil("resumed after the prompt") { onMain { controller.isPlaying } }

        val permanent = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(speech).build()
        assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED, audio.requestAudioFocus(permanent))
        waitUntil("paused by a call") { !onMain { controller.playWhenReady } }
        audio.abandonAudioFocusRequest(permanent)
        SystemClock.sleep(STAY_PAUSED_MS)
        assertFalse("never resumes after a permanent loss", onMain { controller.isPlaying || controller.playWhenReady })
    }

    private val settings = EntryPointAccessors.fromApplication(context, DebugEntryPoint::class.java).settings()

    private fun position(): Long = onMain { controller.currentPosition }

    /** §9, SY3: one item per chapter (a paste is one page: one chapter), titled with the book. */
    @Test fun mediaSurfacesSeeTheBookAndItsChapterNotSentences() {
        assertEquals("LOADED", load())
        waitUntil("the timeline") { onMain { controller.mediaItemCount } == 1 }
        val metadata = onMain { controller.mediaMetadata }
        assertEquals("Service test", metadata.title.toString())
        assertEquals("Pages 1–1", metadata.artist.toString())
        assertTrue(onMain { controller.isCommandAvailable(Player.COMMAND_SEEK_FORWARD) })
        val chapterJumps = onMain { controller.isCommandAvailable(Player.COMMAND_SEEK_TO_MEDIA_ITEM) }
        assertFalse("no chapter jumps by button (v1)", chapterJumps)
    }

    /** F03-AT09 (session half): with the setting on, every surface gets "Readlark" and "Listening", never the title. */
    @Test fun hideTitleShowsOnlyTheAppAndListening() = runBlocking {
        settings.update { it.copy(hideTitleOnLockScreen = true) }
        try {
            startPlaying()
            waitUntil("the hidden title") { onMain { controller.mediaMetadata.title?.toString() } == "Readlark" }
            assertEquals("Listening", onMain { controller.mediaMetadata.artist?.toString() })
            assertEquals(null, onMain { controller.mediaMetadata.artworkData })
            val shade = context.getSystemService(android.app.NotificationManager::class.java)
            waitUntil("the media notification") { shade.activeNotifications.isNotEmpty() }
            shade.activeNotifications.forEach { posted ->
                val extras = posted.notification.extras
                val words = extras.keySet().joinToString(" ") { extras.get(it).toString() }
                assertFalse("the notification never names the book: $words", words.contains("Service test"))
            }
        } finally {
            settings.update { it.copy(hideTitleOnLockScreen = false) }
        }
    }

    /** U16 / F03: forward and back 30 s land at a sentence start, about 30 s away; I4 between seeks. */
    @Test fun skipsAreAbout30sAndSnapToASentenceStart() {
        startPlaying()
        var last = position()
        repeat(SAMPLES) { // I4 on the device: the reported position never goes back while playing
            SystemClock.sleep(SAMPLE_MS)
            val now = position()
            assertTrue("went back: $last -> $now", now >= last)
            last = now
        }
        val before = position()
        val unitBefore = unit()
        onMain { controller.seekForward() }
        waitUntil("the skip") { unit() > unitBefore }
        val after = position()
        val moved = after - before
        assertTrue("about 30 s on, snapped back to a sentence start: $before -> $after", moved in SNAP_MIN_MS..SKIP_MS)
        onMain { controller.seekBack() }
        waitUntil("the skip back") { position() < after }
        assertTrue("back about 30 s: $after -> ${position()}", after - position() in SNAP_MIN_MS..SKIP_MS + SNAP_MAX_MS)
    }

    /**
     * F04-AT02: within a band a new speed is heard within 0.5 s. The position is sampled every 100 ms
     * after the change; the first moment it runs at about 2x must come within 0.5 s. Samples while
     * the player waits for audio (BUFFERING, the voice behind at 2x) are not playback and are skipped.
     */
    @Test fun aSpeedChangeIsHeardWithinHalfASecond() {
        startPlaying()
        waitUntil("some audio made ahead") { position() > AHEAD_MS }
        val changed = SystemClock.uptimeMillis()
        onMain { controller.setPlaybackSpeed(2f) }
        val samples = mutableListOf<Triple<Long, Long, Int>>() // (ms since the change, position, state)
        while (SystemClock.uptimeMillis() - changed < WATCH_MS) {
            samples += Triple(SystemClock.uptimeMillis() - changed, position(), onMain { controller.playbackState })
            SystemClock.sleep(SAMPLE_STEP_MS)
        }
        val twoX = samples.zipWithNext().firstOrNull { (a, b) ->
            a.third == Player.STATE_READY && b.third == Player.STATE_READY &&
                (b.second - a.second).toDouble() / (b.first - a.first) > TWO_X_FROM
        }
        android.util.Log.i("F04AT02", "first 2x step at ${twoX?.first?.first} ms; samples $samples")
        assertTrue("2x heard within 0.5 s: ${twoX?.first?.first} ms", twoX != null && twoX.first.first <= HEARD_MS)
    }

    /** F04: a book's own speed is applied when it loads (library.db v2), with no play (I5). */
    @Test fun aBookLoadsAtItsOwnSpeed() = runBlocking {
        db.prefs().setSpeed(docSha, BOOK_SPEED)
        assertEquals("LOADED", load())
        waitUntil("the book's speed") { onMain { controller.playbackParameters.speed } == BOOK_SPEED / 10f }
        assertFalse(onMain { controller.playWhenReady })
    }

    private companion object {
        const val HEARD_MS = 500L
        const val AHEAD_MS = 6_000L
        const val WATCH_MS = 2_000L
        const val SAMPLE_STEP_MS = 100L
        const val TWO_X_FROM = 1.7
        const val BOOK_SPEED = 15
        const val WAIT_S = 60L
        const val LOAD_S = 120L
        const val MS = 1000L
        const val POLL_MS = 50L
        const val STAY_PAUSED_MS = 2_000L
        const val SAMPLES = 20
        const val SAMPLE_MS = 150L
        const val SKIP_MS = 30_000L
        const val SNAP_MIN_MS = 20_000L // a snap goes back at most one sentence (under 10 s)
        const val SNAP_MAX_MS = 10_000L
    }
}
