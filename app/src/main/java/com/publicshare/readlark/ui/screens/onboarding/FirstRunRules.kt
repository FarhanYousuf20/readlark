// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.onboarding

/** F11's first-run rules, pure for tests. */
object FirstRunRules {
    /** [A] F11 ON2: offered after this much real listening. */
    const val OFFER_AFTER_S = 60L

    /** F11 ON2: Kokoro's download size in decimal MB (294,750,530 bytes, pinned in P5-01). */
    const val NATURAL_VOICE_MB = 295

    /**
     * ON1 opens the app only on a true first run: the flag is off (set on leaving ON1 by either button
     * or when a book first opens, owner 6 Dec 2026), the library is empty, and the app was not opened
     * by a share (F11-AT09: a shared PDF skips ON1).
     */
    fun startsWithWelcome(firstRunDone: Boolean, libraryEmpty: Boolean, openedByShare: Boolean): Boolean =
        !firstRunDone && libraryEmpty && !openedByShare

    /**
     * ON2, inline under the player: after 60 s of listening, on a phone the gate allows, while the
     * natural voice is not installed and the offer was not turned down ("Not now" is for good).
     */
    fun offerShows(listenedS: Long, dismissed: Boolean, gateAllows: Boolean, naturalInstalled: Boolean): Boolean =
        gateAllows && !dismissed && !naturalInstalled && listenedS >= OFFER_AFTER_S
}
