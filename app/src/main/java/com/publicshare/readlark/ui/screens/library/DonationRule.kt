// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.library

/**
 * F10 SH5 (U31): the one donation card. Shown at the top of the Library once listening reaches 10
 * hours, never in the first 5 seconds after the app starts, never while the player is preparing
 * (F04), and never again once dismissed ("Support the project" or "No thanks"). The Reader has no
 * card at all. Pure, for tests.
 */
object DonationRule {
    /** F10: 10 hours of listening. */
    const val LISTENED_S = 10L * 60 * 60

    /** F10: never in the first 5 s after the app starts. */
    const val AFTER_START_MS = 5_000L

    fun shows(listenedS: Long, dismissed: Boolean, sinceStartMs: Long, preparing: Boolean): Boolean =
        !dismissed && listenedS >= LISTENED_S && sinceStartMs >= AFTER_START_MS && !preparing
}
