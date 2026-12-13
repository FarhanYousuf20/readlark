// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import android.content.ComponentName
import android.os.Build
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
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TestName
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

/**
 * P4-08d: the sample book read aloud by the phone's voice, driven by taps as a listener would.
 * - UF4 / F03-AT03: pause mid-text, process death, reopen: the player is back at the start of the
 *   sentence it paused in, and Play goes on from there.
 * - UF6 / F03-AT06 (controller half) and A5 AT-08 with a book loaded: another app's controller,
 *   like a headset or car, sees one chapter titled with the book, and its next and previous move
 *   about 30 s, snapped to a sentence start; it gets no book data beyond what the lock screen shows.
 * - F03-AT10: on a fresh install, Play shows the media notification with no permission prompt.
 */
@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions") // one test per acceptance test (UF4, UF6, UF7, SY4, F03-AT04, AT10), plus helpers
class PlaybackE2eTest {
    private val device = Device()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var controller: MediaController? = null

    @get:Rule val test = TestName()

    /** A fresh app for each test, except AT04's second phase, which needs the first phase's place. */
    @Before fun fresh() {
        if (test.methodName != "at04AfterTheRebootResume") device.clearApp()
    }

    @After fun stop() {
        onMain { controller?.release() }
        device.forceStop()
    }

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    /** The Reader's elapsed time ("0:12"), in seconds. */
    private fun elapsed(): Int {
        val text = device.ui.findObject(By.pkg(APP).text(Pattern.compile("\\d+:\\d\\d")))?.text ?: return -1
        val (m, s) = text.split(':').map(String::toInt)
        return m * SECONDS_PER_MINUTE + s
    }

    private fun sampleInTheReader() {
        device.launch()
        device.tap("Try the sample")
        device.readerShows()
    }

    private fun playUntil(seconds: Int) {
        device.tap("Play")
        assertTrue("playing past $seconds s", device.within(PLAY_MS) { elapsed() >= seconds })
    }

    @Test fun uf4ResumesAtTheSameSentenceAfterProcessDeath() {
        sampleInTheReader()
        playUntil(PLAY_S)
        device.tap("Pause")
        SystemClock.sleep(SETTLE_MS)
        val paused = elapsed()
        device.ui.pressHome()
        device.killProcess() // the service is still in the foreground after a pause (F03)
        device.resume()
        device.readerShows()
        assertTrue("the place is back", device.within(WAIT_MS) { elapsed() > 0 })
        val resumed = elapsed()
        val sameSentence = resumed in paused - SENTENCE_S..paused
        assertTrue("at the start of the sentence it paused in: $paused -> $resumed", sameSentence)
        assertTrue("it shows Play, not Pause: nothing plays by itself (I5)", device.sees("Play"))
        device.tap("Play")
        assertTrue("and plays on from there", device.within(PLAY_MS) { elapsed() > resumed })
    }

    @Test fun anotherAppsHeadsetSkipsAbout30sAndSeesOnlyTheChapter() {
        sampleInTheReader()
        playUntil(PLAY_S)
        val token = SessionToken(instrumentation.context, ComponentName(APP, "$CODE.playback.PlaybackService"))
        val c = MediaController.Builder(instrumentation.context, token).buildAsync().get(WAIT_S, TimeUnit.SECONDS)
        controller = c
        assertTrue(device.within(WAIT_MS) { onMain { c.mediaItemCount } == 1 }) // 6 pages: one chapter
        assertEquals("The Quiet Engine", onMain { c.mediaMetadata.title.toString() })
        assertEquals("Pages 1–6", onMain { c.mediaMetadata.artist.toString() })
        assertTrue("no book data in another app's session extras (A6)", onMain { c.sessionExtras.isEmpty })
        assertTrue(onMain { c.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT) })

