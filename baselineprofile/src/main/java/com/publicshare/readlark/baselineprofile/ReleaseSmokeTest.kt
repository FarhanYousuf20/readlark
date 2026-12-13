// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.baselineprofile

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * P6-01a: the R8-shrunk release build still works, since a missing keep rule shows only at run time.
 * The first run's sample book plays in the phone's voice, then Phonon downloads from its real
 * Hugging Face mirror (DownloadManager, the SHA-256 check) and is benchmarked, which runs MediaPipe's
 * JNI. Needs the internet; run it only when asked: `-e releaseSmoke true`.
 */
@RunWith(AndroidJUnit4::class)
class ReleaseSmokeTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)

    @Before fun asked() {
        val on = InstrumentationRegistry.getArguments().getString("releaseSmoke") == "true"
        org.junit.Assume.assumeTrue("opt-in: -e releaseSmoke true", on)
    }

    @Test fun theShrunkBuildReadsAndRunsTheNaturalVoice() {
        device.executeShellCommand("pm clear $APP")
        val launch = instrumentation.context.packageManager.getLaunchIntentForPackage(APP)!!
        instrumentation.context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        find("ON1", By.pkg(APP).text("Try the sample")).click()

        find("the sample opens", By.pkg(APP).desc("Play")).click()
        assertTrue("the phone voice plays", device.wait(Until.hasObject(By.pkg(APP).desc("Pause")), PLAY_MS))
        device.findObject(By.pkg(APP).desc("Pause"))?.click()

        device.pressBack()
        find("VO1", By.pkg(APP).desc(VOICE_CHIP)).click()
        val downloads = device.wait(Until.findObjects(By.pkg(APP).text("Download")), WAIT_MS).orEmpty()
        assertTrue("Kokoro and Phonon offered: ${downloads.size}", downloads.size == 2)
        downloads[1].click() // Phonon (87 MB), after Kokoro
        device.wait(Until.findObject(By.pkg(APP).text("Use mobile data")), SHORT_MS)?.click() // a metered emulator
        val result = Pattern.compile("This phone keeps up to .*|On this phone this voice prepares audio ahead.*")
        val benchmarked = device.wait(Until.hasObject(By.pkg(APP).text(result)), DOWNLOAD_MS)
        assertTrue("downloaded, verified and benchmarked", benchmarked)
    }

    private fun find(what: String, selector: BySelector): UiObject2 =
        device.wait(Until.findObject(selector), WAIT_MS) ?: error("$what: not shown")

    private companion object {
        const val VOICE_CHIP = "Voice: Phone voice. Change voice"
        const val WAIT_MS = 15_000L
        const val SHORT_MS = 5_000L
        const val PLAY_MS = 30_000L
        const val DOWNLOAD_MS = 10 * 60_000L
    }
}
