// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * P4-14b. F10-AT07 (the browser half; no browser is LicenceCatalogTest): each About link leaves the
 * app for the phone's browser, never a view inside the app. ST4 shows the version.
 */
@RunWith(AndroidJUnit4::class)
class AboutE2eTest {
    private val device = Device()

    @Before fun fresh() = device.clearApp()

    @After fun stop() {
        device.forceStop()
        BROWSERS.forEach { device.shell("am force-stop $it") }
    }

    @Test fun f10At07EveryLinkOpensTheBrowser() {
        listOf("Source code", "Privacy policy", "Support the project").forEach { link ->
            openAbout()
            device.tap(link)
            assertTrue("'$link' left the app for a browser", device.within(WAIT_MS) { device.foreground() != APP })
            assertTrue("a browser took it: ${device.foreground()}", device.foreground() in BROWSERS)
            device.forceStop()
        }
    }

    @Test fun aboutShowsTheVersion() {
        openAbout()
        assertTrue(device.within(WAIT_MS) { device.seesText("free and open source") })
    }

    private fun openAbout() {
        device.skipWelcome()
        device.launch()
        assertEquals("Library", device.waitForRoute("Library"))
        device.tap("Settings")
        device.tap("About Readlark")
        assertEquals("About", device.waitForRoute("About"))
    }

    private companion object {
        const val WAIT_MS = 15_000L
        val BROWSERS = setOf("com.android.chrome", "com.android.browser", "org.chromium.webview_shell")
    }
}
