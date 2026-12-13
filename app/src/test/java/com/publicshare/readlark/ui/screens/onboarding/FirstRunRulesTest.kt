// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.onboarding

import com.publicshare.readlark.voice.DeviceGate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** F11: when ON1 opens the app, when ON2 shows, and the device gate it shares with F05. */
class FirstRunRulesTest {
    @Test fun welcomeOnlyOnATrueFirstRun() {
        assertTrue(FirstRunRules.startsWithWelcome(firstRunDone = false, libraryEmpty = true, openedByShare = false))
        assertFalse("F11-AT03: left ON1 once", FirstRunRules.startsWithWelcome(true, true, openedByShare = false))
        assertFalse("a book is there", FirstRunRules.startsWithWelcome(false, false, openedByShare = false))
        assertFalse("F11-AT09: opened by a share", FirstRunRules.startsWithWelcome(false, true, openedByShare = true))
    }

    @Test fun f11At04NotBefore60sThenUntilNotNow() {
        assertFalse(offer(59))
        assertTrue(offer(60))
        assertFalse("Not now is for good", offer(9_999, dismissed = true))
        assertFalse("already installed", offer(600, installed = true))
    }

    @Test fun f11At05NeverOn32BitOrUnder3Gb() {
        val gb = 1024L * 1024 * 1024
        assertFalse("32-bit", DeviceGate.allows(is64Bit = false, totalRamBytes = 8 * gb))
        assertFalse("2 GB", DeviceGate.allows(is64Bit = true, totalRamBytes = 2 * gb))
        assertTrue("3 GB, 64-bit", DeviceGate.allows(is64Bit = true, totalRamBytes = 3 * gb))
        assertFalse(offer(600, gate = false))
    }

    private fun offer(listened: Long, dismissed: Boolean = false, gate: Boolean = true, installed: Boolean = false) =
        FirstRunRules.offerShows(listened, dismissed, gate, installed)
}
