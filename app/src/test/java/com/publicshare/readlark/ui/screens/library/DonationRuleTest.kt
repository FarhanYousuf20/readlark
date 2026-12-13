// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.library

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** U31, F10-AT05, F10-AT06: when the donation card shows. */
class DonationRuleTest {
    private val tenHours = 10L * 60 * 60
    private val later = 60_000L

    private fun shows(listened: Long, dismissed: Boolean = false, age: Long = later, preparing: Boolean = false) =
        DonationRule.shows(listened, dismissed, age, preparing)

    @Test fun f10At05NotAt9h59ShownAt10h() {
        assertFalse("9 h 59 min", shows(tenHours - 60))
        assertTrue("10 h", shows(tenHours))
    }

    @Test fun f10At05DismissedNeverAgainAcross20Restarts() {
        repeat(20) { restart ->
            val listened = tenHours + restart * 3_600L
            assertFalse("restart $restart", shows(listened, dismissed = true))
        }
    }

    @Test fun f10At06NeverWhilePreparing() {
        assertFalse(shows(tenHours, preparing = true))
    }

    @Test fun neverInTheFirstFiveSeconds() {
        assertFalse(shows(tenHours, age = 4_999))
        assertTrue(shows(tenHours, age = 5_000))
    }
}
