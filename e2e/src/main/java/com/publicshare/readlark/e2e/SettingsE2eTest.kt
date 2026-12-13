// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import android.content.ComponentName
import android.graphics.Color
import android.os.SystemClock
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

/**
 * P4-13a, ST1 on real settings. F09-AT01: the theme switches at once while the sample plays, with
 * no restart and no audio gap. F09-AT08: Hide title on, the media session and the notification show
 * "Readlark" and "Listening", never the book's title.
 */
@RunWith(AndroidJUnit4::class)
class SettingsE2eTest {
    private val device = Device()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var controller: MediaController? = null

    @Before fun fresh() = device.clearApp()

    @After fun stop() {
        onMain { controller?.release() }
        device.forceStop()
    }

    @Test fun f09At01ThemeSwitchesAtOnceAndTheAudioGoesOn() {
        playTheSampleThenOpenSettings()
        val c = watcher()
        listOf("Dark" to true, "Light" to false, "Dark" to true, "System" to systemDark()).forEach { (theme, dark) ->
            val before = onMain { c.currentPosition }
            device.tap(theme)
            assertTrue("$theme applies at once", device.within(SWITCH_MS) { groundIsDark() == dark })
            assertEquals("no restart: still Settings", "Settings", device.routeTitle())
            SystemClock.sleep(SETTLE_MS)
            assertTrue("still playing", onMain { c.playWhenReady })
            assertTrue("and moving on", onMain { c.currentPosition } > before)
        }
    }

    @Test fun f09At08HideTitleShowsOnlyReadlarkAndListening() {
        playTheSampleThenOpenSettings()
        val c = watcher()
        assertEquals(SAMPLE_TITLE, onMain { c.mediaMetadata.title?.toString() })
        device.tap("Hide title on lock screen")
        val hidden = device.within(WAIT_MS) { onMain { c.mediaMetadata.title?.toString() } == "Readlark" }
        assertTrue("the session hides it", hidden)
        assertEquals("Listening", onMain { c.mediaMetadata.artist?.toString() })
        device.ui.openNotification()
        try {
            val listening = device.within(WAIT_MS) { device.ui.hasObject(By.textContains("Listening")) }
            assertTrue("the notification says Listening", listening)
            assertFalse("and never the title", device.ui.hasObject(By.textContains(SAMPLE_TITLE)))
        } finally {
            device.shell("cmd statusbar collapse")
        }
    }

    private fun playTheSampleThenOpenSettings() {
        device.launch()
        device.tap("Try the sample")
        device.readerShows()
        device.tap("Play")
        SystemClock.sleep(SETTLE_MS)
        device.ui.pressBack()
        assertEquals("Library", device.waitForRoute("Library"))
        device.tap("Settings")
        assertEquals("Settings", device.waitForRoute("Settings"))
    }

    private fun watcher(): MediaController {
        val token = SessionToken(instrumentation.context, ComponentName(APP, "$CODE.playback.PlaybackService"))
        return MediaController.Builder(instrumentation.context, token).buildAsync().get(WAIT_S, TimeUnit.SECONDS)
            .also { controller = it }
    }

    /** The app's ground, sampled away from text: dark or light. */
    private fun groundIsDark(): Boolean {
        val shot = instrumentation.uiAutomation.takeScreenshot() ?: return false
        return try {
            val px = shot.getPixel(shot.width - EDGE_PX, shot.height / 2)
            (Color.red(px) + Color.green(px) + Color.blue(px)) / CHANNELS < DARK_BELOW
        } finally {
            shot.recycle()
        }
    }

    private fun systemDark() = "yes" in device.shell("cmd uimode night")

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    private companion object {
        const val SAMPLE_TITLE = "The Quiet Engine"
        const val WAIT_MS = 15_000L
        const val WAIT_S = 15L
        const val SWITCH_MS = 3_000L
        const val SETTLE_MS = 2_000L
        const val EDGE_PX = 4
        const val CHANNELS = 3
        const val DARK_BELOW = 100
    }
}
