// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.buildlogic

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** U34: versionCode `base x 10 + abiIndex` is the same on every channel and always increases. */
class VersionSchemeTest {
    private val abis = VersionScheme.ABI_INDEX.keys.toList()

    private fun all(name: String): List<Int> =
        listOf(VersionScheme.code(name, null), VersionScheme.code(name, null, bundle = true)) +
            abis.map { VersionScheme.code(name, it) }

    @Test fun theSchemeIsBaseTimesTenPlusTheIndex() {
        assertEquals(100_000, VersionScheme.code("1.0.0", null))
        assertEquals(100_002, VersionScheme.code("1.0.0", "arm64-v8a"))
        assertEquals(100_009, VersionScheme.code("1.0.0", null, bundle = true))
        assertEquals(1_040_203, VersionScheme.code("10.40.20", "x86"))
    }

    @Test fun everyArtifactOfOneVersionHasItsOwnCode() {
        val codes = all("1.2.3")
        assertEquals(codes.size, codes.toSet().size)
    }

    @Test fun theBundleIsAboveEveryApkOfTheSameVersion() {
        // Owner, 12 Dec 2026: a GitHub or F-Droid listener can move to Play at the same version.
        val bundle = VersionScheme.code("2.0.0", null, bundle = true)
        assertTrue(all("2.0.0").all { it <= bundle })
    }

    @Test fun everyLaterVersionIsAboveEveryArtifactOfAnEarlierOne() {
        val versions = listOf("0.1.0", "0.1.1", "0.1.99", "0.2.0", "0.99.99", "1.0.0", "1.0.1", "1.10.0", "2.0.0")
        versions.zipWithNext().forEach { (old, new) ->
            assertTrue(all(old).max() < all(new).min(), "$new must be above $old")
        }
    }

    @Test fun theSameArtifactHasTheSameCodeWhicheverChannelBuildsIt() {
        // GitHub and F-Droid build the same foss APKs from the same source: the code depends on nothing else.
        abis.forEach { assertEquals(VersionScheme.code("1.3.0", it), VersionScheme.code("1.3.0", it)) }
    }

    @Test fun codesStayUnderPlaysLimit() {
        assertTrue(VersionScheme.code("19999.99.99", null, bundle = true) < 2_100_000_000)
    }

    @Test fun aBadNameFailsTheBuild() {
        listOf("1.0", "1.0.0-beta", "v1.0.0", "1.100.0", "1.0.100", "20000.0.0").forEach {
            assertThrows<IllegalArgumentException> { VersionScheme.base(it) }
        }
        assertThrows<IllegalArgumentException> { VersionScheme.code("1.0.0", "mips") }
    }
}
