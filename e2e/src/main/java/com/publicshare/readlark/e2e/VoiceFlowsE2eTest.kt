// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import android.content.ComponentName
import android.os.SystemClock
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * P5-05, the voice flows on the real download and benchmark. F05-AT02: an unsupported phone never
 * offers the natural voice; VO1 says why, with no Download. F05-AT09: removing the voice while it
 * reads frees its size and the book goes on in the phone's voice. F11-AT06 and UF10: the natural
 * voice downloads from ON2 while a book plays (from a mirror on the phone, serving the real model),
 * survives the app being killed at 40%, installs, and Switch takes over at the next sentence with
 * no gap over 150 ms (I7). Switch is offered only if the benchmark finds the voice Live at 1.0x
 * (owner, 8 Dec 2026); on a phone too slow for it, the test checks that no Switch is offered and
 * the phone voice reads on.
 *
 * The natural-voice tests need an arm64 device with 3 GB or more (§11.2) and the models staged:
 * `scripts/push-models.sh <folder> --stage`.
 */
@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions") // one test per acceptance test, plus the flow and evidence helpers
class VoiceFlowsE2eTest {
    private val device = Device()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var controller: MediaController? = null
    private var mirror: ModelMirror? = null

    @Before fun fresh() {
        device.clearApp()
        device.deleteSharedFiles()
    }

    @After fun stop() {
        onMain { controller?.release() }
        device.cancelDownload()
        device.voiceMirrors(emptyList())
        device.gate(force32Bit = false, forceLowRam = false)
        device.forceStop()
        mirror?.close()
    }

    @Test fun f05At02AnUnsupportedPhoneIsNeverOfferedTheNaturalVoice() {
        listOf(true to false, false to true).forEach { (bits32, lowRam) ->
            device.clearApp()
            device.gate(force32Bit = bits32, forceLowRam = lowRam)
            device.setListened(OVER_A_MINUTE_S)
            device.launch()
            device.tap("Try the sample")
            device.readerShows()
            val offered = device.within(OFFER_WAIT_MS) { device.seesText(OFFER) }
            assertFalse("no ON2 (32-bit $bits32, low RAM $lowRam)", offered)
            device.tap("Voice: Phone voice. Change voice") // the voice chip opens VO1
            assertTrue("VO1", device.within(WAIT_MS) { device.seesText("Natural, lighter") })
            assertTrue("E-DL-05 in words", device.seesText(UNSUPPORTED))
            assertFalse("and no Download", device.sees("Download"))
            device.forceStop()
        }
    }

    @Test fun f05At09RemovingTheVoiceFreesItsSizeAndTheBookGoesOn() {
        device.installModel(PHONON_FILE, PHONON_SHA, PHONON_BYTES)
        longBook("remove.pdf")
        device.tap("Play")
        assertTrue("Phonon reads it", device.within(WAIT_MS) { logged("book_loaded\\s.*voice=phonon-cpu") })
        val c = watcher()
        // Playing in Phonon first, so what follows is the switch and not the first sentence's wait.
        val playing = device.within(FIRST_AUDIO_MS) { onMain { c.isPlaying && c.currentPosition > STARTED_MS } }
        assertTrue("Phonon is heard first", playing)
        // Audio ahead first, so the phone voice has time to take over (owner, 8 Dec 2026): on a busy
        // emulator Phonon can fall behind real time, and an empty buffer is a wait before any switch.
        val ready = device.within(FILL_MS) { device.bufferAheadS() >= READY_S }
        assertTrue("$READY_S s of audio is ready ahead: ${device.bufferAheadS()} s ${evidence()}", ready)
        val before = device.appBytes(MODELS)

        device.ui.pressBack()
        assertEquals("Library", device.waitForRoute("Library"))
        device.tap("Settings")
        device.tap("Storage")
        assertTrue("the voice's size", device.within(WAIT_MS) { device.seesText("87 MB") })
        val row = device.ui.findObject(By.pkg(APP).text("Remove")).visibleBounds
        device.tap("Remove")
        assertTrue("F09's dialog first", device.within(WAIT_MS) { device.seesText("This frees 87 MB.") })
        device.ui.findObjects(By.pkg(APP).text("Remove")).first { it.visibleBounds != row }.click()

        val stalls = Stalls(c).apply { start() }
        assertTrue("the phone voice takes over", device.within(SWITCH_MS) { logged(SWITCHED_TO_PHONE) })
        assertTrue("the model is gone", device.within(WAIT_MS) { device.appFileSize(PHONON_MODEL) == -1L })
        val freed = before - device.appBytes(MODELS)
        assertTrue("storage dropped by its size: $freed", freed >= PHONON_BYTES - SLACK_BYTES)
        assertTrue("ST2 offers Download again", device.within(WAIT_MS) { device.seesText("Not installed") })
        val at = onMain { c.currentPosition }
        SystemClock.sleep(GOES_ON_MS)
        stalls.stop()
        assertTrue("and the book goes on", onMain { c.isPlaying && c.currentPosition > at })
        val gap = "${stalls.longestMs} ms ${stalls.episodes} ${evidence()}"
        assertTrue("with no gap over 150 ms (I7): $gap", stalls.longestMs <= GAP_MS)
    }

