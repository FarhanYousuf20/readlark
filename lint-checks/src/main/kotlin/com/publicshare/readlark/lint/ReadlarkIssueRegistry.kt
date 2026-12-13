// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.lint

import com.android.tools.lint.client.api.IssueRegistry
import com.android.tools.lint.client.api.Vendor
import com.android.tools.lint.detector.api.CURRENT_API
import com.android.tools.lint.detector.api.Issue

/** Readlark's lint rules: theme-only colours (P1-03) and no automatic playback (I5). */
class ReadlarkIssueRegistry : IssueRegistry() {
    override val issues: List<Issue> = listOf(HardcodedColorDetector.ISSUE, AutoPlayDetector.ISSUE)
    override val api: Int = CURRENT_API
    override val vendor: Vendor = Vendor(vendorName = "Readlark", identifier = "readlark-lint")
}
