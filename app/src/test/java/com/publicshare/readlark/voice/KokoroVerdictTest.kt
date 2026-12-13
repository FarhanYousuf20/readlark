// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.voice

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Kokoro's failed GPU start (owner, 8 Dec 2026): not compatible until the next app version. */
class KokoroVerdictTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun aFailedStartHoldsUntilTheAppChanges() {
        val dir = tmp.newFolder("engines")
        assertFalse(KokoroVerdict(dir, "41").failed())
        KokoroVerdict(dir, "41").markFailed()
        assertTrue("remembered across starts", KokoroVerdict(dir, "41").failed())
        assertFalse("an app update tries again", KokoroVerdict(dir, "42").failed())
    }
}