    @Test fun f11At06AndUf10TheNaturalVoiceDownloadsWhileListeningAndSwitchesWithNoGap() {
        val size = device.stagedSize(KOKORO_FILE)
        check(size == KOKORO_BYTES) { "stage $KOKORO_FILE first: scripts/push-models.sh <dir> --stage" }
        val kokoro = ModelMirror.Large(size) { device.staged(KOKORO_FILE, it) }
        val served = ModelMirror(emptyMap(), large = mapOf(PATH to kokoro))
        mirror = served
        served.bytesPerSecond = FAST_RATE
        device.voiceMirrors(listOf(served.url(PATH)))
        device.setListened(OVER_A_MINUTE_S)
        allowMobileData()

        longBook("switch.pdf")
        device.tap("Play")
        assertTrue("the phone voice reads", device.within(WAIT_MS) { logged("book_loaded\\s.*voice=system:") })
        assertTrue("ON2 while listening", device.within(WAIT_MS) { device.seesText(OFFER) })
        device.tap("Download on Wi-Fi")
        assertTrue("the card shows it", device.within(WAIT_MS) { device.seesText("Downloading natural voice") })
        // Within the wait: a slower phone voice may still be making the first sentence (seen on a phone).
        assertTrue("listening goes on", device.within(WAIT_MS) { device.sees("Pause") })

        val fortyPercent = device.within(DOWNLOAD_MS) { served.sent.get() >= size * KILL_AT_PERCENT / PERCENT }
        assertTrue("40% sent: ${served.sent.get()} bytes, ${served.requests} ${downloads()}", fortyPercent)
        served.bytesPerSecond = SLOW_RATE // the rest waits until the book plays again
        device.ui.pressHome()
        device.killProcess()
        val atKill = served.sent.get()
        assertTrue("goes on with the app dead", device.within(WAIT_MS) { served.sent.get() > atKill })

        longBook("switch.pdf") // the same book, from its place
        device.tap("Play")
        assertTrue("the phone voice again", device.within(WAIT_MS) { device.sees("Pause") })
        val c = watcher()
        served.bytesPerSecond = Long.MAX_VALUE
        val whole = device.within(DOWNLOAD_MS) { served.sent.get() >= size }
        assertTrue("the whole file sent: ${served.sent.get()} of $size, ${served.requests} ${downloads()}", whole)
        assertTrue("installs and verifies", device.within(INSTALL_MS) { device.appFileSize(KOKORO_MODEL) == size })
        // Kokoro's result is its first measured rung; with no rate from either rung it counts as Live (§11.3).
        val settled = device.within(BENCHMARK_MS) { kokoroRCool() != null || kokoroRungsLogged() >= KOKORO_RUNGS }
        assertTrue("benchmarked: ${evidence()}", settled)
        val rCool = kokoroRCool()
        if (rCool != null && R_HOT_PER_COOL * rCool < LIVE_RHO) return tooSlowForLive(c, rCool)
        assertTrue("offered: Switch (R_cool $rCool)", device.within(WAIT_MS) { device.seesText(READY) })

        val stalls = Stalls(c).apply { start() }
        device.tap("Switch")
        assertTrue("takes over at a sentence boundary", device.within(SWITCH_MS) { logged(SWITCHED_TO_KOKORO) })
        val at = onMain { c.currentPosition }
        SystemClock.sleep(GOES_ON_MS)
        stalls.stop()
        assertTrue("still playing", onMain { c.isPlaying && c.currentPosition > at })
        val gap = "${stalls.longestMs} ms ${stalls.episodes} ${evidence()}"
        assertTrue("no gap over 150 ms (I7): $gap", stalls.longestMs <= GAP_MS)
        assertFalse("no stall logged", logged("playback_stall\\s"))
        val chip = "Voice: Natural. Change voice"
        assertTrue("Natural on the chip (F11 step 9)", device.within(WAIT_MS) { device.sees(chip) })
    }

