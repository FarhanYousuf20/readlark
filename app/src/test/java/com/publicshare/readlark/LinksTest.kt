// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URI

/**
 * P5-06: every outbound link from one GitHub owner (owner, 7 Dec 2026). With none set yet (P0-08)
 * every link is a placeholder that never resolves, and release builds refuse it; with one, they
 * point only at the project's own GitHub pages, over HTTPS, and Support opens GitHub Sponsors.
 */
class LinksTest {
    @Test fun noOwnerYetMeansPlaceholdersThatNeverResolve() {
        listOf(null, "", "  ").forEach { owner ->
            val links = Links.of(owner)
            assertTrue(links.placeholder)
            links.all.forEach { assertEquals("$owner: $it", "readlark.invalid", URI(it).host) }
        }
    }

    @Test fun anOwnerGivesTheProjectsOwnPagesOnly() {
        val links = Links.of("Example-Owner")
        assertFalse(links.placeholder)
        assertEquals("https://github.com/Example-Owner/readlark", links.source)
        assertEquals("https://github.com/Example-Owner/readlark/issues/new?template=bug_report.yml", links.newIssue)
        assertEquals("https://example-owner.github.io/readlark/privacy/", links.privacy)
        assertEquals("https://github.com/sponsors/Example-Owner", links.donate)
        links.all.forEach {
            val uri = URI(it)
            assertEquals(it, "https", uri.scheme)
            assertTrue(it, uri.host == "github.com" || uri.host == "example-owner.github.io")
        }
    }

    @Test fun anOwnerThatIsNotAGithubNameIsRefused() {
        listOf("a/b", "evil.com", "-x", "x y", "a".repeat(40)).forEach { owner ->
            assertTrue(owner, Links.of(owner).placeholder)
        }
    }
}
