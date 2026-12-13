// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import android.content.ComponentName
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

/**
 * P5-01, F05-AT07: a natural voice (Phonon) reads a long book; two synthesis crashes are injected.
 * The ladder steps down once, to the phone's voice; E-TTS-02 appears with Details; the audio
 * already made keeps playing, and playback goes on in the new voice without a stop.
 *
 * The crashes start once 20 s or more is ready ahead, on a phone that is not charging (§5.4's 90 s
 * target, so a long book is never all made before they start). "The audio already buffered keeps
 * playing" is checked as no stall from the crash until the new voice has read on, and the time
 * passing the crash point (owner, 7 Dec 2026). It replaced "the seconds rose between the crash and
 * the notice", which failed whenever both fell in the same second (`gate_api36` and the owner's phone).
 *
 * Needs an arm64 device with 3 GB or more (§11.2) and the model staged on it:
 * `scripts/push-models.sh <folder with phonon_int8.litertlm> --stage`.
 */
@RunWith(AndroidJUnit4::class)
class VoiceLadderE2eTest {
    private val device = Device()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var controller: MediaController? = null

    @Before fun freshInstallWithPhonon() {
        device.clearApp()
        device.deleteSharedFiles()
        device.installModel(PHONON_FILE, PHONON_SHA, PHONON_BYTES)
        device.shell("dumpsys battery unplug") // not charging: the normal 90 s target, not the whole chapter
    }

    @After fun stop() {
        onMain { controller?.release() }
        device.shell("dumpsys battery reset")
        device.forceStop()
    }

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    private fun watcher(): MediaController {
        val token = SessionToken(instrumentation.context, ComponentName(APP, "$CODE.playback.PlaybackService"))
        return MediaController.Builder(instrumentation.context, token).buildAsync().get(WAIT_S, TimeUnit.SECONDS)
            .also { controller = it }
    }

    /** Ready audio ahead in the latest once-a-minute line (§5.4's `buffer_s`); -1 before the first. */
    /** Waits for audio after the first (F10 §16): any is a stall the listener heard. */
    private fun stalls(): List<String> = device.diagnostics().lines().filter { "\tplayback_stall\t" in it }

    /** The Reader's elapsed time ("0:12"), in seconds; -1 if it is not on screen. */
    private fun elapsed(): Int {
        val text = device.ui.findObject(By.pkg(APP).text(Pattern.compile("\\d+:\\d\\d")))?.text ?: return -1
        val (m, s) = text.split(':').map(String::toInt)
        return m * SECONDS_PER_MINUTE + s
    }

    @Test fun f05At07TwoCrashesStepDownOnceAndTheBufferedAudioPlaysOn() {
        val pdf = scanPdf(device.context, pages = PAGES, scans = emptySet())
        device.shareFile(device.file("ladder.pdf", pdf), "application/pdf")
        device.readerShows()
        device.tap("Play")
        assertTrue("playing", device.within(PLAY_MS) { elapsed() >= STARTED_S })
        val natural = Regex("book_loaded\\s.*voice=phonon-cpu")
        val read = device.within(WAIT_MS) { natural.containsMatchIn(device.diagnostics()) }
        assertTrue("the natural voice reads it", read)
        val c = watcher()
        val ready = device.within(FILL_MS) { device.bufferAheadS() >= READY_S }
        assertTrue("$READY_S s of audio is ready ahead: ${device.bufferAheadS()} s", ready)
        val stallsBefore = stalls()

        device.naturalVoiceCrashes(true)
        val atCrash = elapsed()
        assertTrue("E-TTS-02 appears", device.within(STEP_MS) { device.seesText(FELL_BACK) })
        assertTrue("with Details", device.sees("Details"))
        // Pause, or "Preparing audio" while it waits for the next sentence; never Play (F05-AT07).
        assertTrue("never stopped: still Pause, not Play", device.sees("Pause") || device.sees(PREPARING))
        assertTrue("never stopped: play is still on", onMain { c.playWhenReady })
        val atNotice = elapsed()

        val steps = Regex("voice_stepped_down\\sfrom=phonon-cpu\\sto=system:\\S+").findAll(device.diagnostics()).count()
        assertEquals("stepped down once, to the phone's voice", 1, steps)
        assertTrue("logged as E-TTS-02", Regex("error_shown\\scode=e-tts-02").containsMatchIn(device.diagnostics()))
        assertTrue("and goes on in the new voice", device.within(PLAY_MS) { elapsed() >= atNotice + GOES_ON_S })

        // F05-AT07: the audio already buffered kept playing: past the crash point, with no wait.
        val evidence = device.diagnostics().lines().filter { line ->
            listOf("minute", "playback_stall", "voice_stepped_down", "book_loaded").any { it in line }
        }
        assertTrue("the audio already buffered played on: $atCrash -> ${elapsed()} $evidence", elapsed() > atCrash)
        assertEquals("no stall from the crash to the new voice: $evidence", stallsBefore, stalls())

        device.tap("Details")
        assertEquals("Details opens Diagnostics (F10)", "Diagnostics", device.waitForRoute("Diagnostics"))
    }

    private companion object {
        const val FELL_BACK = "The natural voice stopped working, so we switched to your phone's voice."
        const val PREPARING = "Preparing audio" // play_button_preparing

        /** §5.4's low watermark: at or above it the crashes find audio already buffered. */
        const val READY_S = 20.0

        /** The minute lines report the buffer; three of them, for a voice that only just keeps up. */
        const val FILL_MS = 200_000L
        const val WAIT_S = 10L
        const val PAGES = 30 // 360 sentences: far more than the buffer holds, so synthesis is still going on
        const val STARTED_S = 3
        const val GOES_ON_S = 5
        const val SECONDS_PER_MINUTE = 60
        const val WAIT_MS = 15_000L
        const val PLAY_MS = 60_000L

        /** The buffer drains below its target and synthesis resumes (§5.4), then two calls crash. */
        const val STEP_MS = 150_000L
    }
}

/** Phonon as in the bundled manifest (A4 §1). */
const val PHONON_FILE = "phonon_int8.litertlm"
const val PHONON_SHA = "b33a9a0d65acec36762db38a2bff6d899f4aab34b196bb56d89fab5665eabebe"
const val PHONON_BYTES = 87_205_888L
