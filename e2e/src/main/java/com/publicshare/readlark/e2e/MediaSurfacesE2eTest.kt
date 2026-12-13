// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import android.content.ComponentName
import android.os.SystemClock
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

/**
 * UF5 (P4-08d): the sample plays, the listener presses Home and uses the media notification's
 * buttons in order, each checked through a controller; then the lock screen. Screenshots of the
 * shade and the lock screen (SY1, SY2) go to this APK's external files folder for the comparison
 * with design/screens.
 */
@RunWith(AndroidJUnit4::class)
class MediaSurfacesE2eTest {
    private val device = Device()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var controller: MediaController? = null

    @Before fun fresh() = device.clearApp()

    @After fun stop() {
        onMain { controller?.release() }
        device.shell("cmd statusbar collapse") // never leave the shade over the next test
        device.ui.pressBack()
        device.forceStop()
    }

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    private fun position(c: MediaController) = onMain { c.currentPosition }

    /**
     * Taps the shade's button described [description], then waits until [acted] says it did its job,
     * given the position at the moment of the tap and the milliseconds since.
     */
    private fun press(description: String, c: MediaController, acted: (before: Long, sinceMs: Long) -> Boolean) {
        val button = device.ui.wait(Until.findObject(By.desc(description)), WAIT_MS)
        assertTrue("the notification shows \"$description\"", button != null)
        val before = position(c)
        val tapped = SystemClock.uptimeMillis()
        button.click()
        val done = device.within(WAIT_MS) { acted(before, SystemClock.uptimeMillis() - tapped) }
        assertTrue("\"$description\" did its job ($before -> ${position(c)} ms)", done)
    }

    private fun shot(name: String) {
        val dir = instrumentation.context.getExternalFilesDir(null) ?: return
        device.ui.takeScreenshot(File(dir, "$name.png"))
    }

    @Test fun uf5NotificationButtonsEachDoTheirJob() {
        device.launch()
        device.tap("Try the sample")
        device.readerShows()
        device.tap("Play")
        val token = SessionToken(instrumentation.context, ComponentName(APP, "$CODE.playback.PlaybackService"))
        val c = MediaController.Builder(instrumentation.context, token).buildAsync().get(WAIT_S, TimeUnit.SECONDS)
        controller = c
        assertTrue("playing past 40 s", device.within(PLAY_MS) { position(c) > START_MS })
        device.ui.pressHome()
        device.ui.openNotification()
        device.ui.wait(Until.hasObject(By.text(Pattern.compile("The Quiet Engine"))), WAIT_MS)
        SystemClock.sleep(SETTLE_MS)
        shot("SY1-notification")

        press("Back 30 seconds", c) { before, _ -> position(c) in before - BACK_MAX_MS..before - SKIP_MIN_MS }
        press("Pause", c) { _, _ -> !onMain { c.isPlaying } }
        // Paused, a sentence jump is unmistakable: the position moves only because of the button.
        press("Next sentence", c) { before, _ -> position(c) > before }
        press("Previous sentence", c) { before, _ -> position(c) < before } // at a sentence start: the one before
        press("Play", c) { _, _ -> onMain { c.isPlaying } }
        press("Forward 30 seconds", c) { before, since -> position(c) - before in SKIP_MIN_MS..SKIP_MS + since }

        device.ui.pressBack()
        // SY2: a swipe lock, so the lock screen shows (the test phone has none by default).
        val lockWasOff = device.shell("locksettings get-disabled").trim() == "true"
        device.shell("locksettings set-disabled false")
        device.shell("input keyevent KEYCODE_SLEEP")
        SystemClock.sleep(SETTLE_MS)
        device.shell("input keyevent KEYCODE_WAKEUP")
        SystemClock.sleep(LOCK_MS)
        shot("SY2-lockscreen")
        device.shell("wm dismiss-keyguard")
        if (lockWasOff) device.shell("locksettings set-disabled true")
    }

    private companion object {
        const val WAIT_MS = 10_000L
        const val WAIT_S = 30L
        const val PLAY_MS = 120_000L
        const val START_MS = 40_000L
        const val SETTLE_MS = 1_500L
        const val LOCK_MS = 2_500L
        const val SKIP_MS = 30_000L
        const val SKIP_MIN_MS = 20_000L
        const val BACK_MAX_MS = 41_000L
    }
}
