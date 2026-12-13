// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.buildlogic

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class LicenceBoundaryTest {
    private val licences = mapOf(
        ":tts-api" to "Apache-2.0",
        ":tts-system" to "Apache-2.0",
        ":playback" to "GPL-3.0-or-later",
        ":app" to "GPL-3.0-or-later",
    )

    @Test fun `apache module depending on apache module is fine`() {
        assertEquals(emptyList<String>(), LicenceBoundary.violations(":tts-system", licences, listOf(":tts-api")))
    }

    @Test fun `gpl module may depend on anything`() {
        assertEquals(emptyList<String>(), LicenceBoundary.violations(":app", licences, listOf(":tts-api", ":playback")))
    }

    @Test fun `apache module depending on a gpl module is a violation`() {
        val v = LicenceBoundary.violations(":tts-api", licences, listOf(":playback"))
        assertEquals(1, v.size)
        assertTrue(v[0].contains(":tts-api is Apache-2.0 but depends on :playback"))
    }

    @Test fun `unlisted module and unlisted dependency are violations`() {
        assertEquals(1, LicenceBoundary.violations(":new", licences, emptyList()).size)
        assertTrue(LicenceBoundary.violations(":tts-api", licences, listOf(":mystery"))[0].contains(":mystery"))
    }

    @Test fun `unknown licence id is a violation`() {
        assertTrue(LicenceBoundary.violations(":x", mapOf(":x" to "MIT"), emptyList())[0].contains("unknown licence"))
    }

    @Test fun `a module listing itself is ignored`() {
        assertEquals(emptyList<String>(), LicenceBoundary.violations(":tts-api", licences, listOf(":tts-api")))
    }

    @Test fun `parse reads the properties format and rejects garbage`() {
        val m = LicenceBoundary.parse("# comment\n\n:a = Apache-2.0\n:b=GPL-3.0-or-later\n")
        assertEquals(mapOf(":a" to "Apache-2.0", ":b" to "GPL-3.0-or-later"), m)
        assertThrows<IllegalArgumentException> { LicenceBoundary.parse("nonsense") }
    }
}