    /**
     * The benchmark found the voice not Live at 1.0x here (§11.3: R_hot = 0.7 x R_cool under 1.0):
     * no Switch, and the book reads on in the phone's voice (owner, 8 Dec 2026).
     */
    private fun tooSlowForLive(c: MediaController, rCool: Double) {
        assertFalse("not offered (R_cool $rCool)", device.within(OFFER_WAIT_MS) { device.seesText(READY) })
        val at = onMain { c.currentPosition }
        SystemClock.sleep(GOES_ON_MS)
        assertTrue("the phone voice reads on", onMain { c.isPlaying && c.currentPosition > at })
        assertFalse("and stays: ${evidence()}", logged(SWITCHED_TO_KOKORO))
    }

    /** R_cool at band 1.0 of the voice's first measured rung, which its result is (§11.3), or null. */
    private fun kokoroRCool(): Double? =
        Regex("benchmark_result\\tvoice=kokoro\\t[^\\n]*result=measured\\t[^\\n]*r_10=([0-9.]+)")
            .find(device.diagnostics())?.groupValues?.get(1)?.toDouble()

    private fun kokoroRungsLogged(): Int =
        Regex("benchmark_result\\tvoice=kokoro\\t").findAll(device.diagnostics()).count()

    /** F09: an emulator's only network may be metered, so voice downloads may use it. */
    private fun allowMobileData() {
        device.launch()
        if (device.within(SHORT_MS) { device.sees("Try the sample") }) device.tap("Try the sample")
        device.readerShows()
        device.ui.pressBack()
        device.tap("Settings")
        device.tap("Download voices on mobile data")
        device.forceStop()
    }

    /** A book far longer than the buffer, so synthesis is still going on when the voice changes. */
    private fun longBook(name: String) {
        val pdf = scanPdf(device.context, pages = PAGES, scans = emptySet())
        device.shareFile(device.file(name, pdf), "application/pdf")
        device.readerShows()
    }

    private fun logged(pattern: String) = Regex(pattern).containsMatchIn(device.diagnostics())

    private fun downloads() = device.diagnostics().lines().filter { "model_download" in it }.joinToString(" | ")

    /** The switch and any stall, as the diagnostics log has them (engine ids and times only). */
    private fun evidence() = device.diagnostics().lines()
        .filter { "voice_switched" in it || "playback_stall" in it || "benchmark_result" in it }
        .joinToString(" | ")

    private fun watcher(): MediaController {
        val token = SessionToken(instrumentation.context, ComponentName(APP, "$CODE.playback.PlaybackService"))
        return MediaController.Builder(instrumentation.context, token).buildAsync().get(WAIT_S, TimeUnit.SECONDS)
            .also { controller = it }
    }