        val before = onMain { c.currentPosition }
        onMain { c.seekToNext() } // a headset's Next (F03: forward 30 s)
        assertTrue("moved on", device.within(WAIT_MS) { onMain { c.currentPosition } > before + SNAP_MIN_MS })
        val after = onMain { c.currentPosition }
        assertTrue("about 30 s, snapped to a sentence start: $before -> $after", after - before in SNAP_MIN_MS..SKIP_MS)
        onMain { c.seekToPrevious() } // Previous: back 30 s
        assertTrue("moved back", device.within(WAIT_MS) { onMain { c.currentPosition } < after - SNAP_MIN_MS })
    }

    /** SY4: a PDF shared in while a book plays: the import runs, that book keeps playing, the new one opens paused. */
    @Test fun sy4SharingWhilePlayingKeepsTheBookPlaying() {
        sampleInTheReader()
        playUntil(2)
        val token = SessionToken(instrumentation.context, ComponentName(APP, "$CODE.playback.PlaybackService"))
        val c = MediaController.Builder(instrumentation.context, token).buildAsync().get(WAIT_S, TimeUnit.SECONDS)
        controller = c
        device.shareFile(device.file("shared.pdf", samplePdf("SY4 shared while playing")), "application/pdf")
        assertEquals("the shared book's Reader", "shared", device.waitForRoute("shared"))
        val showsPlay = device.within(WAIT_MS) { device.sees("Play") }
        if (!showsPlay) {
            val dir = instrumentation.context.getExternalFilesDir(null)
            if (dir != null) device.ui.takeScreenshot(java.io.File(dir, "sy4.png"))
        }
        assertTrue("the new book's Reader shows Play", showsPlay)
        assertTrue("the sample still plays", onMain { c.isPlaying })
        assertEquals("The Quiet Engine", onMain { c.mediaMetadata.title.toString() })
    }

    /** Another app's controller, to watch the audio from outside while the Reader changes. */
    private fun watcher(): MediaController {
        val token = SessionToken(instrumentation.context, ComponentName(APP, "$CODE.playback.PlaybackService"))
        return MediaController.Builder(instrumentation.context, token).buildAsync().get(WAIT_S, TimeUnit.SECONDS)
            .also { controller = it }
    }

    /**
     * F07-AT05: switching Page and Text view while playing never interrupts the audio, and each view
     * shows the sentence being read (the Text view's highlight is its own test; here, the page's).
     */
    @Test fun f07At05SwitchingViewsKeepsTheAudioGoing() {
        sampleInTheReader()
        playUntil(2)
        assertTrue("the page shows the sentence", device.within(WAIT_MS) { pagePixels().highlight != null })
        val c = watcher()
        val before = onMain { c.currentPosition }
        device.tap("Text view")
        assertTrue("the text view shows the book", device.within(WAIT_MS) { device.seesText(SAMPLE_OPENING) })
        device.tap("Page view")
        assertTrue("back on the page, the sentence again", device.within(WAIT_MS) { pagePixels().highlight != null })
        SystemClock.sleep(SETTLE_MS)
        assertTrue("still playing", onMain { c.isPlaying })
        assertTrue("and moving on", onMain { c.currentPosition } > before)
    }

    /**
     * UF9 (F08-AT01, AT06): a 15 min timer, its clock moved past the deadline: playback fades over
     * about 2 s and pauses at a sentence; the chip is off again and nothing plays after.
     */
    @Test fun uf9SleepTimerFadesAndPausesAndNothingPlaysAfter() {
        sampleInTheReader()
        playUntil(2)
        device.tap("Sleep timer off")
        assertTrue(device.sheetOpen("sleep-timer"))
        device.tap("15 min")
        assertTrue("running", device.within(WAIT_MS) { device.seesText("left of 15 min") })
        device.tap("Done")
        assertTrue("the chip counts down", device.within(WAIT_MS) { device.sees("Sleep timer, 15 minutes left") })
        val c = watcher()
        device.shell("logcat -c")
        try {
            device.skipTimer(FIFTEEN_MIN_MS)
            assertTrue("paused by the timer", device.within(TIMER_STOP_MS) { !onMain { c.playWhenReady } })
        } finally {
            device.skipTimer(0)
        }
        val log = device.shell("logcat -d -v epoch -s SleepTimer:I")
        val at = { what: String ->
            Regex("""(\d+\.\d+).*SleepTimer: $what$""", RegexOption.MULTILINE)
                .find(log)?.groupValues?.get(1)?.toDouble()
        }
        val fade = at("fade")
        val paused = at("paused")
        assertTrue("a fade, then the pause: $log", fade != null && paused != null)
        assertTrue("the fade lasts about 2 s (${paused!! - fade!!} s)", paused - fade in FADE_RANGE_S)
        device.resume()
        assertTrue("the chip is off again", device.within(WAIT_MS) { device.sees("Sleep timer off") })
        SystemClock.sleep(IDLE_AFTER_MS)
        assertFalse("nothing plays after (I5)", onMain { c.playWhenReady })
    }

    /**
     * F04-AT06: at a simulated thermal CRITICAL, synthesis stops and ready audio plays on; past it
     * the player waits with "Cooling down…"; at MODERATE it carries on by itself, and the player
     * never left "playing" (no new play(), I5).
     */
    @Test fun f04At06CoolingDownResumesByItself() {
        device.shell("dumpsys battery unplug") // not charging: the normal 90 s target, not the whole book
        try {
            sampleInTheReader()
            playUntil(AUDIO_GOES_ON_S)
            val c = watcher()
            device.thermal(CRITICAL)
            device.resume()
            device.readerShows()
            val at = elapsed()
            assertTrue("ready audio plays on", device.within(WAIT_MS) { elapsed() >= at + AUDIO_GOES_ON_S })
            // Jump past the 90 s of ready audio, a second apart: nothing more is made, so the player waits.
            var jumps = 0
            while (jumps++ < MAX_JUMPS && !device.seesText(COOLING)) {
                device.tap("Forward 30 seconds")
                SystemClock.sleep(JUMP_GAP_MS)
            }
            assertTrue("Cooling down shows", device.within(WAIT_MS) { device.seesText(COOLING) })
            assertTrue("still playing, only waiting", onMain { c.playWhenReady })
            val waitingAt = elapsed()
            device.thermal(MODERATE)
            device.resume()
            device.readerShows()
            assertTrue("carries on by itself", device.within(PLAY_MS) { elapsed() >= waitingAt + AUDIO_GOES_ON_S })
            assertFalse(device.seesText(COOLING))
            assertTrue("never paused: no play() was needed", onMain { c.playWhenReady })
        } finally {
            device.thermal(PHONE_OWN)
            device.shell("dumpsys battery reset")
        }
    }

    /** F07 tap to read on the page: a tap on a line of the third paragraph starts reading there. */
    @Test fun aTapOnThePageReadsFromThatSentence() {
        sampleInTheReader()
        SystemClock.sleep(SETTLE_MS) // the page is drawn and its line boxes loaded
        val w = device.ui.displayWidth
        val h = device.ui.displayHeight
        device.ui.click((w * TAP_X).toInt(), (h * TAP_Y).toInt()) // "It was low and even…", a minute in
        assertTrue("reading starts past the opening", device.within(PLAY_MS) { elapsed() >= TAPPED_AT_LEAST_S })
    }

    /** F07-AT10: in dark theme the page is dimmed paper, not inverted, and the highlight shows on it. */
    @Test fun f07At10DarkThemeDimsThePageAndKeepsTheHighlight() {
        device.shell("cmd uimode night yes")
        try {
            sampleInTheReader()
            playUntil(2)
            var seen = PagePixels(0, null)
            val found = device.within(WAIT_MS) { pagePixels().also { seen = it }.highlight != null }
            assertTrue("a highlight on the page", found)
            capture("RD1-dark-device.png")
            assertTrue("not inverted: light paper (${seen.paperLuminance})", seen.paperLuminance > PAPER_MIN_LUMINANCE)
            assertTrue("highlight to page ${seen.contrast} >= 1.3", seen.contrast >= HIGHLIGHT_MIN_CONTRAST)
            android.util.Log.i("F07-AT10", "paper L=${seen.paperLuminance} contrast=${seen.contrast}")
        } finally {
            device.shell("cmd uimode night no")
        }
    }

    /** A capture for the owner's look, in the e2e app's files (pulled after the run). */
    private fun capture(name: String) {
        instrumentation.context.getExternalFilesDir(null)?.let { device.ui.takeScreenshot(java.io.File(it, name)) }
    }

    private fun pagePixels(): PagePixels {
        val shot = instrumentation.uiAutomation.takeScreenshot() ?: return PagePixels(0, null)
        return try {
            PagePixels.of(shot)
        } finally {
            shot.recycle()
        }
    }

    /** F07-AT04: scrolled away while playing, the chip shows; tapping it brings the sentence back. */
    @Test fun f07At04ScrollingAwayShowsTheChip() {
        sampleInTheReader()
        device.tap("Text view")
        assertTrue(device.within(WAIT_MS) { device.seesText(SAMPLE_OPENING) })
        playUntil(2)
        val list = device.ui.findObject(By.pkg(APP).scrollable(true)).visibleBounds
        // A quick flick, as a listener would. A plain swipe: UiAutomator's fling() waits for the screen
        // to go idle, which the ticking player card delays past the chip's 5 s.
        val x = list.centerX()
        // A loaded emulator can move the list less than a paragraph per flick: flick until the opening is
        // gone. Each screen query is slow on API 28, so the chip's 5 s allow only a few after the last flick.
        var flicks = 0
        var away: Boolean
        do {
            device.ui.swipe(x, list.bottom - FLICK_MARGIN, x, list.top + FLICK_MARGIN, FLICK_STEPS)
            away = !device.seesText(SAMPLE_OPENING) // just after the drag: the view stayed where it was put
        } while (!away && ++flicks < MAX_FLICKS)
        assertTrue("scrolled away, and no auto-scroll back after the drag", away)
        // The chip lasts 5 s from the last drag (F07): tap it as soon as it shows.
        var chip: androidx.test.uiautomator.UiObject2? = null
        val shown = device.within(WAIT_MS) {
            chip = findChip()
            chip != null
        }
        assertTrue("the chip shows", shown)
        try {
            chip!!.click()
        } catch (@Suppress("SwallowedException") e: androidx.test.uiautomator.StaleObjectException) {
            findChip()!!.click() // redrawn under us (the player card ticks): the same chip, found again
        }
        assertTrue("back to the sentence", device.within(WAIT_MS) { device.seesText(SAMPLE_OPENING) })
        assertTrue("the chip goes", device.within(WAIT_MS) { !device.sees(BACK_CHIP) })
    }

    private fun findChip() =
        device.ui.findObject(By.pkg(APP).text(BACK_CHIP)) ?: device.ui.findObject(By.pkg(APP).desc(BACK_CHIP))

    /** F07-AT08: a page that cannot be drawn shows the error and Try again; audio goes on; Try again recovers. */
    @Test fun f07At08APageErrorNeverStopsTheAudio() {
        device.failPages(true)
        try {
            sampleInTheReader()
            assertTrue("the page error", device.within(WAIT_MS) { device.sees(PAGE_ERROR) })
            playUntil(2)
            assertTrue("audio goes on (I11)", device.within(WAIT_MS) { elapsed() >= AUDIO_GOES_ON_S })
            device.failPages(false)
            device.resume() // back to the Reader (the hook was on top)
            device.readerShows()
            device.tap("Try again")
            assertTrue("Try again recovers", device.within(WAIT_MS) { !device.sees(PAGE_ERROR) })
        } finally {
            device.failPages(false)
        }
    }

    /** P4-10b: the page view plays with the page drawn; a capture for the owner's look at RD1. */
    @Test fun thePageViewShowsThePageWhilePlaying() {
        sampleInTheReader()
        playUntil(PLAY_S)
        assertFalse("no page error", device.sees(PAGE_ERROR))
        capture("RD1-device.png")
        device.tap("Text view")
        assertTrue("the text view shows the book", device.within(WAIT_MS) { device.seesText(SAMPLE_OPENING) })
        capture("RD2-device.png")
    }

    @Test fun f03At10PlayShowsMediaControlsWithNoPermissionPrompt() {
        sampleInTheReader()
        playUntil(1)
        assertFalse("no permission prompt", "permissioncontroller" in device.foreground())
        val shade = device.shell("dumpsys notification --noredact")
        assertTrue("the media notification is posted", Regex("pkg=$APP[^\\n]*").containsMatchIn(shade))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val packageInfo = device.shell("dumpsys package $APP")
            val granted = packageInfo.contains("android.permission.POST_NOTIFICATIONS: granted=true")
            assertFalse("notifications were never granted", granted)
        }
    }

    /**
     * F03-AT04, phase 1 of 2 (`scripts/check-reboot.sh` reboots the phone in between): play the
     * sample, pause, and log where it paused.
     */
    @Test fun at04BeforeTheRebootPause() {
        assumeTrue("run by scripts/check-reboot.sh", InstrumentationRegistry.getArguments().getString("reboot") == "1")
        sampleInTheReader()
        playUntil(PLAY_S)
        device.tap("Pause")
        SystemClock.sleep(SETTLE_MS)
        android.util.Log.i("AT04", "paused ${elapsed()}")
    }

    /** F03-AT04, phase 2: after the reboot, the sample opens at the start of the same sentence. */
    @Test fun at04AfterTheRebootResume() {
        val paused = InstrumentationRegistry.getArguments().getString("pausedAt")?.toIntOrNull()
        assumeTrue("run by scripts/check-reboot.sh", paused != null)
        device.launch()
        device.tap("The Quiet Engine")
        device.readerShows()
        assertTrue("the place is back", device.within(WAIT_MS) { elapsed() > 0 })
        val resumed = elapsed()
        assertTrue("same sentence after a reboot: $paused -> $resumed", resumed in paused!! - SENTENCE_S..paused)
        assertTrue("nothing plays by itself (I5)", device.sees("Play"))
    }

    /**
     * UF7 / F03-AT07: headphones out pause playback within 200 ms. Only the system (or root) can send
     * the noisy broadcast, so `scripts/check-noisy.sh` runs this with `-e noisy true` and sends it as
     * root when the log says "UF7 ready". This APK hears the same broadcast, which times its arrival.
     */
    @Test fun uf7HeadphonesOutPauseWithin200ms() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("run by scripts/check-noisy.sh", args.getString("noisy") == "true")
        val heard = java.util.concurrent.atomic.AtomicLong(0)
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: android.content.Context, intent: android.content.Intent) {
                heard.compareAndSet(0, SystemClock.elapsedRealtime())
            }
        }
        val filter = android.content.IntentFilter(android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        androidx.core.content.ContextCompat.registerReceiver(
            instrumentation.context, receiver, filter, androidx.core.content.ContextCompat.RECEIVER_EXPORTED,
        )
        try {
            sampleInTheReader()
            playUntil(2)
            val token = SessionToken(instrumentation.context, ComponentName(APP, "$CODE.playback.PlaybackService"))
            val c = MediaController.Builder(instrumentation.context, token).buildAsync().get(WAIT_S, TimeUnit.SECONDS)
            controller = c
            val paused = java.util.concurrent.atomic.AtomicLong(0)
            onMain {
                c.addListener(
                    object : Player.Listener {
                        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                            if (!playWhenReady) paused.compareAndSet(0, SystemClock.elapsedRealtime())
                        }
                    },
                )
            }
            android.util.Log.i("UF7", "ready")
            assertTrue("the noisy broadcast arrived", device.within(NOISY_WAIT_MS) { heard.get() != 0L })
            assertTrue("it paused", device.within(WAIT_MS) { paused.get() != 0L })
            val latency = paused.get() - heard.get()
            android.util.Log.i("UF7", "paused $latency ms after the broadcast")
            assertTrue("paused within 200 ms ($latency ms)", latency <= NOISY_MS)
        } finally {
            instrumentation.context.unregisterReceiver(receiver)
        }
    }

    private companion object {
        const val BACK_CHIP = "Back to the sentence"
        const val MAX_FLICKS = 3
        const val PAPER_MIN_LUMINANCE = 0.6
        const val AUDIO_GOES_ON_S = 3
        const val CRITICAL = 4 // PowerManager.THERMAL_STATUS_CRITICAL
        const val MODERATE = 2
        const val PHONE_OWN = -1
        const val COOLING = "Cooling down"
        const val MAX_JUMPS = 5
        const val JUMP_GAP_MS = 1_000L
        const val FIFTEEN_MIN_MS = 15 * 60_000L
        const val TIMER_STOP_MS = 30_000L // the sentence playing, then the 2 s fade
        val FADE_RANGE_S = 1.8..3.0
        const val IDLE_AFTER_MS = 10_000L
        const val TAP_X = 0.35
        const val TAP_Y = 0.43
        const val TAPPED_AT_LEAST_S = 15
        const val HIGHLIGHT_MIN_CONTRAST = 1.3
        const val PAGE_ERROR = "This page couldn't be shown. The audio is not affected."
        const val FLICK_MARGIN = 100
        const val FLICK_STEPS = 10
        const val SAMPLE_OPENING = "By the time the river froze" // the sample's first sentence
        const val NOISY_WAIT_MS = 60_000L
        const val NOISY_MS = 200L
        const val SECONDS_PER_MINUTE = 60
        const val PLAY_S = 8
        const val PLAY_MS = 60_000L
        const val WAIT_MS = 15_000L
        const val WAIT_S = 30L
        const val SETTLE_MS = 1_000L
        const val SENTENCE_S = 10 // a unit is under 124 phonemes: well under 10 s
        const val SKIP_MS = 30_000L
        const val SNAP_MIN_MS = 20_000L
    }
}
