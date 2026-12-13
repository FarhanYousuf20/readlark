// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark

import java.util.Locale

/**
 * Every outbound link (F10, P5-06), in one place. Opened only in the browser by the listener's tap
 * (`ACTION_VIEW`); the app itself never makes a request (CLAUDE.md 4). All come from one GitHub
 * owner, `readlark.githubOwner` in `gradle.properties` (owner, 7 Dec 2026): the repository, its
 * issues with the bug template, the privacy policy on GitHub Pages, and GitHub Sponsors. Until
 * P0-08 sets it they are placeholders on `.invalid`, which by RFC 2606 never resolves, and a
 * release build refuses to be made (`checkReleaseLinks`).
 */
object Links {
    // Before [current]: an object's properties start in order.
    /** A GitHub account name: 1 to 39 letters, digits or single hyphens, not at either end. */
    private val GITHUB_NAME = Regex("[A-Za-z0-9](?:[A-Za-z0-9]|-(?=[A-Za-z0-9])){0,38}")

    private val current = of(BuildConfig.GITHUB_OWNER)

    val SOURCE: String = current.source
    val PRIVACY: String = current.privacy
    val DONATE: String = current.donate

    /** A new GitHub issue with the diagnostics template (§16, `.github/ISSUE_TEMPLATE/bug_report.yml`). */
    val NEW_ISSUE: String = current.newIssue

    const val REPO = "readlark"
    private const val PLACEHOLDER = "https://readlark.invalid"

    /** The links for [owner]; placeholders when it is unset or not a GitHub account name. */
    fun of(owner: String?): Set {
        val name = owner?.trim()?.takeIf(GITHUB_NAME::matches)
            ?: return Set(
                source = "$PLACEHOLDER/source",
                newIssue = "$PLACEHOLDER/issues/new",
                privacy = "$PLACEHOLDER/privacy",
                donate = "$PLACEHOLDER/donate",
                placeholder = true,
            )
        val repo = "https://github.com/$name/$REPO"
        return Set(
            source = repo,
            newIssue = "$repo/issues/new?template=bug_report.yml",
            // GitHub Pages serves a project at <owner>.github.io/<repo>/, the host in lower case.
            privacy = "https://${name.lowercase(Locale.ROOT)}.github.io/$REPO/privacy/",
            donate = "https://github.com/sponsors/$name",
            placeholder = false,
        )
    }

    data class Set(
        val source: String,
        val newIssue: String,
        val privacy: String,
        val donate: String,
        val placeholder: Boolean,
    ) {
        val all: List<String> get() = listOf(source, newIssue, privacy, donate)
    }
}
