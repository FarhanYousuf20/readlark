// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * P5-02, A5 T-13: Phonon (87 MB) from its real Hugging Face mirror, through DownloadManager and the
 * app's host allow-list, verified and installed. Needs the internet, so it runs only when asked:
 * `am instrument -w -e realMirror true -e class <this class> com.publicshare.readlark.e2e/…`.
 * It proves that the allow-list admits the mirror and every host it redirects to, so a CDN change
 * shows up here rather than on a listener's phone.
 */
@RunWith(AndroidJUnit4::class)
class RealMirrorE2eTest {
    private val device = Device()

    @Before fun freshInstall() {
        val asked = InstrumentationRegistry.getArguments().getString("realMirror") == "true"
        assumeTrue("opt-in: -e realMirror true", asked)
        device.clearApp()
    }

    @After fun stop() {
        device.cancelDownload()
        device.forceStop()
    }

    @Test fun phononDownloadsFromHuggingFaceAndInstalls() {
        device.downloadModel("phonon-31m-v1")
        device.launch() // a cached app does not poll
        val model = "no_backup/models/$PHONON_SHA/$PHONON_FILE"
        val installed = device.within(DOWNLOAD_MS) { device.appFileSize(model) == PHONON_BYTES }
        val log = Regex("model_download\\s.*").findAll(device.diagnostics()).joinToString("\n") { it.value }
        assertTrue("installed; log:\n$log", installed)
    }

    private companion object {
        const val DOWNLOAD_MS = 10 * 60_000L
    }
}