    /** The longest time the player waited for audio while meant to play (I7's gap), sampled every 10 ms. */
    private inner class Stalls(private val c: MediaController) {
        @Volatile private var running = true

        @Volatile var longestMs = 0L
            private set

        /** Each wait over 50 ms: when it began (wall clock, as the log), how long, and the items around it. */
        val episodes: MutableList<String> = java.util.concurrent.CopyOnWriteArrayList()
        private var worker: Thread? = null

        fun start() {
            worker = thread(isDaemon = true) {
                var since = -1L
                var startedAt = ""
                while (running) {
                    val (waiting, where) = onMain {
                        (c.playWhenReady && c.playbackState == Player.STATE_BUFFERING) to
                            "${c.currentMediaItem?.mediaId}@${c.currentPosition}"
                    }
                    val now = SystemClock.uptimeMillis()
                    if (waiting && since < 0) {
                        since = now
                        startedAt = "${System.currentTimeMillis()} $where"
                    }
                    if (!waiting && since >= 0) {
                        if (now - since > EPISODE_MS) episodes += "$startedAt +${now - since}ms -> $where"
                        since = -1
                    }
                    if (since >= 0) longestMs = maxOf(longestMs, now - since)
                    SystemClock.sleep(SAMPLE_MS)
                }
            }
        }

        fun stop() {
            running = false
            worker?.join()
        }
    }

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    private companion object {
        const val OFFER = "Try the natural voice"
        const val READY = "Natural voice is ready. It takes over at the next sentence."
        const val UNSUPPORTED = "This voice needs a newer phone. Your phone's built-in voice will keep working."
        const val SWITCHED_TO_PHONE = "voice_switched\\sfrom=phonon-cpu\\sto=system:"
        const val SWITCHED_TO_KOKORO = "voice_switched\\sfrom=system:\\S+\\sto=kokoro-"
        const val KOKORO_FILE = "kokoro_int8_gpu_fp16.litertlm"
        const val KOKORO_SHA = "1ef178b127ec48c737daf17eabb4cea5f6b3ffbc510aced270fe5c267bbeac52"
        const val KOKORO_BYTES = 294_750_530L
        const val MODELS = "no_backup/models"
        const val PHONON_MODEL = "$MODELS/$PHONON_SHA/$PHONON_FILE"
        const val KOKORO_MODEL = "$MODELS/$KOKORO_SHA/$KOKORO_FILE"
        const val PATH = "v1/kokoro.litertlm"
        const val PAGES = 30
        const val OVER_A_MINUTE_S = 61L
        const val KILL_AT_PERCENT = 40
        const val PERCENT = 100
        const val FAST_RATE = 16L * 1024 * 1024
        const val SLOW_RATE = 256L * 1024
        const val SLACK_BYTES = 64L * 1024
        const val GAP_MS = 150L
        const val SAMPLE_MS = 10L
        const val STARTED_MS = 3_000L
        const val FIRST_AUDIO_MS = 90_000L
        const val EPISODE_MS = 50L
        const val GOES_ON_MS = 10_000L
        const val WAIT_MS = 15_000L
        const val SHORT_MS = 3_000L
        const val OFFER_WAIT_MS = 5_000L
        const val READY_S = 20.0 // §5.4's low watermark

        /** The minute lines report the buffer; three of them, for a voice that only just keeps up. */
        const val FILL_MS = 200_000L
        const val BENCHMARK_MS = 60_000L // 15 s, after the engine starts, once the install is seen

        /** §11.3: Live at a speed when R_hot = 0.7 x R_cool reaches 1.0 at that speed's band. */
        const val R_HOT_PER_COOL = 0.7
        const val KOKORO_RUNGS = 2 // GPU, then CPU (§11.1)
        const val LIVE_RHO = 1.0
        const val SWITCH_MS = 90_000L
        const val DOWNLOAD_MS = 120_000L
        const val INSTALL_MS = 120_000L
        const val WAIT_S = 10L
    }
}
