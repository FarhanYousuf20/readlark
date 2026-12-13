// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * P4-14c, SH5 on a device (F10-AT05; the rule itself is U31 on the JVM): not at 9 h 59 min, shown at
 * 10 h on the Library, and once dismissed never again across restarts. "Support the project" opens
 * the browser and also ends the card.
 */
@RunWith(AndroidJUnit4::class)
class DonationE2eTest {
    private val device = Device()

    /** Ten hours of listening means books in the Library: the card sits at the top of the list. */
    @Before fun fresh() {
        device.clearApp()
        device.seedBooks(1)
    }

    @After fun stop() {
        device.forceStop()
        device.shell("am force-stop com.android.chrome")
    }

    @Test fun f10At05NotBeforeTenHoursThenOnceAndNeverAgain() {
        device.setListened(TEN_HOURS_S - ONE_MINUTE_S)
        library()
        SystemClock.sleep(PAST_START_MS)
        assertFalse("not at 9 h 59 min", device.seesText(TITLE))
        device.forceStop()

        device.setListened(TEN_HOURS_S)
        library()
        assertTrue("shown at 10 h", device.within(WAIT_MS) { device.seesText(TITLE) })
        device.tap("No thanks")
        assertTrue(device.within(WAIT_MS) { !device.seesText(TITLE) })
        repeat(RESTARTS) {
            device.forceStop()
            library()
            SystemClock.sleep(PAST_START_MS)
            assertFalse("never again (restart ${it + 1})", device.seesText(TITLE))
        }
    }

    @Test fun supportOpensTheBrowserAndEndsTheCard() {
        device.setListened(TEN_HOURS_S)
        library()
        assertTrue(device.within(WAIT_MS) { device.seesText(TITLE) })
        device.tap("Support the project")
        assertTrue("the browser", device.within(WAIT_MS) { device.foreground() != APP })
        device.forceStop()
        library()
        SystemClock.sleep(PAST_START_MS)
        assertFalse("never again", device.seesText(TITLE))
    }

    private fun library() {
        device.launch()
        assertEquals("Library", device.waitForRoute("Library"))
    }

    private companion object {
        const val TITLE = "10 hours of listening"
        const val TEN_HOURS_S = 36_000L
        const val ONE_MINUTE_S = 60L
        const val PAST_START_MS = 6_000L // the card never shows in the first 5 s
        const val WAIT_MS = 15_000L
        const val RESTARTS = 5
    }
}
